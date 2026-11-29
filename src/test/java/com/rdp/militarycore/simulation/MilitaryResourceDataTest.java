package com.rdp.militarycore.simulation;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.util.UUID;

import static org.junit.Assert.*;

public class MilitaryResourceDataTest {
    private static final String OIL = "rdp:crude_oil";

    @Rule
    public TemporaryFolder world = new TemporaryFolder();

    @Test
    public void extractsFiniteReserveWithoutDependingOnLoadedChunks() throws Exception {
        SimulationData simulation = simulation();
        UUID siteId = new UUID(0, 1);
        simulation.registerSite(site(siteId, 0, "rdp:rpuc", 0));
        MilitaryResourceData resources = new MilitaryResourceData(MilitaryResourceData.DATA_NAME);

        assertEquals(MilitaryResourceData.RegistrationResult.CREATED,
                resources.registerAccount(siteId, OIL, 5, 10, 2, 20, 0, simulation));
        assertEquals(MilitaryResourceData.RegistrationResult.REPLAYED,
                resources.registerAccount(siteId, OIL, 5, 10, 2, 20, 0, simulation));
        assertEquals(0, resources.advance(19, simulation));
        assertEquals(2, resources.advance(20, simulation));
        assertEquals(3, resources.advance(60, simulation));
        assertEquals(0, resources.advance(100, simulation));

        MilitaryResourceData.Account account = resources.getAccount(siteId, OIL);
        assertEquals(0, account.remainingReserve);
        assertEquals(5, account.balance);
        assertEquals(10, account.capacity);
    }

    @Test
    public void pausesDamagedSiteAndDoesNotBankProductionForLaterCatchUp() throws Exception {
        SimulationData simulation = simulation();
        UUID siteId = new UUID(0, 2);
        simulation.registerSite(site(siteId, 0, "rdp:rpuc", 0));
        MilitaryResourceData resources = new MilitaryResourceData(MilitaryResourceData.DATA_NAME);
        resources.registerAccount(siteId, OIL, 100, 100, 1, 20, 0, simulation);

        assertTrue(simulation.applySiteIncident(new UUID(1, 1), siteId,
                SimulationData.SiteCondition.DAMAGED, 0, 1));
        assertEquals(0, resources.advance(1, simulation));
        assertEquals(0, resources.advance(1001, simulation));

        assertTrue(simulation.applySiteIncident(new UUID(1, 2), siteId,
                SimulationData.SiteCondition.RESTORED, 0, 1002));
        assertEquals(0, resources.advance(1020, simulation));
        assertEquals(1, resources.advance(1040, simulation));
        assertEquals(1, resources.getAccount(siteId, OIL).balance);
    }

    @Test
    public void fullStoragePausesProductionUntilSpaceIsFreedWithoutBacklog() throws Exception {
        SimulationData simulation = simulation();
        UUID siteId = new UUID(0, 8);
        simulation.registerSite(site(siteId, 0, "rdp:rpuc", 0));
        MilitaryResourceData resources = new MilitaryResourceData(MilitaryResourceData.DATA_NAME);
        resources.registerAccount(siteId, OIL, 100, 2, 1, 10, 0, simulation);

        assertEquals(2, resources.advance(20, simulation));
        assertTrue(resources.getAccount(siteId, OIL).paused);
        assertTrue(resources.consume(new UUID(4, 1), siteId, OIL, 1, simulation));
        assertEquals(0, resources.advance(1000, simulation));
        assertEquals(1, resources.advance(1018, simulation));
        assertEquals(0, resources.advance(1019, simulation));
        assertEquals(2, resources.getAccount(siteId, OIL).balance);
    }

    @Test
    public void incomingTransferFillsProducerAndRestartsItsClockWhenStorageReopens() throws Exception {
        SimulationData simulation = simulation();
        UUID source = new UUID(0, 3);
        UUID destination = new UUID(0, 4);
        simulation.registerSite(site(source, 0, "rdp:rpuc", 0));
        simulation.registerSite(site(destination, 0, "rdp:rpuc", 64));
        MilitaryResourceData data = new MilitaryResourceData(MilitaryResourceData.DATA_NAME);
        data.registerAccount(source, OIL, 2, 2, 2, 1, 0, simulation);
        data.registerAccount(destination, OIL, 10, 2, 1, 20, 0, simulation);
        data.advance(17, simulation);
        data.transfer(new UUID(2, 1), source, destination, OIL, 2, simulation);
        assertTrue(data.getAccount(destination, OIL).paused);
        MilitaryResourceData reopened = new MilitaryResourceData(MilitaryResourceData.DATA_NAME);
        reopened.readFromNBT(data.writeToNBT(new NBTTagCompound()));
        reopened.consume(new UUID(3, 1), destination, OIL, 1, simulation);
        assertEquals(0, reopened.advance(1000, simulation));
        assertEquals(0, reopened.advance(1019, simulation));
        assertEquals(1, reopened.advance(1020, simulation));
        assertEquals(9, reopened.getAccount(destination, OIL).remainingReserve);
    }

