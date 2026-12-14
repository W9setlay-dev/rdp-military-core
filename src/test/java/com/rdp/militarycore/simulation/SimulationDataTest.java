package com.rdp.militarycore.simulation;

import net.minecraft.nbt.NBTTagCompound;
import com.rdp.militarycore.warfare.ConvoyActor;
import com.rdp.militarycore.ai.actor.ActorLoss;
import com.rdp.militarycore.ai.actor.RoutineSchedule;
import com.rdp.militarycore.ai.learning.FactionExperienceLedger;
import net.minecraft.util.math.BlockPos;
import com.rdp.militarycore.ai.actor.SpawnProvenance;
import com.rdp.militarycore.ai.squad.SquadRecord;
import com.rdp.militarycore.faction.FactionRelation;
import com.rdp.militarycore.faction.MissionEligibility;
import com.rdp.militarycore.faction.MissionEligibility.Conflict;
import com.rdp.militarycore.faction.MissionEligibility.Decision;
import com.rdp.militarycore.faction.MissionEligibility.Parties;
import com.rdp.militarycore.config.ConfigSnapshot;
import com.rdp.militarycore.config.V2ConfigLoader;
import com.rdp.militarycore.claims.SiteAction;
import com.rdp.militarycore.config.V3Profile;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.UUID;

import static org.junit.Assert.*;

public class SimulationDataTest {

    @Test public void convoyOriginalJournalAndMemberReservationSurviveColdOpenAndSettlement() throws Exception {
        SimulationData data = open(); UUID destination = UUID.randomUUID();
        data.registerSite(site(site, 0)); data.registerSite(new SimulationData.Site(destination, new SiteBounds(0, new BlockPos(16,60,0), new BlockPos(95,70,80)), "rpuc_forward_base", "rdp:rduc", 0));
        ConvoyActor convoy = originalConvoy(destination);
        assertFalse(data.convoyMemberReserved(convoy.command));
        data.reserveConvoyCargo(convoy); assertTrue(data.convoyMemberReserved(convoy.command));
        data = open(); OperationRecord operation = data.getOperation(SimulationData.convoyOperation(convoy.id));
        assertEquals(convoy.write(), operation.convoy.write()); assertTrue(data.convoyMemberReserved(convoy.command));
        data.reserveConvoyCargo(convoy); assertEquals(6, data.getSite(site).stock);
        assertTrue(data.settleConvoyCargo(convoy.id, destination, convoy.faction, convoy.revision(), 4, Arrays.asList(new BlockPos(20,64,20), new BlockPos(30,64,20)), false, false, 11));
        data = open(); assertEquals(convoy.write(), data.getOperation(SimulationData.convoyOperation(convoy.id)).convoy.write());
        assertTrue(data.convoyMemberReserved(convoy.command));
        assertTrue(data.settleConvoyRecovery(convoy.id, convoy.faction, convoy.revision(), Arrays.asList(new BlockPos(-2,64,-2), new BlockPos(-3,64,-2), new BlockPos(-4,64,-2), new BlockPos(-5,64,-2)), 12));
        assertFalse(data.convoyMemberReserved(convoy.command)); assertFalse(open().convoyMemberReserved(convoy.command));
        assertEquals(6, data.getSite(site).stock); assertEquals(4, data.getSite(destination).stock);
    }

    @Test public void convoyJournalCannotBeReplacedByDifferentRouteOrDecodedWithFalseIdentity() throws Exception {
        SimulationData data = open(); UUID destination = UUID.randomUUID();
        data.registerSite(site(site, 0)); data.registerSite(new SimulationData.Site(destination, new SiteBounds(0, new BlockPos(16,60,0), new BlockPos(95,70,80)), "rpuc_forward_base", "rdp:rduc", 0));
        ConvoyActor convoy = originalConvoy(destination);
        OperationRecord operation = data.reserveConvoyCargo(convoy);
        ConvoyActor rerouted = new ConvoyActor(convoy.id, convoy.origin, convoy.destination, convoy.faction, convoy.dimension, convoy.units, convoy.started, convoy.pickup, convoy.drop, convoy.members, Arrays.asList(convoy.pickup, new BlockPos(0,64,10), convoy.drop));
        assertEquals(convoy.revision(), rerouted.revision());
        assertThrows(IllegalArgumentException.class, () -> data.reserveConvoyCargo(rerouted));
        NBTTagCompound altered = operation.write(); altered.getCompoundTag("Convoy").setInteger("Units", 5);
        assertThrows(IllegalArgumentException.class, () -> OperationRecord.read(altered));
        NBTTagCompound badType = operation.write(); badType.setString("Convoy", "lost");
        assertThrows(IllegalArgumentException.class, () -> OperationRecord.read(badType));
        assertEquals(6, open().getSite(site).stock);
    }

    private ConvoyActor originalConvoy(UUID destination) {
        java.util.LinkedHashMap<UUID, ConvoyActor.Role> members = new java.util.LinkedHashMap<>();
        for (ConvoyActor.Role role : new ConvoyActor.Role[]{ConvoyActor.Role.COMMAND, ConvoyActor.Role.ESCORT, ConvoyActor.Role.LOGISTICS, ConvoyActor.Role.LOGISTICS}) members.put(UUID.randomUUID(), role);
        return new ConvoyActor(UUID.randomUUID(), site, destination, "rdp:rduc", 0, 4, 10, new BlockPos(-8,64,-8), new BlockPos(32,64,20), members, Arrays.asList(new BlockPos(-8,64,-8), new BlockPos(32,64,20)));
    }

    @Test public void compositeConvoyCargoNeedsPhysicalArrivalAndSettlesOnceAcrossRestart() throws Exception {
        SimulationData data = open(); UUID destination = UUID.randomUUID(), request = UUID.randomUUID(); String revision = String.format("%064d", 9);
        data.registerSite(site(site, 0)); data.registerSite(new SimulationData.Site(destination, new SiteBounds(0, new BlockPos(16,60,0), new BlockPos(95,70,80)), "rpuc_forward_base", "rdp:rduc", 0));
        data.reserveConvoyCargo(request, site, destination, "rdp:rduc", revision, 4, 10); assertEquals(6, data.getSite(site).stock);
        data = open(); data.reserveConvoyCargo(request, site, destination, "rdp:rduc", revision, 4, 11); assertEquals(6, data.getSite(site).stock);
        assertFalse(data.settleConvoyCargo(request, destination, "rdp:rduc", revision, 4, Arrays.asList(BlockPos.ORIGIN, BlockPos.ORIGIN), false, false, 12));
        assertEquals(0, data.getSite(destination).stock);
        assertTrue(data.settleConvoyCargo(request, destination, "rdp:rduc", revision, 4, Arrays.asList(new BlockPos(20,64,20), new BlockPos(30,64,20)), false, false, 13));
        data = open(); assertEquals(4, data.getSite(destination).stock);
        assertEquals("rdp:rduc", data.getOperation(SimulationData.convoyOperation(request)).faction);
        assertFalse(data.settleConvoyCargo(request, destination, "rdp:rduc", revision, 4, Arrays.asList(new BlockPos(20,64,20), new BlockPos(30,64,20)), false, false, 14));
        assertEquals(4, data.getSite(destination).stock);
        assertEquals(OperationRecord.Phase.RESERVED, data.getOperation(SimulationData.convoyRecoveryOperation(request)).phase);
        assertFalse(data.settleConvoyRecovery(request, "rdp:rduc", revision, Arrays.asList(new BlockPos(20,64,20), new BlockPos(30,64,20), BlockPos.ORIGIN, BlockPos.ORIGIN), 15));
        assertTrue(data.settleConvoyRecovery(request, "rdp:rduc", revision, Arrays.asList(new BlockPos(-2,64,-2), new BlockPos(-3,64,-2), new BlockPos(-4,64,-2), new BlockPos(-5,64,-2)), 16));
        data = open(); assertFalse(data.settleConvoyRecovery(request, "rdp:rduc", revision, Arrays.asList(new BlockPos(-2,64,-2), new BlockPos(-3,64,-2), new BlockPos(-4,64,-2), new BlockPos(-5,64,-2)), 17));
        assertEquals(6, data.getSite(site).stock); assertEquals(4, data.getSite(destination).stock);
    }

    @Test public void destroyedConvoyCargoDoesNotRefundAndChangedOwnerHoldsSettlement() throws Exception {
        SimulationData data = open(); UUID destination = UUID.randomUUID(), request = UUID.randomUUID(); String revision = String.format("%064d", 8);
        data.registerSite(site(site, 0)); data.registerSite(new SimulationData.Site(destination, new SiteBounds(0, new BlockPos(16,60,0), new BlockPos(95,70,80)), "rpuc_forward_base", "rdp:rduc", 0));
        data.reserveConvoyCargo(request, site, destination, "rdp:rduc", revision, 4, 10);
        data.transferSite(destination, "rdp:rduc", "rdp:chaos_insurgency", 11);
        assertEquals("rdp:rduc", data.getOperation(SimulationData.convoyRecoveryOperation(request)).faction);
        SimulationData changed = data;
        assertThrows(IllegalArgumentException.class, () -> changed.settleConvoyCargo(request, destination, "rdp:rduc", revision, 4, java.util.Collections.emptyList(), false, true, 12));
        data.transferSite(destination, "rdp:chaos_insurgency", "rdp:rduc", 13);
        assertTrue(data.settleConvoyCargo(request, destination, "rdp:rduc", revision, 4, java.util.Collections.emptyList(), false, true, 14));
        data = open(); assertEquals(6, data.getSite(site).stock); assertEquals(0, data.getSite(destination).stock);
        assertEquals(OperationRecord.Phase.FAILED, data.getOperation(SimulationData.convoyOperation(request)).phase);
    }

    @Test public void terrainReservationAndCompensationAreAtomicAndIdempotent() throws Exception {
        SimulationData data = open(); UUID request = UUID.randomUUID(); data.registerSite(site(site, 0));
        String revision = String.format("%064d", 7);
        OperationRecord operation = data.reserveTerrainWork(request, site, revision, 4, 10);
        assertEquals(6, data.getSite(site).stock);
        data = open(); data.reserveTerrainWork(request, site, revision, 4, 11); assertEquals(6, data.getSite(site).stock);
        assertTrue(data.settleTerrainWork(operation.id, false, 4, 12));
        data = open(); assertFalse(data.settleTerrainWork(operation.id, false, 4, 13)); assertEquals(10, data.getSite(site).stock);
    }

    @Test
    public void citySupplyDebitsAndCreditsOnceAcrossRestart() throws IOException {
        SimulationData data = open();
        UUID depot = UUID.randomUUID();
        UUID shelter = UUID.randomUUID();
        UUID operator = UUID.randomUUID();
        UUID receipt = UUID.randomUUID();
        data.registerSite(site(depot, 0));
        data.registerSite(new SimulationData.Site(shelter,
                new SiteBounds(0, new BlockPos(16, 60, 16), new BlockPos(31, 70, 31)),
                "rpuc_forward_base", "rdp:rpuc", 0));
        assertTrue(data.transferCitySupply(receipt, depot, shelter, operator, 4));
        SimulationData restored = open();
        assertFalse(restored.transferCitySupply(receipt, depot, shelter, operator, 4));
        assertEquals(6, restored.getSite(depot).stock);
        assertEquals(4, restored.getSite(shelter).stock);
    }
    @Rule public TemporaryFolder world = new TemporaryFolder();
    private final UUID site = new UUID(0, 1);
    private final UUID asset = new UUID(0, 2);
    private final UUID player = new UUID(0, 3);
    private final UUID contract = new UUID(0, 4);

    @Test
    public void linkedEventDispatchAndLearningSurviveRestartWithoutReplayingReceipts() throws Exception {
        SimulationData data = open();
        String faction = "rdp:rduc";
        String template = "linked-response";
        data.registerSite(new SimulationData.Site(site,
                new SiteBounds(0, new BlockPos(0, 60, 0), new BlockPos(10, 70, 10)), "rpuc_forward_base", faction, 10));
        String revision = String.format("%064d", 1);
        long now = 100;
        for (int run = 0; run < 3; run++) {
            EventExecution event = new EventExecution(new UUID(5, run), template, revision, faction, 0,
                    new BlockPos(1, 64, 1), null, 0, now, now + 200, now, "first");
            assertTrue(data.scheduleEvent(event));
            assertFalse(data.scheduleEvent(event));
            EventExecution fenced = data.reserveEventDispatch(event, 1, site, 1);
            assertNotNull(fenced);
            assertNull(data.reserveEventDispatch(event, 1, site, 1));
            data = open();
            fenced = data.getEventExecution(event.id);
            assertEquals(EventExecution.Phase.DISPATCHING, fenced.phase);
            assertSame(fenced, fenced.acceptReceipt(UUID.randomUUID()));
            EventExecution receipt = fenced.acceptReceipt(fenced.nativeId(0));
            assertTrue(data.reviseEvent(fenced, receipt));
            assertSame(receipt, receipt.acceptReceipt(fenced.nativeId(0)));
            EventExecution next = receipt.advance("second", now, "native_outcome_verified");
            assertTrue(data.reviseEvent(receipt, next));
            assertNotEquals(fenced.nativeId(0), next.nativeId(0));
            EventExecution second = data.reserveEventDispatch(next, 1, site, 1);
            assertNotNull(second);
            EventExecution verified = second.acceptReceipt(second.nativeId(0));
            assertTrue(data.reviseEvent(second, verified));
            assertTrue(data.reviseEvent(verified, verified.close(EventExecution.Phase.COMPLETED,
                    "native_outcome_verified", now)));
            assertFalse(data.reviseEvent(verified, verified.close(EventExecution.Phase.COMPLETED,
                    "native_outcome_verified", now)));
            now++;
        }
        SimulationData restored = open();
        assertEquals(3, restored.recentEventOutcomes(now).size());
        assertEquals(4, restored.getSite(site).stock);
        for (EventExecution outcome : restored.recentEventOutcomes(now)) {
            assertEquals("first", outcome.previousSteps.get(0).step);
            assertEquals("native_outcome_verified", outcome.previousSteps.get(0).outcome);
            assertEquals(1, outcome.previousSteps.get(0).nativeReceipts.size());
        }
        assertTrue(restored.activeEventExecutions().isEmpty());
        assertTrue(restored.eventExperienceWeight(faction, template, now) > FactionExperienceLedger.BASELINE);
        assertEquals(FactionExperienceLedger.BASELINE,
                restored.eventExperienceWeight("rdp:chaos_insurgency", template, now));
        assertEquals(FactionExperienceLedger.BASELINE, restored.eventExperienceWeight(faction, template, now + 240_000));
    }

