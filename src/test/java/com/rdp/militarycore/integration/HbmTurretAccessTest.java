package com.rdp.militarycore.integration;

import net.minecraft.tileentity.TileEntity;
import org.junit.Test;
import java.util.UUID;
import static org.junit.Assert.*;

public class HbmTurretAccessTest {
    @Test
    public void managedTurretDeniesControlWithoutAuthoritativeWorldAndPlayer() {
        TileEntity turret = new TileEntity() {};
        turret.getTileData().setUniqueId("RdpHbmTurretSite", UUID.randomUUID());
        assertFalse(HbmStructureTurrets.permitsControl(turret, null));
    }

    @Test
    public void ordinaryTurretRetainsNativeControlPolicy() {
        assertTrue(HbmStructureTurrets.permitsControl(new TileEntity() {}, null));
    }
}
