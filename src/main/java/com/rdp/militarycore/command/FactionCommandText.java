package com.rdp.militarycore.command;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class FactionCommandText {
    private FactionCommandText() {
    }

    public static List<String> status(String factionId, int dimension, int playerReputation,
                                      int factionReputation, int blockClaims, int entityClaims,
                                      List<String> playerStages, List<String> factionStages) {
        List<String> lines = new ArrayList<String>();
        lines.add("Faction: " + (factionId == null ? "unassigned" : factionId));
        if (factionId == null) {
            lines.add("Personal reputation: N/A");
            lines.add("Faction reputation: N/A");
            lines.add("Claims in dimension " + dimension + ": N/A");
            lines.add("Faction-unlocked stages: N/A");
        } else {
            lines.add("Personal reputation: " + playerReputation);
            lines.add("Faction reputation: " + factionReputation);
            lines.add("Claims in dimension " + dimension + ": " + blockClaims + " blocks, "
                    + entityClaims + " entities");
            lines.add("Faction-unlocked stages: " + formatValues(factionStages));
        }
        lines.add("GameStages: " + formatValues(playerStages));
        return Collections.unmodifiableList(lines);
    }

    public static String eventStatus(String eventId, int scheduledCount, int activeCount) {
        if (scheduledCount < 0 || activeCount < 0) {
            throw new IllegalArgumentException("Event counts cannot be negative.");
        }
        StringBuilder status = new StringBuilder(eventId).append(": ");
        if (activeCount > 0) {
            status.append("active x").append(activeCount);
        }
        if (scheduledCount > 0) {
            if (activeCount > 0) {
                status.append(", ");
            }
            status.append("scheduled x").append(scheduledCount);
        }
        if (activeCount == 0 && scheduledCount == 0) {
            status.append("configured");
        }
        return status.toString();
    }

    private static String formatValues(List<String> values) {
        return values.isEmpty() ? "none" : String.join(", ", values);
    }
}
