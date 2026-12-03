package com.rdp.militarycore.campaign;

import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

import java.util.UUID;

/** Coordinates and receipt lookup for field stations in earlier saves. */
final class FieldStationLayout {
    private static final int WIDTH = 7;
    private static final int HEIGHT = 4;
    private static final int DOOR = 3;
    private final AuthoredSites sites = new AuthoredSites();

    FieldStationLayout() throws ReflectiveOperationException {}

    static BlockPos archive(BlockPos origin) { return origin.add(1, 1, 3); }
    static BlockPos actor(BlockPos origin) { return origin.add(5, 1, 3); }

    NBTTagCompound status(WorldServer world, UUID job) throws ReflectiveOperationException {
        return sites.status(world, job);
    }

    static void checkTerrain(WorldServer world, BlockPos origin) {
        for (int z = 0; z < WIDTH; z++) {
            for (int x = 0; x < WIDTH; x++) {
                checkColumn(world, origin.add(x, 0, z), HEIGHT);
            }
        }
        checkColumn(world, origin.add(DOOR, 0, -1), 3);
        checkColumn(world, origin.add(DOOR, 0, WIDTH), 3);
    }

    static void checkColumn(WorldServer world, BlockPos base, int height) {
        if (base.getY() < 1 || base.getY() + height > world.provider.getActualHeight()
                || !world.getWorldBorder().contains(base) || !world.isBlockLoaded(base)) {
            throw new IllegalArgumentException("Station floor or approach is unavailable at " + base);
        }
        if (!world.getBlockState(base.down()).isFullCube()) {
            throw new IllegalArgumentException("Station requires solid ground at " + base.down());
        }
        for (int y = 0; y < height; y++) {
            if (world.getBlockState(base.up(y)).getBlock() != Blocks.AIR) {
                throw new IllegalArgumentException("Station requires clear air at " + base.up(y));
            }
        }
    }

}
