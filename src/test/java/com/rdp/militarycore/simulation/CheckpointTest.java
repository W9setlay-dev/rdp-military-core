package com.rdp.militarycore.simulation;

import com.rdp.militarycore.ai.actor.SpawnProvenance;
import com.rdp.militarycore.claims.SiteAction;
import com.rdp.militarycore.faction.FactionRelation;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.util.UUID;

import static com.rdp.militarycore.simulation.CheckpointRecord.Phase.*;
import static org.junit.Assert.*;

public class CheckpointTest {
    private static final String DEFENSE = "rdp:rduc";
    private static final String CHALLENGE = "rdp:chaos_insurgency";
    private static final String REVISION = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";

    @Rule public TemporaryFolder world = new TemporaryFolder();

    private final UUID target = UUID.randomUUID();
    private final UUID defenseHome = UUID.randomUUID();
    private final UUID challengeHome = UUID.randomUUID();
    private final UUID defense = UUID.randomUUID();
    private final UUID challenge = UUID.randomUUID();
    private final UUID officer = UUID.randomUUID();
    private final UUID challenger = UUID.randomUUID();
    private final UUID permit = UUID.randomUUID();
    private long now = 100;

    @Test
    public void defenseArmingPersistsAndOwnershipTransferClearsIt() throws Exception {
        SimulationData data = open();
        register(data, target, -8, DEFENSE, 3);
        assertFalse(data.getSite(target).defenseArmed);
        assertFalse(data.setSiteDefenseArmed(target, CHALLENGE, true));
        assertTrue(data.setSiteDefenseArmed(target, DEFENSE, true));

        data = open();
        assertTrue(data.getSite(target).defenseArmed);
        assertTrue(data.transferSite(target, DEFENSE, CHALLENGE, now));
        data = open();
        assertEquals(CHALLENGE, data.getSite(target).owner);
        assertFalse(data.getSite(target).defenseArmed);
        assertFalse(data.setSiteDefenseArmed(target, DEFENSE, true));
        assertTrue(data.setSiteDefenseArmed(target, CHALLENGE, true));
        assertTrue(data.setSiteDefenseArmed(target, CHALLENGE, false));
        assertFalse(open().getSite(target).defenseArmed);
    }

