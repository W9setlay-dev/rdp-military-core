package com.rdp.militarycore.warfare;

import org.junit.Test;
import static org.junit.Assert.*;

public class ConvoySteeringTest {
    @Test public void reversingFleetKeepsHeadingAndUsesNativeReverseOnlyWhenAvailable() {
        ConvoySteering reverse = ConvoySteering.toward(-20, 0, -90, 0, 0, true, true, false);
        assertEquals(0, reverse.turn, .001); assertTrue(reverse.backward); assertFalse(reverse.forward); assertFalse(reverse.brake);
        ConvoySteering unsupported = ConvoySteering.toward(-20, 0, -90, 0, 0, true, false, false);
        assertTrue(unsupported.brake); assertFalse(unsupported.backward); assertFalse(unsupported.forward);
        assertEquals(4, Math.abs(unsupported.turn), .001);
    }
    @Test public void headingChangesWaitForNativeBrakingToRemoveMomentum() {
        ConvoySteering coasting = ConvoySteering.toward(0, 20, -90, .3, .18, false, true, false);
        assertTrue(coasting.brake); assertEquals(0, coasting.turn, .001); assertFalse(coasting.forward);
        ConvoySteering stopped = ConvoySteering.toward(0, 20, -90, .01, 0, false, true, false);
        assertTrue(stopped.brake); assertEquals(4, stopped.turn, .001);
        ConvoySteering aligned = ConvoySteering.toward(20, 0, -90, .1, .1, false, true, false);
        assertTrue(aligned.forward); assertFalse(aligned.backward); assertFalse(aligned.brake);
    }
    @Test public void excessiveNativeSpeedBrakesWithoutAddingThrottle() {
        ConvoySteering steering = ConvoySteering.toward(20, 0, -90, .6, .1, false, true, false);
        assertTrue(steering.brake); assertFalse(steering.forward); assertFalse(steering.backward);
        assertThrows(IllegalArgumentException.class, () -> ConvoySteering.toward(Double.NaN, 0, 0, 0, 0, false, true, false));
    }
    @Test public void finalApproachBrakesBeforeTheNativeChassisCanCoastPastItsParkingPoint() {
        ConvoySteering parking = ConvoySteering.toward(10, 0, -90, .3, .18, false, true, true);
        assertTrue(parking.brake); assertFalse(parking.forward);
        ConvoySteering transit = ConvoySteering.toward(10, 0, -90, .3, .18, false, true, false);
        assertFalse(transit.brake);
        ConvoySteering creeping = ConvoySteering.toward(10, 0, -90, .01, 0, false, true, true);
        assertTrue(creeping.forward);
    }
}
