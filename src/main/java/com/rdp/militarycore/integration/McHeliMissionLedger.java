package com.rdp.militarycore.integration;

import com.norwood.mcheli.aircraft.MCH_EntityAircraft;
import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.simulation.*;
import com.rdp.militarycore.warfare.*;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import java.util.*;
import static com.rdp.militarycore.warfare.StrikeLedgerSavedData.*;

/** Mirrors proven Wingman transitions without taking ownership of native flight or ammunition. */
final class McHeliMissionLedger {
    private McHeliMissionLedger() {}
    static boolean readable(WorldServer world) {
        try { StrikeLedgerSavedData.get(world); PersonnelSavedData.get(world); AirSortieData.get(world); return true; }
        catch (com.rdp.militarycore.persistence.ValidatedSavedData.Unavailable unreadable) { return false; }
    }
    static boolean prepare(MCH_EntityAircraft aircraft, NBTTagCompound assignment, SimulationData.Site site, BlockPos target) {
        if (!readable((WorldServer)aircraft.world)) { assignment.setString("State", "PERSISTENCE_UNREADABLE"); return false; }
        FactionCore core = FactionCore.INSTANCE;
        if (core == null || core.warfare() == null) return true;
        WorldServer world = (WorldServer) aircraft.world;
        StrikeLedgerSavedData ledger = StrikeLedgerSavedData.get(world);
        NBTTagCompound saved = AirSortieData.get(world).find(aircraft.getUniqueID());
        if (saved != null) {
            // Legacy saves have no fabricated assembly/crew history. Their original controller retains ownership.
            if (!assignment.hasUniqueId("StrikeLedger")) return true;
            NBTTagCompound operation = ledger.find(assignment.getUniqueId("StrikeLedger"));
            NBTTagCompound career = operation == null ? null : PersonnelSavedData.get(world).find(operation.getUniqueId("Pilot"));
            if (career == null || !("AVAILABLE".equals(career.getString("State")) || "ASSIGNED".equals(career.getString("State")))) return false;
            return operation != null && (!terminal(Phase.valueOf(operation.getString("Phase"))) || operation.getBoolean("RecoveryPending"));
        }
        Entity pilot = pilot(core, world, site, aircraft);
        if (pilot == null) { assignment.setString("State", "CREW_REQUIRED"); return false; }
        PersonnelSavedData personnel = PersonnelSavedData.get(world);
        try {
            if (personnel.find(pilot.getUniqueID()) == null) personnel.enroll(pilot.getUniqueID(), site.owner, site.id, "pilot", pilot.getName().substring(0, Math.min(128, pilot.getName().length())), world.getTotalWorldTime());
            if (!personnel.availableForMission(pilot.getUniqueID())) { assignment.setString("State", "CREW_UNAVAILABLE_OR_HISTORY_FULL"); return false; }
            if (!personnel.ready(pilot.getUniqueID(), world.getTotalWorldTime())) { assignment.setString("State", "CREW_REST_REQUIRED"); return false; }
            UUID sortie = UUID.randomUUID();
            Profile profile = McHeliInterceptorCombat.assigned(aircraft) ? Profile.CAP : McHeliFpvCombat.assigned(aircraft) ? Profile.CAS : McHeliStrikeCombat.profile(assignment);
            if (assignment.hasUniqueId("WarTarget")) {
                Entity objective = world.getEntityFromUuid(assignment.getUniqueId("WarTarget"));
                if (objective == null) { assignment.setString("State", "TARGET_UNLOADED"); return false; }
                target = objective.getPosition();
            }
            if (!core.warfare().admit(world, "strike/" + identity("mcheli:" + profile.name().toLowerCase(Locale.ROOT), sortie), site.owner, aircraft.dimension, MissionBudget.profile(profile), target, MissionBudget.attack(profile))) {
                assignment.setString("State", "MISSION_CONCURRENCY_HOLD"); return false;
            }
            NBTTagCompound row = ledger.plan("mcheli:" + profile.name().toLowerCase(Locale.ROOT), sortie, site.owner, aircraft.dimension,
                    site.id, aircraft.getUniqueID(), pilot.getUniqueID(), profile, target, world.getTotalWorldTime(), core.warfare().policy());
            UUID id = row.getUniqueId("Id");
            personnel.assign(pilot.getUniqueID(), id);
            ledger.advance(id, Phase.ASSEMBLING, world.getTotalWorldTime(), "native_crew_and_fuel_verified");
            ledger.advance(id, Phase.STAGED, world.getTotalWorldTime(), "native_departure_marker_verified");
            assignment.setUniqueId("AirSortie", sortie); assignment.setUniqueId("StrikeLedger", id);
            assignment.setInteger("LedgerReleaseBaseline", assignment.getInteger("InterceptorReleases"));
            world.getMinecraftServer().getWorld(0).getPerWorldStorage().saveAllData(); return true;
        } catch (IllegalArgumentException | IllegalStateException hold) {
            assignment.setString("State", "MISSION_HOLD: " + hold.getMessage()); return false;
        }
    }
    private static Entity pilot(FactionCore core, WorldServer world, SimulationData.Site site, MCH_EntityAircraft aircraft) {
        Entity pilot = aircraft.getRiddenByEntity();
        if (pilot != null && pilot.isEntityAlive() && McHeliGround.permittedCrewMount(pilot, aircraft)) return pilot;
        if (!McHeliFpvCombat.assigned(aircraft) && !McHeliInterceptorCombat.assigned(aircraft)) return null;
        for (SimulationData.Asset asset : core.getSimulation().data().getAssets()) {
            if (!site.id.equals(asset.siteId) || !site.owner.equals(asset.owner)
                    || !(asset.role.equals("uav_operator") || asset.role.equals("fpv_operator") || asset.role.equals("pilot")
                    || asset.role.equals(StationedDefenseCrew.ROLE))) continue;
            Entity actor = world.getEntityFromUuid(asset.id);
            if (actor != null && actor.isEntityAlive() && core.getSimulation().activeAsset(actor) != null
                    && site.bounds.contains(actor.getPosition()) && (!"customnpcs:customnpc".equals(asset.registryId)
                    || core.getSimulation().isVerifiedCustomNpc(actor))) return actor;
        }
        return null;
    }
    static boolean cancelled(MCH_EntityAircraft aircraft, NBTTagCompound assignment) {
        if (!assignment.hasUniqueId("StrikeLedger")) return false;
        NBTTagCompound row = StrikeLedgerSavedData.get((WorldServer) aircraft.world).find(assignment.getUniqueId("StrikeLedger"));
        return row != null && "ABORTED".equals(row.getString("Phase"));
    }
    static boolean notAirborne(MCH_EntityAircraft aircraft, NBTTagCompound assignment) {
        NBTTagCompound row = StrikeLedgerSavedData.get((WorldServer)aircraft.world).find(assignment.getUniqueId("StrikeLedger"));
        return row != null && !row.hasKey("AirborneAt", 4);
    }
    static void observe(MCH_EntityAircraft aircraft, NBTTagCompound assignment, String nativePhase, boolean returning) {
        if (!assignment.hasUniqueId("StrikeLedger")) return;
        if (!readable((WorldServer)aircraft.world)) { assignment.setString("State", "PERSISTENCE_UNREADABLE"); return; }
        WorldServer world = (WorldServer) aircraft.world; StrikeLedgerSavedData ledger = StrikeLedgerSavedData.get(world);
        UUID id = assignment.getUniqueId("StrikeLedger"); NBTTagCompound row = ledger.find(id); if (row == null) return;
        long now = world.getTotalWorldTime(); Phase phase = Phase.valueOf(row.getString("Phase"));
        if (terminal(phase)) return;
        if (phase == Phase.STAGED && !aircraft.onGround && Arrays.asList("CLIMB", "ENROUTE", "TRANSIT_TO", "ON_STATION", "STRIKE_PASS", "LOITER", "RTB").contains(nativePhase)) {
            ledger.advance(id, Phase.IN_FLIGHT, now, "wingman_" + nativePhase); phase = Phase.IN_FLIGHT;
        }
        if (phase == Phase.IN_FLIGHT && Arrays.asList("ON_STATION", "LOITER", "ATTACK", "STRIKE_PASS").contains(nativePhase)) {
            ledger.advance(id, Phase.ON_STATION, now, "wingman_" + nativePhase); phase = Phase.ON_STATION;
        }
        boolean released = assignment.getBoolean("FpvPayloadReleased")
                || assignment.getInteger("InterceptorReleases") > assignment.getInteger("LedgerReleaseBaseline")
                || assignment.hasUniqueId("WarTarget") && assignment.getInteger("WarReleases") > 0;
        if (released && phase == Phase.ON_STATION) { ledger.advance(id, Phase.ENGAGED, now, "native_weapon_use_accepted"); phase = Phase.ENGAGED; }
        if (returning && (phase == Phase.IN_FLIGHT || phase == Phase.ON_STATION || phase == Phase.ENGAGED)) ledger.advance(id, Phase.RTB, now, "wingman_return_order");
        PersonnelSavedData.get(world).observe(row.getUniqueId("Pilot"), now, true, false);
    }
    static void finish(MCH_EntityAircraft aircraft, NBTTagCompound assignment, String reason) {
        if (!assignment.hasUniqueId("StrikeLedger")) return;
        if (!readable((WorldServer)aircraft.world)) { assignment.setString("State", "PERSISTENCE_UNREADABLE"); return; }
        WorldServer world = (WorldServer) aircraft.world; StrikeLedgerSavedData ledger = StrikeLedgerSavedData.get(world);
        UUID id = assignment.getUniqueId("StrikeLedger"); NBTTagCompound row = ledger.find(id); if (row == null) return;
        Phase phase = Phase.valueOf(row.getString("Phase")); long now = world.getTotalWorldTime();
        boolean destroyed = aircraft.isDestroyed(), recovered = "SORTIE_PARKED".equals(reason)
                || "OPERATOR_CANCELLED_BEFORE_TAKEOFF".equals(reason);
        if (row.getBoolean("RecoveryPending") && (recovered || destroyed)) ledger.confirmCancelledRecovery(id, now, destroyed);
        else if (!terminal(phase)) {
            if (recovered && phase == Phase.RTB) ledger.advance(id, Phase.RECOVERED, now, "native_parking_verified");
            else if (destroyed && phase.ordinal() >= Phase.IN_FLIGHT.ordinal()) ledger.advance(id, Phase.DESTROYED, now, "native_airframe_destroyed");
            else ledger.advance(id, Phase.RECONCILE_NEEDED, now, reason);
        }
        PersonnelSavedData personnel = PersonnelSavedData.get(world);
        NBTTagCompound pilot = personnel.find(row.getUniqueId("Pilot"));
        if (pilot != null && pilot.hasUniqueId("Operation") && id.equals(pilot.getUniqueId("Operation"))) {
            personnel.release(row.getUniqueId("Pilot"), id, id, recovered, recovered && phase != Phase.ABORTED ? 1 : 0);
        }
    }
}
