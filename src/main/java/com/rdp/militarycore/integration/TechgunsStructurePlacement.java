package com.rdp.militarycore.integration;

import com.rdp.militarycore.simulation.SiteBounds;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class TechgunsStructurePlacement {
    private static final Logger LOGGER = LogManager.getLogger("rdp_military_techguns_structures");
    private static final int MILITARY_CAMP_HEIGHT = 8;

    private TechgunsStructurePlacement() {
    }

    public static void completed(World world, String structure, int minX, int minY, int minZ,
                                 int sizeX, int sizeY, int sizeZ, int rotation) {
        if (world == null || world.isRemote || world.provider.getDimension() != 0) return;
        try {
            SiteBounds bounds = bounds(world.provider.getDimension(), minX, minY, minZ, sizeX, sizeY, sizeZ, rotation);
            net.minecraft.server.MinecraftServer server = world.getMinecraftServer();
            if (server == null) return;
            Runnable record = () -> {
                TechgunsPlacementJournal.get(world).record(structure, bounds);
                MinecraftForge.EVENT_BUS.post(new TechgunsStructurePlacedEvent(world, structure, bounds));
            };
            if (server.isCallingFromMinecraftThread()) record.run();
            else server.addScheduledTask(record);
        } catch (ArithmeticException | IllegalArgumentException invalidBounds) {
            LOGGER.warn("Ignoring out-of-range Techguns placement bounds for {}", structure, invalidBounds);
        }
    }

    public static void militaryCampCompleted(World world, int minX, int minY, int minZ, int sizeX, int sizeZ) {
        completed(world, "MilitaryBaseStructure", minX, minY, minZ, sizeX, MILITARY_CAMP_HEIGHT, sizeZ, 0);
    }

    static SiteBounds bounds(int dimension, int minX, int minY, int minZ,
                             int sizeX, int sizeY, int sizeZ, int rotation) {
        if (rotation < 0 || rotation > 3 || sizeX < 1 || sizeY < 1 || sizeZ < 1
                || sizeX > 512 || sizeY > 256 || sizeZ > 512) {
            throw new IllegalArgumentException("Invalid Techguns structure dimensions or rotation");
        }
        int width = (rotation & 1) == 0 ? sizeX : sizeZ;
        int depth = (rotation & 1) == 0 ? sizeZ : sizeX;
        return new SiteBounds(dimension, new BlockPos(minX, minY, minZ),
                new BlockPos(Math.addExact(minX, width - 1), Math.addExact(minY, sizeY - 1),
                        Math.addExact(minZ, depth - 1)));
    }
}
