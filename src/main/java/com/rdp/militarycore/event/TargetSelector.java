package com.rdp.militarycore.event;

import com.rdp.militarycore.util.Vec3dCompat;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public final class TargetSelector {
    private TargetSelector() {
    }

    public static Target select(WorldView world, Query query) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(query, "query");

        switch (query.mode) {
            case PLAYER_NEAREST:
                return nearestEntity(world, query, true);
            case PLAYER_SPECIFIC:
                EntityTarget player = world.getEntity(query.playerId);
                return player != null && player.alive && player.player
                        ? Target.fromEntity(player) : null;
            case MOB_TYPE:
                return nearestEntity(world, query, false);
            case STRUCTURE_SCAN:
                return structureCenter(world, query);
            case HBM_MACHINE:
                return nearestMachine(world, query);
            case SHARED_COORDINATES:
                return new Target(query.coordinates, null);
            default:
                throw new IllegalArgumentException("Unsupported target mode: " + query.mode);
        }
    }

    private static Target nearestEntity(WorldView world, Query query, boolean playersOnly) {
        AxisAlignedBB bounds = centeredBounds(query.center, query.radius, query.radius, query.radius);
        EntityTarget nearest = null;
        double nearestDistance = query.radius * query.radius;
        for (EntityTarget entity : world.getEntities(bounds)) {
            if (!entity.alive || (playersOnly ? !entity.player
                    : entity.player || !query.entityType.equals(entity.type))) {
                continue;
            }
            double distance = entity.position.squareDistanceTo(query.center);
            if (distance <= nearestDistance) {
                nearest = entity;
                nearestDistance = distance;
            }
        }
        return nearest == null ? null : Target.fromEntity(nearest);
    }

    private static Target structureCenter(WorldView world, Query query) {
        AxisAlignedBB bounds = centeredBounds(query.center,
                query.radiusX, query.radiusY, query.radiusZ);
        List<BlockPos> matches = matchingBlocks(
                world.getBlocks(bounds, query.blockTag), query.blockTag);
        if (matches.isEmpty()) {
            return null;
        }

        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (BlockPos position : matches) {
            minX = Math.min(minX, position.getX());
            minY = Math.min(minY, position.getY());
            minZ = Math.min(minZ, position.getZ());
            maxX = Math.max(maxX, position.getX());
            maxY = Math.max(maxY, position.getY());
            maxZ = Math.max(maxZ, position.getZ());
        }
        return new Target(new Vec3d((minX + maxX + 1.0D) / 2.0D,
                (minY + maxY + 1.0D) / 2.0D,
                (minZ + maxZ + 1.0D) / 2.0D), null);
    }

    private static Target nearestMachine(WorldView world, Query query) {
        AxisAlignedBB bounds = centeredBounds(query.center,
                query.radiusX, query.radiusY, query.radiusZ);
        BlockPos nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (BlockTarget block : world.getBlocks(
                bounds, Collections.singleton(query.machineBlock))) {
            if (!query.machineBlock.equals(block.type)) {
                continue;
            }
            Vec3d center = blockCenter(block.position);
            double distance = center.squareDistanceTo(query.center);
            if (distance < nearestDistance) {
                nearest = block.position;
                nearestDistance = distance;
            }
        }
        return nearest == null ? null : new Target(blockCenter(nearest), null);
    }

    private static Vec3d blockCenter(BlockPos position) {
        return new Vec3d(position.getX() + 0.5D, position.getY() + 0.5D,
                position.getZ() + 0.5D);
    }

    private static List<BlockPos> matchingBlocks(List<BlockTarget> blocks,
                                                  Set<ResourceLocation> blockTag) {
        List<BlockPos> matches = new ArrayList<BlockPos>();
        for (BlockTarget block : blocks) {
            if (blockTag.contains(block.type)) {
                matches.add(block.position);
            }
        }
        return matches;
    }

    private static AxisAlignedBB centeredBounds(Vec3d center, double x, double y, double z) {
        double cx = Vec3dCompat.x(center);
        double cy = Vec3dCompat.y(center);
        double cz = Vec3dCompat.z(center);
        return new AxisAlignedBB(cx - x, cy - y, cz - z,
                cx + x + 1.0D, cy + y + 1.0D, cz + z + 1.0D);
    }

    public enum Mode {
        PLAYER_NEAREST,
        PLAYER_SPECIFIC,
        MOB_TYPE,
        STRUCTURE_SCAN,
        HBM_MACHINE,
        SHARED_COORDINATES
    }

    public interface WorldView {
        List<EntityTarget> getEntities(AxisAlignedBB bounds);

        EntityTarget getEntity(UUID entityId);

        List<BlockTarget> getBlocks(AxisAlignedBB bounds, Set<ResourceLocation> blockTypes);
    }

    public static final class Query {
        private final Mode mode;
        private final Vec3d center;
        private final double radius;
        private final UUID playerId;
        private final ResourceLocation entityType;
        private final int radiusX;
        private final int radiusY;
        private final int radiusZ;
        private final Set<ResourceLocation> blockTag;
        private final ResourceLocation machineBlock;
        private final Vec3d coordinates;

        private Query(Mode mode, Vec3d center, double radius, UUID playerId,
                      ResourceLocation entityType, int radiusX, int radiusY, int radiusZ,
                      Set<ResourceLocation> blockTag, ResourceLocation machineBlock,
                      Vec3d coordinates) {
            this.mode = Objects.requireNonNull(mode, "mode");
            this.center = center;
            this.radius = radius;
            this.playerId = playerId;
            this.entityType = entityType;
            this.radiusX = radiusX;
            this.radiusY = radiusY;
            this.radiusZ = radiusZ;
            this.blockTag = blockTag == null ? Collections.<ResourceLocation>emptySet()
                    : Collections.unmodifiableSet(new HashSet<ResourceLocation>(blockTag));
            this.machineBlock = machineBlock;
            this.coordinates = coordinates;
        }

        public static Query playerNearest(Vec3d center, double radius) {
            return new Query(Mode.PLAYER_NEAREST, requireCenter(center), requireRadius(radius),
                    null, null, 0, 0, 0, null, null, null);
        }

        public static Query playerSpecific(UUID playerId) {
            return new Query(Mode.PLAYER_SPECIFIC, null, 0.0D,
                    Objects.requireNonNull(playerId, "playerId"), null,
                    0, 0, 0, null, null, null);
        }

        public static Query mobType(Vec3d center, double radius, ResourceLocation entityType) {
            return new Query(Mode.MOB_TYPE, requireCenter(center), requireRadius(radius),
                    null, Objects.requireNonNull(entityType, "entityType"),
                    0, 0, 0, null, null, null);
        }

        public static Query structureScan(Vec3d center, int radiusX, int radiusY, int radiusZ,
                                          Set<ResourceLocation> blockTag) {
            return new Query(Mode.STRUCTURE_SCAN, requireCenter(center), 0.0D,
                    null, null, requireBlockRadius(radiusX), requireBlockRadius(radiusY),
                    requireBlockRadius(radiusZ), requireNonEmpty(blockTag, "blockTag"),
                    null, null);
        }

        public static Query hbmMachine(Vec3d center, int radiusX, int radiusY, int radiusZ,
                                       ResourceLocation machineBlock) {
            return new Query(Mode.HBM_MACHINE, requireCenter(center), 0.0D,
                    null, null, requireBlockRadius(radiusX), requireBlockRadius(radiusY),
                    requireBlockRadius(radiusZ), null,
                    Objects.requireNonNull(machineBlock, "machineBlock"), null);
        }

        public static Query sharedCoordinates(Vec3d coordinates) {
            return new Query(Mode.SHARED_COORDINATES, null, 0.0D,
                    null, null, 0, 0, 0, null, null,
                    requireCenter(coordinates));
        }

        private static Vec3d requireCenter(Vec3d center) {
            Objects.requireNonNull(center, "center");
            return center;
        }

        private static double requireRadius(double radius) {
            if (!Double.isFinite(radius) || radius <= 0.0D) {
                throw new IllegalArgumentException("Search radius must be finite and positive.");
            }
            return radius;
        }

        private static int requireBlockRadius(int radius) {
            if (radius < 0 || radius > 64) {
                throw new IllegalArgumentException("Block search radii must be between 0 and 64.");
            }
            return radius;
        }

        private static Set<ResourceLocation> requireNonEmpty(Set<ResourceLocation> values,
                                                             String name) {
            Objects.requireNonNull(values, name);
            if (values.isEmpty()) {
                throw new IllegalArgumentException(name + " must contain at least one block ID.");
            }
            return values;
        }
    }

    public static final class EntityTarget {
        private final UUID id;
        private final ResourceLocation type;
        private final boolean player;
        private final boolean alive;
        private final Vec3d position;

        public EntityTarget(UUID id, ResourceLocation type, boolean player, boolean alive,
                            Vec3d position) {
            this.id = Objects.requireNonNull(id, "id");
            this.type = type;
            this.player = player;
            this.alive = alive;
            this.position = Objects.requireNonNull(position, "position");
        }

        public UUID getId() {
            return id;
        }

        public ResourceLocation getType() {
            return type;
        }

        public boolean isPlayer() {
            return player;
        }

        public boolean isAlive() {
            return alive;
        }

        public Vec3d getPosition() {
            return position;
        }
    }

    public static final class BlockTarget {
        private final ResourceLocation type;
        private final BlockPos position;

        public BlockTarget(ResourceLocation type, BlockPos position) {
            this.type = Objects.requireNonNull(type, "type");
            this.position = Objects.requireNonNull(position, "position");
        }

        public ResourceLocation getType() {
            return type;
        }

        public BlockPos getPosition() {
            return position;
        }
    }

    public static final class Target {
        private final Vec3d position;
        private final UUID entityId;

        private Target(Vec3d position, UUID entityId) {
            this.position = position;
            this.entityId = entityId;
        }

        static Target restored(Vec3d position, UUID entityId) {
            return new Target(Objects.requireNonNull(position, "position"), entityId);
        }

        public static Target coordinates(Vec3d position) {
            return new Target(Query.requireCenter(position), null);
        }

        private static Target fromEntity(EntityTarget entity) {
            return new Target(entity.position, entity.id);
        }

        public Vec3d getPosition() {
            return position;
        }

        public UUID getEntityId() {
            return entityId;
        }
    }
}
