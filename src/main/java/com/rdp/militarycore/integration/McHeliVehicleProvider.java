package com.rdp.militarycore.integration;

import com.norwood.mcheli.aircraft.MCH_AircraftInfo;
import com.norwood.mcheli.aircraft.MCH_EntityAircraft;
import com.norwood.mcheli.helicopter.MCH_EntityHeli;
import com.norwood.mcheli.plane.MCH_EntityPlane;
import com.norwood.mcheli.ship.MCH_EntityShip;
import com.rdp.militarycore.ai.adapters.NativeActorProviders;
import com.rdp.militarycore.ai.adapters.ProviderArchive;
import com.rdp.militarycore.simulation.AircraftProfile;
import net.minecraft.entity.Entity;

import java.nio.file.Path;

/** Evidence gate for enrolling the exact McHeliCE provider inspected for this integration. */
public final class McHeliVehicleProvider {
    public static final String PROVIDER_CLASS = MCH_EntityAircraft.class.getName();
    public static final String PROVIDER_SHA256 = NativeActorProviders.MCHELI_PROVIDER_SHA256;

    private static final String LAB_REGISTRY_SHA256 =
            "eaa3be682f1fd2961709edf87cc239bba05a031b04e55ffdb65139826ec91cab";

    private McHeliVehicleProvider() {}

    public static String verifiedHash(Entity entity) {
        if (!(entity instanceof MCH_EntityAircraft)) return null;
        MCH_EntityAircraft aircraft = (MCH_EntityAircraft) entity;
        if (isFpvVerified() && McHeliFpvCombat.supportsType("mcheli:" + aircraft.getTypeName())) {
            return LAB_REGISTRY_SHA256;
        }
        return isVerified() ? PROVIDER_SHA256 : null;
    }

    public static AircraftProfile aircraftProfile(Entity entity) {
        AircraftProfile.Category category;
        if (entity instanceof MCH_EntityHeli) {
            category = AircraftProfile.Category.HELICOPTER;
        } else if (entity instanceof MCH_EntityPlane) {
            category = AircraftProfile.Category.FIXED_WING;
        } else if (entity instanceof MCH_EntityShip) {
            category = AircraftProfile.Category.NAVAL;
        } else {
            return null;
        }
        if (verifiedHash(entity) == null) return null;
        MCH_EntityAircraft aircraft = (MCH_EntityAircraft) entity;
        MCH_AircraftInfo info = aircraft.getAcInfo();
        String definition = aircraft.getTypeName();
        if (info == null || definition == null || definition.isEmpty()) return null;
        int cargoSlots = Math.min(info.inventorySize, aircraft.getInventory().getSlots());
        return new AircraftProfile(category, definition, info.getNumSeat(), info.getNumRack(),
                cargoSlots, aircraft.getMaxFuel(), aircraft.isUAV());
    }

    public static boolean isVerified() {
        return ArchiveEvidence.HASH != null;
    }

    public static boolean isFpvVerified() {
        return ArchiveEvidence.FPV;
    }
    public static boolean isInterceptorVerified() {
        return (ArchiveEvidence.FPV || NativeActorProviders.MCHELI_INTERCEPTION_SHA256.equals(ArchiveEvidence.HASH))
                && FactionWingmanGuarded.class.isAssignableFrom(com.norwood.mcheli.wingman.handler.WingmanTickHandler.class);
    }
    public static boolean factionWingmanReady() {
        return isVerified() && FactionWingmanGuarded.class.isAssignableFrom(com.norwood.mcheli.wingman.handler.WingmanTickHandler.class);
    }

    static boolean canReadRegistry() {
        return canObserveState();
    }

    static boolean canObserveState() {
        return isVerified() || canObserveInterceptionFlags();
    }

    static boolean canObserveLabHardpoints() {
        return NativeActorProviders.MCHELI_LAB_SHA256.equals(ArchiveEvidence.HASH) || canObserveInterceptionFlags();
    }

    static boolean canObserveInterceptionFlags() {
        return ArchiveEvidence.INTERCEPTION_LAB;
    }

