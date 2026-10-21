package com.rdp.militarycore.events;

import com.rdp.militarycore.FactionEvent;
import com.rdp.militarycore.faction.FactionIds;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.Objects;
import java.util.UUID;

public final class TamperDetonationEvent implements FactionEvent {
    private final UUID actorId;
    private final String actorFactionId;
    private final String ownerFactionId;
    private final int dimension;
    private final BlockPos targetBlock;
    private final UUID targetEntityId;
    private final Vec3d position;
    private final float radius;
    private final float damage;

    private TamperDetonationEvent(UUID actorId, String actorFactionId, String ownerFactionId,
                                  int dimension, BlockPos targetBlock, UUID targetEntityId,
                                  Vec3d position, float radius, float damage) {
        this.actorId = Objects.requireNonNull(actorId, "actorId");
        this.actorFactionId = actorFactionId;
        this.ownerFactionId = FactionIds.requireValid(ownerFactionId);
        this.dimension = dimension;
        if ((targetBlock == null) == (targetEntityId == null)) {
            throw new IllegalArgumentException("Exactly one tamper target identity is required.");
        }
        this.targetBlock = targetBlock == null ? null : targetBlock.toImmutable();
        this.targetEntityId = targetEntityId;
        this.position = Objects.requireNonNull(position, "position");
        if (!Float.isFinite(radius) || radius < 5.0F || radius > 10.0F
                || !Float.isFinite(damage) || damage < 30.0F || damage > 50.0F) {
            throw new IllegalArgumentException("Tamper detonation values are outside their allowed range.");
        }
        this.radius = radius;
        this.damage = damage;
    }

    public static TamperDetonationEvent forBlock(UUID actorId, String actorFactionId,
                                                  String ownerFactionId, int dimension,
                                                  BlockPos target, Vec3d position,
                                                  float radius, float damage) {
        return new TamperDetonationEvent(actorId, actorFactionId, ownerFactionId, dimension,
                Objects.requireNonNull(target, "target"), null, position, radius, damage);
    }

    public static TamperDetonationEvent forEntity(UUID actorId, String actorFactionId,
                                                   String ownerFactionId, int dimension,
                                                   UUID target, Vec3d position,
                                                   float radius, float damage) {
        return new TamperDetonationEvent(actorId, actorFactionId, ownerFactionId, dimension,
                null, Objects.requireNonNull(target, "target"), position, radius, damage);
    }

    public UUID getActorId() {
        return actorId;
    }

    public String getActorFactionId() {
        return actorFactionId;
    }

    public String getOwnerFactionId() {
        return ownerFactionId;
    }

    public int getDimension() {
        return dimension;
    }

    public BlockPos getTargetBlock() {
        return targetBlock;
    }

    public UUID getTargetEntityId() {
        return targetEntityId;
    }

    public Vec3d getPosition() {
        return position;
    }

    public float getRadius() {
        return radius;
    }

    public float getDamage() {
        return damage;
    }
}
