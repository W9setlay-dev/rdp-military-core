package com.rdp.militarycore.warfare.uid;

import com.google.gson.*;
import java.util.*;

/** Immutable policy; absent fields preserve the v1 defaults. */
public final class UidPolicy {
    public final int range, perimeter, movementReadings, movementTicks, cooldown, fuse, lifetime, contactLifetime;
    public final int sensorBudget, entityBudget, maxOperations;
    public UidPolicy(JsonObject json) {
        Set<String> allowed = new HashSet<>(Arrays.asList("range", "perimeter", "movementReadings", "movementTicks",
                "cooldown", "fuse", "lifetime", "contactLifetime", "sensorBudget", "entityBudget", "maxOperations"));
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) if (!allowed.contains(entry.getKey())) throw new IllegalArgumentException("Unknown UID policy " + entry.getKey());
        range = number(json, "range", 48, 8, 96); perimeter = number(json, "perimeter", 8, 0, 16);
        movementReadings = number(json, "movementReadings", 3, 2, 10); movementTicks = number(json, "movementTicks", 40, 20, 200);
        cooldown = number(json, "cooldown", 600, 100, 72000); fuse = number(json, "fuse", 40, 20, 200);
        lifetime = number(json, "lifetime", 1200, 100, 72000); contactLifetime = number(json, "contactLifetime", 200, 40, 1200);
        sensorBudget = number(json, "sensorBudget", 16, 1, 64); entityBudget = number(json, "entityBudget", 128, 1, 256);
        maxOperations = number(json, "maxOperations", 4096, 16, 16384);
    }
    public static UidPolicy defaults() { return new UidPolicy(new JsonObject()); }
    public static boolean playerThreat(boolean exempt, boolean hostile, boolean entryGranted) {
        return !exempt && (hostile || !entryGranted);
    }
    public static int number(JsonObject json, String key, int fallback, int min, int max) {
        if (!json.has(key)) return fallback;
        JsonElement value = json.get(key);
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber() || !value.getAsString().matches("[0-9]+"))
            throw new IllegalArgumentException("Invalid UID " + key);
        int result = value.getAsInt();
        if (result < min || result > max) throw new IllegalArgumentException("Out of range UID " + key);
        return result;
    }
}
