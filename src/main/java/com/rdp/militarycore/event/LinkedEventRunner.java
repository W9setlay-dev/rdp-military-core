package com.rdp.militarycore.event;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.events.EventExecutionChangedEvent;
import com.rdp.militarycore.event.JsonEventScheduler.Cancellation;
import com.rdp.militarycore.integration.GameStagesBridge;
import com.rdp.militarycore.integration.HbmMissileDefense;
import com.rdp.militarycore.integration.McHeliGround;
import com.rdp.militarycore.integration.McHeliTransport;
import com.rdp.militarycore.integration.RegisteredSites;
import com.rdp.militarycore.integration.WarTechProvider;
import com.rdp.militarycore.integration.StationedDefenseCrew;
import com.rdp.militarycore.warfare.TrackingSavedData;
import net.minecraft.nbt.NBTTagCompound;
import com.rdp.militarycore.simulation.EventExecution;
import com.rdp.militarycore.simulation.MissionContract;
import net.minecraftforge.common.DimensionManager;
import com.rdp.militarycore.simulation.PlayerIncident;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import com.rdp.militarycore.simulation.TransportAssignment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;

/** Advances template cursors on the server thread. Native dispatch follows an acknowledged save. */
final class LinkedEventRunner {
    static final String EXECUTION_TAG = EventExecution.NATIVE_TAG;
    static final String RECON_COMPLETED_TAG = "RdpEventReconCompleted";
    private static final Logger LOGGER = LogManager.getLogger("rdp-military-core-events");
    private static final int MAX_PENDING = 128;
    private static final int CONTACT_RESTORE_TICKS = 100;
    private final Map<UUID, EventExecution> incoming = new LinkedHashMap<>();
    private final Map<UUID, UUID> impacts = new LinkedHashMap<>();
    private final Map<UUID, ContainedArtillery.Authority> contained = new LinkedHashMap<>();
    private final Map<UUID, Entity> recoverable = new LinkedHashMap<>();
    private final java.util.Set<WorldServer> scannedWorlds = new java.util.HashSet<>();
    private Map<String, EventTemplate> templates = Collections.emptyMap();
    private Map<String, EventTemplate> deployments = Collections.emptyMap();
    private final Map<UUID, UUID> interceptions = new LinkedHashMap<>();

    void useTemplates(Map<String, EventTemplate> templates, Map<String, EventTemplate> deployments) {
        this.templates = templates;
        this.deployments = deployments;
    }

    void reset() {
        incoming.clear();
        impacts.clear();
        contained.clear();
        recoverable.clear();
        scannedWorlds.clear();
        interceptions.clear();
    }

    List<String> ids() {
        return new ArrayList<>(templates.keySet());
    }
    boolean counterstrikeRecon(EventExecution execution) {
        EventTemplate template = execution == null ? null : template(execution);
        return template != null && template.trigger == EventTemplate.Trigger.COUNTERSTRIKE_RECON;
    }
    void recordInterception(com.rdp.militarycore.events.ProjectileInterceptionEvent receipt) {
        if (receipt.outcome != com.rdp.militarycore.events.ProjectileInterceptionEvent.Outcome.DESTROYED
                || !java.util.Arrays.asList("hbm", "wartech", "mcheli").contains(receipt.provider)) return;
        WorldServer world = DimensionManager.getWorld(receipt.dimension);
        if (world == null || !world.getMinecraftServer().isCallingFromMinecraftThread()) return;
        SimulationRuntime runtime = runtime(world);
        if (runtime == null || interceptions.size() >= MAX_PENDING) return;
        for (EventExecution execution : runtime.data().activeEventExecutions()) {
            EventTemplate template = template(execution);
            if (interceptionMatches(execution, receipt)
                    && template != null && (template.trigger == EventTemplate.Trigger.COUNTERSTRIKE || template.trigger == EventTemplate.Trigger.COUNTERSTRIKE_RECON)) {
                interceptions.putIfAbsent(receipt.target, execution.id); return;
            }
        }
    }
    static boolean interceptionMatches(EventExecution execution, com.rdp.militarycore.events.ProjectileInterceptionEvent receipt) {
        return receipt.outcome == com.rdp.militarycore.events.ProjectileInterceptionEvent.Outcome.DESTROYED
                && java.util.Arrays.asList("hbm", "wartech", "mcheli").contains(receipt.provider)
                && (execution.phase == EventExecution.Phase.DISPATCHING || execution.phase == EventExecution.Phase.OBSERVING)
                && execution.dimension == receipt.dimension && execution.ownsEntity(receipt.target)
                && (receipt.targetExecution == null || execution.id.equals(receipt.targetExecution));
    }

    Map<String, JsonEventScheduler.TestScenario> testScenarios() {
        Map<String, JsonEventScheduler.TestScenario> result = new LinkedHashMap<>();
        templates.forEach((id, template) -> result.put(id, new JsonEventScheduler.TestScenario(template)));
        return result;
    }

    boolean withdrawTestContact(UUID event) {
        if (contained.containsKey(event)) return false;
        return incoming.remove(event) != null;
    }

    CompletableFuture<Cancellation> cancel(WorldServer world, UUID id) {
        SimulationRuntime runtime = world == null || !world.getMinecraftServer().isCallingFromMinecraftThread()
                ? null : runtime(world);
        if (runtime == null) return CompletableFuture.completedFuture(Cancellation.UNAVAILABLE);
        ContainedArtillery.Authority authority = contained.get(id);
        if (authority != null && authority.dimension == world.provider.getDimension()) contained.remove(id);
        if (runtime.isWritePending()) return CompletableFuture.completedFuture(Cancellation.BUSY);
        int dimension = world.provider.getDimension();
        EventExecution event = runtime.data().getEventExecution(id);
        if (event == null) {
            EventExecution waiting = incoming.get(id);
            if (waiting == null || waiting.dimension != dimension) {
                return CompletableFuture.completedFuture(Cancellation.NOT_FOUND);
            }
            incoming.remove(id);
            contained.remove(id);
            return CompletableFuture.completedFuture(Cancellation.CANCELLED);
        }
        if (event.dimension != dimension) return CompletableFuture.completedFuture(Cancellation.NOT_FOUND);
        if (event.phase.terminal()) return CompletableFuture.completedFuture(Cancellation.ALREADY_TERMINAL);
        if (event.recallRequested()) return CompletableFuture.completedFuture(Cancellation.RECALL_REQUESTED);
        if (event.containment != null) contained.remove(id);
        if (event.phase == EventExecution.Phase.QUEUED || event.containment != null) {
            EventExecution stopped = event.close(EventExecution.Phase.CANCELLED, "operator_stopped_event", now(world));
            return commitExecution(runtime, event, () -> runtime.data().reviseEvent(event, stopped))
                    .thenApply(changed -> changed ? Cancellation.CANCELLED : Cancellation.BUSY);
        }
        EventTemplate template = templates.get(event.template);
        EventTemplate.Step step = template == null ? null : template.steps.get(event.step);
        if (step == null || !event.revision.equals(template.revision)
                || step.action.getSpawnType() != EventSpawnType.WARTECH_UAV
                || step.outcome() != EventTemplate.Outcome.RECON_ARRIVAL) {
            return CompletableFuture.completedFuture(Cancellation.NATIVE_RECOVERY_REQUIRED);
        }
        EventExecution recall = event.requestRecall();
        return commitExecution(runtime, event, () -> runtime.data().reviseEvent(event, recall))
                .thenApply(changed -> changed ? Cancellation.RECALL_REQUESTED : Cancellation.BUSY);
    }

    UUID offerContainedArtillery(String id, UUID run, WorldServer world, ContainedArtillery.Authority authority,
                                  EventExecution.Containment containment, BlockPos target) {
        SimulationRuntime runtime = runtime(world);
        EventTemplate template = deployments.get(id);
        if (runtime == null || template == null || !template.enabled || template.dimension != containment.bounds.dimension
                || !WarTechProvider.garrisonVerified() || incoming.size() >= MAX_PENDING
                || !authority.operator.getUniqueID().equals(containment.operator) || !containment.bounds.contains(target)
                || contained.values().stream().anyMatch(active -> active.operator == authority.operator
                        || containment.zone.equals(active.zone))
                || !authority.permits(world, containment.bounds) || !eligibleProgression(runtime, template, authority)) return null;
        long now = now(world);
        EventExecution event = new EventExecution(run, id, template.revision, template.faction, target, now,
                now + template.timeoutTicks, now + template.first().action.getDelayTicks(), template.first().id, containment);
        if (runtime.data().getEventExecution(event.id) != null || incoming.putIfAbsent(event.id, event) != null) return null;
        contained.put(event.id, authority);
        return event.id;
    }

