package com.rdp.militarycore.simulation;

import net.minecraft.nbt.NBTTagCompound;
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
        assertTrue(data.releasePreparedFactoryRepair(site));
        assertFalse(data.releasePreparedFactoryRepair(site));
        assertEquals(2, open().getSite(site).stock);
        assertEquals(SiteRepair.Status.RESERVED, data.reserveFactoryRepair(site, player));

        String receipt = String.format("%064d", 7);
        data = open();
        assertEquals(SiteRepair.Phase.PREPARED, data.getSiteRepair(site).phase);
        assertTrue(data.markFactoryRepairSubmitted(site, 2));
        data = open();
        assertEquals(SiteRepair.Phase.SUBMITTED, data.getSiteRepair(site).phase);
        assertFalse(data.markFactoryRepairSubmitted(site, 3));
        assertFalse(data.releasePreparedFactoryRepair(site));
        assertTrue(data.observeFactoryRepair(site, receipt));
        data = open();
        assertEquals(SiteRepair.Phase.OBSERVED, data.getSiteRepair(site).phase);
        assertFalse(data.observeFactoryRepair(site, receipt));
        assertTrue(data.settleObservedFactoryRepair(site, 4));
        assertFalse(open().settleObservedFactoryRepair(site, 5));
        SimulationData reopened = open();
        assertEquals(receipt, reopened.getSiteRepair(site).receipt);
        assertEquals(1, reopened.getSite(site).stock);
        assertEquals(SimulationData.SiteCondition.RESTORED, reopened.getSite(site).condition);
        assertEquals(10, reopened.getSite(asset).stock);
        assertEquals(SimulationData.SiteCondition.PLACED, reopened.getSite(asset).condition);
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
        assertFalse(data.settleObservedFactoryRepair(site, 3));
        assertTrue(data.reviewFactoryRepair(site, "NATIVE_JOB_UNKNOWN"));
        data = open();
        assertEquals(SiteRepair.Phase.RECONCILE_NEEDED, data.getSiteRepair(site).phase);
        assertEquals("NATIVE_JOB_UNKNOWN", data.getSiteRepair(site).reason);
        assertFalse(data.markFactoryRepairSubmitted(site, 4));
        assertFalse(data.releasePreparedFactoryRepair(site));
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
        assertTrue(data.releasePreparedFactoryRepair(site));
        assertEquals(factory.stock, open().getSite(site).stock);
        assertEquals(0, open().getStanding(player, factory.owner).credits);
    }

    @Test
    public void legacyPendingRepairOpensWithNoNewDispatchAuthority() throws Exception {
        net.minecraft.nbt.NBTTagCompound legacy = new SiteRepair(player, null, "rdp:rpuc").write();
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
        assertTrue(reopened.observeFactoryRepair(site, String.format("%064d", 7)));
        assertTrue(open().settleObservedFactoryRepair(site, 4));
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
        assertEquals(12_010, data.currentMission(player).deadline);
        assertEquals(MissionContract.Phase.INSPECTED, data.currentMission(player).phase);
        assertEquals(MissionContract.Phase.COMPLETED,
                data.progressMission(player, site, 14, MissionContract.Phase.COMPLETED).phase);
        data = open();
        assertNull(data.currentMission(player));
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
        assertTrue(data.observeFactoryRepair(site, String.format("%064d", 9)));
        assertTrue(data.settleObservedFactoryRepair(site, 4));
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
        assertTrue(data.observeFactoryRepair(site, String.format("%064d", 10)));
        assertTrue(data.settleObservedFactoryRepair(site, 3));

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
        assertFalse(profile.sites.nuclearEscalation);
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
