package com.rdp.militarycore.warfare;

import org.junit.Test;
import static org.junit.Assert.*;

public class PilotPolicyTest {
    private PilotPolicy.Context context(PilotPolicy.Target target, int fatigue, int fuel, int exposure, boolean recon, boolean clearance) {
        return new PilotPolicy.Context(target, 60, fatigue, 70, fuel, exposure, true, false, recon, false, false, clearance);
    }
    @Test public void weaponsRequireReconClearanceAndNativeCapability() {
        assertEquals(PilotPolicy.Weapon.NONE, PilotPolicy.decide(context(PilotPolicy.Target.ARMOR, 0, 100, 0, false, true)).weapon);
        assertEquals(PilotPolicy.Weapon.GUIDED, PilotPolicy.decide(context(PilotPolicy.Target.CONVOY, 0, 100, 0, true, true)).weapon);
        assertEquals(PilotPolicy.Weapon.NONE, PilotPolicy.decide(context(PilotPolicy.Target.HARDENED, 0, 100, 0, true, false)).weapon);
        assertEquals(PilotPolicy.Weapon.NONE, PilotPolicy.decide(context(PilotPolicy.Target.EMITTING_RADAR, 0, 100, 0, true, true)).weapon);
    }
    @Test public void exhaustionFuelExposureAndInterceptionCauseEgress() {
        assertTrue(PilotPolicy.decide(context(PilotPolicy.Target.ARMOR, 80, 100, 0, true, true)).egress);
        assertTrue(PilotPolicy.decide(context(PilotPolicy.Target.ARMOR, 0, 20, 0, true, true)).egress);
        assertTrue(PilotPolicy.decide(context(PilotPolicy.Target.ARMOR, 0, 100, 400, true, true)).egress);
        assertTrue(PilotPolicy.decide(context(PilotPolicy.Target.AIRCRAFT, 0, 100, 0, true, true)).requestEscort);
        assertFalse(PilotPolicy.strategicAuthorized(3, null, false, true, true, true));
        assertTrue(PilotPolicy.strategicAuthorized(3, null, true, true, true, true));
        assertFalse(PilotPolicy.strategicAuthorized(4, 100, true, true, false, true));
    }
}
