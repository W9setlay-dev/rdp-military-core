package com.rdp.militarycore.campaign;

import net.minecraft.block.Block;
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
        if (revision == 1) {
            for (int y = 0; y < HEIGHT; y++) {
                for (int z = 0; z < DEPTH; z++) {
                    for (int x = 0; x < WIDTH; x++) {
                        AuthoredSites.cell(cells, origin.add(x, y, z), Blocks.AIR, initialBlock(x, y, z));
                    }
                }
            }
        } else if (revision == 2) {
            AuthoredSites.cell(cells, survey(origin), Blocks.IRON_BLOCK, Blocks.OBSIDIAN);
            AuthoredSites.cell(cells, repairCell(origin), Blocks.IRON_BLOCK, Blocks.AIR);
        } else if (revision == 3) {
            AuthoredSites.cell(cells, repairCell(origin), Blocks.AIR, Blocks.IRON_BLOCK);
        } else {
            throw new IllegalArgumentException("Unknown factory revision");
        }
        return cells;
    }

    private static Block initialBlock(int x, int y, int z) {
        if (y == 0) return Blocks.STONEBRICK;
        if (y == HEIGHT - 1) return z == 4 ? Blocks.GLASS : Blocks.BRICK_BLOCK;
        if (z == 0 || z == DEPTH - 1) {
            if (Math.abs(x - AISLE) <= 1 && y < 4) return Blocks.AIR;
            return Blocks.BRICK_BLOCK;
        }
        if (x == 0 || x == WIDTH - 1) return y == 3 && z % 2 == 0 ? Blocks.GLASS : Blocks.BRICK_BLOCK;
        if (y == 4 && z % 3 == 1) return x == AISLE ? Blocks.GLOWSTONE : Blocks.IRON_BLOCK;
        if (y == 1 && z == 4 && (x == 3 || x == 4 || x == 9)) return Blocks.IRON_BLOCK;
        if (y == 1 && z == 2 && x == 9) return Blocks.CRAFTING_TABLE;
        return Blocks.AIR;
    }
}
