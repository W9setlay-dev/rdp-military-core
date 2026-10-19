package com.rdp.militarycore.faction;

import java.util.Objects;
import java.util.regex.Pattern;

public final class FactionIds {
    private static final Pattern VALID_ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

    private FactionIds() {
    }

    public static String requireValid(String factionId) {
        Objects.requireNonNull(factionId, "factionId");
        if (!VALID_ID.matcher(factionId).matches()) {
            throw new IllegalArgumentException("Faction IDs must be namespaced lowercase identifiers.");
        }
        return factionId;
    }
}
