package com.rdp.militarycore.event;

import com.google.gson.JsonObject;
import com.rdp.militarycore.config.StrictJson;
import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.Assert.*;

public class LegacyEventMigrationTest {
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
