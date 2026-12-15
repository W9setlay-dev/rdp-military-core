package com.rdp.militarycore.integration;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import org.junit.Test;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SiteBounds;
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

    @Test
    public void militaryOwnedStructuresAcceptTurretEnrollmentButCiviliansDoNot() {
        assertTrue(HbmStructureTurrets.ownsFactionStructure(
                new SimulationData.Site(UUID.randomUUID(), bounds(), "rpuc_forward_base", "rdp:rduc", 0)));
        assertTrue(HbmStructureTurrets.ownsFactionStructure(
                new SimulationData.Site(UUID.randomUUID(), bounds(), "chaos_insurgency_factory", "rdp:chaos_insurgency", 0)));
        assertTrue(HbmStructureTurrets.ownsFactionStructure(
                new SimulationData.Site(UUID.randomUUID(), bounds(), "local_military_outpost", "rdp:local_military_group", 0)));
        assertFalse(HbmStructureTurrets.ownsFactionStructure(
                new SimulationData.Site(UUID.randomUUID(), bounds(), "civilian_shelter", "rdp:civilian_settlements", 0)));
        assertFalse(HbmStructureTurrets.ownsFactionStructure(null));
    }

    private static SiteBounds bounds() {
        return new SiteBounds(0, new BlockPos(0, 0, 0), new BlockPos(30, 30, 30));
    }
}
