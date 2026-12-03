package com.rdp.militarycore.event;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.integration.HbmMissileDefense;
import com.rdp.militarycore.integration.WarTechProvider;
import com.rdp.militarycore.simulation.EventExecution;
import com.rdp.militarycore.simulation.MissionContract;
import net.minecraftforge.common.DimensionManager;
import com.rdp.militarycore.simulation.PlayerIncident;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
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
import java.util.UUID;

/** Advances template cursors on the server thread. Native dispatch follows an acknowledged save. */
final class LinkedEventRunner {
    static final String EXECUTION_TAG = "RdpEventExecution";
    private static final Logger LOGGER = LogManager.getLogger("rdp-military-core-events");
    private static final int MAX_PENDING = 128;
    private final Map<UUID, EventExecution> incoming = new LinkedHashMap<>();
    private final Map<UUID, UUID> impacts = new LinkedHashMap<>();
    private Map<String, EventTemplate> templates = Collections.emptyMap();

    void useTemplates(Map<String, EventTemplate> templates) {
        this.templates = templates;
    }

    void reset() {
        incoming.clear();
        impacts.clear();
    }

    List<String> ids() {
        return new ArrayList<>(templates.keySet());
    }

    private static SimulationRuntime runtime(WorldServer world) {
        FactionCore core = FactionCore.INSTANCE;
        SimulationRuntime runtime = core == null ? null : core.getSimulation();
        return runtime != null && runtime.belongsToServer(world) && runtime.isLoaded()
                && !runtime.data().requiresMigration() && runtime.data().getReadError() == null ? runtime : null;
    }

