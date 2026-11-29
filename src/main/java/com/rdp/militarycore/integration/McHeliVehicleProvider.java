package com.rdp.militarycore.integration;

import com.norwood.mcheli.aircraft.MCH_AircraftInfo;
import com.norwood.mcheli.aircraft.MCH_EntityAircraft;
import com.norwood.mcheli.helicopter.MCH_EntityHeli;
import com.norwood.mcheli.plane.MCH_EntityPlane;
import com.rdp.militarycore.ai.adapters.ProviderArchive;
import com.rdp.militarycore.simulation.AircraftProfile;
import net.minecraft.entity.Entity;

import java.nio.file.Path;

/** Evidence gate for enrolling the exact McHeliCE provider inspected for this integration. */
public final class McHeliVehicleProvider {
    public static final String PROVIDER_CLASS = MCH_EntityAircraft.class.getName();
    public static final String PROVIDER_SHA256 =
            "7e5cc5864763450c956325460c273726ef82c99f6a2c925d190ead1e3de1c703";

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
        return ProviderArchive.matches(ProviderArchive.sourceOf("mcheli"), PROVIDER_SHA256);
    }

    public static String status() {
        Path source = ProviderArchive.sourceOf("mcheli");
        if (source == null) return "McHeli provider missing";
        return ProviderArchive.matches(source, PROVIDER_SHA256)
                ? "McHeliCE 1.5.1 provider verified"
                : "McHeli provider hash is unverified; vehicle control disabled";
    }
}