    @Test
    public void captureAndSupplySettlementSurviveReopen() throws Exception {
        SimulationData data = open();
        setup(data);
        assertTrue(advance(data, ENGAGING));
        assertEquals(0, data.getSite(defenseHome).stock);
        assertEquals(3, data.getSite(challengeHome).stock);
        assertFalse(advance(data, CAPTURED));
        assertFalse(data.stageCheckpoint(get(data)));
        assertThrows(IllegalArgumentException.class, () -> data.setSquadMember(defense, officer, false));

        acknowledge(data, true);
        acknowledge(data, false);
        TerritoryRegistry territory = new TerritoryRegistry(TerritoryRegistry.DATA_NAME);
        assertEquals(TerritoryRegistry.CaptureResult.INVALID, territory.recordCapture(0, data, get(data)));
        assertNull(territory.ownerAt(0, new BlockPos(0, 64, 0)));
        CheckpointReport report = new CheckpointReport(UUID.randomUUID(), challenger, officer,
                new BlockPos(0, 64, 0), now, now + 1, CheckpointReport.Channel.DIRECT_RADIO, -1, null);
        now += 2;
        assertTrue(data.recordCheckpointContact(get(data), report, now));
        assertFalse(data.recordCheckpointContact(get(data), report, now));
        assertTrue(advance(data, WITHDRAWING));
        assertFalse(data.acknowledgeCheckpointOrder(get(data), get(data).challengeOrder, officer,
                CheckpointReport.Channel.DIRECT_RADIO, ++now));

        acknowledge(data, true);
        CheckpointRecord before = get(data);
        assertTrue(advance(data, CAPTURED));
        assertFalse(data.advanceCheckpoint(before, CAPTURED, ++now, "replay", "hold"));
        SimulationData reopened = open();
        CheckpointRecord captured = get(reopened);
        assertEquals(CAPTURED, captured.phase);
        assertNotNull(captured.handover);
        assertEquals(TerritoryRegistry.CaptureResult.CREATED, territory.recordCapture(0, reopened, captured));
        assertEquals(CHALLENGE, territory.ownerAt(0, captured.objective));
        assertEquals(CHALLENGE, territory.ownerAt(0, new BlockPos(-1, 64, 0)));
        assertEquals(CHALLENGE, territory.ownerAt(0, new BlockPos(0, 64, -1)));
        assertEquals(CHALLENGE, territory.ownerAt(0, new BlockPos(-1, 64, -1)));
        assertEquals(TerritoryRegistry.CaptureResult.REPLAYED, territory.recordCapture(0, reopened, captured));
        NBTTagCompound territorySnapshot = territory.writeToNBT(new NBTTagCompound());
        TerritoryRegistry restoredTerritory = new TerritoryRegistry(TerritoryRegistry.DATA_NAME);
        restoredTerritory.readFromNBT(territorySnapshot);
        assertEquals(CHALLENGE, restoredTerritory.ownerAt(0, captured.objective));
        BlockPos high = new BlockPos(-1, 200, -1);
        SiteBounds footprint = new SiteBounds(0, high, high);
        assertTrue(restoredTerritory.intersectsForeignClaim(footprint, DEFENSE));
        assertFalse(restoredTerritory.intersectsForeignClaim(footprint, CHALLENGE));
        assertFalse(restoredTerritory.intersectsForeignClaim(new SiteBounds(2, high, high), null));

        NBTTagList legacyRows = new NBTTagList();
        NBTTagList currentRows = territorySnapshot.getTagList("ChunkClaims", 10);
        for (int i = 0; i < currentRows.tagCount(); i++) {
            NBTTagCompound row = currentRows.getCompoundTagAt(i);
            if (row.getInteger("ChunkX") == (captured.objective.getX() >> 4)
                    && row.getInteger("ChunkZ") == (captured.objective.getZ() >> 4)) {
                legacyRows.appendTag(row.copy());
                break;
            }
        }
        NBTTagCompound legacySnapshot = new NBTTagCompound();
        legacySnapshot.setInteger("SchemaVersion", 1);
        legacySnapshot.setTag("ChunkClaims", legacyRows);
        TerritoryRegistry legacyTerritory = new TerritoryRegistry(TerritoryRegistry.DATA_NAME);
        legacyTerritory.readFromNBT(legacySnapshot);
        assertEquals(TerritoryRegistry.CaptureResult.UPDATED,
                legacyTerritory.recordCapture(0, reopened, captured));
        assertEquals(CHALLENGE, legacyTerritory.ownerAt(0, new BlockPos(-1, 64, -1)));
        assertEquals(4, legacyTerritory.writeToNBT(new NBTTagCompound())
                .getTagList("ChunkClaims", 10).tagCount());

        NBTTagList sharedChunk = territorySnapshot.getTagList("ChunkClaims", 10);
        NBTTagCompound competingClaim = new NBTTagCompound();
        competingClaim.setUniqueId("Site", UUID.randomUUID());
        competingClaim.setUniqueId("Receipt", UUID.randomUUID());
        competingClaim.setInteger("Dimension", 0);
        competingClaim.setInteger("ChunkX", captured.objective.getX() >> 4);
        competingClaim.setInteger("ChunkZ", captured.objective.getZ() >> 4);
        competingClaim.setString("Owner", DEFENSE);
        sharedChunk.appendTag(competingClaim);
        TerritoryRegistry contestedTerritory = new TerritoryRegistry(TerritoryRegistry.DATA_NAME);
        contestedTerritory.readFromNBT(territorySnapshot);
        assertNull(contestedTerritory.ownerAt(0, captured.objective));
        assertFalse(captured.commissioned);
        assertFalse(reopened.serviceAvailable(target));
        assertEquals(report.id, captured.contact.id);
        assertEquals(report.observedAt, captured.contact.observedAt);
        assertNull(captured.contact.commandChannel);
        assertTrue(reopened.relayCheckpointReport(captured, captured.contact.atCommand(++now,
                CheckpointReport.Channel.COURIER), now));
        assertEquals(CHALLENGE, reopened.getSite(target).owner);
        assertFalse(reopened.hasSiteGrant(target, permit, SiteAction.USE_NETWORK));

        acknowledge(reopened, false);
        assertTrue(advance(reopened, COMMISSIONED));
        assertTrue(reopened.serviceAvailable(target));
        assertTrue(advance(reopened, COLLECTING));
        assertEquals(2, reopened.getSite(challengeHome).stock);
        acknowledge(reopened, false);
        assertTrue(advance(reopened, DELIVERING));
        assertTrue(advance(reopened, COMPLETE));
        assertFalse(advance(reopened, COMPLETE));

        SimulationData settled = open();
        CheckpointRecord finished = get(settled);
        assertEquals(1, settled.getSite(target).stock);
        assertEquals(2, settled.getSite(challengeHome).stock);
        assertEquals(captured.handover, finished.handover);
        assertTrue(finished.commissioned);
        assertEquals(CheckpointOrder.Phase.COMPLETED, finished.challengeOrder.phase);
        assertEquals(OperationRecord.Phase.COMPLETED, settled.getOperation(finished.operation(challengeHome).id).phase);
        assertEquals(OperationRecord.Phase.COMPLETED,
                settled.getOperation(finished.resupply(challengeHome, finished.createdAt).id).phase);
        assertTrue(settled.transferSite(target, CHALLENGE, DEFENSE, ++now));
        assertEquals(TerritoryRegistry.CaptureResult.INVALID, territory.recordCapture(0, settled, get(settled)));
        assertEquals(CHALLENGE, territory.ownerAt(0, captured.objective));
    }

