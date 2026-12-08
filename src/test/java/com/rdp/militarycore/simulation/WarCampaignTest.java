package com.rdp.militarycore.simulation;

import com.rdp.militarycore.faction.FactionRelation;
import net.minecraft.util.math.BlockPos;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.util.UUID;

import static org.junit.Assert.*;

public class WarCampaignTest {
    private static final String RDUC = "rdp:rduc";
    private static final String CHAOS = "rdp:chaos_insurgency";

    @Rule public TemporaryFolder world = new TemporaryFolder();

    @Test
    public void distinctHostileIncidentsAndCeasefireSurviveRestart() throws IOException {
        SimulationData data = open();
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        assertFalse(data.recordWarContact(RDUC, CHAOS, first, 100));
        data.setRelation(RDUC, CHAOS, FactionRelation.HOSTILE);
        assertTrue(data.recordWarContact(RDUC, CHAOS, first, 100));

        data = open();
        assertFalse(data.recordWarContact(CHAOS, RDUC, first, 101));
        assertTrue(data.recordWarContact(CHAOS, RDUC, second, 120));
        assertEquals(WarCampaign.Phase.WAR, data.factionWar(RDUC, CHAOS).phase);

        WarFrontRecord order = new WarFrontRecord("rduc-chaos", UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), 120, 121);
        assertTrue(data.orderWarFront(null, order));
        assertFalse(data.orderWarFront(null, order));
        assertTrue(data.changeWarPhase(RDUC, CHAOS, WarCampaign.Phase.CEASEFIRE, 130));

        data = open();
        assertEquals(order.source(), data.warFront("rduc-chaos").source());
        assertFalse(data.recordWarContact(RDUC, CHAOS, UUID.randomUUID(), 150));
        assertTrue(data.changeWarPhase(RDUC, CHAOS, WarCampaign.Phase.TRUCE, 160));
        data = open();
        assertFalse(data.recordWarContact(CHAOS, RDUC, UUID.randomUUID(), 200));
        assertTrue(data.factionWar(RDUC, CHAOS).suspendsHostilities(200));
        assertFalse(data.factionWar(RDUC, CHAOS).suspendsHostilities(160 + WarCampaign.DAY));
        assertTrue(data.recordWarContact(CHAOS, RDUC, UUID.randomUUID(), 160 + WarCampaign.DAY));
    }

    @Test
    public void anOldIncidentDoesNotStartWar() throws IOException {
        SimulationData data = open();
        data.setRelation(RDUC, CHAOS, FactionRelation.HOSTILE);
        assertTrue(data.recordWarContact(RDUC, CHAOS, UUID.randomUUID(), 10));
        assertTrue(data.recordWarContact(CHAOS, RDUC, UUID.randomUUID(), 10 + WarCampaign.DAY));
        assertEquals(WarCampaign.Phase.INCIDENT_REVIEW, open().factionWar(CHAOS, RDUC).phase);
    }

    @Test
    public void aDayWithoutCommandSitesLeadsThroughCeasefireToTruce() throws IOException {
        SimulationData data = open();
        data.setRelation(RDUC, CHAOS, FactionRelation.HOSTILE);
        assertTrue(data.recordWarContact(RDUC, CHAOS, UUID.randomUUID(), 10));
        assertTrue(data.recordWarContact(CHAOS, RDUC, UUID.randomUUID(), 20));
        assertTrue(data.updateWarCommandLoss(data.factionWar(RDUC, CHAOS), CHAOS, 50));

        data = open();
        WarCampaign war = data.factionWar(RDUC, CHAOS);
        assertEquals(50, war.commandLossSince);
        assertFalse(data.updateWarCommandLoss(war, CHAOS, 50 + WarCampaign.DAY - 1));
        assertTrue(data.updateWarCommandLoss(war, CHAOS, 50 + WarCampaign.DAY));
        assertEquals(WarCampaign.Phase.CEASEFIRE, data.factionWar(RDUC, CHAOS).phase);
        assertTrue(data.updateWarCommandLoss(data.factionWar(RDUC, CHAOS), CHAOS, 70 + WarCampaign.DAY));
        assertEquals(WarCampaign.Phase.TRUCE, open().factionWar(RDUC, CHAOS).phase);
    }

    @Test
    public void routeCoverageUsesTheSegmentAndHandlesStationaryOrigins() {
        BlockPos start = new BlockPos(0, 10, 0);
        BlockPos end = new BlockPos(10, 60, 0);
        assertEquals(9, WarDirector.routeDistanceSq(start, end, new BlockPos(5, 70, 3)), 0);
        assertEquals(25, WarDirector.routeDistanceSq(start, end, new BlockPos(13, 0, 4)), 0);
        assertEquals(25, WarDirector.routeDistanceSq(start, start, new BlockPos(3, 0, 4)), 0);
    }

    @Test
    public void replacementKeepsTheMissionAndOnlyTheCurrentOrderCanCaptureOnce() throws IOException {
        SimulationData data = open();
        UUID home = UUID.randomUUID();
        UUID target = UUID.randomUUID();
        BlockPos first = new BlockPos(0, 64, 0);
        BlockPos second = first.east(12);
        data.registerSite(new SimulationData.Site(home, new SiteBounds(0, first, first.add(4, 4, 4)),
                "rpuc_forward_base", RDUC, 2));
        data.registerSite(new SimulationData.Site(target, new SiteBounds(0, second, second.add(4, 4, 4)),
                "chaos_insurgency_factory", CHAOS, 3));
        data.setRelation(RDUC, CHAOS, FactionRelation.HOSTILE);
        assertTrue(data.recordWarContact(RDUC, CHAOS, UUID.randomUUID(), 10));
        assertTrue(data.recordWarContact(RDUC, CHAOS, UUID.randomUUID(), 20));

        WarFrontRecord firstOrder = new WarFrontRecord("front", home, target, UUID.randomUUID(), 20, 30);
        WarFrontRecord reinforced = new WarFrontRecord("front", home, target, UUID.randomUUID(), 20, 30);
        assertEquals(firstOrder.source(), reinforced.source());
        assertTrue(data.orderWarFront(null, firstOrder));
        assertTrue(data.orderWarFront(firstOrder, reinforced));
        assertFalse(data.captureWarFront(firstOrder, RDUC, CHAOS, 200));
        assertTrue(data.captureWarFront(reinforced, RDUC, CHAOS, 220));

        data = open();
        assertEquals(RDUC, data.getSite(target).owner);
        assertEquals(SimulationData.SiteCondition.CAPTURED, data.getSite(target).condition);
        assertEquals(3, data.getSite(target).stock);
        assertTrue(data.transferSite(target, RDUC, CHAOS, 230));
        assertFalse(data.captureWarFront(data.warFront("front"), RDUC, CHAOS, 240));
        assertEquals(CHAOS, data.getSite(target).owner);
    }

    private SimulationData open() {
        return new SimulationData(new DurableSimulationFile(world.getRoot().toPath()));
    }
}
