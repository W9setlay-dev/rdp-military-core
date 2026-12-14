package com.rdp.militarycore.warfare;

import org.junit.Test;
import static org.junit.Assert.*;

public class AirDominanceTest {
    @Test public void unknownCoverageCannotAuthorizeDominanceAndSamAndLossesLowerScore() {
        assertFalse(AirDominance.assess(false, 0, 5, 0, 10, 0).known);
        assertEquals(0, AirDominance.assess(false, 0, 5, 0, 10, 0).score);
        int safe = AirDominance.assess(true, 1, 5, 0, 10, 0).score;
        assertEquals(100, safe);
        assertTrue(AirDominance.assess(true, 1, 5, 2, 10, 0).score < safe);
        assertTrue(AirDominance.assess(true, 1, 5, 0, 1, 10).score < safe);
        assertEquals(0, AirDominance.assess(true, 0, 0, Integer.MAX_VALUE, 0, 10).score);
        assertThrows(IllegalArgumentException.class, () -> AirDominance.assess(true, -1, 0, 0, 0, 0));
    }
}
