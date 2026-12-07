package com.rdp.militarycore.integration;

import net.minecraft.nbt.NBTTagCompound;
import org.junit.Test;

import java.util.UUID;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class TechgunsSiteSpawnsTest {
    @Test
    public void limitsTwoSuccessfulSpawnsPerSiteAcrossSaveAndReload() {
        UUID camp = UUID.randomUUID();
        UUID otherCamp = UUID.randomUUID();
        TechgunsSiteSpawns original = new TechgunsSiteSpawns("test");
        original.recordSpawn(camp);
        assertFalse(original.atLimit(camp));

        TechgunsSiteSpawns loaded = new TechgunsSiteSpawns("test");
        loaded.readFromNBT(original.writeToNBT(new NBTTagCompound()));
        assertFalse(loaded.atLimit(camp));

        loaded.recordSpawn(camp);
        original.readFromNBT(loaded.writeToNBT(new NBTTagCompound()));
        assertTrue(original.atLimit(camp));
        assertFalse(original.atLimit(otherCamp));
        assertTrue(loaded.isDirty());
    }
}