    void offer(EventTemplate.Trigger trigger, String value, UUID source, WorldServer world,
               String faction, BlockPos contact, UUID player, long observedAt) {
        SimulationRuntime runtime = runtime(world);
        if (runtime == null || observedAt < 0) return;
        long now = now(world);
        for (EventTemplate template : templates.values()) {
            if (!template.enabled || template.trigger != trigger
                    || !java.util.Objects.equals(template.value, value)
                    || world.provider.getDimension() != template.dimension
                    || (faction != null && !template.faction.equals(faction))
                    || incoming.size() >= MAX_PENDING) continue;
            long deadline = observedAt + template.timeoutTicks;
            if (now >= deadline || runtime.data().getEventExecution(EventExecution.identity(template.id, source)) != null) {
                continue;
            }
            long revision = player == null ? 0L : runtime.data().playerConflict(player, template.faction).revision;
            EventExecution execution = new EventExecution(source, template.id, template.revision, template.faction,
                    template.dimension, contact, player, revision, observedAt, deadline,
                    observedAt + template.first().action.getDelayTicks(), template.first().id);
            incoming.putIfAbsent(execution.id, execution);
        }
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
                && !protectedImpact(runtime, world, execution, entity.getPosition());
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
        SimulationData data = runtime.data();
        long now = now(world);
        boolean overworld = world.provider.getDimension() == 0;
        if (overworld && now % 100 == 0) recoverTriggers(data, now);
        if (overworld && admitOne(runtime, now)) return;

        List<EventExecution> active = new ArrayList<>(data.activeEventExecutions());
        active.sort(Comparator.comparingLong((EventExecution event) -> event.dueAt).thenComparing(event -> event.id));
        for (EventExecution event : active) {
            if (event.dimension != world.provider.getDimension()) {
                if (overworld && now >= event.deadline && DimensionManager.getWorld(event.dimension) == null) {
                    close(runtime, event, event.phase == EventExecution.Phase.QUEUED
                            ? EventExecution.Phase.EXPIRED : EventExecution.Phase.RECONCILE_NEEDED, "dimension_unloaded");
                    return;
                }
                continue;
            }
            EventTemplate template = templates.get(event.template);
            EventTemplate.Step step = template == null ? null : template.steps.get(event.step);
            if (template == null || !template.enabled || !template.revision.equals(event.revision) || step == null) {
                close(runtime, event, event.phase == EventExecution.Phase.QUEUED
                        ? EventExecution.Phase.CANCELLED : EventExecution.Phase.RECONCILE_NEEDED, "template_changed");
                return;
            }
            if (!stillAuthorized(runtime, world, event)) {
                close(runtime, event, event.phase == EventExecution.Phase.QUEUED
                        ? EventExecution.Phase.CANCELLED : EventExecution.Phase.RECONCILE_NEEDED, "authority_changed");
                return;
            }
            if (event.allReceipts()) {
                advance(runtime, world, event, template, step, true, "native_outcome_verified", now);
                return;
            }
            if (now >= event.deadline) {
                close(runtime, event, event.phase == EventExecution.Phase.QUEUED
                        ? EventExecution.Phase.EXPIRED : EventExecution.Phase.RECONCILE_NEEDED, "native_outcome_missing");
                return;
            }
            if (event.phase == EventExecution.Phase.QUEUED && now >= event.dueAt
                    && data.hasEventDispatchCapacity(event)) {
                dispatch(runtime, world, event, template, step, now);
                if (runtime.isWritePending()) return;
            } else if (step.outcome() == EventTemplate.Outcome.IMPACT) {
                for (int index = 0; index < event.expectedReceipts; index++) {
                    UUID entity = event.nativeId(index);
                    if (event.receipts.contains(entity) || !event.id.equals(impacts.get(entity))) continue;
                    runtime.submit(() -> data.reviseEvent(event, event.acceptReceipt(entity)))
                            .whenComplete((changed, failure) -> {
                                if (Boolean.TRUE.equals(changed)) impacts.remove(entity);
                                logFailure(event.id, failure);
                            });
                    return;
                }
            } else if (step.outcome() == EventTemplate.Outcome.DEPLOYED
                    && FactionCore.INSTANCE.getNetworkRegistry(world).getNetwork(event.id) != null) {
                for (int index = 0; index < event.expectedReceipts; index++) {
                    UUID entity = event.nativeId(index);
                    Entity node = world.getEntityFromUuid(entity);
                    if (event.receipts.contains(entity) || node == null || node.isDead
                            || !event.id.equals(node.getEntityData().getUniqueId(EXECUTION_TAG))) continue;
                    update(runtime, event, event.acceptReceipt(entity));
                    return;
                }
            }
        }
        if (world.provider.getDimension() == 0 && now % 100 == 0) {
            impacts.entrySet().removeIf(entry -> {
                EventExecution execution = data.getEventExecution(entry.getValue());
                return execution == null || execution.phase.terminal() || execution.receipts.contains(entry.getKey());
            });
        }
    }

