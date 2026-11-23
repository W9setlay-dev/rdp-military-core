package com.rdp.militarycore.config;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.rdp.militarycore.faction.FactionRelation;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Loads a complete v2 configuration from packaged defaults and operator overrides. */
public final class V2ConfigLoader {
    private static final String[] FILES = {
            "core.json", "detection.json", "economy.json", "entity_bindings.json", "facilities.json",
            "factions.json", "integrations.json", "missions.json", "monitoring.json", "operations.json",
            "ownership.json", "progression.json", "relationships.json", "responses.json", "structures.json",
            "vehicles.json", "events/anomaly-containment.json", "events/civilian-relief.json",
            "events/logistics-recovery.json", "events/site-recovery.json"
    };
    private final Path overrides;
    private ConfigSnapshot current;

    public V2ConfigLoader(Path overrides) {
        this.overrides = overrides;
    }

    public ConfigSnapshot current() {
        return current;
    }

    public ConfigSnapshot reload() throws IOException {
        ConfigSnapshot candidate = validate();
        publish(candidate);
        return candidate;
    }

    public void publish(ConfigSnapshot candidate) {
        current = java.util.Objects.requireNonNull(candidate, "candidate");
    }

    public ConfigSnapshot validate() throws IOException {
        Map<String, JsonObject> defaults = new TreeMap<>();
        Map<String, JsonObject> documents = new TreeMap<>();
        MessageDigest digest = digest();
        Set<String> names = new HashSet<>(Arrays.asList(FILES));
        Path eventDirectory = overrides.resolve("events");
        if (Files.exists(eventDirectory)) {
            try (Stream<Path> paths = Files.list(eventDirectory)) {
                List<Path> events = paths.filter(path -> path.getFileName().toString().endsWith(".json"))
                        .limit(257).collect(Collectors.toList());
                if (events.size() > 256) {
                    throw new IOException("Too many v2 event files in " + eventDirectory);
                }
                for (Path file : events) {
                    names.add("events/" + file.getFileName());
                }
            }
        }
        if (Files.exists(overrides)) {
            try (Stream<Path> paths = Files.list(overrides)) {
                java.util.Optional<Path> unknown = paths.filter(path -> path.getFileName().toString().endsWith(".json")
                        && !names.contains(path.getFileName().toString())).findFirst();
                if (unknown.isPresent()) {
                    throw new IOException("Unknown v2 configuration file " + unknown.get());
                }
            }
        }
        for (String name : FILES) {
            defaults.put(name, StrictJson.parseObject(defaultBytes(name), name));
        }
        for (String name : names.stream().sorted().collect(Collectors.toList())) {
            Path path = overrides.resolve(name);
            byte[] bytes = Files.exists(path) ? StrictJson.readBytes(path) : defaultBytes(name);
            JsonObject object = StrictJson.parseObject(bytes, name);
            boolean event = name.startsWith("events/");
            JsonObject shape = event ? eventShape(defaults, object) : defaults.get(name);
            checkShape(object, shape, name);
            integer(object, "schemaVersion", 2, 2);
            digest.update(name.getBytes(StandardCharsets.UTF_8));
            digest.update((byte) 0);
            digest.update(bytes);
            digest.update((byte) 0);
            documents.put(name, object);
        }
        return buildSnapshot(documents, hexadecimal(digest.digest()));
    }

