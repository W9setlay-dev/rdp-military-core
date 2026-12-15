package com.rdp.militarycore.event;

import com.google.gson.*;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class CounterstrikeTemplateTest {
    private static final String REVISION = String.join("", Collections.nCopies(64, "a"));
    private ScheduledEventDefinition action(String type, String variant, String faction, String phase) {
        return JsonEventScheduler.parseDefinition(new JsonParser().parse("{\"schemaVersion\":1,\"id\":\"response-action\",\"enabled\":true,"
                + "\"triggerPhase\":\"" + phase + "\",\"dimension\":0,\"delayTicks\":20,\"durationTicks\":0,\"spawnType\":\"" + type
                + "\",\"variant\":\"" + variant + "\",\"faction\":\"" + faction + "\",\"spawnOrigin\":{\"x\":0,\"y\":64,\"z\":0},"
                + "\"target\":{\"mode\":\"SHARED_COORDINATES\",\"coordinates\":{\"x\":0,\"y\":64,\"z\":0}}}").getAsJsonObject());
    }
    private JsonObject template(String trigger, String stepFlags) {
        return new JsonParser().parse("{\"schemaVersion\":3,\"id\":\"response\",\"enabled\":true,\"faction\":\"rdp:rduc\",\"dimension\":0,"
                + "\"trigger\":\"" + trigger + "\",\"cooldownTicks\":1200,\"timeoutTicks\":1200,\"steps\":[{\"id\":\"fire\",\"action\":\"response-action\""
                + stepFlags + "}]}").getAsJsonObject();
    }
    @Test public void generatedResponsesPreserveFactionAndCampaignGateAndRequireNativeAssignment() {
        ScheduledEventDefinition action = action("WARTECH_MLRS_DEPLOYMENT", "GRAD", "rdp:chaos_insurgency", "flood:INUNDATION");
        EventTemplate response = EventTemplate.counterstrike(action, REVISION, false);
        assertEquals("rdp:chaos_insurgency", response.faction); assertEquals(EventTemplate.Trigger.COUNTERSTRIKE, response.trigger);
        assertEquals("flood:INUNDATION", response.first().requiredPhase); assertTrue(response.first().siteOrigin);
        assertEquals(EventTemplate.Outcome.IMPACT, response.first().outcome()); assertEquals(1, response.first().maxConcurrent);
    }
    @Test public void administratorTemplateCanUseConventionalPadButCannotAuthorizeNuclearRetaliation() {
        ScheduledEventDefinition generic = action("HBM_MISSILE", "GENERIC", "rdp:rduc", "military:linked-only");
        Map<String, ScheduledEventDefinition> actions = Collections.singletonMap(generic.getId(), generic);
        Map<String, String> revisions = Collections.singletonMap(generic.getId(), REVISION);
        EventTemplate response = EventTemplate.parse(template("COUNTERSTRIKE", ",\"siteOrigin\":true,\"ownedHbmPad\":true"), actions, revisions);
        assertTrue(response.first().ownedHbmPad);
        ScheduledEventDefinition nuclear = action("HBM_MISSILE", "NUCLEAR", "rdp:rduc", "military:linked-only");
        assertThrows(IllegalArgumentException.class, () -> EventTemplate.parse(template("COUNTERSTRIKE", ",\"siteOrigin\":true,\"ownedHbmPad\":true"),
                Collections.singletonMap(nuclear.getId(), nuclear), revisions));
        assertThrows(IllegalArgumentException.class, () -> EventTemplate.parse(template("COUNTERSTRIKE", ""), actions, revisions));
    }
    @Test public void uncertainSourceReconCannotBeConfiguredAsAnOffensiveAction() {
        ScheduledEventDefinition missile = action("HBM_MISSILE", "GENERIC", "rdp:rduc", "military:linked-only");
        assertThrows(IllegalArgumentException.class, () -> EventTemplate.parse(template("COUNTERSTRIKE_RECON", ",\"siteOrigin\":true,\"ownedHbmPad\":true"),
                Collections.singletonMap(missile.getId(), missile), Collections.singletonMap(missile.getId(), REVISION)));
        ScheduledEventDefinition uav = action("WARTECH_UAV", "MQ9", "rdp:rduc", "military:linked-only");
        EventTemplate recon = EventTemplate.parse(template("COUNTERSTRIKE_RECON", ",\"siteOrigin\":true"), Collections.singletonMap(uav.getId(), uav),
                Collections.singletonMap(uav.getId(), REVISION));
        assertEquals(EventTemplate.Outcome.RECON_ARRIVAL, recon.first().outcome());
    }
}
