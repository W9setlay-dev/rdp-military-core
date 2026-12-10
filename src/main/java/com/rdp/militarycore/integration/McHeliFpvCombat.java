package com.rdp.militarycore.integration;

import com.norwood.mcheli.aircraft.MCH_EntityAircraft;
import com.norwood.mcheli.helicopter.MCH_EntityHeli;
import com.norwood.mcheli.weapon.MCH_WeaponBase;
import com.norwood.mcheli.weapon.MCH_WeaponParam;
import com.norwood.mcheli.weapon.MCH_WeaponSet;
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
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.util.Comparator;
import java.util.Objects;

/** Faction-owned FPV strike policy and finite native payload handling. */
public final class McHeliFpvCombat {
    private static final String ASSIGNMENT = ParkedVehicleAccess.MCHELI_ASSIGNMENT;
    private static final int TARGET_RANGE = 264;

    private McHeliFpvCombat() {}

    static boolean supportsType(String type) {
        return RcSiteConfig.supportsFpvType(type);
    }

    public static boolean isAssigned(Entity entity) {
        return entity instanceof MCH_EntityAircraft
                && ParkedVehicleAccess.mcheliAssigned(entity)
                && "FPV".equals(entity.getEntityData().getCompoundTag(ASSIGNMENT).getString("Duty"))
                && supportsType("mcheli:" + ((MCH_EntityAircraft) entity).getTypeName());
    }

    private static String payloadName(String type) {
        if ("mcheli:fpvof34".equals(type)) return "fpvbombaa";
        if ("mcheli:fpvskyrusoriz".equals(type)) return "fpvbombat";
        return null;
    }

