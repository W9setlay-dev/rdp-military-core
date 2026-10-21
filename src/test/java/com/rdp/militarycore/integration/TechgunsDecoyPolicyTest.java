package com.rdp.militarycore.integration;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class TechgunsDecoyPolicyTest {
    @Test
    public void preservesNativeTargetsAndAddsTechgunsHelicopters() {
        assertTrue(TechgunsDecoyPolicy.isEligible(true, false));
        assertTrue(TechgunsDecoyPolicy.isEligible(false, true));
        assertFalse(TechgunsDecoyPolicy.isEligible(false, false));
    }
}