    @Test
    public void containedExecutionsRetainRecoveryIdentityAndDoNotAffectCampaignLearning() throws Exception {
        SimulationData data = open();
        String faction = "rdp:rduc";
        String template = "bounded-artillery";
        UUID run = UUID.randomUUID();
        UUID zone = UUID.randomUUID();
        BlockPos origin = new BlockPos(1, 64, 1);
        SiteBounds area = new SiteBounds(0, origin.down(), origin.add(5, 4, 5));
        EventExecution.Containment scope = new EventExecution.Containment(zone, player, area, origin);
        EventExecution event = new EventExecution(run, template, String.format("%064d", 1), faction,
                origin, 100, 300, 100, "deploy", scope);
        assertTrue(data.scheduleEvent(event));
        assertNull(data.reserveContainedEventDispatch(event, 1).supplySite);
        data = open();
        EventExecution fenced = data.getEventExecution(event.id);
        assertEquals(EventExecution.Phase.DISPATCHING, fenced.phase);
        assertEquals(run, fenced.source);
        assertEquals(zone, fenced.containment.zone);
        assertEquals(player, fenced.containment.operator);
        assertEquals(origin, fenced.containment.origin);
        assertEquals(area.max, fenced.containment.bounds.max);
        assertEquals(0, fenced.stockCost);
        EventExecution observed = fenced.acceptReceipt(fenced.nativeId(0));
        assertTrue(data.reviseEvent(fenced, observed));
        assertTrue(data.reviseEvent(observed, observed.close(EventExecution.Phase.COMPLETED, "native_outcome_verified", 105)));
        data = open();
        assertEquals(EventExecution.Phase.COMPLETED, data.getEventExecution(event.id).phase);
        assertTrue(data.recentEventOutcomes(106).isEmpty());
        assertEquals(FactionExperienceLedger.BASELINE, data.eventExperienceWeight(faction, template, 106));
    }

    @Test
    public void physicalAssignmentExcludesCompetingEventAfterReopen() throws Exception {
        SimulationData data = open();
        data.registerSite(site(site, 0));
        String faction = data.getSite(site).owner;
        String revision = String.format("%064d", 1);
        EventExecution first = new EventExecution(contract, "first-patrol", revision, faction, 0,
                new BlockPos(1, 64, 1), null, 0, 2, 500, 2, "patrol", site, player);
        EventExecution second = new EventExecution(asset, "second-patrol", revision, faction, 0,
                null, null, 0, 3, 500, 3, "patrol");
        String vehicle = "entity/" + asset;
        assertTrue(data.scheduleEvent(first, 100));
        assertTrue(data.scheduleEvent(second));
        assertNotNull(data.reserveEventDispatch(first, 1, site, 1, vehicle));
        assertNull(data.reserveEventDispatch(second, 1, site, 1, vehicle));

        data = open();
        first = data.getEventExecution(first.id);
        second = data.getEventExecution(second.id);
        assertEquals(site, first.originSite);
        assertEquals(player, first.contactEntity);
        assertEquals(vehicle, first.assignedLauncher);
        assertNull(data.reserveEventDispatch(second, 1, site, 1, vehicle));
        assertTrue(data.cancelUndispatchedEvent(first, 8));
        assertNotNull(data.reserveEventDispatch(second, 1, site, 1, vehicle));

        EventExecution duplicate = new EventExecution(player, "first-patrol", revision, faction, 0,
                new BlockPos(1, 64, 1), null, 0, 9, 500, 9, "patrol", site, player);
        assertFalse(data.scheduleEvent(duplicate, 100));
    }

    @Test
    public void siteRosterEnrollsTheFirstMemberInOneAcknowledgedSnapshot() throws Exception {
        SimulationData data = open();
        data.registerSite(site(site, 0));
        data.enrollActor(player, site, 0, "techguns:armysoldier", data.getSite(site).owner, "guard",
                provenance(UUID.randomUUID(), "techguns.entities.npcs.ArmySoldier"));
        UUID squad = UUID.randomUUID();
        java.util.Queue<Runnable> writer = new java.util.ArrayDeque<>();
        java.util.Queue<Runnable> server = new java.util.ArrayDeque<>();
        java.util.concurrent.CompletableFuture<Boolean> joined = data.submit(
                () -> data.enrollSiteSquadMember(squad, site, player), writer::add, server::add);
        assertNull(data.getSquad(squad));
        writer.remove().run();
        assertEquals(squad, open().getActorSquad(player).id);
        server.remove().run();
        assertTrue(joined.get());
        assertFalse(data.enrollSiteSquadMember(squad, site, player));
        assertTrue(data.setSquadMember(squad, player, false));
        SimulationData restored = open();
        assertFalse(restored.enrollSiteSquadMember(squad, site, player));
        assertNull(restored.getActorSquad(player));
    }

    @Test
    public void transportKeepsItsManifestAndSquadLeaseAcrossRestart() throws Exception {
        SimulationData data = open();
        data.registerSite(site(site, 0));
        String faction = data.getSite(site).owner;
        UUID squad = UUID.randomUUID();
        UUID pilot = UUID.randomUUID();
        UUID waiting = UUID.randomUUID();
        data.createSquad(squad, site);
        for (UUID passenger : Arrays.asList(player, waiting)) {
            data.enrollActor(passenger, site, 0, "techguns:armysoldier", faction, "guard",
                    provenance(UUID.randomUUID(), "techguns.entities.npcs.ArmySoldier"));
            data.setSquadMember(squad, passenger, true);
        }
        EventExecution first = new EventExecution(contract, "transport", String.format("%064d", 1), faction,
                0, null, null, 0, 2, 500, 2, "ground");
        EventExecution second = new EventExecution(asset, "other-transport", first.revision, faction,
                0, null, null, 0, 2, 500, 2, "ground");
        TransportAssignment manifest = new TransportAssignment(squad, pilot,
                java.util.Collections.singletonMap(2, player), java.util.Collections.singleton(waiting));
        assertTrue(data.scheduleEvent(first));
        assertTrue(data.scheduleEvent(second));
        assertNotNull(data.reserveEventDispatch(first, 1, site, 1, "entity/" + asset, manifest));

        data = open();
        first = data.getEventExecution(first.id);
        second = data.getEventExecution(second.id);
        assertEquals(player, first.transport.seats.get(2));
        assertEquals(java.util.Collections.singleton(waiting), first.transport.waiting);
        assertTrue(data.isActorCommitted(player));
        assertFalse(data.isActorCommitted(waiting));
        assertNull(data.reserveEventDispatch(second, 1, site, 1, "entity/" + UUID.randomUUID(), manifest));
        EventExecution receipt = first.acceptReceipt(first.nativeId(0));
        assertTrue(data.reviseEvent(first, receipt));
        assertTrue(data.reviseEvent(receipt, receipt.advance("next", 16, "native_outcome_verified")));

        data = open();
        assertFalse(data.groundTransportReserved(squad));
        assertEquals(player, data.getEventExecution(first.id).previousSteps.get(0).transport.seats.get(2));
        assertNotNull(data.reserveEventDispatch(data.getEventExecution(second.id), 1, site, 1,
                "entity/" + asset, manifest));
    }

    @Test
    public void releasesStockOnceWhenDispatchWasProvenSkipped() throws Exception {
        SimulationData data = open();
        data.registerSite(site(site, 0));
        EventExecution event = new EventExecution(contract, "fenced-test", String.format("%064d", 1),
                data.getSite(site).owner, 0, null, null, 0, 2, 500, 2, "first");
        assertTrue(data.scheduleEvent(event));
        int before = data.getSite(site).stock;
        EventExecution reserved = data.reserveEventDispatch(event, 1, site, 3);
        assertNotNull(reserved);
        assertEquals(before - 3, data.getSite(site).stock);
        assertTrue(data.cancelUndispatchedEvent(reserved, 4));
        assertFalse(data.cancelUndispatchedEvent(reserved, 4));
        SimulationData restored = open();
        assertEquals(before, restored.getSite(site).stock);
        assertEquals(EventExecution.Phase.CANCELLED, restored.getEventExecution(event.id).phase);
        assertFalse(restored.scheduleEvent(event));
    }

    @Test
    public void nativeRecallRequestSurvivesRestartAndKeepsTheDispatchReservation() throws Exception {
        SimulationData data = open();
        data.registerSite(site(site, 0));
        EventExecution event = new EventExecution(contract, "survey", String.format("%064d", 1),
                data.getSite(site).owner, 0, null, null, 0, 2, 500, 2, "survey");
        assertTrue(data.scheduleEvent(event));
        assertFalse(event.recallRequested());
        String launcher = "tile/0/12";
        EventExecution fenced = data.reserveEventDispatch(event, 1, site, 3, launcher);
        assertNotNull(fenced);
        assertTrue(data.reviseEvent(fenced, fenced.requestRecall()));

        SimulationData restored = open();
        EventExecution recalled = restored.getEventExecution(event.id);
        assertTrue(recalled.recallRequested());
        assertSame(recalled, recalled.requestRecall());
        assertTrue(restored.eventLauncherReserved(launcher));
        assertEquals(fenced.nativeId(0), recalled.nativeId(0));
        assertTrue(restored.reviseEvent(recalled, recalled.close(EventExecution.Phase.CANCELLED, "native_recon_returned", 60)));

        restored = open();
        assertFalse(restored.getEventExecution(event.id).recallRequested());
        assertFalse(restored.eventLauncherReserved(launcher));
    }

    @Test
    public void unavailableLauncherRefundsOnceAndPersistsItsFallback() throws Exception {
        SimulationData data = open();
        data.registerSite(site(site, 0));
        EventExecution event = new EventExecution(contract, "fallback-test", String.format("%064d", 1),
                data.getSite(site).owner, 0, null, null, 0, 2, 500, 2, "launcher");
        assertTrue(data.scheduleEvent(event));
        int before = data.getSite(site).stock;
        EventExecution reserved = data.reserveEventDispatch(event, 1, site, 3);
        assertNotNull(reserved);
        assertTrue(data.declineEventDispatch(reserved, "observe", 15, "recon_launch_obstructed"));
        assertFalse(data.declineEventDispatch(reserved, "observe", 15, "recon_launch_obstructed"));
        SimulationData restored = open();
        assertTrue(restored.hasEventExecutionFrom(contract));
        assertEquals(before, restored.getSite(site).stock);
        EventExecution queued = restored.getEventExecution(event.id);
        assertEquals(EventExecution.Phase.QUEUED, queued.phase);
        assertEquals("observe", queued.step);
        assertEquals(15, queued.dueAt);
        assertEquals("recon_launch_obstructed", queued.previousSteps.get(0).outcome);
        assertEquals(1, restored.activeEventExecutions().size());
    }

    @Test
    public void readinessReportsLegacyResourceLabelsWithoutQueryingTheLedger() throws Exception {
        SimulationData data = open();
        SimulationData.Site factory = site(site, 0);
        data.registerSite(factory);
        ConfigSnapshot config = new V2ConfigLoader(world.newFolder("readiness-config").toPath()).reload();
        ConfigSnapshot.Facility facility = config.facilities.get("rpuc_airfield");

        assertTrue(SiteReadiness.inspect(data, factory, facility, 0, id -> false, id -> false,
                id -> "UNKNOWN", resource -> {
                    fail("A legacy label has no strategic ledger identity");
                    return null;
                }).contains("Strategic stock fuel UNKNOWN no ledger ID configured"));
    }

    @Test
    public void reconcilesAuthoredClaimsWithoutResettingAuthorityOrOperatorZones() throws Exception {
        SimulationData data = open();
        SimulationData.Site existing = site(site, 5);
        BlockPos marker = existing.bounds.min;
        data.registerSite(existing);
        UUID operatorZone = data.registerZone(site, SimulationData.ZoneKind.COMMAND,
                new SiteBounds(existing.bounds.dimension, marker, marker));
        data.transferSite(site, "rdp:rpuc", "rdp:civilian_settlements", 1);

        String template = "rdp.site.old_factory";
        assertEquals(SimulationData.Registration.REPLAYED,
                data.registerAuthoredSite(existing, template, SimulationData.ZoneKind.STAFF, marker));
        assertEquals(operatorZone, data.findZone(site, marker).id);
        assertEquals("rdp:civilian_settlements", data.getSite(site).owner);
        data.applySiteIncident(contract, site, SimulationData.SiteCondition.DAMAGED, 1, 2);

        SimulationData.Site other = site(asset, 4);
        SiteBounds shifted = new SiteBounds(1, other.bounds.min, other.bounds.max);
        SimulationData.Site candidate = new SimulationData.Site(asset, shifted, other.archetype, other.owner, 4);
        assertEquals(SimulationData.Registration.CREATED,
                data.registerAuthoredSite(candidate, template, SimulationData.ZoneKind.STAFF, marker));
        assertEquals(SimulationData.Registration.REPLAYED,
                data.registerAuthoredSite(candidate, template, SimulationData.ZoneKind.STAFF, marker));
        assertEquals(SimulationData.Registration.CONFLICT,
                data.registerAuthoredSite(candidate, "rdp.site.nearby_farmstead", SimulationData.ZoneKind.PUBLIC, marker));

        SimulationData reopened = open();
        assertEquals(operatorZone, reopened.findZone(site, marker).id);
        assertEquals(template, reopened.getSite(site).authoredTemplate);
        assertEquals(existing.stock - 1, reopened.getSite(site).stock);
        assertEquals(SimulationData.SiteCondition.DAMAGED, reopened.getSite(site).condition);
        assertEquals(SimulationData.ZoneKind.STAFF, reopened.findZone(asset, marker).kind);
        assertEquals(1, reopened.getZones(asset).size());
    }

    @Test
    public void settlesStockBackedRepairOnceAndKeepsTheOtherSiteIndependent() throws Exception {
        SimulationData data = open();
        SimulationData.Site factory = site(site, 0);
        data.registerAuthoredSite(new SimulationData.Site(site, factory.bounds, factory.archetype, factory.owner, 0),
                "rdp.site.old_factory", SimulationData.ZoneKind.STAFF, factory.bounds.min);
        data.registerSite(site(asset, 1));
        data.applySiteIncident(contract, site, SimulationData.SiteCondition.DAMAGED, 0, 1);
        try {
            data.reserveFactoryRepair(site, player);
            fail("Repair requires stock");
        } catch (IllegalArgumentException expected) {
            assertNull(data.getSiteRepair(site));
        }
        UUID delivery = new UUID(0, 18);
        assertTrue(data.recordSiteSupply(delivery, site, player, 2));
        assertFalse(open().recordSiteSupply(delivery, site, player, 2));
        data = open();
        assertEquals(SiteRepair.Status.RESERVED, data.reserveFactoryRepair(site, player));
        assertEquals(SiteRepair.Status.RESERVED, data.reserveFactoryRepair(site, player));
        try {
            data.reserveFactoryRepair(site, asset);
            fail("A competing operator must not acquire the same reservation");
        } catch (IllegalArgumentException expected) {
            assertEquals("REPAIR_LEASE_HELD", expected.getMessage());
        }
        assertEquals(1, data.getSite(site).stock);
        assertEquals(SimulationData.SiteCondition.DAMAGED, data.getSite(site).condition);
        UUID released = data.getSiteRepair(site).operation;
        assertEquals(OperationRecord.Phase.RESERVED, open().getOperation(released).phase);
        assertTrue(data.releasePreparedSiteRepair(site));
        assertEquals(OperationRecord.Phase.CANCELLED, open().getOperation(released).phase);
        assertFalse(data.releasePreparedSiteRepair(site));
        assertEquals(2, open().getSite(site).stock);
        assertEquals(SiteRepair.Status.RESERVED, data.reserveFactoryRepair(site, player));

        String receipt = String.format("%064d", 7);
        data = open();
        UUID operation = data.getSiteRepair(site).operation;
        assertNotEquals(released, operation);
        assertEquals(released, data.getOperation(operation).sourceId);
        assertEquals(SiteRepair.Phase.PREPARED, data.getSiteRepair(site).phase);
        assertTrue(data.markFactoryRepairSubmitted(site, 2));
        data = open();
        assertEquals(SiteRepair.Phase.SUBMITTED, data.getSiteRepair(site).phase);
        assertEquals(OperationRecord.Phase.MATERIALIZING, data.getOperation(operation).phase);
        assertFalse(data.markFactoryRepairSubmitted(site, 3));
        assertFalse(data.releasePreparedSiteRepair(site));
        assertTrue(data.observeSiteRepair(site, receipt));
        data = open();
        assertEquals(SiteRepair.Phase.OBSERVED, data.getSiteRepair(site).phase);
        assertEquals(OperationRecord.Phase.ACTIVE, data.getOperation(operation).phase);
        assertFalse(data.observeSiteRepair(site, receipt));
        assertTrue(data.settleObservedSiteRepair(site, 4));
        assertFalse(open().settleObservedSiteRepair(site, 5));
        SimulationData reopened = open();
        assertEquals(OperationRecord.Phase.COMPLETED, reopened.getOperation(operation).phase);
        assertEquals(receipt, reopened.getSiteRepair(site).receipt);
        assertEquals(1, reopened.getSite(site).stock);
        assertEquals(SimulationData.SiteCondition.RESTORED, reopened.getSite(site).condition);
        assertEquals(10, reopened.getSite(asset).stock);
        assertEquals(SimulationData.SiteCondition.PLACED, reopened.getSite(asset).condition);

        assertTrue(reopened.serviceAvailable(site));
        assertFalse(reopened.recordLostSiteRepair(site, "different receipt"));
        assertTrue(reopened.recordLostSiteRepair(site, receipt));
        reopened = open();
        assertFalse(reopened.serviceAvailable(site));
        assertFalse(reopened.recordLostSiteRepair(site, receipt));
        assertEquals(1, reopened.getSite(site).stock);
        assertEquals(receipt, reopened.getSiteRepair(site).receipt);
        assertEquals(SiteRepair.Status.COMMITTED, reopened.getSiteRepair(site).status);
    }

