package com.rdp.militarycore.handler;

import com.rdp.militarycore.claims.SiteAction;
import com.rdp.militarycore.faction.FactionRelation;

public final class ClaimAccessPolicy {
    private ClaimAccessPolicy() {
    }

    public static boolean isAuthorized(String actorFactionId, String ownerFactionId,
                                       FactionRelation relation) {
        return actorFactionId != null && ownerFactionId != null
                && !actorFactionId.trim().isEmpty() && !ownerFactionId.trim().isEmpty()
                && (actorFactionId.equals(ownerFactionId) || relation == FactionRelation.ALLIED);
    }

    public static boolean requiresExplicitPermission(SiteAction action) {
        return action != SiteAction.BREAK_BLOCK && action != SiteAction.USE_BLOCK;
    }

    public static boolean permitsProtectedTileUse(boolean siteOperating, boolean hasActiveUnits,
                                                  boolean factionAuthorized, boolean explicitGrant,
                                                  boolean lowReputation) {
        return !siteOperating || !hasActiveUnits
                || (!lowReputation && (factionAuthorized || explicitGrant));
    }

    public static boolean permitsResourceExtraction(boolean factionAuthorized, boolean explicitGrant,
                                                    boolean lowReputation) {
        return !lowReputation && (factionAuthorized || explicitGrant);
    }
}
