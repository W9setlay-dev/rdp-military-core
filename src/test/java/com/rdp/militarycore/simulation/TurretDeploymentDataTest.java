package com.rdp.militarycore.simulation;

import net.minecraft.nbt.NBTTagCompound;
import org.junit.Test;
import java.util.UUID;
import static org.junit.Assert.*;

public class TurretDeploymentDataTest {
    @Test public void committedRequestSurvivesReloadAndCannotBeReusedForAnotherActor() {
        TurretDeploymentData data = new TurretDeploymentData("test");
        UUID id = UUID.randomUUID();
        NBTTagCompound request = request();
        data.prepare(id, request);
        data.commit(id);
        TurretDeploymentData reopened = new TurretDeploymentData("test");
        reopened.readFromNBT(data.writeToNBT(new NBTTagCompound()));
        reopened.prepare(id, request);
        assertTrue(reopened.find(id).getBoolean("Committed"));
        request.setUniqueId("Actor", UUID.randomUUID());
        assertThrows(IllegalArgumentException.class, () -> reopened.prepare(id, request));
        assertTrue(reopened.find(id).getBoolean("Committed"));
    }

    @Test public void invalidReloadPreservesPreparedReceipt() {
        TurretDeploymentData data = new TurretDeploymentData("test");
        UUID id = UUID.randomUUID();
        data.prepare(id, request());
        assertThrows(IllegalArgumentException.class, () -> data.readFromNBT(new NBTTagCompound()));
        assertNotNull(data.find(id));
        NBTTagCompound copy = data.find(id);
        copy.setString("Owner", "rdp:chaos_insurgency");
        assertEquals("rdp:rduc", data.find(id).getString("Owner"));
    }

    private static NBTTagCompound request() {
        NBTTagCompound row = new NBTTagCompound();
        row.setUniqueId("Actor", UUID.randomUUID());
        row.setUniqueId("HomeSite", UUID.randomUUID());
        row.setUniqueId("Marker", UUID.randomUUID());
        row.setString("Owner", "rdp:rduc");
        row.setString("Item", "hbm:turret_sentry");
        row.setInteger("InitialCount", 2);
        row.setInteger("Dimension", 0);
        row.setLong("Position", 64L);
        return row;
    }
}
