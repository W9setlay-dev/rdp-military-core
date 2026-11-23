package com.rdp.militarycore.world;

import com.rdp.militarycore.FactionEventBus;
import com.rdp.militarycore.events.FactionReconReportEvent;
import com.rdp.militarycore.player.FactionReconReport;
import net.minecraft.nbt.NBTTagCompound;
import org.junit.Test;

import java.util.Collections;
import java.util.UUID;

import static org.junit.Assert.assertEquals;

public class FactionReconEventHandlerTest {
    @Test
    public void repeatedStartOnSameEventBusDoesNotDuplicateSubscriptions() {
        FactionReconSavedData data = new FactionReconSavedData(FactionReconSavedData.DATA_NAME);
        FactionReconEventHandler handler = new FactionReconEventHandler(() -> data);
        FactionEventBus eventBus = new FactionEventBus();

        handler.start(eventBus);
        handler.start(eventBus);
        eventBus.post(new FactionReconReportEvent("rdp:alliance",
                UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee"),
                "operator", 200L,
                new FactionReconReport(2, 150L,
                        Collections.<FactionReconReport.Cell>emptyList(),
                        Collections.<FactionReconReport.Contact>emptyList(), false)));

        assertEquals(1, data.getReportsAfter("rdp:alliance", 0L, 200L, 5).size());

        handler.stop();
    }

    @Test
    public void persistsTypedReportEventsUnderTheirFaction() {
        FactionReconSavedData data = new FactionReconSavedData(FactionReconSavedData.DATA_NAME);
        FactionReconEventHandler handler = new FactionReconEventHandler(() -> data);
        FactionEventBus eventBus = new FactionEventBus();
        handler.start(eventBus);
        eventBus.post(new FactionReconReportEvent("rdp:alliance",
                UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee"),
                "operator", 200L,
                new FactionReconReport(2, 150L,
                        Collections.<FactionReconReport.Cell>emptyList(),
                        Collections.<FactionReconReport.Contact>emptyList(), false)));
        handler.stop();

        FactionReconSavedData restored = new FactionReconSavedData(FactionReconSavedData.DATA_NAME);
        restored.readFromNBT(data.writeToNBT(new NBTTagCompound()));

        assertEquals(1, restored.getReportsAfter("rdp:alliance", 0L, 200L, 5).size());
        assertEquals(0, restored.getReportsAfter("rdp:other", 0L, 200L, 5).size());
    }
}
