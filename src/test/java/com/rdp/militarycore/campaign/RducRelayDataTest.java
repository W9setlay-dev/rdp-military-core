package com.rdp.militarycore.campaign;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import org.junit.Test;

import java.util.UUID;

import static org.junit.Assert.*;

public class RducRelayDataTest {
    private static final String PLAN = new String(new char[64]).replace('\0', 'a');
    private static final String RECEIPT = PLAN.replace('a', 'b');

    @Test
    public void capturesOnlyTheLinkedRepairedFactoryAndRetainsItsOriginalReport() {
        BlockPos relayOrigin = new BlockPos(0, 4, 0);
        BlockPos factoryOrigin = new BlockPos(24, 4, 0);
        UUID relay = RducRelayData.facilityId(77, 0, relayOrigin);
        UUID factory = OldFactoryData.facilityId(77, 0, factoryOrigin);
        RducRelayData data = new RducRelayData(RducRelayData.NAME);
        OldFactoryData oldFactory = new OldFactoryData(OldFactoryData.NAME);
        assertTrue(data.accept(0, relayOrigin, relay, status(relay, 1)));
        assertFalse(data.capture(oldFactory, 15));
        for (int revision = 1; revision <= 3; revision++) {
            assertTrue(oldFactory.accept(0, factoryOrigin, factory, revision, status(factory, revision)));
        }
        assertTrue(data.capture(oldFactory, 20));
        NBTTagCompound saved = data.writeToNBT(new NBTTagCompound());
        RducRelayData restored = new RducRelayData(RducRelayData.NAME);
        restored.readFromNBT(saved);
        assertTrue(restored.hasReports());
        assertTrue(restored.capture(oldFactory, 30));
        assertFalse(restored.isDirty());
        assertEquals(20, saved.getCompoundTag("Reports").getLong("ReceivedAt"));
        assertEquals(saved, restored.writeToNBT(new NBTTagCompound()));
        NBTTagCompound wrong = status(relay, 1);
        wrong.setString("receipt", PLAN);
        assertFalse(restored.accept(0, relayOrigin, relay, wrong));
    }

    private static NBTTagCompound status(UUID facility, int revision) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("status", "COMPLETE");
        tag.setString("facility", facility.toString());
        tag.setString("id", OldFactoryData.job(facility, revision).toString());
        tag.setInteger("revision", revision);
        tag.setString("hash", PLAN);
        tag.setString("receipt", RECEIPT);
        return tag;
    }
}