    private static ConfigSnapshot buildSnapshot(Map<String, JsonObject> docs, String revision) throws IOException {
        Map<String, JsonObject> factionRows = index(docs.get("factions.json"), "factions");
        Map<String, ConfigSnapshot.Faction> factions = new TreeMap<>();
        Map<String, String> aliases = new TreeMap<>();
        for (Map.Entry<String, JsonObject> entry : factionRows.entrySet()) {
            String id = entry.getKey();
            JsonObject row = entry.getValue();
            factions.put(id, new ConfigSnapshot.Faction(id, requiredString(row, "displayName"),
                    integer(row, "defaultPlayerReputation", -100, 100),
                    integer(row, "defaultPlayerTrust", -100, 100)));
            for (JsonElement alias : row.getAsJsonArray("aliases")) {
                String alternate = id(alias.getAsString());
                if (factionRows.containsKey(alternate) || aliases.putIfAbsent(alternate, id) != null) {
                    throw new IOException("Conflicting faction alias " + alternate);
                }
            }
        }
        JsonObject core = docs.get("core.json");
        integer(core, "worldDataVersion", 2, 2);
        JsonObject authority = core.getAsJsonObject("serverAuthority");
        for (String key : Arrays.asList("requireServerThread", "denyUnknownVehicleControls",
                "clientMayRequestButNotDecide", "persistOperationJournals")) {
            if (!authority.get(key).getAsBoolean()) {
                throw new IOException("Required server authority setting cannot be disabled: " + key);
            }
        }
        JsonObject flags = core.getAsJsonObject("featureFlags");
        for (String key : Arrays.asList("physicalVehicleSpawns", "externalNpcSpawns", "nativeEquipmentControl")) {
            if (flags.get(key).getAsBoolean()) {
                throw new IOException("No verified capability for " + key);
            }
        }
        JsonObject simulation = core.getAsJsonObject("simulation");
        int dimensions = integer(simulation, "maxActiveOperationsPerDimension", 1, 512);
        int global = integer(simulation, "maxActiveOperationsGlobal", dimensions, 2048);
        Map<String, ConfigSnapshot.Facility> facilities = facilities(docs, factionRows);
        Set<String> categories = facilities.values().stream().map(facility -> facility.category)
                .collect(Collectors.toSet());
        Map<String, ConfigSnapshot.Mission> missions = missions(docs, factionRows, categories);
        Map<String, ConfigSnapshot.StructureBinding> structures = structures(docs, factionRows, facilities);
        validateReferences(docs, factionRows, facilities, categories);
        return new ConfigSnapshot(revision, factions, aliases, facilities, missions,
                structures, initialRelations(docs.get("relationships.json"), aliases),
                integer(simulation, "ticksPerStrategicUpdate", 1, 144_000),
                integer(simulation, "ticksPerTacticalUpdate", 1, 144_000),
                global, dimensions, integer(simulation, "maxEventQueueEntries", global, 16_384));
    }

    private static Map<String, ConfigSnapshot.StructureBinding> structures(Map<String, JsonObject> docs,
            Map<String, JsonObject> factions, Map<String, ConfigSnapshot.Facility> facilities) throws IOException {
        Set<String> nativeTechgunsStructures = new HashSet<>(Arrays.asList(
                "MilitaryBaseStructure", "PoliceStation", "AircraftCarrier", "FactoryBig",
                "FactoryHouseBig", "FactoryHouseSmall", "Train", "SmallTrainstation", "SurvivorHideout"));
        Map<String, ConfigSnapshot.StructureBinding> result = new TreeMap<>();
        for (JsonObject row : index(docs.get("structures.json"), "bindings").values()) {
            if (!row.get("enabled").getAsBoolean()) continue;
            String provider = reference(row, "provider", index(docs.get("integrations.json"), "adapters"));
            if (!"techguns".equals(provider)) {
                throw new IOException("No verified native structure placement callback for provider " + provider);
            }
            String template = requiredString(row, "templateId");
            if (!nativeTechgunsStructures.contains(template)) {
                throw new IOException("Unsupported Techguns native structure " + template);
            }
            if (!"verified_bbox_only".equals(requiredString(row, "claimPolicy"))
                    || !row.has("requireExplicitWorldgenCallbackOrMarker")
                    || !row.get("requireExplicitWorldgenCallbackOrMarker").getAsBoolean()
                    || !row.has("marker") || !row.get("marker").isJsonNull()
                    || !row.has("spawnGroup") || !row.get("spawnGroup").isJsonNull()) {
                throw new IOException("Techguns ownership requires a verified placement callback without marker or spawn group");
            }
            String owner = reference(row, "ownerFaction", factions);
            String archetype = reference(row, "siteArchetype", facilities);
            ConfigSnapshot.Facility facility = facilities.get(archetype);
            if (!owner.equals(facility.owner)) {
                throw new IOException("Structure owner does not match facility " + archetype);
            }
            ConfigSnapshot.StructureBinding binding = new ConfigSnapshot.StructureBinding(template, owner, archetype,
                    integer(row, "claimPaddingBlocks", 0, 64));
            if (result.putIfAbsent(template, binding) != null) {
                throw new IOException("Duplicate native structure mapping " + template);
            }
        }
        return result;
    }

