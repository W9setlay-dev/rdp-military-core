package com.rdp.militarycore.integration;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.claims.SiteAction;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.common.util.FakePlayer;

public final class ParkedVehicleAccess {
    /** Added to the native provider only when its server management hook is present. */
    public interface Guarded {}
    public interface DefenseGuarded {}

    static final String MCHELI_ASSIGNMENT = "RdpMcHeliGround";

    private ParkedVehicleAccess() {}

    public static boolean mcheliAssigned(Entity entity) {
        return entity.getEntityData().hasKey(MCHELI_ASSIGNMENT, 10);
    }

    public static boolean managed(Entity vehicle) {
        return vehicle.getEntityData().hasUniqueId(SiteDeployment.VEHICLE_SITE);
    }

    public static boolean permitted(Entity vehicle, EntityPlayer player) {
        if (player == null || player instanceof FakePlayer || !player.isEntityAlive() || player.isSpectator()
                || player.world != vehicle.world || FactionCore.INSTANCE == null) return false;
        SimulationRuntime runtime = FactionCore.INSTANCE.getSimulation();
        SimulationData.Asset asset = runtime == null ? null : runtime.activeAsset(vehicle);
        if (asset == null || !asset.siteId.equals(vehicle.getEntityData().getUniqueId(SiteDeployment.VEHICLE_SITE))) {
            return false;
        }
        SimulationData.Site site = runtime.data().getSite(asset.siteId);
        return site != null && site.owner.equals(asset.owner) && runtime.data().canUseSite(site.id)
                && runtime.data().hasSiteGrant(site.id, player.getUniqueID(), SiteAction.USE_VEHICLE);
    }
}

