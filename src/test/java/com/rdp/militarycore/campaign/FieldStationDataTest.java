package com.rdp.militarycore.campaign;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import org.junit.Test;

import java.util.UUID;

import static org.junit.Assert.*;

public class FieldStationDataTest {
    private static final String HASH = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";
    private static final String RECEIPT = HASH.replace('a', 'b');
    private final FieldStationData data = new FieldStationData(FieldStationData.NAME);
    private final BlockPos origin = new BlockPos(-257, 64, 255);
    private final UUID facility = FieldStationData.facilityId(730067L, 0, origin);

    @Test
    public void preservesSiteActorAndReceiptAcrossReloads() {
        NBTTagCompound status = accepted();
        data.provision(0, origin, facility, status);
        assertFalse(data.confirm(status));
        assertThrows(IllegalStateException.class, data::establishActor);
        status.setString("status", "COMPLETE");
        status.setString("receipt", RECEIPT);
        assertTrue(data.confirm(status));
        data.establishActor();

        FieldStationData restored = new FieldStationData(FieldStationData.NAME);
        NBTTagCompound saved = data.writeToNBT(new NBTTagCompound());
        restored.readFromNBT(saved);
        assertEquals(data.actor(), restored.actor());
        assertEquals(origin, restored.origin());
        assertEquals(facility, restored.facility());
        assertTrue(restored.actorEstablished());
        assertTrue(restored.confirm(status));
        assertFalse(restored.isDirty());
        assertEquals(saved, restored.writeToNBT(new NBTTagCompound()));
    }

    @Test
    public void refusesUnrelatedAndConflictingReceipts() {
        NBTTagCompound status = accepted();
        data.provision(0, origin, facility, status);
        status.setString("status", "COMPLETE");
        status.setString("receipt", RECEIPT);
        status.setString("hash", RECEIPT);
        assertFalse(data.confirm(status));
        status.setString("hash", HASH);
        status.setInteger("revision", 2);
        assertFalse(data.confirm(status));
        status.setInteger("revision", 1);
        assertTrue(data.confirm(status));
        status.setString("receipt", HASH);
        assertFalse(data.confirm(status));
    }

    @Test
    public void preservesUnsupportedDataWithoutAdmittingWrites() {
        NBTTagCompound future = new NBTTagCompound();
        future.setInteger("Version", 2);
        future.setString("FutureField", "keep");
        data.readFromNBT(future);
        assertFalse(data.isReadable());
        assertEquals(future, data.writeToNBT(new NBTTagCompound()));
        assertThrows(IllegalStateException.class, () -> data.provision(0, origin, facility, accepted()));
    }

    private NBTTagCompound accepted() {
        NBTTagCompound status = new NBTTagCompound();
        status.setString("status", "CHECKING");
        status.setString("facility", facility.toString());
        status.setString("id", UUID.nameUUIDFromBytes((facility + ":1")
                .getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString());
        status.setInteger("revision", 1);
        status.setString("hash", HASH);
        return status;
    }
}
