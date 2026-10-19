package com.rdp.militarycore.player;

import net.minecraft.nbt.NBTTagCompound;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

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
        assertEquals(0, data.getReputation("rdp:blue"));
    }
}