    private boolean admitOne(SimulationRuntime runtime, long now) {
        incoming.values().removeIf(event -> now >= event.deadline || runtime.data().getEventExecution(event.id) != null);
        if (runtime.data().activeEventExecutions().size() >= MAX_PENDING || incoming.isEmpty()) return false;
        EventExecution event = incoming.values().stream()
                .max(Comparator.comparingInt(candidate -> runtime.data()
                        .eventExperienceWeight(candidate.faction, candidate.template, now))).get();
        runtime.submit(() -> runtime.data().scheduleEvent(event)).whenComplete((changed, failure) -> {
            if (failure == null) incoming.remove(event.id);
            logFailure(event.id, failure);
        });
        return true;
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
        ScheduledEventDefinition action = step.action;
        boolean hbm = action.getSpawnType() == EventSpawnType.HBM_MISSILE;
        if (step.outcome() == EventTemplate.Outcome.UNAVAILABLE || step.entityCount() > 16
                || !(hbm ? HbmMissileDefense.verified() : WarTechProvider.verified())) {
            advance(runtime, world, event, template, step, false, "native_capability_unavailable", now);
            return;
        }
        if (event.player != null && step.outcome() == EventTemplate.Outcome.IMPACT && !step.ownedHbmPad) {
            advance(runtime, world, event, template, step, false, "owned_launch_reservation_unavailable", now);
            return;
        }
        TargetSelector.Target target = event.player != null && step.ownedHbmPad
                ? TargetSelector.Target.coordinates(new Vec3d(event.contact))
                : TargetSelector.select(new MinecraftTargetWorld(world), action.getTargetQuery());
        if (target == null) return;
        Vec3d origin = action.getSpawnOrigin();
        if (action.getSpawnOriginMode() == ScheduledEventDefinition.SpawnOriginMode.NEAREST_CONFIGURED_RDUC_DEFENSE_SITE) {
            origin = runtime.registeredSites().resolveAirDefenseNetworkOrigin(world, target.getPosition(), event.faction);
            if (origin == null) return;
        }
        if (!loaded(world, new BlockPos(origin)) || !loaded(world, new BlockPos(target.getPosition()))) return;
        if (target.getEntityId() != null && world.getEntityFromUuid(target.getEntityId()) instanceof EntityPlayer) {
            advance(runtime, world, event, template, step, false, "player_target_requires_incident_reservation", now);
            return;
        }
        BlockPos destination = new BlockPos(target.getPosition());
        if (step.outcome() == EventTemplate.Outcome.IMPACT && protectedImpact(runtime, world, event, destination)) {
            advance(runtime, world, event, template, step, false, "protected_target", now);
            return;
        }
        SimulationData.Site supply = runtime.data().findSite(event.dimension, new BlockPos(origin));
        PlayerIncident incident = event.player == null ? null : runtime.data().getPlayerIncident(event.source);
        if (supply == null || !supply.owner.equals(event.faction) || !runtime.data().canUseSite(supply.id)
                || supply.stock < step.stockCost || incident != null && !incident.site.equals(supply.id)) {
            advance(runtime, world, event, template, step, false, "site_stock_unavailable", now);
            return;
        }
        if (step.ownedHbmPad && !HbmMissileDefense.genericPadReady(world.getTileEntity(new BlockPos(origin)))) {
            advance(runtime, world, event, template, step, false, "native_pad_unavailable", now);
            return;
        }
        Vec3d launch = origin;
        runtime.submit(() -> runtime.data().reserveEventDispatch(event, step.entityCount(), supply.id, step.stockCost))
                .whenComplete((fenced, failure) -> {
            logFailure(event.id, failure);
            if (fenced == null) return;
            if (!world.getMinecraftServer().isServerRunning() || runtime(world) != runtime
                    || DimensionManager.getWorld(event.dimension) != world) return;
            if (now(world) >= event.deadline || templates.get(event.template) != template
                    || !stillAuthorized(runtime, world, fenced)
                    || !loaded(world, new BlockPos(launch)) || !loaded(world, destination)
                    || step.ownedHbmPad && !HbmMissileDefense.genericPadReady(world.getTileEntity(new BlockPos(launch)))
                    || step.outcome() == EventTemplate.Outcome.IMPACT && protectedImpact(runtime, world, fenced, destination)) {
                runtime.submit(() -> runtime.data().cancelUndispatchedEvent(fenced, now(world)))
                        .whenComplete((changed, cancelFailure) -> logFailure(event.id, cancelFailure));
                return;
            }
            launch(runtime, world, fenced, step, target, launch);
        });
    }

