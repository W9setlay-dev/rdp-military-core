package com.rdp.militarycore.warfare;

import com.rdp.militarycore.event.EventSpawnType;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class AdaptiveResponsesTest {
    @Test public void repeatedHelicopterEvidenceBiasesAvailableResponsesWithoutMakingAForcedCounter() {
        FactionWarPolicy history = new FactionWarPolicy();
        Map<FactionWarPolicy.Force, Double> baseline = history.responses("rdp:rduc", 100);
        for (int i = 0; i < 30; i++) history.force("rdp:rduc", new UUID(3, i), FactionWarPolicy.Force.HELICOPTER, 100);
        Map<FactionWarPolicy.Force, Double> observed = history.responses("rdp:rduc", 100);
        int normal = choices(baseline), adapted = choices(observed);
        assertTrue(adapted > normal + 1000); assertTrue(adapted < 10000);
        assertEquals(normal, choices(history.responses("rdp:rduc", 24101)));
        assertEquals(observed, FactionWarPolicy.read(history.write()).responses("rdp:rduc", 100));
        assertEquals(0, history.tier("rdp:rduc"));
    }
    private int choices(Map<FactionWarPolicy.Force, Double> observations) {
        int defense = 0;
        for (int i = 0; i < 10000; i++) {
            UUID decision = new UUID(7, i);
            double air = AdaptiveResponses.priority(decision, "air-defense", 100, AdaptiveResponses.weight(EventSpawnType.WARTECH_AIR_DEFENSE_NETWORK, observations));
            double ground = AdaptiveResponses.priority(decision, "ground", 100, AdaptiveResponses.weight(EventSpawnType.WARTECH_ARTILLERY, observations));
            if (air > ground) defense++;
        }
        return defense;
    }
    @Test public void policyDoesNotGrantMissingProvidersAndStableDecisionsReplay() {
        FactionWarPolicy history = new FactionWarPolicy(); Map<FactionWarPolicy.Force, Double> evidence = history.responses("rdp:rduc", 0);
        UUID decision = UUID.randomUUID(); double priority = AdaptiveResponses.priority(decision, "only-existing-provider", 150, AdaptiveResponses.weight(EventSpawnType.WARTECH_UAV, evidence));
        assertEquals(priority, AdaptiveResponses.priority(decision, "only-existing-provider", 150, 1), .000001);
        assertThrows(IllegalArgumentException.class, () -> AdaptiveResponses.priority(decision, "bad", 0, 1));
    }
}
