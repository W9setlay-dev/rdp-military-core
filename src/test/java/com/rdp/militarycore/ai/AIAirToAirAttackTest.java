package com.rdp.militarycore.ai;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class AIAirToAirAttackTest {
    @Test
    public void acceptsTheRangeBoundaryAndRejectsInvalidDistances() {
        double rangeSquared = 192.0D * 192.0D;
        assertTrue(AIAirToAirAttack.withinRange(rangeSquared, rangeSquared));
        assertFalse(AIAirToAirAttack.withinRange(rangeSquared + 1.0D, rangeSquared));
        assertFalse(AIAirToAirAttack.withinRange(-1.0D, rangeSquared));
        assertFalse(AIAirToAirAttack.withinRange(Double.NaN, rangeSquared));
    }
}