    private static boolean eligibleProgression(SimulationRuntime runtime, EventTemplate template,
                                                 ContainedArtillery.Authority authority) {
        if (authority.bypassProgression) return true;
        return (template.maximumReputation == null
                || runtime.data().getStanding(authority.operator.getUniqueID(), template.faction).reputation
                        <= template.maximumReputation)
                && (template.value == null || GameStagesBridge.hasStage(authority.operator, template.value));
    }

    private EventTemplate template(EventExecution event) {
        return (event.containment == null ? templates : deployments).get(event.template);
    }
    com.rdp.militarycore.warfare.MissionBudget.Category category(EventExecution event) {
        EventTemplate template = template(event);
        EventTemplate.Step step = template == null ? null : template.steps.get(event.step);
        return step == null ? null : com.rdp.militarycore.warfare.MissionBudget.event(step.action.getSpawnType());
    }
    boolean attacks(EventExecution event) {
        EventTemplate template = template(event);
        return template == null || template.steps.values().stream().anyMatch(step -> com.rdp.militarycore.warfare.MissionBudget.attack(step.action.getSpawnType()));
    }

    void observeContained(Entity entity) {
        if (ContainedArtillery.stationary(entity)) recoverable.put(entity.getUniqueID(), entity);
    }

    void unload(WorldServer world) {
        contained.values().removeIf(authority -> authority.dimension == world.provider.getDimension());
        recoverable.values().removeIf(entity -> entity.world == world);
        scannedWorlds.remove(world);
    }

    private void recoverContained(SimulationRuntime runtime, WorldServer world) {
        if (scannedWorlds.add(world)) world.loadedEntityList.forEach(this::observeContained);
        java.util.Iterator<Entity> entities = recoverable.values().iterator();
        while (entities.hasNext()) {
            Entity entity = entities.next();
            if (entity.world != world) continue;
            if (entity.isDead || !entity.isAddedToWorld()) {
                entities.remove();
                continue;
            }
            UUID id = entity.getEntityData().getUniqueId(EXECUTION_TAG);
            EventExecution execution = runtime.data().getEventExecution(id);
            if (execution == null || !ContainedArtillery.matches(entity, execution)) {
                LOGGER.warn("Contained artillery {} has no matching recovery entry {}", entity.getUniqueID(), id);
                entities.remove();
                continue;
            }
            if ((!execution.phase.terminal() || execution.phase == EventExecution.Phase.COMPLETED)
                    && now(world) < execution.deadline && stillAuthorized(runtime, world, execution)) continue;
            if (!execution.phase.terminal()) {
                cancel(world, id).whenComplete((result, failure) -> logFailure(id, failure));
                return;
            }
            entity.setDead();
            if (entity.isDead) {
                entities.remove();
                contained.remove(id);
            }
        }
    }

    boolean offerFactionTestRecon(String id, UUID source, WorldServer world, String faction, BlockPos objective) {
        SimulationRuntime runtime = runtime(world);
        EventTemplate template = templates.get(id);
        if (runtime == null || template == null || !template.enabled || template.trigger != EventTemplate.Trigger.FACTION_RECON
                || !faction.equals(template.faction) || world.provider.getDimension() != template.dimension) return false;
        long now = now(world);
        enqueue(runtime, template, source, objective, null, now, now);
        return incoming.containsKey(EventExecution.identity(id, source));
    }

    private static SimulationRuntime runtime(WorldServer world) {
        FactionCore core = FactionCore.INSTANCE;
        SimulationRuntime runtime = core == null ? null : core.getSimulation();
        return runtime != null && runtime.belongsToServer(world) && runtime.isLoaded()
                && !runtime.data().requiresMigration() && runtime.data().getReadError() == null ? runtime : null;
    }

    boolean offer(EventTemplate.Trigger trigger, String value, UUID source, WorldServer world,
               String faction, BlockPos contact, UUID player, long observedAt) {
        SimulationRuntime runtime = runtime(world);
        if (runtime == null || observedAt < 0) return false;
        long now = now(world);
        boolean claimsSource = false;
        EventTemplate selected = null;
        for (EventTemplate template : templates.values()) {
            if (!template.enabled || template.trigger != trigger
                    || !java.util.Objects.equals(template.value, value)
                    || world.provider.getDimension() != template.dimension
                    || (faction != null && !template.faction.equals(faction))
                    || template.maximumReputation != null && (player == null
                        || runtime.data().getStanding(player, template.faction).reputation
                            > template.maximumReputation)) continue;
            claimsSource = true;
            if (trigger == EventTemplate.Trigger.PLAYER_INCIDENT || trigger == EventTemplate.Trigger.FACTION_RECON) {
                if (selected == null || responsePriority(runtime, world, template, source, now)
                        > responsePriority(runtime, world, selected, source, now)) selected = template;
                continue;
            }
            enqueue(runtime, template, source, contact, player, observedAt, now);
        }
        if (selected != null && !runtime.data().hasEventExecutionFrom(source)
                && incoming.values().stream().noneMatch(event -> event.source.equals(source))) {
            enqueue(runtime, selected, source, contact, player, observedAt, now);
        }
        return claimsSource;
    }

