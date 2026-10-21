package com.rdp.militarycore.handler;

import com.rdp.militarycore.faction.FactionRelation;

public final class ClaimAccessPolicy {
    private ClaimAccessPolicy() {
    }

    public static boolean isAuthorized(String actorFactionId, String ownerFactionId,
                                       FactionRelation relation) {
        return actorFactionId != null && ownerFactionId != null
                && !actorFactionId.trim().isEmpty() && !ownerFactionId.trim().isEmpty()
                && relation == FactionRelation.ALLIED;
    }
}
