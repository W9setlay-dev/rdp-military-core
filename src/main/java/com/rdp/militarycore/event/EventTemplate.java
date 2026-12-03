package com.rdp.militarycore.event;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.rdp.militarycore.faction.FactionIds;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

final class EventTemplate {
    enum Trigger { PHASE, PLAYER_INCIDENT, FACTION_RECON, MISSION_COMPLETED, NATIVE_OUTCOME }
    enum Outcome { IMPACT, DEPLOYED, UNAVAILABLE }

    final String id;
    final String revision;
    final boolean enabled;
    final String faction;
    final int dimension;
    final Trigger trigger;
    final String value;
    final int timeoutTicks;
    final Map<String, Step> steps;

    private EventTemplate(String id, String revision, boolean enabled, String faction, int dimension,
                          Trigger trigger, String value, int timeoutTicks, Map<String, Step> steps) {
        this.id = id;
        this.revision = revision;
        this.enabled = enabled;
        this.faction = faction;
        this.dimension = dimension;
        this.trigger = trigger;
        this.value = value;
        this.timeoutTicks = timeoutTicks;
        this.steps = Collections.unmodifiableMap(steps);
    }

    Step first() {
        return steps.values().iterator().next();
    }

    static EventTemplate parse(JsonObject root, Map<String, ScheduledEventDefinition> actions,
                               Map<String, String> actionRevisions) {
        JsonEventScheduler.requireOnlyKeys(root, "schemaVersion", "id", "enabled", "faction", "dimension",
                "trigger", "value", "timeoutTicks", "steps");
        String id = key(root, "id");
        String faction = FactionIds.requireValid(JsonEventScheduler.requiredString(root, "faction"));
        int dimension = JsonEventScheduler.requiredInt(root, "dimension");
        boolean enabled = JsonEventScheduler.requiredBoolean(root, "enabled");
        Trigger trigger = Trigger.valueOf(JsonEventScheduler.requiredString(root, "trigger"));
        String value = JsonEventScheduler.optionalString(root, "value");
        boolean usesValue = trigger != Trigger.FACTION_RECON && trigger != Trigger.PLAYER_INCIDENT;
        if (usesValue != (value != null) || value != null && value.length() > 64) {
            throw new IllegalArgumentException("This event trigger has an invalid value");
        }
        int timeout = JsonEventScheduler.boundedInt(root, "timeoutTicks", 20, 72000);
        Map<String, Step> steps = new LinkedHashMap<>();
        StringBuilder revision = new StringBuilder(root.toString());
        for (JsonElement element : JsonEventScheduler.requiredArray(root, "steps")) {
            if (!element.isJsonObject() || steps.size() >= 12) {
                throw new IllegalArgumentException("Templates support one to twelve step objects");
            }
            JsonObject row = element.getAsJsonObject();
            JsonEventScheduler.requireOnlyKeys(row, "id", "action", "stockCost", "ownedHbmPad", "onSuccess", "onUnavailable");
            String stepId = key(row, "id");
            String actionId = JsonEventScheduler.requiredString(row, "action");
            ScheduledEventDefinition action = actions.get(actionId);
            if (action == null || action.getDimension() != dimension || !action.getFactionId().equals(faction)) {
                throw new IllegalArgumentException("Step " + stepId + " needs an action with the same faction and dimension");
            }
            int cost = row.has("stockCost") ? JsonEventScheduler.boundedInt(row, "stockCost", 1, 64) : 1;
            boolean ownedHbmPad = row.has("ownedHbmPad") && JsonEventScheduler.requiredBoolean(row, "ownedHbmPad");
            if (ownedHbmPad && action.getSpawnType() != EventSpawnType.HBM_MISSILE) {
                throw new IllegalArgumentException("ownedHbmPad requires HBM_MISSILE");
            }
            Step step = new Step(stepId, action, cost, ownedHbmPad, JsonEventScheduler.optionalString(row, "onSuccess"),
                    JsonEventScheduler.optionalString(row, "onUnavailable"));
            if (steps.put(stepId, step) != null) throw new IllegalArgumentException("Duplicate step " + stepId);
            revision.append('\n').append(actionRevisions.get(actionId));
        }
        if (steps.isEmpty()) throw new IllegalArgumentException("Templates need at least one step");
        Set<String> visited = new HashSet<>();
        validatePath(steps.values().iterator().next().id, steps, visited, new HashSet<>());
        if (visited.size() != steps.size()) throw new IllegalArgumentException("Template has unreachable steps");
        return new EventTemplate(id, fingerprint(revision.toString()), enabled, faction, dimension,
                trigger, value, timeout, steps);
    }

