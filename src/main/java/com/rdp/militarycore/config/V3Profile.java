package com.rdp.militarycore.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Set;

/** The executable V3 access-response profile. Reference-only scenarios are not executable settings. */
public final class V3Profile {
    public final String name;
    public final String revision;
    public final int noticeCooldown;
    public final int noticeLifetime;

    private V3Profile(String name, String revision, int noticeCooldown, int noticeLifetime) {
        this.name = name;
        this.revision = revision;
        this.noticeCooldown = noticeCooldown;
        this.noticeLifetime = noticeLifetime;
    }

    public static V3Profile load(Path file) throws IOException {
        if (Files.notExists(file)) return null;
        byte[] bytes = StrictJson.readBytes(file);
        JsonObject document = StrictJson.parseObject(bytes, file.toString());
        Set<String> keys = new java.util.HashSet<>(java.util.Arrays.asList(
                "schema_version", "profile", "notice_cooldown_ticks", "notice_lifetime_ticks"));
        for (java.util.Map.Entry<String, JsonElement> entry : document.entrySet()) {
            if (!keys.remove(entry.getKey())) throw new IOException("Unknown V3 profile field " + entry.getKey());
        }
        if (!keys.isEmpty()) throw new IOException("Missing V3 profile fields " + keys);
        integer(document, "schema_version", 3, 3);
        JsonElement profile = document.get("profile");
        if (!profile.isJsonPrimitive() || !profile.getAsJsonPrimitive().isString()
                || !profile.getAsString().matches("balanced-post-harvest|hardcore-ongoing-collapse|story|debug-fixture|minimal-safe")) {
            throw new IOException("Unknown V3 profile");
        }
        int cooldown = integer(document, "notice_cooldown_ticks", 20, 72000);
        int lifetime = integer(document, "notice_lifetime_ticks", 10, cooldown);
        return new V3Profile(profile.getAsString(), hash(bytes), cooldown, lifetime);
    }

    private static int integer(JsonObject document, String key, int low, int high) throws IOException {
        JsonElement value = document.get(key);
        if (value instanceof JsonPrimitive && ((JsonPrimitive) value).isNumber()) {
            try {
                int number = value.getAsBigDecimal().intValueExact();
                if (number >= low && number <= high) return number;
            } catch (ArithmeticException invalid) {
                // Report the valid range below.
            }
        }
        throw new IOException(key + " must be an integer from " + low + " through " + high);
    }

    private static String hash(byte[] bytes) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
            StringBuilder hex = new StringBuilder(64);
            for (byte value : digest) {
                hex.append(Character.forDigit((value & 255) >>> 4, 16));
                hex.append(Character.forDigit(value & 15, 16));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException failure) {
            throw new IllegalStateException(failure);
        }
    }
}
