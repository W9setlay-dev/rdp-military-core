package com.rdp.militarycore.handler;

import com.rdp.militarycore.faction.FactionRelation;

public final class VehicleAccessPolicy {
    private VehicleAccessPolicy() {
    }

    public static boolean isAuthorized(String actorFactionId, String ownerFactionId,
                                       FactionRelation relation, boolean hasAccessStage) {
        return hasAccessStage
                && ClaimAccessPolicy.isAuthorized(actorFactionId, ownerFactionId, relation);
    }
}