    @Test
    public void repairReservationPublishesTheOperationLeaseAndDebitTogether() throws Exception {
        SimulationData data = open();
        SimulationData.Site factory = site(site, 0);
        data.registerAuthoredSite(factory, "rdp.site.old_factory", SimulationData.ZoneKind.STAFF, factory.bounds.min);
        data.applySiteIncident(contract, site, SimulationData.SiteCondition.DAMAGED, 0, 1);
        java.util.Queue<Runnable> writer = new java.util.ArrayDeque<>();
        java.util.Queue<Runnable> server = new java.util.ArrayDeque<>();
        java.util.concurrent.CompletableFuture<SiteRepair.Status> reservation = data.submit(
                () -> data.reserveFactoryRepair(site, player, 2), writer::add, server::add);
        assertTrue(data.submit(() -> data.reserveFactoryRepair(site, asset, 2),
                writer::add, server::add).isCompletedExceptionally());
        assertNull(open().getSiteRepair(site));
        writer.remove().run();

        SimulationData recovered = open();
        UUID operation = recovered.getSiteRepair(site).operation;
        assertEquals(OperationRecord.Phase.RESERVED, recovered.getOperation(operation).phase);
        assertEquals(factory.stock - 1, recovered.getSite(site).stock);
        assertNull(data.getSiteRepair(site));
        assertTrue(data.getOperations().isEmpty());
        assertEquals(factory.stock, data.getSite(site).stock);
        assertFalse(reservation.isDone());

        server.remove().run();
        assertEquals(SiteRepair.Status.RESERVED, reservation.get());
        assertEquals(operation, data.getSiteRepair(site).operation);
        assertFalse(data.advanceOperation(operation, OperationRecord.Phase.RESERVED,
                OperationRecord.Phase.CANCELLED, 3, "external_cancel"));
        assertTrue(data.releasePreparedSiteRepair(site, 4));
        assertEquals(factory.stock, open().getSite(site).stock);
    }

    @Test
    public void serviceReopenSettlesTimelyRepairAndExpiresUnlinkedRequest() throws Exception {
        SimulationData data = open();
        SimulationData.Site factory = site(site, 0);
        data.registerAuthoredSite(factory, "rdp.site.old_factory", SimulationData.ZoneKind.STAFF, factory.bounds.min);
        data.applySiteIncident(contract, site, SimulationData.SiteCondition.DAMAGED, 0, 1);
        String revision = String.format("%064d", 7);
        OperationRecord recovery = data.requestService(new UUID(0, 38), site,
                ServiceRequest.Type.RECOVERY, "restore_factory", revision, 2);
        OperationRecord supplies = data.requestService(new UUID(0, 39), site,
                ServiceRequest.Type.SUPPLIES, "replenish_factory", revision, 2);
        assertEquals(SiteRepair.Status.RESERVED, data.reserveFactoryRepair(site, player, 3));
        UUID repair = data.getSiteRepair(site).operation;
        assertTrue(data.linkService(recovery.id, repair, 4));
        assertTrue(data.markFactoryRepairSubmitted(site, 5));
        assertTrue(data.observeSiteRepair(site, revision));
        assertTrue(data.settleObservedSiteRepair(site, 6));

        SimulationData reopened = open();
        assertEquals(2, reopened.reconcileServices(recovery.deadline + 1));
        assertEquals(OperationRecord.Phase.COMPLETED, reopened.requireService(recovery.id).phase);
        assertEquals(OperationRecord.Phase.EXPIRED, reopened.requireService(supplies.id).phase);
        assertEquals(factory.stock - 1, reopened.getSite(site).stock);
        assertEquals(0, open().reconcileServices(recovery.deadline + 2));
    }

    @Test
    public void oldSubmittedRepairSettlesWithoutInventingAnOperationOrSpendingTwice() throws Exception {
        SimulationData data = open();
        SimulationData.Site factory = site(site, 0);
        data.registerAuthoredSite(factory, "rdp.site.old_factory", SimulationData.ZoneKind.STAFF, factory.bounds.min);
        data.applySiteIncident(contract, site, SimulationData.SiteCondition.DAMAGED, 0, 1);
        data.reserveFactoryRepair(site, player, 2);
        data.markFactoryRepairSubmitted(site, 3);

        NBTTagCompound snapshot = file().read();
        snapshot.getTagList("Operations", 10).removeTag(0);
        file().replace(snapshot);
        assertNotNull(open().getReadError());
        assertEquals(snapshot, file().read());

        NBTTagCompound oldRow = snapshot.getTagList("SiteRepairs", 10).getCompoundTagAt(0);
        oldRow.removeTag("OperationMost");
        oldRow.removeTag("OperationLeast");
        file().replace(snapshot);
        data = open();
        assertNull(data.getReadError());
        assertFalse(data.markFactoryRepairSubmitted(site, 4));
        assertTrue(data.observeSiteRepair(site, String.format("%064d", 8), 5));
        assertTrue(data.settleObservedSiteRepair(site, 6));
        data = open();
        assertTrue(data.serviceAvailable(site));
        assertEquals(factory.stock - 1, data.getSite(site).stock);
        assertTrue(data.getOperations().isEmpty());
    }

    @Test
    public void acknowledgedDispatchCanRefundKnownSkipOnceInItsOwningServer() throws Exception {
        SimulationData data = open();
        SimulationData.Site factory = site(site, 0);
        data.registerAuthoredSite(factory, "rdp.site.old_factory", SimulationData.ZoneKind.STAFF, factory.bounds.min);
        data.applySiteIncident(contract, site, SimulationData.SiteCondition.DAMAGED, 0, 1);
        data.reserveFactoryRepair(site, player, 2);

        UUID operation = data.getSiteRepair(site).operation;
        java.util.Queue<Runnable> writer = new java.util.ArrayDeque<>();
        java.util.Queue<Runnable> server = new java.util.ArrayDeque<>();
        java.util.concurrent.CompletableFuture<SimulationData.RepairDispatch> fence = data.submit(
                () -> data.fenceSiteRepairDispatch(site, 3), writer::add, server::add);
        writer.remove().run();
        assertEquals(SiteRepair.Phase.SUBMITTED, open().getSiteRepair(site).phase);
        assertEquals(SiteRepair.Phase.PREPARED, data.getSiteRepair(site).phase);
        assertFalse(fence.isDone());

        server.remove().run();
        SimulationData.RepairDispatch dispatch = fence.get();
        assertNotNull(dispatch);
        assertFalse(open().releaseUndispatchedSiteRepair(dispatch, 4));
        assertTrue(data.releaseUndispatchedSiteRepair(dispatch, 4));
        assertFalse(data.releaseUndispatchedSiteRepair(dispatch, 4));

        SimulationData reopened = open();
        assertEquals(factory.stock, reopened.getSite(site).stock);
        assertEquals(SiteRepair.Status.RELEASED, reopened.getSiteRepair(site).status);
        assertEquals(OperationRecord.Phase.CANCELLED, reopened.getOperation(operation).phase);
        assertEquals("dispatch_skipped", reopened.getOperation(operation).reason);
        assertEquals(SiteRepair.Status.RESERVED, data.reserveFactoryRepair(site, player, 5));
        assertNotEquals(operation, data.getSiteRepair(site).operation);
        assertNotNull(data.fenceSiteRepairDispatch(site, 6));
        assertFalse(data.releaseUndispatchedSiteRepair(dispatch, 7));
        assertEquals(factory.stock - 1, open().getSite(site).stock);
    }

    @Test
    public void stationWindowMaintenanceUsesTheRegisteredCellAndOneDurableDebit() throws Exception {
        SimulationData data = open();
        SimulationData.Site station = site(site, 0);
        BlockPos window = station.bounds.min.add(2, 2, 2);
        assertEquals(SimulationData.Registration.CREATED, data.registerStationMaintenance(station, window));
        assertEquals(SimulationData.Registration.CONFLICT,
                data.registerStationMaintenance(station, window.up()));
        data.applySiteIncident(contract, site, SimulationData.SiteCondition.DAMAGED, 0, 1);
        try {
            data.reserveFactoryRepair(site, player);
            fail("The factory template must not reserve the station's stock");
        } catch (IllegalArgumentException expected) {
            assertEquals(station.stock, data.getSite(site).stock);
        }
        assertEquals(SiteRepair.Status.RESERVED, data.reserveStationRepair(site, player, 2));
        assertEquals(SiteRepair.Status.RESERVED, data.reserveStationRepair(site, player, 3));
        try {
            data.reserveStationRepair(site, asset, 3);
            fail("A second operator must not take a funded station lease");
        } catch (IllegalArgumentException expected) {
            assertEquals("REPAIR_LEASE_HELD", expected.getMessage());
        }

        UUID operation = data.getSiteRepair(site).operation;
        assertFalse(data.advanceOperation(operation, OperationRecord.Phase.RESERVED,
                OperationRecord.Phase.CANCELLED, 3, "external_cancel"));
        assertNotNull(data.fenceSiteRepairDispatch(site, 4));

        SimulationData reopened = open();
        assertEquals(window, reopened.getSite(site).repairCell);
        assertEquals(station.stock - 1, reopened.getSite(site).stock);
        assertEquals("station_window_repair", reopened.getOperation(operation).template);
        assertNull(reopened.fenceSiteRepairDispatch(site, 5));
        String receipt = String.format("%064d", 10);
        assertTrue(reopened.observeSiteRepair(site, receipt, 6));
        assertTrue(reopened.settleObservedSiteRepair(site, 7));
        assertFalse(reopened.settleObservedSiteRepair(site, 8));
        assertEquals(OperationRecord.Phase.COMPLETED, reopened.getOperation(operation).phase);
        assertTrue(reopened.serviceAvailable(site));
        assertTrue(reopened.recordLostSiteRepair(site, receipt));

        reopened = open();
        assertFalse(reopened.serviceAvailable(site));
        assertEquals(station.stock - 1, reopened.getSite(site).stock);
        assertEquals(receipt, reopened.getSiteRepair(site).receipt);
        assertFalse(reopened.recordLostSiteRepair(site, receipt));

        NBTTagCompound corrupted = file().read();
        corrupted.getTagList("Sites", 10).getCompoundTagAt(0).setLong("RepairCell", window.up().toLong());
        file().replace(corrupted);
        assertNotNull(open().getReadError());
    }

    @Test
    public void missingNativeRepairAfterDispatchFenceKeepsStockOnHold() throws Exception {
        SimulationData data = open();
        SimulationData.Site factory = site(site, 0);
        data.registerAuthoredSite(factory, "rdp.site.old_factory", SimulationData.ZoneKind.STAFF, factory.bounds.min);
        data.applySiteIncident(contract, site, SimulationData.SiteCondition.DAMAGED, 0, 1);
        data.reserveFactoryRepair(site, player);
        assertTrue(data.markFactoryRepairSubmitted(site, 2));

        data = open();
        assertFalse(data.settleObservedSiteRepair(site, 3));
        assertTrue(data.reviewSiteRepair(site, "NATIVE_JOB_UNKNOWN"));
        data = open();
        assertEquals(SiteRepair.Phase.RECONCILE_NEEDED, data.getSiteRepair(site).phase);
        assertEquals("NATIVE_JOB_UNKNOWN", data.getSiteRepair(site).reason);
        assertEquals(OperationRecord.Phase.FAILED, data.getOperation(data.getSiteRepair(site).operation).phase);
        assertFalse(data.markFactoryRepairSubmitted(site, 4));
        assertFalse(data.releasePreparedSiteRepair(site));
        assertEquals(factory.stock - 1, data.getSite(site).stock);
        assertEquals(SimulationData.SiteCondition.DAMAGED, data.getSite(site).condition);
    }

    @Test
    public void abandoningWorkOrderRevokesItsPreparedRepairAndReleasesStock() throws Exception {
        ConfigSnapshot config = new V2ConfigLoader(world.newFolder("repair-abort").toPath()).reload();
        SimulationData data = open();
        SimulationData.Site factory = site(site, 0);
        data.registerAuthoredSite(factory, "rdp.site.old_factory", SimulationData.ZoneKind.STAFF, factory.bounds.min);
        data.applySiteIncident(contract, site, SimulationData.SiteCondition.DAMAGED, 0, 1);
        data.completeContract(UUID.randomUUID(), player, site, factory.owner, 0, 15, 0, 0);
        MissionContract mission = data.acceptMission(player, site, config, "rpuc_facility_repair", 2);
        data.progressMission(player, site, 3, MissionContract.Phase.INSPECTED);
        data.reserveMissionRepair(site, player, mission.id, 4);
        data.progressMission(player, site, 5, MissionContract.Phase.ABANDONED);

        data = open();
        assertEquals(mission.id, data.getSiteRepair(site).mission);
        assertEquals(SiteRepair.Status.INTERRUPTED, data.getSiteRepair(site).status);
        assertFalse(data.markFactoryRepairSubmitted(site, 6));
        assertTrue(data.releasePreparedSiteRepair(site));
        assertEquals(factory.stock, open().getSite(site).stock);
        assertEquals(0, open().getStanding(player, factory.owner).credits);
    }

    @Test
    public void legacyPendingRepairOpensWithNoNewDispatchAuthority() throws Exception {
        net.minecraft.nbt.NBTTagCompound legacy = new SiteRepair(null, player, null, "rdp:rpuc").write();
        legacy.removeTag("Phase");
        SiteRepair migrated = SiteRepair.read(legacy);
        assertEquals(SiteRepair.Status.RESERVED, migrated.status);
        assertEquals(SiteRepair.Phase.SUBMITTED, migrated.phase);
        assertNull(migrated.mission);
    }

