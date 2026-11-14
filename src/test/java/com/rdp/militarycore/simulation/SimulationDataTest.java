package com.rdp.militarycore.simulation;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import com.rdp.militarycore.ai.actor.SpawnProvenance;
import com.rdp.militarycore.ai.squad.SquadRecord;
import com.rdp.militarycore.faction.FactionRelation;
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
import java.util.UUID;

import static org.junit.Assert.*;

public class SimulationDataTest {
    @Rule public TemporaryFolder world = new TemporaryFolder();
    private final UUID site = new UUID(0, 1);
    private final UUID asset = new UUID(0, 2);
    private final UUID player = new UUID(0, 3);
    private final UUID contract = new UUID(0, 4);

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
        Path snapshot = world.getRoot().toPath().resolve("data").resolve("rdp_military_core_v3.dat");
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
        assertEquals("rdp:rpuc", data.getAsset(asset).owner);
        assertEquals(player, data.getAsset(asset).operator);
        assertNull(data.getAsset(contract));
        assertNull(data.recordAccessNotice(site, player, SiteAction.USE_TILE, profile, 124L));
        assertEquals(OperationRecord.Phase.COMPLETED, data.getOperation(notice.id).phase);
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
        assertTrue(data.getReadError().contains("rdp_military_core_v3.dat"));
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
        Files.move(directory.resolve("rdp_military_core_v3.dat"), oldFile);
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

    private SimulationData open() {
        return new SimulationData(file());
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
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        assertEquals(77, loader.reload().missions.get("rpuc_site_inspection").creditReward);
        data = open();
        assertEquals(accepted.id, data.currentMission(player).id);
        assertEquals(MissionContract.Phase.INSPECTED, data.currentMission(player).phase);
        assertEquals(MissionContract.Phase.COMPLETED,
                data.progressMission(player, site, 14, MissionContract.Phase.COMPLETED).phase);
        data = open();
        assertNull(data.currentMission(player));
        assertEquals(3, data.getStanding(player, "rdp:rpuc").credits);
        assertFalse(data.offersMission(player, data.getSite(site), config, "rpuc_site_inspection", 15));
        assertTrue(data.offersMission(player, data.getSite(site), config, "rpuc_site_inspection", 12_014));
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
        Path profilePath = world.getRoot().toPath().resolve("profile.json");
        Files.write(profilePath, ("{\"schema_version\":3,\"profile\":\"balanced-post-harvest\","
                + "\"notice_cooldown_ticks\":200,\"notice_lifetime_ticks\":100}")
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        OperationRecord notice = data.recordAccessNotice(site, player, SiteAction.USE_TILE,
                V3Profile.load(profilePath), 1000);
        SimulationData saved = open();
        assertEquals(notice.id, saved.localAccessIntel(site, player, 1050).get(0).id);
        assertTrue(saved.localAccessIntel(asset, player, 1050).isEmpty());
        assertTrue(saved.localAccessIntel(site, contract, 1050).isEmpty());
        assertTrue(saved.localAccessIntel(site, player, 1100).isEmpty());
        saved.transferSite(site, "rdp:rpuc", "rdp:civilian_settlements", 1060);
        assertTrue(open().localAccessIntel(site, player, 1060).isEmpty());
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
