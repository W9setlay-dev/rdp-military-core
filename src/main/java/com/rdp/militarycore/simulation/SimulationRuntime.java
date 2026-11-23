package com.rdp.militarycore.simulation;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.faction.FactionIds;
import com.rdp.militarycore.ai.squad.SquadRecord;
import com.rdp.militarycore.ai.actor.ActorLoss;
import com.rdp.militarycore.claims.SiteAction;
import com.rdp.militarycore.ai.actor.ActorTaskArbiter;
import com.rdp.militarycore.ai.actor.FactionActorRecord;
import com.rdp.militarycore.ai.actor.RoutineSchedule;
import com.rdp.militarycore.ai.config.AiDirectorConfig;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingSetAttackTargetEvent;
import com.rdp.militarycore.ai.actor.SpawnProvenance;
import com.rdp.militarycore.ai.adapters.NativeActorProviders;
import com.rdp.militarycore.ai.adapters.ProviderArchive;
import com.rdp.militarycore.config.V2ConfigLoader;
import com.rdp.militarycore.integration.StructurePlacementBridge;
import com.rdp.militarycore.integration.McHeliVehicleProvider;
import com.rdp.militarycore.integration.RegisteredSites;
import com.rdp.militarycore.integration.CivilizationPhaseBridge;
import com.rdp.militarycore.events.CivilizationPhaseAdvanceEvent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.EntityDamageSourceIndirect;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.Queue;
import net.minecraft.entity.EntityList;
import net.minecraft.util.ResourceLocation;

