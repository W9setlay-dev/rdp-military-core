package com.rdp.militarycore.events;

import com.rdp.militarycore.FactionEvent;
import java.util.Objects;
import java.util.UUID;

public final class PhaseAdvanceEvent implements FactionEvent {
    private final UUID operationId;
    private final String previousPhase;
    private final String nextPhase;

    public PhaseAdvanceEvent(UUID operationId, String previousPhase, String nextPhase) {
        this.operationId = Objects.requireNonNull(operationId, "operationId");
        this.previousPhase = requireText(previousPhase, "previousPhase");
        this.nextPhase = requireText(nextPhase, "nextPhase");
    }

    public UUID getOperationId() {
        return operationId;
    }

    public String getPreviousPhase() {
        return previousPhase;
    }

    public String getNextPhase() {
        return nextPhase;
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.trim().isEmpty()) {
            throw new IllegalArgumentException(name + " must not be empty.");
        }
        return value;
    }
}
