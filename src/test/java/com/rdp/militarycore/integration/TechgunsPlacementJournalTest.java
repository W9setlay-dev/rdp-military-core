package com.rdp.militarycore.integration;

import com.rdp.militarycore.simulation.SiteBounds;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import org.junit.Test;
import static org.junit.Assert.*;

public class TechgunsPlacementJournalTest {
    @Test public void duplicateCallbacksReplayOneStableReceiptAfterRestart() {
        TechgunsPlacementJournal journal = new TechgunsPlacementJournal("test");
        SiteBounds bounds = new SiteBounds(0, new BlockPos(10, 60, 30), new BlockPos(20, 70, 45));
        journal.record("FactoryBig", bounds);
        journal.record("FactoryBig", bounds);
        TechgunsPlacementJournal reopened = new TechgunsPlacementJournal("test");
        reopened.readFromNBT(journal.writeToNBT(new NBTTagCompound()));
        assertEquals(1, reopened.receipts().size());
        assertEquals(TechgunsPlacementJournal.identity("FactoryBig", bounds), reopened.receipts().get(0).id);
        assertEquals(bounds.min, reopened.receipts().get(0).bounds.min);
        assertEquals(bounds.max, reopened.receipts().get(0).bounds.max);
        reopened.record("FactoryBig", bounds);
        assertEquals(1, reopened.receipts().size());
    }

    @Test public void dimensionsAndNativeTypesCannotAliasTheSameReceipt() {
        SiteBounds zero = new SiteBounds(0, BlockPos.ORIGIN, new BlockPos(3, 3, 3));
        SiteBounds other = new SiteBounds(1, BlockPos.ORIGIN, new BlockPos(3, 3, 3));
        assertNotEquals(TechgunsPlacementJournal.identity("FactoryBig", zero), TechgunsPlacementJournal.identity("FactoryBig", other));
        assertNotEquals(TechgunsPlacementJournal.identity("FactoryBig", zero), TechgunsPlacementJournal.identity("PoliceStation", zero));
    }
}
