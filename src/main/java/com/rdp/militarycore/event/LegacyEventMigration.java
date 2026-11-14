package com.rdp.militarycore.event;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.GsonBuilder;
import com.rdp.militarycore.config.StrictJson;

import java.io.IOException;
import java.util.Map;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** V2 transport for a lossless v1 definition, interpreted by its original scheduler. */
public final class LegacyEventMigration {
    private LegacyEventMigration() { }

    /** Produces a reviewable copy and receipt outside the active event directory. */
    public static String stage(Path input, Path outputDirectory) throws IOException {
        byte[] source = StrictJson.readBytes(input);
        JsonObject converted = convert(source, input.getFileName().toString());
        byte[] payload = (new GsonBuilder().setPrettyPrinting().create().toJson(converted) + "\n")
                .getBytes(StandardCharsets.UTF_8);
        String hash = fingerprint(source);
        String filename = input.getFileName().toString();
        JsonObject receipt = new JsonObject();
        receipt.addProperty("source", filename);
        receipt.addProperty("sourceSha256", hash);
        receipt.addProperty("convertedSha256", fingerprint(payload));
        receipt.addProperty("event", converted.get("id").getAsString());
        Path staging = outputDirectory.resolve(hash + "-" + filename);
        Files.createDirectories(staging);
        writeOnce(staging.resolve("original.json"), source);
        writeOnce(staging.resolve("converted.json"), payload);
        writeOnce(staging.resolve("receipt.json"), receipt.toString().getBytes(StandardCharsets.UTF_8));
        return staging.toString();
    }

    private static void writeOnce(Path path, byte[] bytes) throws IOException {
        try {
            Files.write(path, bytes, StandardOpenOption.CREATE_NEW);
        } catch (java.nio.file.FileAlreadyExistsException exists) {
            if (!java.util.Arrays.equals(StrictJson.readBytes(path), bytes)) {
                throw new IOException("Staged migration file differs at " + path, exists);
            }
        }
    }

    private static String fingerprint(byte[] bytes) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
            StringBuilder hex = new StringBuilder(64);
            for (byte value : digest) {
                hex.append(Character.forDigit((value & 0xff) >>> 4, 16));
                hex.append(Character.forDigit(value & 0xf, 16));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException(unavailable);
        }
    }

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
