package com.rdp.militarycore.events;

import com.rdp.militarycore.FactionEvent;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.UUID;

public final class CivilizationPhaseAdvanceEvent implements FactionEvent {
    private final UUID operationId;
    private final String phenomenon;
    private final String previousPhase;
    private final String nextPhase;
    private final long revision;

    private CivilizationPhaseAdvanceEvent(String phenomenon, String previousPhase,
                                          String nextPhase, long revision) {
        this.phenomenon = requireText(phenomenon, "phenomenon");
        if (!"harvest".equals(phenomenon) && !"flood".equals(phenomenon)) {
            throw new IllegalArgumentException("Unknown civilization phenomenon " + phenomenon);
        }
        this.previousPhase = requireText(previousPhase, "previousPhase");
        this.nextPhase = requireText(nextPhase, "nextPhase");
        if (revision < 0) {
            throw new IllegalArgumentException("revision must not be negative");
        }
        this.revision = revision;
        String identity = phenomenon + ":" + revision + ":" + previousPhase + "->" + nextPhase;
        operationId = UUID.nameUUIDFromBytes(identity.getBytes(StandardCharsets.UTF_8));
    }

    public static CivilizationPhaseAdvanceEvent fromRevision(String phenomenon,
                                                              String previousPhase,
                                                              String nextPhase,
                                                              long revision) {
        return new CivilizationPhaseAdvanceEvent(phenomenon, previousPhase, nextPhase, revision);
    }

    public UUID getOperationId() {
        return operationId;
    }

    public String getPhenomenon() {
        return phenomenon;
    }

    public String getPreviousPhase() {
        return previousPhase;
    }

    public String getNextPhase() {
        return nextPhase;
    }

    public String getTriggerPhase() {
        return phenomenon + ":" + nextPhase;
    }

    public long getRevision() {
        return revision;
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.trim().isEmpty()) {
            throw new IllegalArgumentException(name + " must not be empty.");
        }
        return value;
    }
}
