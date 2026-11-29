package com.rdp.militarycore.simulation;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** A bounded, authored operation and the decisions that survive a world restart. */
public final class CheckpointRecord {
    static final int LIMIT = 16;
    static final int HISTORY_LIMIT = 128;
    static final int REARM_TICKS = 6000;
    public static final int OCCUPATION_TICKS = 100;
    static final int PREPARATION_TICKS = 6000;
    static final int OPERATION_TICKS = 24000;
    static final int ORDER_STOCK = 1;

    public enum Phase {
        PLANNING, ENGAGING, WITHDRAWING, CAPTURED, COMMISSIONED, COLLECTING, DELIVERING, COMPLETE, INTERRUPTED;

        public boolean terminal() {
            return this == COMPLETE || this == INTERRUPTED;
        }
    }

    public final UUID site;
    public final UUID defender;
    public final UUID challenger;
    public final int dimension;
    public final BlockPos objective;
    public final BlockPos relay;
    public final BlockPos defensePost;
    public final BlockPos challengePost;
    public final String marker;
    public final String endpoint;
    public final String revision;
    public final long createdAt;
    public final long changedAt;
    public final long reviewAt;
    public final Phase phase;
    public final CheckpointOrder defenseOrder;
    public final CheckpointOrder challengeOrder;
    public final CheckpointReport contact;
    public final UUID handover;
    public final boolean commissioned;
    public final String reason;
    public final String alternative;
    public final boolean recurring;

    public CheckpointRecord(UUID site, UUID defender, UUID challenger, int dimension, BlockPos objective,
                            BlockPos relay, BlockPos defensePost, BlockPos challengePost,
                            String marker, String endpoint, String revision, long now) {
        this(site, defender, challenger, dimension, objective, relay, defensePost, challengePost,
                marker, endpoint, revision, now, false);
    }

    CheckpointRecord(UUID site, UUID defender, UUID challenger, int dimension, BlockPos objective,
                     BlockPos relay, BlockPos defensePost, BlockPos challengePost,
                     String marker, String endpoint, String revision, long now, boolean recurring) {
        this(site, defender, challenger, dimension, objective, relay, defensePost, challengePost,
                marker, endpoint, revision, now, now, now, Phase.PLANNING, null, null, null,
                null, false, "awaiting_local_readiness", "hold_at_home", recurring);
    }

    private CheckpointRecord(UUID site, UUID defender, UUID challenger, int dimension, BlockPos objective,
                             BlockPos relay, BlockPos defensePost, BlockPos challengePost, String marker,
                             String endpoint, String revision, long createdAt, long changedAt, long reviewAt,
                             Phase phase, CheckpointOrder defenseOrder, CheckpointOrder challengeOrder,
                             CheckpointReport contact, UUID handover, boolean commissioned, String reason,
                             String alternative, boolean recurring) {
        if (defender.equals(challenger) || !marker.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")
                || !endpoint.matches("[a-z0-9_.-]+:[a-z0-9_./-]+") || !revision.matches("[a-f0-9]{64}")
                || createdAt < 0 || changedAt < createdAt || reviewAt < changedAt
                || objective.distanceSq(relay) > 64 || objective.distanceSq(defensePost) > 4096
                || objective.distanceSq(challengePost) > 4096 || objective.distanceSq(defensePost) < 64
                || objective.distanceSq(challengePost) < 64
                || (defenseOrder != null && !defender.equals(defenseOrder.squad))
                || (challengeOrder != null && !challenger.equals(challengeOrder.squad))
                || (phase.ordinal() >= Phase.CAPTURED.ordinal() && phase != Phase.INTERRUPTED && handover == null)) {
            throw new IllegalArgumentException("Invalid checkpoint record");
        }
        this.site = site;
        this.defender = defender;
        this.challenger = challenger;
        this.dimension = dimension;
        this.objective = objective.toImmutable();
        this.relay = relay.toImmutable();
        this.defensePost = defensePost.toImmutable();
        this.challengePost = challengePost.toImmutable();
        this.marker = marker;
        this.endpoint = endpoint;
        this.revision = revision;
        this.createdAt = createdAt;
        this.changedAt = changedAt;
        this.reviewAt = reviewAt;
        this.phase = phase;
        this.defenseOrder = defenseOrder;
        this.challengeOrder = challengeOrder;
        this.contact = contact;
        this.handover = handover;
        this.commissioned = commissioned;
        this.reason = reason;
        this.alternative = alternative;
        this.recurring = recurring;
    }

    CheckpointRecord update(Phase next, long now, CheckpointOrder defense, CheckpointOrder challenge,
                            CheckpointReport report, UUID capture, String why, String rejected) {
        return new CheckpointRecord(site, defender, challenger, dimension, objective, relay, defensePost,
                challengePost, marker, endpoint, revision, createdAt, now, now + 20, next, defense, challenge,
                report, capture, commissioned || next == Phase.COMMISSIONED, why, rejected, recurring);
    }

