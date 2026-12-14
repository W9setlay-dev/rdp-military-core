package com.rdp.militarycore.warfare;

import net.minecraft.nbt.NBTTagCompound;
import org.junit.Test;
import java.util.UUID;
import static org.junit.Assert.*;

public class PersonnelSavedDataTest {
    @Test public void lateNativeRecoveryReleasesMissingCrewWithoutAwardingMissionCredit() {
        PersonnelSavedData data = new PersonnelSavedData("test"); UUID id = UUID.randomUUID(), mission = UUID.randomUUID();
        data.enroll(id, "rdp:rduc", UUID.randomUUID(), "pilot", "Pilot", 1); data.assign(id, mission);
        data.release(id, mission, mission, false, 0);
        assertFalse(data.find(id).hasUniqueId("Operation"));
        assertFalse(data.ready(id, 2)); assertThrows(IllegalArgumentException.class, () -> data.recoverMissing(id, UUID.randomUUID(), 2));
        assertTrue(data.recoverMissing(id, mission, 2)); assertFalse(data.recoverMissing(id, mission, 2));
        assertEquals(0, data.find(id).getInteger("Missions")); assertEquals(0, data.find(id).getInteger("Experience"));
        data.observe(id, 3, true, true); assertThrows(IllegalArgumentException.class, () -> data.recoverMissing(id, mission, 4));
    }
    @Test public void legacyReleasedUuidTagsDoNotKeepCrewLeasedAfterReopen() {
        PersonnelSavedData data = new PersonnelSavedData("test"); UUID id = UUID.randomUUID(), mission = UUID.randomUUID();
        data.enroll(id, "rdp:rduc", UUID.randomUUID(), "pilot", "Pilot", 1); data.assign(id, mission);
        data.release(id, mission, mission, false, 0);
        NBTTagCompound root = data.writeToNBT(new NBTTagCompound());
        root.getTagList("People", 10).getCompoundTagAt(0).setUniqueId("Operation", mission);
        PersonnelSavedData reopened = new PersonnelSavedData("test"); reopened.readFromNBT(root);
        assertFalse(reopened.find(id).hasUniqueId("Operation")); assertTrue(reopened.recoverMissing(id, mission, 2));
        assertTrue(reopened.availableForMission(id));
    }
    @Test public void fatigueCannotFlickerGuidanceAuthorityBetweenAdjacentTicks() {
        PersonnelSavedData data = new PersonnelSavedData("test"); UUID person = UUID.randomUUID();
        data.enroll(person, "rdp:rduc", UUID.randomUUID(), "crew", "Crew", 0); data.assign(person, UUID.randomUUID());
        for (int i = 1; i <= 25; i++) data.observe(person, i * 200L, true, false);
        assertEquals(25, data.find(person).getInteger("Fatigue"));
        assertTrue(data.ready(person, 5000)); assertTrue(data.ready(person, 5001));
    }
    @Test public void careerAndAssignmentSurviveRestartAndReceiptsCannotAwardTwice() {
        PersonnelSavedData data = new PersonnelSavedData("test"); UUID pilot = UUID.randomUUID(), site = UUID.randomUUID(), operation = UUID.randomUUID(), receipt = UUID.randomUUID();
        data.enroll(pilot, "rdp:rduc", site, "pilot", "Pilot", 0); data.assign(pilot, operation);
        data.observe(pilot, 200, true, false); assertEquals(1, data.find(pilot).getInteger("Fatigue"));
        PersonnelSavedData reopened = new PersonnelSavedData("test"); reopened.readFromNBT(data.writeToNBT(new NBTTagCompound()));
        assertEquals(operation, reopened.find(pilot).getUniqueId("Operation"));
        reopened.release(pilot, operation, receipt, true, 3); reopened.release(pilot, operation, receipt, true, 3);
        assertEquals(3, reopened.find(pilot).getInteger("Experience")); assertEquals(1, reopened.find(pilot).getInteger("Missions"));
        reopened.observe(pilot, 400, true, true); reopened.enroll(pilot, "rdp:rduc", site, "pilot", "Replacement", 401);
        assertEquals("DEAD", reopened.find(pilot).getString("State")); assertFalse(reopened.ready(pilot, 400));
        assertThrows(IllegalArgumentException.class, () -> reopened.assign(pilot, UUID.randomUUID()));
    }
    @Test public void unloadDoesNotInventDeathOrOfflineFatigue() {
        PersonnelSavedData data = new PersonnelSavedData("test"); UUID pilot = UUID.randomUUID();
        data.enroll(pilot, "rdp:rduc", UUID.randomUUID(), "crew", "Crew", 0); data.assign(pilot, UUID.randomUUID());
        data.observe(pilot, 72000, false, false); assertEquals(0, data.find(pilot).getInteger("Fatigue"));
        NBTTagCompound copy = data.find(pilot); copy.setString("State", "DEAD"); assertEquals("ASSIGNED", data.find(pilot).getString("State"));
        assertThrows(IllegalArgumentException.class, () -> data.readFromNBT(new NBTTagCompound())); assertNotNull(data.find(pilot));
    }
}
