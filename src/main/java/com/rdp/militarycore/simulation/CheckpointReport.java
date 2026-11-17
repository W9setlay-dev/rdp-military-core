package com.rdp.militarycore.simulation;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;

import java.util.UUID;

/** Witnessed native damage scoped to one checkpoint, with independent local and remote delivery. */
public final class CheckpointReport {
    static final int LIFETIME = 400;
    public enum Channel { FACE_TO_FACE, DIRECT_RADIO, RELAY_RADIO, COURIER }

    public final UUID id;
    public final UUID source;
    public final UUID witness;
    public final BlockPos position;
    public final long observedAt;
    public final long localAt;
    public final Channel localChannel;
    public final long commandAt;
    public final Channel commandChannel;

    CheckpointReport(UUID id, UUID source, UUID witness, BlockPos position, long observedAt,
                     long localAt, Channel localChannel, long commandAt, Channel commandChannel) {
        if (observedAt < 0 || localAt < observedAt || (commandChannel == null ? commandAt != -1 : commandAt < localAt)) {
            throw new IllegalArgumentException("Invalid checkpoint observation timeline");
        }
        this.id = id;
        this.source = source;
        this.witness = witness;
        this.position = position.toImmutable();
        this.observedAt = observedAt;
        this.localAt = localAt;
        this.localChannel = localChannel;
        this.commandAt = commandAt;
        this.commandChannel = commandChannel;
    }

    CheckpointReport atCommand(long now, Channel channel) {
        if (commandChannel != null) return this;
        return new CheckpointReport(id, source, witness, position, observedAt, localAt, localChannel, now, channel);
    }

    boolean freshAt(long now) {
        return now >= observedAt && now - observedAt < LIFETIME;
    }

    NBTTagCompound write() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setUniqueId("Id", id);
        tag.setUniqueId("Source", source);
        tag.setUniqueId("Witness", witness);
        tag.setLong("Position", position.toLong());
        tag.setLong("ObservedAt", observedAt);
        tag.setLong("LocalAt", localAt);
        tag.setString("LocalChannel", localChannel.name());
        tag.setLong("CommandAt", commandAt);
        if (commandChannel != null) tag.setString("CommandChannel", commandChannel.name());
        return tag;
    }

    static CheckpointReport read(NBTTagCompound tag) {
        return new CheckpointReport(SimulationData.requireUuid(tag, "Id"), SimulationData.requireUuid(tag, "Source"),
                SimulationData.requireUuid(tag, "Witness"), BlockPos.fromLong(tag.getLong("Position")),
                tag.getLong("ObservedAt"), tag.getLong("LocalAt"), Channel.valueOf(tag.getString("LocalChannel")),
                tag.getLong("CommandAt"), tag.hasKey("CommandChannel")
                ? Channel.valueOf(tag.getString("CommandChannel")) : null);
    }

    @Override
    public String toString() {
        return id + " native damage from " + source + " witnessed by " + witness + " at " + position
                + " observed=" + observedAt + " delivered=" + localAt + "/" + localChannel
                + (commandChannel == null ? " command=pending" : " command=" + commandAt + "/" + commandChannel);
    }
}
