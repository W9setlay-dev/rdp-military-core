package com.rdp.militarycore.warfare;

import org.junit.Test;
import static org.junit.Assert.*;

public class MissionBudgetTest {
    @Test public void targetGridIsSharedAcrossOwnersAndUnknownActiveTargetsHoldTheDimension() {
        MissionBudget budget = new MissionBudget(); WarfareConfig policy = WarfareConfig.defaults();
        budget.occupy("legacy/flight", 0, new net.minecraft.util.math.BlockPos(-1, 64, -1), true, 1);
        assertFalse(budget.reserve("strike/cas", "rdp:rduc", 0, MissionBudget.Category.CAS, new net.minecraft.util.math.BlockPos(-30, 64, -20), true, 10000, policy));
        assertTrue(budget.reserve("linked/recon", "rdp:rduc", 0, MissionBudget.Category.OTHER, new net.minecraft.util.math.BlockPos(-30, 64, -20), false, 10000, policy));
        assertTrue(budget.reserve("strike/cas", "rdp:rduc", 1, MissionBudget.Category.CAS, new net.minecraft.util.math.BlockPos(-30, 64, -20), true, 10000, policy));
        assertFalse(budget.reserve("strike/cas", "rdp:rduc", 1, MissionBudget.Category.CAS, new net.minecraft.util.math.BlockPos(100, 64, 100), true, 10000, policy));
        MissionBudget unknown = new MissionBudget(); unknown.occupy("legacy/unresolved", 0, null, true, 0);
        assertFalse(unknown.reserve("attack", "rdp:rduc", 0, MissionBudget.Category.CAS, net.minecraft.util.math.BlockPos.ORIGIN, true, 50000, policy));
    }
    @Test public void targetCooldownExpiresButAnActiveFlightDoesNotExpireByTimer() {
        MissionBudget budget = new MissionBudget(); WarfareConfig policy = WarfareConfig.defaults(); net.minecraft.util.math.BlockPos target = new net.minecraft.util.math.BlockPos(10, 64, 10);
        budget.occupy("strike/recovered", 0, target, false, 10);
        assertFalse(budget.reserve("linked/attack", "rdp:rduc", 0, MissionBudget.Category.INTERDICTION, target, true, 1209, policy));
        assertTrue(budget.reserve("linked/attack", "rdp:rduc", 0, MissionBudget.Category.INTERDICTION, target, true, 1210, policy));
        assertFalse(budget.reserve("legacy/attack", "rdp:chaos_insurgency", 0, MissionBudget.Category.STRATEGIC, target, true, 50000, policy));
    }
    @Test public void differentOwnersShareLimitsAndSameTickReplayCannotSpendAnotherSlot() {
        MissionBudget budget = new MissionBudget(); WarfareConfig policy = WarfareConfig.defaults();
        budget.add("linked/one", "rdp:rduc", 0, MissionBudget.Category.OTHER);
        assertTrue(budget.reserve("strike/two", "rdp:rduc", 0, MissionBudget.Category.CAS, policy));
        assertTrue(budget.reserve("strike/two", "rdp:rduc", 0, MissionBudget.Category.CAS, policy));
        assertFalse(budget.reserve("legacy/three", "rdp:rduc", 1, MissionBudget.Category.OTHER, policy));
        assertThrows(IllegalArgumentException.class, () -> budget.add("strike/two", "rdp:chaos_insurgency", 0, MissionBudget.Category.CAS));
    }
    @Test public void unknownOwnersAndCategoriesHoldCapacityWhileFactionsKeepIndependentCategoryLimits() {
        MissionBudget budget = new MissionBudget(); WarfareConfig policy = WarfareConfig.defaults();
        budget.add("legacy/unknown", null, 0, null);
        assertFalse(budget.reserve("sead", "rdp:rduc", 0, MissionBudget.Category.SEAD, policy));
        assertTrue(budget.reserve("cas", "rdp:rduc", 0, MissionBudget.Category.CAS, policy));
        assertTrue(budget.reserve("cas2", "rdp:chaos_insurgency", 0, MissionBudget.Category.CAS, policy));
        assertFalse(budget.reserve("cas3", "rdp:rduc", 1, MissionBudget.Category.CAS, policy));
    }
    @Test public void categoryLimitFollowsFactionAcrossDimensions() throws Exception {
        java.nio.file.Path file = java.nio.file.Files.createTempFile("rdp-budget-", ".json");
        try {
            java.nio.file.Files.write(file, "{\"version\":1,\"factionLimit\":8,\"dimensionLimit\":8,\"casLimit\":2}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            WarfareConfig policy = WarfareConfig.read(file); MissionBudget budget = new MissionBudget();
            assertTrue(budget.reserve("rduc/one", "rdp:rduc", 0, MissionBudget.Category.CAS, policy));
            assertTrue(budget.reserve("rduc/two", "rdp:rduc", 1, MissionBudget.Category.CAS, policy));
            assertFalse(budget.reserve("rduc/three", "rdp:rduc", 2, MissionBudget.Category.CAS, policy));
            assertTrue(budget.reserve("chaos/one", "rdp:chaos_insurgency", 0, MissionBudget.Category.CAS, policy));
            assertTrue(budget.reserve("rduc/sead", "rdp:rduc", 0, MissionBudget.Category.SEAD, policy));
        } finally { java.nio.file.Files.deleteIfExists(file); }
    }
}
