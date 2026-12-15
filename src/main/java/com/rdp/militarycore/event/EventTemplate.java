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
    enum Trigger {
        PHASE, PLAYER_INCIDENT, FACTION_RECON, MISSION_COMPLETED, NATIVE_OUTCOME, HBM_INTERCEPTION,
        FACTION_CONTACT, HOSTILE_THREAT, WAR_FRONT, COUNTERSTRIKE, COUNTERSTRIKE_RECON, CONTAINED;

        boolean isCombatContact() {
            return this == FACTION_CONTACT || this == HOSTILE_THREAT;
        }
    }
    enum Outcome { IMPACT, DEPLOYED, RECON_ARRIVAL, PATROL_RETURN, TRANSPORT_RETURN }

    final String id;
    final String revision;
    final boolean enabled;
    final String faction;
    final int dimension;
    final Trigger trigger;
    final String value;
    final int timeoutTicks;
    final Integer maximumReputation;
    final int cooldownTicks;
    final Map<String, Step> steps;

    private EventTemplate(String id, String revision, boolean enabled, String faction, int dimension,
                          Trigger trigger, String value, int timeoutTicks, Integer maximumReputation,
                          int cooldownTicks, Map<String, Step> steps) {
        this.id = id;
        this.revision = revision;
        this.enabled = enabled;
        this.faction = faction;
        this.dimension = dimension;
        this.trigger = trigger;
        this.value = value;
        this.timeoutTicks = timeoutTicks;
        this.maximumReputation = maximumReputation;
        this.cooldownTicks = cooldownTicks;
        this.steps = Collections.unmodifiableMap(steps);
    }

    Step first() {
        return steps.values().iterator().next();
    }

    /** Native launch assignments and outcome receipts are mandatory for sensor-driven responses. */
    static EventTemplate counterstrike(ScheduledEventDefinition action, String revision, boolean recon) {
        boolean hbm = action.getSpawnType() == EventSpawnType.HBM_MISSILE;
        String phase = action.getTriggerPhase().matches("(harvest|flood):[A-Z][A-Z0-9_]{0,47}") ? action.getTriggerPhase() : null;
        Step step = new Step("respond", action, 1, hbm, true, phase, 1, null, 1, null, null, null);
        String id = (recon ? "projectile-recon-" : "counterstrike-") + fingerprint(action.getId()).substring(0, 16);
        return new EventTemplate(id, fingerprint("projectile-response-v1/" + revision), action.isEnabled(), action.getFactionId(),
                action.getDimension(), recon ? Trigger.COUNTERSTRIKE_RECON : Trigger.COUNTERSTRIKE, null, 1200, null, 1200,
                Collections.singletonMap(step.id, step));
    }

    static EventTemplate containedArtillery(ScheduledEventDefinition action, String revision, String gameStage) {
        Step step = new Step("deploy", action, 0, false, false, null, 0, null, 1, null, null, null);
        ScheduledEventDefinition.EscalationTrigger gate = action.getEscalationTrigger();
        Integer maximumReputation = gate != null
                && gate.getMode() == ScheduledEventDefinition.EscalationTrigger.Mode.HOSTILE_PLAYER_INCIDENT
                ? gate.getMinimumReputation() : null;
        return new EventTemplate(action.getId(), revision, action.isEnabled(), action.getFactionId(),
                action.getDimension(), Trigger.CONTAINED, gameStage, action.getDelayTicks() + 200, maximumReputation, 0,
                Collections.singletonMap(step.id, step));
    }

    static EventTemplate parse(JsonObject root, Map<String, ScheduledEventDefinition> actions,
                               Map<String, String> actionRevisions) {
        JsonEventScheduler.requireOnlyKeys(root, "schemaVersion", "id", "enabled", "faction", "dimension",
                "trigger", "value", "timeoutTicks", "maximumReputation", "cooldownTicks", "steps");
        String id = key(root, "id");
        String faction = FactionIds.requireValid(JsonEventScheduler.requiredString(root, "faction"));
        int dimension = JsonEventScheduler.requiredInt(root, "dimension");
        boolean enabled = JsonEventScheduler.requiredBoolean(root, "enabled");
        Trigger trigger = Trigger.valueOf(JsonEventScheduler.requiredString(root, "trigger"));
        if (trigger == Trigger.CONTAINED) throw new IllegalArgumentException("CONTAINED is a server submission context");
        String value = JsonEventScheduler.optionalString(root, "value");
        boolean usesValue = trigger != Trigger.FACTION_RECON && trigger != Trigger.PLAYER_INCIDENT
                && trigger != Trigger.HBM_INTERCEPTION && trigger != Trigger.COUNTERSTRIKE && trigger != Trigger.COUNTERSTRIKE_RECON;
        if (usesValue != (value != null) || value != null && value.length() > 64) {
            throw new IllegalArgumentException("This event trigger has an invalid value");
        }
        if (trigger == Trigger.FACTION_CONTACT || trigger == Trigger.WAR_FRONT) {
            value = FactionIds.requireValid(value);
            if (value.equals(faction)) throw new IllegalArgumentException("value must identify the opposing faction");
        }
        if (trigger == Trigger.HOSTILE_THREAT && !value.matches("[a-z0-9_.-]+")) {
            throw new IllegalArgumentException("value must be the hostile mob registry namespace: " + value);
        }
        int cooldown = root.has("cooldownTicks")
                ? JsonEventScheduler.boundedInt(root, "cooldownTicks", 20, 72000) : 1200;
        if (root.has("cooldownTicks") && !trigger.isCombatContact() && trigger != Trigger.WAR_FRONT
                && trigger != Trigger.COUNTERSTRIKE && trigger != Trigger.COUNTERSTRIKE_RECON) {
            throw new IllegalArgumentException("cooldownTicks requires a combat contact trigger");
        }
        int timeout = JsonEventScheduler.boundedInt(root, "timeoutTicks", 20, 72000);
        Integer maximumReputation = root.has("maximumReputation")
                ? JsonEventScheduler.boundedInt(root, "maximumReputation", -100, 0) : null;
        if (maximumReputation != null && trigger != Trigger.PLAYER_INCIDENT) {
            throw new IllegalArgumentException("maximumReputation requires PLAYER_INCIDENT");
        }
        Map<String, Step> steps = new LinkedHashMap<>();
        StringBuilder revision = new StringBuilder(root.toString());
        for (JsonElement element : JsonEventScheduler.requiredArray(root, "steps")) {
            if (!element.isJsonObject() || steps.size() >= 12) {
                throw new IllegalArgumentException("Templates support one to twelve step objects");
            }
            JsonObject row = element.getAsJsonObject();
            JsonEventScheduler.requireOnlyKeys(row, "id", "action", "stockCost", "ownedHbmPad",
                    "siteOrigin", "requiredPhase", "maxConcurrent", "squad", "minimumPassengers", "airspace", "onSuccess", "onUnavailable");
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
            boolean siteOrigin = row.has("siteOrigin") && JsonEventScheduler.requiredBoolean(row, "siteOrigin");
            String requiredPhase = JsonEventScheduler.optionalString(row, "requiredPhase");
            if (requiredPhase != null && !requiredPhase.matches("(harvest|flood):[A-Z][A-Z0-9_]{0,47}")) {
                throw new IllegalArgumentException("Step " + stepId + " has invalid requiredPhase " + requiredPhase);
            }
            int maxConcurrent = row.has("maxConcurrent")
                    ? JsonEventScheduler.boundedInt(row, "maxConcurrent", 1, 5) : 0;
            if (trigger == Trigger.WAR_FRONT && !siteOrigin) {
                throw new IllegalArgumentException("WAR_FRONT requires a native site origin for every step");
            }
            if ((trigger == Trigger.COUNTERSTRIKE || trigger == Trigger.COUNTERSTRIKE_RECON)
                    && (!siteOrigin || trigger == Trigger.COUNTERSTRIKE_RECON && action.getSpawnType() != EventSpawnType.WARTECH_UAV
                    || trigger == Trigger.COUNTERSTRIKE && !(action.getSpawnType() == EventSpawnType.WARTECH_MLRS_DEPLOYMENT
                        || ownedHbmPad && "GENERIC".equals(action.getVariant()))))
                throw new IllegalArgumentException("Counterstrike requires a conventional owned native launcher; recon requires a site UAV");
            boolean transport = action.getSpawnType() == EventSpawnType.SITE_TRANSPORT;
            String squad = JsonEventScheduler.optionalString(row, "squad");
            if (transport != (squad != null) || squad != null && !squad.matches("[a-z][a-z0-9_]{0,31}")
                    || !transport && row.has("minimumPassengers")) {
                throw new IllegalArgumentException("Step " + stepId + " requires a site squad for SITE_TRANSPORT; squad=" + squad);
            }
            int minimumPassengers = row.has("minimumPassengers") ? JsonEventScheduler.boundedInt(row,
                    "minimumPassengers", 1, com.rdp.militarycore.ai.squad.SquadRecord.MAX_MEMBERS - 1) : 1;
            String airspace = JsonEventScheduler.optionalString(row, "airspace");
            if (airspace != null && (trigger != Trigger.WAR_FRONT || !airspace.matches("PERMISSIVE|NOT_DENIED|DENIED"))) {
                throw new IllegalArgumentException("Step " + stepId + " has invalid airspace policy");
            }
            Step step = new Step(stepId, action, cost, ownedHbmPad, siteOrigin, requiredPhase, maxConcurrent, squad, minimumPassengers,
                    airspace, JsonEventScheduler.optionalString(row, "onSuccess"), JsonEventScheduler.optionalString(row, "onUnavailable"));
            if (trigger.isCombatContact() && action.getSpawnType() == EventSpawnType.WARTECH_ARTILLERY) {
                throw new IllegalArgumentException("Step " + stepId + " action " + actionId
                        + " lacks a physical artillery assignment interface");
            }
            if ((step.outcome() == Outcome.PATROL_RETURN || transport) && !siteOrigin) {
                throw new IllegalArgumentException("Step " + stepId + " needs siteOrigin for " + action.getSpawnType());
            }
            if (transport && !trigger.isCombatContact() && trigger != Trigger.PLAYER_INCIDENT && trigger != Trigger.WAR_FRONT) {
                throw new IllegalArgumentException("Step " + stepId + " requires a trigger with a responding site for SITE_TRANSPORT");
            }
            if (siteOrigin && !ownedHbmPad && step.outcome() != Outcome.RECON_ARRIVAL
                    && step.outcome() != Outcome.PATROL_RETURN && !transport
                    && !((trigger == Trigger.FACTION_RECON || trigger == Trigger.WAR_FRONT || trigger == Trigger.COUNTERSTRIKE)
                            && (action.getSpawnType() == EventSpawnType.WARTECH_MLRS_DEPLOYMENT
                            || action.getSpawnType() == EventSpawnType.WARTECH_CRUISE_MISSILE))) {
                throw new IllegalArgumentException("siteOrigin requires a site ground mission, owned HBM pad, WarTech UAV, recon-assigned MLRS or recon-assigned cruise missile");
            }
            if (steps.put(stepId, step) != null) throw new IllegalArgumentException("Duplicate step " + stepId);
            revision.append('\n').append(actionRevisions.get(actionId));
        }
        if (steps.isEmpty()) throw new IllegalArgumentException("Templates need at least one step");
        Set<String> visited = new HashSet<>();
        validatePath(steps.values().iterator().next().id, steps, visited, new HashSet<>());
        if (visited.size() != steps.size()) throw new IllegalArgumentException("Template has unreachable steps");
        return new EventTemplate(id, fingerprint(revision.toString()), enabled, faction, dimension,
                trigger, value, timeout, maximumReputation, cooldown, steps);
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
        final boolean siteOrigin;
        final String requiredPhase;
        final int maxConcurrent;
        final String squad;
        final int minimumPassengers;
        final String airspace;
        final String onSuccess;
        final String onUnavailable;

        Step(String id, ScheduledEventDefinition action, int stockCost, boolean ownedHbmPad, boolean siteOrigin,
             String requiredPhase, int maxConcurrent, String squad, int minimumPassengers, String airspace,
             String onSuccess, String onUnavailable) {
            this.id = id;
            this.action = action;
            this.stockCost = stockCost;
            this.ownedHbmPad = ownedHbmPad;
            this.siteOrigin = siteOrigin;
            this.requiredPhase = requiredPhase;
            this.maxConcurrent = maxConcurrent;
            this.squad = squad;
            this.minimumPassengers = minimumPassengers;
            this.airspace = airspace;
            this.onSuccess = onSuccess;
            this.onUnavailable = onUnavailable;
        }

        Outcome outcome() {
            switch (action.getSpawnType()) {
                case SITE_PATROL:
                    return Outcome.PATROL_RETURN;
                case SITE_TRANSPORT:
                    return Outcome.TRANSPORT_RETURN;
                case HBM_MISSILE:
                case WARTECH_CRUISE_MISSILE:
                case WARTECH_ISKANDER_MISSILE:
                case WARTECH_LOITERING_MUNITION:
                    return Outcome.IMPACT;
                case WARTECH_MULTI_DRONE_STRIKE:
                    return "MQ9".equals(action.getVariant()) ? Outcome.RECON_ARRIVAL : Outcome.IMPACT;
                case WARTECH_UAV:
                    return Outcome.RECON_ARRIVAL;
                case WARTECH_AIR_DEFENSE_NETWORK:
                case WARTECH_ARTILLERY:
                    return Outcome.DEPLOYED;
                case WARTECH_MLRS_DEPLOYMENT:
                    return Outcome.IMPACT;
            }
            throw new IllegalStateException("Unrecognized event action " + action.getSpawnType());
        }

        int entityCount() {
            switch (action.getSpawnType()) {
                case WARTECH_MULTI_DRONE_STRIKE:
                    return "MQ9".equals(action.getVariant()) ? 3 : "GERAN5".equals(action.getVariant()) ? 4 : 6;
                case WARTECH_AIR_DEFENSE_NETWORK:
                    return action.getNetworkNodes().size();
                default:
                    return 1;
            }
        }
    }
}
