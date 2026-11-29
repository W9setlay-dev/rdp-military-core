package com.rdp.militarycore.simulation;

import net.minecraft.nbt.NBTTagCompound;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.UUID;

/** The durable response to one authoritative incident and operation template. */
public final class OperationRecord {
    public enum Phase {
        PROPOSED, VALIDATED, RESERVED, MATERIALIZING, ACTIVE, RESOLVING,
        COMPLETED, CANCELLED, EXPIRED, FAILED;

        public boolean isTerminal() {
            return ordinal() >= COMPLETED.ordinal();
        }

        boolean permits(Phase next) {
            if (isTerminal()) {
                return false;
            }
            return next == CANCELLED || next == EXPIRED || next == FAILED
                    || next.ordinal() == ordinal() + 1;
        }
    }

    public final UUID id;
    public final UUID sourceId;
    public final String sourceOwner;
    public final UUID site;
    public final String template;
    public final String revision;
    public final int dimension;
    public final long createdAt;
    public final long deadline;
    public final long changedAt;
    public final Phase phase;
    public final String reason;
    public final AviationRelocation aviation;

    public OperationRecord(UUID sourceId, String sourceOwner, UUID site, String template, String revision,
                           int dimension, long createdAt, long deadline) {
        this(sourceId, sourceOwner, site, template, revision, dimension, createdAt, deadline,
                createdAt, Phase.PROPOSED, "admitted", null);
    }

    private OperationRecord(UUID sourceId, String sourceOwner, UUID site, String template, String revision,
                            int dimension, long createdAt, long deadline, long changedAt, Phase phase,
                            String reason, AviationRelocation aviation) {
        this.sourceId = Objects.requireNonNull(sourceId, "sourceId");
        this.site = Objects.requireNonNull(site, "site");
        if (!sourceOwner.matches("[a-z][a-z0-9_.-]{0,63}") || !template.matches("[a-z][a-z0-9_]{0,63}")
                || !revision.matches("[0-9a-f]{64}") || !reason.matches("[a-z][a-z0-9_]{0,63}")
                || createdAt < 0 || deadline <= createdAt || changedAt < createdAt
                || (!phase.isTerminal() && changedAt >= deadline)) {
            throw new IllegalArgumentException("Invalid operation record");
        }
        this.id = identity(sourceId, sourceOwner, template);
        this.sourceOwner = sourceOwner;
        this.template = template;
        this.revision = revision;
        this.dimension = dimension;
        this.createdAt = createdAt;
        this.deadline = deadline;
        this.changedAt = changedAt;
        this.phase = phase;
        this.reason = reason;
        if ((aviation != null) != (AviationRelocation.SOURCE.equals(sourceOwner)
                && AviationRelocation.TEMPLATE.equals(template))) {
            throw new IllegalArgumentException("Operation and aviation relocation disagree");
        }
        this.aviation = aviation;
    }

    static OperationRecord aviation(UUID request, UUID origin, String providerRevision, int dimension,
                                    long now, long deadline, AviationRelocation flight) {
        return new OperationRecord(request, AviationRelocation.SOURCE, origin, AviationRelocation.TEMPLATE,
                providerRevision, dimension, now, deadline, now, Phase.RESERVED, "flight_reserved", flight);
    }

    OperationRecord withFlightLeg(AviationRelocation.Leg stage, long now) {
        if (aviation == null || phase != Phase.ACTIVE || now < changedAt || now >= deadline) {
            throw new IllegalArgumentException("Operation has no active flight activity");
        }
        return new OperationRecord(sourceId, sourceOwner, site, template, revision, dimension, createdAt,
                deadline, now, phase, "flight_" + stage.name().toLowerCase(java.util.Locale.ROOT),
                aviation.withLeg(stage));
    }

    static UUID identity(UUID sourceId, String sourceOwner, String template) {
        return UUID.nameUUIDFromBytes((sourceOwner + "/" + sourceId + "/" + template)
                .getBytes(StandardCharsets.UTF_8));
    }

    OperationRecord advance(Phase next, long now, String reason) {
        if (!phase.permits(next) || now < changedAt || (now >= deadline) != (next == Phase.EXPIRED)) {
            throw new IllegalArgumentException("Invalid operation transition " + phase + " -> " + next);
        }
        return new OperationRecord(sourceId, sourceOwner, site, template, revision, dimension, createdAt,
                deadline, now, next, reason, aviation);
    }

    NBTTagCompound write() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setUniqueId("Id", id);
        tag.setUniqueId("Source", sourceId);
        tag.setUniqueId("Site", site);
        tag.setString("SourceOwner", sourceOwner);
        tag.setString("Template", template);
        tag.setString("Revision", revision);
        tag.setInteger("Dimension", dimension);
        tag.setLong("CreatedAt", createdAt);
        tag.setLong("Deadline", deadline);
        tag.setLong("ChangedAt", changedAt);
        tag.setString("Phase", phase.name());
        tag.setString("Reason", reason);
        if (aviation != null) tag.setTag("Aviation", aviation.write());
        return tag;
    }

    static OperationRecord read(NBTTagCompound tag) {
        AviationRelocation aviation = null;
        if (tag.hasKey("Aviation")) {
            if (!tag.hasKey("Aviation", 10)) throw new IllegalArgumentException("Malformed aviation operation");
            aviation = AviationRelocation.read(tag.getCompoundTag("Aviation"));
        }
        OperationRecord record = new OperationRecord(SimulationData.requireUuid(tag, "Source"),
                tag.getString("SourceOwner"), SimulationData.requireUuid(tag, "Site"), tag.getString("Template"),
                tag.getString("Revision"), SimulationData.requireInt(tag, "Dimension"), requireTime(tag, "CreatedAt"),
                requireTime(tag, "Deadline"), requireTime(tag, "ChangedAt"), Phase.valueOf(tag.getString("Phase")),
                tag.getString("Reason"), aviation);
        if (!record.id.equals(SimulationData.requireUuid(tag, "Id"))) {
            throw new IllegalArgumentException("Operation identity disagrees with its source");
        }
        return record;
    }

    private static long requireTime(NBTTagCompound tag, String key) {
        if (!tag.hasKey(key, 4)) {
            throw new IllegalArgumentException("Missing operation time " + key);
        }
        return tag.getLong(key);
    }
}