    private static Map<String, ConfigSnapshot.Facility> facilities(Map<String, JsonObject> docs,
            Map<String, JsonObject> factions) throws IOException {
        Set<String> resources = uniqueStrings(docs.get("economy.json"), "abstractResources");
        Map<String, ConfigSnapshot.Facility> result = new TreeMap<>();
        for (Map.Entry<String, JsonObject> entry : index(docs.get("facilities.json"), "siteArchetypes").entrySet()) {
            JsonObject row = entry.getValue();
            List<String> required = orderedStrings(row, "requiredResources");
            if (!resources.containsAll(required)) {
                throw new IOException("Unknown required resource for facility " + entry.getKey());
            }
            result.put(entry.getKey(), new ConfigSnapshot.Facility(reference(row, "faction", factions),
                    id(requiredString(row, "category")), orderedStrings(row, "services"), required,
                    integer(row, "personnelSlots", 0, 256), integer(row, "assetSlots", 0, 64),
                    row.get("supportsCapture").getAsBoolean()));
        }
        return result;
    }

    private static Map<String, ConfigSnapshot.Mission> missions(Map<String, JsonObject> docs,
            Map<String, JsonObject> factions, Set<String> categories) throws IOException {
        Map<String, ConfigSnapshot.Mission> result = new TreeMap<>();
        for (Map.Entry<String, JsonObject> entry : index(docs.get("missions.json"), "missionDefinitions").entrySet()) {
            JsonObject row = entry.getValue();
            List<String> allowed = orderedStrings(row, "siteCategories");
            List<String> objectives = orderedStrings(row, "objectives");
            if (objectives.isEmpty() || allowed.isEmpty() || !categories.containsAll(allowed)) {
                throw new IOException("Invalid objectives or site categories for mission " + entry.getKey());
            }
            JsonObject rewards = row.getAsJsonObject("rewards");
            String owner = reference(row, "owner", factions);
            result.put(entry.getKey(), new ConfigSnapshot.Mission(owner,
                    row.has("sponsor") ? reference(row, "sponsor", factions) : owner,
                    row.has("beneficiary") ? reference(row, "beneficiary", factions) : owner,
                    row.has("payoutAuthority") ? reference(row, "payoutAuthority", factions) : owner,
                    id(requiredString(row, "type")), integer(row, "minReputation", -100, 100),
                    row.has("minTrust") ? integer(row, "minTrust", -100, 100) : -100,
                    row.has("deadlineTicks") ? integer(row, "deadlineTicks", 1, 144_000) : 12_000,
                    !row.has("enabled") || row.get("enabled").getAsBoolean(), allowed, objectives,
                    integer(rewards, "reputation", -100, 100), integer(rewards, "trust", -100, 100),
                    integer(rewards, "resourceCredits", 0, Integer.MAX_VALUE),
                    integer(row, "cooldownTicks", 0, 144_000)));
        }
        return result;
    }

    private static List<String> orderedStrings(JsonObject row, String field) throws IOException {
        List<String> ordered = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (JsonElement value : row.getAsJsonArray(field)) {
            String member = id(value.getAsString());
            if (!seen.add(member)) {
                throw new IOException("Duplicate " + field + " entry " + member);
            }
            ordered.add(member);
        }
        return ordered;
    }

    private static Map<String, FactionRelation> initialRelations(JsonObject relationships,
                                                                 Map<String, String> aliases) throws IOException {
        int hostileMax = -51;
        int alliedMin = 60;
        for (JsonElement value : relationships.getAsJsonArray("relationBands")) {
            JsonObject band = value.getAsJsonObject();
            if ("hostile".equals(band.get("id").getAsString())) hostileMax = band.get("max").getAsInt();
            if ("allied".equals(band.get("id").getAsString())) alliedMin = band.get("min").getAsInt();
        }
        Map<String, FactionRelation> result = new TreeMap<>();
        for (JsonElement value : relationships.getAsJsonArray("initialBilateralRelations")) {
            JsonObject row = value.getAsJsonObject();
            String firstId = id(row.get("a").getAsString());
            String secondId = id(row.get("b").getAsString());
            String first = aliases.getOrDefault(firstId, firstId);
            String second = aliases.getOrDefault(secondId, secondId);
            String pair = first.compareTo(second) <= 0 ? first + "|" + second : second + "|" + first;
            int score = row.get("score").getAsInt();
            result.put(pair, score <= hostileMax ? FactionRelation.HOSTILE
                    : score >= alliedMin ? FactionRelation.ALLIED : FactionRelation.NEUTRAL);
        }
        return result;
    }

