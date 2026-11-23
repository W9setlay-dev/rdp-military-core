package com.rdp.militarycore.faction;

import java.util.Objects;
import java.util.regex.Pattern;

public final class FactionIds {
    public static final String RDUC = "rdp:rduc";
    public static final String RPUC = "rdp:rpuc_industrial";
    public static final String CAMPAIGN_RDUC = "rdp.faction.rduc";
    private static final String LEGACY_RDUC = "rdp:rpuc";
    private static final Pattern VALID_ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

    private FactionIds() {
    }

    /** Translate at the campaign boundary while retaining each domain's saved identifiers. */
    public static String campaignOwnerForMilitary(String campaignOwner) {
        return CAMPAIGN_RDUC.equals(campaignOwner) ? RDUC : requireValid(campaignOwner);
    }

    public static String requireValid(String factionId) {
        Objects.requireNonNull(factionId, "factionId");
        if (LEGACY_RDUC.equals(factionId)) return RDUC;
        if (!VALID_ID.matcher(factionId).matches()) {
            throw new IllegalArgumentException("Faction IDs must be namespaced lowercase identifiers.");
        }
        return factionId;
    }
}