    @Test
    public void recurringCheckpointArchivesCaptureAndReservesFreshOrdersAfterReopen() throws Exception {
        SimulationData data = open();
        setup(data, true);
        CheckpointRecord planned = get(data);
        assertEquals(OperationRecord.Phase.PROPOSED, data.getOperation(planned.operation(challengeHome).id).phase);
        assertTrue(advance(data, ENGAGING));
        UUID firstChallengerOrder = get(data).challengeOrder.id;
        acknowledge(data, true);
        acknowledge(data, false);
        CheckpointReport report = new CheckpointReport(UUID.randomUUID(), challenger, officer,
                planned.objective, now, now, CheckpointReport.Channel.FACE_TO_FACE, -1, null);
        assertTrue(data.recordCheckpointContact(get(data), report, ++now));
        assertTrue(advance(data, WITHDRAWING));
        acknowledge(data, true);
        assertTrue(advance(data, CAPTURED));
        acknowledge(data, false);
        assertTrue(advance(data, COMMISSIONED));
        assertTrue(advance(data, INTERRUPTED));
        CheckpointRecord first = get(data);
        assertFalse(data.rearmCheckpoint(first, now + CheckpointRecord.REARM_TICKS - 1, REVISION));
        now += CheckpointRecord.REARM_TICKS;
        assertFalse(data.rearmCheckpoint(first, now, REVISION)); // Original defenders have no reserve.
        assertTrue(data.recordSiteSupply(UUID.randomUUID(), defenseHome, permit, 1));
        data.setRelation(DEFENSE, CHALLENGE, FactionRelation.NEUTRAL);
        assertFalse(data.rearmCheckpoint(first, now, REVISION));
        data.setRelation(DEFENSE, CHALLENGE, FactionRelation.HOSTILE);
        assertTrue(data.rearmCheckpoint(first, now, REVISION));
        assertFalse(data.rearmCheckpoint(first, now, REVISION));

        SimulationData reopened = open();
        CheckpointRecord second = get(reopened);
        assertEquals(PLANNING, second.phase);
        assertEquals(challenge, second.defender);
        assertEquals(defense, second.challenger);
        assertEquals(first.challengePost, second.defensePost);
        assertNotEquals(first.encounterId(), second.encounterId());
        assertEquals(first.handover, reopened.checkpointHistory(target).get(0).handover);
        assertTrue(reopened.serviceAvailable(target));
        assertEquals(CHALLENGE, reopened.getSite(target).owner);
        assertEquals(OperationRecord.Phase.PROPOSED, reopened.getOperation(second.operation(defenseHome).id).phase);
        assertTrue(advance(reopened, ENGAGING));
        assertNotEquals(firstChallengerOrder, get(reopened).defenseOrder.id);
        assertEquals(0, reopened.getSite(defenseHome).stock);
        assertEquals(2, reopened.getSite(challengeHome).stock);
    }

