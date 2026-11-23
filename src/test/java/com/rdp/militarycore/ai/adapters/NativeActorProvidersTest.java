package com.rdp.militarycore.ai.adapters;

import org.junit.Test;

import static org.junit.Assert.*;

public class NativeActorProvidersTest {
    @Test
    public void flyingNavigationDoesNotTreatMovementAnimationAsNativeTaskOwnership() {
        assertFalse(NativeActorProviders.isNativeBusy(false, 1, 1, false, false));
        assertTrue(NativeActorProviders.isNativeBusy(false, 1, 0, false, false));
    }

    @Test
    public void flightStillYieldsToDisabledAiInteractionAndCombat() {
        assertTrue(NativeActorProviders.isNativeBusy(true, 0, 1, false, false));
        assertTrue(NativeActorProviders.isNativeBusy(false, 1, 1, true, false));
        assertTrue(NativeActorProviders.isNativeBusy(false, 1, 1, false, true));
    }
}
