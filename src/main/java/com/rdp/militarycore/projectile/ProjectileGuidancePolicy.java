package com.rdp.militarycore.projectile;

import com.rdp.militarycore.util.Vec3dCompat;
import net.minecraft.util.math.Vec3d;

public final class ProjectileGuidancePolicy {
    public static final double PROJECTILE_SPEED = 1.4D;
    public static final double MAX_TARGET_RANGE = 192.0D;
    public static final double MAX_TARGET_RANGE_SQUARED = MAX_TARGET_RANGE * MAX_TARGET_RANGE;
    public static final double STEERING_FACTOR = 0.12D;
    public static final int MAX_LIFETIME_TICKS = 200;
    public static final float IMPACT_DAMAGE = 4.0F;

    private static final double MINIMUM_VECTOR_LENGTH_SQUARED = 1.0E-8D;

    private ProjectileGuidancePolicy() {
    }

    public static boolean isLaunchAllowed(boolean serverWorld, boolean sameWorld, boolean sourceAlive,
                                          boolean targetAlive, boolean targetPlayer, boolean hostile,
                                          double distanceSquared) {
        return serverWorld && sameWorld && sourceAlive && targetAlive && !targetPlayer && hostile
                && isWithinRange(distanceSquared);
    }

    public static boolean isValidTarget(boolean sameWorld, boolean targetAlive, boolean targetPlayer,
                                        boolean hostile, double distanceSquared) {
        return sameWorld && targetAlive && !targetPlayer && hostile && isWithinRange(distanceSquared);
    }

    public static Vec3d steer(Vec3d currentMotion, Vec3d displacement, double speed, double turnFactor) {
        if (currentMotion == null || displacement == null
                || !isFinite(speed) || speed <= 0.0D
                || !isFinite(turnFactor) || turnFactor < 0.0D || turnFactor > 1.0D
                || !isFinite(Vec3dCompat.x(currentMotion)) || !isFinite(Vec3dCompat.y(currentMotion)) || !isFinite(Vec3dCompat.z(currentMotion))
                || !isFinite(Vec3dCompat.x(displacement)) || !isFinite(Vec3dCompat.y(displacement)) || !isFinite(Vec3dCompat.z(displacement))) {
            throw new IllegalArgumentException("Projectile guidance inputs must be finite and within bounds.");
        }

        double desiredLengthSquared = lengthSquared(displacement);
        if (desiredLengthSquared <= MINIMUM_VECTOR_LENGTH_SQUARED) {
            return new Vec3d(0.0D, 0.0D, 0.0D);
        }
        Vec3d desired = scale(displacement, 1.0D / Math.sqrt(desiredLengthSquared));

        double currentLengthSquared = lengthSquared(currentMotion);
        Vec3d current = currentLengthSquared <= MINIMUM_VECTOR_LENGTH_SQUARED
                ? desired
                : scale(currentMotion, 1.0D / Math.sqrt(currentLengthSquared));
        Vec3d blended = add(scale(current, 1.0D - turnFactor), scale(desired, turnFactor));
        double blendedLengthSquared = lengthSquared(blended);
        if (blendedLengthSquared <= MINIMUM_VECTOR_LENGTH_SQUARED) {
            return scale(desired, speed);
        }
        return scale(blended, speed / Math.sqrt(blendedLengthSquared));
    }

    public static boolean isImpactAllowed(boolean sameWorld, boolean targetAlive, boolean targetPlayer,
                                          boolean expectedTarget, boolean hostile, double distanceSquared) {
        return expectedTarget
                && isValidTarget(sameWorld, targetAlive, targetPlayer, hostile, distanceSquared);
    }

    private static boolean isWithinRange(double distanceSquared) {
        return isFinite(distanceSquared) && distanceSquared >= 0.0D
                && distanceSquared <= MAX_TARGET_RANGE_SQUARED;
    }

    private static double lengthSquared(Vec3d vector) {
        double x = Vec3dCompat.x(vector);
        double y = Vec3dCompat.y(vector);
        double z = Vec3dCompat.z(vector);
        return x * x + y * y + z * z;
    }

    private static Vec3d scale(Vec3d vector, double factor) {
        return new Vec3d(Vec3dCompat.x(vector) * factor,
                Vec3dCompat.y(vector) * factor, Vec3dCompat.z(vector) * factor);
    }

    private static Vec3d add(Vec3d first, Vec3d second) {
        return new Vec3d(Vec3dCompat.x(first) + Vec3dCompat.x(second),
                Vec3dCompat.y(first) + Vec3dCompat.y(second),
                Vec3dCompat.z(first) + Vec3dCompat.z(second));
    }

    private static boolean isFinite(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value);
    }
}
