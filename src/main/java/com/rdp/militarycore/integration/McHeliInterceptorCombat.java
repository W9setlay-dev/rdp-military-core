package com.rdp.militarycore.integration;

import com.norwood.mcheli.aircraft.MCH_EntityAircraft;
import com.norwood.mcheli.helicopter.MCH_ItemHeli;
import com.norwood.mcheli.weapon.*;
import com.norwood.mcheli.wingman.mission.AutonomousState;
import com.norwood.mcheli.wingman.mission.MissionType;
import com.norwood.mcheli.wingman.wingman.WingmanEntry;
import com.norwood.mcheli.wingman.wingman.WingmanRegistry;
import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import java.util.Comparator;
import java.util.Objects;

/** Native AH-6X CAP with finite Stingers; all other weapons remain disabled. */
public final class McHeliInterceptorCombat {
    public static boolean readyForDominance(Entity entity) {
        if (!assigned(entity)) return false;
        MCH_EntityAircraft aircraft = (MCH_EntityAircraft)entity;
        SimulationData.Site site = site(aircraft);
        return site != null && !aircraft.isDestroyed() && hasAmmunition(aircraft) && aircraft.getFuel() > McHeliAir.reserve(aircraft.getMaxFuel())
                && StationedDefenseCrew.authorizes((WorldServer)aircraft.world, site, aircraft);
    }
    private static final String ASSIGNMENT = ParkedVehicleAccess.MCHELI_ASSIGNMENT;
    private static final String RESERVATION = "RdpDroneDefenseReservation";
    private static final String FLIGHT = "RdpDroneDefenseFlight";
    private McHeliInterceptorCombat() {}

    public static boolean assigned(Entity entity) {
        return entity instanceof MCH_EntityAircraft && ParkedVehicleAccess.mcheliAssigned(entity)
                && "INTERCEPTOR".equals(entity.getEntityData().getCompoundTag(ASSIGNMENT).getString("Duty"));
    }

    public static String hold(WorldServer world, SimulationData.Site site) {
        if (world == null || site == null || FactionCore.INSTANCE == null || !McHeliVehicleProvider.isInterceptorVerified()
                || !StationedDefenseCrew.authorizes(world, site, null)) return "HOLD: interceptor provider or live crew unavailable";
        SimulationRuntime runtime = FactionCore.INSTANCE.getSimulation();
        for (SimulationData.Asset asset : runtime.data().getAssets()) {
            Entity entity = world.getEntityFromUuid(asset.id);
            if (!site.id.equals(asset.siteId) || !site.owner.equals(asset.owner) || !assigned(entity)
                    || runtime.activeAsset(entity) == null || entity.isDead) continue;
            MCH_EntityAircraft aircraft = (MCH_EntityAircraft) entity;
            NBTTagCompound assignment = aircraft.getEntityData().getCompoundTag(ASSIGNMENT);
            if (weapon(aircraft) != null && !aircraft.isDestroyed()
                    && (assignment.getBoolean("InterceptorAmmoInitialized") ? hasAmmunition(aircraft)
                        : assignment.getInteger("InitialAmmo") > 0 && assignment.getInteger("InitialAmmo") <= 6)
                    && aircraft.getFuel() > McHeliAir.reserve(aircraft.getMaxFuel())
                    && McHeliAir.helipad(world, site, net.minecraft.util.math.BlockPos.fromLong(assignment.getLong("Pad"))) != null
                    && McHeliAir.validRoute(world, site, net.minecraft.util.math.BlockPos.fromLong(assignment.getLong("Pad")),
                        net.minecraft.util.math.BlockPos.fromLong(assignment.getLong("Post")))) return null;
        }
        return "operational interceptor UAV, ammunition and helipad unavailable";
    }

