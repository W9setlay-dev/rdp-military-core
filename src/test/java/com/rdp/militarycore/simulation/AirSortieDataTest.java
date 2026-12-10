package com.rdp.militarycore.simulation;

import net.minecraft.nbt.NBTTagCompound;
import org.junit.Test;
import java.util.UUID;
import static org.junit.Assert.*;

public class AirSortieDataTest {
    @Test
    public void reloadKeepsIdentityPhaseAndReleaseReceiptAndCopiesAreIsolated() {
        UUID aircraft = UUID.randomUUID();
        UUID sortie = UUID.randomUUID();
        NBTTagCompound record = record(sortie);
        AirSortieData data = new AirSortieData("test");
        data.record(aircraft, record);
        record.setString("Phase", "RTB");
        assertEquals("ON_STATION", data.find(aircraft).getString("Phase"));
        NBTTagCompound updated = data.find(aircraft);
        updated.getCompoundTag("Assignment").setBoolean("FpvPayloadReleased", true);
        data.record(aircraft, updated);
        AirSortieData reopened = new AirSortieData("test");
        reopened.readFromNBT(data.writeToNBT(new NBTTagCompound()));
        assertEquals(sortie, reopened.find(aircraft).getUniqueId("Sortie"));
        assertTrue(reopened.find(aircraft).getCompoundTag("Assignment").getBoolean("FpvPayloadReleased"));
        reopened.close(aircraft);
        reopened.close(aircraft);
        assertNull(reopened.find(aircraft));
    }

    @Test
    public void malformedReloadPreservesExistingReceipts() {
        AirSortieData data = new AirSortieData("test");
        UUID aircraft = UUID.randomUUID();
        data.record(aircraft, record(UUID.randomUUID()));
        assertThrows(IllegalArgumentException.class, () -> data.readFromNBT(new NBTTagCompound()));
        assertNotNull(data.find(aircraft));
    }

    private static NBTTagCompound record(UUID sortie) {
        NBTTagCompound record = new NBTTagCompound();
        record.setUniqueId("Site", UUID.randomUUID());
        record.setUniqueId("Sortie", sortie);
        record.setString("Phase", "ON_STATION");
        record.setInteger("Dimension", 0);
        record.setTag("Assignment", new NBTTagCompound());
        return record;
    }
}
