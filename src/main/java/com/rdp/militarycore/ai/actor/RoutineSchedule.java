package com.rdp.militarycore.ai.actor;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;

import java.util.Objects;

public final class RoutineSchedule {
    public final BlockPos duty;
    public final BlockPos rest;

    public RoutineSchedule(BlockPos duty, BlockPos rest) {
        this.duty = Objects.requireNonNull(duty).toImmutable();
        this.rest = Objects.requireNonNull(rest).toImmutable();
        if (duty.equals(rest)) throw new IllegalArgumentException("Duty and rest anchors must be distinct");
    }

    NBTTagCompound write() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setLong("Duty", duty.toLong());
        tag.setLong("Rest", rest.toLong());
        return tag;
    }

    static RoutineSchedule read(NBTTagCompound tag) {
        if (!tag.hasKey("Duty", 4) || !tag.hasKey("Rest", 4)) {
            throw new IllegalArgumentException("Missing routine anchors");
        }
        return new RoutineSchedule(BlockPos.fromLong(tag.getLong("Duty")), BlockPos.fromLong(tag.getLong("Rest")));
    }
}
