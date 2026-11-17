package com.rdp.militarycore.simulation;

import net.minecraft.nbt.NBTTagCompound;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Orders keep one identity per operation, group and revision across retries. */
public final class CheckpointOrder {
    public enum Task { HOLD, CONTEST, WITHDRAW, COMMISSION_RELAY, RESUPPLY }
    public enum Phase { ISSUED, DELIVERED, ACKNOWLEDGED, ACCEPTED, STARTED, COMPLETED, INTERRUPTED }

    public final UUID id;
    public final UUID squad;
    public final UUID authority;
    public final int revision;
    public final Task task;
    public final Phase phase;
    public final long issuedAt;
    public final long expires;
    public final long changedAt;
    public final UUID officer;
    public final CheckpointReport.Channel channel;

    CheckpointOrder(UUID site, UUID squad, UUID authority, int revision, Task task, long now, long expires) {
        this(UUID.nameUUIDFromBytes((site + "/" + squad + "/" + revision).getBytes(StandardCharsets.UTF_8)),
                squad, authority, revision, task, Phase.ISSUED, now, expires, now, null, null);
    }

    private CheckpointOrder(UUID id, UUID squad, UUID authority, int revision, Task task, Phase phase,
                            long issuedAt, long expires, long changedAt, UUID officer, CheckpointReport.Channel channel) {
        if (revision < 1 || issuedAt < 0 || expires <= issuedAt || changedAt < issuedAt
                || (phase != Phase.ISSUED && (officer == null || channel == null))) {
            throw new IllegalArgumentException("Invalid checkpoint order");
        }
        this.id = id;
        this.squad = squad;
        this.authority = authority;
        this.revision = revision;
        this.task = task;
        this.phase = phase;
        this.issuedAt = issuedAt;
        this.expires = expires;
        this.changedAt = changedAt;
        this.officer = officer;
        this.channel = channel;
    }

    boolean started() {
        return phase == Phase.STARTED;
    }

    CheckpointOrder revise(UUID site, Task replacement, long now) {
        return new CheckpointOrder(site, squad, authority, revision + 1, replacement, now, expires);
    }

    CheckpointOrder advance(Phase next, UUID recipient, CheckpointReport.Channel delivery, long now) {
        if (now < changedAt || now >= expires || next.ordinal() != phase.ordinal() + 1
                || (phase != Phase.ISSUED && !officer.equals(recipient))) {
            throw new IllegalArgumentException("Expired, superseded or invalid order acknowledgement");
        }
        return new CheckpointOrder(id, squad, authority, revision, task, next, issuedAt, expires, now,
                recipient, phase == Phase.ISSUED ? delivery : channel);
    }

    NBTTagCompound write() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setUniqueId("Id", id);
        tag.setUniqueId("Squad", squad);
        tag.setUniqueId("Authority", authority);
        tag.setInteger("Revision", revision);
        tag.setString("Task", task.name());
        tag.setString("Phase", phase.name());
        tag.setLong("IssuedAt", issuedAt);
        tag.setLong("Expires", expires);
        tag.setLong("ChangedAt", changedAt);
        if (officer != null) tag.setUniqueId("Officer", officer);
        if (channel != null) tag.setString("Channel", channel.name());
        return tag;
    }

    static CheckpointOrder read(NBTTagCompound tag) {
        return new CheckpointOrder(SimulationData.requireUuid(tag, "Id"), SimulationData.requireUuid(tag, "Squad"),
                SimulationData.requireUuid(tag, "Authority"), SimulationData.requireInt(tag, "Revision"),
                Task.valueOf(tag.getString("Task")), Phase.valueOf(tag.getString("Phase")), tag.getLong("IssuedAt"),
                tag.getLong("Expires"), tag.getLong("ChangedAt"),
                tag.hasUniqueId("Officer") ? tag.getUniqueId("Officer") : null,
                tag.hasKey("Channel") ? CheckpointReport.Channel.valueOf(tag.getString("Channel")) : null);
    }

    @Override
    public String toString() {
        return id + " revision=" + revision + " " + task + " " + phase + " scope=" + squad
                + " authority=" + authority + " officer=" + officer + " channel=" + channel
                + " changed=" + changedAt + " expires=" + expires;
    }
}
