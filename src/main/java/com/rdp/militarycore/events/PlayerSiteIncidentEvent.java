package com.rdp.militarycore.events;

import com.rdp.militarycore.FactionEvent;
import com.rdp.militarycore.simulation.PlayerIncident;

import java.util.Objects;

public final class PlayerSiteIncidentEvent implements FactionEvent {
    private final PlayerIncident incident;
    private final int currentReputation;

    public PlayerSiteIncidentEvent(PlayerIncident incident, int currentReputation) {
        this.incident = Objects.requireNonNull(incident, "incident");
        if (currentReputation < -100 || currentReputation > 100) {
            throw new IllegalArgumentException("Invalid incident reputation.");
        }
        this.currentReputation = currentReputation;
    }

    public PlayerIncident getIncident() {
        return incident;
    }

    public int getCurrentReputation() {
        return currentReputation;
    }
}
