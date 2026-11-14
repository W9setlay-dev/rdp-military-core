package com.rdp.militarycore.event;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.rdp.militarycore.config.StrictJson;
import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.FactionEventBus;
import com.rdp.militarycore.events.ArtilleryStrikeEvent;
import com.rdp.militarycore.events.PhaseAdvanceEvent;
import com.rdp.militarycore.network.FactionNetworkLink;
import com.rdp.militarycore.network.FactionNetworkNode;
import com.rdp.militarycore.network.FactionNetworkRegistry;
import com.rdp.militarycore.network.FactionNetworkRole;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.ForgeChunkManager;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public final class JsonEventScheduler {
    private static final Logger LOGGER = LogManager.getLogger("rdp-military-core-events");
    private static final String[] DEFAULT_FILES = {
            "early-artillery.json",
            "midgame-cruise-missile.json",
            "late-game-air-defense-network.json"
    };
    private static final int MAX_DELAY_TICKS = 72000;
    private static final int MAX_DURATION_TICKS = 72000;
    private static final long MAX_SCAN_VOLUME = 1000000L;
    private static final int MAX_ACTIVE_DURATION_EVENTS_PER_FACTION = 2;
    private static final int MAX_ACTIVE_DURATION_EVENTS_PER_WORLD = 5;

    private final File eventsDirectory;
    private final MinecraftEventSpawner spawner = new MinecraftEventSpawner();
    private final Map<String, ScheduledEventDefinition> definitions =
            new LinkedHashMap<String, ScheduledEventDefinition>();
    private final Map<ScheduleKey, PendingEvent> pending =
            new LinkedHashMap<ScheduleKey, PendingEvent>();
    private final Map<ScheduleKey, ActiveEvent> active = new HashMap<ScheduleKey, ActiveEvent>();
    private final Set<ScheduleKey> completed = new HashSet<ScheduleKey>();
    private FactionEventBus.Subscription phaseSubscription;
    private boolean started;

    public JsonEventScheduler(File eventsDirectory) {
        this.eventsDirectory = Objects.requireNonNull(eventsDirectory, "eventsDirectory");
    }

    public static File getEventsDirectory(File configurationDirectory) {
        return new File(new File(configurationDirectory, "rdp-military-core"), "events");
    }

    public static void installDefaultFiles(File eventsDirectory) throws IOException {
        if (!eventsDirectory.exists() && !eventsDirectory.mkdirs()) {
            throw new IOException("Could not create event configuration directory: " + eventsDirectory);
        }
        for (String fileName : DEFAULT_FILES) {
            File target = new File(eventsDirectory, fileName);
            if (target.exists()) {
                continue;
            }
            String resource = "/config/rdp-military-core/events/" + fileName;
            try (InputStream input = JsonEventScheduler.class.getResourceAsStream(resource)) {
                if (input == null) {
                    throw new IOException("Bundled event definition is missing: " + resource);
                }
                Files.copy(input, target.toPath());
            }
        }
    }

    public String stageLegacyMigration(String filename) throws IOException {
        if (!filename.matches("[a-z0-9][a-z0-9_-]{0,95}\\.json")) {
            throw new IllegalArgumentException("Expected a legacy event filename");
        }
        return LegacyEventMigration.stage(eventsDirectory.toPath().resolve(filename),
                eventsDirectory.getParentFile().toPath().resolve("migration"));
    }

    public synchronized List<String> load() throws IOException {
        if (!eventsDirectory.isDirectory()) {
            throw new IOException("Event configuration directory does not exist: " + eventsDirectory);
        }
        File[] files = eventsDirectory.listFiles((directory, name) -> name.endsWith(".json"));
        if (files == null) {
            throw new IOException("Could not list event configuration directory: " + eventsDirectory);
        }
        Arrays.sort(files, Comparator.comparing(File::getName));

        Map<String, ScheduledEventDefinition> loaded =
                new LinkedHashMap<String, ScheduledEventDefinition>();
        for (File file : files) {
            try {
                JsonObject root = StrictJson.parseObject(StrictJson.readBytes(file.toPath()), file.getName());
                JsonElement version = root.get("schemaVersion");
                ScheduledEventDefinition definition = version != null && version.isJsonPrimitive()
                        && "2".equals(version.getAsString())
                        ? LegacyEventMigration.restore(root) : parseDefinition(root);
                if (loaded.put(definition.getId(), definition) != null) {
                    throw new IllegalArgumentException("Duplicate event id: " + definition.getId());
                }
            } catch (JsonParseException | IllegalArgumentException exception) {
                throw new IOException("Invalid event definition " + file.getName() + ": "
                        + exception.getMessage(), exception);
            }
        }
        definitions.clear();
        definitions.putAll(loaded);
        return Collections.unmodifiableList(new ArrayList<String>(definitions.keySet()));
    }

    public synchronized void start(FactionEventBus eventBus) {
        Objects.requireNonNull(eventBus, "eventBus");
        if (started) {
            return;
        }
        phaseSubscription = eventBus.subscribe(PhaseAdvanceEvent.class, this::onPhaseAdvance);
        MinecraftForge.EVENT_BUS.register(this);
        started = true;
        LOGGER.info("Loaded {} event definitions from {}.",
                definitions.size(), eventsDirectory.getAbsolutePath());
    }

    public synchronized void stop() {
        if (!started) {
            return;
        }
        MinecraftForge.EVENT_BUS.unregister(this);
        if (phaseSubscription != null) {
            phaseSubscription.close();
            phaseSubscription = null;
        }
        for (ActiveEvent event : new ArrayList<ActiveEvent>(active.values())) {
            releaseTicket(event);
        }
        active.clear();
        pending.clear();
        completed.clear();
        started = false;
    }

    public synchronized List<String> getScheduledEventIds() {
        List<String> ids = new ArrayList<String>();
        for (PendingEvent event : pending.values()) {
            ids.add(event.definition.getId());
        }
        Collections.sort(ids);
        return Collections.unmodifiableList(ids);
    }

    public synchronized List<String> getActiveEventIds() {
        List<String> ids = new ArrayList<String>();
        for (ActiveEvent event : active.values()) {
            ids.add(event.definition.getId());
        }
        Collections.sort(ids);
        return Collections.unmodifiableList(ids);
    }

    public synchronized List<String> getDefinitionIds() {
        return Collections.unmodifiableList(new ArrayList<String>(definitions.keySet()));
    }

    public synchronized ScheduledEventDefinition getDefinition(String id) {
        return definitions.get(id);
    }

    private synchronized void onPhaseAdvance(PhaseAdvanceEvent phaseEvent) {
        for (ScheduledEventDefinition definition : definitions.values()) {
            if (!definition.isEnabled()
                    || !definition.getTriggerPhase().equals(phaseEvent.getNextPhase())) {
                continue;
            }
            ScheduleKey key = new ScheduleKey(definition.getId(), phaseEvent.getOperationId());
            if (completed.contains(key) || pending.containsKey(key) || active.containsKey(key)) {
                continue;
            }
            pending.put(key, new PendingEvent(definition, definition.getDelayTicks()));
            LOGGER.info("Scheduled event {} for phase {} in operation {}.",
                    definition.getId(), phaseEvent.getNextPhase(), phaseEvent.getOperationId());
        }
    }

    @SubscribeEvent
    public void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.world instanceof WorldServer
                && !event.world.isRemote) {
            tick((WorldServer) event.world);
        }
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        if (!(event.getWorld() instanceof WorldServer)) {
            return;
        }
        WorldServer world = (WorldServer) event.getWorld();
        synchronized (this) {
            List<ScheduleKey> remove = new ArrayList<ScheduleKey>();
            for (Map.Entry<ScheduleKey, ActiveEvent> entry : active.entrySet()) {
                if (entry.getValue().world == world) {
                    releaseTicket(entry.getValue());
                    remove.add(entry.getKey());
                }
            }
            for (ScheduleKey key : remove) {
                active.remove(key);
                completed.add(key);
            }
        }
    }

    private void tick(WorldServer world) {
        List<Map.Entry<ScheduleKey, PendingEvent>> due =
                new ArrayList<Map.Entry<ScheduleKey, PendingEvent>>();
        synchronized (this) {
            for (ActiveEvent event : new ArrayList<ActiveEvent>(active.values())) {
                if (event.world == world && --event.remainingTicks <= 0) {
                    releaseTicket(event);
                    active.remove(event.key);
                    completed.add(event.key);
                }
            }
            for (Map.Entry<ScheduleKey, PendingEvent> entry
                    : new ArrayList<Map.Entry<ScheduleKey, PendingEvent>>(pending.entrySet())) {
                PendingEvent event = entry.getValue();
                if (event.definition.getDimension() != world.provider.getDimension()) {
                    continue;
                }
                if (event.remainingTicks > 0) {
                    event.remainingTicks--;
                } else {
                    due.add(entry);
                }
            }
        }
        for (Map.Entry<ScheduleKey, PendingEvent> entry : due) {
            execute(world, entry.getKey(), entry.getValue());
        }
    }

    private void execute(WorldServer world, ScheduleKey key, PendingEvent pendingEvent) {
        ScheduledEventDefinition definition = pendingEvent.definition;
        synchronized (this) {
            if (pending.get(key) != pendingEvent) {
                return;
            }
            if (!hasActiveCapacity(definition)) {
                return;
            }
            pending.remove(key);
        }
        TargetSelector.Target target = TargetSelector.select(
                new MinecraftTargetWorld(world), definition.getTargetQuery());
        if (target == null) {
            LOGGER.error("Event {} did not run: target selection returned no match.",
                    definition.getId());
            markCompleted(key);
            return;
        }

        ActiveEvent running = new ActiveEvent(key, definition, world);
        boolean ticketTransferred = false;
        try {
            if (definition.getSpawnType() == EventSpawnType.WARTECH_ARTILLERY) {
                running.ticket = forceStrikeChunks(world, target.getPosition());
            }
            List<Entity> spawnedEntities = spawner.spawn(world, definition, target);
            if (definition.getSpawnType() == EventSpawnType.WARTECH_AIR_DEFENSE_NETWORK) {
                try {
                    FactionCore.INSTANCE.getNetworkRegistry(world).registerNetwork(world, key.toUuid(),
                            definition.getFactionId(), definition.getNetworkNodes(),
                            definition.getNetworkLinks(), spawnedEntities);
                } catch (IllegalArgumentException | IllegalStateException exception) {
                    for (Entity entity : spawnedEntities) {
                        entity.setDead();
                    }
                    throw new EventSpawnException(
                            "Could not register the spawned faction network graph.", exception);
                }
            }
            if (definition.getSpawnType() == EventSpawnType.WARTECH_ARTILLERY) {
                FactionCore.INSTANCE.getEventBus().post(new ArtilleryStrikeEvent(
                        key.toUuid(), definition.getFactionId(), definition.getDimension(),
                        new BlockPos(target.getPosition())));
            }
            if (definition.getDurationTicks() > 0) {
                running.remainingTicks = definition.getDurationTicks();
                synchronized (this) {
                    active.put(key, running);
                }
                ticketTransferred = true;
            } else {
                markCompleted(key);
            }
            if (definition.getSpawnType() == EventSpawnType.WARTECH_AIR_DEFENSE_NETWORK
                    && !definition.getNetworkLinks().isEmpty()) {
                LOGGER.warn("Event {} recorded {} links in the core faction graph; "
                                + "the installed WarTech API exposes no native link mutation method.",
                        definition.getId(), definition.getNetworkLinks().size());
            }
        } catch (EventSpawnException exception) {
            LOGGER.error("Event {} failed to spawn: {}",
                    definition.getId(), exception.getMessage(), exception);
            markCompleted(key);
        } finally {
            if (!ticketTransferred) {
                releaseTicket(running);
            }
        }
    }

    private static ForgeChunkManager.Ticket forceStrikeChunks(WorldServer world, Vec3d target)
            throws EventSpawnException {
        ForgeChunkManager.Ticket ticket = ForgeChunkManager.requestTicket(
                FactionCore.INSTANCE, world, ForgeChunkManager.Type.NORMAL);
        if (ticket == null) {
            throw new EventSpawnException("Forge refused the active artillery strike chunk ticket.");
        }
        BlockPos center = new BlockPos(target);
        int centerChunkX = center.getX() >> 4;
        int centerChunkZ = center.getZ() >> 4;
        try {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    ForgeChunkManager.forceChunk(ticket,
                            new ChunkPos(centerChunkX + x, centerChunkZ + z));
                }
            }
            return ticket;
        } catch (RuntimeException exception) {
            releaseTicket(ticket);
            throw new EventSpawnException("Could not force the artillery strike chunks.", exception);
        }
    }

    private static void releaseTicket(ActiveEvent event) {
        if (event.ticket == null) {
            return;
        }
        releaseTicket(event.ticket);
        event.ticket = null;
    }

    private static void releaseTicket(ForgeChunkManager.Ticket ticket) {
        for (ChunkPos chunk : new ArrayList<ChunkPos>(ticket.getChunkList())) {
            ForgeChunkManager.unforceChunk(ticket, chunk);
        }
        ForgeChunkManager.releaseTicket(ticket);
    }

    private synchronized void markCompleted(ScheduleKey key) {
        completed.add(key);
    }

    private boolean hasActiveCapacity(ScheduledEventDefinition candidate) {
        List<ScheduledEventDefinition> activeDefinitions =
                new ArrayList<ScheduledEventDefinition>(active.size());
        for (ActiveEvent event : active.values()) {
            activeDefinitions.add(event.definition);
        }
        return hasCapacityFor(activeDefinitions, candidate);
    }

    static boolean hasCapacityFor(Iterable<ScheduledEventDefinition> activeDefinitions,
                                  ScheduledEventDefinition candidate) {
        if (candidate.getDurationTicks() == 0) {
            return true;
        }
        int factionCount = 0;
        int worldCount = 0;
        for (ScheduledEventDefinition activeDefinition : activeDefinitions) {
            if (activeDefinition.getDurationTicks() == 0) {
                continue;
            }
            if (activeDefinition.getFactionId().equals(candidate.getFactionId())) {
                factionCount++;
            }
            if (activeDefinition.getDimension() == candidate.getDimension()) {
                worldCount++;
            }
        }
        return factionCount < MAX_ACTIVE_DURATION_EVENTS_PER_FACTION
                && worldCount < MAX_ACTIVE_DURATION_EVENTS_PER_WORLD;
    }

    static ScheduledEventDefinition parseDefinition(JsonObject object) {
        requireOnlyKeys(object, "schemaVersion", "id", "enabled", "triggerPhase", "dimension",
                "delayTicks", "durationTicks", "spawnType", "spawnOrigin", "faction",
                "module", "variant", "target", "networkNodes", "networkLinks");
        if (requiredInt(object, "schemaVersion") != 1) {
            throw new IllegalArgumentException("schemaVersion must be 1.");
        }
        String id = requiredString(object, "id");
        String trigger = requiredString(object, "triggerPhase");
        boolean enabled = requiredBoolean(object, "enabled");
        int dimension = requiredInt(object, "dimension");
        int delay = boundedInt(object, "delayTicks", 0, MAX_DELAY_TICKS);
        int duration = boundedInt(object, "durationTicks", 0, MAX_DURATION_TICKS);
        EventSpawnType spawnType = enumValue(EventSpawnType.class,
                requiredString(object, "spawnType"), "spawnType");
        Vec3d origin = parseVector(requiredObject(object, "spawnOrigin"));
        String faction = requireResourceLocation(requiredString(object, "faction"), "faction");
        String module = optionalString(object, "module");
        String variant = optionalString(object, "variant");
        TargetSelector.Query target = parseTarget(requiredObject(object, "target"));
        List<FactionNetworkNode> nodes =
                parseNetworkNodes(optionalArray(object, "networkNodes"));
        List<FactionNetworkLink> links =
                parseNetworkLinks(optionalArray(object, "networkLinks"), nodes);

        if (spawnType == EventSpawnType.WARTECH_ARTILLERY) {
            if (!"GREG".equals(module) && !"HENRY".equals(module)) {
                throw new IllegalArgumentException("WARTECH_ARTILLERY requires module GREG or HENRY.");
            }
            if (duration == 0) {
                throw new IllegalArgumentException("WARTECH_ARTILLERY requires durationTicks > 0.");
            }
        } else {
            if (module != null) {
                throw new IllegalArgumentException("module is only valid for WARTECH_ARTILLERY.");
            }
            if (duration != 0) {
                throw new IllegalArgumentException("Only WARTECH_ARTILLERY supports an active duration.");
            }
        }
        if (spawnType == EventSpawnType.WARTECH_CRUISE_MISSILE
                && variant != null && !("TOMAHAWK".equals(variant) || "KALIBR".equals(variant))) {
            throw new IllegalArgumentException("Cruise missile variant must be TOMAHAWK or KALIBR.");
        }
        if (spawnType == EventSpawnType.WARTECH_UAV
                && variant != null && !"MQ9".equals(variant)) {
            throw new IllegalArgumentException("WARTECH_UAV variant must be MQ9.");
        }
        if (spawnType == EventSpawnType.HBM_MISSILE
                && variant != null && !"GENERIC".equals(variant)) {
            throw new IllegalArgumentException("HBM_MISSILE variant must be GENERIC.");
        }
        if (spawnType == EventSpawnType.WARTECH_AIR_DEFENSE_NETWORK && nodes.isEmpty()) {
            throw new IllegalArgumentException("Air-defense networks require networkNodes.");
        }
        if (spawnType != EventSpawnType.WARTECH_AIR_DEFENSE_NETWORK
                && (!nodes.isEmpty() || !links.isEmpty())) {
            throw new IllegalArgumentException("Network topology is only valid for air-defense networks.");
        }
        if (spawnType == EventSpawnType.WARTECH_CRUISE_MISSILE && variant == null) {
            variant = "TOMAHAWK";
        }
        return new ScheduledEventDefinition(id, enabled, trigger, dimension, delay, duration,
                spawnType, origin, faction, module, variant, target, nodes, links);
    }

    private static TargetSelector.Query parseTarget(JsonObject object) {
        TargetSelector.Mode mode = enumValue(TargetSelector.Mode.class,
                requiredString(object, "mode"), "target.mode");
        switch (mode) {
            case PLAYER_NEAREST:
                requireOnlyKeys(object, "mode", "searchCenter", "radius");
                return TargetSelector.Query.playerNearest(
                        parseVector(requiredObject(object, "searchCenter")),
                        positiveDouble(object, "radius"));
            case PLAYER_SPECIFIC:
                requireOnlyKeys(object, "mode", "playerUuid");
                return TargetSelector.Query.playerSpecific(
                        UUID.fromString(requiredString(object, "playerUuid")));
            case MOB_TYPE:
                requireOnlyKeys(object, "mode", "searchCenter", "radius", "entityType");
                return TargetSelector.Query.mobType(
                        parseVector(requiredObject(object, "searchCenter")),
                        positiveDouble(object, "radius"),
                        new ResourceLocation(requireResourceLocation(
                                requiredString(object, "entityType"), "target.entityType")));
            case STRUCTURE_SCAN: {
                requireOnlyKeys(object, "mode", "searchCenter", "radiusX", "radiusY",
                        "radiusZ", "blockTag");
                JsonObject tag = requiredObject(object, "blockTag");
                requireOnlyKeys(tag, "id", "blocks");
                requireResourceLocation(requiredString(tag, "id"), "target.blockTag.id");
                int rx = boundedInt(object, "radiusX", 0, 64);
                int ry = boundedInt(object, "radiusY", 0, 64);
                int rz = boundedInt(object, "radiusZ", 0, 64);
                validateScanVolume(rx, ry, rz);
                return TargetSelector.Query.structureScan(
                        parseVector(requiredObject(object, "searchCenter")), rx, ry, rz,
                        parseBlockIds(requiredArray(tag, "blocks")));
            }
            case HBM_MACHINE: {
                requireOnlyKeys(object, "mode", "searchCenter", "radiusX", "radiusY",
                        "radiusZ", "machineBlock");
                int rx = boundedInt(object, "radiusX", 0, 64);
                int ry = boundedInt(object, "radiusY", 0, 64);
                int rz = boundedInt(object, "radiusZ", 0, 64);
                validateScanVolume(rx, ry, rz);
                return TargetSelector.Query.hbmMachine(
                        parseVector(requiredObject(object, "searchCenter")), rx, ry, rz,
                        new ResourceLocation(requireResourceLocation(
                                requiredString(object, "machineBlock"), "target.machineBlock")));
            }
            case SHARED_COORDINATES:
                requireOnlyKeys(object, "mode", "coordinates");
                return TargetSelector.Query.sharedCoordinates(
                        parseVector(requiredObject(object, "coordinates")));
            default:
                throw new IllegalArgumentException("Unsupported target mode: " + mode);
        }
    }

    private static void validateScanVolume(int rx, int ry, int rz) {
        long volume = (2L * rx + 1L) * (2L * ry + 1L) * (2L * rz + 1L);
        if (volume > MAX_SCAN_VOLUME) {
            throw new IllegalArgumentException("Block scan volume exceeds " + MAX_SCAN_VOLUME + ".");
        }
    }

    private static List<FactionNetworkNode> parseNetworkNodes(JsonArray array) {
        if (array == null) {
            return Collections.emptyList();
        }
        List<FactionNetworkNode> nodes = new ArrayList<FactionNetworkNode>();
        Set<String> ids = new HashSet<String>();
        for (JsonElement element : array) {
            if (!element.isJsonObject()) {
                throw new IllegalArgumentException("Each network node must be an object.");
            }
            JsonObject node = element.getAsJsonObject();
            requireOnlyKeys(node, "id", "role", "offset");
            String id = requiredString(node, "id");
            if (!ids.add(id)) {
                throw new IllegalArgumentException("Duplicate network node id: " + id);
            }
            nodes.add(new FactionNetworkNode(id,
                    enumValue(FactionNetworkRole.class,
                            requiredString(node, "role"), "network node role"),
                    parseVector(requiredObject(node, "offset"))));
        }
        return nodes;
    }

    private static List<FactionNetworkLink> parseNetworkLinks(
            JsonArray array, List<FactionNetworkNode> nodes) {
        if (array == null) {
            return Collections.emptyList();
        }
        Set<String> ids = new HashSet<String>();
        for (FactionNetworkNode node : nodes) {
            ids.add(node.getId());
        }
        Set<String> seen = new HashSet<String>();
        List<FactionNetworkLink> links = new ArrayList<FactionNetworkLink>();
        for (JsonElement element : array) {
            if (!element.isJsonObject()) {
                throw new IllegalArgumentException("Each network link must be an object.");
            }
            JsonObject link = element.getAsJsonObject();
            requireOnlyKeys(link, "from", "to");
            String from = requiredString(link, "from");
            String to = requiredString(link, "to");
            if (!ids.contains(from) || !ids.contains(to) || from.equals(to)) {
                throw new IllegalArgumentException("Network link references invalid node IDs.");
            }
            String unique = from.compareTo(to) < 0 ? from + "\u0000" + to : to + "\u0000" + from;
            if (!seen.add(unique)) {
                throw new IllegalArgumentException("Duplicate network link.");
            }
            links.add(new FactionNetworkLink(from, to));
        }
        return links;
    }

    private static Set<ResourceLocation> parseBlockIds(JsonArray array) {
        Set<ResourceLocation> result = new HashSet<ResourceLocation>();
        for (JsonElement element : array) {
            if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) {
                throw new IllegalArgumentException("Block tag entries must be registry ID strings.");
            }
            String id = requireResourceLocation(element.getAsString(), "block tag ID");
            if (!result.add(new ResourceLocation(id))) {
                throw new IllegalArgumentException("Duplicate block tag ID: " + id);
            }
        }
        if (result.isEmpty()) {
            throw new IllegalArgumentException("Block tags must not be empty.");
        }
        return result;
    }

    private static Vec3d parseVector(JsonObject object) {
        requireOnlyKeys(object, "x", "y", "z");
        return new Vec3d(finiteDouble(object, "x"), finiteDouble(object, "y"),
                finiteDouble(object, "z"));
    }

    private static void requireOnlyKeys(JsonObject object, String... keys) {
        Set<String> allowed = new HashSet<String>(Arrays.asList(keys));
        for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
            if (!allowed.contains(entry.getKey())) {
                throw new IllegalArgumentException("Unknown property: " + entry.getKey());
            }
        }
    }

    private static JsonObject requiredObject(JsonObject object, String name) {
        JsonElement element = object.get(name);
        if (element == null || !element.isJsonObject()) {
            throw new IllegalArgumentException(name + " must be an object.");
        }
        return element.getAsJsonObject();
    }

    private static JsonArray requiredArray(JsonObject object, String name) {
        JsonArray array = optionalArray(object, name);
        if (array == null) {
            throw new IllegalArgumentException(name + " must be an array.");
        }
        return array;
    }

    private static JsonArray optionalArray(JsonObject object, String name) {
        JsonElement element = object.get(name);
        if (element == null) {
            return null;
        }
        if (!element.isJsonArray()) {
            throw new IllegalArgumentException(name + " must be an array.");
        }
        return element.getAsJsonArray();
    }

    private static String requiredString(JsonObject object, String name) {
        JsonElement element = object.get(name);
        if (element == null || !element.isJsonPrimitive()
                || !element.getAsJsonPrimitive().isString()) {
            throw new IllegalArgumentException(name + " must be a string.");
        }
        String value = element.getAsString().trim();
        if (value.isEmpty()) {
            throw new IllegalArgumentException(name + " must not be empty.");
        }
        return value;
    }

    private static String optionalString(JsonObject object, String name) {
        return object.has(name) ? requiredString(object, name) : null;
    }

    private static boolean requiredBoolean(JsonObject object, String name) {
        JsonElement element = object.get(name);
        if (element == null || !element.isJsonPrimitive()
                || !element.getAsJsonPrimitive().isBoolean()) {
            throw new IllegalArgumentException(name + " must be a boolean.");
        }
        return element.getAsBoolean();
    }

    private static int requiredInt(JsonObject object, String name) {
        JsonElement element = object.get(name);
        if (element == null || !element.isJsonPrimitive()
                || !element.getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException(name + " must be an integer.");
        }
        double value = element.getAsDouble();
        if (!Double.isFinite(value) || value != Math.floor(value)
                || value < Integer.MIN_VALUE || value > Integer.MAX_VALUE) {
            throw new IllegalArgumentException(name + " must be an integer.");
        }
        return (int) value;
    }

    private static int boundedInt(JsonObject object, String name, int min, int max) {
        int value = requiredInt(object, name);
        if (value < min || value > max) {
            throw new IllegalArgumentException(name + " must be in range " + min + ".." + max + ".");
        }
        return value;
    }

    private static double finiteDouble(JsonObject object, String name) {
        JsonElement element = object.get(name);
        if (element == null || !element.isJsonPrimitive()
                || !element.getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException(name + " must be a number.");
        }
        double value = element.getAsDouble();
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException(name + " must be finite.");
        }
        return value;
    }

    private static double positiveDouble(JsonObject object, String name) {
        double value = finiteDouble(object, name);
        if (value <= 0.0D || value > 4096.0D) {
            throw new IllegalArgumentException(name + " must be greater than 0 and at most 4096.");
        }
        return value;
    }

    private static String requireResourceLocation(String value, String name) {
        if (!value.matches("[a-z0-9_.-]+:[a-z0-9/._-]+")) {
            throw new IllegalArgumentException(name + " must be a namespaced resource ID.");
        }
        return value;
    }

    private static <E extends Enum<E>> E enumValue(Class<E> type, String value, String name) {
        try {
            return Enum.valueOf(type, value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Unsupported " + name + ": " + value, exception);
        }
    }

    private static final class PendingEvent {
        private final ScheduledEventDefinition definition;
        private int remainingTicks;

        private PendingEvent(ScheduledEventDefinition definition, int remainingTicks) {
            this.definition = definition;
            this.remainingTicks = remainingTicks;
        }
    }

    private static final class ActiveEvent {
        private final ScheduleKey key;
        private final ScheduledEventDefinition definition;
        private final WorldServer world;
        private int remainingTicks;
        private ForgeChunkManager.Ticket ticket;

        private ActiveEvent(ScheduleKey key, ScheduledEventDefinition definition,
                            WorldServer world) {
            this.key = key;
            this.definition = definition;
            this.world = world;
        }
    }

    private static final class ScheduleKey {
        private final String eventId;
        private final UUID operationId;

        private ScheduleKey(String eventId, UUID operationId) {
            this.eventId = eventId;
            this.operationId = operationId;
        }

        private UUID toUuid() {
            return UUID.nameUUIDFromBytes((eventId + ":" + operationId)
                    .getBytes(StandardCharsets.UTF_8));
        }

        @Override
        public boolean equals(Object object) {
            if (this == object) {
                return true;
            }
            if (!(object instanceof ScheduleKey)) {
                return false;
            }
            ScheduleKey other = (ScheduleKey) object;
            return eventId.equals(other.eventId) && operationId.equals(other.operationId);
        }

        @Override
        public int hashCode() {
            return 31 * eventId.hashCode() + operationId.hashCode();
        }
    }
}