    private void launch(SimulationRuntime runtime, WorldServer world, EventExecution execution,
                        EventTemplate.Step step, TargetSelector.Target target, Vec3d origin) {
        List<Entity> spawned = new ArrayList<>();
        java.util.function.Consumer<Entity> prepare = entity -> {
            if (spawned.size() >= execution.expectedReceipts) throw new IllegalStateException("Unexpected native entity");
            entity.setUniqueId(execution.nativeId(spawned.size()));
            entity.getEntityData().setUniqueId(EXECUTION_TAG, execution.id);
            spawned.add(entity);
        };
        try {
            if (step.ownedHbmPad) {
                if (!HbmMissileDefense.launchGeneric(world.getTileEntity(new BlockPos(origin)),
                        new BlockPos(target.getPosition()), prepare)) {
                    throw new EventSpawnException("Native pad launch or ammunition use was not verified");
                }
            } else {
                new MinecraftEventSpawner(prepare).spawn(world, step.action, target, origin);
            }
            if (spawned.size() != execution.expectedReceipts) throw new EventSpawnException("Incomplete native deployment");
            if (step.outcome() == EventTemplate.Outcome.DEPLOYED) {
                FactionCore.INSTANCE.getNetworkRegistry(world).registerNetwork(world, execution.id, execution.faction,
                        step.action.getNetworkNodes(), step.action.getNetworkLinks(), spawned);
            }
            update(runtime, execution, execution.observe());
        } catch (EventSpawnException | ReflectiveOperationException | RuntimeException | LinkageError failure) {
            spawned.forEach(Entity::setDead);
            LOGGER.warn("Native template event {} requires reconciliation", execution.id, failure);
            close(runtime, execution, EventExecution.Phase.RECONCILE_NEEDED, "native_dispatch_interrupted");
        }
    }

    private static boolean loaded(WorldServer world, BlockPos pos) {
        return pos.getY() >= 0 && pos.getY() < world.getHeight() && world.getWorldBorder().contains(pos)
                && world.isBlockLoaded(pos, false);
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
                || site.owner.equals("rdp:civilian_settlements"));
    }

    private static boolean stillAuthorized(SimulationRuntime runtime, WorldServer world, EventExecution event) {
        if (event.supplySite != null) {
            SimulationData.Site supply = runtime.data().getSite(event.supplySite);
            if (supply == null || !supply.owner.equals(event.faction) || !runtime.data().canUseSite(supply.id)) return false;
        }
        if (event.player == null) return true;
        PlayerIncident incident = runtime.data().getPlayerIncident(event.source);
        return incident != null && event.conflictRevision == runtime.data().playerConflict(event.player, event.faction).revision
                && runtime.registeredSites().permitsPlayerIncidentResponse(world, incident);
    }

    private void advance(SimulationRuntime runtime, WorldServer world, EventExecution event, EventTemplate template,
                         EventTemplate.Step step, boolean succeeded, String reason, long now) {
        String next = succeeded ? step.onSuccess : step.onUnavailable;
        if (next != null) {
            update(runtime, event, event.advance(next, now + template.steps.get(next).action.getDelayTicks(), reason));
        } else if (succeeded) {
            runtime.submit(() -> runtime.data().reviseEvent(event, event.close(EventExecution.Phase.COMPLETED, reason, now)))
                    .whenComplete((changed, failure) -> {
                        logFailure(event.id, failure);
                        if (Boolean.TRUE.equals(changed)) {
                            offer(EventTemplate.Trigger.NATIVE_OUTCOME, event.template, event.id, world,
                                    event.faction, null, null, now);
                        }
                    });
        } else {
            close(runtime, event, EventExecution.Phase.FAILED, reason);
        }
    }

    private static void close(SimulationRuntime runtime, EventExecution event, EventExecution.Phase phase, String reason) {
        update(runtime, event, event.close(phase, reason));
    }

    private static void update(SimulationRuntime runtime, EventExecution event, EventExecution revised) {
        runtime.submit(() -> runtime.data().reviseEvent(event, revised))
                .whenComplete((changed, failure) -> logFailure(event.id, failure));
    }

    private static void logFailure(UUID id, Throwable failure) {
        if (failure != null) LOGGER.error("Could not commit event {}", id, failure);
    }

    static long now(WorldServer world) {
        return world.getMinecraftServer().getWorld(0).getTotalWorldTime();
    }
}
