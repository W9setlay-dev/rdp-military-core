package com.rdp.militarycore.event;

import com.google.gson.JsonObject;
import com.rdp.militarycore.config.StrictJson;
import org.junit.Test;
import org.junit.Rule;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Files;
import java.nio.file.Paths;

import static org.junit.Assert.*;

public class LegacyEventMigrationTest {
    @Rule public TemporaryFolder temporary = new TemporaryFolder();

    @Test
    public void migrationStagingKeepsExactOriginalAndIsIdempotent() throws IOException {
        Path input = Paths.get("config", "rdp-military-core", "events", "early-artillery.json");
        Path output = temporary.getRoot().toPath();
        Path migration = Paths.get(LegacyEventMigration.stage(input, output));
        assertEquals(migration.toString(), LegacyEventMigration.stage(input, output));
        assertArrayEquals(Files.readAllBytes(input), Files.readAllBytes(migration.resolve("original.json")));
        JsonObject envelope = StrictJson.parseObject(Files.readAllBytes(migration.resolve("converted.json")), "converted");
        assertEquals("early-artillery", LegacyEventMigration.restore(envelope).getId());
        JsonObject receipt = StrictJson.parseObject(Files.readAllBytes(migration.resolve("receipt.json")), "receipt");
        assertEquals(64, receipt.get("sourceSha256").getAsString().length());
    }
    @Test
    public void wrapsEachLegacyEventWithoutChangingItsSourceDefinition() throws IOException {
        Path directory = Paths.get("config", "rdp-military-core", "events");
        for (String name : new String[]{"early-artillery", "midgame-cruise-missile",
                "late-game-air-defense-network"}) {
            byte[] bytes = StrictJson.readBytes(directory.resolve(name + ".json"));
            JsonObject migrated = LegacyEventMigration.convert(bytes, name);
            assertEquals(StrictJson.parseObject(bytes, name), migrated.getAsJsonObject("definition"));
            ScheduledEventDefinition restored = LegacyEventMigration.restore(migrated);
            assertEquals(name, restored.getId());
            assertEquals("rdp:remnant", restored.getFactionId());
        }
    }

    @Test
    public void rejectsDuplicatePropertiesAndNonJsonSyntax() {
        for (String invalid : new String[]{"{\"one\":1,\"one\":2}", "{/*comment*/\"one\":1}",
                "{\"nested\":{\"one\":false,\"one\":true}}", "{\"one\":01}", "{} {}"}) {
            try {
                StrictJson.parseObject(invalid.getBytes(StandardCharsets.UTF_8), "invalid.json");
                fail("Expected invalid JSON to be rejected");
            } catch (IOException expected) {
                assertTrue(expected.getMessage().startsWith("invalid.json"));
            }
        }
    }
}
