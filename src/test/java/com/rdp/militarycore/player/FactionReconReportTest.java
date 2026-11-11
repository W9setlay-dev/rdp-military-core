package com.rdp.militarycore.player;

import net.minecraft.nbt.NBTTagCompound;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class FactionReconReportTest {
    @Test
    public void roundTripsThroughTypedNbt() {
        FactionReconReport report = new FactionReconReport(
                7,
                123456L,
                Arrays.asList(new FactionReconReport.Cell(120, -40, 72, 0x445566)),
                Arrays.asList(new FactionReconReport.Contact("uuid", "contact", 3, 121, 80, -39,
                        false, 1, 0.75F, 123400L)),
                true);
        FactionReconReport loaded = FactionReconReport.readFromNbt(report.writeToNbt());

        assertEquals(7, loaded.getDimension());
        assertEquals(123456L, loaded.getCapturedAt());
        assertTrue(loaded.isTargetingUnlocked());
        assertEquals(1, loaded.getCells().size());
        assertEquals(0x445566, loaded.getCells().get(0).getColor());
        assertEquals("uuid", loaded.getContacts().get(0).getUuid());
        assertEquals(0.75F, loaded.getContacts().get(0).getQuality(), 0.0F);
    }

    @Test
    public void legacyCapabilityDataLoadsWithoutReconCursors() {
        NBTTagCompound legacy = new NBTTagCompound();
        legacy.setInteger("SchemaVersion", 1);

        FactionData restored = new FactionData();
        restored.deserializeNBT(legacy);

        assertEquals(0L, restored.getLastReconReportSequence("rdp:alliance"));
    }

    @Test
    public void reportCollectionsAreImmutable() {
        FactionReconReport report = new FactionReconReport(0, 1L, Collections.<FactionReconReport.Cell>emptyList(),
                Collections.<FactionReconReport.Contact>emptyList(), false);
        assertEquals(0, report.getCells().size());
        try {
            report.getCells().add(new FactionReconReport.Cell(1, 2, 3, 4));
        } catch (UnsupportedOperationException expected) {
            return;
        }
        throw new AssertionError("Recon report cells must be immutable.");
    }

    @Test
    public void playerCapabilityPersistsMonotonicFactionDeliveryCursors() {
        FactionData data = new FactionData();
        data.setLastReconReportSequence("rdp:alliance", 8L);

        FactionData restored = new FactionData();
        restored.deserializeNBT(data.serializeNBT());

        assertEquals(8L, restored.getLastReconReportSequence("rdp:alliance"));
        try {
            restored.setLastReconReportSequence("rdp:alliance", 7L);
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("Recon delivery cursors must not move backwards.");
    }
}
