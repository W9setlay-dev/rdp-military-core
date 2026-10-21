package com.rdp.militarycore.events;

import com.rdp.militarycore.FactionEvent;
import com.rdp.militarycore.faction.FactionIds;

import java.util.Objects;

public final class ReputationChangeEvent implements FactionEvent {
    private final String factionId;
    private final int delta;
    private final String reason;

    public ReputationChangeEvent(String factionId, int delta, String reason) {
        this.factionId = FactionIds.requireValid(factionId);
        if (delta == 0) {
            throw new IllegalArgumentException("Reputation delta must not be zero.");
        }
        this.delta = delta;
        this.reason = requireText(reason, "reason");
    }

    public String getFactionId() {
        return factionId;
    }

    public int getDelta() {
        return delta;
    }

    public String getReason() {
        return reason;
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.trim().isEmpty()) {
            throw new IllegalArgumentException(name + " must not be empty.");
        }
        return value;
    }
}
