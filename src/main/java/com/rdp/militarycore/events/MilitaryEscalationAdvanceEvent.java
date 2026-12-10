package com.rdp.militarycore.events;

import com.rdp.militarycore.FactionEvent;
import com.rdp.militarycore.faction.FactionIds;

import java.util.Objects;
import java.util.UUID;

public final class MilitaryEscalationAdvanceEvent implements FactionEvent {
    private final UUID operationId;
    private final String factionId;
    private final int level;

    public MilitaryEscalationAdvanceEvent(UUID operationId, String factionId, int level) {
        this.operationId = Objects.requireNonNull(operationId, "operationId");
        this.factionId = FactionIds.requireValid(factionId);
        if (level < 1) {
            throw new IllegalArgumentException("Military escalation level must be positive.");
        }
        this.level = level;
    }

    public UUID getOperationId() {
        return operationId;
    }

    public String getFactionId() {
        return factionId;
    }

    public int getLevel() {
        return level;
    }
}
