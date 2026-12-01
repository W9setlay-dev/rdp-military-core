package com.rdp.militarycore.integration;

import net.minecraft.nbt.NBTTagCompound;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class RegisteredSitesJournalTest {
    @Test
    public void repeatedNuclearReconciliationDoesNotDirtyAnUnchangedOrder() {
        NBTTagCompound order = new NBTTagCompound();
        assertTrue(NuclearEscalation.setOrderState(order,
                "ENDED_AMBIGUOUS", "NATIVE_MISSILE_HEALTH_ZERO"));
        assertFalse(NuclearEscalation.setOrderState(order,
                "ENDED_AMBIGUOUS", "NATIVE_MISSILE_HEALTH_ZERO"));
        assertEquals("ENDED_AMBIGUOUS", order.getString("Phase"));
        assertEquals("NATIVE_MISSILE_HEALTH_ZERO", order.getString("Outcome"));
    }

    @Test
    public void manualRcReceiptRequiresExactTemplateAndNoGenerationInfo() {
        assertTrue(RecurrentComplexProvider.matchesManual(
                "RDP_Snow_Airbase", null, "RDP_Snow_Airbase"));
        assertTrue(RecurrentComplexProvider.matchesManual(
                "RDP_Snow_Airbase", "", "RDP_Snow_Airbase"));
        assertFalse(RecurrentComplexProvider.matchesManual(
                "RDP_Snow_Airbase", "natural_default", "RDP_Snow_Airbase"));
        assertFalse(RecurrentComplexProvider.matchesManual(
                "OtherTemplate", null, "RDP_Snow_Airbase"));
    }

    @Test
    public void legacyJournalMissingOperationsIsMarkedForOneTimeRewrite() {
        NBTTagCompound legacy = new NBTTagCompound();
        NBTTagCompound bindings = new NBTTagCompound();
        NBTTagCompound binding = new NBTTagCompound();
        binding.setString("Faction", "rdp:rpuc");
        bindings.setTag("factory", binding);
        legacy.setTag("Bindings", bindings);

        RegisteredSites.Journal journal = new RegisteredSites.Journal("test");
        journal.readFromNBT(legacy);

        assertTrue(journal.isDirty());
        assertEquals("rdp:rduc", journal.binding("factory").getString("Faction"));
        assertTrue(journal.writeToNBT(new NBTTagCompound()).hasKey("Operations", 10));
    }

    @Test
    public void currentJournalDoesNotNeedRewrite() {
        NBTTagCompound current = new NBTTagCompound();
        current.setTag("Bindings", new NBTTagCompound());
        current.setTag("Operations", new NBTTagCompound());

        RegisteredSites.Journal journal = new RegisteredSites.Journal("test");
        journal.readFromNBT(current);

        assertFalse(journal.isDirty());
    }

    @Test(expected = IllegalArgumentException.class)
    public void journalRejectsWrongTypeInsteadOfOverwritingItAsEmpty() {
        NBTTagCompound malformed = new NBTTagCompound();
        malformed.setString("Operations", "not a compound");

        new RegisteredSites.Journal("test").readFromNBT(malformed);
    }
}