    UUID offerContact(String requestedTemplate, WorldServer world, SimulationData.Site home,
                      Entity subject, boolean factionContact, String subjectType) {
        SimulationRuntime runtime = runtime(world);
        if (runtime == null || incoming.size() >= MAX_PENDING) return null;
        EventTemplate.Trigger trigger = factionContact ? EventTemplate.Trigger.FACTION_CONTACT
                : EventTemplate.Trigger.HOSTILE_THREAT;
        long now = now(world);
        for (EventTemplate template : templates.values()) {
            if (!template.enabled || template.trigger != trigger || template.dimension != home.bounds.dimension
                    || !template.faction.equals(home.owner) || !template.value.equals(subjectType)
                    || requestedTemplate != null && !requestedTemplate.equals(template.id)) continue;
            UUID source = UUID.nameUUIDFromBytes((home.id + "/" + subject.getUniqueID() + "/" + now)
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8));
            EventExecution execution = new EventExecution(source, template.id, template.revision, home.owner,
                    template.dimension, subject.getPosition(), null, 0, now, now + template.timeoutTicks,
                    now + template.first().action.getDelayTicks(), template.first().id, home.id, subject.getUniqueID());
            if (runtime.data().contactOnCooldown(execution, effectiveCooldown(execution, template.cooldownTicks))
                    || incoming.values().stream().anyMatch(queued -> home.id.equals(queued.originSite)
                            && template.id.equals(queued.template))) continue;
            incoming.put(execution.id, execution);
            LOGGER.info("Queued combat contact {} for {} at site {} subject {}", execution.id, template.id,
                    home.id, subject.getUniqueID());
            return execution.id;
        }
        return null;
    }

    UUID offerCounterstrike(WorldServer world, NBTTagCompound source, boolean recon) {
        SimulationRuntime runtime = runtime(world);
        FactionCore core = FactionCore.INSTANCE;
        if (runtime == null || core == null || core.warfare() == null || incoming.size() >= MAX_PENDING) return null;
        UUID cause = recon ? TrackingSavedData.reconId(source.getUniqueId("Id")) : source.getUniqueId("Id");
        BlockPos goal = BlockPos.fromLong(source.getLong("Position"));
        String owner = source.getString("Owner");
        if (!core.warfare().tracking().authorizes(world, cause, recon, owner, goal)) return null;
        for (EventExecution existing : runtime.data().getEventExecutions()) if (cause.equals(existing.source)) return existing.id;
        for (EventExecution existing : incoming.values()) if (cause.equals(existing.source)) return existing.id;
        EventTemplate.Trigger trigger = recon ? EventTemplate.Trigger.COUNTERSTRIKE_RECON : EventTemplate.Trigger.COUNTERSTRIKE;
        List<EventTemplate> candidates = new ArrayList<>();
        for (EventTemplate template : templates.values()) if (template.enabled && template.trigger == trigger
                && template.dimension == world.provider.getDimension() && template.faction.equals(owner)) candidates.add(template);
        candidates.sort(Comparator.comparingDouble((EventTemplate template) -> -responsePriority(runtime, world, template, cause, now(world)))
                .thenComparing(template -> template.id));
        List<SimulationData.Site> sites = new ArrayList<>(runtime.data().getSites());
        sites.sort(Comparator.comparingDouble(site -> site.bounds.min.distanceSq(goal)));
        for (EventTemplate template : candidates) {
            EventTemplate.Step step = template.first();
            for (SimulationData.Site site : sites) {
                if (site.bounds.dimension != world.provider.getDimension() || !site.owner.equals(owner) || !runtime.data().canUseSite(site.id)
                        || !runtime.data().serviceAvailable(site.id) || site.stock < step.stockCost || !hasRequiredPhase(runtime.data(), step)
                        || !StationedDefenseCrew.authorizes(world, site, null) || !recon && !core.warfare().weaponsFree(world, site)) continue;
                try {
                    if (step.ownedHbmPad) {
                        if (HbmMissileDefense.findPad(world, site, step.action.getVariant()) == null) continue;
                    } else if (step.action.getSpawnType() == EventSpawnType.WARTECH_MLRS_DEPLOYMENT) {
                        Entity launcher = runtime.registeredSites().findAssignedMlrs(world, site, step.action.getVariant(), goal);
                        if (launcher == null || !StationedDefenseCrew.authorizes(world, site, launcher)) continue;
                    } else if (!recon || runtime.registeredSites().eventReconOrigin(world, site) == null) continue;
                } catch (ReflectiveOperationException | LinkageError incompatible) { logFailure(cause, incompatible); continue; }
                long observed = source.getLong("ObservedAt"), clock = now(world);
                long deadline = Math.min(observed + core.warfare().policy().sourceLifetime, clock + template.timeoutTicks);
                long due = Math.max(clock, observed + step.action.getDelayTicks());
                if (due >= deadline) continue;
                EventExecution execution = new EventExecution(cause, template.id, template.revision, owner, template.dimension, goal, null, 0,
                        observed, deadline, due, step.id, site.id, source.getUniqueId("Projectile"));
                if (runtime.data().contactOnCooldown(execution, template.cooldownTicks)) continue;
                // The evidence must reach disk before the scheduler can durably accept its launch request.
                world.getMinecraftServer().getWorld(0).getPerWorldStorage().saveAllData();
                incoming.put(execution.id, execution);
                return execution.id;
            }
        }
        return null;
    }

    boolean offerWarFront(String id, UUID source, WorldServer world, SimulationData.Site origin,
                          SimulationData.Site objective, BlockPos target, long plannedAt) {
        SimulationRuntime runtime = runtime(world);
        EventTemplate template = templates.get(id);
        if (runtime == null || template == null || !template.enabled || template.trigger != EventTemplate.Trigger.WAR_FRONT
                || !origin.owner.equals(template.faction) || !objective.owner.equals(template.value)
                || world.provider.getDimension() != template.dimension || incoming.size() >= MAX_PENDING
                || !runtime.war().authorizes(id, source, origin.id, objective.id, world)) return false;
        long now = now(world);
        long deadline = plannedAt + template.timeoutTicks;
        if (now >= deadline || runtime.data().getEventExecution(EventExecution.identity(id, source)) != null) {
            return false;
        }
        EventExecution execution = new EventExecution(source, id, template.revision, origin.owner, template.dimension,
                target, null, 0, plannedAt, deadline, Math.max(now, plannedAt + template.first().action.getDelayTicks()),
                template.first().id, origin.id, objective.id);
        incoming.putIfAbsent(execution.id, execution);
        return true;
    }

    boolean usesCombatContacts() {
        return templates.values().stream().anyMatch(template -> template.enabled && template.trigger.isCombatContact());
    }

    List<String> combatScenarioIds() {
        List<String> ids = new ArrayList<>();
        templates.values().forEach(template -> {
            if (template.enabled && template.trigger.isCombatContact()) ids.add(template.id);
        });
        return ids;
    }

    private void enqueue(SimulationRuntime runtime, EventTemplate template, UUID source, BlockPos contact,
                         UUID player, long observedAt, long now) {
            if (incoming.size() >= MAX_PENDING || player != null && runtime.data().getPlayerResponse(source) != null) return;
        long deadline = observedAt + template.timeoutTicks;
        if (now >= deadline || runtime.data().getEventExecution(EventExecution.identity(template.id, source)) != null) return;
        long revision = player == null ? 0L : runtime.data().playerConflict(player, template.faction).revision;
        EventExecution execution = new EventExecution(source, template.id, template.revision, template.faction,
                template.dimension, contact, player, revision, observedAt, deadline,
                observedAt + template.first().action.getDelayTicks(), template.first().id);
        incoming.putIfAbsent(execution.id, execution);
    }

    boolean permitsAssignedLaunch(Entity launcher, UUID id, BlockPos target) {
        if (!(launcher.world instanceof WorldServer) || launcher.isBeingRidden() || launcher.isDead) return false;
        WorldServer world = (WorldServer) launcher.world;
        SimulationRuntime runtime = runtime(world);
        EventExecution event = runtime == null ? null : runtime.data().getEventExecution(id);
        EventTemplate template = event == null ? null : templates.get(event.template);
        EventTemplate.Step step = template == null ? null : template.steps.get(event.step);
        if (step == null || !template.enabled || !template.revision.equals(event.revision)
                || step.action.getSpawnType() != EventSpawnType.WARTECH_MLRS_DEPLOYMENT
                || (event.phase != EventExecution.Phase.OBSERVING && event.phase != EventExecution.Phase.DISPATCHING)
                || now(world) >= event.deadline || !loaded(world, target)
                || !stillAuthorized(runtime, world, event) || protectedImpact(runtime, world, event, target)) return false;
        SimulationData.Asset asset = runtime.activeAsset(launcher);
        SimulationData.Site site = runtime.data().getSite(event.supplySite);
        return asset != null && site != null
                && ("entity/" + launcher.getUniqueID()).equals(event.assignedLauncher)
                && event.faction.equals(asset.owner)
                && site.id.equals(asset.siteId) && site.bounds.contains(launcher.getPosition());
    }

    boolean identifyAssignedShot(Entity shot, Entity launcher, UUID id, BlockPos target) {
        if (!permitsAssignedLaunch(launcher, id, target)) return false;
        EventExecution event = Objects.requireNonNull(runtime((WorldServer) launcher.world)).data().getEventExecution(id);
        shot.setUniqueId(event.nativeId(0));
        shot.getEntityData().setUniqueId(EXECUTION_TAG, id);
        return true;
    }

    boolean mayImpact(Entity entity) {
        if (!entity.getEntityData().hasUniqueId(EXECUTION_TAG) || !(entity.world instanceof WorldServer)) return true;
        WorldServer world = (WorldServer) entity.world;
        SimulationRuntime runtime = runtime(world);
        EventExecution execution = runtime == null ? null
                : runtime.data().getEventExecution(entity.getEntityData().getUniqueId(EXECUTION_TAG));
        EventTemplate template = execution == null ? null : templates.get(execution.template);
        if (template == null || !template.enabled || !template.revision.equals(execution.revision)
                || execution.phase.terminal() || !execution.ownsEntity(entity.getUniqueID())
                || execution.receipts.contains(entity.getUniqueID()) || impacts.containsKey(entity.getUniqueID())
                || execution.dimension != world.provider.getDimension() || now(world) >= execution.deadline) return false;
        return stillAuthorized(runtime, world, execution)
                && !protectedImpact(runtime, world, execution, entity.getPosition())
                && (template.trigger != EventTemplate.Trigger.WAR_FRONT
                    || loaded(world, execution.contact) && com.rdp.militarycore.integration.StructureCombat
                        .decision(FactionCore.INSTANCE, world, entity.getPosition(), execution.id).allowed);
    }

    void recordImpact(Entity entity) {
        if (!entity.getEntityData().hasUniqueId(EXECUTION_TAG) || !(entity.world instanceof WorldServer)
                || impacts.size() >= MAX_PENDING * 16) return;
        WorldServer world = (WorldServer) entity.world;
        SimulationRuntime runtime = runtime(world);
        UUID id = entity.getEntityData().getUniqueId(EXECUTION_TAG);
        EventExecution execution = runtime == null ? null : runtime.data().getEventExecution(id);
        if (execution != null && !execution.phase.terminal() && execution.ownsEntity(entity.getUniqueID())) {
            impacts.putIfAbsent(entity.getUniqueID(), id);
        }
    }

    void tick(WorldServer world) {
        SimulationRuntime runtime = runtime(world);
        if (runtime == null || runtime.isWritePending()) return;
        recoverContained(runtime, world);
        if (runtime.isWritePending()) return;
        SimulationData data = runtime.data();
        long now = now(world);
        boolean overworld = world.provider.getDimension() == 0;
        if (overworld && now % 100 == 0) recoverTriggers(data, now);
        if (overworld && admitOne(runtime, world, now)) return;

        List<EventExecution> active = new ArrayList<>(data.activeEventExecutions());
        active.sort(Comparator.comparingLong((EventExecution event) -> event.dueAt).thenComparing(event -> event.id));
        for (EventExecution event : active) {
            if (event.dimension != world.provider.getDimension()) {
                if (overworld && now >= event.deadline && DimensionManager.getWorld(event.dimension) == null) {
                    close(runtime, event, event.phase == EventExecution.Phase.QUEUED
                            ? EventExecution.Phase.EXPIRED : EventExecution.Phase.RECONCILE_NEEDED, "dimension_unloaded", now);
                    return;
                }
                continue;
            }
            if (event.recallRequested()) {
                if (now >= event.deadline) {
                    close(runtime, event, EventExecution.Phase.RECONCILE_NEEDED, "native_recall_unverified", now);
                    return;
                }
                recallNativeSurvey(runtime, world, event, now);
                if (runtime.isWritePending()) return;
                continue;
            }
            EventTemplate template = template(event);
            EventTemplate.Step step = template == null ? null : template.steps.get(event.step);
            FactionCore core = FactionCore.INSTANCE;
            if (event.phase == EventExecution.Phase.QUEUED && core != null && core.getFactionTests() != null
                    && core.getFactionTests().stopBeforeDispatch(event)) {
                close(runtime, event, EventExecution.Phase.CANCELLED, "operator_stopped_test", now);
                return;
            }
            if (template == null || !template.enabled || !template.revision.equals(event.revision) || step == null) {
                close(runtime, event, event.phase == EventExecution.Phase.QUEUED
                        ? EventExecution.Phase.CANCELLED : EventExecution.Phase.RECONCILE_NEEDED, "template_changed", now);
                return;
            }
            if (interceptions.entrySet().stream().anyMatch(receipt -> event.id.equals(receipt.getValue()) && !event.id.equals(impacts.get(receipt.getKey())))) {
                close(runtime, event, EventExecution.Phase.FAILED, "native_intercepted", now);
                return;
            }
            if (template.trigger != EventTemplate.Trigger.WAR_FRONT && template.trigger != EventTemplate.Trigger.COUNTERSTRIKE
                    && template.trigger != EventTemplate.Trigger.COUNTERSTRIKE_RECON && waitingForContact(runtime, world, event)) {
                if (now < event.deadline) continue;
                close(runtime, event, event.phase == EventExecution.Phase.QUEUED
                        ? EventExecution.Phase.EXPIRED : EventExecution.Phase.RECONCILE_NEEDED,
                        "contact_unavailable", now);
                return;
            }
            boolean counterstrike = template.trigger == EventTemplate.Trigger.COUNTERSTRIKE || template.trigger == EventTemplate.Trigger.COUNTERSTRIKE_RECON;
            // Authorization gates new releases. A launched body's outcome must still be accounted
            // for when its source chunk/crew is unavailable during restoration or later movement.
            boolean observingCounterstrike = counterstrike && event.phase != EventExecution.Phase.QUEUED;
            if (!observingCounterstrike && !stillAuthorized(runtime, world, event)) {
                if (counterstrike && world.getMinecraftServer().getTickCounter() < CONTACT_RESTORE_TICKS && now < event.deadline) continue;
                if (event.containment != null) {
                    close(runtime, event, EventExecution.Phase.CANCELLED, "containment_authority_ended", now);
                    return;
                }
                if (template.trigger == EventTemplate.Trigger.WAR_FRONT
                        && step.outcome() == EventTemplate.Outcome.RECON_ARRIVAL
                        && event.phase != EventExecution.Phase.QUEUED && now < event.deadline
                        && recallNativeSurvey(runtime, world, event, now)) {
                    if (runtime.isWritePending()) return;
                    continue;
                }
                close(runtime, event, event.phase == EventExecution.Phase.QUEUED
                        ? EventExecution.Phase.CANCELLED : EventExecution.Phase.RECONCILE_NEEDED, "authority_changed", now);
                return;
            }
            if (event.allReceipts()) {
                advance(runtime, world, event, template, step, true, "native_outcome_verified", now);
                return;
            }
            if (now >= event.deadline) {
                close(runtime, event, event.phase == EventExecution.Phase.QUEUED
                        ? EventExecution.Phase.EXPIRED : EventExecution.Phase.RECONCILE_NEEDED, "native_outcome_missing", now);
                return;
            }
            if (event.phase == EventExecution.Phase.QUEUED && now >= event.dueAt
                    && data.hasEventDispatchCapacity(event) && hasStageCapacity(active, event, step)
                    && (FactionCore.INSTANCE == null || FactionCore.INSTANCE.warfare() == null
                    || FactionCore.INSTANCE.warfare().admit(world, "linked/" + event.id, event.faction, event.dimension,
                    com.rdp.militarycore.warfare.MissionBudget.event(step.action.getSpawnType()), event.contact, attacks(event)))) {
                dispatch(runtime, world, event, template, step, now);
                if (runtime.isWritePending()) return;
            } else if ((step.outcome() == EventTemplate.Outcome.PATROL_RETURN
                    || step.outcome() == EventTemplate.Outcome.TRANSPORT_RETURN) && event.assignedLauncher != null) {
                if (observeGround(runtime, world, event, template, step, now)) return;
            } else if (step.outcome() == EventTemplate.Outcome.IMPACT) {
                for (int index = 0; index < event.expectedReceipts; index++) {
                    UUID entity = event.nativeId(index);
                    if (event.receipts.contains(entity) || !event.id.equals(impacts.get(entity))) continue;
                    commitExecution(runtime, event, () -> data.reviseEvent(event, event.acceptReceipt(entity)))
                            .whenComplete((changed, failure) -> {
                                if (Boolean.TRUE.equals(changed)) impacts.remove(entity);
                                logFailure(event.id, failure);
                            });
                    return;
                }
            } else if (event.phase == EventExecution.Phase.OBSERVING
                    || event.phase == EventExecution.Phase.DISPATCHING) {
                if (step.action.getSpawnType() == EventSpawnType.WARTECH_AIR_DEFENSE_NETWORK
                        && FactionCore.INSTANCE.getNetworkRegistry(world).getNetwork(event.nativeId(0)) == null
                        && FactionCore.INSTANCE.getNetworkRegistry(world).getNetwork(event.id) == null) continue;
                for (int index = 0; index < event.expectedReceipts; index++) {
                    UUID entity = event.nativeId(index);
                    Entity node = world.getEntityFromUuid(entity);
                    if (event.receipts.contains(entity) || node == null || node.isDead
                            || !event.id.equals(node.getEntityData().getUniqueId(EXECUTION_TAG))) continue;
                    if (step.outcome() == EventTemplate.Outcome.RECON_ARRIVAL) {
                        if (!node.getEntityData().getBoolean(RECON_COMPLETED_TAG)) continue;
                    }
                    update(runtime, event, event.acceptReceipt(entity));
                    return;
                }
            }
        }
        if (world.provider.getDimension() == 0 && now % 100 == 0) {
            interceptions.entrySet().removeIf(entry -> {
                EventExecution execution = data.getEventExecution(entry.getValue());
                return execution == null || execution.phase.terminal();
            });
            impacts.entrySet().removeIf(entry -> {
                EventExecution execution = data.getEventExecution(entry.getValue());
                return execution == null || execution.phase.terminal() || execution.receipts.contains(entry.getKey());
            });
            contained.keySet().removeIf(id -> {
                EventExecution execution = data.getEventExecution(id);
                return execution == null ? !incoming.containsKey(id)
                        : execution.phase.terminal()
                            && (execution.phase != EventExecution.Phase.COMPLETED || now >= execution.deadline);
            });
        }
    }

    private boolean recallNativeSurvey(SimulationRuntime runtime, WorldServer world, EventExecution event, long now) {
        if (event.expectedReceipts <= 0) return false;
        boolean waiting = false;
        for (int index = 0; index < event.expectedReceipts; index++) {
            Entity aircraft = world.getEntityFromUuid(event.nativeId(index));
            if (aircraft == null || !event.id.equals(aircraft.getEntityData().getUniqueId(EXECUTION_TAG))) return false;
            WarTechProvider.ReconRecall recall = WarTechProvider.recallSiteRecon(aircraft, event.faction);
            if (recall == WarTechProvider.ReconRecall.UNAVAILABLE) return false;
            waiting |= recall == WarTechProvider.ReconRecall.RETURNING;
        }
        if (!waiting) close(runtime, event, EventExecution.Phase.CANCELLED, "native_recon_returned", now);
        return true;
    }

    private boolean admitOne(SimulationRuntime runtime, WorldServer world, long now) {
        incoming.values().removeIf(event -> {
            if (runtime.data().getEventExecution(event.id) != null) return true;
            if (now < event.deadline) return false;
            contained.remove(event.id);
            return true;
        });
        if (runtime.data().activeEventExecutions().size() >= MAX_PENDING || incoming.isEmpty()) return false;
        EventExecution event = incoming.values().stream()
                .max(Comparator.comparingDouble(candidate -> {
                    EventTemplate action = template(candidate);
                    return action == null ? Double.NEGATIVE_INFINITY : responsePriority(runtime, world, action, candidate.source, now);
                })).get();
        EventTemplate template = template(event);
        if (template == null || !template.enabled || !template.revision.equals(event.revision)) {
            incoming.remove(event.id);
            contained.remove(event.id);
            return true;
        }
        int cooldown = effectiveCooldown(event, template.cooldownTicks);
        commitExecution(runtime, event, () -> runtime.data().scheduleEvent(event, cooldown)).whenComplete((changed, failure) -> {
            if (failure == null) incoming.remove(event.id);
            if (Boolean.FALSE.equals(changed)) contained.remove(event.id);
            logFailure(event.id, failure);
        });
        return true;
    }

    private static double responsePriority(SimulationRuntime runtime, WorldServer world, EventTemplate template, UUID source, long now) {
        double observed = 1;
        try {
            observed = com.rdp.militarycore.warfare.AdaptiveResponses.weight(template.first().action.getSpawnType(),
                    com.rdp.militarycore.world.EscalationTracker.get(world).responseWeights(template.faction, now));
        } catch (com.rdp.militarycore.persistence.ValidatedSavedData.Unavailable unreadable) { /* Existing authorization still holds dispatch; no invented observations. */ }
        return com.rdp.militarycore.warfare.AdaptiveResponses.priority(source, template.id,
                runtime.data().eventExperienceWeight(template.faction, template.id, now), observed);
    }

    private static int effectiveCooldown(EventExecution event, int configured) {
        FactionCore core = FactionCore.INSTANCE;
        return core == null || core.getFactionTests() == null ? configured
                : core.getFactionTests().effectiveCooldown(event, configured);
    }

    private void recoverTriggers(SimulationData data, long now) {
        if (templates.values().stream().anyMatch(template -> template.enabled
                && template.trigger == EventTemplate.Trigger.NATIVE_OUTCOME)) {
            for (EventExecution event : data.recentEventOutcomes(now)) {
                WorldServer world = DimensionManager.getWorld(event.dimension);
                if (world != null) {
                    offer(EventTemplate.Trigger.NATIVE_OUTCOME, event.template, event.id, world,
                            event.faction, null, null, event.dueAt);
                }
            }
        }
        if (templates.values().stream().anyMatch(template -> template.enabled
                && template.trigger == EventTemplate.Trigger.MISSION_COMPLETED)) {
            for (MissionContract mission : data.recentCompletedMissions(now)) {
                SimulationData.Site site = data.getSite(mission.site);
                WorldServer world = site == null ? null : DimensionManager.getWorld(site.bounds.dimension);
                if (world != null && site.owner.equals(mission.faction)) {
                    offer(EventTemplate.Trigger.MISSION_COMPLETED, mission.definition, mission.id, world,
                            mission.faction, null, null, mission.changedAt);
                }
            }
        }
    }

    private void dispatch(SimulationRuntime runtime, WorldServer world, EventExecution event,
                          EventTemplate template, EventTemplate.Step step, long now) {
        if (!hasRequiredPhase(runtime.data(), step)) {
            advance(runtime, world, event, template, step, false, "progression_gate_closed", now);
            return;
        }
        if (template.trigger == EventTemplate.Trigger.WAR_FRONT) {
            if (!loaded(world, event.contact)) return;
            if (!runtime.war().allowsAirspace(event.source, step.airspace)) {
                advance(runtime, world, event, template, step, false, "airspace_gate_closed", now);
                return;
            }
        }
        ScheduledEventDefinition action = step.action;
        if (event.containment != null) {
            dispatchContained(runtime, world, event, template, step, now);
            return;
        }
        if (action.getSpawnType() == EventSpawnType.SITE_PATROL || action.getSpawnType() == EventSpawnType.SITE_TRANSPORT) {
            dispatchGround(runtime, world, event, template, step, now);
            return;
        }
        boolean hbm = action.getSpawnType() == EventSpawnType.HBM_MISSILE;
        boolean mlrs = action.getSpawnType() == EventSpawnType.WARTECH_MLRS_DEPLOYMENT;
        boolean wartechCruise = action.getSpawnType() == EventSpawnType.WARTECH_CRUISE_MISSILE;
        if (wartechCruise && !("KH555".equals(action.getVariant())
                || "KALIBR".equals(action.getVariant()) || "TOMAHAWK".equals(action.getVariant()))) {
            advance(runtime, world, event, template, step, false, "unscoped_wartech_cruise_variant", now);
            return;
        }
        if (step.entityCount() > 16
                || !(hbm ? HbmMissileDefense.verified() : WarTechProvider.verified())) {
            advance(runtime, world, event, template, step, false, "native_capability_unavailable", now);
            return;
        }
        if (step.outcome() == EventTemplate.Outcome.IMPACT && !(mlrs || wartechCruise
                || hbm && HbmMissileDefense.supportsImpactVariant(action.getVariant()))) {
            advance(runtime, world, event, template, step, false, "unscoped_native_payload", now);
            return;
        }
        if ((event.player != null || event.originSite != null) && step.outcome() == EventTemplate.Outcome.IMPACT
                && !step.ownedHbmPad && !mlrs && !wartechCruise) {
            advance(runtime, world, event, template, step, false, "owned_launch_reservation_unavailable", now);
            return;
        }
        TargetSelector.Target target = (event.player != null || template.trigger == EventTemplate.Trigger.FACTION_RECON
                || template.trigger == EventTemplate.Trigger.HBM_INTERCEPTION || template.trigger.isCombatContact()
                || template.trigger == EventTemplate.Trigger.WAR_FRONT || template.trigger == EventTemplate.Trigger.COUNTERSTRIKE
                || template.trigger == EventTemplate.Trigger.COUNTERSTRIKE_RECON)
                && event.contact != null
                ? TargetSelector.Target.coordinates(new Vec3d(event.contact.getX() + 0.5, event.contact.getY(),
                        event.contact.getZ() + 0.5))
                : TargetSelector.select(new MinecraftTargetWorld(world), action.getTargetQuery());
        if (target == null) return;
        Vec3d origin = action.getSpawnOrigin();
        PlayerIncident incident = event.player == null ? null : runtime.data().getPlayerIncident(event.source);
        SimulationData.Site home = null;
        if (step.siteOrigin) {
            UUID incidentSite = incident == null ? event.originSite : incident.site;
            home = incidentSite == null
                    ? runtime.registeredSites().nearestEventSite(world, event.faction, target.getPosition())
                    : runtime.data().getSite(incidentSite);
            if (home == null) {
                advance(runtime, world, event, template, step, false, "site_unavailable", now);
                return;
            }
            BlockPos position = step.ownedHbmPad
                    ? HbmMissileDefense.findPad(world, home, action.getVariant())
                    : runtime.registeredSites().eventReconOrigin(world, home);
            if (position == null) {
                advance(runtime, world, event, template, step, false, "native_origin_unavailable", now);
                return;
            }
            origin = new Vec3d(position.getX() + 0.5, position.getY(), position.getZ() + 0.5);
        }
        if (action.getSpawnOriginMode() == ScheduledEventDefinition.SpawnOriginMode.NEAREST_CONFIGURED_RDUC_DEFENSE_SITE) {
            origin = runtime.registeredSites().resolveAirDefenseNetworkOrigin(world, target.getPosition(), event.faction);
            if (origin == null) return;
        }
        if ((!mlrs && !loaded(world, new BlockPos(origin))) || !loaded(world, new BlockPos(target.getPosition()))) return;
        if (target.getEntityId() != null && world.getEntityFromUuid(target.getEntityId()) instanceof EntityPlayer) {
            advance(runtime, world, event, template, step, false, "player_target_requires_incident_reservation", now);
            return;
        }
        BlockPos destination = new BlockPos(target.getPosition());
        if (step.outcome() == EventTemplate.Outcome.IMPACT && (protectedImpact(runtime, world, event, destination)
                || template.trigger == EventTemplate.Trigger.WAR_FRONT && !hasWarImpactAssignment(event))) {
            advance(runtime, world, event, template, step, false, "protected_target", now);
            return;
        }
        SimulationData.Site supply = home != null ? home : mlrs && incident != null ? runtime.data().getSite(incident.site)
                : runtime.data().findSite(event.dimension, new BlockPos(origin));
        if (supply == null || !supply.owner.equals(event.faction) || !runtime.data().canUseSite(supply.id)
                || supply.stock < step.stockCost || incident != null && !incident.site.equals(supply.id)) {
            advance(runtime, world, event, template, step, false, "site_stock_unavailable", now);
            return;
        }
        if (step.ownedHbmPad
                && !HbmMissileDefense.padReady(world.getTileEntity(new BlockPos(origin)), action.getVariant())) {
            advance(runtime, world, event, template, step, false, "native_pad_unavailable", now);
            return;
        }
        Entity launcher;
        try {
            launcher = mlrs ? runtime.registeredSites().findAssignedMlrs(world, supply, action.getVariant(), destination) : null;
        } catch (ReflectiveOperationException | LinkageError incompatible) {
            logFailure(event.id, incompatible);
            advance(runtime, world, event, template, step, false, "native_launcher_unavailable", now);
            return;
        }
        if (mlrs && launcher == null) {
            advance(runtime, world, event, template, step, false, "native_launcher_unavailable", now);
            return;
        }
        Vec3d launch = launcher == null ? origin : launcher.getPositionVector();
        if ((template.trigger == EventTemplate.Trigger.COUNTERSTRIKE || template.trigger == EventTemplate.Trigger.COUNTERSTRIKE_RECON)
                && (!runtime.data().serviceAvailable(supply.id) || !StationedDefenseCrew.authorizes(world, supply, launcher)
                    || template.trigger == EventTemplate.Trigger.COUNTERSTRIKE && !FactionCore.INSTANCE.warfare().weaponsFree(world, supply))) return;
        BlockPos pad = new BlockPos(launch);
        String assignedLauncher = launcher != null ? "entity/" + launcher.getUniqueID()
                : step.ownedHbmPad ? "tile/" + event.dimension + "/" + pad.toLong() : null;
        if (runtime.data().eventLauncherReserved(assignedLauncher)) {
            advance(runtime, world, event, template, step, false, "native_launcher_reserved", now);
            return;
        }
        commitExecution(runtime, event, () -> runtime.data().reserveEventDispatch(event, step.entityCount(), supply.id,
                step.stockCost, assignedLauncher), Objects::nonNull)
                .whenComplete((fenced, failure) -> {
            logFailure(event.id, failure);
            if (fenced == null) return;
            if (!world.getMinecraftServer().isServerRunning() || runtime(world) != runtime
                    || DimensionManager.getWorld(event.dimension) != world) return;
            if (now(world) >= event.deadline || templates.get(event.template) != template
                    || !stillAuthorized(runtime, world, fenced) || !hasRequiredPhase(runtime.data(), step)
                    || !runtime.war().allowsAirspace(fenced.source, step.airspace)
                    || !loaded(world, new BlockPos(launch)) || !loaded(world, destination)
                    || step.ownedHbmPad
                        && !HbmMissileDefense.padReady(world.getTileEntity(new BlockPos(launch)), action.getVariant())
                    || step.outcome() == EventTemplate.Outcome.IMPACT && (protectedImpact(runtime, world, fenced, destination)
                        || template.trigger == EventTemplate.Trigger.WAR_FRONT
                            && !com.rdp.militarycore.integration.StructureCombat
                                .decision(FactionCore.INSTANCE, world, destination, fenced.id).allowed)) {
                commitExecution(runtime, fenced, () -> runtime.data().cancelUndispatchedEvent(fenced, now(world)))
                        .whenComplete((changed, cancelFailure) -> logFailure(event.id, cancelFailure));
                return;
            }
            if (launcher == null) {
                launch(runtime, world, fenced, template, step, target, launch);
                return;
            }
            try {
                if (runtime.registeredSites().findAssignedMlrs(world, supply, action.getVariant(), destination) == launcher
                        && ((WarTechProvider.LinkedMlrs) launcher).rdpQueueLinkedShot(destination, fenced.id)) {
                    update(runtime, fenced, fenced.observe());
                } else {
                    refundUnavailable(runtime, world, fenced, template, step, "native_launcher_declined");
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError interrupted) {
                logFailure(event.id, interrupted);
                close(runtime, fenced, EventExecution.Phase.RECONCILE_NEEDED, "native_dispatch_interrupted", now(world));
            }
        });
    }

    private void dispatchContained(SimulationRuntime runtime, WorldServer world, EventExecution event,
                                   EventTemplate template, EventTemplate.Step step, long now) {
        if (!WarTechProvider.garrisonVerified()) {
            close(runtime, event, EventExecution.Phase.FAILED, "native_capability_unavailable", now);
            return;
        }
        commitExecution(runtime, event, () -> runtime.data().reserveContainedEventDispatch(event, step.entityCount()),
                Objects::nonNull).whenComplete((fenced, failure) -> {
            logFailure(event.id, failure);
            if (fenced == null || runtime(world) != runtime || DimensionManager.getWorld(event.dimension) != world
                    || !Objects.requireNonNull(world.getMinecraftServer()).isServerRunning()) return;
            if (now(world) >= event.deadline || template(fenced) != template || !stillAuthorized(runtime, world, fenced)) {
                close(runtime, fenced, EventExecution.Phase.CANCELLED, "containment_authority_ended", now(world));
                return;
            }
            BlockPos origin = fenced.containment.origin;
            launch(runtime, world, fenced, template, step, TargetSelector.Target.coordinates(new Vec3d(fenced.contact)),
                    new Vec3d(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5));
        });
    }

    private void dispatchGround(SimulationRuntime runtime, WorldServer world, EventExecution event,
                                EventTemplate template, EventTemplate.Step step, long now) {
        boolean transport = step.action.getSpawnType() == EventSpawnType.SITE_TRANSPORT;
        String kind = transport ? "transport" : "patrol";
        PlayerIncident incident = event.player == null ? null : runtime.data().getPlayerIncident(event.source);
        UUID siteId = incident == null ? event.originSite : incident.site;
        SimulationData.Site home = siteId == null ? null : runtime.data().getSite(siteId);
        Entity vehicle = home == null ? null : runtime.registeredSites().findGroundVehicle(world, home,
                step.action.getVariant(), transport);
        if (vehicle == null) {
            advance(runtime, world, event, template, step, false, kind + "_vehicle_unavailable", now);
            return;
        }
        String assignment = "entity/" + vehicle.getUniqueID();
        if (runtime.data().eventLauncherReserved(assignment)) {
            advance(runtime, world, event, template, step, false, kind + "_vehicle_reserved", now);
            return;
        }
        if (home.stock < step.stockCost) {
            advance(runtime, world, event, template, step, false, kind + "_stock_unavailable", now);
            return;
        }
        TransportAssignment manifest;
        if (transport) {
            UUID squad = RegisteredSites.siteSquadId(home.id, step.squad);
            if (!runtime.data().canReserveGroundTransport(squad, home.id)) {
                advance(runtime, world, event, template, step, false, "transport_squad_unavailable", now);
                return;
            }
            manifest = McHeliTransport.plan(vehicle, runtime.data().getSquad(squad), step.minimumPassengers, runtime, home);
            if (manifest == null) {
                advance(runtime, world, event, template, step, false, "transport_pickup_capacity_unavailable", now);
                return;
            }
        } else {
            manifest = null;
        }
        commitExecution(runtime, event, () -> runtime.data().reserveEventDispatch(
                event, 1, home.id, step.stockCost, assignment, manifest), Objects::nonNull)
                .whenComplete((fenced, failure) -> {
                    logFailure(event.id, failure);
                    if (fenced == null || !world.getMinecraftServer().isServerRunning()
                            || runtime(world) != runtime || DimensionManager.getWorld(event.dimension) != world) return;
                    if (now(world) >= fenced.deadline || templates.get(event.template) != template
                            || !hasRequiredPhase(runtime.data(), step) || !stillAuthorized(runtime, world, fenced)
                            || world.getEntityFromUuid(vehicle.getUniqueID()) != vehicle
                            || !(transport ? McHeliGround.canStartTransport(vehicle, step.action.getVariant(), home)
                            : McHeliGround.canStartPatrol(vehicle, step.action.getVariant(), home))) {
                        commitExecution(runtime, fenced, () -> runtime.data().cancelUndispatchedEvent(fenced, now(world)))
                                .whenComplete((changed, problem) -> logFailure(event.id, problem));
                        return;
                    }
                    if (transport) McHeliTransport.start(vehicle, fenced);
                    else McHeliGround.startPatrol(vehicle, fenced.id);
                    update(runtime, fenced, fenced.observe());
                });
    }

    private boolean observeGround(SimulationRuntime runtime, WorldServer world, EventExecution event,
                                  EventTemplate template, EventTemplate.Step step, long now) {
        if (!event.assignedLauncher.startsWith("entity/")
                || !net.minecraftforge.fml.common.Loader.isModLoaded("mcheli")) return false;
        UUID vehicleId = UUID.fromString(event.assignedLauncher.substring("entity/".length()));
        SimulationData.Asset assignment = runtime.data().getAsset(vehicleId);
        if (assignment == null || assignment.status == SimulationData.AssetState.RETIRED
                || runtime.observedAssetDestruction(world, vehicleId)) {
            advance(runtime, world, event, template, step, false,
                    event.transport == null ? "patrol_vehicle_destroyed" : "transport_vehicle_destroyed", now);
            return true;
        }
        Entity vehicle = world.getEntityFromUuid(vehicleId);
        String result = vehicle == null ? "" : event.transport == null
                ? McHeliGround.patrolResult(vehicle, event.id) : McHeliTransport.result(vehicle, event.id);
        if (result.isEmpty()) return false;
        if ("returned".equals(result)) update(runtime, event, event.acceptReceipt(event.nativeId(0)));
        else advance(runtime, world, event, template, step, false, result, now);
        return true;
    }

    private void refundUnavailable(SimulationRuntime runtime, WorldServer world, EventExecution fenced,
                                   EventTemplate template, EventTemplate.Step step, String reason) {
        long now = now(world);
        long due = step.onUnavailable == null ? now
                : now + template.steps.get(step.onUnavailable).action.getDelayTicks();
        commitExecution(runtime, fenced, () -> runtime.data().declineEventDispatch(fenced, step.onUnavailable, due, reason))
                .whenComplete((changed, failure) -> logFailure(fenced.id, failure));
    }

    private void launch(SimulationRuntime runtime, WorldServer world, EventExecution execution,
                        EventTemplate template, EventTemplate.Step step, TargetSelector.Target target, Vec3d origin) {
        List<Entity> spawned = new ArrayList<>();
        java.util.function.Consumer<Entity> prepare = entity -> {
            if (spawned.size() >= execution.expectedReceipts) throw new IllegalStateException("Unexpected native entity");
            if (execution.containment != null) ContainedArtillery.prepare(world, execution, entity);
            entity.setUniqueId(execution.nativeId(spawned.size()));
            entity.getEntityData().setUniqueId(EXECUTION_TAG, execution.id);
            if (step.ownedHbmPad) HbmMissileDefense.recordOrigin(entity, execution.faction);
            spawned.add(entity);
        };
        try {
            if (step.ownedHbmPad) {
                if (!HbmMissileDefense.launch(world.getTileEntity(new BlockPos(origin)),
                        new BlockPos(target.getPosition()), step.action.getVariant(), prepare)) {
                    throw new EventSpawnException("Native pad launch or ammunition use was not verified");
                }
            } else {
                new MinecraftEventSpawner(prepare).spawn(world, step.action, target, origin);
            }
            if (spawned.size() != execution.expectedReceipts) throw new EventSpawnException("Incomplete native deployment");
            if (step.action.getSpawnType() == EventSpawnType.WARTECH_AIR_DEFENSE_NETWORK) {
                FactionCore.INSTANCE.getNetworkRegistry(world).registerNetwork(world, execution.nativeId(0), execution.faction,
                        step.action.getNetworkNodes(), step.action.getNetworkLinks(), spawned);
            }
            update(runtime, execution, execution.observe());
        } catch (EventSpawnException | ReflectiveOperationException | RuntimeException | LinkageError failure) {
            if (failure instanceof EventSpawnException && ((EventSpawnException) failure).launchObstructed
                    && spawned.isEmpty()) {
                refundUnavailable(runtime, world, execution, template, step, "recon_launch_obstructed");
                return;
            }
            spawned.forEach(Entity::setDead);
            LOGGER.warn("Native template event {} requires reconciliation", execution.id, failure);
            close(runtime, execution, EventExecution.Phase.RECONCILE_NEEDED, "native_dispatch_interrupted", now(world));
        }
    }

    private static boolean loaded(WorldServer world, BlockPos pos) {
        return pos.getY() >= 0 && pos.getY() < world.getHeight() && world.getWorldBorder().contains(pos)
                && world.isBlockLoaded(pos, false);
    }

    private static boolean hasWarImpactAssignment(EventExecution event) {
        com.rdp.militarycore.config.V3Profile profile = FactionCore.INSTANCE.getV3Profile();
        return profile != null && profile.structureCombat.assignments.containsKey(event.faction + "/" + event.template);
    }

    private static boolean protectedImpact(SimulationRuntime runtime, WorldServer world, EventExecution event,
                                           BlockPos destination) {
        if (!world.getWorldBorder().contains(destination)) return true;
        if (event.contact != null && event.contact.distanceSq(destination) > 128D * 128D) return true;
        SimulationData.Site site = runtime.data().findSite(event.dimension, destination);
        if (event.player != null) {
            PlayerIncident incident = runtime.data().getPlayerIncident(event.source);
            EntityPlayer subject = world.getPlayerEntityByUUID(event.player);
            if (incident == null || subject == null || subject.getPosition().distanceSq(destination) > 16D * 16D
                    || site != null && !site.id.equals(incident.site)) return true;
            return world.playerEntities.stream().anyMatch(player -> player != subject && player.isEntityAlive()
                    && !player.isSpectator() && player.getPosition().distanceSq(destination) < 32D * 32D);
        }
        return site != null && (!FactionCore.INSTANCE.areHostile(event.faction, site.owner)
                || site.owner.equals("rdp:civilian_settlements"))
                || world.playerEntities.stream().anyMatch(player -> player.isEntityAlive()
                    && !player.isSpectator() && player.getPosition().distanceSq(destination) < 32D * 32D);
    }

    private static boolean waitingForContact(SimulationRuntime runtime, WorldServer world, EventExecution event) {
        if (event.originSite == null) return false;
        SimulationData.Site origin = runtime.data().getSite(event.originSite);
        if (origin == null || !event.faction.equals(origin.owner) || !runtime.data().canUseSite(origin.id)) return false;
        Entity contact = world.getEntityFromUuid(event.contactEntity);
        boolean restoring = world.getMinecraftServer().getTickCounter() < CONTACT_RESTORE_TICKS;
        if (contact == null) return restoring || !loaded(world, event.contact);
        SimulationData.Asset saved = runtime.data().getAsset(event.contactEntity);
        return restoring && saved != null && saved.status != SimulationData.AssetState.RETIRED
                && contact.isEntityAlive() && origin.bounds.contains(contact.getPosition())
                && runtime.activeAsset(contact) == null;
    }

    private boolean stillAuthorized(SimulationRuntime runtime, WorldServer world, EventExecution event) {
        EventTemplate assigned = template(event);
        boolean counterstrike = assigned != null && (assigned.trigger == EventTemplate.Trigger.COUNTERSTRIKE
                || assigned.trigger == EventTemplate.Trigger.COUNTERSTRIKE_RECON);
        if (counterstrike && (FactionCore.INSTANCE.warfare() == null || !FactionCore.INSTANCE.warfare().tracking().authorizes(world,
                event.source, assigned.trigger == EventTemplate.Trigger.COUNTERSTRIKE_RECON, event.faction, event.contact))) return false;
        if (event.containment != null) {
            ContainedArtillery.Authority authority = contained.get(event.id);
            return assigned != null && authority != null && authority.permits(world, event.containment.bounds)
                    && eligibleProgression(runtime, assigned, authority);
        }
        if (assigned != null && assigned.trigger == EventTemplate.Trigger.WAR_FRONT
                && !runtime.war().authorizes(event.template, event.source, event.originSite, event.contactEntity, world)) {
            return false;
        }
        if (event.supplySite != null) {
            SimulationData.Site supply = runtime.data().getSite(event.supplySite);
            if (supply == null || !supply.owner.equals(event.faction) || !runtime.data().canUseSite(supply.id)) return false;
        }
        if (assigned != null && assigned.trigger == EventTemplate.Trigger.WAR_FRONT) return true;
        if (counterstrike) {
            SimulationData.Site home = runtime.data().getSite(event.originSite);
            return home != null && home.owner.equals(event.faction) && runtime.data().canUseSite(home.id)
                    && runtime.data().serviceAvailable(home.id) && StationedDefenseCrew.authorizes(world, home, null)
                    && (assigned.trigger == EventTemplate.Trigger.COUNTERSTRIKE_RECON || FactionCore.INSTANCE.warfare().weaponsFree(world, home));
        }
        if (event.originSite != null) {
            SimulationData.Site origin = runtime.data().getSite(event.originSite);
            if (origin == null || !origin.owner.equals(event.faction) || !runtime.data().canUseSite(origin.id)) {
                return false;
            }
            Entity contact = world.getEntityFromUuid(event.contactEntity);
            if (contact == null) return false;
            EventTemplate template = templates.get(event.template);
            return template != null && runtime.registeredSites().matchesEscalationContact(origin, contact)
                    && template.value.equals(runtime.registeredSites().escalationContactType(contact));
        }
        if (event.player == null) return true;
        PlayerIncident incident = runtime.data().getPlayerIncident(event.source);
        return incident != null && event.conflictRevision == runtime.data().playerConflict(event.player, event.faction).revision
                && runtime.registeredSites().permitsPlayerIncidentResponse(world, incident);
    }

    private void advance(SimulationRuntime runtime, WorldServer world, EventExecution event, EventTemplate template,
                         EventTemplate.Step step, boolean succeeded, String reason, long now) {
        String next = succeeded ? step.onSuccess : step.onUnavailable;
        if (succeeded && next != null && !hasRequiredPhase(runtime.data(), template.steps.get(next))
                && template.steps.get(next).onUnavailable == null) {
            update(runtime, event, event.close(EventExecution.Phase.COMPLETED, "stayed_local_progression_gate_closed", now));
            return;
        }
        if (next != null) {
            update(runtime, event, event.advance(next, now + template.steps.get(next).action.getDelayTicks(), reason));
        } else if (succeeded) {
            EventExecution completed = event.close(EventExecution.Phase.COMPLETED, reason, now);
            commitExecution(runtime, event, () -> runtime.data().reviseEvent(event, completed))
                    .whenComplete((changed, failure) -> {
                        logFailure(event.id, failure);
                        if (Boolean.TRUE.equals(changed) && event.containment == null) {
                            offer(EventTemplate.Trigger.NATIVE_OUTCOME, event.template, event.id, world,
                                    event.faction, null, null, now);
                        }
                    });
        } else {
            close(runtime, event, EventExecution.Phase.FAILED, reason, now);
        }
    }

    private static boolean hasStageCapacity(List<EventExecution> active, EventExecution candidate, EventTemplate.Step step) {
        return step.maxConcurrent == 0 || active.stream()
                .filter(other -> other.phase != EventExecution.Phase.QUEUED && other.template.equals(candidate.template)
                        && other.step.equals(candidate.step) && other.dimension == candidate.dimension)
                .count() < step.maxConcurrent;
    }

    private static boolean hasRequiredPhase(SimulationData data, EventTemplate.Step step) {
        if (step.requiredPhase == null) return true;
        int split = step.requiredPhase.indexOf(':');
        return step.requiredPhase.substring(split + 1)
                .equals(data.civilizationPhase(step.requiredPhase.substring(0, split)));
    }

    private static void close(SimulationRuntime runtime, EventExecution event, EventExecution.Phase phase,
                              String reason, long now) {
        update(runtime, event, event.close(phase, reason, now));
    }

    private static void update(SimulationRuntime runtime, EventExecution event, EventExecution revised) {
        commitExecution(runtime, event, () -> runtime.data().reviseEvent(event, revised))
                .whenComplete((changed, failure) -> {
                    logFailure(event.id, failure);
                    if (Boolean.TRUE.equals(changed)) LOGGER.info("Event {} {}/{} {} {}", event.id,
                            revised.template, revised.step, revised.phase, revised.detail);
                });
    }

    private static CompletableFuture<Boolean> commitExecution(
            SimulationRuntime runtime, EventExecution event, SimulationData.Mutation<Boolean> mutation) {
        return commitExecution(runtime, event, mutation, Boolean.TRUE::equals);
    }

    private static <T> CompletableFuture<T> commitExecution(
            SimulationRuntime runtime, EventExecution event, SimulationData.Mutation<T> mutation,
            Predicate<T> committed) {
        return runtime.submit(mutation).thenApply(result -> {
            if (!committed.test(result)) return result;
            EventExecution saved = runtime.data().getEventExecution(event.id);
            FactionCore core = FactionCore.INSTANCE;
            if (saved != null && core != null) {
                core.getEventBus().postObservation(new EventExecutionChangedEvent(saved),
                        failure -> LOGGER.warn("Event {} observer failed", saved.id, failure));
            }
            return result;
        });
    }

    private static void logFailure(UUID id, Throwable failure) {
        if (failure != null) LOGGER.error("Could not commit event {}", id, failure);
    }

    static long now(WorldServer world) {
        assert world.getMinecraftServer() != null;
        return world.getMinecraftServer().getWorld(0).getTotalWorldTime();
    }
}