    public UUID encounterId() {
        return UUID.nameUUIDFromBytes((site + "/checkpoint/" + createdAt).getBytes(StandardCharsets.UTF_8));
    }

    UUID orderScope() {
        return recurring ? encounterId() : site;
    }

    CheckpointRecord nextEncounter(long now, String currentRevision) {
        boolean reverse = handover != null;
        return new CheckpointRecord(site, reverse ? challenger : defender, reverse ? defender : challenger,
                dimension, objective, relay, reverse ? challengePost : defensePost,
                reverse ? defensePost : challengePost, marker, endpoint, currentRevision, now, true);
    }

    CheckpointRecord disarm() {
        return new CheckpointRecord(site, defender, challenger, dimension, objective, relay, defensePost,
                challengePost, marker, endpoint, revision, createdAt, changedAt, reviewAt, phase,
                defenseOrder, challengeOrder, contact, handover, commissioned, reason, alternative, false);
    }

    OperationRecord operation(UUID origin) {
        return new OperationRecord(encounterId(), "checkpoint_director", origin, "checkpoint", revision,
                dimension, createdAt, deadline());
    }

    OperationRecord resupply(UUID depot, long now) {
        return new OperationRecord(handover, "checkpoint_director", depot, "checkpoint_resupply", revision,
                dimension, now, deadline());
    }

    public long deadline() {
        return createdAt + OPERATION_TICKS;
    }

    public boolean involves(UUID squad) {
        return defender.equals(squad) || challenger.equals(squad);
    }

    public String describe() {
        return site + " " + phase + " " + reason + " alternative=" + alternative + " review=" + reviewAt
                + " config=" + revision + " encounter=" + encounterId() + " recurring=" + recurring
                + (handover == null ? "" : " handover=" + handover);
    }

    NBTTagCompound write() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setUniqueId("Site", site);
        tag.setUniqueId("Defender", defender);
        tag.setUniqueId("Challenger", challenger);
        tag.setInteger("Dimension", dimension);
        tag.setLong("Objective", objective.toLong());
        tag.setLong("Relay", relay.toLong());
        tag.setLong("DefensePost", defensePost.toLong());
        tag.setLong("ChallengePost", challengePost.toLong());
        tag.setString("Marker", marker);
        tag.setString("Endpoint", endpoint);
        tag.setString("Revision", revision);
        tag.setLong("CreatedAt", createdAt);
        tag.setLong("ChangedAt", changedAt);
        tag.setLong("ReviewAt", reviewAt);
        tag.setString("Phase", phase.name());
        tag.setString("Reason", reason);
        tag.setBoolean("Commissioned", commissioned);
        if (recurring) tag.setBoolean("Recurring", true);
        tag.setString("Alternative", alternative);
        if (defenseOrder != null) tag.setTag("DefenseOrder", defenseOrder.write());
        if (challengeOrder != null) tag.setTag("ChallengeOrder", challengeOrder.write());
        if (contact != null) tag.setTag("Contact", contact.write());
        if (handover != null) tag.setUniqueId("Handover", handover);
        return tag;
    }

    static CheckpointRecord read(NBTTagCompound tag) {
        for (String position : new String[]{"Objective", "Relay", "DefensePost", "ChallengePost"}) {
            if (!tag.hasKey(position, 4)) throw new IllegalArgumentException("Missing checkpoint position " + position);
        }
        return new CheckpointRecord(SimulationData.requireUuid(tag, "Site"),
                SimulationData.requireUuid(tag, "Defender"), SimulationData.requireUuid(tag, "Challenger"),
                SimulationData.requireInt(tag, "Dimension"), BlockPos.fromLong(tag.getLong("Objective")),
                BlockPos.fromLong(tag.getLong("Relay")), BlockPos.fromLong(tag.getLong("DefensePost")),
                BlockPos.fromLong(tag.getLong("ChallengePost")), tag.getString("Marker"), tag.getString("Endpoint"),
                tag.getString("Revision"), tag.getLong("CreatedAt"), tag.getLong("ChangedAt"),
                tag.getLong("ReviewAt"), Phase.valueOf(tag.getString("Phase")),
                tag.hasKey("DefenseOrder") ? CheckpointOrder.read(tag.getCompoundTag("DefenseOrder")) : null,
                tag.hasKey("ChallengeOrder") ? CheckpointOrder.read(tag.getCompoundTag("ChallengeOrder")) : null,
                tag.hasKey("Contact") ? CheckpointReport.read(tag.getCompoundTag("Contact")) : null,
                tag.hasUniqueId("Handover") ? tag.getUniqueId("Handover") : null, tag.getBoolean("Commissioned"),
                tag.getString("Reason"), tag.getString("Alternative"), tag.getBoolean("Recurring"));
    }
}