    @Test
    public void transfersAndConsumptionConserveBalancesAndRejectConflictingReceipts() throws Exception {
        SimulationData simulation = simulation();
        UUID source = new UUID(0, 3);
        UUID destination = new UUID(0, 4);
        simulation.registerSite(site(source, 0, "rdp:rpuc", 0));
        simulation.registerSite(site(destination, 0, "rdp:rpuc", 64));
        MilitaryResourceData resources = new MilitaryResourceData(MilitaryResourceData.DATA_NAME);
        resources.registerAccount(source, OIL, 5, 20, 5, 10, 0, simulation);
        resources.registerAccount(destination, OIL, 0, 5, 0, 10, 0, simulation);
        assertEquals(5, resources.advance(10, simulation));

        UUID transfer = new UUID(2, 1);
        assertTrue(resources.transfer(transfer, source, destination, OIL, 3, simulation));
        assertFalse(resources.transfer(transfer, source, destination, OIL, 3, simulation));
        assertEquals(2, resources.getAccount(source, OIL).balance);
        assertEquals(3, resources.getAccount(destination, OIL).balance);

        UUID consumption = new UUID(2, 2);
        assertTrue(resources.consume(consumption, destination, OIL, 2, simulation));
        assertFalse(resources.consume(consumption, destination, OIL, 2, simulation));
        assertEquals(1, resources.getAccount(destination, OIL).balance);
        assertEquals(3, resources.getAccount(source, OIL).balance
                + resources.getAccount(destination, OIL).balance);

        try {
            resources.transfer(transfer, source, destination, OIL, 2, simulation);
            fail("A receipt cannot be replayed with different transaction contents");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("Conflicting"));
        }
    }

    @Test
    public void rejectsCrossFactionTransfersAndPersistsAccountReceipts() throws Exception {
        SimulationData simulation = simulation();
        UUID source = new UUID(0, 5);
        UUID destination = new UUID(0, 6);
        simulation.registerSite(site(source, 0, "rdp:rpuc", 0));
        simulation.registerSite(site(destination, 0, "rdp:chaos_insurgency", 64));
        MilitaryResourceData resources = new MilitaryResourceData(MilitaryResourceData.DATA_NAME);
        resources.registerAccount(source, OIL, 5, 20, 5, 10, 0, simulation);
        resources.registerAccount(destination, OIL, 0, 20, 0, 10, 0, simulation);
        resources.advance(10, simulation);

        try {
            resources.transfer(new UUID(3, 1), source, destination, OIL, 1, simulation);
            fail("A faction cannot transfer directly into another faction's account");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("same faction"));
        }

        UUID sameFactionDestination = new UUID(0, 7);
        simulation.registerSite(site(sameFactionDestination, 0, "rdp:rpuc", 128));
        resources.registerAccount(sameFactionDestination, OIL, 0, 20, 0, 10, 0, simulation);
        UUID transfer = new UUID(3, 2);
        resources.transfer(transfer, source, sameFactionDestination, OIL, 1, simulation);
        resources.consume(new UUID(3, 3), sameFactionDestination, OIL, 1, simulation);

        NBTTagCompound snapshot = resources.writeToNBT(new NBTTagCompound());
        MilitaryResourceData restored = new MilitaryResourceData(MilitaryResourceData.DATA_NAME);
        restored.readFromNBT(snapshot);
        assertTrue(restored.isReadable());
        assertEquals(3, restored.accountCount());
        assertEquals(2, restored.transactionCount());
        assertEquals(4, restored.getAccount(source, OIL).balance);
        assertEquals(0, restored.getAccount(sameFactionDestination, OIL).balance);
        assertFalse(restored.transfer(transfer, source, sameFactionDestination, OIL, 1, simulation));
    }

    @Test
    public void preservesUnreadableSavedDataRatherThanReplacingItWithEmptyAccounts() {
        NBTTagCompound unsupported = new NBTTagCompound();
        unsupported.setInteger("SchemaVersion", 99);
        MilitaryResourceData resources = new MilitaryResourceData(MilitaryResourceData.DATA_NAME);
        resources.readFromNBT(unsupported);

        assertFalse(resources.isReadable());
        assertEquals(unsupported, resources.writeToNBT(new NBTTagCompound()));
        try {
            resources.accountCount();
            fail("Unreadable resource data must block access");
        } catch (IllegalStateException expected) {
            assertTrue(expected.getMessage().contains("recovery"));
        }
    }

    private SimulationData simulation() {
        return new SimulationData(new DurableSimulationFile(world.getRoot().toPath()));
    }

    private static SimulationData.Site site(UUID id, int dimension, String owner, int x) {
        BlockPos min = new BlockPos(x, 60, 0);
        BlockPos max = new BlockPos(x + 15, 80, 15);
        return new SimulationData.Site(id, new SiteBounds(dimension, min, max),
                "rpuc_forward_base", owner, 0);
    }
}
