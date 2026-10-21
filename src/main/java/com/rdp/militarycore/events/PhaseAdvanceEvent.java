package com.rdp.militarycore.events;

import com.rdp.militarycore.FactionEvent;
import com.rdp.militarycore.faction.FactionIds;
import java.util.Objects;
import java.util.UUID;

public final class PhaseAdvanceEvent implements FactionEvent {
    private final UUID operationId;
    private final String previousPhase;
    private final String nextPhase;
    private final String factionId;
    private final String stageToGrant;

    public PhaseAdvanceEvent(UUID operationId, String previousPhase, String nextPhase) {
        this(operationId, previousPhase, nextPhase, null, null);
    }

    public PhaseAdvanceEvent(UUID operationId, String previousPhase, String nextPhase,
                             String factionId, String stageToGrant) {
        this.operationId = Objects.requireNonNull(operationId, "operationId");
        this.previousPhase = requireText(previousPhase, "previousPhase");
        this.nextPhase = requireText(nextPhase, "nextPhase");
        if ((factionId == null) != (stageToGrant == null)) {
            throw new IllegalArgumentException(
                    "Faction and stage must both be specified for a phase stage grant.");
        }
        this.factionId = factionId == null ? null : FactionIds.requireValid(factionId);
        this.stageToGrant = stageToGrant == null ? null : requireText(stageToGrant, "stageToGrant");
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

    public String getFactionId() {
        return factionId;
    }

    public String getStageToGrant() {
        return stageToGrant;
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.trim().isEmpty()) {
            throw new IllegalArgumentException(name + " must not be empty.");
        }
        return value;
    }
}