    static void validateOutcomeTriggers(Map<String, EventTemplate> templates) {
        for (EventTemplate template : templates.values()) {
            Set<String> ancestors = new HashSet<>();
            EventTemplate current = template;
            while (current.trigger == Trigger.NATIVE_OUTCOME) {
                if (!ancestors.add(current.id)) {
                    throw new IllegalArgumentException("Event outcome trigger cycle at " + current.id);
                }
                EventTemplate upstream = templates.get(current.value);
                if (upstream == null || !current.faction.equals(upstream.faction)
                        || upstream.dimension != current.dimension) {
                    throw new IllegalArgumentException("Event " + current.id
                            + " needs an upstream linked template in its faction and dimension");
                }
                current = upstream;
            }
        }
    }

    private static void validatePath(String id, Map<String, Step> steps, Set<String> visited, Set<String> path) {
        if (id == null) return;
        if (!path.add(id)) throw new IllegalArgumentException("Template step cycle at " + id);
        Step step = steps.get(id);
        if (step == null) throw new IllegalArgumentException("Unknown next step " + id);
        if (visited.add(id)) {
            validatePath(step.onSuccess, steps, visited, path);
            validatePath(step.onUnavailable, steps, visited, path);
        }
        path.remove(id);
    }

    private static String key(JsonObject root, String name) {
        String value = JsonEventScheduler.requiredString(root, name);
        if (!value.matches("[a-z][a-z0-9_-]{0,63}")) throw new IllegalArgumentException("Invalid " + name);
        return value;
    }

    static String fingerprint(String encoded) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(encoded.getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder(64);
            for (byte value : digest) {
                result.append(Character.forDigit((value & 255) >>> 4, 16));
                result.append(Character.forDigit(value & 15, 16));
            }
            return result.toString();
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException(unavailable);
        }
    }

    static final class Step {
        final String id;
        final ScheduledEventDefinition action;
        final int stockCost;
        final boolean ownedHbmPad;
        final String onSuccess;
        final String onUnavailable;

        Step(String id, ScheduledEventDefinition action, int stockCost, boolean ownedHbmPad,
             String onSuccess, String onUnavailable) {
            this.id = id;
            this.action = action;
            this.stockCost = stockCost;
            this.ownedHbmPad = ownedHbmPad;
            this.onSuccess = onSuccess;
            this.onUnavailable = onUnavailable;
        }

        Outcome outcome() {
            switch (action.getSpawnType()) {
                case HBM_MISSILE:
                case WARTECH_CRUISE_MISSILE:
                case WARTECH_ISKANDER_MISSILE:
                case WARTECH_LOITERING_MUNITION:
                    return Outcome.IMPACT;
                case WARTECH_MULTI_DRONE_STRIKE:
                    return "MQ9".equals(action.getVariant()) ? Outcome.UNAVAILABLE : Outcome.IMPACT;
                case WARTECH_AIR_DEFENSE_NETWORK:
                    return Outcome.DEPLOYED;
                default:
                    return Outcome.UNAVAILABLE;
            }
        }

        int entityCount() {
            switch (action.getSpawnType()) {
                case WARTECH_MULTI_DRONE_STRIKE:
                    return "GERAN5".equals(action.getVariant()) ? 4 : 6;
                case WARTECH_AIR_DEFENSE_NETWORK:
                    return action.getNetworkNodes().size();
                default:
                    return 1;
            }
        }
    }
}
