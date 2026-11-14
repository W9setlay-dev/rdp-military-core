package com.rdp.militarycore.campaign;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import org.junit.Test;

import java.util.UUID;

import static org.junit.Assert.*;

public class OldFactoryDataTest {
    private static final String PLAN = repeat('a');
    private static final String RECEIPT = repeat('b');
    private static final String OTHER = repeat('c');
    private final BlockPos origin = new BlockPos(24, 64, 35);
    private final UUID factory = OldFactoryData.facilityId(730067L, 0, origin);
    private final UUID player = UUID.randomUUID();
    private final OldFactoryData data = new OldFactoryData(OldFactoryData.NAME);

    @Test
    public void requiresMatchingSequentialOwnerRevisionsAndKeepsTheScarReceipt() {
        assertFalse(data.accept(0, origin, factory, 2, status(factory, 2, RECEIPT)));
        assertTrue(data.accept(0, origin, factory, 1, status(factory, 1, "")));
        assertFalse(data.complete(1));
        assertTrue(data.accept(0, origin, factory, 1, status(factory, 1, OTHER)));
        assertFalse(data.accept(1, origin, factory, 2, status(factory, 2, RECEIPT)));
        assertTrue(data.accept(0, origin, factory, 2, status(factory, 2, RECEIPT)));
        assertFalse(data.accept(0, origin, factory, 2, status(factory, 2, OTHER)));
        assertTrue(data.accept(0, origin, factory, 3, status(factory, 3, OTHER)));
        assertEquals(RECEIPT, reload().receipt(2));
    }

    @Test
    public void rejectsSpoofedSurveyAndDuplicateProofs() {
        assertTrue(data.accept(0, origin, factory, 1, status(factory, 1, OTHER)));
        assertTrue(data.accept(0, origin, factory, 2, status(factory, 2, RECEIPT)));
        BlockPos survey = OldFactoryLayout.survey(origin);
        assertFalse(data.survey(player, -1, survey, RECEIPT));
        assertFalse(data.survey(player, 0, survey.east(), RECEIPT));
        assertFalse(data.survey(player, 0, survey, OTHER));
        assertTrue(data.survey(player, 0, survey, RECEIPT));
        OldFactoryData loaded = reload();
        assertEquals(OldFactoryData.SURVEY, loaded.path(player));
        assertFalse(loaded.survey(player, 0, survey, RECEIPT));
        assertFalse(loaded.isDirty());
    }

    @Test
    public void acceptsTheIndependentArchiveBeforeFactoryProvisioning() {
        FieldStationData station = new FieldStationData(FieldStationData.NAME);
        assertFalse(data.archive(player, station));
        UUID stationId = FieldStationData.facilityId(730067L, 0, origin);
        NBTTagCompound status = status(stationId, 1, RECEIPT);
        station.provision(0, origin, stationId, status);
        assertTrue(station.confirm(status));
        assertTrue(data.archive(player, station));
        OldFactoryData loaded = reload();
        assertFalse(loaded.provisioned());
        assertEquals(OldFactoryData.ARCHIVE, loaded.path(player));
        assertFalse(loaded.archive(player, station));
    }

    @Test
    public void preservesUnknownSchema() {
        NBTTagCompound future = new NBTTagCompound();
        future.setInteger("Version", 2);
        future.setString("Extra", "keep");
        data.readFromNBT(future);
        assertFalse(data.accept(0, origin, factory, 1, status(factory, 1, RECEIPT)));
        assertEquals(future, data.writeToNBT(new NBTTagCompound()));
    }

    private OldFactoryData reload() {
        OldFactoryData loaded = new OldFactoryData(OldFactoryData.NAME);
        loaded.readFromNBT(data.writeToNBT(new NBTTagCompound()));
        assertTrue(loaded.readable());
        return loaded;
    }

    private static NBTTagCompound status(UUID id, int revision, String receipt) {
        NBTTagCompound status = new NBTTagCompound();
        status.setString("status", receipt.isEmpty() ? "CHECKING" : "COMPLETE");
        status.setString("facility", id.toString());
        status.setString("id", OldFactoryData.job(id, revision).toString());
        status.setInteger("revision", revision);
        status.setString("hash", PLAN);
        status.setString("receipt", receipt);
        return status;
    }

    private static String repeat(char ch) {
        return new String(new char[64]).replace('\0', ch);
    }
}
