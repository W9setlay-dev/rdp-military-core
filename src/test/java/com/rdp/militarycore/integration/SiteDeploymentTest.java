package com.rdp.militarycore.integration;

import net.minecraft.util.math.BlockPos;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SiteDeploymentTest {
    @Test
    public void interSiteRadioLinksRespectDimensionsAndBothRanges() {
        assertTrue(SiteDeployment.withinRadioRange(0, new BlockPos(0, 0, 0), 48,
                0, new BlockPos(48, 0, 0), 64));
        assertFalse(SiteDeployment.withinRadioRange(0, new BlockPos(0, 0, 0), 48,
                0, new BlockPos(49, 0, 0), 64));
        assertFalse(SiteDeployment.withinRadioRange(0, new BlockPos(0, 0, 0), 64,
                0, new BlockPos(49, 0, 0), 48));
        assertFalse(SiteDeployment.withinRadioRange(0, new BlockPos(0, 0, 0), 64,
                1, new BlockPos(0, 0, 0), 64));
        assertFalse(SiteDeployment.withinRadioRange(0, new BlockPos(0, 0, 0), 0,
                0, new BlockPos(0, 0, 0), 64));
    }

    @Test
    public void actorsMustBeInsideTheirPoweredRadioCoverageRadius() {
        assertTrue(SiteDeployment.withinRadioCoverage(48.5, 0.5, 0.5, new BlockPos(0, 0, 0), 48));
        assertFalse(SiteDeployment.withinRadioCoverage(49.5, 0.5, 0.5, new BlockPos(0, 0, 0), 48));
        assertFalse(SiteDeployment.withinRadioCoverage(0.5, 0.5, 0.5, null, 48));
    }
}