    @Test
    public void interruptedFactoryRepairCannotRestoreASiteAfterTransfer() throws Exception {
        SimulationData data = open();
        SimulationData.Site factory = site(site, 0);
        data.registerAuthoredSite(factory, "rdp.site.old_factory", SimulationData.ZoneKind.STAFF, factory.bounds.min);
        data.applySiteIncident(contract, site, SimulationData.SiteCondition.DAMAGED, 0, 1);
        data.reserveFactoryRepair(site, player);
        assertTrue(data.markFactoryRepairSubmitted(site, 2));
        data.transferSite(site, factory.owner, "rdp:civilian_settlements", 2);
        data.transferSite(site, "rdp:civilian_settlements", factory.owner, 3);

        SimulationData reopened = open();
        assertEquals(SiteRepair.Status.INTERRUPTED, reopened.getSiteRepair(site).status);
        assertTrue(reopened.observeSiteRepair(site, String.format("%064d", 7)));
        assertTrue(open().settleObservedSiteRepair(site, 4));
        assertEquals(SimulationData.SiteCondition.DAMAGED, open().getSite(site).condition);
    }

    @Test
    public void publishesGrantsOnlyAfterTheWriterAcknowledgesAndRevokesOnTransfer() throws Exception {
        SimulationData data = open();
        data.registerSite(site(site, 0));
        java.util.Queue<Runnable> writer = new java.util.ArrayDeque<>();
        java.util.Queue<Runnable> server = new java.util.ArrayDeque<>();
        java.util.concurrent.CompletableFuture<Boolean> granted = data.submit(
                () -> data.setSiteGrant(site, player, SiteAction.BREAK_BLOCK, true), writer::add, server::add);
        assertFalse(data.hasSiteGrant(site, player, SiteAction.BREAK_BLOCK));
        assertTrue(data.submit(() -> true, writer::add, server::add).isCompletedExceptionally());
        writer.remove().run();
        assertFalse(granted.isDone());
        server.remove().run();
        assertTrue(granted.get());
        assertFalse(data.hasSiteGrant(site, player, SiteAction.PLACE_BLOCK));
        SimulationData reopened = open();
        assertTrue(reopened.hasSiteGrant(site, player, SiteAction.BREAK_BLOCK));
        assertTrue(reopened.transferSite(site, "rdp:rpuc", "rdp:civilian_settlements", 1));
        assertTrue(reopened.transferSite(site, "rdp:civilian_settlements", "rdp:rpuc", 2));
        assertFalse(open().hasSiteGrant(site, player, SiteAction.BREAK_BLOCK));
    }

    @Test
    public void writerFailureLeavesThePublishedSnapshotIntact() throws Exception {
        SimulationData data = open();
        data.registerSite(site(site, 0));
        Path snapshot = world.getRoot().toPath().resolve("data").resolve("rdp_military_core_v4.dat");
        Path original = snapshot.resolveSibling("original.dat");
        Files.move(snapshot, original);
        Files.createDirectory(snapshot);
        Files.createFile(snapshot.resolve("block-replacement"));
        assertTrue(data.submit(() -> data.setSiteGrant(site, player, SiteAction.BREAK_BLOCK, true),
                Runnable::run, Runnable::run).isCompletedExceptionally());
        assertFalse(data.isWritePending());
        assertFalse(data.hasSiteGrant(site, player, SiteAction.BREAK_BLOCK));
        Files.delete(snapshot.resolve("block-replacement"));
        Files.delete(snapshot);
        Files.move(original, snapshot);
        assertFalse(open().hasSiteGrant(site, player, SiteAction.BREAK_BLOCK));
    }

