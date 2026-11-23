package com.rdp.militarycore.integration;

import org.junit.Test;

import static org.junit.Assert.assertTrue;

public class CivilizationPhaseBridgeTest {
    @Test
    public void selectsAnAvailableCorePhaseContract() {
        CivilizationPhaseBridge bridge = new CivilizationPhaseBridge();

        assertTrue(bridge.health(),
                "LIMITED: awaiting Core campaign phase view".equals(bridge.health())
                        || "LIMITED: using Core campaign state accessors".equals(bridge.health())
                        || "LIMITED: using Core Flood-only campaign accessor".equals(bridge.health()));
    }
}
