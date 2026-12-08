package com.rdp.militarycore.simulation;

import com.rdp.militarycore.ai.actor.SpawnProvenance;
import com.rdp.militarycore.faction.FactionRelation;
import net.minecraft.util.math.BlockPos;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.util.UUID;

import static org.junit.Assert.*;

public class WarSupplyRunTest {
    private static final String RDUC = "rdp:rduc";
    private static final String CHAOS = "rdp:chaos_insurgency";
    private static final String LINK = "relay-to-front";
    private static final String VERIFIED_HASH = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
    private static final BlockPos PICKUP = new BlockPos(4, 64, 4);
    private static final BlockPos DROP = new BlockPos(26, 64, 4);
    private final UUID depot = UUID.randomUUID();
    private final UUID destination = UUID.randomUUID();
    private final UUID courier = UUID.randomUUID();
    private SimulationData data;

    @Rule public TemporaryFolder world = new TemporaryFolder();

    @Before public void setUp() throws IOException {
        data = open();
        site(depot, PICKUP, 9);
        site(destination, DROP, 1);
        actor(courier);
        data.setRelation(RDUC, CHAOS, FactionRelation.HOSTILE);
        assertTrue(data.recordWarContact(RDUC, CHAOS, UUID.randomUUID(), 20));
        assertTrue(data.recordWarContact(RDUC, CHAOS, UUID.randomUUID(), 30));
    }

    @Test public void aDeliveryCreditsExactlyOnceAfterRestartAndRequiresTheEnrolledCourierAtTheDrop() throws IOException {
        UUID contact = UUID.randomUUID();
        WarSupplyRun request = new WarSupplyRun(LINK, RDUC, CHAOS, depot, destination, courier, null, null,
                PICKUP, DROP, 4, 30, 40, 140, contact);
        assertTrue(data.reserveWarSupply(request, 0));
        assertEquals(5, data.getSite(depot).stock);
        assertEquals(1, data.getSite(destination).stock);

        data = open();
        WarSupplyRun saved = data.warSupplyRun(LINK);
        assertEquals(courier, saved.courier);
        assertEquals(contact, saved.contact);
        assertTrue(data.isActorCommitted(courier));
        assertFalse(data.finishWarSupply(saved, courier, 0, PICKUP, null, 50));
        assertFalse(data.finishWarSupply(saved, UUID.randomUUID(), 0, DROP, null, 51));
        assertFalse(data.finishWarSupply(saved, courier, -1, DROP, null, 52));
        assertTrue(data.finishWarSupply(saved, courier, 0, DROP, null, 60));
        assertFalse(data.finishWarSupply(saved, courier, 0, DROP, null, 61));

        data = open();
        assertEquals(WarSupplyRun.Phase.DELIVERED, data.warSupplyRun(LINK).phase);
        assertEquals(contact, data.warSupplyRun(LINK).contact);
        assertFalse(data.isActorCommitted(courier));
        assertEquals(5, data.getSite(depot).stock);
        assertEquals(5, data.getSite(destination).stock);
    }

    @Test public void reservationsAreExclusiveForTheCourierAndReceivingSite() throws IOException {
        UUID otherCourier = UUID.randomUUID();
        UUID otherSite = UUID.randomUUID();
        BlockPos otherDrop = DROP.east(12);
        actor(otherCourier);
        site(otherSite, otherDrop, 0);
        assertTrue(data.reserveWarSupply(run(LINK, destination, courier, DROP), 0));
        assertFalse(data.reserveWarSupply(run("same-courier", otherSite, courier, otherDrop), 0));
        assertFalse(data.reserveWarSupply(run("same-recipient", destination, otherCourier, DROP), 0));
        assertEquals(5, data.getSite(depot).stock);
    }

    @Test public void ceasefireRequiresPhysicalReturnBeforeRefundingCargo() throws IOException {
        assertTrue(data.reserveWarSupply(run(LINK, destination, courier, DROP), 0));
        WarSupplyRun inTransit = data.warSupplyRun(LINK);
        assertTrue(data.changeWarPhase(RDUC, CHAOS, WarCampaign.Phase.CEASEFIRE, 50));
        assertFalse(data.finishWarSupply(inTransit, courier, 0, DROP, null, 51));
        assertTrue(data.recallWarSupply(inTransit, 52));

        data = open();
        WarSupplyRun returning = data.warSupplyRun(LINK);
        assertEquals(WarSupplyRun.Phase.RETURNING, returning.phase);
        assertFalse(data.finishWarSupply(returning, courier, 0, DROP, null, 70));
        assertEquals(5, data.getSite(depot).stock);
        assertTrue(data.finishWarSupply(returning, courier, 0, PICKUP, null, 80));
        assertEquals(9, data.getSite(depot).stock);
        assertEquals(1, data.getSite(destination).stock);
    }

