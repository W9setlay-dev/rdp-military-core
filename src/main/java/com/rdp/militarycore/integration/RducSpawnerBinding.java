package com.rdp.militarycore.integration;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.claims.ClaimRegistry;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import techguns.tileentities.TGSpawnerTileEnt;

import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;

/** Binds native Techguns spawners and their linked mobs to the current registered structure owner. */
public final class RducSpawnerBinding {
    private static final Logger LOG = LogManager.getLogger("rdp-military-core");
    static final String BINDING = "RdpTechgunsSpawner";
    private static final UUID OPERATOR = UUID.nameUUIDFromBytes(
            "rdp:techguns-structure-spawners".getBytes(StandardCharsets.UTF_8));
    private static final Set<UUID> ENROLLING = ConcurrentHashMap.newKeySet();

    private RducSpawnerBinding() {}

    /** Revisit native links after delayed site admission, chunk reload, or a change of structure owner. */
    public static void reconcile(TileEntity spawner, Iterable<?> linkedMobs) {
        if (spawner == null || !(spawner.getWorld() instanceof WorldServer)) return;
        WorldServer world = (WorldServer) spawner.getWorld();
        if (world.getTotalWorldTime() % 20 != 0) return;
        SimulationRuntime runtime = runtime(world);
        if (runtime == null || !validSpawner(world, spawner)) return;
        SimulationData.Site site = resolveSite(world, runtime, spawner);
        updateBinding(spawner, site);
        if (site == null || linkedMobs == null) return;
        for (Object mob : linkedMobs) if (mob instanceof Entity) onSpawn(world, (Entity) mob, spawner);
    }

    public static void onSpawn(World world, Entity entity, TileEntity spawner) {
        if (!(world instanceof WorldServer) || !(entity instanceof EntityLiving)
                || entity.world != world || entity.isDead || !entity.isEntityAlive()) return;
        WorldServer server = (WorldServer) world;
        SimulationRuntime runtime = runtime(server);
        if (runtime == null || !validSpawner(server, spawner)
                || server.getEntityFromUuid(entity.getUniqueID()) != entity) return;
        ResourceLocation type = EntityList.getKey(entity);
        if (type == null || !isTargetEntityType(type.toString())) return;
        SimulationData.Site site = resolveSite(server, runtime, spawner);
        updateBinding(spawner, site);
        if (!matchesSite(site, server.provider.getDimension(), spawner.getPos(), entity.getPosition())) return;
        ClaimRegistry claims = ClaimRegistry.get(server);
        String existingOwner = claims.getEntityOwner(entity.dimension, entity.getUniqueID());
        SimulationData.Asset existing = runtime.data().getAsset(entity.getUniqueID());
        if (existing != null || existingOwner != null && !site.owner.equals(existingOwner)) return;

        // Ownership also applies to native types without a supported managed-actor adapter.
        if (existingOwner == null) claims.claimEntity(server, entity, site.owner);
        if (runtime.isWritePending() || !runtime.data().canUseSite(site.id) || runtime.verifiedActorHash(entity) == null
                || !ENROLLING.add(entity.getUniqueID())) return;
        try {
            runtime.enrollLoadedActor(entity, site.id, site.owner, "guard", OPERATOR)
                    .whenComplete((actor, failure) -> {
                        ENROLLING.remove(entity.getUniqueID());
                        if (failure != null) LOG.error("Could not enroll Techguns spawner actor {} at {} site {}.",
                                entity.getUniqueID(), site.owner, site.id, unwrap(failure));
                        else LOG.info("Enrolled Techguns spawner actor {} at {} site {} with receipt {}.",
                                entity.getUniqueID(), site.owner, site.id, actor);
                    });
        } catch (RuntimeException failure) {
            ENROLLING.remove(entity.getUniqueID());
            LOG.error("Could not enroll Techguns spawner actor {} at {} site {}.",
                    entity.getUniqueID(), site.owner, site.id, failure);
        }
    }

    private static SimulationRuntime runtime(WorldServer world) {
        FactionCore core = FactionCore.INSTANCE;
        SimulationRuntime runtime = core == null ? null : core.getSimulation();
        return runtime != null && runtime.belongsToServer(world) && runtime.isLoaded()
                && !runtime.data().requiresMigration() && runtime.data().getReadError() == null ? runtime : null;
    }

    private static boolean validSpawner(WorldServer world, TileEntity spawner) {
        return spawner instanceof TGSpawnerTileEnt && !spawner.isInvalid() && spawner.getWorld() == world
                && world.isBlockLoaded(spawner.getPos()) && world.getTileEntity(spawner.getPos()) == spawner;
    }

    private static SimulationData.Site resolveSite(WorldServer world, SimulationRuntime runtime, TileEntity spawner) {
        int dimension = world.provider.getDimension();
        SimulationData.Site site = runtime.data().findSite(dimension, spawner.getPos());
        if (!matchesSite(site, dimension, spawner.getPos(), spawner.getPos())) return null;
        String explicitOwner = ClaimRegistry.get(world).getBlockOwner(dimension, spawner.getPos());
        return explicitOwner == null || site.owner.equals(explicitOwner) ? site : null;
    }

    static boolean matchesSite(SimulationData.Site site, int dimension, BlockPos source, BlockPos spawned) {
        return site != null && site.owner != null && !site.owner.isEmpty() && source != null && spawned != null
                && site.bounds.dimension == dimension && site.bounds.contains(source) && site.bounds.contains(spawned);
    }

    /** Metadata is descriptive; admission always resolves the current authoritative site again. */
    static void updateBinding(TileEntity spawner, SimulationData.Site site) {
        NBTTagCompound data = spawner.getTileData();
        if (site == null) {
            if (data.hasKey(BINDING)) { data.removeTag(BINDING); spawner.markDirty(); }
            return;
        }
        NBTTagCompound prior = data.getCompoundTag(BINDING);
        if (prior.hasUniqueId("Site") && site.id.equals(prior.getUniqueId("Site"))
                && site.owner.equals(prior.getString("Owner")) && prior.hasKey("Dimension", 3)
                && site.bounds.dimension == prior.getInteger("Dimension")) return;
        NBTTagCompound binding = new NBTTagCompound();
        binding.setUniqueId("Site", site.id);
        binding.setString("Owner", site.owner);
        binding.setInteger("Dimension", site.bounds.dimension);
        data.setTag(BINDING, binding);
        spawner.markDirty();
    }

    static boolean isTargetEntityType(String type) {
        return type != null && type.startsWith("techguns:") && type.length() > "techguns:".length();
    }

    private static Throwable unwrap(Throwable failure) {
        return failure instanceof CompletionException && failure.getCause() != null ? failure.getCause() : failure;
    }
}
