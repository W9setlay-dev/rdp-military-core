package com.rdp.militarycore.player;

import net.minecraft.nbt.NBTTagCompound;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class FactionDataPersistenceTest {
    @Test
    public void factionAndReputationRoundTrip() {
        FactionData original = new FactionData();
        original.setFactionId("rdp:blue");
        original.setReputation("rdp:red", -40);
        original.setReputation("rdp:neutral", 25);

        FactionData loaded = new FactionData();
        loaded.deserializeNBT(original.serializeNBT());

        assertEquals("rdp:blue", loaded.getFactionId());
        assertEquals(-40, loaded.getReputation("rdp:red"));
        assertEquals(25, loaded.getReputation("rdp:neutral"));
        assertEquals(0, loaded.getReputation("rdp:unknown"));
    }

    @Test
    public void emptyDataCanBeReadAsAnUnassignedPlayer() {
        FactionData data = new FactionData();
        data.deserializeNBT(new NBTTagCompound());

        assertNull(data.getFactionId());
        assertNull(data.getPendingFactionId());
        assertEquals(0, data.getReputation("rdp:blue"));
    }

    @Test
    public void pendingApplicationSurvivesReloadAndApprovalConsumesItOnce() {
        FactionData applicant = new FactionData();
        applicant.applyToFaction("rdp:blue");
        applicant.applyToFaction("rdp:blue");
        assertThrows(IllegalStateException.class, () -> applicant.applyToFaction("rdp:red"));

        FactionData restored = new FactionData();
        restored.deserializeNBT(applicant.serializeNBT());
        assertNull(restored.getFactionId());
        assertEquals("rdp:blue", restored.getPendingFactionId());
        assertFalse(restored.approveFactionApplication("rdp:red"));
        assertTrue(restored.approveFactionApplication("rdp:blue"));
        assertFalse(restored.approveFactionApplication("rdp:blue"));

        applicant.deserializeNBT(restored.serializeNBT());
        assertEquals("rdp:blue", applicant.getFactionId());
        assertNull(applicant.getPendingFactionId());
        assertThrows(IllegalStateException.class, () -> applicant.applyToFaction("rdp:red"));
    }

    @Test
    public void withdrawalPreventsApprovalOfAnOldApplication() {
        FactionData applicant = new FactionData();
        applicant.applyToFaction("rdp:blue");
        assertTrue(applicant.withdrawFactionApplication());
        assertFalse(applicant.withdrawFactionApplication());
        applicant.applyToFaction("rdp:red");
        assertFalse(applicant.approveFactionApplication("rdp:blue"));
        assertEquals("rdp:red", applicant.getPendingFactionId());
    }
}
