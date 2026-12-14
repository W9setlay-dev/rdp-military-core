package com.rdp.militarycore.integration;

import com.norwood.mcheli.aircraft.MCH_EntityAircraft;
import com.norwood.mcheli.weapon.*;
import com.norwood.mcheli.wingman.mission.*;
import com.norwood.mcheli.wingman.wingman.*;
import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.simulation.*;
import com.rdp.militarycore.warfare.*;
import net.minecraft.entity.*;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.WorldServer;
import java.util.*;

/** Exact-target CAS/BAI tasking through the existing native Wingman flight controller. */
public final class McHeliStrikeCombat {
    private static final String FLIGHT = "RdpCasFlight";
    public interface GuidanceGuarded {}
    private McHeliStrikeCombat() {}
    public static boolean assigned(Entity entity) {
        return entity instanceof MCH_EntityAircraft && ParkedVehicleAccess.mcheliAssigned(entity)
                && entity.getEntityData().getCompoundTag(ParkedVehicleAccess.MCHELI_ASSIGNMENT).hasUniqueId("WarTarget");
    }
    public static String request(Entity entity, Entity target, String requestedProfile) {
        if (!(entity instanceof MCH_EntityAircraft) || !(entity.world instanceof WorldServer) || target.world != entity.world) throw new IllegalArgumentException("Choose loaded aircraft and target in one dimension");
        WorldServer world = (WorldServer)entity.world; FactionCore core = FactionCore.INSTANCE;
        StrikeLedgerSavedData.Profile profile = StrikeLedgerSavedData.Profile.valueOf(requestedProfile.toUpperCase(Locale.ROOT));
        if (profile != StrikeLedgerSavedData.Profile.CAS && profile != StrikeLedgerSavedData.Profile.BAI) throw new IllegalArgumentException("This native route supports CAS and BAI; other profiles require their dedicated package provider");
        MCH_EntityAircraft aircraft = (MCH_EntityAircraft)entity;
        SimulationData.Site site = site(aircraft);
        NBTTagCompound assignment = aircraft.getEntityData().getCompoundTag(ParkedVehicleAccess.MCHELI_ASSIGNMENT);
        if (core == null || core.warfare() == null || site == null || !world.getMinecraftServer().isCallingFromMinecraftThread()
                || !"AIR_PATROL".equals(assignment.getString("Duty")) || !aircraft.onGround || aircraft.getCurrentThrottle() > .01
                || AirSortieData.get(world).find(aircraft.getUniqueID()) != null || WingmanRegistry.get(aircraft.getUniqueID()) != null
                || !McHeliGround.permittedCrewMount(aircraft.getRiddenByEntity(), aircraft) || aircraft.getFuel() <= McHeliAir.reserve(aircraft.getMaxFuel())) throw new IllegalArgumentException("A parked, fueled, crewed AIR_PATROL aircraft is required");
        if (!authorized(aircraft, site, target)) throw new IllegalArgumentException("Target requires current hostile reconnaissance, site authority and clear collateral area");
        if (com.rdp.militarycore.world.EscalationTracker.get(world).factionTier(site.owner) < 1) throw new IllegalArgumentException("CAS/BAI requires faction escalation tier 1");
        PilotPolicy.Decision decision = decision(aircraft, target);
        if (decision.egress || weapon(aircraft, decision.weapon) == null) throw new IllegalArgumentException("Native loadout or pilot policy cannot support this attack");
        assignment.setUniqueId("WarTarget", target.getUniqueID()); assignment.setString("WarProfile", profile.name());
        assignment.setLong("WarRequestedAt", world.getTotalWorldTime()); assignment.setBoolean("SortieAttempted", false);
        assignment.setInteger("WarReleases", 0); assignment.setLong("WarLastRelease", -1);
        assignment.setInteger("WarAuthorizedReleases", 2);
        return "Queued native " + profile + " for existing airframe " + aircraft.getUniqueID() + "; assembly and runway validation remain required";
    }
    static StrikeLedgerSavedData.Profile profile(NBTTagCompound assignment) {
        return assignment.hasUniqueId("WarTarget") ? StrikeLedgerSavedData.Profile.valueOf(assignment.getString("WarProfile")) : StrikeLedgerSavedData.Profile.RECON;
    }
    static boolean taskValid(MCH_EntityAircraft aircraft, SimulationData.Site site) {
        if (!assigned(aircraft)) return false;
        NBTTagCompound assignment = aircraft.getEntityData().getCompoundTag(ParkedVehicleAccess.MCHELI_ASSIGNMENT);
        Entity target = ((WorldServer)aircraft.world).getEntityFromUuid(assignment.getUniqueId("WarTarget"));
        return assignment.getInteger("WarReleases") < assignment.getInteger("WarAuthorizedReleases")
                && authorized(aircraft, site, target) && !decision(aircraft, target).egress;
    }
    public static Entity resolveTarget(WorldServer world, Entity entity) {
        if (!McHeliMissionLedger.readable(world)) return null;
        if (!assigned(entity)) return null;
        MCH_EntityAircraft aircraft = (MCH_EntityAircraft)entity; WingmanEntry entry = WingmanRegistry.get(aircraft.getUniqueID());
        if (entry == null || entry.order == null || !entry.order.hasType(MissionType.CAS) || entry.autoState != AutonomousState.ON_STATION) return null;
        SimulationData.Site site = site(aircraft);
        Entity target = world.getEntityFromUuid(aircraft.getEntityData().getCompoundTag(ParkedVehicleAccess.MCHELI_ASSIGNMENT).getUniqueId("WarTarget"));
        if (!authorized(aircraft, site, target)) return null;
        PilotPolicy.Decision decision = decision(aircraft, target); MCH_WeaponSet chosen = weapon(aircraft, decision.weapon);
        if (decision.egress || chosen == null) return null;
        entry.weaponType = chosen.getInfo().type;
        return target;
    }
    public static boolean useFinite(MCH_WeaponSet set, MCH_WeaponParam shot) {
        if (!assigned(shot.entity)) return false;
        MCH_EntityAircraft aircraft = (MCH_EntityAircraft)shot.entity; WorldServer world = (WorldServer)aircraft.world;
        Entity target = resolveTarget(world, aircraft); SimulationData.Site site = site(aircraft);
        if (target == null || site == null || weapon(aircraft, decision(aircraft, target).weapon) != set) return false;
        NBTTagCompound assignment = aircraft.getEntityData().getCompoundTag(ParkedVehicleAccess.MCHELI_ASSIGNMENT);
        if (world.getTotalWorldTime() - assignment.getLong("WarLastRelease") < 10) return false;
        MCH_WeaponBase nativeWeapon = set.getCurrentWeapon();
        shot.user = aircraft.getRiddenByEntity(); if (shot.user == null) return false;
        if (nativeWeapon instanceof MCH_WeaponATMissile) {
            if (nativeWeapon.getGuidanceSystem() == null) return false;
            nativeWeapon.getGuidanceSystem().setTarget(target); shot.option1 = target.getEntityId();
        }
        shot.isInfinity = false;
        boolean released;
        try { released = set.use(shot); }
        finally { if (nativeWeapon instanceof MCH_WeaponATMissile) nativeWeapon.getGuidanceSystem().clearLock(); }
        if (released) {
            for (MCH_EntityBaseBullet bullet : world.getEntitiesWithinAABB(MCH_EntityBaseBullet.class, aircraft.getEntityBoundingBox().grow(8))) {
                if (!(bullet instanceof MCH_EntityATMissile) || bullet.shootingAircraft != aircraft || bullet.targetEntity != target || bullet.getEntityData().hasKey(FLIGHT, 10)) continue;
                NBTTagCompound flight = new NBTTagCompound(); flight.setUniqueId("Aircraft", aircraft.getUniqueID());
                flight.setUniqueId("Site", site.id); flight.setUniqueId("Target", target.getUniqueID()); flight.setString("Faction", site.owner);
                bullet.getEntityData().setTag(FLIGHT, flight);
            }
            assignment.setInteger("WarReleases", Math.addExact(assignment.getInteger("WarReleases"), 1));
            assignment.setLong("WarLastRelease", world.getTotalWorldTime());
            aircraft.getEntityData().setLong("RdpFiredAt", world.getTotalWorldTime());
            try {
                if (assignment.hasUniqueId("StrikeLedger")) com.rdp.militarycore.world.EscalationTracker.get(world).recordFactionAction(
                        site.owner, assignment.getUniqueId("StrikeLedger"), FactionWarPolicy.Action.STRIKE, world.getTotalWorldTime());
            } catch (com.rdp.militarycore.persistence.ValidatedSavedData.Unavailable unreadable) { /* Native shot is factual; no escalation reward from unreadable history. */ }
            McHeliAir.persist(aircraft);
        }
        return released;
    }
    public static boolean permitsGuidance(MCH_EntityBaseBullet bullet) {
        if (!(bullet.world instanceof WorldServer) || !bullet.getEntityData().hasKey(FLIGHT, 10)) return true;
        NBTTagCompound flight = bullet.getEntityData().getCompoundTag(FLIGHT); WorldServer world = (WorldServer)bullet.world;
        if (!flight.hasUniqueId("Aircraft") || !flight.hasUniqueId("Site") || !flight.hasUniqueId("Target")) return false;
        Entity entity = world.getEntityFromUuid(flight.getUniqueId("Aircraft"));
        Entity target = world.getEntityFromUuid(flight.getUniqueId("Target"));
        if (!(entity instanceof MCH_EntityAircraft) || !McHeliMissionLedger.readable(world)) return false;
        MCH_EntityAircraft aircraft = (MCH_EntityAircraft)entity; SimulationData.Site site = site(aircraft);
        if (site == null || !site.id.equals(flight.getUniqueId("Site")) || !site.owner.equals(flight.getString("Faction"))
                || !authorized(aircraft, site, target)) return false;
        bullet.setTargetEntity(target); return true;
    }
    private static SimulationData.Site site(MCH_EntityAircraft aircraft) {
        FactionCore core = FactionCore.INSTANCE;
        if (core == null || core.getSimulation() == null || !core.getSimulation().isLoaded() || !McHeliVehicleProvider.factionWingmanReady()
                || !(aircraft.world instanceof WorldServer) || !aircraft.world.getMinecraftServer().isCallingFromMinecraftThread()) return null;
        SimulationData.Asset asset = core.getSimulation().activeAsset(aircraft);
        SimulationData.Site site = asset == null ? null : core.getSimulation().data().getSite(asset.siteId);
        return site != null && asset.owner.equals(site.owner) && core.getSimulation().data().canUseSite(site.id)
                && core.getSimulation().data().serviceAvailable(site.id) && ParkedVehicleAccess.mcheliAssigned(aircraft)
                && McHeliAir.inAirspace((WorldServer)aircraft.world, site, aircraft.getPosition()) ? site : null;
    }
    private static boolean authorized(MCH_EntityAircraft aircraft, SimulationData.Site site, Entity target) {
        FactionCore core = FactionCore.INSTANCE;
        if (site == null || target == null || target == aircraft || !target.isEntityAlive() || !target.isAddedToWorld()
                || target.world != aircraft.world || aircraft.isMountedEntity(target) || aircraft.getDistanceSq(target) > 256 * 256
                || core.warfare() == null || !core.warfare().weaponsFree((WorldServer)aircraft.world, site)
                || !StationedDefenseCrew.authorizes((WorldServer)aircraft.world, site, aircraft)
                || !SiteCombat.hostile(core, core.getSimulation().data(), site.owner, target)
                || !core.getSimulation().permitsDefenseTerritory((WorldServer)aircraft.world, target.getPosition(), site.owner)) return false;
        ThreatBoard.Kind kind = WarfareRuntime.classify(target);
        if (kind != ThreatBoard.Kind.INFANTRY && kind != ThreatBoard.Kind.ARMOR && kind != ThreatBoard.Kind.LOGISTICS) return false;
        boolean observed = core.warfare().board().contacts(site.owner, aircraft.dimension, aircraft.world.getTotalWorldTime()).stream()
                .anyMatch(row -> row.target.equals(target.getUniqueID()) && row.iff == ThreatBoard.Iff.HOSTILE && row.confidence >= .6);
        if (!observed) return false;
        double radius = 12;
        if (aircraft.getWeapons() == null) return false;
        for (MCH_WeaponSet set : aircraft.getWeapons()) if (set != null && set.getInfo() != null) {
            MCH_WeaponInfo info = set.getInfo();
            if (!Float.isFinite(info.explosionRadius) || !Float.isFinite(info.explosionDamageRadius)) return false;
            radius = Math.max(radius, Math.max(info.explosionRadius, Math.max(info.explosionDamageRadius, Math.abs((double)info.explosion) * 2)));
            if (info.isFAE || info.bomblet > 0 || radius > 128) return false;
        }
        return aircraft.world.getEntitiesWithinAABB(EntityLivingBase.class, target.getEntityBoundingBox().grow(radius),
                nearby -> nearby != target && nearby != aircraft.getRiddenByEntity() && !SiteCombat.hostile(core, core.getSimulation().data(), site.owner, nearby)).isEmpty();
    }
    private static PilotPolicy.Decision decision(MCH_EntityAircraft aircraft, Entity target) {
        NBTTagCompound pilot = aircraft.getRiddenByEntity() == null ? null : PersonnelSavedData.get((WorldServer)aircraft.world).find(aircraft.getRiddenByEntity().getUniqueID());
        ThreatBoard.Kind kind = WarfareRuntime.classify(target);
        PilotPolicy.Target type = kind == ThreatBoard.Kind.ARMOR ? PilotPolicy.Target.ARMOR : kind == ThreatBoard.Kind.LOGISTICS ? PilotPolicy.Target.CONVOY : PilotPolicy.Target.INFANTRY;
        SimulationData.Site site = site(aircraft);
        AirDominance.Result dominance = FactionCore.INSTANCE.warfare().dominance((WorldServer)aircraft.world, site.owner, target.getPosition());
        return PilotPolicy.decide(new PilotPolicy.Context(type, pilot == null ? 0 : pilot.getInteger("Experience"), pilot == null ? 0 : pilot.getInteger("Fatigue"),
                dominance.score, aircraft.getMaxFuel() <= 0 ? 0 : Math.min(100, aircraft.getFuel() * 100 / aircraft.getMaxFuel()), 0, false, dominance.observedEnemySams > 0, true,
                aircraft.world.isThundering(), false, true));
    }
    private static MCH_WeaponSet weapon(MCH_EntityAircraft aircraft, PilotPolicy.Weapon requested) {
        MCH_WeaponSet[] sets = aircraft.getWeapons(); if (sets == null) return null;
        for (MCH_WeaponSet set : sets) {
            if (set == null || set.getInfo() == null || set.getAmmo() < 1 || set.getCurrentWeapon() == null) continue;
            MCH_WeaponBase nativeWeapon = set.getCurrentWeapon();
            if (requested == PilotPolicy.Weapon.GUIDED && nativeWeapon instanceof MCH_WeaponATMissile
                    && GuidanceGuarded.class.isAssignableFrom(MCH_EntityATMissile.class)
                    || requested == PilotPolicy.Weapon.GUN && (nativeWeapon instanceof MCH_WeaponMachineGun1 || nativeWeapon instanceof MCH_WeaponMachineGun2)
                    || requested == PilotPolicy.Weapon.ROCKET && nativeWeapon instanceof MCH_WeaponRocket) return set;
        }
        return null;
    }
}