    @Test
    public void subzoneGrantIsIndependentAndBoundsSurviveReopen() throws Exception {
        SimulationData data = open();
        data.registerSite(site(site, 0));
        SiteBounds room = new SiteBounds(0, new BlockPos(-1, 64, 0), new BlockPos(0, 65, 0));
        UUID zone = data.registerZone(site, SimulationData.ZoneKind.POWER, room);
        assertTrue(data.setSiteGrant(site, player, SiteAction.USE_TILE, true));
        assertFalse(data.hasSiteGrant(site, player, SiteAction.USE_TILE, zone));
        assertTrue(data.setSiteGrant(site, player, SiteAction.USE_TILE, zone, true));
        SimulationData reopened = open();
        assertEquals(zone, reopened.findZone(site, BlockPos.ORIGIN.add(0, 64, 0)).id);
        assertTrue(reopened.hasSiteGrant(site, player, SiteAction.USE_TILE, zone));
        assertNull(reopened.findZone(site, new BlockPos(-1, 64, -1)));
        try {
            reopened.registerZone(site, SimulationData.ZoneKind.STAFF, room);
            fail("Expected conflicting subzone to be rejected");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("disjoint"));
        }
    }

    @Test
    public void operatorBindingAndNoticeSurviveReopenWithoutClassAssignmentOrDuplicateNotice() throws Exception {
        SimulationData data = open();
        data.registerSite(site(site, 0));
        assertTrue(data.bindAsset(asset, site, 0, "techguns:attackhelicopter", "guard", player));
        Path profileFile = world.newFile("profile.json").toPath();
        Files.write(profileFile, ("{\"schema_version\":3,\"profile\":\"balanced-post-harvest\","
                + "\"notice_cooldown_ticks\":1200,\"notice_lifetime_ticks\":200}")
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        V3Profile profile = V3Profile.load(profileFile);
        OperationRecord notice = data.recordAccessNotice(site, player, SiteAction.USE_TILE, profile, 123L);
        assertNotNull(notice);
        data = open();
        assertEquals("techguns:attackhelicopter", data.getAsset(asset).registryId);
        assertEquals("rdp:rduc", data.getAsset(asset).owner);
        assertEquals(player, data.getAsset(asset).operator);
        assertNull(data.getAsset(contract));
        assertNull(data.recordAccessNotice(site, player, SiteAction.USE_TILE, profile, 124L));
        assertEquals(OperationRecord.Phase.COMPLETED, data.getOperation(notice.id).phase);
    }

    @Test
    public void verifiedVehicleEnrollmentPersistsProviderIdentityAndRejectsConflictingReplays() throws Exception {
        SimulationData data = open();
        data.registerSite(site(site, 0));
        String providerClass = "com.norwood.mcheli.aircraft.MCH_EntityAircraft";
        String providerHash = "7e5cc5864763450c956325460c273726ef82c99f6a2c925d190ead1e3de1c703";
        assertTrue(data.bindVehicleAsset(asset, site, 0, "mcheli:test_aircraft", "recon",
                player, providerClass, providerHash));

        SimulationData reopened = open();
        SimulationData.VehicleOrderRecord order = reopened.getVehicleOrder(asset);
        assertNotNull(order);
        assertEquals(providerClass, order.providerClass);
        assertEquals(providerHash, order.providerSha256);
        assertEquals(SimulationData.VehicleOrderState.ENROLLED, order.state);
        assertNull(reopened.getActor(asset));
        assertFalse(reopened.bindVehicleAsset(asset, site, 0, "mcheli:test_aircraft", "recon",
                player, providerClass, providerHash));
        try {
            reopened.bindVehicleAsset(asset, site, 0, "mcheli:other_aircraft", "recon",
                    player, providerClass, providerHash);
            fail("Expected conflicting vehicle replay to be rejected");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("conflicting"));
        }
        assertTrue(reopened.observeAsset(asset, 0, SimulationData.AssetState.RETIRED));
        SimulationData retired = open();
        assertEquals(SimulationData.AssetState.RETIRED, retired.getAsset(asset).status);
        assertEquals(SimulationData.VehicleOrderState.ENROLLED, retired.getVehicleOrder(asset).state);
    }

    @Test
    public void aircraftDefinitionBackfillsAnExistingAssetAndSurvivesUnloadAndLoss() throws Exception {
        SimulationData data = open();
        data.registerSite(site(site, 0));
        String provider = "com.norwood.mcheli.aircraft.MCH_EntityAircraft";
        String fingerprint = "7e5cc5864763450c956325460c273726ef82c99f6a2c925d190ead1e3de1c703";
        assertTrue(data.bindVehicleAsset(asset, site, 0, "mcheli:test_aircraft", "transport",
                player, provider, fingerprint));
        assertNull(open().getVehicleOrder(asset).aircraft);

        AircraftProfile profile = new AircraftProfile(AircraftProfile.Category.FIXED_WING,
                "cargo_plane", 4, 1, 12, 120, false);
        java.util.Map<UUID, Integer> observed = java.util.Collections.singletonMap(asset, 0);
        assertEquals(1, data.reconcileAssets(observed, java.util.Collections.emptyMap(),
                java.util.Collections.emptyMap(), java.util.Collections.emptyMap(),
                java.util.Collections.singletonMap(asset, profile)));
        assertEquals(0, data.reconcileAssets(observed, java.util.Collections.emptyMap(),
                java.util.Collections.emptyMap(), java.util.Collections.emptyMap(),
                java.util.Collections.singletonMap(asset, profile)));

        data.observeAsset(asset, 0, SimulationData.AssetState.UNLOADED);
        data = open();
        assertEquals(SimulationData.AssetState.UNLOADED, data.getAsset(asset).status);
        AircraftProfile saved = data.getVehicleOrder(asset).aircraft;
        assertEquals(AircraftProfile.Category.FIXED_WING, saved.category);
        assertEquals("cargo_plane", saved.definition);
        assertEquals(4, saved.seats);
        assertEquals(1, saved.racks);
        assertEquals(12, saved.cargoSlots);
        assertEquals(120, saved.fuelCapacity);

        data.observeAsset(asset, 0, SimulationData.AssetState.ACTIVE);
        AircraftProfile different = new AircraftProfile(AircraftProfile.Category.HELICOPTER,
                "cargo_helicopter", 4, 0, 12, 120, false);
        try {
            data.bindVehicleAsset(asset, site, 0, "mcheli:test_aircraft", "transport",
                    player, provider, fingerprint, different);
            fail("Expected a distinct native definition to conflict with the asset's persistent binding");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("conflicting"));
        }
        data.observeAsset(asset, 0, SimulationData.AssetState.RETIRED);
        assertEquals(0, data.reconcileAssets(observed, java.util.Collections.emptyMap(),
                java.util.Collections.emptyMap()));
        data = open();
        assertEquals(SimulationData.AssetState.RETIRED, data.getAsset(asset).status);
        assertEquals("cargo_plane", data.getVehicleOrder(asset).aircraft.definition);
    }

    @Test
    public void navalAssetSurvivesReloadAndCannotReserveAnAviationOrder() throws Exception {
        SimulationData data = open();
        data.registerSite(site(site, 0));
        String provider = "com.norwood.mcheli.aircraft.MCH_EntityAircraft";
        String hash = "7e5cc5864763450c956325460c273726ef82c99f6a2c925d190ead1e3de1c703";
        AircraftProfile ship = new AircraftProfile(AircraftProfile.Category.NAVAL,
                "test_ship", 4, 0, 12, 120, false);
        assertTrue(data.bindVehicleAsset(asset, site, 0, "mcheli:ship", "transport", player, provider, hash, ship));
        UUID crew = new UUID(0, 88);
        data.enrollActor(crew, site, 0, "mcheli:gunner", "rdp:rpuc", "pilot",
                provenance(new UUID(0, 89), "com.norwood.mcheli.mob.MCH_EntityGunner"), null);

        data.observeAsset(asset, 0, SimulationData.AssetState.UNLOADED);
        data = open();
        assertEquals(SimulationData.AssetState.UNLOADED, data.getAsset(asset).status);
        assertEquals(AircraftProfile.Category.NAVAL, data.getVehicleOrder(asset).aircraft.category);
        assertEquals("test_ship", data.getVehicleOrder(asset).aircraft.definition);
        data.observeAsset(asset, 0, SimulationData.AssetState.ACTIVE);

        AviationRelocation flight = new AviationRelocation(asset, crew, new UUID(0, 90), 95,
                new AviationRelocation.Endpoint("origin", "origin_pad", new BlockPos(-8, 65, -8), ""),
                new AviationRelocation.Endpoint("arrival", "arrival_pad", new BlockPos(40, 65, 40), ""));
        try {
            data.reserveAviationRelocation(contract, flight, 10, 100);
            fail("A ship must not enter the helicopter activity path");
        } catch (IllegalArgumentException expected) {
            assertEquals("Naval assets cannot use aviation relocation", expected.getMessage());
        }
        assertNull(data.aviationRelocationForRequest(contract));
        assertFalse(data.aviationCrewAssigned(crew));
    }

    @Test
    public void aircraftRelocationReservesCrewAndSettlesOnlyAfterObservedParking() throws Exception {
        ConfigSnapshot config = new V2ConfigLoader(world.newFolder("aviation-profile").toPath()).reload();
        SimulationData data = new SimulationData(file(), () -> config);
        UUID destination = new UUID(0, 5);
        UUID pilot = new UUID(0, 6);
        UUID passenger = new UUID(0, 61);
        SimulationData.Site home = site(site, 0);
        data.registerSite(new SimulationData.Site(site, home.bounds, "rpuc_airfield", home.owner, 0));
        data.registerSite(new SimulationData.Site(destination, new SiteBounds(0,
                new BlockPos(32, 60, 32), new BlockPos(47, 70, 47)), "rpuc_airfield", "rdp:rpuc", 0));
        String provider = "com.norwood.mcheli.aircraft.MCH_EntityAircraft";
        String fingerprint = "7e5cc5864763450c956325460c273726ef82c99f6a2c925d190ead1e3de1c703";
        AircraftProfile profile = new AircraftProfile(AircraftProfile.Category.HELICOPTER,
                "transport_helicopter", 4, 0, 12, 120, false);
        data.bindVehicleAsset(asset, site, 0, "mcheli:test_aircraft", "transport",
                player, provider, fingerprint, profile);
        data.enrollActor(pilot, site, 0, "mcheli:gunner", "rdp:rpuc", "pilot",
                provenance(new UUID(0, 7), "com.norwood.mcheli.mob.MCH_EntityGunner"), null);
        data.enrollActor(passenger, site, 0, "techguns:armysoldier", "rdp:rpuc", "evacuee",
                provenance(new UUID(0, 62), "techguns.entities.npcs.ArmySoldier"), null);
        AviationRelocation flight = new AviationRelocation(asset, pilot, destination, 95,
                new AviationRelocation.Endpoint("origin", "origin_pad", new BlockPos(-8, 65, -8), ""),
                new AviationRelocation.Endpoint("arrival", "arrival_pad", new BlockPos(40, 65, 40), ""),
                java.util.Collections.singletonMap(1, passenger));
        UUID aircraftOnlyCrew = new UUID(0, 63);
        data.enrollActor(aircraftOnlyCrew, site, 0, "mcheli:gunner", "rdp:rpuc", "engineer",
                provenance(new UUID(0, 64), "com.norwood.mcheli.mob.MCH_EntityGunner"), null);
        AviationRelocation unsupportedPassenger = new AviationRelocation(asset, pilot, destination, 95,
                flight.takeoff, flight.landing, java.util.Collections.singletonMap(1, aircraftOnlyCrew));
        try {
            data.reserveAviationRelocation(UUID.randomUUID(), unsupportedPassenger, 10, 100);
            fail("An aircraft-bound gunner would despawn after disembarking");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("disembark"));
        }
        UUID personnelRequest = new UUID(0, 64);
        OperationRecord service = data.requestService(personnelRequest, destination,
                ServiceRequest.Type.PERSONNEL, "relocate_engineer", fingerprint, 9);
        OperationRecord extra = data.requestService(new UUID(0, 65), destination,
                ServiceRequest.Type.PERSONNEL, "relocate_engineer", fingerprint, 9);
        OperationRecord mission = data.reserveAviationRelocation(contract, flight, 10, 100);
        assertTrue(data.linkService(service.id, mission.id, 10));
        assertFalse(data.linkService(service.id, mission.id, 11));
        try {
            data.linkService(extra.id, mission.id, 11);
            fail("One provider operation must not fulfill two service requests");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("cannot fulfill"));
        }
        assertTrue(data.cancelService(extra.id, 11));
        assertEquals(OperationRecord.Phase.RESERVED, mission.phase);
        assertEquals(SimulationData.VehicleOrderState.RESERVED, data.getVehicleOrder(asset).state);
        assertEquals(mission.id, data.reserveAviationRelocation(contract, flight, 11, 101).id);
        try {
            data.reserveAviationRelocation(UUID.randomUUID(), flight, 11, 101);
            fail("The aircraft and pilot are already leased");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("unavailable"));
        }

        assertTrue(data.prepareAviationDispatch(mission.id, 12));
        data = new SimulationData(file(), () -> config);
        assertEquals(1, data.activeAviationRelocations().size());
        assertTrue(data.aviationCrewAssigned(passenger));
        assertEquals(passenger, data.getOperation(mission.id).aviation.passengers.get(1));
        assertFalse(data.prepareAviationDispatch(mission.id, 13));
        assertTrue(data.confirmAviationDispatch(mission.id, 13));
        assertFalse(data.finishAviationRelocation(mission.id, true, 14, "ignored"));
        AviationRelocation.Leg leg = AviationRelocation.Leg.PREPARED;
        long tick = 15;
        for (AviationRelocation.Leg next : new AviationRelocation.Leg[]{AviationRelocation.Leg.DEPARTURE,
                AviationRelocation.Leg.TRANSIT, AviationRelocation.Leg.ARRIVAL, AviationRelocation.Leg.PARKED}) {
            assertTrue(data.observeAviationLeg(mission.id, leg, next, tick));
            assertFalse(data.observeAviationLeg(mission.id, leg, next, tick));
            data = new SimulationData(file(), () -> config);
            assertEquals(next, data.getOperation(mission.id).aviation.leg);
            leg = next;
            tick++;
        }
        assertEquals(OperationRecord.Phase.ACTIVE, data.getOperation(mission.id).phase);
        assertEquals(AviationRelocation.Leg.PARKED, data.getOperation(mission.id).aviation.leg);
        assertTrue(data.aviationCrewAssigned(passenger));
        assertTrue(data.finishAviationRelocation(mission.id, true, tick, "ignored"));
        assertEquals(1, data.reconcileServices(tick + 1));
        assertEquals(0, data.reconcileServices(tick + 1));
        data = new SimulationData(file(), () -> config);
        assertEquals(OperationRecord.Phase.COMPLETED, data.requireService(service.id).phase);
        assertEquals(mission.id, data.requireService(service.id).service.providerOperation);
        assertEquals(service.id, data.requestService(personnelRequest, destination,
                ServiceRequest.Type.PERSONNEL, "relocate_engineer", fingerprint, tick + 1).id);
        assertFalse(data.hasActiveServices());
        assertEquals(OperationRecord.Phase.COMPLETED, data.getOperation(mission.id).phase);
        assertEquals(destination, data.getAsset(passenger).siteId);
        assertFalse(data.aviationCrewAssigned(passenger));
        assertEquals(destination, data.getAsset(asset).siteId);
        assertEquals(destination, data.getAsset(pilot).siteId);
        assertEquals(SimulationData.VehicleOrderState.COMPLETED, data.getVehicleOrder(asset).state);
        assertTrue(data.activeAviationRelocations().isEmpty());
        assertFalse(data.finishAviationRelocation(mission.id, true, tick, "ignored"));

        AviationRelocation returnFlight = new AviationRelocation(asset, pilot, site, 95,
                flight.landing, flight.takeoff);
        OperationRecord returning = data.reserveAviationRelocation(new UUID(0, 8), returnFlight, tick, 100);
        assertTrue(data.prepareAviationDispatch(returning.id, tick + 1));
        data = new SimulationData(file(), () -> config);
        assertTrue(data.finishAviationRelocation(returning.id, false, tick + 2, "native_execution_unverified"));
        data = new SimulationData(file(), () -> config);
        assertEquals(OperationRecord.Phase.FAILED, data.getOperation(returning.id).phase);
        assertEquals(SimulationData.VehicleOrderState.RECONCILE_NEEDED, data.getVehicleOrder(asset).state);
        assertEquals(destination, data.getAsset(asset).siteId);
        assertEquals(destination, data.getAsset(pilot).siteId);
        assertTrue(data.activeAviationRelocations().isEmpty());
        assertTrue(data.reconcileAviationAtOrigin(returning.id));
        assertFalse(new SimulationData(file(), () -> config).reconcileAviationAtOrigin(returning.id));
        assertEquals(OperationRecord.Phase.FAILED, new SimulationData(file(), () -> config).getOperation(returning.id).phase);

        OperationRecord undispatched = data.reserveAviationRelocation(new UUID(0, 9), returnFlight, tick + 3, 100);
        assertTrue(data.prepareAviationDispatch(undispatched.id, tick + 4));
        assertTrue(data.abortUndispatchedAviation(undispatched.id, tick + 5, "departure_changed_before_dispatch"));
        data = new SimulationData(file(), () -> config);
        assertEquals(SimulationData.VehicleOrderState.ABORTED, data.getVehicleOrder(asset).state);
        assertTrue(data.activeAviationRelocations().isEmpty());

        assertEquals(SimulationData.AviationAvailability.AVAILABLE, data.aviationAvailability(site, "rdp:rpuc"));
        assertEquals(SimulationData.AviationAvailability.RESTRICTED,
                data.aviationAvailability(site, "rdp:rpuc_industrial"));
        assertEquals(SimulationData.AviationAvailability.UNKNOWN,
                data.aviationAvailability(new UUID(0, 10), "rdp:rpuc"));
        assertTrue(data.applySiteIncident(new UUID(0, 11), site, SimulationData.SiteCondition.DAMAGED, 0, tick + 6));
        assertEquals(SimulationData.AviationAvailability.SUSPENDED, data.aviationAvailability(site, "rdp:rpuc"));
    }

    @Test
    public void importedResourceLedgerPreservesExistingReceiptsAndBecomesTheOnlyWriter() throws Exception {
        SimulationData data = open();
        data.registerSite(site(site, 0));
        MilitaryResourceData legacy = new MilitaryResourceData(MilitaryResourceData.DATA_NAME);
        String resource = "rdp:aircraft_fuel";
        legacy.registerAccount(site, resource, 100, 20, 4, 10, 0, data);
        assertEquals(8, legacy.advance(20, data));
        assertTrue(legacy.consume(contract, site, resource, 3, data));
        assertTrue(data.importResourceLedger(legacy));
        assertEquals(5, data.resourceAccount(site, resource).balance);

        data = open();
        assertTrue(data.hasResourceSnapshot());
        assertFalse(data.importResourceLedger(legacy));
        assertEquals(1, file().read().getCompoundTag("ResourceLedger").getTagList("Transactions", 10).tagCount());
        assertEquals(4, data.advanceResourceSnapshot(30));
        assertEquals(9, open().resourceAccount(site, resource).balance);
        assertEquals(5, legacy.getAccount(site, resource).balance);
        assertEquals(0, data.advanceResourceSnapshot(31));
        assertEquals(1, file().read().getCompoundTag("ResourceLedger").getTagList("Transactions", 10).tagCount());
    }

    @Test
    public void siteReplayAndOverlapAreDimensionAware() throws IOException {
        SimulationData data = open();
        assertEquals(SimulationData.Registration.CREATED, data.registerSite(site(site, 0)));
        assertEquals(SimulationData.Registration.REPLAYED, data.registerSite(site(site, 0)));
        assertEquals(SimulationData.Registration.CONFLICT, data.registerSite(site(asset, 0)));
        assertEquals(SimulationData.Registration.CREATED, data.registerSite(site(asset, -1)));
        data = open();
        assertEquals(site, data.findSite(0, new BlockPos(-1, 64, -1)).id);
        assertEquals(asset, data.findSite(-1, new BlockPos(0, 64, 0)).id);
        assertNull(data.findSite(1, new BlockPos(0, 64, 0)));
    }

    @Test
    public void reservationSurvivesRestartAndDimensionChange() throws IOException {
        SimulationData data = open();
        data.registerSite(site(site, 0));
        assertTrue(data.reserveAsset(asset, site, 0));
        data = open();
        assertFalse(data.reserveAsset(asset, site, 0));
        assertEquals(SimulationData.AssetState.RESERVED, data.getAsset(asset).status);
        assertTrue(data.observeAsset(asset, 0, SimulationData.AssetState.ACTIVE));
        assertTrue(data.observeAsset(asset, -1, SimulationData.AssetState.ACTIVE));
        assertFalse(data.observeAsset(asset, 0, SimulationData.AssetState.UNLOADED));
        assertTrue(data.observeAsset(asset, -1, SimulationData.AssetState.UNLOADED));
        data = open();
        assertEquals(-1, data.getAsset(asset).dimension);
        assertEquals(SimulationData.AssetState.UNLOADED, data.getAsset(asset).status);
        assertTrue(data.observeAsset(asset, -1, SimulationData.AssetState.ACTIVE));
        assertTrue(data.observeAsset(asset, -1, SimulationData.AssetState.RETIRED));
        assertFalse(data.observeAsset(asset, -1, SimulationData.AssetState.ACTIVE));
    }

    @Test
    public void submittedDeploymentReopensWithoutCreatingAnOwnedAsset() throws IOException {
        UUID site = UUID.randomUUID();
        UUID entity = UUID.randomUUID();
        UUID revision = UUID.randomUUID();
        SimulationData data = open();
        data.registerSite(site(site, 0));
        assertTrue(data.prepareDeployment(entity, site, 0, revision));
        SimulationData reopened = open();
        assertEquals(SimulationData.AssetState.PREPARED, reopened.getAsset(entity).status);
        assertTrue(reopened.advanceDeployment(entity, revision, SimulationData.AssetState.SUBMITTED));

        SimulationData recovering = open();
        assertFalse(recovering.advanceDeployment(entity, revision, SimulationData.AssetState.SUBMITTED));
        assertFalse(recovering.observeAsset(entity, 0, SimulationData.AssetState.ACTIVE));
        assertTrue(recovering.advanceDeployment(entity, revision, SimulationData.AssetState.RECONCILE_NEEDED));
        assertNull(recovering.getAsset(entity).owner);
        assertTrue(recovering.bindAsset(entity, site, 0, "wartecmod:test_vehicle", "parked_vehicle", site));
        SimulationData settled = open();
        assertEquals(SimulationData.AssetState.ACTIVE, settled.getAsset(entity).status);
        assertEquals(revision, settled.getAsset(entity).deploymentRevision);
        assertEquals("rdp:rduc", settled.getAsset(entity).owner);
    }

    @Test
    public void deathBeforeFirstActiveObservationRetiresTheConfirmedEntity() throws IOException {
        SimulationData data = open();
        data.registerSite(site(site, 0));
        data.reserveAsset(asset, site, 0);
        assertFalse(data.observeAsset(asset, 0, SimulationData.AssetState.UNLOADED));
        assertTrue(data.observeAsset(asset, -1, SimulationData.AssetState.RETIRED));
        data = open();
        assertEquals(-1, data.getAsset(asset).dimension);
        assertEquals(SimulationData.AssetState.RETIRED, data.getAsset(asset).status);
        assertFalse(data.observeAsset(asset, -1, SimulationData.AssetState.ACTIVE));
    }

    @Test
    public void contractDebitAndRewardPersistTogetherAndRejectConflictingReplay() throws IOException {
        SimulationData data = open();
        data.registerSite(site(site, 0));
        assertEquals(SimulationData.Completion.INSUFFICIENT_STOCK,
                data.completeContract(contract, player, site, "rdp:rpuc", 11, 8, 4, 12));
        assertEquals(SimulationData.Completion.APPLIED,
                data.completeContract(contract, player, site, "rdp:rpuc", 7, 8, 4, 12));
        data = open();
        assertEquals(SimulationData.Completion.REPLAYED,
                data.completeContract(contract, player, site, "rdp:rpuc", 7, 8, 4, 12));
        try {
            data.completeContract(contract, player, site, "rdp:rpuc", 7, 8, 4, 13);
            fail("Expected conflicting replay to be rejected");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("receipt"));
        }
        assertEquals(3, data.getSite(site).stock);
        assertEquals(8, data.getStanding(player, "rdp:rpuc").reputation);
        assertEquals(4, data.getStanding(player, "rdp:rpuc").trust);
        assertEquals(12, data.getStanding(player, "rdp:rpuc").credits);
    }

    @Test
    public void failedWriteLeavesMemoryUnchanged() throws IOException {
        SimulationData data = open();
        Files.write(world.getRoot().toPath().resolve("data"), new byte[]{0});
        try {
            data.registerSite(site(site, 0));
            fail("Expected I/O failure");
        } catch (IOException expected) {
            assertNull(data.getSite(site));
        }
    }

    @Test
    public void diplomacyAndSiteOwnershipSurviveRestart() throws IOException {
        SimulationData data = open();
        data.registerSite(site(site, 0));
        data.setRelation("rdp:rpuc", "rdp:chaos_insurgency", FactionRelation.HOSTILE);
        assertTrue(data.transferSite(site, "rdp:rpuc", "rdp:chaos_insurgency", 1));
        assertFalse(data.transferSite(site, "rdp:rpuc", "rdp:independent", 2));
        data = open();
        assertEquals(FactionRelation.HOSTILE, data.getRelation("rdp:chaos_insurgency", "rdp:rpuc"));
        assertEquals("rdp:chaos_insurgency", data.findSite(0, new BlockPos(0, 64, 0)).owner);
        assertEquals(SimulationData.Registration.REPLAYED, data.registerSite(site(site, 0)));
        assertEquals("rdp:chaos_insurgency", data.getSite(site).owner);
    }

    @Test
    public void operationReplayKeepsItsReservedPhaseAndDefinitionRevision() throws IOException {
        SimulationData data = open();
        data.registerSite(site(site, 0));
        String revision = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";
        OperationRecord operation = data.admitOperation(new OperationRecord(asset, "rdpcore", site,
                "rpuc_containment_response", revision, 0, 120L, 2400L));
        assertTrue(data.advanceOperation(operation.id, OperationRecord.Phase.PROPOSED,
                OperationRecord.Phase.VALIDATED, 121L, "source_verified"));
        assertTrue(data.advanceOperation(operation.id, OperationRecord.Phase.VALIDATED,
                OperationRecord.Phase.RESERVED, 122L, "slots_reserved"));
        data = open();
        OperationRecord replay = data.admitOperation(new OperationRecord(asset, "rdpcore", site,
                "rpuc_containment_response", revision.replace('a', 'b'), 0, 123L, 2400L));
        assertEquals(operation.id, replay.id);
        assertEquals(revision, replay.revision);
        assertEquals(OperationRecord.Phase.RESERVED, replay.phase);
        assertFalse(data.advanceOperation(operation.id, OperationRecord.Phase.VALIDATED,
                OperationRecord.Phase.RESERVED, 124L, "slots_reserved"));
        assertTrue(data.advanceOperation(operation.id, OperationRecord.Phase.RESERVED,
                OperationRecord.Phase.EXPIRED, 2400L, "deadline"));
    }

    @Test
    public void preservesFutureSaveAndBlocksMutations() throws IOException {
        NBTTagCompound unknown = new NBTTagCompound();
        unknown.setInteger("SchemaVersion", 4);
        file().replace(unknown);
        SimulationData data = open();
        assertTrue(data.getReadError().contains("rdp_military_core_v4.dat"));
        try {
            data.registerSite(site(site, 0));
            fail("Expected future save to block writes");
        } catch (IOException expected) {
            assertEquals(unknown, file().read());
        }
    }

    @Test
    public void migratesV2OnlyOnApplyAndRetainsTheOriginalSnapshot() throws IOException {
        SimulationData original = open();
        original.registerSite(site(site, -1));
        NBTTagCompound legacy = file().read();
        legacy.setInteger("SchemaVersion", 2);
        legacy.removeTag("FactionStatuses");
        legacy.removeTag("SiteIncidents");
        legacy.getTagList("Sites", 10).getCompoundTagAt(0).removeTag("Condition");
        file().replace(legacy);
        Path directory = world.getRoot().toPath().resolve("data");
        Path oldFile = directory.resolve("rdp_military_core_v2.dat");
        Files.move(directory.resolve("rdp_military_core_v4.dat"), oldFile);
        byte[] before = Files.readAllBytes(oldFile);

        SimulationData data = open();
        assertTrue(data.requiresMigration());
        assertEquals(-1, data.getSite(site).bounds.dimension);
        try {
            data.reserveAsset(asset, site, -1);
            fail("Expected pending migration to block writes");
        } catch (IOException expected) {
            assertNull(file().read());
        }
        assertTrue(data.applyMigration());
        assertArrayEquals(before, Files.readAllBytes(oldFile));
        data = open();
        assertFalse(data.requiresMigration());
        assertEquals(SimulationData.SiteCondition.PLACED, data.getSite(site).condition);
        assertFalse(data.applyMigration());
    }

    @Test
    public void appliesSiteDamageOnceAndPersistsExtinction() throws IOException {
        SimulationData data = open();
        data.registerSite(site(site, 0));
        assertTrue(data.applySiteIncident(contract, site, SimulationData.SiteCondition.DAMAGED, 4, 1));
        assertTrue(data.changeFactionStatus("rdp:rpuc", SimulationData.FactionStatus.ACTIVE,
                SimulationData.FactionStatus.EXTINCT, 2));
        data = open();
        assertFalse(data.applySiteIncident(contract, site, SimulationData.SiteCondition.DAMAGED, 4, 3));
        assertEquals(6, data.getSite(site).stock);
        assertEquals(SimulationData.SiteCondition.DAMAGED, data.getSite(site).condition);
        assertEquals(SimulationData.FactionStatus.EXTINCT, data.getFactionStatus("rdp:rpuc"));
        try {
            data.reserveAsset(asset, site, 0);
            fail("Extinct faction cannot reserve an asset");
        } catch (IllegalArgumentException expected) {
            assertNull(data.getAsset(asset));
        }
        assertTrue(data.changeFactionStatus("rdp:rpuc", SimulationData.FactionStatus.EXTINCT,
                SimulationData.FactionStatus.REMNANT, 4));
        assertTrue(data.reserveAsset(asset, site, 0));
    }

    @Test
    public void reconcilesOwnerPhaseReplayAndRefusesAnOlderCoreSnapshot() throws IOException {
        SimulationData data = open();
        assertEquals("UNDETERMINED", data.civilizationPhase("harvest"));
        data.recordCivilizationPhases("DISSONANCE", 75, "DORMANT", 0);
        data = open();
        data.recordCivilizationPhases("DISSONANCE", 75, "DORMANT", 0);
        assertEquals("DISSONANCE", data.civilizationPhase("harvest"));
        try {
            data.recordCivilizationPhases("INITIAL_OCCLUSION", 10, "DORMANT", 0);
            fail("Expected older Core view to be rejected");
        } catch (IllegalArgumentException expected) {
            assertEquals("DISSONANCE", open().civilizationPhase("harvest"));
        }
    }

    @Test
    public void recordsFloodOnlyCoreContractWithoutFabricatingHarvestOrRewindingRevision() throws IOException {
        SimulationData data = open();
        data.recordCivilizationPhases("DISSONANCE", 75, "DORMANT", 0);

        data.recordFloodPhase("OMEN", 1);
        data = open();
        assertEquals("UNAVAILABLE", data.civilizationPhase("harvest"));
        assertEquals("OMEN", data.civilizationPhase("flood"));
        data.recordCivilizationPhases("AFTERMATH", 76, "CONVERGENCE", 2);
        assertEquals("AFTERMATH", data.civilizationPhase("harvest"));

        try {
            data.recordFloodPhase("OMEN", 1);
            fail("Expected older Flood revision to be rejected");
        } catch (IllegalArgumentException expected) {
            assertEquals("CONVERGENCE", open().civilizationPhase("flood"));
        }
    }

    private SimulationData open() {
        return new SimulationData(file());
    }

    @Test
    public void factionDefaultsApplyUntilStandingIsRecorded() throws IOException {
        V2ConfigLoader config = new V2ConfigLoader(world.newFolder("profile").toPath());
        config.reload();
        SimulationData data = new SimulationData(file(), config::current);
        UUID chaosSite = UUID.randomUUID();
        data.registerSite(new SimulationData.Site(chaosSite,
                new SiteBounds(0, new BlockPos(32, 1, 32), new BlockPos(47, 20, 47)),
                "rpuc_manufacturing", "rdp:chaos_insurgency", 0));
        assertEquals(-30, data.getStanding(player, "rdp:chaos_insurgency").trust);
        data.completeContract(UUID.randomUUID(), player, chaosSite, "rdp:chaos_insurgency", 0, 4, 7, 0);
        SimulationData reopened = new SimulationData(file(), config::current);
        assertEquals(-26, reopened.getStanding(player, "rdp:chaos_insurgency").reputation);
        assertEquals(-23, reopened.getStanding(player, "rdp:chaos_insurgency").trust);
    }

    @Test
    public void hostilePlayerKeepsHighStandingButCannotAcceptOrCollect() throws IOException {
        ConfigSnapshot config = new V2ConfigLoader(world.newFolder("profile").toPath()).reload();
        SimulationData data = open();
        data.registerSite(site(site, 0));
        data.completeContract(contract, player, site, "rdp:rduc", 0, 80, 80, 1);
        assertEquals(1, data.setRducConflict(player, Conflict.LOCAL_RESTRICTIONS, "server", 12));
        assertFalse(data.offersMission(player, data.getSite(site), config, "rpuc_site_inspection", 13));
        assertDenied("RDUC_HOSTILITY", () -> data.acceptMission(player, site, config, "rpuc_site_inspection", 13));
        assertDenied("RDUC_HOSTILITY", () ->
                data.completeContract(UUID.randomUUID(), player, site, "rdp:rduc", 0, 5, 5, 50));
        assertEquals(80, open().getStanding(player, "rdp:rduc").reputation);
        assertEquals(1, open().getStanding(player, "rdp:rduc").credits);
    }

    @Test
    public void conflictSuspendsExistingWorkAcrossRestartAndTruceDoesNotSettle() throws IOException {
        ConfigSnapshot config = new V2ConfigLoader(world.newFolder("profile").toPath()).reload();
        SimulationData data = open();
        data.registerSite(site(site, 0));
        MissionContract mission = data.acceptMission(player, site, config, "rpuc_site_inspection", 10);
        data.progressMission(player, site, 11, MissionContract.Phase.INSPECTED);
        data.setRducConflict(player, Conflict.WAR, "server", 12);
        SimulationData restored = open();
        assertEquals(MissionContract.Phase.SUSPENDED_HOSTILITY, restored.getMission(mission.id).phase);
        assertEquals(Decision.RDUC_HOSTILITY, restored.missionEligibility(player, restored.getMission(mission.id)));
        assertDenied("RDUC_HOSTILITY", () ->
                restored.progressMission(player, site, 13, MissionContract.Phase.COMPLETED));
        assertDenied("RDUC_HOSTILITY", () ->
                restored.completeContract(mission.id, player, site, "rdp:rduc", 0, 5, 5, 50));
        restored.setRducConflict(player, Conflict.CEASEFIRE_PENDING, "server", 14);
        restored.setRducConflict(player, Conflict.TRUCE, "server", 15);
        SimulationData afterTruce = open();
        assertEquals(3, afterTruce.rducConflictRevision(player));
        assertEquals(Decision.REVIEW_REQUIRED, afterTruce.missionEligibility(player, afterTruce.getMission(mission.id)));
        assertDenied("REVIEW_REQUIRED", () ->
                afterTruce.progressMission(player, site, 16, MissionContract.Phase.COMPLETED));
        assertEquals(0, afterTruce.getStanding(player, "rdp:rduc").credits);
    }

    @Test
    public void independentRpucContractWorksDuringRducWarAndSponsorCannotLaunderIt() throws IOException {
        Path profile = world.newFolder("profile").toPath();
        V2ConfigLoader loader = new V2ConfigLoader(profile);
        ConfigSnapshot config = loader.reload();
        SimulationData data = open();
        data.registerSite(new SimulationData.Site(site,
                new SiteBounds(0, new BlockPos(0, 60, 0), new BlockPos(15, 70, 15)),
                "rpuc_industrial_service", "rdp:rpuc_industrial", 0));
        data.setRducConflict(player, Conflict.WAR, "server", 10);
        MissionContract unrelated = data.acceptMission(player, site, config, "rpuc_industrial_inspection", 11);
        data.progressMission(player, site, 12, MissionContract.Phase.INSPECTED);
        assertEquals(MissionContract.Phase.COMPLETED,
                data.progressMission(player, site, 13, MissionContract.Phase.COMPLETED).phase);
        assertEquals(Decision.ALLOWED, open().missionEligibility(player, open().getMission(unrelated.id)));
        Path missions = profile.resolve("missions.json");
        Path bundledMissions = java.nio.file.Paths.get("docs/rdp-military-core-v2/config/rdp-military-core/missions.json");
        String definitions = new String(Files.readAllBytes(bundledMissions), java.nio.charset.StandardCharsets.UTF_8);
        Files.write(missions, definitions.replace("\"owner\": \"rpuc_industrial\",",
                "\"owner\": \"rpuc_industrial\", \"sponsor\": \"rduc\",")
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        ConfigSnapshot proxy = loader.reload();
        assertDenied("RDUC_HOSTILITY", () ->
                data.acceptMission(player, site, proxy, "rpuc_industrial_inspection", 13_000));
        UUID other = UUID.randomUUID();
        MissionContract sponsored = data.acceptMission(other, site, proxy, "rpuc_industrial_inspection", 13_000);
        SimulationData restored = open();
        assertEquals("rdp:rduc", restored.getMission(sponsored.id).parties.sponsor);
        restored.setRducConflict(other, Conflict.OPEN_CONFLICT, "server", 13_001);
        assertEquals(MissionContract.Phase.SUSPENDED_HOSTILITY, open().getMission(sponsored.id).phase);
    }

    @Test
    public void hostileGateChecksEveryPinnedMissionParty() {
        String rduc = "rdp:rduc";
        String other = "rdp:civilian_settlements";
        for (Conflict status : Arrays.asList(Conflict.LOCAL_RESTRICTIONS, Conflict.OPEN_CONFLICT,
                Conflict.WAR, Conflict.CEASEFIRE_PENDING)) {
            for (Parties parties : Arrays.asList(new Parties(rduc, other, other, other),
                    new Parties(other, rduc, other, other), new Parties(other, other, rduc, other),
                    new Parties(other, other, other, rduc))) {
                assertEquals(Decision.RDUC_HOSTILITY, MissionEligibility.decide(status, parties, false));
            }
            assertEquals(Decision.ALLOWED, MissionEligibility.decide(status, Parties.single(other), false));
        }
    }

    private static void assertDenied(String reason, SimulationData.Mutation<?> action) throws IOException {
        try {
            action.apply();
            fail("Expected denial " + reason);
        } catch (IllegalArgumentException denied) {
            assertEquals(reason, denied.getMessage());
        }
    }

    @Test
    public void inspectionResumesAndSettlesPinnedRewardsOnce() throws IOException {
        Path profile = world.newFolder("profile").toPath();
        V2ConfigLoader loader = new V2ConfigLoader(profile);
        ConfigSnapshot config = loader.reload();
        SimulationData data = open();
        data.registerSite(site(site, 0));
        MissionContract accepted = data.acceptMission(player, site, config, "rpuc_site_inspection", 10);
        assertEquals(config.revision, accepted.revision);
        assertEquals(OperationRecord.Phase.ACTIVE, data.getOperation(accepted.operationId()).phase);
        assertFalse(data.offersMission(player, data.getSite(site), config, "rpuc_site_inspection", 11));
        try {
            data.progressMission(player, asset, 12, MissionContract.Phase.INSPECTED);
            fail("Expected inspection at another site to be rejected");
        } catch (IllegalArgumentException expected) {
            assertEquals(MissionContract.Phase.ACCEPTED, data.currentMission(player).phase);
        }
        data.progressMission(player, site, 13, MissionContract.Phase.INSPECTED);
        String source = new String(Files.readAllBytes(java.nio.file.Paths.get(
                "docs/rdp-military-core-v2/config/rdp-military-core/missions.json")),
                java.nio.charset.StandardCharsets.UTF_8);
        Files.write(profile.resolve("missions.json"), source.replace("\"resourceCredits\": 3", "\"resourceCredits\": 77")
                .replace("\"deadlineTicks\": 12000", "\"deadlineTicks\": 25")
                .replace("\"minTrust\": -100", "\"minTrust\": 30")
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        ConfigSnapshot updated = loader.reload();
        assertEquals(77, updated.missions.get("rpuc_site_inspection").creditReward);
        assertEquals(25, updated.missions.get("rpuc_site_inspection").deadlineTicks);
        data = open();
        assertEquals(accepted.id, data.currentMission(player).id);
        assertEquals(accepted.id, data.getOperation(accepted.operationId()).sourceId);
        assertEquals(12_010, data.currentMission(player).deadline);
        assertEquals(MissionContract.Phase.INSPECTED, data.currentMission(player).phase);
        assertEquals(MissionContract.Phase.COMPLETED,
                data.progressMission(player, site, 14, MissionContract.Phase.COMPLETED).phase);
        data = open();
        assertNull(data.currentMission(player));
        assertEquals(OperationRecord.Phase.COMPLETED, data.getOperation(accepted.operationId()).phase);
        assertEquals(3, data.getStanding(player, "rdp:rpuc").credits);
        assertFalse(data.offersMission(player, data.getSite(site), config, "rpuc_site_inspection", 15));
        assertTrue(data.offersMission(player, data.getSite(site), config, "rpuc_site_inspection", 12_014));
        assertFalse(data.offersMission(player, data.getSite(site), updated, "rpuc_site_inspection", 12_014));
    }

    @Test
    public void inspectionExpiresOrFailsWhenIssuerLosesAuthority() throws IOException {
        ConfigSnapshot config = new V2ConfigLoader(world.newFolder("profile").toPath()).reload();
        SimulationData data = open();
        data.registerSite(site(site, 0));
        data.acceptMission(player, site, config, "rpuc_site_inspection", 10);
        assertEquals(MissionContract.Phase.EXPIRED,
                data.progressMission(player, site, 12_010, MissionContract.Phase.INSPECTED).phase);
        MissionContract accepted = data.acceptMission(player, site, config, "rpuc_site_inspection", 12_011);
        data.changeFactionStatus("rdp:rpuc", SimulationData.FactionStatus.ACTIVE,
                SimulationData.FactionStatus.EXTINCT, 12_012);
        data = open();
        assertNull(data.currentMission(player));
        assertEquals(MissionContract.Phase.FAILED,
                data.getMission(accepted.id).phase);
        assertEquals(0, data.getStanding(player, "rdp:rpuc").credits);
    }

    @Test
    public void oldFactoryWorkOrderRequiresItsOperatorsVerifiedRepairReceipt() throws Exception {
        Path profile = world.newFolder("work-order-profile").toPath();
        ConfigSnapshot config = new V2ConfigLoader(profile).reload();
        SimulationData data = open();
        SimulationData.Site factory = site(site, 0);
        data.registerAuthoredSite(factory, "rdp.site.old_factory", SimulationData.ZoneKind.STAFF,
                factory.bounds.min);
        data.applySiteIncident(contract, site, SimulationData.SiteCondition.DAMAGED, 0, 1);
        data.completeContract(UUID.randomUUID(), player, site, "rdp:rpuc", 0, 15, 0, 0);

        assertTrue(data.offersMission(player, data.getSite(site), config, "rpuc_facility_repair", 2));
        for (String unsupported : Arrays.asList("rpuc_supply_delivery", "rpuc_anomaly_survey",
                "rpuc_civilian_evacuation", "rpuc_vehicle_transfer")) {
            assertFalse("Unsupported mission must stay unavailable: " + unsupported,
                    data.offersMission(player, data.getSite(site), config, unsupported, 2));
        }

        MissionContract mission = data.acceptMission(player, site, config, "rpuc_facility_repair", 2);
        data.progressMission(player, site, 3, MissionContract.Phase.INSPECTED);
        data = open();
        try {
            data.progressMission(player, site, 4, MissionContract.Phase.COMPLETED);
            fail("A work order without its repair receipt must not complete");
        } catch (IllegalArgumentException expected) {
            assertEquals(MissionContract.Phase.INSPECTED, data.currentMission(player).phase);
        }

        data.reserveMissionRepair(site, player, mission.id, 4);
        assertTrue(data.markFactoryRepairSubmitted(site, 4));
        assertTrue(data.observeSiteRepair(site, String.format("%064d", 9)));
        assertTrue(data.settleObservedSiteRepair(site, 4));
        data = open();
        assertEquals(MissionContract.Phase.COMPLETED,
                data.progressMission(player, site, 5, MissionContract.Phase.COMPLETED).phase);
        assertEquals(23, open().getStanding(player, "rdp:rpuc").reputation);
        assertEquals(MissionContract.Phase.COMPLETED, open().getMission(mission.id).phase);
    }

    @Test
    public void oldFactoryWorkOrderRejectsRepairReceiptOwnedByAnotherPlayer() throws Exception {
        Path profile = world.newFolder("work-order-ownership-profile").toPath();
        ConfigSnapshot config = new V2ConfigLoader(profile).reload();
        SimulationData data = open();
        SimulationData.Site factory = site(site, 0);
        data.registerAuthoredSite(factory, "rdp.site.old_factory", SimulationData.ZoneKind.STAFF,
                factory.bounds.min);
        data.applySiteIncident(contract, site, SimulationData.SiteCondition.DAMAGED, 0, 1);
        data.completeContract(UUID.randomUUID(), player, site, "rdp:rpuc", 0, 15, 0, 0);
        MissionContract mission = data.acceptMission(player, site, config, "rpuc_facility_repair", 2);
        data.progressMission(player, site, 3, MissionContract.Phase.INSPECTED);
        data.reserveFactoryRepair(site, contract);
        assertTrue(data.markFactoryRepairSubmitted(site, 3));
        assertTrue(data.observeSiteRepair(site, String.format("%064d", 10)));
        assertTrue(data.settleObservedSiteRepair(site, 3));

        try {
            open().progressMission(player, site, 4, MissionContract.Phase.COMPLETED);
            fail("A different player's repair receipt must not complete the work order");
        } catch (IllegalArgumentException expected) {
            assertEquals(MissionContract.Phase.INSPECTED, open().getMission(mission.id).phase);
            assertEquals(0, open().getStanding(player, "rdp:rpuc").credits);
        }
    }

    @Test
    public void siteLossAndTransferCancelOnlyWorkAtTheAffectedSite() throws IOException {
        ConfigSnapshot config = new V2ConfigLoader(world.newFolder("profile").toPath()).reload();
        SimulationData data = open();
        data.registerSite(site(site, 0));
        data.registerSite(site(asset, -1));
        MissionContract first = data.acceptMission(player, site, config, "rpuc_site_inspection", 10);
        MissionContract second = data.acceptMission(contract, asset, config, "rpuc_site_inspection", 10);
        OperationRecord operation = data.admitOperation(new OperationRecord(contract, "rdpcore", site,
                "response", config.revision, 0, 10, 50));
        data.applySiteIncident(player, site, SimulationData.SiteCondition.EVACUATED, 4, 20);
        data = open();
        assertEquals(MissionContract.Phase.FAILED, data.getMission(first.id).phase);
        assertEquals(MissionContract.Phase.ACCEPTED, data.getMission(second.id).phase);
        assertEquals(OperationRecord.Phase.CANCELLED, data.getOperation(operation.id).phase);
        assertEquals("site_unavailable", data.getOperation(operation.id).reason);
        assertFalse(data.canUseSite(site));
        assertTrue(data.transferSite(asset, "rdp:rpuc", "rdp:chaos_insurgency", 30));
        assertEquals(MissionContract.Phase.FAILED, open().getMission(second.id).phase);
    }

    @Test
    public void nativeDeathEvidenceSurvivesReopenAndCannotBeReattributedOnReplay() throws Exception {
        SimulationData data = open();
        data.registerSite(site(site, 0));
        data.enrollActor(asset, site, 0, "techguns:armysoldier", "rdp:rpuc", "guard",
                provenance(contract, "techguns.entities.npcs.ArmySoldier"));
        java.util.Map<UUID, Integer> retired = java.util.Collections.singletonMap(asset, 0);
        BlockPos position = new BlockPos(-4, 63, -5);
        ActorLoss unknown = new ActorLoss(310, position, "outOfWorld", null, null, ActorLoss.Attribution.UNKNOWN);
        assertEquals(1, data.reconcileAssets(java.util.Collections.emptyMap(), java.util.Collections.emptyMap(),
                retired, java.util.Collections.singletonMap(asset, unknown)));
        SimulationData reopened = open();
        ActorLoss attributed = new ActorLoss(311, position, "player", player, player, ActorLoss.Attribution.DIRECT);
        assertEquals(0, reopened.reconcileAssets(java.util.Collections.emptyMap(), java.util.Collections.emptyMap(),
                retired, java.util.Collections.singletonMap(asset, attributed)));
        ActorLoss saved = open().getActor(asset).loss;
        assertEquals(ActorLoss.Attribution.UNKNOWN, saved.attribution);
        assertEquals(310, saved.tick);
        assertEquals(position, saved.position);
        assertNull(saved.author);
    }

    @Test
    public void authoredRoutineIsCommittedWithTheActorAndReplaysWithoutOverwritingIt() throws Exception {
        SimulationData data = open();
        data.registerSite(site(site, 0));
        SpawnProvenance admission = provenance(contract, "techguns.entities.npcs.ArmySoldier");
        BlockPos duty = new BlockPos(-6, 64, -6);
        BlockPos rest = new BlockPos(-10, 64, -12);
        try {
            data.enrollActor(asset, site, 0, "techguns:armysoldier", "rdp:rpuc", "guard", admission,
                    new RoutineSchedule(new BlockPos(1, 64, 1), rest));
            fail("Out-of-site routine must not enroll the actor");
        } catch (IllegalArgumentException expected) {
            assertNull(data.getAsset(asset));
        }
        data.enrollActor(asset, site, 0, "techguns:armysoldier", "rdp:rpuc", "guard", admission,
                new RoutineSchedule(duty, rest));
        SimulationData reopened = open();
        assertEquals(duty, reopened.getActor(asset).schedule.duty);
        assertEquals(contract, reopened.enrollActor(asset, site, 0, "techguns:armysoldier", "rdp:rpuc",
                "guard", admission, new RoutineSchedule(rest, duty)));
        assertEquals(rest, open().getActor(asset).schedule.rest);
    }

    @Test
    public void actorEnrollmentAndTwoSquadsSurviveUnloadTransferAndDeath() throws Exception {
        SimulationData data = open();
        UUID secondSite = UUID.randomUUID();
        UUID secondActor = UUID.randomUUID();
        UUID squad = UUID.randomUUID();
        UUID secondSquad = UUID.randomUUID();
        data.registerSite(site(site, 0));
        data.registerSite(new SimulationData.Site(secondSite, new SiteBounds(1,
                new BlockPos(0, 60, 0), new BlockPos(10, 70, 10)), "shelter", "rdp:civilian_settlements", 10));
        data.bindAsset(asset, site, 0, "techguns:armysoldier", "guard", player);
        SpawnProvenance first = provenance(contract, "techguns.entities.npcs.ArmySoldier");
        assertEquals(contract, data.enrollActor(asset, site, 0, "techguns:armysoldier", "rdp:rpuc", "guard", first));
        assertEquals(contract, data.enrollActor(asset, site, 0, "techguns:armysoldier", "rdp:rpuc", "guard",
                provenance(UUID.randomUUID(), first.providerClass)));
        data.enrollActor(secondActor, secondSite, 1, "customnpcs:customnpc", "rdp:civilian_settlements",
                "medic", provenance(UUID.randomUUID(), "noppes.npcs.entity.EntityCustomNpc"));
        data.createSquad(squad, site);
        data.createSquad(secondSquad, secondSite);
        data.setSquadMember(squad, asset, true);
        data.setSquadMember(secondSquad, secondActor, true);
        try {
            data.setSquadMember(secondSquad, asset, true);
            fail("Cross-faction squad admission must be refused");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("faction"));
        }
        data.orderSquad(squad, SquadRecord.Order.RELIEF);
        data.observeAsset(asset, 0, SimulationData.AssetState.UNLOADED);
        data = open();
        assertEquals(squad, data.getActorSquad(asset).id);
        assertEquals(SquadRecord.Order.RELIEF, data.getSquad(squad).order);
        data.observeAsset(asset, 1, SimulationData.AssetState.ACTIVE);
        data.observeAsset(asset, 1, SimulationData.AssetState.RETIRED);
        assertFalse(data.observeAsset(asset, 0, SimulationData.AssetState.ACTIVE));
        data.applySiteIncident(UUID.randomUUID(), site, SimulationData.SiteCondition.ABANDONED, 0, 42);
        SimulationData saved = open();
        assertNull(saved.getReadError());
        assertEquals(2, saved.actorCount());
        assertTrue(saved.getSquad(squad).members.isEmpty());
        assertEquals(SquadRecord.Order.STAND_DOWN, saved.getSquad(squad).order);
        assertEquals(secondSquad, saved.getActorSquad(secondActor).id);
        assertEquals(SquadRecord.Order.ROUTINE, saved.getSquad(secondSquad).order);
        assertTrue(saved.getActor(asset).agreesWith(SimulationData.AssetState.RETIRED, 1));
        assertEquals(4, saved.getActor(asset).history.size());
    }

    @Test
    public void localAccessIntelExpiresAndIsScopedToTheOriginalSiteAuthority() throws IOException {
        SimulationData data = open();
        data.registerSite(site(site, 0));
        data.registerSite(site(asset, 1));
        OperationRecord notice = data.recordAccessNotice(site, player, SiteAction.USE_TILE, shortNoticeProfile(), 1000);
        SimulationData saved = open();
        assertEquals(notice.id, saved.localAccessIntel(site, player, 1050).get(0).id);
        assertTrue(saved.localAccessIntel(asset, player, 1050).isEmpty());
        assertTrue(saved.localAccessIntel(site, contract, 1050).isEmpty());
        assertTrue(saved.localAccessIntel(site, player, 1100).isEmpty());
        saved.transferSite(site, "rdp:rpuc", "rdp:civilian_settlements", 1060);
        assertTrue(open().localAccessIntel(site, player, 1060).isEmpty());
        saved.transferSite(site, "rdp:civilian_settlements", "rdp:rpuc", 1070);
        assertTrue(open().localAccessIntel(site, player, 1070).isEmpty());
    }

    @Test
    public void matchingPermitResolvesOnlyItsOwnVerifiedScopeAndPersistsAfterRevoke() throws IOException {
        SimulationData data = open();
        SimulationData.Site home = site(site, 0);
        data.registerSite(home);
        data.registerSite(site(asset, 1));
        UUID zone = data.registerZone(site, SimulationData.ZoneKind.STAFF,
                new SiteBounds(0, home.bounds.min, home.bounds.min));
        V3Profile profile = shortNoticeProfile();
        OperationRecord denied = data.recordAccessNotice(site, player, SiteAction.USE_TILE, zone, true, profile, 1000);
        data.recordAccessNotice(asset, player, SiteAction.USE_TILE, null, false, profile, 1000);
        data.setSiteGrant(site, player, SiteAction.USE_TILE, null, true);
        data.setSiteGrant(site, player, SiteAction.BREAK_BLOCK, zone, true);
        assertEquals(denied.id, data.localAccessIntel(site, player, 1050).get(0).id);
        data.setSiteGrant(site, player, SiteAction.USE_TILE, zone, true);
        data.setSiteGrant(site, player, SiteAction.USE_TILE, zone, false);
        data.setSiteGrant(asset, player, SiteAction.USE_TILE, null, true);

        SimulationData reopened = open();
        assertTrue(reopened.localAccessIntel(site, player, 1050).isEmpty());
        assertEquals(denied.id, reopened.permittedAccessIntel(site, player, 1050).get(0).id);
        assertEquals(1, reopened.localAccessIntel(asset, player, 1050).size());
        assertTrue(reopened.permittedAccessIntel(asset, player, 1050).isEmpty());
        assertTrue(reopened.permittedAccessIntel(site, contract, 1050).isEmpty());
    }

    @Test
    public void verifiedRestrictedAccessDeduplicatesByPlayerAndActionAndPersistsReputationStages() throws IOException {
        SimulationData data = open();
        data.registerSite(site(site, 0));
        V3Profile profile = shortNoticeProfile();

        OperationRecord first = data.recordAccessNotice(site, player, SiteAction.USE_TILE,
                null, true, profile, 1000);
        assertNotNull(first);
        assertEquals(-5, data.getStanding(player, "rdp:rpuc").reputation);
        Path changedPolicyFile = world.newFile("changed-policy.json").toPath();
        Files.write(changedPolicyFile, ("{\"schema_version\":3,\"profile\":\"changed-policy\","
                + "\"notice_cooldown_ticks\":200,\"notice_lifetime_ticks\":100}")
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        V3Profile changedPolicy = V3Profile.load(changedPolicyFile);
        assertNull(data.recordAccessNotice(site, player, SiteAction.USE_TILE,
                null, true, changedPolicy, 1001));
        assertNotNull(data.recordAccessNotice(site, contract, SiteAction.USE_TILE,
                null, true, profile, 1001));
        assertNotNull(data.recordAccessNotice(site, player, SiteAction.BREAK_BLOCK,
                null, true, profile, 1001));
        assertEquals(-10, data.getStanding(player, "rdp:rpuc").reputation);

        OperationRecord nonPermitDenial = data.recordAccessNotice(site, player, SiteAction.USE_TILE,
                null, false, profile, 1001);
        assertNotNull(nonPermitDenial);
        assertEquals(-10, data.getStanding(player, "rdp:rpuc").reputation);
        SimulationData reopened = open();
        assertEquals(-10, reopened.getStanding(player, "rdp:rpuc").reputation);
        assertEquals(2, reopened.getPlayerIncidents(player, "rdp:rpuc").size());
        assertEquals(1, reopened.getPlayerIncidents(contract, "rdp:rpuc").size());
        assertEquals(first.id, reopened.getPlayerIncident(first.id).id);
        assertEquals(profile.revision, reopened.getPlayerIncident(first.id).policyRevision);
        assertNull(reopened.getPlayerIncident(nonPermitDenial.id));
        assertEquals(V3Profile.PlayerEscalation.NONE, profile.sites.escalationFor(-19));
        assertEquals(V3Profile.PlayerEscalation.WATCH, profile.sites.escalationFor(-20));
        assertEquals(V3Profile.PlayerEscalation.HOSTILE, profile.sites.escalationFor(-50));
        assertEquals(V3Profile.PlayerEscalation.WAR, profile.sites.escalationFor(-80));
        assertTrue(profile.sites.playerAccessIncidents);
    }

    @Test
    public void profileCanDisableAccessEscalationAndConfigureThresholds() throws IOException {
        Path profileFile = world.newFile("custom-escalation.json").toPath();
        Files.write(profileFile, ("{\"schema_version\":3,\"profile\":\"custom-escalation\","
                + "\"notice_cooldown_ticks\":200,\"notice_lifetime_ticks\":100,\"sites\":{"
                + "\"player_access_incidents\":false,\"access_incident_reputation_penalty\":-8,"
                + "\"escalation_watch_reputation\":-10,\"escalation_hostile_reputation\":-30,"
                + "\"escalation_war_reputation\":-70}}")
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        V3Profile profile = V3Profile.load(profileFile);
        assertFalse(profile.sites.playerAccessIncidents);
        assertEquals(V3Profile.PlayerEscalation.WATCH, profile.sites.escalationFor(-10));
        assertEquals(V3Profile.PlayerEscalation.HOSTILE, profile.sites.escalationFor(-30));
        assertEquals(V3Profile.PlayerEscalation.WAR, profile.sites.escalationFor(-70));

        SimulationData data = open();
        data.registerSite(site(site, 0));
        assertNotNull(data.recordAccessNotice(site, player, SiteAction.USE_TILE,
                null, true, profile, 1000));
        assertEquals(0, data.getStanding(player, "rdp:rpuc").reputation);
        assertTrue(open().getPlayerIncidents(player, "rdp:rpuc").isEmpty());

        Files.write(profileFile, ("{\"schema_version\":3,\"profile\":\"custom-escalation\","
                + "\"notice_cooldown_ticks\":200,\"notice_lifetime_ticks\":100,\"sites\":{"
                + "\"escalation_watch_reputation\":-30,\"escalation_hostile_reputation\":-20,"
                + "\"escalation_war_reputation\":-70}}")
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        try {
            V3Profile.load(profileFile);
            fail("Expected escalation threshold order to be validated");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("thresholds"));
        }
    }

    @Test
    public void balancedPostHarvestProfileConfiguresStagedAccessEscalation() throws IOException {
        V3Profile profile = V3Profile.load(java.nio.file.Paths.get(
                "config", "v3-profiles", "balanced-post-harvest.json"));

        assertNotNull(profile);
        assertTrue(profile.sites.playerAccessIncidents);
        assertEquals(-5, profile.sites.accessIncidentReputationPenalty);
        assertEquals(V3Profile.PlayerEscalation.WATCH, profile.sites.escalationFor(-20));
        assertEquals(V3Profile.PlayerEscalation.HOSTILE, profile.sites.escalationFor(-50));
        assertEquals(V3Profile.PlayerEscalation.WAR, profile.sites.escalationFor(-80));
        assertTrue(profile.sites.nativeDefense);
        assertTrue(profile.sites.nuclearEscalation);
    }

    @Test
    public void unauthorizedSiteEntryIsBoundedToCapturedSiteOwnerAndPersistsPosition() throws IOException {
        SimulationData data = open();
        SimulationData.Site home = site(site, 0);
        data.registerSite(home);
        V3Profile profile = shortNoticeProfile();
        BlockPos entered = new BlockPos(0, 64, 0);

        assertNull(data.recordUnauthorizedEntry(player, site, 1, home.owner, entered, profile, 1000));
        assertNull(data.recordUnauthorizedEntry(player, site, 0, "rdp:chaos_insurgency",
                entered, profile, 1000));
        PlayerIncident incident = data.recordUnauthorizedEntry(player, site, 0, home.owner,
                entered, profile, 1000);
        assertNotNull(incident);
        assertEquals(PlayerIncident.Kind.UNAUTHORIZED_ENTRY, incident.kind);
        assertEquals(SiteAction.ENTER_SITE, incident.action);
        assertEquals(entered, incident.position);
        assertEquals(-5, data.getStanding(player, home.owner).reputation);
        assertNull(data.recordUnauthorizedEntry(player, site, 0, home.owner, entered, profile, 1001));
        try {
            data.recordUnauthorizedEntry(contract, site, 0, home.owner,
                    new BlockPos(1000, 64, 1000), profile, 1001);
            fail("Expected an entry position outside registered site bounds to be rejected");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("inside"));
        }

        SimulationData reopened = open();
        PlayerIncident saved = reopened.getPlayerIncident(incident.id);
        assertNotNull(saved);
        assertEquals(entered, saved.position);
        assertEquals(profile.revision, saved.policyRevision);
        assertEquals(1, reopened.getPlayerIncidents(player, home.owner).size());
        assertEquals(-5, reopened.getStanding(player, home.owner).reputation);
    }

    @Test
    public void freshSevereEvidenceDeclaresWarAfterPersistedWarningAndCeasefireStopsResponses() throws IOException {
        SimulationData data = open();
        SimulationData.Site home = site(site, 0);
        data.registerSite(home);
        V3Profile profile = shortNoticeProfile();
        BlockPos position = new BlockPos(-1, 64, -1);
        for (int i = 1; i <= 16; i++) {
            assertNotNull(data.recordUnauthorizedEntry(player, site, 0, home.owner, position, profile, i * 200));
        }
        assertEquals(Conflict.PEACE, data.playerConflict(player, home.owner).status);
        PlayerIncident incident = data.recordHostileDamage(player, site, 0, home.owner, position, profile, 3400);
        assertNotNull(incident);
        assertNull(data.recordHostileDamage(player, site, 0, home.owner, position, profile, 3401));
        SimulationData reopened = open();
        long due = 3400 + profile.sites.warWarningTicks;
        SimulationData.ConflictRecord warning = reopened.dueWarWarning(due);
        assertEquals(incident.id, warning.evidence);
        assertEquals(Conflict.INCIDENT_REVIEW, warning.status);
        assertNull(reopened.dueWarWarning(due - 1));
        assertTrue(reopened.resolveWarWarning(warning, profile, true, due));
        assertEquals(Conflict.WAR, reopened.playerConflict(player, home.owner).status);
        assertEquals(Conflict.PEACE, reopened.playerConflict(player, "rdp:chaos_insurgency").status);
        assertEquals(Conflict.PEACE, reopened.playerConflict(contract, home.owner).status);
        OperationRecord response = reopened.preparePlayerResponse(incident.id, due);
        assertNotNull(response);
        try {
            reopened.setPlayerConflict(player, home.owner, Conflict.CEASEFIRE_PENDING, warning.revision, "server", due);
            fail("stale revision accepted");
        } catch (IllegalArgumentException expected) {
            assertEquals("STALE_CONFLICT_REVISION", expected.getMessage());
        }
        long ceasefire = reopened.setPlayerConflict(player, home.owner, Conflict.CEASEFIRE_PENDING,
                warning.revision + 1, "server", due + 1);
        assertEquals(OperationRecord.Phase.CANCELLED, reopened.getOperation(response.id).phase);
        reopened.setPlayerConflict(player, home.owner, Conflict.TRUCE, ceasefire, "server", due + 2);
        assertEquals(Conflict.TRUCE, open().playerConflict(player, home.owner).status);
    }

    @Test
    public void playerResponseDispatchIsFencedAcrossReopenAndExpiresWithoutClaimingAnOutcome() throws IOException {
        SimulationData data = open();
        SimulationData.Site home = site(site, 0);
        data.registerSite(home);
        V3Profile profile = shortNoticeProfile();
        BlockPos position = new BlockPos(0, 64, 0);
        PlayerIncident incident = data.recordUnauthorizedEntry(player, site, 0, home.owner, position, profile, 1000);
        PlayerIncident other = data.recordUnauthorizedEntry(contract, site, 0, home.owner, position, profile, 1000);
        OperationRecord prepared = data.preparePlayerResponse(incident.id, 1001);
        assertNotNull(prepared);
        assertEquals(OperationRecord.Phase.MATERIALIZING, prepared.phase);
        assertEquals(incident.id, prepared.sourceId);

        SimulationData reopened = open();
        assertNull(reopened.preparePlayerResponse(incident.id, 1002));
        assertNull(reopened.preparePlayerResponse(other.id, 1002));
        assertTrue(reopened.recordPlayerResponseDispatch(prepared.id, 1002, true));
        assertFalse(reopened.recordPlayerResponseDispatch(prepared.id, 1003, true));
        assertEquals(OperationRecord.Phase.ACTIVE, reopened.getOperation(prepared.id).phase);
        assertFalse(reopened.expirePlayerResponses(prepared.deadline - 1));
        assertTrue(reopened.expirePlayerResponses(prepared.deadline));

        SimulationData expired = open();
        assertEquals(OperationRecord.Phase.EXPIRED, expired.getOperation(prepared.id).phase);
        assertEquals("provider_outcome_unverified", expired.getOperation(prepared.id).reason);
        assertNull(expired.preparePlayerResponse(incident.id, prepared.deadline));
        OperationRecord next = expired.preparePlayerResponse(other.id, prepared.deadline);
        assertNotNull(next);
        assertTrue(expired.transferSite(site, home.owner, "rdp:chaos_insurgency", prepared.deadline + 1));
        assertEquals(OperationRecord.Phase.CANCELLED, expired.getOperation(next.id).phase);
        assertFalse(expired.expirePlayerResponses(next.deadline));
    }

    @Test
    public void unauthorizedResourceExtractionPersistsAndDeduplicatesWithinTheConfiguredWindow()
            throws IOException {
        SimulationData data = open();
        SimulationData.Site home = site(site, 0);
        data.registerSite(home);
        V3Profile profile = shortNoticeProfile();
        BlockPos extracted = new BlockPos(-1, 64, -1);

        assertNull(data.recordUnauthorizedExtraction(player, site, 1, extracted, profile, 1000));
        PlayerIncident incident = data.recordUnauthorizedExtraction(player, site, 0, extracted, profile, 1000);
        assertNotNull(incident);
        assertEquals(PlayerIncident.Kind.UNAUTHORIZED_EXTRACTION, incident.kind);
        assertEquals(SiteAction.EXTRACT_RESOURCE, incident.action);
        assertEquals(extracted, incident.position);
        assertEquals(-5, data.getStanding(player, home.owner).reputation);
        assertNull(data.recordUnauthorizedExtraction(player, site, 0, extracted, profile, 1001));

        SimulationData reopened = open();
        PlayerIncident saved = reopened.getPlayerIncident(incident.id);
        assertNotNull(saved);
        assertEquals(PlayerIncident.Kind.UNAUTHORIZED_EXTRACTION, saved.kind);
        assertEquals(extracted, saved.position);
        assertEquals(1, reopened.getPlayerIncidents(player, home.owner).size());
        assertEquals(-5, reopened.getStanding(player, home.owner).reputation);
    }

    @Test
    public void maintenanceExperienceUsesDistinctLocalOutcomesAndRecoversFromCorruptPolicyData() throws IOException {
        SimulationData data = open();
        data.registerSite(site(site, 0));
        data.registerSite(site(asset, 1));
        for (int i = 1; i <= 3; i++) {
            UUID damage = new UUID(40, i);
            long now = 1000L * i;
            assertTrue(data.applySiteIncident(damage, site, SimulationData.SiteCondition.DAMAGED, 0, now));
            assertFalse(data.applySiteIncident(damage, site, SimulationData.SiteCondition.DAMAGED, 0, now));
            assertTrue(data.applySiteIncident(new UUID(41, i), site, SimulationData.SiteCondition.DAMAGED, 0, now));
            if (i < 3) {
                data.applySiteIncident(new UUID(42, i), site, SimulationData.SiteCondition.RESTORED, 0, now + 1);
            }
        }
        SimulationData reopened = open();
        FactionExperienceLedger policy = reopened.getSiteExperience(site);
        assertEquals(450, policy.weightAt(3000));
        assertEquals(100, policy.extraDutyTicks(3000));
        assertEquals(3, policy.describeEvidence().size());
        assertEquals(FactionExperienceLedger.BASELINE, policy.weightAt(243_000));
        assertNull(reopened.getSiteExperience(asset));

        NBTTagCompound snapshot = file().read();
        NBTTagCompound invalid = snapshot.copy();
        invalid.getTagList("SiteExperience", 10).getCompoundTagAt(0).setInteger("Weight", 9001);
        file().replace(invalid);
        assertNull(open().getSiteExperience(site));
        assertEquals(SimulationData.SiteCondition.DAMAGED, open().getSite(site).condition);

        file().replace(snapshot);
        SimulationData restored = open();
        assertEquals(policy.describe(3000), restored.getSiteExperience(site).describe(3000));
        assertTrue(restored.transferSite(site, "rdp:rpuc", "rdp:civilian_settlements", 3100));
        assertTrue(restored.transferSite(site, "rdp:civilian_settlements", "rdp:rpuc", 3200));
        assertNull(open().getSiteExperience(site));
    }

    private V3Profile shortNoticeProfile() throws IOException {
        Path profilePath = world.getRoot().toPath().resolve("profile.json");
        Files.write(profilePath, ("{\"schema_version\":3,\"profile\":\"balanced-post-harvest\","
                + "\"notice_cooldown_ticks\":200,\"notice_lifetime_ticks\":100}")
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        return V3Profile.load(profilePath);
    }

    private SpawnProvenance provenance(UUID receipt, String nativeClass) {
        return new SpawnProvenance(receipt, player, nativeClass,
                "0000000000000000000000000000000000000000000000000000000000000000");
    }

    private DurableSimulationFile file() {
        return new DurableSimulationFile(world.getRoot().toPath());
    }

    private SimulationData.Site site(UUID id, int dimension) {
        return new SimulationData.Site(id, new SiteBounds(dimension,
                new BlockPos(-17, 60, -17), new BlockPos(0, 70, 0)), "rpuc_forward_base", "rdp:rpuc", 10);
    }
}