    static String diagnose(RcSiteConfig.Slot slot) {
        if (!McHeliVehicleProvider.isInterceptorVerified()) return "Verified McHeliCE interceptor provider and finite Wingman hooks required";
        if (!"mcheli:ah-6x".equals(slot.type) || slot.gunnerSeat >= 0
                || slot.ammunition < 1 || slot.ammunition > 6) return "Interceptor requires crewless AH-6X and 1..6 Stingers";
        net.minecraft.item.Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(slot.type));
        if (!(item instanceof MCH_ItemHeli)) return "Native AH-6X item unavailable";
        com.norwood.mcheli.aircraft.MCH_AircraftInfo info = ((MCH_ItemHeli) item).getAircraftInfo();
        return info != null && info.isUAV && slot.initialPower > McHeliAir.reserve(info.maxFuel) + 12
                ? null : "Interceptor requires native UAV and fuel above reserve";
    }

    static MCH_WeaponSet weapon(MCH_EntityAircraft aircraft) {
        if (!"ah-6x".equals(aircraft.getTypeName()) || !aircraft.isUAV() || aircraft.getWeapons() == null) return null;
        MCH_WeaponSet found = null;
        for (MCH_WeaponSet set : aircraft.getWeapons()) {
            if (set == null || set.getInfo() == null || !"aim92_l".equals(set.getInfo().name)) continue;
            if (found != null || !(set.getFirstWeapon() instanceof MCH_WeaponAAMissile)
                    || !"aamissile".equals(set.getInfo().type) || set.getMagSize() != 6
                    || set.getMaxAmmo() != 6 || set.getInfo().activeRadar || set.getInfo().passiveRadar) return null;
            found = set;
        }
        return found;
    }

    static boolean armOnce(MCH_EntityAircraft aircraft, NBTTagCompound assignment) {
        MCH_WeaponSet selected = weapon(aircraft);
        if (selected == null) return false;
        int initial = assignment.getInteger("InitialAmmo");
        if (initial < 1 || initial > 6) return false;
        for (MCH_WeaponSet set : aircraft.getWeapons()) {
            if (set == null) continue;
            set.setReserveAmmo(0);
            if (set != selected) set.setAmmo(0);
        }
        if (!assignment.getBoolean("InterceptorAmmoInitialized")) {
            selected.setAmmo(initial);
            assignment.setBoolean("InterceptorAmmoInitialized", true);
        }
        selected.setAmmo(Math.max(0, Math.min(selected.getAmmo(),
                initial - Math.max(0, assignment.getInteger("InterceptorReleases")))));
        return true;
    }

    static boolean hasAmmunition(MCH_EntityAircraft aircraft) {
        MCH_WeaponSet set = weapon(aircraft);
        return set != null && set.getAmmo() > 0;
    }

    private static SimulationData.Site site(MCH_EntityAircraft aircraft) {
        if (!(aircraft.world instanceof WorldServer) || aircraft.isDead || aircraft.isDestroyed()
                || !assigned(aircraft) || !McHeliVehicleProvider.isInterceptorVerified()
                || FactionCore.INSTANCE == null || !Objects.requireNonNull(aircraft.world.getMinecraftServer()).isCallingFromMinecraftThread()) return null;
        SimulationRuntime runtime = FactionCore.INSTANCE.getSimulation();
        if (runtime == null || !runtime.isLoaded() || !runtime.belongsToServer((WorldServer) aircraft.world)
                || runtime.data().requiresMigration() || runtime.data().getReadError() != null) return null;
        SimulationData.Asset asset = runtime.activeAsset(aircraft);
        SimulationData.Site site = asset == null ? null : runtime.data().getSite(asset.siteId);
        return site != null && site.owner.equals(asset.owner)
                && runtime.registeredSites().permitsNativeMissileDefense((WorldServer) aircraft.world, site)
                && runtime.data().canUseSite(site.id)
                && asset.siteId.equals(aircraft.getEntityData().getUniqueId(SiteDeployment.VEHICLE_SITE))
                && McHeliAir.inAirspace((WorldServer) aircraft.world, site, aircraft.getPosition()) ? site : null;
    }

    private static boolean authorized(MCH_EntityAircraft aircraft, SimulationData.Site site, Entity target) {
        if (site == null || target == null || target == aircraft || target.world != aircraft.world || target.isDead
                || !target.isAddedToWorld() || !target.isEntityAlive()
                || target instanceof MCH_EntityAircraft && ((MCH_EntityAircraft) target).isDestroyed()
                || aircraft.isMountedEntity(target)
                || !(target instanceof MCH_EntityAircraft
                || target instanceof com.wartec.wartecmod.port.entity.EntityCustomUav
                || target instanceof techguns.entities.npcs.AttackHelicopter)) return false;
        WorldServer world = (WorldServer) aircraft.world;
        SimulationRuntime runtime = FactionCore.INSTANCE.getSimulation();
        MCH_WeaponSet set = weapon(aircraft);
        if (set == null || !StationedDefenseCrew.authorizes(world, site, aircraft)
                || !InterceptionAuthority.protects(runtime, world, site, target.getPosition())
                || MCH_WeaponGuidanceSystem.isEntityOnGround(target, set.getInfo().lockMinHeight)
                || target.getDistanceSq(aircraft) > Math.pow(Math.min(264, set.getInfo().maxLockOnRange), 2)
                || world.rayTraceBlocks(aircraft.getPositionEyes(1), target.getPositionVector()) != null
                || McHeliVehicleProvider.radarInvisible(target)
                    && !StationedDefenseCrew.visualAuthorizes(world, site, target, aircraft)) return false;
        Entity pilot = target instanceof MCH_EntityAircraft ? ((MCH_EntityAircraft) target).getRiddenByEntity() : null;
        if (!(pilot instanceof EntityPlayer) && target instanceof MCH_EntityAircraft
                && ((MCH_EntityAircraft) target).getUavStation() != null) {
            pilot = ((MCH_EntityAircraft) target).getUavStation().getOperator();
        }
        Entity opponent = pilot instanceof EntityPlayer ? pilot : target;
        boolean playerOperator = opponent instanceof EntityPlayer;
        String aircraftFaction = SiteOperations.faction(FactionCore.INSTANCE, target);
        boolean hostileFaction = aircraftFaction != null
                && FactionCore.INSTANCE.areHostile(site.owner, aircraftFaction);
        boolean hostilePlayer = playerOperator
                && SiteCombat.hostile(FactionCore.INSTANCE, runtime.data(), site.owner, opponent);
        if (!permitsInterceptorTarget(aircraftFaction, hostileFaction, playerOperator, hostilePlayer)
                || playerOperator
                && !SiteCombat.permitsPlayerEngagement(FactionCore.INSTANCE, world, site, opponent)) return false;
        return world.getEntitiesWithinAABB(Entity.class, target.getEntityBoundingBox().grow(12),
                nearby -> nearby != target && nearby != opponent && nearby != aircraft
                        && (nearby instanceof EntityLivingBase || nearby instanceof MCH_EntityAircraft
                            || nearby instanceof com.wartec.wartecmod.port.entity.EntityCustomUav)
                        && !aircraft.isMountedEntity(nearby)
                        && !SiteCombat.hostile(FactionCore.INSTANCE, runtime.data(), site.owner, nearby)).isEmpty();
    }

    static boolean permitsInterceptorTarget(String aircraftFaction, boolean hostileFaction,
                                              boolean playerOperator, boolean hostilePlayer) {
        return SiteCombat.permitsFactionTarget(aircraftFaction, hostileFaction)
                && (!playerOperator || hostilePlayer);
    }

    static String diagnoseTarget(MCH_EntityAircraft aircraft, Entity target) {
        SimulationData.Site site = site(aircraft);
        if (site == null) return "SITE_DENIED";
        if (target == null) return "TARGET_MISSING";
        WorldServer world = (WorldServer) aircraft.world;
        SimulationRuntime runtime = FactionCore.INSTANCE.getSimulation();
        return "authorized=" + authorized(aircraft, site, target)
                + ",crew=" + StationedDefenseCrew.authorizes(world, site, aircraft)
                + ",protected=" + InterceptionAuthority.protects(runtime, world, site, target.getPosition())
                + ",hostile=" + SiteCombat.hostile(FactionCore.INSTANCE, runtime.data(), site.owner, target)
                + ",ground=" + MCH_WeaponGuidanceSystem.isEntityOnGround(target, Objects.requireNonNull(weapon(aircraft)).getInfo().lockMinHeight)
                + ",los=" + (world.rayTraceBlocks(aircraft.getPositionEyes(1), target.getPositionVector()) == null)
                + ",distance=" + aircraft.getDistance(target) + ",targetFaction=" + SiteOperations.faction(FactionCore.INSTANCE, target);
    }
    public static Entity resolveTarget(WorldServer world, Entity entity) {
        if (!assigned(entity)) return null;
        MCH_EntityAircraft aircraft = (MCH_EntityAircraft) entity;
        WingmanEntry entry = WingmanRegistry.get(aircraft.getUniqueID());
        SimulationData.Site site = site(aircraft);
        if (entry == null || entry.order == null || !entry.order.hasType(MissionType.CAP)
                || entry.autoState != AutonomousState.ON_STATION || !hasAmmunition(aircraft)) return null;
        Entity target = world.loadedEntityList.stream().filter(candidate -> authorized(aircraft, site, candidate)
                && !reserved(candidate)).min(Comparator.comparingDouble(aircraft::getDistanceSq)).orElse(null);
        NBTTagCompound assignment = aircraft.getEntityData().getCompoundTag(ASSIGNMENT);
        if (target == null) assignment.removeTag("InterceptorTarget");
        else assignment.setUniqueId("InterceptorTarget", target.getUniqueID());
        return target;
    }

    public static boolean reserved(Entity target) {
        if (target == null || !(target.world instanceof WorldServer)) return false;
        NBTTagCompound lease = target.getEntityData().getCompoundTag(RESERVATION);
        if (!lease.hasUniqueId("Aircraft")) return false;
        // The one-tick preparation lease covers native spawn before its UUID is known.
        if (!lease.hasUniqueId("Missile")) return lease.getLong("Until") >= target.world.getTotalWorldTime();
        Entity flight = ((WorldServer) target.world).getEntityFromUuid(Objects.requireNonNull(lease.getUniqueId("Missile")));
        if (flight == null) return lease.getLong("Until") >= target.world.getTotalWorldTime();
        return flight instanceof MCH_EntityAAMissile && !flight.isDead
                && target.getUniqueID().equals(flight.getEntityData().getCompoundTag(FLIGHT).getUniqueId("Target"));
    }

    private static boolean reservedByOtherLayer(Entity target, String owner) {
        return reserved(target) || WarTechProvider.hasDefenseReservation(target)
                || HbmMissileDefense.hasActiveInterceptor((WorldServer) target.world, target, owner);
    }

    public static boolean useFinite(MCH_WeaponSet set, MCH_WeaponParam shot) {
        if (!assigned(shot.entity)) return false;
        MCH_EntityAircraft aircraft = (MCH_EntityAircraft) shot.entity;
        SimulationData.Site site = site(aircraft);
        NBTTagCompound assignment = aircraft.getEntityData().getCompoundTag(ASSIGNMENT);
        WingmanEntry entry = WingmanRegistry.get(aircraft.getUniqueID());
        if (site == null || entry == null || entry.order == null || !entry.order.hasType(MissionType.CAP)
                || entry.autoState != AutonomousState.ON_STATION || weapon(aircraft) != set
                || !assignment.getBoolean("InterceptorAmmoInitialized") || !hasAmmunition(aircraft)
                || !assignment.hasUniqueId("InterceptorTarget")) return false;
        WorldServer world = (WorldServer) aircraft.world;
        Entity target = world.getEntityFromUuid(Objects.requireNonNull(assignment.getUniqueId("InterceptorTarget")));
        if (!authorized(aircraft, site, target) || reservedByOtherLayer(target, site.owner)
                || !(set.getCurrentWeapon() instanceof MCH_WeaponAAMissile)) return false;
        MCH_WeaponAAMissile nativeWeapon = (MCH_WeaponAAMissile) set.getCurrentWeapon();
        NBTTagCompound lease = new NBTTagCompound();
        lease.setUniqueId("Aircraft", aircraft.getUniqueID());
        lease.setLong("Until", world.getTotalWorldTime() + 400);
        target.getEntityData().setTag(RESERVATION, lease);
        shot.isInfinity = false;
        shot.automaticDefense = true;
        shot.option1 = target.getEntityId();
        shot.user = aircraft;
        set.setReserveAmmo(0);
        boolean accepted = false;
        try {
            nativeWeapon.guidanceSystem.setTarget(target);
            accepted = set.use(shot);
            if (accepted) {
                assignment.setInteger("InterceptorReleases", assignment.getInteger("InterceptorReleases") + 1);
                assignment.setLong("InterceptorLastRelease", world.getTotalWorldTime());
                for (Entity entity : world.loadedEntityList) {
                    if (!(entity instanceof MCH_EntityAAMissile)) continue;
                    MCH_EntityAAMissile missile = (MCH_EntityAAMissile) entity;
                    if (missile.shootingAircraft != aircraft || missile.targetEntity != target || missile.isDead
                            || missile.getEntityData().hasKey(FLIGHT, 10)) continue;
                    NBTTagCompound flight = new NBTTagCompound();
                    flight.setUniqueId("Target", target.getUniqueID());
                    flight.setUniqueId("Aircraft", aircraft.getUniqueID());
                    flight.setUniqueId("Site", site.id);
                    missile.getEntityData().setTag(FLIGHT, flight);
                    lease.setUniqueId("Missile", missile.getUniqueID());
                    break;
                }
                McHeliAir.persist(aircraft);
            }
            return accepted;
        } finally {
            nativeWeapon.guidanceSystem.clearLock();
            if (!accepted && target.getEntityData().getCompoundTag(RESERVATION) == lease) {
                target.getEntityData().removeTag(RESERVATION);
            }
        }
    }

    public static boolean permitsGuidance(MCH_EntityAAMissile missile) {
        if (!missile.getEntityData().hasKey(FLIGHT, 10)) return true;
        if (!(missile.world instanceof WorldServer)) return false;
        NBTTagCompound flight = missile.getEntityData().getCompoundTag(FLIGHT);
        Entity shooter = ((WorldServer) missile.world).getEntityFromUuid(Objects.requireNonNull(flight.getUniqueId("Aircraft")));
        if (!(shooter instanceof MCH_EntityAircraft) || shooter.isDead || !assigned(shooter)) return false;
        MCH_EntityAircraft aircraft = (MCH_EntityAircraft) shooter;
        SimulationData.Site site = site(aircraft);
        return site != null && site.id.equals(flight.getUniqueId("Site")) && missile.targetEntity != null
                && Objects.equals(flight.getUniqueId("Target"), missile.targetEntity.getUniqueID())
                && authorized(aircraft, site, missile.targetEntity);
    }
}
