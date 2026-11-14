package com.rdp.militarycore.campaign;

import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import java.lang.reflect.Method;
import java.util.UUID;

/** The version 1 authored placement contract shared by campaign sites. */
final class AuthoredSites {
    private final Method submit;
    private final Method status;

    AuthoredSites() throws ReflectiveOperationException {
        Class<?> api = Class.forName("com.rdp.chunkrewriter.api.AuthoredStructureAPI");
        submit = api.getMethod("submit", World.class, NBTTagCompound.class);
        status = api.getMethod("status", World.class, UUID.class);
    }

    NBTTagCompound submit(WorldServer world, BlockPos origin, BlockPos end, UUID facility,
                          String archetype, int revision, NBTTagList cells) throws ReflectiveOperationException {
        NBTTagCompound request = new NBTTagCompound();
        request.setInteger("version", 1);
        request.setInteger("revision", revision);
        request.setString("facility", facility.toString());
        request.setString("archetype", archetype);
        request.setInteger("minX", origin.getX());
        request.setInteger("minY", origin.getY());
        request.setInteger("minZ", origin.getZ());
        request.setInteger("maxX", end.getX());
        request.setInteger("maxY", end.getY());
        request.setInteger("maxZ", end.getZ());
        request.setTag("cells", cells);
        return (NBTTagCompound) submit.invoke(null, world, request);
    }

    NBTTagCompound status(WorldServer world, UUID job) throws ReflectiveOperationException {
        return (NBTTagCompound) status.invoke(null, world, job);
    }

    static void cell(NBTTagList cells, BlockPos pos, Block before, Block after) {
        NBTTagCompound cell = new NBTTagCompound();
        cell.setInteger("x", pos.getX());
        cell.setInteger("y", pos.getY());
        cell.setInteger("z", pos.getZ());
        cell.setString("before", before.getRegistryName().toString());
        cell.setInteger("beforeMeta", 0);
        cell.setString("after", after.getRegistryName().toString());
        cell.setInteger("afterMeta", 0);
        cells.appendTag(cell);
    }
}
