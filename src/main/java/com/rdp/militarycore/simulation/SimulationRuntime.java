package com.rdp.militarycore.simulation;

import com.rdp.militarycore.config.V2ConfigLoader;
import com.rdp.militarycore.integration.StructurePlacementBridge;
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

import java.io.IOException;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/** Owns one simulation store for a server session, including all dimensions. */
public final class SimulationRuntime {
    private static final Logger LOGGER = LogManager.getLogger("rdp_military_simulation");
    private final MinecraftServer server;
    private SimulationData data;
    private final V2ConfigLoader config;
    private final StructurePlacementBridge placement;
    private final CivilizationPhaseBridge civilization = new CivilizationPhaseBridge();
    private final Map<UUID, Entity> loadedAssets = new HashMap<>();
    private final Map<UUID, Entity> pendingJoins = new HashMap<>();

    public SimulationRuntime(MinecraftServer server, V2ConfigLoader config) {
        this.server = server;
        this.config = config;
        placement = new StructurePlacementBridge();
    }

    public SimulationData data() {
        requireServerThread();
        return data;
    }

    public boolean isLoaded() {
        return data != null;
    }

    public String placementHealth() {
        return placement.health();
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
        if (data != null && event.phase == TickEvent.Phase.END && belongsToServer(event.world)) {
            placement.tick((WorldServer) event.world, data, config.current());
            civilization.tick((WorldServer) event.world, data);
        }
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (data == null || event.phase != TickEvent.Phase.END || !server.isCallingFromMinecraftThread()) {
            return;
        }
        Iterator<Map.Entry<UUID, Entity>> joins = pendingJoins.entrySet().iterator();
        while (joins.hasNext()) {
            Map.Entry<UUID, Entity> join = joins.next();
            Entity entity = join.getValue();
            if (!isPresent(entity)) {
                joins.remove();
            } else if (observe(entity, SimulationData.AssetState.ACTIVE)) {
                loadedAssets.put(join.getKey(), entity);
                joins.remove();
            }
        }
        Iterator<Map.Entry<UUID, Entity>> loaded = loadedAssets.entrySet().iterator();
        while (loaded.hasNext()) {
            Entity entity = loaded.next().getValue();
            if (!isPresent(entity) && observe(entity, SimulationData.AssetState.UNLOADED)) {
                loaded.remove();
            }
        }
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
            if (asset.status == SimulationData.AssetState.RETIRED
                    || conflictsWithLoadedEntity(entity, prior)
                    || conflictsWithLoadedEntity(entity, pending)) {
                event.setCanceled(true);
                LOGGER.warn("Rejected duplicate or retired military asset {} in dimension {}", asset.id,
                        entity.dimension);
                return;
            }
            pendingJoins.put(asset.id, entity);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onLivingDeath(LivingDeathEvent event) {
        Entity entity = event.getEntity();
        if (data != null && belongsToServer(entity.world) && isPresent(entity)
                && data.getAsset(entity.getUniqueID()) != null) {
            if (observe(entity, SimulationData.AssetState.RETIRED)) {
                loadedAssets.remove(entity.getUniqueID(), entity);
                pendingJoins.remove(entity.getUniqueID(), entity);
            }
        }
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        if (data != null && belongsToServer(event.getWorld())) {
            pendingJoins.values().removeIf(entity -> entity.world == event.getWorld());
            loadedAssets.values().removeIf(entity -> entity.world == event.getWorld()
                    && observe(entity, SimulationData.AssetState.UNLOADED));
        }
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

    private boolean observe(Entity entity, SimulationData.AssetState status) {
        return observe(entity.getUniqueID(), entity.world.provider.getDimension(), status);
    }

    private boolean observe(UUID id, int dimension, SimulationData.AssetState status) {
        if (data.getAsset(id) != null) {
            try {
                data.observeAsset(id, dimension, status);
            } catch (IOException error) {
                LOGGER.error("Could not persist military asset {} in dimension {} as {}", id, dimension, status, error);
                return false;
            }
        }
        return true;
    }
}
