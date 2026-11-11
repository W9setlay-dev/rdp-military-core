package com.rdp.militarycore.event;

import com.rdp.militarycore.network.FactionNetworkLink;
import com.rdp.militarycore.network.FactionNetworkNode;
import net.minecraft.util.math.Vec3d;
import org.junit.Test;
import org.junit.Rule;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class JsonEventSchedulerTest {
    @Rule
    public final TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void bundledDefaultsLoadAndPreserveNetworkTopology() throws IOException {
        File directory = temporaryFolder.newFolder("defaults");
        JsonEventScheduler.installDefaultFiles(directory);
        JsonEventScheduler scheduler = new JsonEventScheduler(directory);

        List<String> ids = scheduler.load();

        assertEquals(Arrays.asList("early-artillery", "late-game-air-defense-network",
                "midgame-cruise-missile"), ids);
        assertEquals(Arrays.asList("early-artillery", "late-game-air-defense-network",
                "midgame-cruise-missile"), scheduler.getDefinitionIds());
        ScheduledEventDefinition network = scheduler.getDefinition("late-game-air-defense-network");
        assertEquals(3, network.getNetworkNodes().size());
        assertEquals(2, network.getNetworkLinks().size());
    }

    @Test
    public void loaderRejectsUnknownSchemaProperties() throws IOException {
        File directory = temporaryFolder.newFolder("invalid");
        write(directory, "invalid.json", validEvent("unexpected", ",\"unexpected\":true"));
        JsonEventScheduler scheduler = new JsonEventScheduler(directory);

        try {
            scheduler.load();
            fail("Unknown schema fields must fail validation.");
        } catch (IOException expected) {
            assertTrue(expected.getMessage(), expected.getMessage().contains("Unknown property"));
        }
    }

    @Test
    public void loaderRejectsDuplicateEventIdsAcrossFiles() throws IOException {
        File directory = temporaryFolder.newFolder("duplicate");
        write(directory, "one.json", validEvent("same-id", ""));
        write(directory, "two.json", validEvent("same-id", ""));
        JsonEventScheduler scheduler = new JsonEventScheduler(directory);

        try {
            scheduler.load();
            fail("Duplicate IDs must fail validation.");
        } catch (IOException expected) {
            assertTrue(expected.getMessage(), expected.getMessage().contains("Duplicate event id"));
        }
    }

    @Test
    public void activeDurationEventsRespectFactionAndWorldCaps() {
        ScheduledEventDefinition candidate =
                definition("candidate", 2, "rdp:remnant", 100);
        List<ScheduledEventDefinition> sameFactionAcrossDimensions = Arrays.asList(
                definition("one", 0, "rdp:remnant", 100),
                definition("two", 1, "rdp:remnant", 100));
        List<ScheduledEventDefinition> fullWorld = Arrays.asList(
                definition("one", 0, "rdp:one", 100),
                definition("two", 0, "rdp:two", 100),
                definition("three", 0, "rdp:three", 100),
                definition("four", 0, "rdp:four", 100),
                definition("five", 0, "rdp:five", 100));

        assertFalse(JsonEventScheduler.hasCapacityFor(
                sameFactionAcrossDimensions, candidate));
        assertFalse(JsonEventScheduler.hasCapacityFor(fullWorld,
                definition("six", 0, "rdp:six", 100)));
        assertTrue(JsonEventScheduler.hasCapacityFor(fullWorld,
                definition("other-world", 1, "rdp:six", 100)));
    }

    @Test
    public void oneShotEventsDoNotConsumeActiveDurationCapacity() {
        List<ScheduledEventDefinition> fullWorld = Arrays.asList(
                definition("one", 0, "rdp:one", 100),
                definition("two", 0, "rdp:two", 100),
                definition("three", 0, "rdp:three", 100),
                definition("four", 0, "rdp:four", 100),
                definition("five", 0, "rdp:five", 100));

        assertTrue(JsonEventScheduler.hasCapacityFor(fullWorld,
                definition("one-shot", 0, "rdp:one", 0)));
    }

    private static ScheduledEventDefinition definition(String id, int dimension,
                                                       String factionId, int durationTicks) {
        return new ScheduledEventDefinition(id, true, "phase_test", dimension, 0, durationTicks,
                durationTicks == 0 ? EventSpawnType.HBM_MISSILE : EventSpawnType.WARTECH_ARTILLERY,
                new Vec3d(0.0D, 64.0D, 0.0D), factionId,
                durationTicks == 0 ? null : "GREG", null,
                TargetSelector.Query.sharedCoordinates(
                        new Vec3d(0.0D, 64.0D, 0.0D)),
                Collections.<FactionNetworkNode>emptyList(),
                Collections.<FactionNetworkLink>emptyList());
    }

    private static String validEvent(String id, String extraProperty) {
        return "{"
                + "\"schemaVersion\":1,"
                + "\"id\":\"" + id + "\","
                + "\"enabled\":true,"
                + "\"triggerPhase\":\"phase_test\","
                + "\"dimension\":0,"
                + "\"delayTicks\":0,"
                + "\"durationTicks\":0,"
                + "\"spawnType\":\"HBM_MISSILE\","
                + "\"spawnOrigin\":{\"x\":0,\"y\":64,\"z\":0},"
                + "\"faction\":\"rdp:remnant\","
                + "\"target\":{\"mode\":\"SHARED_COORDINATES\","
                + "\"coordinates\":{\"x\":4,\"y\":64,\"z\":8}}"
                + extraProperty
                + "}";
    }

    private static void write(File directory, String name, String content) throws IOException {
        java.nio.file.Files.write(new File(directory, name).toPath(),
                content.getBytes(StandardCharsets.UTF_8));
    }
}
