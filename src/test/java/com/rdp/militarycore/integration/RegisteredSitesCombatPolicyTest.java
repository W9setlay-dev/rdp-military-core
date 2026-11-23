package com.rdp.militarycore.integration;

import org.junit.Test;

import static org.junit.Assert.*;

public class RegisteredSitesCombatPolicyTest {
    @Test
    public void managedNpcCanOnlyAttackHostileFactionsOrFactionlessNonPlayersAtOperatingSites() {
        assertTrue(RegisteredSites.permitsManagedCombatTarget(true, false, true, true));
        assertFalse(RegisteredSites.permitsManagedCombatTarget(true, false, true, false));
        assertFalse(RegisteredSites.permitsManagedCombatTarget(true, true, false, false));
        assertTrue(RegisteredSites.permitsManagedCombatTarget(true, false, false, false));
    }

    @Test
    public void managedNpcCannotAttackWhenItsHomeSiteIsNotOperating() {
        assertFalse(RegisteredSites.permitsManagedCombatTarget(false, false, true, true));
        assertFalse(RegisteredSites.permitsManagedCombatTarget(false, false, false, false));
    }

    @Test
    public void customNpcCanDefendItsOperatingSiteFromConfiguredHostiles() {
        assertFalse(target(false, true, true, false, false, true, true, false, false, false));
        assertTrue(target(false, true, true, true, false, true, true, false, false, false));
        assertFalse(target(false, false, false, false, false, true, true, false, false, false));
        assertFalse(target(false, true, true, true, false, true, false, false, false, false));
        assertTrue(target(true, true, false, false, false, true, true, false, false, false));
        assertTrue(target(false, true, true, true, true, true, true, false, false, false));
        assertFalse(target(false, true, true, true, true, false, false, false, false, false));
    }

    @Test
    public void civilianActorsOnlyDefendAgainstTheirRecentDirectAggressor() {
        assertFalse(target(false, true, true, false, false, true, true, false, true, false));
        assertFalse(target(false, true, false, false, false, false, false, false, true, true));
        assertTrue(target(false, true, true, false, true, false, false, false, true, true));
        assertFalse(target(false, true, true, false, true, false, false, false, true, false));
        assertFalse(target(false, true, true, false, false, true, true, true, true, true));
    }

    @Test
    public void factionActorsCannotTargetCivilianActorsEvenWhenRelationsAreHostile() {
        assertFalse(target(true, true, true, false, false, true, true, true, false, false));
        assertFalse(target(false, true, true, true, false, true, true, true, false, false));
    }

    private static boolean target(boolean checkpoint, boolean operating, boolean actorAtHome, boolean localHostile,
                                  boolean player,
                                  boolean factionKnown, boolean hostile, boolean civilianTarget,
                                  boolean civilianActor, boolean selfDefense) {
        return RegisteredSites.permitsCustomNpcTarget(checkpoint, operating, actorAtHome, localHostile, player,
                factionKnown, hostile, civilianTarget, civilianActor, selfDefense);
    }
}
