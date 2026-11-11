package com.rdp.militarycore.recon;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class SatelliteResearchHandlerTest {
    @Test
    public void mapsSatelliteFeaturesToTheirRequiredStages() {
        assertEquals("sat_basic", SatelliteResearchHandler.Feature.SPY_INTERFACE.getRequiredStage());
        assertEquals("sat_recon", SatelliteResearchHandler.Feature.RECON_REPORT.getRequiredStage());
        assertEquals("sat_deep", SatelliteResearchHandler.Feature.DEEP_RECON.getRequiredStage());
        assertEquals("sat_targeting", SatelliteResearchHandler.Feature.TARGETING.getRequiredStage());
    }
}
