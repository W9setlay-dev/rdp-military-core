package com.rdp.militarycore.ai.actor;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;

import java.util.Objects;
import java.util.UUID;

/** Evidence from an observed native death of one rostered actor. */
public final class ActorLoss {
    public enum Attribution { DIRECT, ARROW, UNKNOWN }

    public final long tick;
    public final BlockPos position;
    public final String cause;
    public final UUID immediateSource;
    public final UUID author;
    public final Attribution attribution;

    public ActorLoss(long tick, BlockPos position, String cause, UUID immediateSource, UUID author,
                     Attribution attribution) {
        if (tick < 0 || cause == null || cause.isEmpty() || cause.length() > 128
                || (attribution == Attribution.UNKNOWN) != (author == null)
                || (author != null && immediateSource == null)
                || (attribution == Attribution.DIRECT && !author.equals(immediateSource))
                || (attribution == Attribution.ARROW && author.equals(immediateSource))) {
            throw new IllegalArgumentException("Invalid actor loss evidence");
        }
        this.tick = tick;
        this.position = Objects.requireNonNull(position).toImmutable();
        this.cause = cause;
        this.immediateSource = immediateSource;
        this.author = author;
        this.attribution = Objects.requireNonNull(attribution);
    }

    NBTTagCompound write() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setLong("Tick", tick);
        tag.setLong("Position", position.toLong());
        tag.setString("Cause", cause);
        tag.setString("Attribution", attribution.name());
        if (immediateSource != null) tag.setUniqueId("ImmediateSource", immediateSource);
        if (author != null) tag.setUniqueId("Author", author);
        return tag;
    }

    static ActorLoss read(NBTTagCompound tag) {
        if (!tag.hasKey("Tick", 4) || !tag.hasKey("Position", 4)) {
            throw new IllegalArgumentException("Missing actor loss coordinates or observation time");
        }
        return new ActorLoss(tag.getLong("Tick"), BlockPos.fromLong(tag.getLong("Position")), tag.getString("Cause"),
                tag.hasUniqueId("ImmediateSource") ? tag.getUniqueId("ImmediateSource") : null,
                tag.hasUniqueId("Author") ? tag.getUniqueId("Author") : null,
                Attribution.valueOf(tag.getString("Attribution")));
    }
}
