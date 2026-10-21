package com.rdp.militarycore.event;

import org.junit.Test;
import org.junit.Rule;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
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
