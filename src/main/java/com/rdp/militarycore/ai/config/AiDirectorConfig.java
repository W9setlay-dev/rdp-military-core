package com.rdp.militarycore.ai.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.rdp.militarycore.config.StrictJson;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public final class AiDirectorConfig {
    private static final String FILE = "director.json";
    public final String revision;
    public final int intervalTicks;
    public final int actorsPerDimension;
    public final int budgetMicros;
    public final int evaluationsPerTick;
    public final int pathTimeoutTicks;
    public final Map<String, Shift> roles;

    private AiDirectorConfig(String revision, int intervalTicks, int actorsPerDimension, int budgetMicros,
                             int evaluationsPerTick, int pathTimeoutTicks, Map<String, Shift> roles) {
        this.revision = revision;
        this.intervalTicks = intervalTicks;
        this.actorsPerDimension = actorsPerDimension;
        this.budgetMicros = budgetMicros;
        this.evaluationsPerTick = evaluationsPerTick;
        this.pathTimeoutTicks = pathTimeoutTicks;
        this.roles = Collections.unmodifiableMap(roles);
    }

    public static AiDirectorConfig load(Path directory) throws IOException {
        Path path = directory.resolve(FILE);
        byte[] bytes = Files.exists(path) ? StrictJson.readBytes(path) : defaults();
        JsonObject root = StrictJson.parseObject(bytes, path.toString());
        for (Map.Entry<String, JsonElement> field : root.entrySet()) {
            if (!java.util.Arrays.asList("schemaVersion", "profile", "evaluationIntervalTicks",
                    "maxNativeActorsPerDimension", "tickBudgetMicros", "roles", "evaluationsPerTick",
                    "pathTimeoutTicks").contains(field.getKey())) {
                throw new IOException("Unknown director setting " + field.getKey());
            }
        }
        if (!root.has("profile") || !root.get("profile").isJsonPrimitive()
                || !root.getAsJsonPrimitive("profile").isString()
                || !root.get("profile").getAsString().matches("[a-z][a-z0-9_-]{0,47}")) {
            throw new IOException("Invalid director settings or unknown profile");
        }
        integer(root, "schemaVersion", 1, 1);
        int interval = integer(root, "evaluationIntervalTicks", 20, 1_200);
        int cap = integer(root, "maxNativeActorsPerDimension", 1, 32);
        int budget = integer(root, "tickBudgetMicros", 100, 1_500);
        JsonElement roleRows = root.get("roles");
        if (roleRows == null || !roleRows.isJsonObject() || roleRows.getAsJsonObject().entrySet().isEmpty()
                || roleRows.getAsJsonObject().entrySet().size() > 32) {
            throw new IOException("Expected a bounded roles object");
        }
        Map<String, Shift> roles = new HashMap<>();
        for (Map.Entry<String, JsonElement> entry : roleRows.getAsJsonObject().entrySet()) {
            if (!entry.getKey().matches("[a-z][a-z0-9_]{0,31}") || !entry.getValue().isJsonObject()) {
                throw new IOException("Invalid role " + entry.getKey());
            }
            JsonObject row = entry.getValue().getAsJsonObject();
            if (row.entrySet().size() != 2) throw new IOException("Expected dutyStart and dutyDuration");
            roles.put(entry.getKey(), new Shift(integer(row, "dutyStart", 0, 23_999),
                    integer(row, "dutyDuration", 1, 23_999)));
        }
        int evaluations = root.has("evaluationsPerTick") ? integer(root, "evaluationsPerTick", 1, 32) : 8;
        int timeout = root.has("pathTimeoutTicks") ? integer(root, "pathTimeoutTicks", 20, 1200) : 200;
        return new AiDirectorConfig(hash(bytes), interval, cap, budget, evaluations, timeout, roles);
    }

    private static int integer(JsonObject row, String field, int min, int max) throws IOException {
        JsonElement value = row.get(field);
        if (value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
            try {
                int number = value.getAsBigDecimal().intValueExact();
                if (number >= min && number <= max) return number;
            } catch (ArithmeticException ignored) {
                // Report the accepted integer range below.
            }
        }
        throw new IOException(field + " must be an integer in " + min + ".." + max);
    }

    private static byte[] defaults() throws IOException {
        try (InputStream input = AiDirectorConfig.class.getResourceAsStream("/military-ai/" + FILE)) {
            if (input == null) throw new IOException("Packaged AI director defaults missing");
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) bytes.write(buffer, 0, count);
            return bytes.toByteArray();
        }
    }

    private static String hash(byte[] bytes) {
        try {
            StringBuilder hex = new StringBuilder(64);
            for (byte b : MessageDigest.getInstance("SHA-256").digest(bytes)) {
                hex.append(Character.forDigit((b >>> 4) & 15, 16));
                hex.append(Character.forDigit(b & 15, 16));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    public static final class Shift {
        public final int dutyStart;
        public final int dutyDuration;

        private Shift(int dutyStart, int dutyDuration) {
            this.dutyStart = dutyStart;
            this.dutyDuration = dutyDuration;
        }

        public boolean onDuty(long time) {
            return onDuty(time, 0);
        }

        public boolean onDuty(long time, int extraDutyTicks) {
            int duration = Math.min(23_999, dutyDuration + extraDutyTicks);
            return Math.floorMod(time % 24_000L - dutyStart, 24_000L) < duration;
        }
    }
}
