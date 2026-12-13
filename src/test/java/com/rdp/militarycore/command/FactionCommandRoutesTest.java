package com.rdp.militarycore.command;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class FactionCommandRoutesTest {
    private static final String SITE = "00000000-0000-0000-0000-000000000001";

    @Test
    public void rootAndNestedChoicesRespectTheirOwnPermissions() {
        List<String> player = choices(0, "");
        assertTrue(player.containsAll(Arrays.asList("mission", "membership", "conflict", "checkpoint", "campaign")));
        assertFalse(player.contains("ai"));
        assertFalse(player.contains("nuclear"));
        assertEquals(Collections.emptyList(), choices(0, "events", ""));
        assertEquals(Arrays.asList("validate"), choices(2, "config", ""));
        assertEquals(Arrays.asList("list", "status"), choices(2, "ai", "vehicle", ""));
        assertEquals(Arrays.asList("list", "status", "enroll"), choices(4, "ai", "vehicle", ""));
        assertEquals(Arrays.asList("perimeter", "probe"), choices(0, "campaign", ""));
        assertEquals(Arrays.asList("monitor"), choices(0, "campaign", "perimeter", ""));
        assertEquals(Arrays.asList("monitor", "place"), choices(4, "campaign", "perimeter", ""));
    }

    @Test
    public void dynamicArgumentsOnlyResolveForTheMatchingPath() {
        assertEquals(Collections.singletonList(SITE), choices(2, "site", "inspect", ""));
        assertEquals(Collections.emptyList(), choices(0, "site", "inspect", ""));
        assertEquals(Collections.emptyList(), choices(4, "site", "missing", ""));
        assertEquals(Collections.emptyList(), choices(4, "site", "defense", "invalid", ""));
        assertEquals(Arrays.asList("arm", "warn"), choices(4, "site", "defense", SITE, ""));
        assertEquals(Collections.singletonList("confirm"), choices(4, "site", "build", "base", "1", "2", "3", ""));
        assertEquals(Collections.emptyList(), choices(4, "conflict", "status", "rdp:rduc", ""));
    }

    @Test
    public void helpUsesTheSameSyntaxAndPermissions() {
        assertEquals(Collections.singletonList("/faction config validate"),
                FactionCommandRoutes.usage("config", route -> route.permission <= 2));
        assertTrue(FactionCommandRoutes.usage("campaign", route -> route.permission <= 4)
                .contains("/faction campaign field-station place <x> <y> <z>"));
        assertTrue(FactionCommandRoutes.hasRoot("check"));
        assertFalse(choices(4, "").contains("doctor"));
        assertFalse(choices(4, "").contains("diagnostics"));
        assertFalse(FactionCommandRoutes.hasRoot("missing"));
    }

    @Test
    public void factionTestingRoutesRequireLevelFourAndExplicitConfirmation() {
        assertFalse(choices(3, "").contains("menu"));
        assertFalse(choices(3, "").contains("capabilities"));
        assertFalse(choices(3, "").contains("test"));
        assertTrue(choices(4, "").containsAll(Arrays.asList("menu", "capabilities", "test")));
        assertEquals(Arrays.asList("quick", "rescan", "list", "preview", "run", "status", "stop", "results", "overview", "performance",
                "inspect", "bind", "designate", "export"), choices(4, "test", ""));
        assertEquals(Collections.singletonList("confirm"), choices(4, "test", "bind", ""));
        assertEquals(Collections.singletonList("confirm"), choices(4, "test", "designate", ""));
        assertEquals(Collections.emptyList(), choices(3, "test", "bind", ""));
        assertEquals(Collections.singletonList("confirm"), choices(4, "test", "run", "scenario", "preset", ""));
    }

    @Test
    public void dispatchCanonicalizesOnlyCommandKeywords() {
        assertArrayEquals(new String[]{"site", "build", "Outpost", "1", "2", "3", "confirm"},
                FactionCommandRoutes.canonicalCommand(new String[]{"SITE", "BUILD", "Outpost", "1", "2", "3", "CONFIRM"}));
        assertArrayEquals(new String[]{"launch", "rdp:rduc"},
                FactionCommandRoutes.canonicalCommand(new String[]{"LAUNCH", "rdp:rduc"}));
        assertArrayEquals(new String[]{"site", "missing"},
                FactionCommandRoutes.canonicalCommand(new String[]{"site", "missing"}));
    }

    private List<String> choices(int permission, String... args) {
        return FactionCommandRoutes.complete(args, route -> route.permission <= permission,
                (token, input) -> "<site>".equals(token) ? Collections.singletonList(SITE) : Collections.emptyList());
    }
}
