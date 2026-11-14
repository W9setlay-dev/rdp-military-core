package com.rdp.militarycore.campaign;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

import java.util.UUID;

/** Initial authored field station. All changes are submitted through Rewriter. */
final class FieldStationLayout {
    private static final int WIDTH = 7;
    private static final int HEIGHT = 4;
    private static final int DOOR = 3;
    private final AuthoredSites sites = new AuthoredSites();

    FieldStationLayout() throws ReflectiveOperationException {}

    static BlockPos archive(BlockPos origin) { return origin.add(1, 1, 3); }
    static BlockPos actor(BlockPos origin) { return origin.add(5, 1, 3); }

    NBTTagCompound submit(WorldServer world, BlockPos origin, UUID facility) throws ReflectiveOperationException {
        BlockPos end = origin.add(WIDTH - 1, HEIGHT - 1, WIDTH - 1);
        NBTTagList cells = new NBTTagList();
        for (int y = 0; y < HEIGHT; y++) {
            for (int z = 0; z < WIDTH; z++) {
                for (int x = 0; x < WIDTH; x++) {
                    AuthoredSites.cell(cells, origin.add(x, y, z), Blocks.AIR, blockAt(x, y, z));
                }
            }
        }
        return sites.submit(world, origin, end, facility, FieldStationData.SITE, 1, cells);
    }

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

    private static Block blockAt(int x, int y, int z) {
        if (y == 0) return Blocks.STONEBRICK;
        if (y == HEIGHT - 1) return x == DOOR && z == DOOR ? Blocks.GLOWSTONE : Blocks.STONEBRICK;
        if (z == 0 || z == WIDTH - 1) return x == DOOR ? Blocks.AIR : Blocks.STONEBRICK;
        if (x == 0 || x == WIDTH - 1) return y == 2 ? Blocks.GLASS : Blocks.STONEBRICK;
        return x == 1 && y == 1 && z == 3 ? Blocks.BOOKSHELF : Blocks.AIR;
    }
}