    @Test
    public void interruptedProposalDoesNotDebitStockAndCanBeDisarmed() throws Exception {
        SimulationData data = open();
        setup(data, true);
        CheckpointRecord initial = get(data);
        assertFalse(data.disarmCheckpoint(target));
        assertTrue(advance(data, INTERRUPTED));
        assertTrue(data.disarmCheckpoint(target));
        SimulationData reopened = open();
        assertFalse(get(reopened).recurring);
        assertFalse(reopened.rearmCheckpoint(get(reopened), now + CheckpointRecord.REARM_TICKS, REVISION));
        assertEquals(1, reopened.getSite(defenseHome).stock);
        assertEquals(4, reopened.getSite(challengeHome).stock);
        assertEquals(OperationRecord.Phase.CANCELLED, reopened.getOperation(initial.operation(challengeHome).id).phase);
    }

    @Test
    public void expiredOrSupersededOrderCannotBeStarted() throws Exception {
        SimulationData data = open();
        setup(data);
        assertTrue(advance(data, ENGAGING));
        CheckpointRecord stale = get(data);
        CheckpointOrder order = stale.defenseOrder;
        assertTrue(data.acknowledgeCheckpointOrder(stale, order, officer, CheckpointReport.Channel.FACE_TO_FACE, ++now));
        assertFalse(data.acknowledgeCheckpointOrder(get(data), order, officer, CheckpointReport.Channel.FACE_TO_FACE, ++now));
        assertThrows(IllegalArgumentException.class, () -> data.acknowledgeCheckpointOrder(get(data),
                get(data).defenseOrder, officer, CheckpointReport.Channel.FACE_TO_FACE, order.expires));
        now = order.expires;
        assertTrue(advance(data, INTERRUPTED));
        assertEquals(OperationRecord.Phase.EXPIRED, open().getOperation(stale.operation(challengeHome).id).phase);
    }

    @Test
    public void staleReportCannotTriggerWithdrawalOrReachCommand() throws Exception {
        SimulationData data = open();
        setup(data);
        assertTrue(advance(data, ENGAGING));
        acknowledge(data, true);
        acknowledge(data, false);
        CheckpointReport report = new CheckpointReport(UUID.randomUUID(), challenger, officer,
                new BlockPos(0, 64, 0), now, now, CheckpointReport.Channel.FACE_TO_FACE, -1, null);
        assertTrue(data.recordCheckpointContact(get(data), report, now));
        now += CheckpointReport.LIFETIME;
        CheckpointRecord current = get(data);
        assertFalse(data.relayCheckpointReport(current, report.atCommand(now, CheckpointReport.Channel.COURIER), now));
        assertFalse(advance(data, WITHDRAWING));
        assertEquals(ENGAGING, open().getCheckpoint(target).phase);
    }

