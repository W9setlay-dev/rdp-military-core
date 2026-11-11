package com.rdp.militarycore.world;

import com.rdp.militarycore.player.FactionReconReport;
import net.minecraft.nbt.NBTTagCompound;
import org.junit.Test;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class FactionReconSavedDataTest {
    private static final UUID REPORTER = UUID.fromString("11111111-2222-3333-4444-555555555555");

    @Test
    public void persistsFactionSharedReportsInSequenceOrder() {
        FactionReconSavedData data = new FactionReconSavedData(FactionReconSavedData.DATA_NAME);
        data.appendReport("rdp:alliance", REPORTER, "pilot", 100L, report(0, 10L));
        data.appendReport("rdp:alliance", REPORTER, "pilot", 110L, report(1, 11L));

        FactionReconSavedData restored = new FactionReconSavedData(FactionReconSavedData.DATA_NAME);
        restored.readFromNBT(data.writeToNBT(new NBTTagCompound()));
        List<FactionReconSavedData.ReportEntry> entries =
                restored.getReportsAfter("rdp:alliance", 0L, 111L, 5);

        assertEquals(2, entries.size());
        assertEquals(1L, entries.get(0).getSequence());
        assertEquals(2L, entries.get(1).getSequence());
        assertEquals("pilot", entries.get(0).getReporterName());
        assertEquals(1, entries.get(1).getReport().getDimension());
    }

    @Test
    public void expiresReportsAfterThreeInGameDays() {
        FactionReconSavedData data = new FactionReconSavedData(FactionReconSavedData.DATA_NAME);
        data.appendReport("rdp:alliance", REPORTER, "pilot", 100L, report(0, 10L));

        assertTrue(data.getReportsAfter("rdp:alliance", 0L,
                100L + FactionReconSavedData.REPORT_LIFETIME_TICKS, 5).isEmpty());
    }

    @Test
    public void retainsOnlyFiftyNewestReportsPerFaction() {
        FactionReconSavedData data = new FactionReconSavedData(FactionReconSavedData.DATA_NAME);
        for (int index = 0; index < 51; index++) {
            data.appendReport("rdp:alliance", REPORTER, "pilot", index, report(index, index));
        }

        List<FactionReconSavedData.ReportEntry> entries =
                data.getReportsAfter("rdp:alliance", 0L, 51L, 5);

        assertEquals(5, entries.size());
        assertEquals(2L, entries.get(0).getSequence());
        assertEquals(6L, entries.get(4).getSequence());
        assertEquals(51L, data.getLatestSequence("rdp:alliance"));
    }

    @Test
    public void limitsLoginDeliveryBatchSize() {
        FactionReconSavedData data = new FactionReconSavedData(FactionReconSavedData.DATA_NAME);
        try {
            data.getReportsAfter("rdp:alliance", 0L, 0L,
                    FactionReconSavedData.MAX_LOGIN_DELIVERY_BATCH + 1);
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("Oversized recon login batches must be rejected.");
    }

    private static FactionReconReport report(int dimension, long capturedAt) {
        return new FactionReconReport(dimension, capturedAt,
                Collections.<FactionReconReport.Cell>emptyList(),
                Collections.<FactionReconReport.Contact>emptyList(), false);
    }
}
