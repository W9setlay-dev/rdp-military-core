package com.rdp.militarycore.integration;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class TechgunsTargetingPolicyTest {
    @Test
    public void onlyHostileTargetsInsideTheGuidanceAngleAreAccepted() {
        assertTrue(TechgunsTargetingPolicy.isValid(true, 10.0D, 20.0D));
        assertFalse(TechgunsTargetingPolicy.isValid(false, 10.0D, 20.0D));
        assertFalse(TechgunsTargetingPolicy.isValid(true, 21.0D, 20.0D));
    }

    @Test
    public void rejectsInvalidAngles() {
        assertFalse(TechgunsTargetingPolicy.isValid(true, Double.NaN, 20.0D));
        assertFalse(TechgunsTargetingPolicy.isValid(true, 1.0D, Double.POSITIVE_INFINITY));
        assertFalse(TechgunsTargetingPolicy.isValid(true, -1.0D, 20.0D));
    }
}
