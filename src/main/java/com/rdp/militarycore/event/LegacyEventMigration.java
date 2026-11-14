package com.rdp.militarycore.event;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.rdp.militarycore.config.StrictJson;

import java.io.IOException;
import java.util.Map;

/** V2 transport for a lossless v1 definition, interpreted by its original scheduler. */
public final class LegacyEventMigration {
    private LegacyEventMigration() { }

    public static JsonObject convert(byte[] legacyJson, String source) throws IOException {
        JsonObject legacy = StrictJson.parseObject(legacyJson, source);
        ScheduledEventDefinition definition = JsonEventScheduler.parseDefinition(legacy);
        JsonObject migrated = new JsonObject();
        migrated.addProperty("schemaVersion", 2);
        migrated.addProperty("id", definition.getId());
        migrated.addProperty("kind", "legacy_phase_event");
        migrated.add("definition", legacy);
        return migrated;
    }

    public static ScheduledEventDefinition restore(JsonObject migrated) {
        for (Map.Entry<String, JsonElement> entry : migrated.entrySet()) {
            String key = entry.getKey();
            if (!"schemaVersion".equals(key) && !"id".equals(key)
                    && !"kind".equals(key) && !"definition".equals(key)) {
                throw new IllegalArgumentException("Unknown legacy event envelope property " + key);
            }
        }
        if (!migrated.has("schemaVersion") || !migrated.get("schemaVersion").isJsonPrimitive()
                || !migrated.getAsJsonPrimitive("schemaVersion").isNumber()
                || !migrated.get("schemaVersion").getAsString().equals("2")
                || !migrated.has("kind") || !migrated.get("kind").isJsonPrimitive()
                || !"legacy_phase_event".equals(migrated.get("kind").getAsString())
                || !migrated.has("definition") || !migrated.get("definition").isJsonObject()
                || !migrated.has("id") || !migrated.get("id").isJsonPrimitive()
                || !migrated.getAsJsonPrimitive("id").isString()) {
            throw new IllegalArgumentException("Invalid legacy event envelope");
        }
        ScheduledEventDefinition definition = JsonEventScheduler.parseDefinition(migrated.getAsJsonObject("definition"));
        if (!definition.getId().equals(migrated.get("id").getAsString())) {
            throw new IllegalArgumentException("Legacy event ID disagrees with definition");
        }
        return definition;
    }
}
