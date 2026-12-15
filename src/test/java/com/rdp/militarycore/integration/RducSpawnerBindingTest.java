package com.rdp.militarycore.integration;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class RducSpawnerBindingTest {
    private static final int DIMENSION = 0;
    private static final long ORIGIN = 0x12345678L;

    @Test
    public void recognizesOnlyTheExactRducBaseFootprintAndSpawnRegion() {
        assertTrue(RducSpawnerBinding.matchesSite("rdp:rduc", "rpuc_forward_base",
                DIMENSION, DIMENSION, 88, 38, 114, true, true));
        assertFalse(RducSpawnerBinding.matchesSite("rdp:chaos_insurgency", "rpuc_forward_base",
                DIMENSION, DIMENSION, 88, 38, 114, true, true));
        assertFalse(RducSpawnerBinding.matchesSite("rdp:rduc", "rpuc_forward_base",
                DIMENSION, DIMENSION, 114, 38, 88, true, true));
        assertFalse(RducSpawnerBinding.matchesSite("rdp:rduc", "rpuc_forward_base",
                DIMENSION, DIMENSION, 88, 38, 114, true, false));
        assertFalse(RducSpawnerBinding.matchesSite("rdp:rduc", "rpuc_forward_base",
                DIMENSION, 1, 88, 38, 114, true, true));
        assertFalse(RducSpawnerBinding.matchesSite("rdp:rduc", "rpuc_forward_base",
                DIMENSION, DIMENSION, 87, 38, 114, true, true));
    }

    @Test
    public void requiresManualReceiptWithExactTemplateFactionFacilityAndPlacement() {
        assertTrue(RducSpawnerBinding.matchesReceipt(true, DIMENSION, DIMENSION,
                ORIGIN, ORIGIN, true, true, "rdp_military_base_v1",
                "rdp:rduc", "rpuc_forward_base"));
        assertFalse(RducSpawnerBinding.matchesReceipt(false, DIMENSION, DIMENSION,
                ORIGIN, ORIGIN, true, true, "rdp_military_base_v1",
                "rdp:rduc", "rpuc_forward_base"));
        assertFalse(RducSpawnerBinding.matchesReceipt(true, DIMENSION, DIMENSION,
                ORIGIN, ORIGIN, true, true, "basemilitar",
                "rdp:rduc", "rpuc_forward_base"));
        assertFalse(RducSpawnerBinding.matchesReceipt(true, DIMENSION, DIMENSION,
                ORIGIN, ORIGIN, true, true, "rdp_military_base_v1",
                "rdp:chaos_insurgency", "rpuc_forward_base"));
        assertFalse(RducSpawnerBinding.matchesReceipt(true, DIMENSION, 1,
                ORIGIN, ORIGIN, true, true, "rdp_military_base_v1",
                "rdp:rduc", "rpuc_forward_base"));
        assertFalse(RducSpawnerBinding.matchesReceipt(true, DIMENSION, DIMENSION,
                ORIGIN, ORIGIN, false, true, "rdp_military_base_v1",
                "rdp:rduc", "rpuc_forward_base"));
        assertFalse(RducSpawnerBinding.matchesReceipt(true, DIMENSION, DIMENSION,
                ORIGIN, ORIGIN, true, false, "rdp_military_base_v1",
                "rdp:rduc", "rpuc_forward_base"));
    }

    @Test
    public void restrictsEnrollmentToArmySoldierSpawns() {
        assertTrue(RducSpawnerBinding.isTargetEntityType("techguns:armysoldier"));
        assertFalse(RducSpawnerBinding.isTargetEntityType("techguns:bandit"));
        assertFalse(RducSpawnerBinding.isTargetEntityType("techguns:attackhelicopter"));
    }

    @Test
    public void registersExistingSpawnersOnlyInsideRducForwardBaseOrAirfieldSites() {
        net.minecraft.util.math.BlockPos pos = net.minecraft.util.math.BlockPos.ORIGIN;
        com.rdp.militarycore.simulation.SiteBounds bounds =
                new com.rdp.militarycore.simulation.SiteBounds(DIMENSION,
                        pos, new net.minecraft.util.math.BlockPos(30, 30, 30));
        assertTrue(RducSpawnerBinding.broadCandidateSite(
                new com.rdp.militarycore.simulation.SimulationData.Site(
                        java.util.UUID.randomUUID(), bounds, "rpuc_forward_base", "rdp:rduc", 0),
                DIMENSION, pos, pos));
        assertTrue(RducSpawnerBinding.broadCandidateSite(
                new com.rdp.militarycore.simulation.SimulationData.Site(
                        java.util.UUID.randomUUID(), bounds, "rpuc_airfield", "rdp:rduc", 0),
                DIMENSION, pos, pos));
        assertFalse(RducSpawnerBinding.broadCandidateSite(
                new com.rdp.militarycore.simulation.SimulationData.Site(
                        java.util.UUID.randomUUID(), bounds, "chaos_insurgency_factory", "rdp:chaos_insurgency", 0),
                DIMENSION, pos, pos));
    }
}
