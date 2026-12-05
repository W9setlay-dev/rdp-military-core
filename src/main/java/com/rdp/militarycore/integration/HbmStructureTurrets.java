package com.rdp.militarycore.integration;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.claims.ClaimRegistry;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

import java.util.UUID;

/** Faction targeting for authored HBM turrets and exact native turret block claims. */
public final class HbmStructureTurrets {
    private static final String SITE = "RdpHbmTurretSite";

    private HbmStructureTurrets() {}

    static void enroll(WorldServer world, BlockPos position, UUID id) {
        TileEntity tile = world.getTileEntity(position);
        if (tile instanceof com.hbm.tileentity.turret.TileEntityTurretBaseNT
                && !id.equals(tile.getTileData().getUniqueId(SITE))) {
            tile.getTileData().setUniqueId(SITE, id);
            tile.markDirty();
        }
    }

    public static boolean friendly(TileEntity turret, Entity target) {
        if (target == null || !(turret.getWorld() instanceof WorldServer) || target.world != turret.getWorld()) return false;
        WorldServer world = (WorldServer) turret.getWorld();
        FactionCore core = FactionCore.INSTANCE;
        SimulationRuntime runtime = core == null ? null : core.getSimulation();
        if (runtime == null || !runtime.belongsToServer(world) || !runtime.isLoaded()
                || runtime.data().requiresMigration() || runtime.data().getReadError() != null) return false;
        int dimension = world.provider.getDimension();
        SimulationData.Site site = turret.getTileData().hasUniqueId(SITE)
                ? runtime.data().getSite(turret.getTileData().getUniqueId(SITE)) : null;
        String owner = site != null && site.bounds.dimension == dimension && site.bounds.contains(turret.getPos())
                ? site.owner : ClaimRegistry.get(world).getBlockOwner(dimension, turret.getPos());
        if (owner == null) return false;
        ResourceLocation affiliation = core.getEntityFaction(target);
        return affiliation != null && owner.equals(affiliation.toString());
    }
}
