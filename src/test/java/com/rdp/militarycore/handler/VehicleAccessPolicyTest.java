package com.rdp.militarycore.handler;

import com.rdp.militarycore.faction.FactionRelation;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class VehicleAccessPolicyTest {
    @Test
    public void claimedVehicleRequiresAlliedFactionAndAccessStage() {
        assertTrue(VehicleAccessPolicy.isAuthorized(
                "rdp:remnant", "rdp:remnant", FactionRelation.ALLIED, true));
        assertFalse(VehicleAccessPolicy.isAuthorized(
                "rdp:remnant", "rdp:remnant", FactionRelation.ALLIED, false));
        assertTrue(VehicleAccessPolicy.isAuthorized(
                "rdp:ally", "rdp:remnant", FactionRelation.ALLIED, true));
        assertFalse(VehicleAccessPolicy.isAuthorized(
                "rdp:ally", "rdp:remnant", FactionRelation.NEUTRAL, true));
        assertFalse(VehicleAccessPolicy.isAuthorized(
                "rdp:enemy", "rdp:remnant", FactionRelation.HOSTILE, true));
        assertFalse(VehicleAccessPolicy.isAuthorized(
                null, "rdp:remnant", null, true));
    }
}
