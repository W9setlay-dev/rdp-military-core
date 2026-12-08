package com.rdp.militarycore.integration;

import net.minecraft.entity.Entity;
import net.minecraft.world.WorldServer;

import java.util.UUID;
import java.util.function.Predicate;

/** Resolves a managed interception's saved target and applies the provider's current faction policy. */
public final class InterceptionAuthority {
    public enum Decision { INTERCEPT, TARGET_UNAVAILABLE, AUTHORITY_DENIED }

    public static final class Resolution {
        public final Decision decision;
        public final Entity target;

        private Resolution(Decision decision, Entity target) {
            this.decision = decision;
            this.target = target;
        }
    }

    private static final Resolution NO_TARGET = new Resolution(Decision.TARGET_UNAVAILABLE, null);
    private static final Resolution DENIED = new Resolution(Decision.AUTHORITY_DENIED, null);

    private InterceptionAuthority() {}

    /** The policy is evaluated only for the requested live entity in the same server world. */
    public static Resolution resolve(WorldServer world, UUID targetId, Entity tracked, Predicate<Entity> policy) {
        if (world == null || targetId == null) return NO_TARGET;
        Entity target = matches(world, targetId, tracked) ? tracked : world.getEntityFromUuid(targetId);
        if (!matches(world, targetId, target)) return NO_TARGET;
        return policy.test(target) ? new Resolution(Decision.INTERCEPT, target) : DENIED;
    }

    private static boolean matches(WorldServer world, UUID targetId, Entity candidate) {
        return candidate != null && candidate.world == world && candidate.isAddedToWorld() && !candidate.isDead
                && targetId.equals(candidate.getUniqueID());
    }
}
