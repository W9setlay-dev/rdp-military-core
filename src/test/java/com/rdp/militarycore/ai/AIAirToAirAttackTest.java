package com.rdp.militarycore.ai;

import org.junit.Test;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class AIAirToAirAttackTest {
    @Test
    public void rejectsPlayersDeadTargetsAndTargetsAtOrBelowFlightThreshold() {
        assertFalse(AIAirToAirAttack.passesFlightFilters(true, true, 120.0D, 1.0D));
        assertFalse(AIAirToAirAttack.passesFlightFilters(false, false, 120.0D, 1.0D));
        assertFalse(AIAirToAirAttack.passesFlightFilters(false, true, 80.0D, 1.0D));
        assertFalse(AIAirToAirAttack.passesFlightFilters(false, true, 79.9D, 1.0D));
    }

    @Test
    public void acceptsLivingNonPlayerTargetsAboveHeightAndWithinRange() {
        assertTrue(AIAirToAirAttack.passesFlightFilters(false, true, 80.1D, 192.0D * 192.0D));
    }

    @Test
    public void rejectsTargetsBeyondTheSearchRadius() {
        assertFalse(AIAirToAirAttack.passesFlightFilters(false, true, 100.0D,
                192.0D * 192.0D + 1.0D));
    }
}
