package com.rdp.militarycore.world;

import net.minecraft.nbt.NBTTagCompound;
import org.junit.Test;

import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class EscalationTrackerPersistenceTest {
    @Test
    public void persistsEscalationReputationAssetsContactsAndStageUnlocks() {
        EscalationTracker original = new EscalationTracker(EscalationTracker.DATA_NAME);
        UUID operationId = UUID.randomUUID();
        assertTrue(original.advanceOperation(operationId, "phase_0", "phase_1"));
        assertTrue(original.advanceOperation(operationId, "phase_1", "phase_2"));
        assertFalse(original.advanceOperation(operationId, "phase_1", "phase_2"));
        assertFalse(original.advanceOperation(operationId, "phase_0", "phase_3"));
        original.recordCoordinatedContact(0);
        original.recordCoordinatedContact(7);
        original.recordAssetOperation("rdp:remnant");
        original.recordTamperIncident("rdp:remnant");
        original.setReputation("rdp:remnant", -12);
        original.adjustReputation("rdp:remnant", 3);
        original.unlockStage("rdp:remnant", "sat_basic");

        EscalationTracker loaded = new EscalationTracker(EscalationTracker.DATA_NAME);
        loaded.readFromNBT(original.writeToNBT(new NBTTagCompound()));

        assertEquals("phase_2", loaded.getCurrentPhase(operationId));
        assertEquals(2, loaded.getEscalation(operationId));
        assertEquals(1L, loaded.getCoordinatedContactCount(0));
        assertEquals(1L, loaded.getCoordinatedContactCount(7));
        assertEquals(1, loaded.getAssetOperationCount("rdp:remnant"));
        assertEquals(1, loaded.getTamperIncidentCount("rdp:remnant"));
        assertEquals(-9, loaded.getReputation("rdp:remnant"));
        assertEquals(1, loaded.getUnlockedStages("rdp:remnant").size());
        assertEquals("sat_basic", loaded.getUnlockedStages("rdp:remnant").get(0));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsUnsupportedSchema() {
        NBTTagCompound data = new NBTTagCompound();
        data.setInteger("SchemaVersion", 99);
        new EscalationTracker(EscalationTracker.DATA_NAME).readFromNBT(data);
    }
    @Test
    public void migrationIsConservativeAndSurvivesRepeatedReopen() {
        EscalationTracker global = new EscalationTracker("global");
        EscalationTracker legacy = new EscalationTracker("legacy");
        global.setReputation("rdp:remnant", 5);
        legacy.setReputation("rdp:remnant", -30);
        legacy.recordAssetOperation("rdp:remnant");
        legacy.unlockStage("rdp:remnant", "legacy_stage");
        UUID operation = UUID.randomUUID();
        legacy.advanceOperation(operation, "a", "b");
        assertTrue(global.importLegacy(7, legacy));
        legacy.recordAssetOperation("rdp:remnant");
        assertFalse(global.importLegacy(7, legacy));
        EscalationTracker reopened = new EscalationTracker("global");
        reopened.readFromNBT(global.writeToNBT(new NBTTagCompound()));
        assertFalse(reopened.importLegacy(7, legacy));
        assertEquals(1, reopened.getAssetOperationCount("rdp:remnant"));
        assertEquals(5, reopened.getReputation("rdp:remnant"));
        assertEquals("b", reopened.getCurrentPhase(operation));
        assertEquals("legacy_stage", reopened.getUnlockedStages("rdp:remnant").get(0));
    }

    @Test
    public void legacySchemaLoadsAndFailedReadPreservesCurrentState() {
        EscalationTracker tracker = new EscalationTracker("test");
        tracker.setReputation("rdp:remnant", 9);
        NBTTagCompound legacy = tracker.writeToNBT(new NBTTagCompound());
        legacy.setInteger("SchemaVersion", 1);
        legacy.removeTag("ImportedDimensions");
        tracker.readFromNBT(legacy);
        NBTTagCompound corrupt = legacy.copy();
        corrupt.setString("ImportedDimensions", "bad");
        try {
            tracker.readFromNBT(corrupt);
            org.junit.Assert.fail("Corrupt migration metadata accepted");
        } catch (IllegalArgumentException expected) {
            assertEquals(9, tracker.getReputation("rdp:remnant"));
        }
    }
}
