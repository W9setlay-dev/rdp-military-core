package com.rdp.militarycore.campaign;

import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

final class OldFactoryLayout {
    private static final int WIDTH = 13;
    private static final int DEPTH = 9;
    private static final int HEIGHT = 6;
    private static final int AISLE = 6;

    static BlockPos end(BlockPos origin) { return origin.add(WIDTH - 1, HEIGHT - 1, DEPTH - 1); }
    static BlockPos survey(BlockPos origin) { return origin.add(3, 1, 4); }
    static BlockPos repairCell(BlockPos origin) { return origin.add(4, 1, 4); }
    static BlockPos sensor(BlockPos origin) { return origin.add(9, 1, 2); }

    static void checkTerrain(WorldServer world, BlockPos origin) {
        for (int z = 0; z < DEPTH; z++) {
            for (int x = 0; x < WIDTH; x++) {
                FieldStationLayout.checkColumn(world, origin.add(x, 0, z), HEIGHT);
            }
        }
        FieldStationLayout.checkColumn(world, origin.add(AISLE, 0, -1), 3);
        FieldStationLayout.checkColumn(world, origin.add(AISLE, 0, DEPTH), 3);
    }

    static NBTTagList cells(BlockPos origin, int revision) {
        NBTTagList cells = new NBTTagList();
        if (revision == 2) {
            AuthoredSites.cell(cells, survey(origin), Blocks.IRON_BLOCK, Blocks.OBSIDIAN);
            AuthoredSites.cell(cells, repairCell(origin), Blocks.IRON_BLOCK, Blocks.AIR);
        } else if (revision == 3) {
            AuthoredSites.cell(cells, repairCell(origin), Blocks.AIR, Blocks.IRON_BLOCK);
        } else {
            throw new IllegalArgumentException("Unknown factory revision");
        }
        return cells;
    }

}
