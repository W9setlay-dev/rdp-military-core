package com.rdp.militarycore.integration;

import com.rdp.militarycore.ai.adapters.ProviderArchive;
import net.minecraft.world.World;

import java.nio.file.Path;

public final class WarTechProvider {
    public static final String SHA256 = "6bbe1a31bb3efce6af35e4501e38c4cbad31cf137f70ef0173950658becda4e0";
    private static final Path SOURCE = ProviderArchive.sourceOf("wartecmod");
    private static final boolean VERIFIED = ProviderArchive.matches(SOURCE, SHA256);

    private WarTechProvider() {}

    public static boolean verified() {
        return VERIFIED;
    }

    public static boolean hasFlightCapacity(World world) throws ReflectiveOperationException {
        if (!verified() || world == null || world.isRemote) return false;
        Class<?> loader = Class.forName("com.wartec.wartecmod.port.integration.MissileChunkLoader");
        return (Boolean) loader.getMethod("hasCapacity", World.class).invoke(null, world);
    }
}
