package com.rdp.militarycore.simulation;

import com.rdp.militarycore.ai.actor.ActorTaskArbiter;
import com.rdp.militarycore.ai.actor.FactionActorRecord;
import com.rdp.militarycore.ai.config.AiDirectorConfig;
import net.minecraft.entity.EntityLiving;
import com.rdp.militarycore.ai.actor.SpawnProvenance;
import com.rdp.militarycore.ai.adapters.NativeActorProviders;
import com.rdp.militarycore.ai.adapters.ProviderArchive;
import com.rdp.militarycore.config.V2ConfigLoader;
import com.rdp.militarycore.integration.StructurePlacementBridge;
import com.rdp.militarycore.integration.RegisteredSites;
import com.rdp.militarycore.integration.CivilizationPhaseBridge;
import net.minecraft.entity.Entity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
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
    private final V2ConfigLoader config;
    private final java.nio.file.Path aiConfigPath;
    private final ActorTaskArbiter actorTasks = new ActorTaskArbiter();
    private AiDirectorConfig aiConfig;
    private final StructurePlacementBridge placement;
    private final RegisteredSites registeredSites;
    private final CivilizationPhaseBridge civilization = new CivilizationPhaseBridge();
    private final Map<UUID, Entity> loadedAssets = new HashMap<>();
    private final Map<UUID, Entity> pendingJoins = new LinkedHashMap<>();
    private final Map<UUID, Integer> absences = new LinkedHashMap<>();
    private final Map<UUID, Integer> deaths = new LinkedHashMap<>();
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
        this.aiConfigPath = aiConfigPath;
        placement = new StructurePlacementBridge();
        registeredSites = new RegisteredSites(this, aiConfigPath.getParent());
        java.nio.file.Path rewriter = ProviderArchive.sourceOf("rdpchunkrewriter");
        repairProvider = CompletableFuture.supplyAsync(() -> ProviderArchive.matches(rewriter,
                "0012990e0a9f27059012259718005cf3328af68cf4599a3f1f728421a5a2317d"), writer);
        reloadAiConfig(true).whenComplete((loaded, failure) -> {
            if (failure == null) LOGGER.info("Loaded military AI config revision {}", loaded.revision);
            else LOGGER.error("Failed to load military AI config. Routines disabled until valid reload.", failure);
        });
    }

    public CompletableFuture<AiDirectorConfig> reloadAiConfig(boolean publish) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return AiDirectorConfig.load(aiConfigPath);
            } catch (java.io.IOException failure) {
                throw new java.util.concurrent.CompletionException(failure);
            }
        }, writer).handleAsync((candidate, failure) -> {
            if (failure != null) throw new java.util.concurrent.CompletionException(failure);
            if (publish) aiConfig = candidate;
            return candidate;
        }, acknowledgments::add);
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

    public SimulationData data() {
        requireServerThread();
        return data;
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
        return enrollActor(entity, siteId, faction, role, UUID.randomUUID(), operator, hash);
    }

    public CompletableFuture<UUID> enrollRosterActor(Entity entity, UUID siteId, String faction,
                                                    String role, UUID receiptId, UUID operator) {
        String hash = actorProviders.verifiedHash(entity);
        if (hash == null || !isPresent(entity) || entity.isDead || !belongsToServer(entity.world)) {
            throw new IllegalArgumentException("Native roster actor is not verified in the world");
        }
        return enrollActor(entity, siteId, faction, role, receiptId, operator, hash);
    }

    private CompletableFuture<UUID> enrollActor(Entity entity, UUID siteId, String faction,
                                               String role, UUID receiptId, UUID operator, String hash) {
        UUID id = entity.getUniqueID();
        int dimension = entity.dimension;
        ResourceLocation type = EntityList.getKey(entity);
        if (type == null) throw new IllegalArgumentException("Unregistered roster entity");
        verifyDeployment(entity);
        SpawnProvenance provenance = new SpawnProvenance(receiptId, operator, entity.getClass().getName(), hash);
        CompletableFuture<UUID> receipt = submit(
                () -> data.enrollActor(id, siteId, dimension, type.toString(), faction, role, provenance));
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

    public SimulationData.Asset activeAsset(Entity entity) {
        requireServerThread();
        if (data == null || !isPresent(entity) || loadedAssets.get(entity.getUniqueID()) != entity) return null;
        SimulationData.Asset asset = data.getAsset(entity.getUniqueID());
        return asset != null && asset.status == SimulationData.AssetState.ACTIVE ? asset : null;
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
                    event.getWorld().getSaveHandler().getWorldDirectory().toPath()));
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
        actorTasks.tick(data, aiConfig, server.getWorld(0).getTotalWorldTime());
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
        submit(() -> data.reconcileAssets(active, unloaded, retired)).thenAccept(changes -> {
            joins.forEach((id, entity) -> {
                pendingJoins.remove(id, entity);
                if (active.containsKey(id) && !retired.containsKey(id) && isPresent(entity) && !entity.isDead) {
                    loadedAssets.put(id, entity);
                    FactionActorRecord actor = data.getActor(id);
                    if (actor != null && entity instanceof EntityLiving
                            && actor.provenance.providerSha256.equals(actorProviders.verifiedHash(entity))) {
                        actorTasks.track((EntityLiving) entity, actorProviders.nativeBusy(entity));
                    }
                } else if (active.containsKey(id) && !retired.containsKey(id)) {
                    absences.put(id, active.get(id));
                }
            });
            unloaded.forEach((id, dimension) -> absences.remove(id, dimension));
            retired.forEach((id, dimension) -> deaths.remove(id, dimension));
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
        Entity entity = event.getEntity();
        if (data != null && belongsToServer(entity.world) && isPresent(entity)
                && data.getAsset(entity.getUniqueID()) != null
                && !actorClassMismatch(entity.getUniqueID(), entity)
                && !conflictsWithLoadedEntity(entity, loadedAssets.get(entity.getUniqueID()))) {
            deaths.put(entity.getUniqueID(), entity.dimension);
            loadedAssets.remove(entity.getUniqueID(), entity);
            actorTasks.remove(entity);
            pendingJoins.remove(entity.getUniqueID(), entity);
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

    private boolean belongsToServer(net.minecraft.world.World world) {
        return world instanceof WorldServer && ((WorldServer) world).getMinecraftServer() == server
                && server.isCallingFromMinecraftThread();
    }

    private void requireServerThread() {
        if (!server.isCallingFromMinecraftThread()) {
            throw new IllegalStateException("Military simulation requires its owning server thread");
        }
    }

}