    private static void validateReferences(Map<String, JsonObject> docs, Map<String, JsonObject> factions,
            Map<String, ConfigSnapshot.Facility> facilities, Set<String> categories) throws IOException {
        Map<String, JsonObject> groups = index(docs.get("entity_bindings.json"), "spawnGroups");
        Map<String, JsonObject> entities = index(docs.get("entity_bindings.json"), "bindings");
        Map<String, JsonObject> operations = index(docs.get("operations.json"), "operationTemplates");
        Map<String, JsonObject> adapters = index(docs.get("integrations.json"), "adapters");
        for (JsonObject row : groups.values()) {
            reference(row, "faction", factions);
            reference(row, "bindingId", entities);
            integer(row, "maxCount", 1, 256);
        }
        for (JsonObject row : entities.values()) {
            reference(row, "modId", adapters);
            requireDisabled(row, "NPC");
        }
        for (JsonObject row : index(docs.get("vehicles.json"), "assetProfiles").values()) {
            reference(row, "provider", adapters);
            for (String site : uniqueStrings(row, "spawnAtSites")) {
                if (!facilities.containsKey(site)) {
                    throw new IOException("Unknown vehicle site archetype " + site);
                }
            }
            integer(row, "maxPerSite", 1, 64);
            requireDisabled(row, "vehicle");
        }
        for (JsonObject row : index(docs.get("structures.json"), "bindings").values()) {
            reference(row, "ownerFaction", factions);
            reference(row, "siteArchetype", facilities);
            if (!row.get("spawnGroup").isJsonNull()) reference(row, "spawnGroup", groups);
            integer(row, "claimPaddingBlocks", 0, 64);
        }
        Set<String> pairs = new HashSet<>();
        Map<String, JsonObject> bands = index(docs.get("relationships.json"), "relationBands");
        if (!bands.keySet().equals(new HashSet<>(Arrays.asList("hostile", "unfriendly", "neutral",
                "cooperative", "allied")))) {
            throw new IOException("Expected all five relation bands");
        }
        int end = -101;
        for (String name : Arrays.asList("hostile", "unfriendly", "neutral", "cooperative", "allied")) {
            JsonObject band = bands.get(name);
            int start = integer(band, "min", -100, 100);
            if (start != end + 1) throw new IOException("Relation bands must be contiguous at " + name);
            end = integer(band, "max", start, 100);
        }
        if (end != 100) throw new IOException("Relation bands must cover through score 100");
        for (JsonElement value : docs.get("relationships.json").getAsJsonArray("initialBilateralRelations")) {
            JsonObject row = value.getAsJsonObject();
            String first = reference(row, "a", factions);
            String second = reference(row, "b", factions);
            String pair = first.compareTo(second) <= 0 ? first + "|" + second : second + "|" + first;
            if (first.equals(second) || !pairs.add(pair)) {
                throw new IOException("Duplicate or self relationship " + pair);
            }
            integer(row, "score", -100, 100);
        }
        for (JsonObject row : operations.values()) {
            reference(row, "owner", factions);
            for (String group : uniqueStrings(row, "spawnGroups")) {
                if (!groups.containsKey(group)) {
                    throw new IOException("Unknown operation spawn group " + group);
                }
            }
            if (uniqueStrings(row, "phases").isEmpty() || uniqueStrings(row, "startEvents").isEmpty()) {
                throw new IOException("Operation requires phases and start events");
            }
            integer(row, "maxDurationTicks", 1, 144_000);
            integer(row, "cooldownTicks", 0, 144_000);
        }
        for (JsonObject row : index(docs.get("responses.json"), "policies").values()) {
            reference(row, "faction", factions);
            integer(row, "minEvidence", 0, 100);
        }
        index(docs.get("progression.json"), "stageRules");
        index(docs.get("detection.json"), "channels");
        Set<String> events = new HashSet<>();
        for (Map.Entry<String, JsonObject> entry : docs.entrySet()) {
            if (!entry.getKey().startsWith("events/")) {
                continue;
            }
            JsonObject event = entry.getValue();
            String id = id(requiredString(event, "id"));
            if (!events.add(id)) {
                throw new IOException("Duplicate event " + id);
            }
            JsonObject conditions = event.getAsJsonObject("conditions");
            String owner = reference(conditions, "faction", factions);
            JsonObject operation = operations.get(reference(event, "operationTemplate", operations));
            JsonObject trigger = event.getAsJsonObject("trigger");
            if (!requiredString(operation, "owner").equals(owner)
                    || !uniqueStrings(operation, "startEvents").contains(requiredString(trigger, "type"))
                    || !categories.containsAll(uniqueStrings(event.getAsJsonObject("eligibility"), "safeSiteCategories"))) {
                throw new IOException("Inconsistent operation or site references for " + id);
            }
            if (trigger.has("mustBeOwnedBy")) {
                reference(trigger, "mustBeOwnedBy", factions);
            }
            if (trigger.has("minShortageTicks")) {
                integer(trigger, "minShortageTicks", 0, 144_000);
            }
            if (trigger.has("minimumIntensity")) {
                BigDecimal intensity = trigger.get("minimumIntensity").getAsBigDecimal();
                if (intensity.signum() < 0 || intensity.compareTo(BigDecimal.ONE) > 0) {
                    throw new IOException("Invalid minimumIntensity for " + id);
                }
            }
            integer(conditions, "maxActiveInstances", 1, 2048);
            integer(event, "priority", 0, 100);
            integer(event, "cooldownTicks", 0, 144_000);
        }
    }

