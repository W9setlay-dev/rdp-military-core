package com.rdp.militarycore.projectile;

import net.minecraft.util.math.Vec3d;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ProjectileGuidancePolicyTest {
    @Test
    public void onlyAllowsServerLaunchesAtValidHostileNonPlayerTargets() {
        double inRange = ProjectileGuidancePolicy.MAX_TARGET_RANGE_SQUARED;
        assertTrue(ProjectileGuidancePolicy.isLaunchAllowed(true, true, true, true,
                false, true, inRange));
        assertFalse(ProjectileGuidancePolicy.isLaunchAllowed(false, true, true, true,
                false, true, inRange));
        assertFalse(ProjectileGuidancePolicy.isLaunchAllowed(true, false, true, true,
                false, true, inRange));
        assertFalse(ProjectileGuidancePolicy.isLaunchAllowed(true, true, false, true,
                false, true, inRange));
        assertFalse(ProjectileGuidancePolicy.isLaunchAllowed(true, true, true, true,
                true, true, inRange));
        assertFalse(ProjectileGuidancePolicy.isLaunchAllowed(true, true, true, true,
                false, false, inRange));
        assertFalse(ProjectileGuidancePolicy.isLaunchAllowed(true, true, true, true,
                false, true, inRange + 1.0D));
    }

    @Test
    public void steersTowardTargetAtBoundedSpeed() {
        Vec3d result = ProjectileGuidancePolicy.steer(
                new Vec3d(1.0D, 0.0D, 0.0D),
                new Vec3d(0.0D, 0.0D, 10.0D),
                2.0D, 0.25D);

        assertTrue(result.x > 0.0D);
        assertTrue(result.z > 0.0D);
        assertEquals(2.0D, length(result), 1.0E-8D);
    }

    @Test
    public void zeroDisplacementStopsGuidanceWithoutNanMotion() {
        Vec3d result = ProjectileGuidancePolicy.steer(
                new Vec3d(1.0D, 2.0D, 3.0D),
                new Vec3d(0.0D, 0.0D, 0.0D),
                1.0D, 0.12D);

        assertEquals(0.0D, result.x, 0.0D);
        assertEquals(0.0D, result.y, 0.0D);
        assertEquals(0.0D, result.z, 0.0D);
    }

    @Test
    public void impactRequiresExpectedLiveHostileMobInRangeAndSameWorld() {
        assertTrue(ProjectileGuidancePolicy.isImpactAllowed(true, true, false, true,
                true, 1.0D));
        assertFalse(ProjectileGuidancePolicy.isImpactAllowed(false, true, false, true,
                true, 1.0D));
        assertFalse(ProjectileGuidancePolicy.isImpactAllowed(true, false, false, true,
                true, 1.0D));
        assertFalse(ProjectileGuidancePolicy.isImpactAllowed(true, true, true, true,
                true, 1.0D));
        assertFalse(ProjectileGuidancePolicy.isImpactAllowed(true, true, false, false,
                true, 1.0D));
        assertFalse(ProjectileGuidancePolicy.isImpactAllowed(true, true, false, true,
                false, 1.0D));
        assertFalse(ProjectileGuidancePolicy.isImpactAllowed(true, true, false, true,
                true, ProjectileGuidancePolicy.MAX_TARGET_RANGE_SQUARED + 1.0D));
    }

    private static double length(Vec3d vector) {
        return Math.sqrt(vector.x * vector.x + vector.y * vector.y + vector.z * vector.z);
    }
}
