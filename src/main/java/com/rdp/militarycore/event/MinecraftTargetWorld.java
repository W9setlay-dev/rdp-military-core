package com.rdp.militarycore.event;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.registry.RegistryNamespaced;
import net.minecraft.world.WorldServer;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class MinecraftTargetWorld implements TargetSelector.WorldView {
    private final WorldServer world;

    public MinecraftTargetWorld(WorldServer world) {
        if (world == null || world.isRemote) {
            throw new IllegalArgumentException("Target selection requires a server world.");
        }
        this.world = world;
    }

    @Override
    public List<TargetSelector.EntityTarget> getEntities(AxisAlignedBB bounds) {
        List<Entity> entities = world.getEntitiesWithinAABB(Entity.class, bounds);
        List<TargetSelector.EntityTarget> targets =
                new ArrayList<TargetSelector.EntityTarget>(entities.size());
        for (Entity entity : entities) {
            targets.add(toTarget(entity));
        }
        return targets;
    }

    @Override
    public TargetSelector.EntityTarget getEntity(UUID entityId) {
        Entity entity = world.getEntityFromUuid(entityId);
        return entity == null ? null : toTarget(entity);
    }

    @Override
    public List<TargetSelector.BlockTarget> getBlocks(
            AxisAlignedBB bounds, Set<ResourceLocation> blockTypes) {
        BlockPos min = new BlockPos(bounds.minX, bounds.minY, bounds.minZ);
        BlockPos max = new BlockPos(bounds.maxX, bounds.maxY, bounds.maxZ);
        List<TargetSelector.BlockTarget> blocks = new ArrayList<TargetSelector.BlockTarget>();
        for (BlockPos position : BlockPos.getAllInBox(min, max)) {
            if (!world.isBlockLoaded(position)) {
                continue;
            }
            Block block = world.getBlockState(position).getBlock();
            ResourceLocation id = Block.REGISTRY.getNameForObject(block);
            if (id != null && blockTypes.contains(id)) {
                blocks.add(new TargetSelector.BlockTarget(id, position.toImmutable()));
            }
        }
        return blocks;
    }

    private static TargetSelector.EntityTarget toTarget(Entity entity) {
        ResourceLocation type = net.minecraft.entity.EntityList.getKey(entity);
        Vec3d position = new Vec3d(entity.posX, entity.posY, entity.posZ);
        return new TargetSelector.EntityTarget(entity.getUniqueID(), type,
                entity instanceof EntityPlayer, entity.isEntityAlive(), position);
    }
}
