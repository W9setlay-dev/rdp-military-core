package com.rdp.militarycore.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.rdp.militarycore.faction.FactionIds;
import com.rdp.militarycore.simulation.SiteBounds;
import net.minecraft.util.math.BlockPos;

import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Policy assignments are explicit per faction and linked event template. */
public final class StructureCombatConfig {
    public enum Policy { CAPTURE_ONLY, BOUNDED, WAR_ZONE }

    public static final StructureCombatConfig DEFAULTS =
            new StructureCombatConfig(Collections.emptyMap(), Collections.emptyMap(), Collections.emptyMap());
    public final Map<String, Assignment> assignments;
    public final Map<String, Area> areas;
    public final Map<UUID, Policy> objectives;

    private StructureCombatConfig(Map<String, Assignment> assignments, Map<String, Area> areas,
                                  Map<UUID, Policy> objectives) {
        this.assignments = Collections.unmodifiableMap(assignments);
        this.areas = Collections.unmodifiableMap(areas);
        this.objectives = Collections.unmodifiableMap(objectives);
    }

    static StructureCombatConfig read(JsonElement value) throws IOException {
        if (value == null) return DEFAULTS;
        try {
            JsonObject root = object(value);
            onlyKeys(root, "assignments", "areas", "objectives");
            Map<UUID, Policy> objectives = new LinkedHashMap<>();
            for (Map.Entry<String, JsonElement> entry : section(root, "objectives").entrySet()) {
                UUID id = uuid(entry.getKey());
                if (objectives.putIfAbsent(id, policy(entry.getValue())) != null) {
                    throw new IllegalArgumentException("Duplicate objective " + id);
                }
            }
            Map<String, Area> areas = new LinkedHashMap<>();
            for (Map.Entry<String, JsonElement> entry : section(root, "areas").entrySet()) {
                String id = key(entry.getKey());
                JsonObject row = object(entry.getValue());
                onlyKeys(row, "policy", "dimension", "min", "max", "site", "player", "attacker", "defender");
                Policy policy = policy(row.get("policy"));
                UUID site = optionalUuid(row, "site");
                UUID player = optionalUuid(row, "player");
                String attacker = faction(row, "attacker");
                String defender = row.has("defender") ? faction(row, "defender") : null;
                if (policy == Policy.CAPTURE_ONLY || attacker.equals(defender)
                        || (policy == Policy.BOUNDED && ((site == null) == (player == null) || defender != null))
                        || (policy == Policy.WAR_ZONE && (site != null || ((defender == null) == (player == null))))) {
                    throw new IllegalArgumentException("Invalid parties or objective for area " + id);
                }
                SiteBounds bounds = new SiteBounds(integer(row.get("dimension")), position(row.get("min")),
                        position(row.get("max")));
                areas.put(id, new Area(policy, bounds, site, player, attacker, defender));
            }
            Map<String, Assignment> assignments = new LinkedHashMap<>();
            for (Map.Entry<String, JsonElement> entry : section(root, "assignments").entrySet()) {
                JsonObject row = object(entry.getValue());
                onlyKeys(row, "faction", "template", "area");
                String faction = faction(row, "faction");
                String template = key(string(row.get("template")));
                String area = key(string(row.get("area")));
                if (!areas.containsKey(area) || !faction.equals(areas.get(area).attacker)) {
                    throw new IllegalArgumentException("Unknown or unauthorized area " + area);
                }
                if (assignments.putIfAbsent(faction + "/" + template, new Assignment(faction, template, area)) != null) {
                    throw new IllegalArgumentException("Duplicate policy assignment for " + faction + "/" + template);
                }
            }
            return new StructureCombatConfig(assignments, areas, objectives);
        } catch (IllegalArgumentException | ArithmeticException invalid) {
            throw new IOException("Invalid structure_combat settings: " + invalid.getMessage(), invalid);
        }
    }

    private static JsonObject section(JsonObject root, String name) {
        JsonObject section = root.has(name) ? object(root.get(name)) : new JsonObject();
        if (section.size() > 256) throw new IllegalArgumentException("Too many " + name);
        return section;
    }

    private static void onlyKeys(JsonObject row, String... keys) {
        for (Map.Entry<String, JsonElement> entry : row.entrySet()) {
            if (!java.util.Arrays.asList(keys).contains(entry.getKey())) {
                throw new IllegalArgumentException("Unknown field " + entry.getKey());
            }
        }
    }

    private static JsonObject object(JsonElement value) {
        if (value == null || !value.isJsonObject()) throw new IllegalArgumentException("Expected an object");
        return value.getAsJsonObject();
    }

    private static String string(JsonElement value) {
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
            throw new IllegalArgumentException("Expected a string");
        }
        return value.getAsString();
    }

    private static int integer(JsonElement value) {
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException("Expected an integer");
        }
        return value.getAsBigDecimal().intValueExact();
    }

    private static BlockPos position(JsonElement value) {
        if (value == null || !value.isJsonArray() || value.getAsJsonArray().size() != 3) {
            throw new IllegalArgumentException("Expected three position coordinates");
        }
        return new BlockPos(integer(value.getAsJsonArray().get(0)), integer(value.getAsJsonArray().get(1)),
                integer(value.getAsJsonArray().get(2)));
    }

    private static UUID uuid(String value) {
        UUID id = UUID.fromString(value);
        if (!id.toString().equals(value)) throw new IllegalArgumentException("Expected a canonical UUID");
        return id;
    }

    private static UUID optionalUuid(JsonObject row, String name) {
        return row.has(name) ? uuid(string(row.get(name))) : null;
    }

    private static String faction(JsonObject row, String name) {
        String id = FactionIds.requireValid(string(row.get(name)));
        if (!id.matches("rdp:[a-z][a-z0-9_]{0,47}")) throw new IllegalArgumentException("Invalid faction " + id);
        return id;
    }

    private static String key(String value) {
        if (!value.matches("[a-z][a-z0-9_-]{0,63}")) throw new IllegalArgumentException("Invalid key " + value);
        return value;
    }

    private static Policy policy(JsonElement value) {
        return Policy.valueOf(string(value).toUpperCase(java.util.Locale.ROOT));
    }

    public static final class Assignment {
        public final String faction;
        public final String template;
        public final String area;

        private Assignment(String faction, String template, String area) {
            this.faction = faction;
            this.template = template;
            this.area = area;
        }
    }

    public static final class Area {
        public final Policy policy;
        public final SiteBounds bounds;
        public final UUID site;
        public final UUID player;
        public final String attacker;
        public final String defender;

        private Area(Policy policy, SiteBounds bounds, UUID site, UUID player, String attacker, String defender) {
            this.policy = policy;
            this.bounds = bounds;
            this.site = site;
            this.player = player;
            this.attacker = attacker;
            this.defender = defender;
        }

        public boolean contains(int dimension, BlockPos position) {
            return bounds.dimension == dimension && bounds.contains(position);
        }
    }
}