    private static void requireDisabled(JsonObject row, String type) throws IOException {
        if (row.get("enabled").getAsBoolean()) {
            throw new IOException("No verified " + type + " bridge binding for " + row.get("id"));
        }
    }

    private static Map<String, JsonObject> index(JsonObject doc, String field) throws IOException {
        Map<String, JsonObject> rows = new TreeMap<>();
        for (JsonElement value : doc.getAsJsonArray(field)) {
            JsonObject row = value.getAsJsonObject();
            String key = id(requiredString(row, "id"));
            if (rows.putIfAbsent(key, row) != null) {
                throw new IOException("Duplicate " + field + " ID " + key);
            }
        }
        return rows;
    }

    private static String reference(JsonObject row, String field, Map<String, ?> targets) throws IOException {
        String key = requiredString(row, field);
        if (!targets.containsKey(key)) {
            throw new IOException("Unknown " + field + " reference " + key);
        }
        return key;
    }

    private static Set<String> uniqueStrings(JsonObject row, String field) throws IOException {
        Set<String> values = new HashSet<>();
        for (JsonElement value : row.getAsJsonArray(field)) {
            if (!values.add(value.getAsString())) {
                throw new IOException("Duplicate " + field + " entry " + value);
            }
        }
        return values;
    }

    private static String id(String value) throws IOException {
        if (!value.matches("[a-z][a-z0-9_]{0,63}")) {
            throw new IOException("Invalid ID " + value);
        }
        return value;
    }

