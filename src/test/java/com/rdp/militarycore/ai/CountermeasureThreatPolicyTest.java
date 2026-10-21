package com.rdp.militarycore.ai;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class CountermeasureThreatPolicyTest {
    private static final double MAXIMUM_DISTANCE_SQUARED = 64.0D * 64.0D;

    @Test
    public void acceptsOnlyLivingMissilesTargetingThisAircraftInRange() {
        assertTrue(CountermeasureThreatPolicy.isValid(true, true, true,
                MAXIMUM_DISTANCE_SQUARED, MAXIMUM_DISTANCE_SQUARED));
        assertFalse(CountermeasureThreatPolicy.isValid(true, true, false,
                1.0D, MAXIMUM_DISTANCE_SQUARED));
        assertFalse(CountermeasureThreatPolicy.isValid(true, false, true,
                1.0D, MAXIMUM_DISTANCE_SQUARED));
        assertFalse(CountermeasureThreatPolicy.isValid(false, true, true,
                1.0D, MAXIMUM_DISTANCE_SQUARED));
        assertFalse(CountermeasureThreatPolicy.isValid(true, true, true,
                MAXIMUM_DISTANCE_SQUARED + 1.0D, MAXIMUM_DISTANCE_SQUARED));
    }

    @Test
    public void rejectsInvalidNegativeDistance() {
        assertFalse(CountermeasureThreatPolicy.isValid(true, true, true,
                -1.0D, MAXIMUM_DISTANCE_SQUARED));
    }

    @Test
    public void rejectsNonFiniteDistances() {
        assertFalse(CountermeasureThreatPolicy.isValid(true, true, true,
                Double.NaN, MAXIMUM_DISTANCE_SQUARED));
        assertFalse(CountermeasureThreatPolicy.isValid(true, true, true,
                Double.POSITIVE_INFINITY, MAXIMUM_DISTANCE_SQUARED));
    }
}