/** Owns one simulation store for a server session, including all dimensions. */
public final class SimulationRuntime {
    public static final String DEPLOYMENT_REVISION_TAG = "RdpDeploymentRevision";
    private static final Logger LOGGER = LogManager.getLogger("rdp_military_simulation");
    private final MinecraftServer server;
    private SimulationData data;
    private MilitaryResourceData resources;
    private final V2ConfigLoader config;
    private final ActorTaskArbiter actorTasks = new ActorTaskArbiter();
    private final DecisionDirector decisions = new DecisionDirector(this);
    private AiDirectorConfig aiConfig;
    private final StructurePlacementBridge placement;
    private final RegisteredSites registeredSites;
    private final CivilizationPhaseBridge civilization = new CivilizationPhaseBridge();
    private final Map<UUID, Entity> loadedAssets = new HashMap<>();
    private final Map<UUID, Entity> pendingJoins = new LinkedHashMap<>();
    private final Map<UUID, Integer> absences = new LinkedHashMap<>();
    private final Map<UUID, Integer> deaths = new LinkedHashMap<>();
    private final Map<UUID, PendingDeath> pendingDeaths = new LinkedHashMap<>();
    private final Map<UUID, ActorLoss> actorLosses = new HashMap<>();
    private final ExecutorService writer = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "Military snapshot writer");
        thread.setDaemon(true);
        return thread;
    });
    private final NativeActorProviders actorProviders = new NativeActorProviders(writer);
    private final CompletableFuture<Boolean> repairProvider;
    private final Queue<Runnable> acknowledgments = new ConcurrentLinkedQueue<>();

    public SimulationRuntime(MinecraftServer server, V2ConfigLoader config, java.nio.file.Path aiConfigPath) {
        this.server = server;
        this.config = config;
        placement = new StructurePlacementBridge();
        registeredSites = new RegisteredSites(this, aiConfigPath.getParent());
        java.nio.file.Path rewriter = ProviderArchive.sourceOf("rdpchunkrewriter");
        repairProvider = CompletableFuture.supplyAsync(() -> ProviderArchive.matches(rewriter,
                "0012990e0a9f27059012259718005cf3328af68cf4599a3f1f728421a5a2317d"), writer);
    }

    public void publishAiConfig(AiDirectorConfig candidate) {
        requireServerThread();
        aiConfig = candidate;
    }

    public boolean isRepairProviderVerified() {
        return repairProvider.getNow(false);
    }

    public boolean hasRoutineRole(String role) {
        return aiConfig != null && aiConfig.roles.containsKey(role);
    }

    public String aiConfigStatus() {
        return aiConfig == null ? "AI config unavailable" : "AI config revision " + aiConfig.revision;
    }

    public String actorTaskStatus(UUID id) {
        return actorTasks.status(id);
    }

    public boolean isVerifiedCustomNpc(Entity entity) {
        requireServerThread();
        return actorProviders.isVerifiedCustomNpc(entity);
    }

    public boolean hasAuthorizedCombatTarget(UUID actor, Entity target) {
        requireServerThread();
        return decisions.isAuthorizedTarget(actor, target);
    }

    public String customNpcMobilityStatus(UUID id) {
        requireServerThread();
        requireCustomNpcAsset(id);
        EntityLiving entity = loadedActor(id);
        if (entity == null) return "CustomNPC is unloaded; mobility is saved with its NPC data";
        if (!actorProviders.isVerifiedCustomNpc(entity)) {
            throw new IllegalStateException("CustomNPC provider fingerprint is not verified");
        }
        return actorProviders.mobilityStatus(entity);
    }

    public String setCustomNpcJetpackFlight(UUID id, boolean enabled) {
        requireServerThread();
        SimulationData.Asset asset = requireCustomNpcAsset(id);
        EntityLiving entity = loadedActor(id);
        if (entity == null) throw new IllegalArgumentException("CustomNPC actor must be loaded");
        if (!actorProviders.isVerifiedCustomNpc(entity)) {
            throw new IllegalStateException("CustomNPC provider fingerprint is not verified");
        }
        if (enabled) {
            SimulationData.Site site = data.getSite(asset.siteId);
            if (site == null || !data.canUseSite(site.id) || !asset.owner.equals(site.owner)
                    || entity.dimension != asset.dimension || !site.bounds.contains(entity.getPosition())) {
                throw new IllegalArgumentException("Jetpack flight requires the actor inside its operating home site");
            }
        }
        actorTasks.navigationChanged(entity);
        return actorProviders.setJetpackFlight(entity, enabled);
    }

    private SimulationData.Asset requireCustomNpcAsset(UUID id) {
        SimulationData.Asset asset = data.getAsset(id);
        if (asset == null || data.getActor(id) == null || asset.status == SimulationData.AssetState.RETIRED
                || !"customnpcs:customnpc".equals(asset.registryId)) {
            throw new IllegalArgumentException("Mobility requires an enrolled CustomNPC actor");
        }
        return asset;
    }

    public java.util.List<String> factionCapacity(String faction) {
        requireServerThread();
        String id = FactionIds.campaignOwnerForMilitary(faction);
        if (!id.startsWith("rdp:") || config.current() == null || !config.current().factions.containsKey(id.substring(4))) {
            throw new IllegalArgumentException("Unknown configured faction " + faction);
        }
        return FactionCapacity.inspect(data, id, server.getWorld(0).getTotalWorldTime(),
                actor -> loadedActor(actor) != null, this::checkpointServiceReady);
    }

    public SimulationData data() {
        requireServerThread();
        return data;
    }

    public MilitaryResourceData resources() {
        requireServerThread();
        if (resources == null || !resources.isReadable()) {
            throw new IllegalStateException("Military resource data is unavailable or requires recovery");
        }
        return resources;
    }

    public String territoryOwner(WorldServer world, BlockPos position) {
        requireServerThread();
        return TerritoryRegistry.get(world).ownerAt(world, position);
    }

    public boolean isLoaded() {
        return data != null;
    }

    public boolean isWritePending() {
        return data != null && data.isWritePending();
    }

    public <T> CompletableFuture<T> submit(SimulationData.Mutation<T> mutation) {
        requireServerThread();
        return data.submit(mutation, writer, acknowledgments::add);
    }

    public void publishCivilizationPhaseAdvance(CivilizationPhaseAdvanceEvent event) {
        requireServerThread();
        FactionCore.INSTANCE.getEventBus().post(event);
    }

    public CompletableFuture<Boolean> applyMigration() {
        requireServerThread();
        return data.submitMigration(writer, acknowledgments::add);
    }

    public void stop() {
        writer.shutdown();
        try {
            if (!writer.awaitTermination(15, java.util.concurrent.TimeUnit.SECONDS)) {
                LOGGER.error("Military snapshot writer did not finish within shutdown budget");
                return;
            }
            publishAcknowledgments();
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
        }
    }

    private void publishAcknowledgments() {
        Runnable command;
        while ((command = acknowledgments.poll()) != null) command.run();
    }

    public CompletableFuture<Boolean> bindLoadedAsset(Entity entity, UUID site, String role, UUID operator) {
        requireServerThread();
        ResourceLocation type = EntityList.getKey(entity);
        if (!belongsToServer(entity.world) || !isPresent(entity) || entity.isDead || type == null) {
            throw new IllegalArgumentException("Entity must be a live registered instance in the server UUID map");
        }
        UUID id = entity.getUniqueID();
        int dimension = entity.dimension;
        verifyDeployment(entity);
        CompletableFuture<Boolean> receipt = submit(
                () -> data.bindAsset(id, site, dimension, type.toString(), role, operator));
        receipt.thenAccept(bound -> {
            if (!bound) return;
            if (entity.isDead) {
                deaths.put(id, dimension);
            } else if (isPresent(entity)) {
                pendingJoins.putIfAbsent(id, entity);
            } else {
                absences.put(id, dimension);
            }
        });
        return receipt;
    }

    public CompletableFuture<Boolean> enrollLoadedAircraft(Entity entity, UUID siteId, String role, UUID operator) {
        requireServerThread();
        SimulationData.Site site = data.getSite(siteId);
        ResourceLocation type = EntityList.getKey(entity);
        if (!belongsToServer(entity.world) || !isPresent(entity) || entity.isDead || type == null
                || site == null || !site.bounds.contains(entity.getPosition())) {
            throw new IllegalArgumentException("Choose a live registered McHeli aircraft inside an operating site");
        }
        String hash = McHeliVehicleProvider.verifiedHash(entity);
        if (hash == null) {
            throw new IllegalArgumentException("McHeli aircraft class or provider archive is not verified");
        }
        UUID id = entity.getUniqueID();
        int dimension = entity.dimension;
        verifyDeployment(entity);
        CompletableFuture<Boolean> receipt = submit(() -> data.bindVehicleAsset(id, siteId, dimension,
                type.toString(), role, operator, McHeliVehicleProvider.PROVIDER_CLASS, hash));
        receipt.thenAccept(bound -> {
            if (!bound) return;
            if (entity.isDead) {
                deaths.put(id, dimension);
            } else if (isPresent(entity)) {
                pendingJoins.putIfAbsent(id, entity);
            } else {
                absences.put(id, dimension);
            }
        });
        return receipt;
    }

    public String vehicleStatus(UUID id) {
        requireServerThread();
        SimulationData.Asset asset = data.getAsset(id);
        SimulationData.VehicleOrderRecord order = data.getVehicleOrder(id);
        if (asset == null || order == null) {
            return asset == null ? "No Military vehicle record for " + id
                    : "Entity is not enrolled as a McHeli vehicle";
        }
        Entity entity = loadedAssets.get(id);
        boolean loaded = entity != null && isPresent(entity) && !entity.isDead;
        boolean providerMatches = loaded && order.providerClass.equals(McHeliVehicleProvider.PROVIDER_CLASS)
                && order.providerSha256.equals(McHeliVehicleProvider.verifiedHash(entity));
        return id + " " + asset.registryId + " " + asset.owner + " " + asset.role + " "
                + asset.status + " order=" + order.state + " dimension=" + asset.dimension
                + " loaded=" + loaded + " provider=" + order.providerClass + " sha256=" + order.providerSha256
                + " current=" + (!loaded ? "unloaded" : providerMatches ? "verified" : "mismatch")
                + (providerMatches ? com.rdp.militarycore.integration.McHeliGround.status(entity) : "");
    }

    public String actorProviderStatus() {
        return actorProviders.describe();
    }

    public CompletableFuture<UUID> enrollLoadedActor(Entity entity, UUID siteId, String faction,
                                                    String role, UUID operator) {
        requireServerThread();
        SimulationData.Site site = data.getSite(siteId);
        ResourceLocation type = EntityList.getKey(entity);
        if (!belongsToServer(entity.world) || !isPresent(entity) || entity.isDead || type == null
                || site == null || !site.bounds.contains(entity.getPosition())) {
            throw new IllegalArgumentException("Choose a live registered native actor inside the site");
        }
        String hash = actorProviders.verifiedHash(entity);
        if (hash == null) throw new IllegalArgumentException("Native actor provider is unavailable or unverified");
        return enrollActor(entity, siteId, faction, role, UUID.randomUUID(), operator, hash, null);
    }

    public CompletableFuture<UUID> enrollRosterActor(Entity entity, UUID siteId, String faction,
                                                    String role, UUID receiptId, UUID operator, RoutineSchedule schedule) {
        String hash = actorProviders.verifiedHash(entity);
        if (hash == null || !isPresent(entity) || entity.isDead || !belongsToServer(entity.world)) {
            throw new IllegalArgumentException("Native roster actor is not verified in the world");
        }
        return enrollActor(entity, siteId, faction, role, receiptId, operator, hash, schedule);
    }

    private CompletableFuture<UUID> enrollActor(Entity entity, UUID siteId, String faction,
                                               String role, UUID receiptId, UUID operator, String hash,
                                               RoutineSchedule schedule) {
        UUID id = entity.getUniqueID();
        int dimension = entity.dimension;
        ResourceLocation type = EntityList.getKey(entity);
        if (type == null) throw new IllegalArgumentException("Unregistered roster entity");
        verifyDeployment(entity);
        SpawnProvenance provenance = new SpawnProvenance(receiptId, operator, entity.getClass().getName(), hash);
        CompletableFuture<UUID> receipt = submit(
                () -> data.enrollActor(id, siteId, dimension, type.toString(), faction, role, provenance, schedule));
        receipt.thenAccept(ignored -> {
            if (entity.isDead) deaths.put(id, dimension);
            else if (isPresent(entity)) pendingJoins.putIfAbsent(id, entity);
            else absences.put(id, dimension);
        });
        return receipt;
    }

    private void verifyDeployment(Entity entity) {
        SimulationData.Asset existing = data.getAsset(entity.getUniqueID());
        if (existing != null && existing.deploymentRevision != null && !existing.deploymentRevision.equals(
                entity.getEntityData().getUniqueId(DEPLOYMENT_REVISION_TAG))) {
            throw new IllegalArgumentException("Loaded entity does not match the pending deployment receipt");
        }
    }

    public boolean isActorLoaded(UUID id) {
        Entity entity = loadedAssets.get(id);
        return entity != null && isPresent(entity) && !entity.isDead;
    }

    public boolean hasActiveActorsAtSite(UUID siteId) {
        requireServerThread();
        SimulationData.Site site = data == null ? null : data.getSite(Objects.requireNonNull(siteId, "siteId"));
        if (site == null || !data.canUseSite(site.id)) return false;
        for (UUID assetId : loadedAssets.keySet()) {
            SimulationData.Asset asset = data.getAsset(assetId);
            if (asset == null) continue;
            if (!site.id.equals(asset.siteId) || !site.owner.equals(asset.owner)
                    || asset.dimension != site.bounds.dimension || asset.status != SimulationData.AssetState.ACTIVE
                    || data.getActor(asset.id) == null) {
                continue;
            }
            EntityLiving actor = loadedActor(asset.id);
            if (actor != null && actor.dimension == site.bounds.dimension
                    && site.bounds.contains(actor.getPosition())) return true;
        }
        return false;
    }

    public SimulationData.Asset activeAsset(Entity entity) {
        requireServerThread();
        if (data == null || !isPresent(entity) || loadedAssets.get(entity.getUniqueID()) != entity) return null;
        SimulationData.Asset asset = data.getAsset(entity.getUniqueID());
        return asset != null && asset.status == SimulationData.AssetState.ACTIVE ? asset : null;
    }

    EntityLiving loadedActor(UUID id) {
        Entity entity = loadedAssets.get(id);
        return entity instanceof EntityLiving && !entity.isDead && activeAsset(entity) != null
                && data.getActor(id) != null
                && data.getActor(id).provenance.providerSha256.equals(actorProviders.verifiedHash(entity))
                ? (EntityLiving) entity : null;
    }

    WorldServer checkpointWorld(int dimension) {
        WorldServer world = net.minecraftforge.common.DimensionManager.getWorld(dimension);
        return world != null && belongsToServer(world) ? world : null;
    }

    public CompletableFuture<Boolean> stageCheckpoint(UUID site, UUID defender, UUID challenger,
                                                       BlockPos objective, BlockPos relay,
                                                       BlockPos defensePost, BlockPos challengePost) {
        requireServerThread();
        SimulationData.Site location = data.getSite(site);
        if (location == null || aiConfig == null) throw new IllegalArgumentException("Unknown site or unavailable AI profile");
        WorldServer world = checkpointWorld(location.bounds.dimension);
        if (world == null || !location.bounds.contains(objective.down()) || !location.bounds.contains(relay)
                || !world.isBlockLoaded(objective.down(), false) || !world.isBlockLoaded(relay, false)
                || world.isAirBlock(objective.down()) || world.isAirBlock(relay)) {
            throw new IllegalArgumentException("Checkpoint requires loaded control and relay blocks inside the site");
        }
        CheckpointRecord record = new CheckpointRecord(site, defender, challenger, location.bounds.dimension,
                objective, relay, defensePost, challengePost, DecisionDirector.blockId(world, objective.down()),
                DecisionDirector.blockId(world, relay), aiConfig.revision, server.getWorld(0).getTotalWorldTime());
        return submit(() -> data.stageCheckpoint(record));
    }

    public String checkpointStatus(CheckpointRecord checkpoint) {
        return decisions.status(checkpoint);
    }

    public String checkpointBriefing(EntityPlayerMP player, BlockPos console) {
        if (data == null || player instanceof FakePlayer || player.isSpectator()) return null;
        WorldServer world = player.getServerWorld();
        SimulationData.Site site = data.findSite(world.provider.getDimension(), console);
        CheckpointRecord row = site == null ? null : data.getCheckpoint(site.id);
        if (row == null || !row.relay.equals(console) || player.getDistanceSqToCenter(console) > 36) return null;
        String denial = FactionCore.INSTANCE.getSiteAuthorization().denial(player, world, console, SiteAction.USE_NETWORK);
        if (denial != null) return denial;
        String owner = FactionIds.RDUC.equals(site.owner) ? "RDUC" : "rdp:chaos_insurgency".equals(site.owner)
                ? "Chaos Insurgency" : site.owner;
        return owner + " checkpoint relay online. " + (row.phase == CheckpointRecord.Phase.COMPLETE
                ? "Supply handover confirmed." : "Crossing services available.");
    }

    public boolean checkpointServiceReady(UUID site) {
        CheckpointRecord row = data.getCheckpoint(site);
        if (row == null) return true;
        WorldServer world = checkpointWorld(row.dimension);
        return world != null && checkpointServiceReady(world, site);
    }

    public boolean checkpointServiceReady(WorldServer world, UUID site) {
        CheckpointRecord row = data.getCheckpoint(site);
        if (row == null) return true;
        SquadRecord owner = data.getSquad(row.challenger);
        return owner != null && owner.faction.equals(data.getSite(site).owner) && DecisionDirector.serviceReady(world, row);
    }

    public boolean isCheckpointRelay(WorldServer world, BlockPos pos) {
        if (data == null || data.getReadError() != null) return false;
        SimulationData.Site site = data.findSite(world.provider.getDimension(), pos);
        CheckpointRecord row = site == null ? null : data.getCheckpoint(site.id);
        return row != null && row.relay.equals(pos);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onCheckpointTarget(LivingSetAttackTargetEvent event) {
        EntityLivingBase actor = event.getEntityLiving();
        if (data != null && actor instanceof EntityLiving && belongsToServer(actor.world)
                && server.isCallingFromMinecraftThread() && event.getTarget() != null
                && decisions.deniesTarget(actor, event.getTarget())) {
            ((EntityLiving) actor).setAttackTarget(null);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onCheckpointAttack(LivingAttackEvent event) {
        if (data != null && belongsToServer(event.getEntityLiving().world) && server.isCallingFromMinecraftThread()
                && decisions.deniesImpact(event.getSource().getTrueSource(), event.getEntityLiving())) {
            event.setCanceled(true);
        }
    }

    public boolean permitsCheckpointGunfire(Entity victim, DamageSource shot) {
        return data != null && belongsToServer(victim.world) && server.isCallingFromMinecraftThread()
                && "techguns.damagesystem.TGDamageSource".equals(shot.getClass().getName())
                && verifiedActorHash(victim) != null
                && shot.getTrueSource() != null && verifiedActorHash(shot.getTrueSource()) != null
                && decisions.permitsCombat(shot.getTrueSource(), victim);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onCheckpointDamage(LivingDamageEvent event) {
        if (data != null && !event.isCanceled() && event.getAmount() > 0
                && "techguns.damagesystem.TGDamageSource".equals(event.getSource().getClass().getName())
                && belongsToServer(event.getEntityLiving().world)
                && server.isCallingFromMinecraftThread()) {
            decisions.observeDamage(event.getSource().getTrueSource(), event.getEntityLiving(),
                    server.getWorld(0).getTotalWorldTime());
        }
    }

    public RegisteredSites registeredSites() { return registeredSites; }

    public String verifiedActorHash(Entity entity) { return actorProviders.verifiedHash(entity); }

    public void receiveActorReport(UUID recipient, UUID subject, net.minecraft.util.math.BlockPos position, long expires) {
        actorTasks.report(recipient, subject, position, expires);
    }

    public String placementHealth() {
        return placement.health() + "; " + registeredSites.status();
    }

    public String civilizationHealth() {
        return civilization.health();
    }

    @SubscribeEvent
    public void onWorldLoad(WorldEvent.Load event) {
        if (data == null && belongsToServer(event.getWorld())
                && event.getWorld().provider.getDimension() == 0) {
            data = new SimulationData(new DurableSimulationFile(
                    event.getWorld().getSaveHandler().getWorldDirectory().toPath()), config::current);
            resources = MilitaryResourceData.get((WorldServer) event.getWorld());
            if (data.getReadError() == null) {
                LOGGER.info("Opened military simulation before overworld chunk loading");
            }
        }
    }

    @SubscribeEvent
    public void onWorldTick(TickEvent.WorldTickEvent event) {
        if (data != null && !data.isWritePending()
                && event.phase == TickEvent.Phase.END && belongsToServer(event.world)) {
            placement.tick((WorldServer) event.world, this, config.current());
            if (!data.isWritePending()) registeredSites.tick((WorldServer) event.world);
            if (!data.isWritePending()) civilization.tick((WorldServer) event.world, this);
        }
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (data == null || event.phase != TickEvent.Phase.END || !server.isCallingFromMinecraftThread()) {
            return;
        }
        publishAcknowledgments();
        if (data.requiresMigration() || data.getReadError() != null) return;
        confirmNativeDeaths();
        long tick = server.getWorld(0).getTotalWorldTime();
        if (resources != null && resources.isReadable()) {
            long produced = resources.advance(tick, data);
            if (produced > 0) LOGGER.debug("Advanced {} abstract strategic resource units", produced);
        }
        if (aiConfig != null) actorTasks.assignments(decisions.tick(tick));
        actorTasks.tick(data, aiConfig, tick);
        if (data.isWritePending() || !actorProviders.isReady()) return;
        Map<UUID, Entity> joins = new LinkedHashMap<>();
        Map<UUID, Integer> active = new LinkedHashMap<>();
        pendingJoins.entrySet().stream().limit(32).forEach(row -> {
            joins.put(row.getKey(), row.getValue());
            if (isPresent(row.getValue()) && !row.getValue().isDead) {
                active.put(row.getKey(), row.getValue().dimension);
            }
        });
        Map<UUID, Integer> unloaded = takeObservations(absences);
        Map<UUID, Integer> retired = takeObservations(deaths);
        if (joins.isEmpty() && unloaded.isEmpty() && retired.isEmpty()) return;
        Map<UUID, ActorLoss> verifiedLosses = new HashMap<>();
        retired.keySet().forEach(id -> {
            ActorLoss loss = actorLosses.get(id);
            if (loss != null) verifiedLosses.put(id, loss);
        });
        submit(() -> data.reconcileAssets(active, unloaded, retired, verifiedLosses)).thenAccept(changes -> {
            joins.forEach((id, entity) -> {
                pendingJoins.remove(id, entity);
                if (active.containsKey(id) && !retired.containsKey(id) && isPresent(entity) && !entity.isDead) {
                    loadedAssets.put(id, entity);
                    FactionActorRecord actor = data.getActor(id);
                    if (actor != null && entity instanceof EntityLiving
                            && actor.provenance.providerSha256.equals(actorProviders.verifiedHash(entity))) {
                        try {
                            actorProviders.reconcileJetpackFlight(entity);
                        } catch (RuntimeException failure) {
                            LOGGER.error("Could not restore CustomNPC flight mode for actor {}", id, failure);
                        }
                        actorTasks.track((EntityLiving) entity, actorProviders.nativeBusy(entity));
                    }
                } else if (active.containsKey(id) && !retired.containsKey(id)) {
                    absences.put(id, active.get(id));
                }
            });
            unloaded.forEach((id, dimension) -> absences.remove(id, dimension));
            retired.forEach((id, dimension) -> deaths.remove(id, dimension));
            verifiedLosses.forEach((id, evidence) -> actorLosses.remove(id, evidence));
        });
    }

    private static Map<UUID, Integer> takeObservations(Map<UUID, Integer> source) {
        Map<UUID, Integer> batch = new LinkedHashMap<>();
        source.entrySet().stream().limit(32).forEach(row -> batch.put(row.getKey(), row.getValue()));
        return batch;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onEntityJoin(EntityJoinWorldEvent event) {
        if (data != null && belongsToServer(event.getWorld())) {
            Entity entity = event.getEntity();
            SimulationData.Asset asset = data.getAsset(entity.getUniqueID());
            if (asset == null) {
                return;
            }
            Entity prior = loadedAssets.get(asset.id);
            Entity pending = pendingJoins.get(asset.id);
            ResourceLocation type = EntityList.getKey(entity);
            if (asset.status == SimulationData.AssetState.RETIRED
                    || (asset.registryId != null && !asset.registryId.equals(String.valueOf(type)))
                    || (asset.deploymentRevision != null && (asset.status == SimulationData.AssetState.PREPARED
                    || !asset.deploymentRevision.equals(entity.getEntityData().getUniqueId(DEPLOYMENT_REVISION_TAG))))
                    || actorClassMismatch(asset.id, entity)
                    || conflictsWithLoadedEntity(entity, prior)
                    || conflictsWithLoadedEntity(entity, pending)) {
                event.setCanceled(true);
                LOGGER.warn("Rejected duplicate or retired military asset {} in dimension {}", asset.id,
                        entity.dimension);
                return;
            }
            if (asset.deploymentRevision != null && asset.owner == null) return;
            if (asset.status == SimulationData.AssetState.RESERVED
                    && entity.getEntityData().hasUniqueId("RdpRcSite")) return;
            pendingJoins.put(asset.id, entity);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onLivingDeath(LivingDeathEvent event) {
        EntityLivingBase entity = event.getEntityLiving();
        if (data != null && server.isCallingFromMinecraftThread() && belongsToServer(entity.world) && isPresent(entity)
                && data.getAsset(entity.getUniqueID()) != null
                && !actorClassMismatch(entity.getUniqueID(), entity)
                && !conflictsWithLoadedEntity(entity, loadedAssets.get(entity.getUniqueID()))) {
            ActorLoss evidence = data.getActor(entity.getUniqueID()) == null ? null
                    : loss(entity, event.getSource(), server.getWorld(0).getTotalWorldTime());
            pendingDeaths.put(entity.getUniqueID(), new PendingDeath(event, entity.dimension, evidence));
        }
    }

    private void confirmNativeDeaths() {
        java.util.Iterator<Map.Entry<UUID, PendingDeath>> entries = pendingDeaths.entrySet().iterator();
        for (int remaining = 32; remaining > 0 && entries.hasNext(); remaining--) {
            Map.Entry<UUID, PendingDeath> entry = entries.next();
            UUID id = entry.getKey();
            PendingDeath death = entry.getValue();
            entries.remove();
            EntityLivingBase entity = death.event.getEntityLiving();
            if (death.event.isCanceled() || entity.getHealth() > 0 || entity.isEntityAlive()
                    || conflictsWithLoadedEntity(entity, loadedAssets.get(id))) continue;
            deaths.put(id, death.dimension);
            if (death.evidence != null) actorLosses.put(id, death.evidence);
            loadedAssets.remove(id, entity);
            pendingJoins.remove(id, entity);
            actorTasks.remove(entity);
        }
    }

    private static ActorLoss loss(EntityLivingBase actor, DamageSource damage, long tick) {
        Entity immediate = damage.getImmediateSource();
        Entity source = damage.getTrueSource();
        String cause = damage.getDamageType();
        UUID author = null;
        ActorLoss.Attribution attribution = ActorLoss.Attribution.UNKNOWN;
        if (source instanceof EntityLivingBase && !(source instanceof FakePlayer) && !damage.isExplosion()
                && !damage.isMagicDamage()) {
            if (damage.getClass() == EntityDamageSource.class && source == immediate
                    && ("mob".equals(cause) || "player".equals(cause))) {
                attribution = ActorLoss.Attribution.DIRECT;
                author = source.getUniqueID();
            } else if ("arrow".equals(cause) && damage.getClass() == EntityDamageSourceIndirect.class
                    && immediate instanceof EntityArrow
                    && ((EntityArrow) immediate).shootingEntity == source) {
                attribution = ActorLoss.Attribution.ARROW;
                author = source.getUniqueID();
            }
        }
        if (cause == null || cause.isEmpty() || cause.length() > 128) cause = "unclassified";
        return new ActorLoss(tick, actor.getPosition(), cause, immediate == null ? null : immediate.getUniqueID(),
                author, attribution);
    }

    private static final class PendingDeath {
        final LivingDeathEvent event;
        final int dimension;
        final ActorLoss evidence;

        PendingDeath(LivingDeathEvent event, int dimension, ActorLoss evidence) {
            this.event = event;
            this.dimension = dimension;
            this.evidence = evidence;
        }
    }

    @SubscribeEvent
    public void onChunkUnload(net.minecraftforge.event.world.ChunkEvent.Unload event) {
        if (data != null && belongsToServer(event.getWorld())) {
            int dimension = event.getWorld().provider.getDimension();
            for (net.minecraft.util.ClassInheritanceMultiMap<Entity> section : event.getChunk().getEntityLists()) {
                for (Entity entity : section) {
                    boolean wasLoaded = loadedAssets.remove(entity.getUniqueID(), entity);
                    boolean wasPending = pendingJoins.remove(entity.getUniqueID(), entity);
                    if (wasLoaded || wasPending) {
                        actorTasks.remove(entity);
                        absences.put(entity.getUniqueID(), dimension);
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        if (data != null && belongsToServer(event.getWorld())) {
            pendingJoins.values().removeIf(entity -> entity.world == event.getWorld());
            loadedAssets.values().removeIf(entity -> {
                if (entity.world != event.getWorld()) return false;
                actorTasks.remove(entity);
                absences.put(entity.getUniqueID(), event.getWorld().provider.getDimension());
                return true;
            });
        }
    }

    private boolean actorClassMismatch(UUID id, Entity entity) {
        FactionActorRecord actor = data.getActor(id);
        return actor != null && !actor.provenance.providerClass.equals(entity.getClass().getName());
    }

    private static boolean isPresent(Entity entity) {
        return entity != null && entity.world instanceof WorldServer && entity.isAddedToWorld()
                && ((WorldServer) entity.world).getEntityFromUuid(entity.getUniqueID()) == entity;
    }

    private static boolean conflictsWithLoadedEntity(Entity candidate, Entity prior) {
        // Vanilla dimension transfer can leave the source entity in the UUID map until
        // world cleanup. The transfer updates its dimension before spawning the copy.
        return candidate != prior && isPresent(prior)
                && prior.dimension == prior.world.provider.getDimension();
    }

    public boolean ownsWorld(net.minecraft.world.World world) {
        return world instanceof WorldServer && ((WorldServer) world).getMinecraftServer() == server;
    }

    public boolean belongsToServer(net.minecraft.world.World world) {
        return ownsWorld(world) && server.isCallingFromMinecraftThread();
    }

    private void requireServerThread() {
        if (!server.isCallingFromMinecraftThread()) {
            throw new IllegalStateException("Military simulation requires its owning server thread");
        }
    }

}
