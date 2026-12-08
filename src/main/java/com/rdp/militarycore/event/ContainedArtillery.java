package com.rdp.militarycore.event;

import com.rdp.militarycore.simulation.EventExecution;
import com.rdp.militarycore.simulation.SiteBounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.WorldServer;

import java.util.UUID;
import java.util.function.BooleanSupplier;

/** Server-side containment for the pinned provider's stationary artillery deployment. */
public final class ContainedArtillery {
    public static final String ATTRIBUTION = "rdpwar:harness";
    public static final String ZONE = "rdpwar:zone";
    public static final String RUN = "rdpwar:run";
    private static final String STATIONARY = "RdpContainedArtillery";

    private ContainedArtillery() {}

    /** Present only when the pinned provider's containment hooks have been applied. */
    public interface Guarded { }

    static boolean loaded(WorldServer world, SiteBounds bounds) {
        if (world.provider.getDimension() != bounds.dimension || bounds.min.getY() < 0
                || bounds.max.getY() >= world.getHeight() || !world.getWorldBorder().contains(bounds.min)
                || !world.getWorldBorder().contains(bounds.max)) return false;
        for (int x = bounds.min.getX() >> 4; x <= bounds.max.getX() >> 4; x++) {
            for (int z = bounds.min.getZ() >> 4; z <= bounds.max.getZ() >> 4; z++) {
                if (world.getChunkProvider().getLoadedChunk(x, z) == null) return false;
            }
        }
        return true;
    }

    static void prepare(WorldServer world, EventExecution execution, Entity artillery) {
        if (!(artillery instanceof Guarded)) throw new IllegalStateException("Artillery containment hooks unavailable");
        AxisAlignedBB box = artillery.getEntityBoundingBox();
        SiteBounds bounds = execution.containment.bounds;
        if (box.minX < bounds.min.getX() || box.minY < bounds.min.getY() || box.minZ < bounds.min.getZ()
                || box.maxX > bounds.max.getX() + 1D || box.maxY > bounds.max.getY() + 1D
                || box.maxZ > bounds.max.getZ() + 1D || !world.getCollisionBoxes(artillery, box).isEmpty()
                || !world.getEntitiesWithinAABBExcludingEntity(artillery, box).isEmpty()
                || world.containsAnyLiquid(box)) throw new IllegalStateException("Artillery placement is obstructed or outside containment");
        artillery.getEntityData().setBoolean(ATTRIBUTION, true);
        artillery.getEntityData().setUniqueId(ZONE, execution.containment.zone);
        artillery.getEntityData().setUniqueId(RUN, execution.source);
        artillery.getEntityData().setBoolean(STATIONARY, true);
    }

    static boolean matches(Entity entity, EventExecution execution) {
        return stationary(entity) && execution.containment != null && entity.dimension == execution.dimension
                && execution.ownsEntity(entity.getUniqueID()) && entity.getEntityData().getBoolean(ATTRIBUTION)
                && execution.containment.zone.equals(entity.getEntityData().getUniqueId(ZONE))
                && execution.source.equals(entity.getEntityData().getUniqueId(RUN))
                && execution.id.equals(entity.getEntityData().getUniqueId(EventExecution.NATIVE_TAG));
    }

    /** Keeps a contained platform inert, including while waiting for recovery after restart. */
    public static boolean stationary(Entity entity) {
        return entity.world instanceof WorldServer && entity.getEntityData().getBoolean(STATIONARY);
    }

    static final class Authority {
        final EntityPlayerMP operator;
        final int dimension;
        final UUID zone;
        final boolean bypassProgression;
        private final BooleanSupplier permits;

        Authority(EntityPlayerMP operator, UUID zone, boolean bypassProgression, BooleanSupplier permits) {
            this.operator = operator;
            this.dimension = operator.dimension;
            this.zone = zone;
            this.bypassProgression = bypassProgression;
            this.permits = permits;
        }

        boolean permits(WorldServer world, SiteBounds bounds) {
            return operator.world == world && world.getPlayerEntityByUUID(operator.getUniqueID()) == operator
                    && operator.isEntityAlive() && loaded(world, bounds) && permits.getAsBoolean();
        }
    }
}
