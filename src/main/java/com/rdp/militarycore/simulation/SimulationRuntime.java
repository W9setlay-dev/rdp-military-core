package com.rdp.militarycore.simulation;

import com.rdp.militarycore.config.V2ConfigLoader;
import com.rdp.militarycore.integration.StructurePlacementBridge;
import net.minecraft.entity.Entity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.util.UUID;
import java.util.HashMap;
import java.util.Map;

/** Owns one simulation store for a server session, including all dimensions. */
public final class SimulationRuntime {
    private static final Logger LOGGER = LogManager.getLogger("rdp_military_simulation");
    private final MinecraftServer server;
    private final SimulationData data;
    private final V2ConfigLoader config;
    private final StructurePlacementBridge placement;
    private final Map<UUID, Entity> loadedAssets = new HashMap<>();

    public SimulationRuntime(MinecraftServer server, V2ConfigLoader config) {
        this.server = server;
        this.config = config;
        requireServerThread();
        data = new SimulationData(new DurableSimulationFile(
                server.getWorld(0).getSaveHandler().getWorldDirectory().toPath()));
        placement = new StructurePlacementBridge();
    }

    public SimulationData data() {
        requireServerThread();
        return data;
    }

    public String placementHealth() {
        return placement.health();
    }

    @SubscribeEvent
    public void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.phase == TickEvent.Phase.END && belongsToServer(event.world)) {
            placement.tick((WorldServer) event.world, data, config.current());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onEntityJoin(EntityJoinWorldEvent event) {
        if (belongsToServer(event.getWorld())) {
            Entity entity = event.getEntity();
            SimulationData.Asset asset = data.getAsset(entity.getUniqueID());
            if (asset == null) {
                return;
            }
            Entity prior = loadedAssets.get(asset.id);
            if (asset.status == SimulationData.AssetState.RETIRED
                    || (prior != null && prior != entity && prior.isEntityAlive())) {
                event.setCanceled(true);
                LOGGER.warn("Rejected duplicate or retired military asset {} in dimension {}", asset.id,
                        entity.dimension);
                return;
            }
            if (observe(entity, SimulationData.AssetState.ACTIVE)) {
                loadedAssets.put(asset.id, entity);
            } else {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onLivingDeath(LivingDeathEvent event) {
        if (belongsToServer(event.getEntity().world)) {
            loadedAssets.remove(event.getEntity().getUniqueID(), event.getEntity());
            observe(event.getEntity(), SimulationData.AssetState.RETIRED);
        }
    }

    @SubscribeEvent
    public void onChunkUnload(ChunkEvent.Unload event) {
        if (!belongsToServer(event.getWorld())) {
            return;
        }
        for (net.minecraft.util.ClassInheritanceMultiMap<Entity> section : event.getChunk().getEntityLists()) {
            for (Entity entity : section) {
                loadedAssets.remove(entity.getUniqueID(), entity);
                observe(entity, SimulationData.AssetState.UNLOADED);
            }
        }
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        if (belongsToServer(event.getWorld())) {
            for (SimulationData.Asset asset : data.getActiveAssets(event.getWorld().provider.getDimension())) {
                Entity entity = loadedAssets.get(asset.id);
                if (entity != null && entity.world == event.getWorld()) {
                    loadedAssets.remove(asset.id);
                }
                observe(asset.id, asset.dimension, SimulationData.AssetState.UNLOADED);
            }
        }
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