    @Test public void changedOwnershipAndExpiryPreventCreditAndReleaseTheCourier() throws IOException {
        assertTrue(data.reserveWarSupply(run(LINK, destination, courier, DROP), 0));
        WarSupplyRun inTransit = data.warSupplyRun(LINK);
        assertTrue(data.transferSite(destination, RDUC, CHAOS, 50));
        assertFalse(data.finishWarSupply(inTransit, courier, 0, DROP, null, 51));
        assertTrue(data.recallWarSupply(inTransit, 52));
        WarSupplyRun returning = data.warSupplyRun(LINK);
        assertFalse(data.finishWarSupply(returning, courier, 0, PICKUP, null, returning.deadline));
        assertTrue(data.loseWarSupply(returning, returning.deadline));

        data = open();
        assertFalse(data.isActorCommitted(courier));
        assertEquals(WarSupplyRun.Phase.LOST, data.warSupplyRun(LINK).phase);
        assertEquals(5, data.getSite(depot).stock);
        assertEquals(1, data.getSite(destination).stock);
    }

    @Test public void escortedDeliveryKeepsBothReservationsThroughEmptyReturnAndRestart() throws IOException {
        UUID escort = UUID.randomUUID();
        actor(escort);
        BlockPos escortHome = PICKUP.north();
        WarSupplyRun trip = new WarSupplyRun(LINK, RDUC, CHAOS, depot, destination, courier,
                escort, escortHome, PICKUP, DROP, 4, 30, 40, 240);
        assertTrue(data.reserveWarSupply(trip, 0));

        data = open();
        WarSupplyRun outbound = data.warSupplyRun(LINK);
        assertEquals(escort, outbound.escort);
        assertEquals(escortHome, outbound.escortHome);
        assertTrue(data.isActorCommitted(escort));
        assertFalse(data.finishWarSupply(outbound, courier, 0, DROP, null, 50));
        assertFalse(data.finishWarSupply(outbound, courier, 0, DROP, PICKUP, 51));
        assertTrue(data.finishWarSupply(outbound, courier, 0, DROP, DROP.north(), 60));
        assertEquals(5, data.getSite(destination).stock);

        data = open();
        WarSupplyRun returning = data.warSupplyRun(LINK);
        assertEquals(WarSupplyRun.Phase.RETURNING_EMPTY, returning.phase);
        assertTrue(data.isActorCommitted(courier));
        assertTrue(data.isActorCommitted(escort));
        assertTrue(data.changeWarPhase(RDUC, CHAOS, WarCampaign.Phase.CEASEFIRE, 70));
        assertTrue(data.finishWarSupply(returning, courier, 0, PICKUP, escortHome, 80));
        assertFalse(data.finishWarSupply(returning, courier, 0, PICKUP, escortHome, 81));

        data = open();
        assertEquals(WarSupplyRun.Phase.DELIVERED, data.warSupplyRun(LINK).phase);
        assertFalse(data.isActorCommitted(courier));
        assertFalse(data.isActorCommitted(escort));
        assertEquals(5, data.getSite(depot).stock);
        assertEquals(5, data.getSite(destination).stock);
    }

    private SimulationData open() {
        SimulationData reopened = new SimulationData(new DurableSimulationFile(world.getRoot().toPath()));
        assertNull(reopened.getReadError());
        return reopened;
    }

    private void site(UUID id, BlockPos anchor, int stock) throws IOException {
        data.registerSite(new SimulationData.Site(id, new SiteBounds(0, anchor.add(-2, -1, -2), anchor.add(2, 2, 2)),
                "rpuc_forward_base", RDUC, stock));
    }

    private void actor(UUID actor) throws IOException {
        data.enrollActor(actor, depot, 0, "customnpcs:customnpc", RDUC, "guard",
                new SpawnProvenance(UUID.randomUUID(), UUID.randomUUID(), "noppes.npcs.entity.EntityCustomNpc",
                        VERIFIED_HASH));
    }

    private WarSupplyRun run(String id, UUID to, UUID actor, BlockPos drop) {
        return new WarSupplyRun(id, RDUC, CHAOS, depot, to, actor, PICKUP, drop, 4, 30, 40, 240);
    }
}
