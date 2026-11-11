package com.rdp.militarycore.command;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class FactionCommandTextTest {
    @Test
    public void statusShowsPlayerAndFactionStateSeparately() {
        List<String> lines = FactionCommandText.status("rdp:blue", -1, 7, 12, 3, 2,
                Arrays.asList("recon_basic", "sat_recon"),
                Collections.singletonList("sat_recon"));

        assertEquals("Faction: rdp:blue", lines.get(0));
        assertEquals("Personal reputation: 7", lines.get(1));
        assertEquals("Faction reputation: 12", lines.get(2));
        assertEquals("Claims in dimension -1: 3 blocks, 2 entities", lines.get(3));
        assertEquals("Faction-unlocked stages: sat_recon", lines.get(4));
        assertEquals("GameStages: recon_basic, sat_recon", lines.get(5));
    }

    @Test
    public void unassignedStatusDoesNotInventFactionReputationOrClaims() {
        List<String> lines = FactionCommandText.status(null, 0, 0, 0, 0, 0,
                Collections.<String>emptyList(), Collections.<String>emptyList());

        assertEquals("Faction: unassigned", lines.get(0));
        assertEquals("Personal reputation: N/A", lines.get(1));
        assertEquals("Claims in dimension 0: N/A", lines.get(3));
        assertEquals("GameStages: none", lines.get(5));
    }

    @Test
    public void eventStatusReportsConfiguredScheduledAndActiveOccurrences() {
        assertEquals("event-a: configured", FactionCommandText.eventStatus("event-a", 0, 0));
        assertEquals("event-a: scheduled x2", FactionCommandText.eventStatus("event-a", 2, 0));
        assertEquals("event-a: active x1, scheduled x3",
                FactionCommandText.eventStatus("event-a", 3, 1));
    }
}
