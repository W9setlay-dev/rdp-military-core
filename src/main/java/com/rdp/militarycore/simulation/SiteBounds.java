package com.rdp.militarycore.simulation;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;

/** Inclusive bounds in one dimension. The chunk limit bounds index insertion costs. */
public final class SiteBounds {
    private static final long MAX_CHUNKS = 1024;
    public final int dimension;
    public final BlockPos min;
    public final BlockPos max;

    public SiteBounds(int dimension, BlockPos min, BlockPos max) {
        long width = (long) (max.getX() >> 4) - (min.getX() >> 4) + 1;
        long depth = (long) (max.getZ() >> 4) - (min.getZ() >> 4) + 1;
        if (min.getX() > max.getX() || min.getY() > max.getY() || min.getZ() > max.getZ()
                || min.getX() < -30_000_000 || max.getX() > 30_000_000
                || min.getZ() < -30_000_000 || max.getZ() > 30_000_000
                || min.getY() < -33_554_432 || max.getY() > 33_554_431
                || width * depth > MAX_CHUNKS) {
            throw new IllegalArgumentException("Invalid or oversized site bounds");
        }
        this.dimension = dimension;
        this.min = min.toImmutable();
        this.max = max.toImmutable();
    }

    public boolean contains(BlockPos position) {
        return position.getX() >= min.getX() && position.getX() <= max.getX()
                && position.getY() >= min.getY() && position.getY() <= max.getY()
                && position.getZ() >= min.getZ() && position.getZ() <= max.getZ();
    }

    /** Tests whether two inclusive footprints intersect in the same dimension. */
    public boolean overlaps(SiteBounds other) {
        return dimension == other.dimension
                && min.getX() <= other.max.getX() && max.getX() >= other.min.getX()
                && min.getY() <= other.max.getY() && max.getY() >= other.min.getY()
                && min.getZ() <= other.max.getZ() && max.getZ() >= other.min.getZ();
    }

    void write(NBTTagCompound tag) {
        tag.setInteger("Dimension", dimension);
        writePosition(tag, "Min", min);
        writePosition(tag, "Max", max);
    }

    private static void writePosition(NBTTagCompound tag, String key, BlockPos position) {
        tag.setIntArray(key, new int[]{position.getX(), position.getY(), position.getZ()});
    }

    private static BlockPos readPosition(NBTTagCompound tag, String key) {
        int[] coordinates = tag.getIntArray(key);
        if (coordinates.length != 3) {
            throw new IllegalArgumentException("Invalid position " + key);
        }
        return new BlockPos(coordinates[0], coordinates[1], coordinates[2]);
    }

    static SiteBounds read(NBTTagCompound tag) {
        return new SiteBounds(SimulationData.requireInt(tag, "Dimension"),
                readPosition(tag, "Min"), readPosition(tag, "Max"));
    }
}
