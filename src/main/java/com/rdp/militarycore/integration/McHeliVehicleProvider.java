package com.rdp.militarycore.integration;

import com.norwood.mcheli.aircraft.MCH_EntityAircraft;
import com.rdp.militarycore.ai.adapters.ProviderArchive;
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
