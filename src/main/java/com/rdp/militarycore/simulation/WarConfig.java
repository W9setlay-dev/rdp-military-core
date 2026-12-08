package com.rdp.militarycore.simulation;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.rdp.militarycore.config.StrictJson;
import com.rdp.militarycore.faction.FactionIds;
import net.minecraft.util.math.BlockPos;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class WarConfig {
    static final WarConfig DISABLED = new WarConfig(false, Collections.emptyList(), Collections.emptyList());

    final boolean enabled;
    final List<Front> fronts;
    final List<SupplyLink> supplyLinks;

    private WarConfig(boolean enabled, List<Front> fronts, List<SupplyLink> supplyLinks) {
        this.enabled = enabled;
        this.fronts = Collections.unmodifiableList(fronts);
        this.supplyLinks = Collections.unmodifiableList(supplyLinks);
    }

    static WarConfig load(Path path) throws IOException {
        if (!Files.exists(path)) return DISABLED;
        JsonObject root = StrictJson.parseObject(StrictJson.readBytes(path), path.toString());
        only(root, "schemaVersion", "enabled", "fronts", "supplyLinks");
        integer(root, "schemaVersion", 1, 1);
        JsonElement enabled = root.get("enabled");
        if (enabled == null || !enabled.isJsonPrimitive() || !enabled.getAsJsonPrimitive().isBoolean()) {
            throw new IllegalArgumentException("enabled must be a boolean");
        }
        JsonElement rows = root.get("fronts");
        if (rows == null || !rows.isJsonArray() || rows.getAsJsonArray().size() > 32) {
            throw new IllegalArgumentException("fronts must be an array of up to 32 entries");
        }
        List<Front> fronts = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (JsonElement element : rows.getAsJsonArray()) {
            if (!element.isJsonObject()) throw new IllegalArgumentException("Invalid front");
            Front front = new Front(element.getAsJsonObject());
            if (!ids.add(front.id)) throw new IllegalArgumentException("Duplicate front " + front.id);
            fronts.add(front);
        }
        List<SupplyLink> supplyLinks = new ArrayList<>();
        JsonElement supply = root.get("supplyLinks");
        if (supply != null) {
            if (!supply.isJsonArray() || supply.getAsJsonArray().size() > 32) {
                throw new IllegalArgumentException("supplyLinks must be an array of up to 32 entries");
            }
            Set<String> linkIds = new HashSet<>();
            for (JsonElement element : supply.getAsJsonArray()) {
                if (!element.isJsonObject()) throw new IllegalArgumentException("Invalid supply link");
                JsonObject row = element.getAsJsonObject();
                String frontId = key(row, "front");
                Front front = fronts.stream().filter(candidate -> candidate.id.equals(frontId)).findFirst()
                        .orElseThrow(() -> new IllegalArgumentException("Unknown supply front " + frontId));
                SupplyLink link = new SupplyLink(row, front);
                if (!linkIds.add(link.id)) throw new IllegalArgumentException("Duplicate supply link " + link.id);
                supplyLinks.add(link);
            }
        }
        return new WarConfig(enabled.getAsBoolean(), fronts, supplyLinks);
    }

    boolean includes(String first, String second) {
        return enabled && fronts.stream().anyMatch(front -> front.pair.equals(WarCampaign.key(first, second)));
    }

    static final class Front {
        final String id;
        final String attacker;
        final String defender;
        final String pair;
        final String origin;
        final String objective;
        final String template;
        final int dimension;
        final int radius;
        final int captureTicks;
        final int cooldownTicks;

        Front(JsonObject row) {
            only(row, "id", "attacker", "defender", "origin", "objective", "template", "dimension",
                    "radius", "captureTicks", "cooldownTicks");
            id = key(row, "id");
            attacker = FactionIds.requireValid(string(row, "attacker"));
            defender = FactionIds.requireValid(string(row, "defender"));
            if (attacker.equals(defender)) throw new IllegalArgumentException("Front requires opposing factions");
            pair = WarCampaign.key(attacker, defender);
            origin = key(row, "origin");
            objective = key(row, "objective");
            template = key(row, "template");
            dimension = integer(row, "dimension", Integer.MIN_VALUE, Integer.MAX_VALUE);
            radius = integer(row, "radius", 32, 4096);
            captureTicks = integer(row, "captureTicks", 200, 72000);
            cooldownTicks = integer(row, "cooldownTicks", 200, 72000);
        }
    }

    static final class SupplyLink {
        final String id;
        final Front front;
        final String depot;
        final String courierRole;
        final String escortRole;
        final BlockPos dropOffset;
        final int refillBelow;
        final int units;
        final int range;
        final int timeoutTicks;
        final int cooldownTicks;

        SupplyLink(JsonObject row, Front front) {
            only(row, "id", "front", "depot", "courierRole", "dropX", "dropY", "dropZ", "refillBelow",
                    "units", "range", "timeoutTicks", "cooldownTicks", "escortRole");
            id = key(row, "id");
            this.front = front;
            depot = key(row, "depot");
            courierRole = key(row, "courierRole");
            escortRole = row.has("escortRole") ? key(row, "escortRole") : null;
            if (escortRole != null && !escortRole.equals("guard") && !escortRole.equals("infantry")) {
                throw new IllegalArgumentException("escortRole must be guard or infantry");
            }
            dropOffset = new BlockPos(integer(row, "dropX", 0, 511), integer(row, "dropY", 0, 255),
                    integer(row, "dropZ", 0, 511));
            refillBelow = integer(row, "refillBelow", 1, 4096);
            units = integer(row, "units", 1, 64);
            range = integer(row, "range", 8, 128);
            timeoutTicks = integer(row, "timeoutTicks", 200, 72000);
            cooldownTicks = integer(row, "cooldownTicks", 200, 72000);
        }
    }

    private static void only(JsonObject root, String... fields) {
        List<String> allowed = Arrays.asList(fields);
        root.entrySet().forEach(field -> {
            if (!allowed.contains(field.getKey())) throw new IllegalArgumentException("Unknown war setting " + field.getKey());
        });
    }

    private static String string(JsonObject root, String field) {
        JsonElement value = root.get(field);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
            throw new IllegalArgumentException(field + " must be a string");
        }
        return value.getAsString();
    }

    private static String key(JsonObject root, String field) {
        String key = string(root, field);
        if (!key.matches("[a-z0-9_:-][a-z0-9_.:/-]{0,63}")) {
            throw new IllegalArgumentException(field + " must be a config identifier");
        }
        return key;
    }

    private static int integer(JsonObject root, String field, int min, int max) {
        JsonElement value = root.get(field);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException(field + " must be an integer");
        }
        int parsed;
        try {
            parsed = value.getAsBigDecimal().intValueExact();
        } catch (ArithmeticException invalid) {
            throw new IllegalArgumentException(field + " must be an integer", invalid);
        }
        if (parsed < min || parsed > max) throw new IllegalArgumentException(field + " is out of range");
        return parsed;
    }
}
