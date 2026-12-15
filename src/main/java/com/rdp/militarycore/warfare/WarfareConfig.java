package com.rdp.militarycore.warfare;

import com.google.gson.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.io.IOException;
import java.util.*;

/** Validated policy snapshot. A failed reload cannot mutate the published snapshot. */
public final class WarfareConfig {
    public final com.rdp.militarycore.warfare.uid.UidPolicy uid;
    public final int fusionTicks, contactLifetime, sensorBudget, sensorRange, maskTicks, deconflictionTicks, gridSize;
    public final int factionLimit, dimensionLimit, strategicLimit, casLimit, seadLimit, interdictionLimit;
    public final int convoySpinupTicks, movingRadarPercent, trenchCost;
    public final int trackFreshTicks, trackingBudget, satelliteScanTicks, counterstrikeCooldown, sourceLifetime;
    public final int sourceConfidencePercent, sourceUncertaintyBlocks;
    private WarfareConfig(JsonObject json) {
        Set<String> keys = new HashSet<>(Arrays.asList("version", "fusionTicks", "contactLifetime", "sensorBudget", "sensorRange", "maskTicks",
                "deconflictionTicks", "gridSize", "factionLimit", "dimensionLimit", "strategicLimit", "casLimit", "seadLimit",
                "interdictionLimit", "convoySpinupTicks", "movingRadarPercent", "trenchCost", "uid",
                "trackFreshTicks", "trackingBudget", "satelliteScanTicks", "counterstrikeCooldown", "sourceLifetime",
                "sourceConfidencePercent", "sourceUncertaintyBlocks"));
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) if (!keys.contains(entry.getKey())) throw new IllegalArgumentException("Unknown warfare policy " + entry.getKey());
        if (integer(json, "version", 1, 1, 1) != 1) throw new IllegalArgumentException("Unsupported warfare policy");
        fusionTicks = integer(json, "fusionTicks", 10, 1, 200);
        contactLifetime = integer(json, "contactLifetime", 200, 10, 72000);
        sensorBudget = integer(json, "sensorBudget", 16, 1, 128);
        sensorRange = integer(json, "sensorRange", 64, 8, 128);
        maskTicks = integer(json, "maskTicks", 100, 1, 72000);
        deconflictionTicks = integer(json, "deconflictionTicks", 1200, 1, 72000);
        gridSize = integer(json, "gridSize", 32, 1, 256);
        factionLimit = integer(json, "factionLimit", 2, 1, 128);
        dimensionLimit = integer(json, "dimensionLimit", 5, 1, 128);
        strategicLimit = integer(json, "strategicLimit", 2, 1, 128);
        casLimit = integer(json, "casLimit", 2, 1, 128);
        seadLimit = integer(json, "seadLimit", 1, 1, 128);
        interdictionLimit = integer(json, "interdictionLimit", 1, 1, 128);
        convoySpinupTicks = integer(json, "convoySpinupTicks", 100, 1, 72000);
        movingRadarPercent = integer(json, "movingRadarPercent", 25, 0, 100);
        trenchCost = integer(json, "trenchCost", 4, 1, 4096);
        trackFreshTicks = integer(json, "trackFreshTicks", 40, 1, 200);
        trackingBudget = integer(json, "trackingBudget", 64, 1, 256);
        satelliteScanTicks = integer(json, "satelliteScanTicks", 20, 10, 1200);
        counterstrikeCooldown = integer(json, "counterstrikeCooldown", 1200, 200, 72000);
        sourceLifetime = integer(json, "sourceLifetime", 1200, 200, 72000);
        sourceConfidencePercent = integer(json, "sourceConfidencePercent", 80, 60, 100);
        sourceUncertaintyBlocks = integer(json, "sourceUncertaintyBlocks", 16, 1, 32);
        uid = new com.rdp.militarycore.warfare.uid.UidPolicy(json.has("uid") ? json.getAsJsonObject("uid") : new JsonObject());
    }
    public static WarfareConfig defaults() { return new WarfareConfig(new JsonObject()); }
    public static void installDefault(Path path) throws IOException {
        if (Files.exists(path)) return;
        Files.createDirectories(path.getParent());
        try (java.io.InputStream input = WarfareConfig.class.getResourceAsStream("/config/rdp-military-core/v3/war-policy.json")) {
            if (input == null) throw new IOException("Packaged warfare policy missing");
            try { Files.copy(input, path); }
            catch (FileAlreadyExistsException concurrentInstall) { /* Preserve an existing operator configuration. */ }
        }
    }
    public static WarfareConfig read(Path path) throws IOException {
        if (!Files.exists(path)) return defaults();
        if (Files.size(path) > 16384) throw new IllegalArgumentException("Warfare policy too large");
        return new WarfareConfig(com.rdp.militarycore.config.StrictJson.parseObject(Files.readAllBytes(path), path.toString()));
    }
    private static int integer(JsonObject json, String key, int fallback, int min, int max) {
        if (!json.has(key)) return fallback;
        JsonElement value = json.get(key);
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber() || !value.getAsString().matches("[0-9]+")) throw new IllegalArgumentException("Invalid " + key);
        int result = value.getAsInt();
        if (result < min || result > max) throw new IllegalArgumentException("Out of range " + key);
        return result;
    }
}