    static String diagnose(RcSiteConfig.Slot slot) {
        if (!McHeliVehicleProvider.isFpvVerified()) return "Exact McHeliCE FPV provider required";
        if (!supportsType(slot.type)) return "Unsupported FPV model " + slot.type;
        if (slot.ammunition != 1 || slot.gunnerSeat >= 0) return "FPV requires one finite payload and no gunner seat";
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(slot.type));
        if (!(item instanceof com.norwood.mcheli.helicopter.MCH_ItemHeli)) {
            return "FPV registry item is unavailable " + slot.type;
        }
        com.norwood.mcheli.aircraft.MCH_AircraftInfo info =
                ((com.norwood.mcheli.aircraft.MCH_ItemAircraft) item).getAircraftInfo();
        if (info == null || !info.isUAV || !info.isSmallUAV
                || !info.name.equals(new ResourceLocation(slot.type).getPath())) {
            return "FPV model is not the verified small UAV " + slot.type;
        }
        return slot.initialPower > McHeliAir.reserve(info.maxFuel) + 12
                ? null : "FPV requires fuel above its reserve";
    }

    static boolean assigned(MCH_EntityAircraft aircraft) {
        return aircraft instanceof MCH_EntityHeli && ParkedVehicleAccess.mcheliAssigned(aircraft)
                && "FPV".equals(aircraft.getEntityData().getCompoundTag(ASSIGNMENT).getString("Duty"))
                && supportsType("mcheli:" + aircraft.getTypeName())
                && McHeliVehicleProvider.isFpvVerified();
    }

    static boolean loadoutMatches(MCH_EntityAircraft aircraft) {
        if (!(aircraft instanceof MCH_EntityHeli) || !aircraft.isUAV() || !aircraft.isSmallUAV()
                || !supportsType("mcheli:" + aircraft.getTypeName())) return false;
        String expected = payloadName("mcheli:" + aircraft.getTypeName());
        MCH_WeaponSet[] sets = aircraft.getWeapons();
        if (expected == null || sets == null) return false;
        MCH_WeaponSet payload = null;
        for (MCH_WeaponSet set : sets) {
            if (set == null || set.getInfo() == null) continue;
            String name = set.getInfo().name;
            if ("none".equalsIgnoreCase(name) || "dummy".equalsIgnoreCase(set.getInfo().type)) continue;
            if (payload != null) return false;
            payload = set;
        }
        if (payload == null) return false;
        MCH_WeaponBase weapon = payload.getFirstWeapon();
        return weapon != null && weapon.getInfo() != null
                && expected.equalsIgnoreCase(weapon.getInfo().name)
                && "bomb".equalsIgnoreCase(weapon.getInfo().type)
                && weapon instanceof com.norwood.mcheli.weapon.MCH_WeaponBomb
                && payload.getMagSize() == 1 && payload.getMaxAmmo() == 1;
    }

    static boolean armOnce(MCH_EntityAircraft aircraft, net.minecraft.nbt.NBTTagCompound assignment) {
        if (!loadoutMatches(aircraft)) return false;
        MCH_WeaponSet payload = payloadSet(aircraft);
        if (payload == null) return false;
        if (!assignment.getBoolean("FpvAmmoInitialized")) {
            if (payload.getAmmo() == 0 && payload.getRestAllAmmoNum() == 0
                    && assignment.getInteger("InitialAmmo") == 1) {
                payload.setReserveAmmo(1);
            }
            if (payload.getAmmo() == 0 && payload.getRestAllAmmoNum() > 0) {
                payload.reloadMag();
            }
            payload.setReserveAmmo(0);
            if (payload.getAmmo() > 1) payload.setAmmo(1);
            if (payload.getAmmo() != 1) return false;
            assignment.setBoolean("FpvAmmoInitialized", true);
        } else {
            payload.setReserveAmmo(0);
            if (payload.getAmmo() > 1) payload.setAmmo(1);
        }
        return assignment.getBoolean("FpvAmmoInitialized");
    }

    public static boolean isManaged(Entity entity) {
        if (!(entity instanceof MCH_EntityAircraft) || !assigned((MCH_EntityAircraft) entity)) return false;
        return loadoutMatches((MCH_EntityAircraft) entity);
    }

    public static Entity resolveTarget(WorldServer world, Entity entity) {
        if (!(entity instanceof MCH_EntityAircraft) || !isManaged(entity)) return null;
        MCH_EntityAircraft aircraft = (MCH_EntityAircraft) entity;
        WingmanEntry order = WingmanRegistry.get(aircraft.getUniqueID());
        if (order == null || order.order == null || !order.order.hasType(MissionType.STRIKE)
                || order.autoState != AutonomousState.STRIKE_PASS) return null;
        SimulationData.Site site = site(world, aircraft);
        if (site == null || !StationedDefenseCrew.authorizes(world, site, aircraft)
                || !SiteCombat.frontlineAlert(FactionCore.INSTANCE, world, site)) return null;
        SimulationRuntime runtime = FactionCore.INSTANCE.getSimulation();
        Entity target = world.loadedEntityList.stream()
                .filter(candidate -> authorizedTarget(world, runtime, site, aircraft, candidate))
                .min(Comparator.comparingDouble(aircraft::getDistanceSq)).orElse(null);
        net.minecraft.nbt.NBTTagCompound assignment = aircraft.getEntityData().getCompoundTag(ASSIGNMENT);
        if (target == null) {
            assignment.removeTag("FpvTarget");
        } else {
            assignment.setUniqueId("FpvTarget", target.getUniqueID());
        }
        return target;
    }

    public static boolean useFinite(MCH_WeaponSet weapon, MCH_WeaponParam shot) {
        if (!isAssigned(shot.entity)) return weapon.use(shot);
        if (!(shot.entity instanceof MCH_EntityAircraft) || !isManaged(shot.entity)) return false;
        MCH_EntityAircraft aircraft = (MCH_EntityAircraft) shot.entity;
        net.minecraft.nbt.NBTTagCompound assignment = aircraft.getEntityData().getCompoundTag(ASSIGNMENT);
        WingmanEntry order = WingmanRegistry.get(aircraft.getUniqueID());
        if (!assignment.getBoolean("FpvAmmoInitialized") || assignment.getBoolean("FpvPayloadReleased")
                || payloadSet(aircraft) != weapon || !loadoutMatches(aircraft)
                || weapon.getAmmo() < 1 || weapon.getRestAllAmmoNum() != 0
                || !assignment.hasUniqueId("FpvTarget") || order == null || order.order == null
                || !order.order.hasType(MissionType.STRIKE) || order.autoState != AutonomousState.STRIKE_PASS) {
            return false;
        }
        WorldServer world = (WorldServer) aircraft.world;
        SimulationData.Site site = site(world, aircraft);
        Entity target = world.getEntityFromUuid(assignment.getUniqueId("FpvTarget"));
        if (site == null || !StationedDefenseCrew.authorizes(world, site, aircraft)
                || !SiteCombat.frontlineAlert(FactionCore.INSTANCE, world, site)
                || !authorizedTarget(world, FactionCore.INSTANCE.getSimulation(), site, aircraft, target)) {
            return false;
        }
        shot.isInfinity = false;
        weapon.setReserveAmmo(0);
        boolean fired = weapon.use(shot);
        if (fired) {
            assignment.setBoolean("FpvPayloadReleased", true);
            assignment.setLong("FpvPayloadReleasedAt", world.getTotalWorldTime());
            assignment.setUniqueId("FpvReleasedTarget", target.getUniqueID());
            assignment.setString("FpvPayloadReceipt", "NATIVE_USE_ACCEPTED");
            McHeliAir.persist(aircraft);
        }
        return fired;
    }

    private static MCH_WeaponSet payloadSet(MCH_EntityAircraft aircraft) {
        MCH_WeaponSet[] sets = aircraft.getWeapons();
        if (sets == null) return null;
        String expected = payloadName("mcheli:" + aircraft.getTypeName());
        for (MCH_WeaponSet set : sets) {
            if (set == null || set.getFirstWeapon() == null || set.getFirstWeapon().getInfo() == null) continue;
            if (expected != null && expected.equalsIgnoreCase(set.getFirstWeapon().getInfo().name)) return set;
        }
        return null;
    }

    private static SimulationData.Site site(WorldServer world, MCH_EntityAircraft aircraft) {
        if (FactionCore.INSTANCE == null || !McHeliVehicleProvider.isFpvVerified()
                || !Objects.requireNonNull(world.getMinecraftServer()).isCallingFromMinecraftThread()) return null;
        SimulationRuntime runtime = FactionCore.INSTANCE.getSimulation();
        if (runtime == null || !runtime.isLoaded() || runtime.data().getReadError() != null
                || runtime.data().requiresMigration()) return null;
        SimulationData.Asset asset = runtime.activeAsset(aircraft);
        if (asset == null || !aircraft.getUniqueID().equals(asset.id)
                || !Objects.equals(aircraft.getEntityData().getUniqueId(SiteDeployment.VEHICLE_SITE),
                asset.siteId)
                || !("rdp:rduc".equals(asset.owner) || "rdp:chaos_insurgency".equals(asset.owner))) return null;
        SimulationData.Site site = runtime.data().getSite(asset.siteId);
        if (site == null || !site.owner.equals(asset.owner) || !runtime.data().canUseSite(site.id)
                || !McHeliAir.inAirspace(world, site, aircraft.getPosition())
                || !RegisteredSites.loaded(world, site.bounds)) return null;
        return site;
    }

    private static boolean authorizedTarget(WorldServer world, SimulationRuntime runtime,
                                            SimulationData.Site site, MCH_EntityAircraft aircraft, Entity target) {
        if (target == null || target == aircraft || !target.isEntityAlive() || target.world != world
                || target.getDistanceSq(aircraft) > TARGET_RANGE * TARGET_RANGE
                || aircraft.isMountedEntity(target) || !SiteCombat.hostile(FactionCore.INSTANCE, runtime.data(),
                site.owner, target) || !outsideSiteBuffer(site, target.getPosition())
                || !collateralAreaClear(world, site, target)) return false;
        if (target instanceof EntityPlayer) {
            return SiteCombat.permitsPlayerEngagement(FactionCore.INSTANCE, world, site, target);
        }
        return runtime.checkpointChallenger(world, site.id, target);
    }

    static String status(MCH_EntityAircraft aircraft) {
        if (!isAssigned(aircraft)) return "";
        MCH_WeaponSet payload = payloadSet(aircraft);
        net.minecraft.nbt.NBTTagCompound assignment = aircraft.getEntityData().getCompoundTag(ASSIGNMENT);
        return " fpvPayload=" + (payload == null ? "UNAVAILABLE" : payload.getInfo().name)
                + " fpvAmmo=" + (payload == null ? 0 : payload.getAmmo() + payload.getRestAllAmmoNum())
                + " fpvRelease=" + assignment.getString("FpvPayloadReceipt")
                + (assignment.hasUniqueId("FpvReleasedTarget")
                    ? " fpvTarget=" + assignment.getUniqueId("FpvReleasedTarget") : "");
    }

    private static boolean outsideSiteBuffer(SimulationData.Site site, BlockPos target) {
        int margin = 16;
        return target.getX() < site.bounds.min.getX() - margin
                || target.getX() > site.bounds.max.getX() + margin
                || target.getZ() < site.bounds.min.getZ() - margin
                || target.getZ() > site.bounds.max.getZ() + margin;
    }

    private static boolean collateralAreaClear(WorldServer world, SimulationData.Site site, Entity target) {
        return world.getEntitiesWithinAABB(EntityLivingBase.class, target.getEntityBoundingBox().grow(12.0),
                nearby -> nearby != target && !SiteCombat.hostile(
                        FactionCore.INSTANCE, FactionCore.INSTANCE.getSimulation().data(), site.owner, nearby)).isEmpty();
    }
}
