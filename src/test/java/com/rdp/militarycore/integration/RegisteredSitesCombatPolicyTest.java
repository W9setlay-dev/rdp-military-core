package com.rdp.militarycore.integration;

import org.junit.Test;
import com.rdp.militarycore.faction.FactionRelation;
import com.rdp.militarycore.faction.MissionEligibility.Conflict;

import static org.junit.Assert.*;

public class RegisteredSitesCombatPolicyTest {
    @Test
    public void personalRducWarAndTruceTakePrecedenceOverPoliticalStanding() {
        assertTrue(SiteCombat.permitsPlayerConflict(true, Conflict.WAR, FactionRelation.NEUTRAL, false));
        assertTrue(SiteCombat.permitsPlayerConflict(true, Conflict.OPEN_CONFLICT, FactionRelation.ALLIED, false));
        assertFalse(SiteCombat.permitsPlayerConflict(true, Conflict.TRUCE, FactionRelation.HOSTILE, true));
        assertFalse(SiteCombat.permitsPlayerConflict(true, Conflict.LOCAL_RESTRICTIONS, FactionRelation.NEUTRAL, true));
        assertFalse(SiteCombat.permitsPlayerConflict(false, Conflict.TRUCE, FactionRelation.NEUTRAL, true));
        assertFalse(SiteCombat.permitsPlayerConflict(false, Conflict.WAR, FactionRelation.ALLIED, true));
    }

    @Test
    public void aircraftTargetsRequireAResolvedHostileFaction() {
        assertTrue(SiteCombat.permitsFactionTarget("rdp:chaos_insurgency", true));
        assertFalse(SiteCombat.permitsFactionTarget("rdp:rduc", false));
        assertFalse(SiteCombat.permitsFactionTarget("rdp:civilian_settlements", true));
        assertFalse(SiteCombat.permitsFactionTarget(null, true));
    }

    @Test
    public void interceptorRejectsFriendlyAircraftEvenWhenItsPilotIsHostile() {
        assertFalse(McHeliInterceptorCombat.permitsInterceptorTarget("rdp:rduc", false, true, true));
        assertFalse(McHeliInterceptorCombat.permitsInterceptorTarget("rdp:civilian_settlements", true, true, true));
        assertTrue(McHeliInterceptorCombat.permitsInterceptorTarget("rdp:chaos_insurgency", true, true, true));
        assertFalse(McHeliInterceptorCombat.permitsInterceptorTarget("rdp:chaos_insurgency", true, true, false));
        assertFalse(McHeliInterceptorCombat.permitsInterceptorTarget(null, false, true, true));
        assertFalse(McHeliInterceptorCombat.permitsInterceptorTarget(null, false, false, false));
    }

    @Test
    public void reconnaissanceAirPatrolGunnersCannotStartCombat() {
        assertTrue(McHeliGround.allowsGunnerEngagement(McHeliGround.Duty.TURRET.name()));
        assertTrue(McHeliGround.allowsGunnerEngagement(McHeliGround.Duty.FRONTLINE.name()));
        assertFalse(McHeliGround.allowsGunnerEngagement(McHeliGround.Duty.AIR_PATROL.name()));
        assertFalse(McHeliGround.allowsGunnerEngagement(McHeliGround.Duty.TRANSPORT.name()));
    }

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
