package com.rdp.militarycore.warfare;

import com.rdp.militarycore.event.EventSpawnType;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Weighted choice among existing eligible providers; observations never manufacture response assets. */
public final class AdaptiveResponses {
    private AdaptiveResponses() {}
    public static double weight(EventSpawnType action, Map<FactionWarPolicy.Force, Double> observations) {
        FactionWarPolicy.Force[] relevant;
        switch (action) {
            case WARTECH_AIR_DEFENSE_NETWORK: relevant = new FactionWarPolicy.Force[]{FactionWarPolicy.Force.HELICOPTER, FactionWarPolicy.Force.LONG_RANGE}; break;
            case WARTECH_UAV: relevant = new FactionWarPolicy.Force[]{FactionWarPolicy.Force.ARTILLERY}; break;
            case WARTECH_LOITERING_MUNITION: case WARTECH_MULTI_DRONE_STRIKE:
                relevant = new FactionWarPolicy.Force[]{FactionWarPolicy.Force.CONVOY, FactionWarPolicy.Force.ARTILLERY}; break;
            case WARTECH_ARTILLERY: case WARTECH_MLRS_DEPLOYMENT:
                relevant = new FactionWarPolicy.Force[]{FactionWarPolicy.Force.INFANTRY, FactionWarPolicy.Force.ARMOR}; break;
            case SITE_TRANSPORT: relevant = new FactionWarPolicy.Force[]{FactionWarPolicy.Force.CONVOY}; break;
            case SITE_PATROL: relevant = new FactionWarPolicy.Force[]{FactionWarPolicy.Force.INFANTRY, FactionWarPolicy.Force.TUNNEL}; break;
            default: return 1;
        }
        double baseline = 1.0 / FactionWarPolicy.Force.values().length, evidence = 0;
        for (FactionWarPolicy.Force force : relevant) {
            double value = observations.getOrDefault(force, baseline);
            if (!Double.isFinite(value) || value < 0 || value > 1) throw new IllegalArgumentException("Invalid observed force weight");
            evidence += value;
        }
        return Math.max(.5, Math.min(4, 1 + 4 * (evidence / relevant.length - baseline)));
    }
    /** Deterministic exponential-race sample: higher weight raises probability without choosing a fixed counter. */
    public static double priority(UUID decision, String candidate, int experienceWeight, double responseWeight) {
        if (experienceWeight <= 0 || !Double.isFinite(responseWeight) || responseWeight <= 0) throw new IllegalArgumentException("Invalid response priority");
        UUID sample = UUID.nameUUIDFromBytes((decision + "/" + candidate).getBytes(StandardCharsets.UTF_8));
        double uniform = Math.min(Math.nextDown(1.0), ((sample.getMostSignificantBits() >>> 11) + 1.0) / 9007199254740992.0);
        return Math.log(uniform) / (experienceWeight * responseWeight);
    }
}