    private static String requiredString(JsonObject row, String field) throws IOException {
        JsonElement element = row.get(field);
        if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()
                || element.getAsString().trim().isEmpty()) {
            throw new IOException("Expected nonempty string " + field);
        }
        return element.getAsString();
    }

    private static int integer(JsonObject row, String field, int min, int max) throws IOException {
        JsonElement element = row.get(field);
        if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) {
            throw new IOException("Expected integer " + field);
        }
        try {
            int value = element.getAsBigDecimal().intValueExact();
            if (value >= min && value <= max) {
                return value;
            }
        } catch (ArithmeticException ignored) {
            // Use the same diagnostic for fractional and out-of-range numbers.
        }
        throw new IOException(field + " must be an integer in [" + min + ", " + max + "]");
    }

    private static JsonObject eventShape(Map<String, JsonObject> defaults, JsonObject event) throws IOException {
        if (!event.has("trigger") || !event.get("trigger").isJsonObject()) {
            throw new IOException("Expected event trigger object");
        }
        String type = requiredString(event.getAsJsonObject("trigger"), "type");
        for (Map.Entry<String, JsonObject> entry : defaults.entrySet()) {
            if (entry.getKey().startsWith("events/") && entry.getValue().getAsJsonObject("trigger")
                    .get("type").getAsString().equals(type)) {
                return entry.getValue();
            }
        }
        throw new IOException("Unsupported event trigger " + type);
    }

    private static void checkShape(JsonElement actual, JsonElement sample, String path)
            throws IOException {
        if (sample.isJsonNull()) {
            if (actual.isJsonNull() || actual.isJsonPrimitive() && actual.getAsJsonPrimitive().isString()) {
                return;
            }
        } else if (sample.isJsonObject() && actual.isJsonObject()) {
            JsonObject schema = sample.getAsJsonObject();
            JsonObject object = actual.getAsJsonObject();
            for (Map.Entry<String, JsonElement> property : schema.entrySet()) {
                String key = property.getKey();
                if (!object.has(key) && !optional(path, key)) {
                    throw new IOException("Missing property " + path + "." + key);
                }
            }
            for (Map.Entry<String, JsonElement> field : object.entrySet()) {
                JsonElement expected = schema.get(field.getKey());
                if (expected == null) {
                    if ("$comment".equals(field.getKey()) || optionalMissionParty(path, field.getKey())) {
                        expected = new JsonPrimitive("");
                    } else {
                        throw new IOException("Unknown property " + path + "." + field.getKey());
                    }
                }
                checkShape(field.getValue(), expected, path + "." + field.getKey());
            }
            return;
        } else if (sample.isJsonArray() && actual.isJsonArray()) {
            JsonArray array = sample.getAsJsonArray();
            List<JsonElement> shapes = new ArrayList<>();
            array.forEach(shapes::add);
            for (JsonElement value : actual.getAsJsonArray()) {
                checkArrayItem(value, shapes, path);
            }
            return;
        } else if (sample.isJsonPrimitive() && actual.isJsonPrimitive()) {
            JsonPrimitive type = sample.getAsJsonPrimitive();
            JsonPrimitive value = actual.getAsJsonPrimitive();
            if (type.isString() && value.isString() || type.isBoolean() && value.isBoolean()) {
                return;
            }
            if (type.isNumber() && value.isNumber()) {
                BigDecimal number = value.getAsBigDecimal();
                if (Double.isFinite(number.doubleValue()) && (type.getAsBigDecimal().scale() > 0
                        || number.stripTrailingZeros().scale() <= 0 && number.precision() <= 10
                        && number.compareTo(BigDecimal.valueOf(Integer.MIN_VALUE)) >= 0
                        && number.compareTo(BigDecimal.valueOf(Integer.MAX_VALUE)) <= 0)) {
                    return;
                }
            }
        }
        throw new IOException("Unexpected JSON value type or range at " + path);
    }

    private static void checkArrayItem(JsonElement value, List<JsonElement> shapes, String path)
            throws IOException {
        if (shapes.isEmpty()) {
            checkShape(value, new JsonPrimitive(""), path + "[]");
            return;
        }
        IOException firstFailure = null;
        for (JsonElement item : shapes) {
            try {
                checkShape(value, item, path + "[]");
                return;
            } catch (IOException error) {
                if (firstFailure == null) {
                    firstFailure = error;
                }
            }
        }
        throw firstFailure;
    }

    private static boolean optionalMissionParty(String path, String key) {
        return "missions.json.missionDefinitions[]".equals(path)
                && ("sponsor".equals(key) || "beneficiary".equals(key) || "payoutAuthority".equals(key));
    }

    private static boolean optional(String path, String key) {
        return "$comment".equals(key) || optionalMissionParty(path, key)
                || path.equals("missions.json.missionDefinitions[]")
                && ("minTrust".equals(key) || "deadlineTicks".equals(key) || "enabled".equals(key))
                || path.equals("structures.json.bindings[]") && "requireExplicitWorldgenCallbackOrMarker".equals(key);
    }

    private static byte[] defaultBytes(String name) throws IOException {
        try (InputStream stream = V2ConfigLoader.class.getResourceAsStream("/military-v2/" + name)) {
            if (stream == null) {
                throw new IOException("Missing bundled v2 configuration " + name);
            }
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int count;
            while ((count = stream.read(buffer)) >= 0) {
                output.write(buffer, 0, count);
            }
            return output.toByteArray();
        }
    }

    private static MessageDigest digest() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException(error);
        }
    }

    private static String hexadecimal(byte[] bytes) {
        StringBuilder value = new StringBuilder(bytes.length * 2);
        for (byte item : bytes) {
            value.append(Character.forDigit((item & 0xff) >>> 4, 16));
            value.append(Character.forDigit(item & 0xf, 16));
        }
        return value.toString();
    }
}
