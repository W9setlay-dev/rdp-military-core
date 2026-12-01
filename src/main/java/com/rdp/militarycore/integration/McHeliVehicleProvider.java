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

    // Registry and read-only equipment state are qualified separately from movement and crew control.
    private static final String LAB_REGISTRY_SHA256 =
            "eaa3be682f1fd2961709edf87cc239bba05a031b04e55ffdb65139826ec91cab";

    private McHeliVehicleProvider() {}

    public static String verifiedHash(Entity entity) {
        if (!(entity instanceof MCH_EntityAircraft) || !isVerified()) return null;
        return PROVIDER_SHA256;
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
        if (!isVerified()) return null;
        MCH_EntityAircraft aircraft = (MCH_EntityAircraft) entity;
        MCH_AircraftInfo info = aircraft.getAcInfo();
        String definition = aircraft.getTypeName();
        if (info == null || definition == null || definition.isEmpty()) return null;
        int cargoSlots = Math.min(info.inventorySize, aircraft.getInventory().getSlots());
        return new AircraftProfile(category, definition, info.getNumSeat(), info.getNumRack(),
                cargoSlots, aircraft.getMaxFuel(), aircraft.isUAV());
    }

    public static boolean isVerified() {
        return ArchiveEvidence.MOVEMENT;
    }

    static boolean canReadRegistry() {
        return ArchiveEvidence.REGISTRY;
    }

    static boolean canObserveState() {
        return ArchiveEvidence.OBSERVATION;
    }

    // Forge fixes the provider archive for the life of this process.
    private static final class ArchiveEvidence {
        private static final Path SOURCE = ProviderArchive.sourceOf("mcheli");
        private static final boolean MOVEMENT = ProviderArchive.matches(SOURCE, PROVIDER_SHA256);
        private static final boolean REGISTRY = MOVEMENT || ProviderArchive.matches(SOURCE, LAB_REGISTRY_SHA256);
        private static final boolean OBSERVATION = REGISTRY;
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
        return isVerified() ? "McHeliCE 1.5.1 provider verified"
                : canReadRegistry() ? "McHeliCE Lab registry supported; Military vehicle control disabled for this archive"
                : "McHeli provider hash is unverified; vehicle control disabled";
    }
}