    @Test
    public void capacityKeepsSeparateFactionStockAndConfirmedCommandAfterLocalLoss() throws Exception {
        SimulationData data = open();
        setup(data);
        assertTrue(data.applySiteIncident(UUID.randomUUID(), target, SimulationData.SiteCondition.DESTROYED, 0, ++now));
        SimulationData loaded = open();
        java.util.List<String> defenseCapacity = FactionCapacity.inspect(loaded, DEFENSE, now, officer::equals, id -> true);
        java.util.List<String> opposingCapacity = FactionCapacity.inspect(loaded, CHALLENGE, now, officer::equals, id -> true);
        assertTrue(defenseCapacity.get(0).contains("status ACTIVE"));
        assertTrue(defenseCapacity.get(1).contains("operating sites 1/2, serviceable ledger stock 1/1"));
        assertTrue(defenseCapacity.get(2).contains("officer present and uncommitted 0, committed 1"));
        assertTrue(opposingCapacity.get(1).contains("operating sites 1/1, serviceable ledger stock 4/4"));
        assertTrue(opposingCapacity.get(2).contains("unconfirmed 1"));
    }

    private void setup(SimulationData data) throws IOException {
        setup(data, false);
    }

    private void setup(SimulationData data, boolean recurring) throws IOException {
        register(data, defenseHome, -24, DEFENSE, 1);
        register(data, challengeHome, 8, CHALLENGE, 4);
        register(data, target, -8, DEFENSE, 0);
        data.setRelation(DEFENSE, CHALLENGE, FactionRelation.HOSTILE);
        data.createSquad(defense, defenseHome);
        data.createSquad(challenge, challengeHome);
        enroll(data, officer, defenseHome, defense, DEFENSE);
        enroll(data, challenger, challengeHome, challenge, CHALLENGE);
        assertTrue(data.setSiteGrant(target, permit, SiteAction.USE_NETWORK, true));
        assertTrue(data.stageCheckpoint(new CheckpointRecord(target, defense, challenge, 0,
                new BlockPos(0, 64, 0), new BlockPos(1, 63, 0),
                new BlockPos(-16, 64, 0), new BlockPos(16, 64, 0),
                "minecraft:gold_block", "minecraft:iron_block", REVISION, now, recurring)));
    }

    private void register(SimulationData data, UUID id, int x, String faction, int stock) throws IOException {
        data.registerSite(new SimulationData.Site(id,
                new SiteBounds(0, new BlockPos(x, 63, -5), new BlockPos(x + 15, 66, 5)),
                "rpuc_forward_base", faction, stock));
    }

    private void enroll(SimulationData data, UUID actor, UUID home, UUID squad, String faction) throws IOException {
        data.enrollActor(actor, home, 0, "customnpcs:customnpc", faction, "officer",
                new SpawnProvenance(UUID.randomUUID(), permit, "noppes.npcs.entity.EntityCustomNpc", REVISION));
        data.setSquadMember(squad, actor, true);
    }

    private void acknowledge(SimulationData data, boolean defending) throws IOException {
        for (int i = 0; i < 4; i++) {
            CheckpointRecord record = get(data);
            CheckpointOrder order = defending ? record.defenseOrder : record.challengeOrder;
            assertTrue(data.acknowledgeCheckpointOrder(record, order, defending ? officer : challenger,
                    CheckpointReport.Channel.FACE_TO_FACE, ++now));
        }
    }

    private CheckpointRecord get(SimulationData data) {
        return data.getCheckpoint(target);
    }

    private boolean advance(SimulationData data, CheckpointRecord.Phase phase) throws IOException {
        return data.advanceCheckpoint(get(data), phase, ++now, "observed", "hold");
    }

    private SimulationData open() {
        SimulationData data = new SimulationData(new DurableSimulationFile(world.getRoot().toPath()));
        assertNull(data.getReadError());
        return data;
    }
}