    public static boolean radarInvisible(Entity target) {
        if (!NativeActorProviders.MCHELI_RADAR_INVISIBLE_SHA256.equals(ArchiveEvidence.HASH)
                || !(target instanceof MCH_EntityAircraft)) return false;
        MCH_AircraftInfo info = ((MCH_EntityAircraft) target).getAcInfo();
        if (info == null || RadarEvidence.FIELD == null) return false;
        try {
            return RadarEvidence.FIELD.getBoolean(info);
        } catch (IllegalAccessException unavailable) {
            return false;
        }
    }

    // This extension is absent in the installed interception archive. Do not link it into
    // the common API surface; the exact radar-capable archive gate above remains required.
    private static final class RadarEvidence {
        static final java.lang.reflect.Field FIELD = field();
        private static java.lang.reflect.Field field() {
            try {
                java.lang.reflect.Field field = MCH_AircraftInfo.class.getField("radarInvisible");
                return field.getType() == boolean.class ? field : null;
            } catch (NoSuchFieldException unavailable) {
                return null;
            }
        }
    }

    static Entity combatController(Entity target) {
        if (!canObserveInterceptionFlags()) return null;
        Entity operator = null;
        Entity vehicle = target;
        if (target instanceof com.norwood.mcheli.weapon.MCH_EntityBaseBullet) {
            com.norwood.mcheli.weapon.MCH_EntityBaseBullet bullet =
                    (com.norwood.mcheli.weapon.MCH_EntityBaseBullet) target;
            operator = bullet.shootingEntity;
            vehicle = bullet.shootingAircraft;
            if (operator instanceof net.minecraft.entity.player.EntityPlayer || vehicle == null) return operator;
        }
        if (vehicle instanceof MCH_EntityAircraft) {
            MCH_EntityAircraft aircraft = (MCH_EntityAircraft) vehicle;
            Entity rider = aircraft.getRiddenByEntity();
            if (rider != null) return rider;
            if (aircraft.isUAV() && aircraft.getUavStation() != null) {
                Entity remote = aircraft.getUavStation().getOperator();
                if (remote != null) return remote;
            }
            if (vehicle != target) return vehicle;
        }
        return operator;
    }

    // Forge fixes the provider archive for the life of this process.
    private static final class ArchiveEvidence {
        private static final Path SOURCE = ProviderArchive.sourceOf("mcheli");
        private static final String HASH = NativeActorProviders.verifiedMcHeliArchive(SOURCE);
        private static final boolean INTERCEPTION_LAB =
                NativeActorProviders.MCHELI_INTERCEPTION_SHA256.equals(HASH)
                        || NativeActorProviders.MCHELI_RADAR_INVISIBLE_SHA256.equals(HASH);
        private static final boolean FPV = ProviderArchive.matches(SOURCE, LAB_REGISTRY_SHA256)
                || NativeActorProviders.MCHELI_RADAR_INVISIBLE_SHA256.equals(HASH);
    }

    public static String readiness(Entity entity) {
        if (verifiedHash(entity) == null) return "UNKNOWN native provider or entity unverified";
        MCH_EntityAircraft vehicle = (MCH_EntityAircraft) entity;
        if (vehicle.isDestroyed()) return "UNAVAILABLE native vehicle destroyed";
        if (vehicle.getAcInfo() == null) return "UNKNOWN native definition unavailable";
        if (vehicle.getMaxFuel() > 0 && !vehicle.canUseFuel(true)) return "DEGRADED native fuel unavailable";
        return "DEGRADED native entity verified; function requires a service observation"
                + " model " + vehicle.getTypeName() + " fuel " + vehicle.getFuel() + "/" + vehicle.getMaxFuel();
    }

    public static String status() {
        Path source = ProviderArchive.sourceOf("mcheli");
        if (source == null) return "McHeli provider missing";
        if (isVerified()) return "McHeliCE 1.5.1 standard vehicle provider verified";
        return isFpvVerified()
                ? "McHeliCE FPV provider verified; standard vehicle control disabled for this archive"
                : canReadRegistry() ? "McHeliCE registry supported; vehicle control disabled for this archive"
                : "McHeli provider hash is unverified; vehicle control disabled";
    }
}
