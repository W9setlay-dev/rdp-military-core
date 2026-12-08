package com.rdp.militarycore.integration;

import com.wartec.wartecmod.port.entity.EntityWarTechMissile;
import com.rdp.militarycore.simulation.SimulationData;
import com.wartec.wartecmod.port.network.MissileTrackingService;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;

import java.util.UUID;

/** Persists the site and target authorized by a faction defense launch. */
public final class WarTechDefenseFlight {
    private static final String ENGAGEMENT = "RdpWarTechDefense";

    private WarTechDefenseFlight() {}

    public static void bindBlock(TileEntity launcher, EntityWarTechMissile missile, Entity target) {
        if (!(launcher.getWorld() instanceof WorldServer) || !WarTechProvider.verified()) return;
        RegisteredSites sites = RegisteredSites.current();
        if (sites == null) return;
        bind(sites, sites.nativeMissileSite((WorldServer) launcher.getWorld(), launcher.getPos()), missile, target);
    }

    public static void bindVehicle(Entity launcher, EntityWarTechMissile missile, Entity target) {
        if (!(launcher.world instanceof WorldServer) || !WarTechProvider.verified()) return;
        RegisteredSites sites = RegisteredSites.current();
        if (sites == null) return;
        bind(sites, sites.defenseVehicleSite((WorldServer) launcher.world, launcher), missile, target);
    }

    private static void bind(RegisteredSites sites, SimulationData.Site site,
                             EntityWarTechMissile missile, Entity target) {
        if (target == null || !sites.configuredDefenseSite(site)) return;
        NBTTagCompound engagement = new NBTTagCompound();
        engagement.setUniqueId("Site", site.id);
        engagement.setString("Faction", site.owner);
        engagement.setUniqueId("Target", target.getUniqueID());
        missile.getEntityData().setTag(ENGAGEMENT, engagement);
    }

    public static boolean permitsGuidance(EntityWarTechMissile missile) {
        if (!(missile.world instanceof WorldServer) || !missile.getEntityData().hasKey(ENGAGEMENT, 10)) return true;
        int trackedId = missile.getTrackedEntityId();
        WorldServer world = (WorldServer) missile.world;
        NBTTagCompound engagement = missile.getEntityData().getCompoundTag(ENGAGEMENT);
        if (trackedId < 0 || !engagement.hasUniqueId("Site") || !engagement.hasUniqueId("Target")) return false;
        String faction = engagement.getString("Faction");
        RegisteredSites sites = RegisteredSites.current();
        // The provider may restore an old numeric entity ID when a saved missile rejoins.
        if (sites == null || !faction.equals(missile.getOwnerTeam())) return false;
        UUID site = engagement.getUniqueId("Site");
        InterceptionAuthority.Resolution resolution = InterceptionAuthority.resolve(world, engagement.getUniqueId("Target"),
                null, target -> sites.permitsDefenseFlight(world, site, faction, target));
        if (resolution.decision != InterceptionAuthority.Decision.INTERCEPT) return false;
        if (trackedId != resolution.target.getEntityId()) missile.setTrackedEntity(resolution.target);
        return true;
    }

    public static void abort(EntityWarTechMissile missile) {
        int trackedId = missile.getTrackedEntityId();
        if (trackedId >= 0) {
            MissileTrackingService.releaseReservation(missile.world, trackedId, missile.getEntityId());
        }
        missile.setDead();
    }
}
