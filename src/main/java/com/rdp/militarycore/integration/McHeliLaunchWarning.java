package com.rdp.militarycore.integration;

import com.norwood.mcheli.aircraft.MCH_EntityAircraft;
import com.norwood.mcheli.weapon.MCH_EntityAAMissile;
import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.warfare.*;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.WorldServer;
import java.util.*;

/** Launch warnings come from actual native guided missiles, never from a lock notification. */
public final class McHeliLaunchWarning implements LaunchWarnings {
    private final Map<UUID, MCH_EntityAAMissile> launches = new LinkedHashMap<>();
    private boolean flareApi = true;
    private final Set<String> disabledDiagnostics = new HashSet<>();
    public void launched(Entity actor) {
        if (actor instanceof MCH_EntityAAMissile && actor.world instanceof WorldServer && launches.size() < 256) {
            MCH_EntityAAMissile missile = (MCH_EntityAAMissile)actor;
            if (missile.targetEntity instanceof MCH_EntityAircraft && ParkedVehicleAccess.mcheliAssigned(missile.targetEntity)) launches.put(actor.getUniqueID(), missile);
        }
    }
    public void tick(WorldServer world) {
        Iterator<MCH_EntityAAMissile> iterator = launches.values().iterator(); int budget = 0;
        while (iterator.hasNext() && budget++ < 32) {
            MCH_EntityAAMissile missile = iterator.next(); if (missile.world != world) continue;
            if (missile.isDead || !(missile.targetEntity instanceof MCH_EntityAircraft)) { iterator.remove(); continue; }
            MCH_EntityAircraft aircraft = (MCH_EntityAircraft)missile.targetEntity;
            if (aircraft.world != world || aircraft.isDestroyed() || aircraft.getRiddenByEntity() instanceof net.minecraft.entity.player.EntityPlayer) { iterator.remove(); continue; }
            NBTTagCompound assignment = aircraft.getEntityData().getCompoundTag(ParkedVehicleAccess.MCHELI_ASSIGNMENT);
            if (!assignment.hasUniqueId("StrikeLedger")) { iterator.remove(); continue; }
            NBTTagCompound mission = StrikeLedgerSavedData.get(world).find(assignment.getUniqueId("StrikeLedger"));
            if (mission == null) { iterator.remove(); continue; }
            FactionCore core = FactionCore.INSTANCE;
            if (core != null && core.warfare() != null && core.getSimulation() != null) {
                com.rdp.militarycore.simulation.SimulationData.Asset asset = core.getSimulation().activeAsset(aircraft);
                String firingFaction = missile.shootingAircraft == null ? null : SiteOperations.faction(core, missile.shootingAircraft);
                if (firingFaction == null && missile.shootingEntity != null) firingFaction = SiteOperations.faction(core, missile.shootingEntity);
                if (asset != null) core.warfare().board().observe(new ThreatBoard.Observation(missile.getUniqueID(), aircraft.getUniqueID(), asset.owner,
                        world.provider.getDimension(), ThreatBoard.Kind.MUNITION, ThreatBoard.Sensor.LAUNCH,
                        firingFaction == null ? ThreatBoard.Iff.UNKNOWN : core.areHostile(asset.owner, firingFaction) ? ThreatBoard.Iff.HOSTILE : ThreatBoard.Iff.FRIENDLY,
                        missile.getPositionVector(), new net.minecraft.util.math.Vec3d(missile.motionX, missile.motionY, missile.motionZ), world.getTotalWorldTime(), .95), world.getTotalWorldTime());
            }
            NBTTagCompound pilot = PersonnelSavedData.get(world).find(mission.getUniqueId("Pilot"));
            int experience = pilot == null ? 0 : pilot.getInteger("Experience"), fatigue = pilot == null ? 0 : pilot.getInteger("Fatigue");
            int reaction = PilotPolicy.decide(new PilotPolicy.Context(PilotPolicy.Target.AIRCRAFT, experience, fatigue,
                    0, 100, 0, false, true, true, false, false, false)).reactionTicks;
            if (missile.ticksExisted < reaction || !flareApi || !McHeliVehicleProvider.isVerified()) continue;
            try {
                // Verified installed field is lower camel case; absence chooses a slower conservative response.
                try { com.norwood.mcheli.weapon.MCH_WeaponInfo.class.getField("antiFlareCount"); }
                catch (NoSuchFieldException missing) { if (missile.ticksExisted < 20) continue; warn("antiFlareCount absent; conservative launch-warning response selected"); }
                if (aircraft.canUseFlare() && aircraft.useFlare(aircraft.getCurrentFlareType())) {
                    assignment.setLong("LastFlareRelease", world.getTotalWorldTime()); iterator.remove();
                }
            } catch (RuntimeException | LinkageError unavailable) { flareApi = false; warn("Native flare API unavailable; automatic flare release disabled: " + unavailable.getClass().getName()); }
        }
    }
    public void unload(WorldServer world) { launches.values().removeIf(entity -> entity.world == world); }
    private void warn(String diagnostic) { if (disabledDiagnostics.add(diagnostic)) org.apache.logging.log4j.LogManager.getLogger("rdp_military_adapters").warn(diagnostic); }
}
