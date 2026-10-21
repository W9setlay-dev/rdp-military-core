package com.rdp.militarycore.event;

import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

public class TargetSelectorTest {
    private static final ResourceLocation ZOMBIE =
            new ResourceLocation("minecraft", "zombie");
    private static final ResourceLocation MACHINE =
            new ResourceLocation("hbm", "machine_launcher");
    private static final ResourceLocation MARKER_A =
            new ResourceLocation("minecraft", "diamond_block");
    private static final ResourceLocation MARKER_B =
            new ResourceLocation("minecraft", "emerald_block");

    @Test
    public void playerNearestSelectsNearestLivingPlayerOnly() {
        FakeWorld world = new FakeWorld();
        TargetSelector.EntityTarget nearest = entity(true, true, null, 3, 64, 0);
        world.entities.add(entity(true, true, null, 8, 64, 0));
        world.entities.add(nearest);
        world.entities.add(entity(false, true, ZOMBIE, 1, 64, 0));
        world.entities.add(entity(true, false, null, 0, 64, 0));

        TargetSelector.Target result = TargetSelector.select(world,
                TargetSelector.Query.playerNearest(new Vec3d(0, 64, 0), 16));

        assertNotNull(result);
        assertEquals(nearest.getId(), result.getEntityId());
    }

    @Test
    public void playerSpecificRequiresTheExactLivePlayer() {
        FakeWorld world = new FakeWorld();
        TargetSelector.EntityTarget player = entity(true, true, null, 4, 65, -2);
        world.entities.add(player);

        TargetSelector.Target result = TargetSelector.select(world,
                TargetSelector.Query.playerSpecific(player.getId()));

        assertNotNull(result);
        assertEquals(player.getId(), result.getEntityId());
        assertEquals(new Vec3d(4, 65, -2), result.getPosition());
        assertNull(TargetSelector.select(world,
                TargetSelector.Query.playerSpecific(UUID.randomUUID())));
    }

    @Test
    public void mobTypeSelectsNearestMatchingNonPlayer() {
        FakeWorld world = new FakeWorld();
        TargetSelector.EntityTarget nearest = entity(false, true, ZOMBIE, 2, 64, 1);
        world.entities.add(entity(false, true,
                new ResourceLocation("minecraft", "skeleton"), 1, 64, 0));
        world.entities.add(entity(true, true, ZOMBIE, 1, 64, 0));
        world.entities.add(entity(false, true, ZOMBIE, 5, 64, 0));
        world.entities.add(nearest);

        TargetSelector.Target result = TargetSelector.select(world,
                TargetSelector.Query.mobType(new Vec3d(0, 64, 0), 16, ZOMBIE));

        assertNotNull(result);
        assertEquals(nearest.getId(), result.getEntityId());
    }

    @Test
    public void structureScanReturnsCenterOfThreeDimensionalTaggedBounds() {
        FakeWorld world = new FakeWorld();
        world.blocks.add(block(MARKER_A, 10, 64, 10));
        world.blocks.add(block(MARKER_B, 14, 72, 20));
        world.blocks.add(block(new ResourceLocation("minecraft", "stone"), 100, 64, 100));

        TargetSelector.Target result = TargetSelector.select(world,
                TargetSelector.Query.structureScan(new Vec3d(12, 68, 15),
                        16, 16, 16, new java.util.HashSet<ResourceLocation>(
                                Arrays.asList(MARKER_A, MARKER_B))));

        assertNotNull(result);
        assertEquals(new Vec3d(12.5D, 68.5D, 15.5D), result.getPosition());
    }

    @Test
    public void hbmMachineSelectsNearestMatchingLoadedBlock() {
        FakeWorld world = new FakeWorld();
        world.blocks.add(block(MACHINE, 12, 64, 0));
        world.blocks.add(block(MACHINE, 3, 64, 0));
        world.blocks.add(block(MARKER_A, 1, 64, 0));

        TargetSelector.Target result = TargetSelector.select(world,
                TargetSelector.Query.hbmMachine(new Vec3d(0, 64, 0),
                        16, 4, 16, MACHINE));

        assertNotNull(result);
        assertEquals(new Vec3d(3.5D, 64.5D, 0.5D), result.getPosition());
    }

    @Test
    public void sharedCoordinatesAreReturnedExactly() {
        Vec3d expected = new Vec3d(-100.25D, 71.5D, 2048.0D);

        TargetSelector.Target result = TargetSelector.select(new FakeWorld(),
                TargetSelector.Query.sharedCoordinates(expected));

        assertNotNull(result);
        assertEquals(expected, result.getPosition());
        assertNull(result.getEntityId());
    }

    private static TargetSelector.EntityTarget entity(boolean player, boolean alive,
                                                      ResourceLocation type,
                                                      double x, double y, double z) {
        return new TargetSelector.EntityTarget(UUID.randomUUID(), type, player, alive,
                new Vec3d(x, y, z));
    }

    private static TargetSelector.BlockTarget block(ResourceLocation type,
                                                    int x, int y, int z) {
        return new TargetSelector.BlockTarget(type, new BlockPos(x, y, z));
    }

    private static final class FakeWorld implements TargetSelector.WorldView {
        private final List<TargetSelector.EntityTarget> entities =
                new ArrayList<TargetSelector.EntityTarget>();
        private final List<TargetSelector.BlockTarget> blocks =
                new ArrayList<TargetSelector.BlockTarget>();

        @Override
        public List<TargetSelector.EntityTarget> getEntities(AxisAlignedBB bounds) {
            List<TargetSelector.EntityTarget> result = new ArrayList<TargetSelector.EntityTarget>();
            for (TargetSelector.EntityTarget entity : entities) {
                Vec3d position = entity.getPosition();
                if (contains(bounds, position.x, position.y, position.z)) {
                    result.add(entity);
                }
            }
            return result;
        }

        @Override
        public TargetSelector.EntityTarget getEntity(UUID entityId) {
            for (TargetSelector.EntityTarget entity : entities) {
                if (entity.getId().equals(entityId)) {
                    return entity;
                }
            }
            return null;
        }

        @Override
        public List<TargetSelector.BlockTarget> getBlocks(
                AxisAlignedBB bounds, java.util.Set<ResourceLocation> blockTypes) {
            List<TargetSelector.BlockTarget> result = new ArrayList<TargetSelector.BlockTarget>();
            for (TargetSelector.BlockTarget block : blocks) {
                BlockPos position = block.getPosition();
                if (blockTypes.contains(block.getType())
                        && contains(bounds, position.getX(), position.getY(), position.getZ())) {
                    result.add(block);
                }
            }
            return result;
        }

        private static boolean contains(AxisAlignedBB bounds, double x, double y, double z) {
            return x >= bounds.minX && x < bounds.maxX
                    && y >= bounds.minY && y < bounds.maxY
                    && z >= bounds.minZ && z < bounds.maxZ;
        }
    }
}
