package com.rdp.militarycore.event;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.rdp.militarycore.config.StrictJson;
import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.FactionEventBus;
import com.rdp.militarycore.events.CivilizationPhaseAdvanceEvent;
import com.rdp.militarycore.events.FactionReconReportEvent;
import com.rdp.militarycore.events.MilitaryEscalationAdvanceEvent;
import com.rdp.militarycore.events.PhaseAdvanceEvent;
import com.rdp.militarycore.events.PlayerSiteIncidentEvent;
import com.rdp.militarycore.integration.WarTechProvider;
import com.rdp.militarycore.network.FactionNetworkLink;
import com.rdp.militarycore.network.FactionNetworkNode;
import com.rdp.militarycore.network.FactionNetworkRole;
import com.rdp.militarycore.faction.FactionIds;
import com.rdp.militarycore.player.FactionReconReport;
import com.rdp.militarycore.simulation.EventExecution;
import com.rdp.militarycore.simulation.PlayerIncident;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.ForgeChunkManager;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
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
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;

public final class JsonEventScheduler {
    private static final Logger LOGGER = LogManager.getLogger("rdp-military-core-events");
    private static final String[] DEFAULT_FILES = {
            "wartech-chaos-artillery-recon.json",
            "wartech-chaos-geran2-recon.json",
            "wartech-chaos-geran2-player-response.json",
            "wartech-chaos-geran5-recon.json",
            "wartech-chaos-geran5-player-response.json",
            "early-artillery.json",
            "early-air-defense-network.json",
            "midgame-cruise-missile.json",
            "midgame-air-defense-network.json",
            "late-game-air-defense-network.json",
            "hbm-generic-missile.json",
            "wartech-iskander-faction-recon.json",
            "wartech-iskander-player-response.json",
            "wartech-kh555-faction-recon.json",
            "wartech-kh555-linked-recon.json",
            "wartech-grad-strike.json",
            "wartech-smerch-strike.json",
            "wartech-uragan-strike.json",
            "wartech-geran-loitering.json",
            "wartech-geran5-loitering.json",
            "wartech-mq9-multi-drone.json",
            "wartech-geran-multi-drone.json",
            "rdp-rduc-local-military-aid.json",
            "rdp-chaos-rduc-interdiction.json",
            "rdp-rduc-evacuation-relocation.json",
            "rdp-rduc-grad-escalation.json",
            "rdp-chaos-geran5-escalation.json",
            "rdp-rduc-iskander-counterstrike.json",
            "rdp-rduc-hbm-escalation.json",
            "lab-rduc-m1a2-patrol-action.json",
            "lab-rduc-observation-action.json",
            "lab-chaos-observation-action.json",
            "lab-rduc-kurganets-transport-action.json"
    };
    private static final int MAX_DELAY_TICKS = 72000;
    private static final int MAX_DURATION_TICKS = 72000;
    private static final long MAX_SCAN_VOLUME = 1000000L;
    private static final int MAX_ACTIVE_DURATION_EVENTS_PER_FACTION = 2;
    private static final int MAX_ACTIVE_DURATION_EVENTS_PER_WORLD = 5;

    private final File eventsDirectory;
    private final MinecraftEventSpawner spawner = new MinecraftEventSpawner();
    private final LinkedEventRunner linkedEvents = new LinkedEventRunner();
    private final Map<String, ScheduledEventDefinition> definitions =
            new LinkedHashMap<String, ScheduledEventDefinition>();
    private final Map<ScheduleKey, PendingEvent> pending =
            new LinkedHashMap<ScheduleKey, PendingEvent>();
    private final Map<ScheduleKey, ActiveEvent> active = new HashMap<ScheduleKey, ActiveEvent>();
    private final Set<ScheduleKey> completed = new HashSet<ScheduleKey>();
    private FactionEventBus.Subscription phaseSubscription;
    private FactionEventBus.Subscription escalationSubscription;
    private FactionEventBus.Subscription civilizationPhaseSubscription;
    private FactionEventBus.Subscription reconSubscription;
    private FactionEventBus.Subscription incidentSubscription;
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
        publish(readConfiguration());
        return getDefinitionIds();
    }

    public Configuration readConfiguration() throws IOException {
        return readConfiguration(false);
    }

    public Configuration readConfiguration(boolean validateNative) throws IOException {
        if (!eventsDirectory.isDirectory()) {
            throw new IOException("Event configuration directory does not exist: " + eventsDirectory);
        }
        File[] files = eventsDirectory.listFiles((directory, name) -> name.endsWith(".json"));
        if (files == null) {
            throw new IOException("Could not list event configuration directory: " + eventsDirectory);
        }
        Arrays.sort(files, Comparator.comparing(File::getName));

        Map<String, ScheduledEventDefinition> loaded = new LinkedHashMap<>();
        Map<String, String> actionRevisions = new LinkedHashMap<>();
        Map<String, String> deploymentStages = new HashMap<>();
        Map<String, JsonObject> linkedRoots = new LinkedHashMap<>();
        Map<String, Integer> transportCapacities = new HashMap<>();
        for (File file : files) {
            try {
                JsonObject root = StrictJson.parseObject(StrictJson.readBytes(file.toPath()), file.getName());
                JsonElement version = root.get("schemaVersion");
                if (version != null && version.isJsonPrimitive() && version.getAsJsonPrimitive().isNumber()
                        && "3".equals(version.getAsString())) {
                    linkedRoots.put(file.getName(), root);
                    continue;
                }
                ScheduledEventDefinition definition = version != null && version.isJsonPrimitive()
                        && "2".equals(version.getAsString())
                        ? LegacyEventMigration.restore(root) : parseDefinition(root);
                if (validateNative && definition.getSpawnType() == EventSpawnType.SITE_TRANSPORT) {
                    Integer capacity = validateTransportDefinition(file, definition);
                    if (capacity != null) transportCapacities.put(definition.getId(), capacity);
                }
                if (loaded.put(definition.getId(), definition) != null) {
                    throw new IllegalArgumentException("Duplicate event id: " + definition.getId());
                }
                actionRevisions.put(definition.getId(), EventTemplate.fingerprint(root.toString()));
                String stage = optionalString(root, "containedGameStage");
                if (stage != null) deploymentStages.put(definition.getId(), stage);
            } catch (JsonParseException | IllegalArgumentException exception) {
                throw new IOException("Invalid event definition " + file.getName() + ": "
                        + exception.getMessage(), exception);
            }
        }
        Map<String, EventTemplate> templates = new LinkedHashMap<>();
        for (Map.Entry<String, JsonObject> entry : linkedRoots.entrySet()) {
            try {
                EventTemplate template = EventTemplate.parse(entry.getValue(), loaded, actionRevisions);
                for (EventTemplate.Step step : template.steps.values()) {
                    Integer capacity = transportCapacities.get(step.action.getId());
                    if (capacity != null && step.minimumPassengers > capacity) {
                        throw new IllegalArgumentException("Step " + step.id + " minimumPassengers="
                                + step.minimumPassengers + " exceeds " + step.action.getVariant() + " seat capacity " + capacity);
                    }
                }
                if (loaded.containsKey(template.id) || templates.put(template.id, template) != null) {
                    throw new IllegalArgumentException("Duplicate event id: " + template.id);
                }
            } catch (JsonParseException | IllegalArgumentException exception) {
                throw new IOException("Invalid event template " + entry.getKey() + ": " + exception.getMessage(), exception);
            }
        }
        try {
            EventTemplate.validateOutcomeTriggers(templates);
        } catch (IllegalArgumentException invalid) {
            throw new IOException("Invalid event template triggers: " + invalid.getMessage(), invalid);
        }
        Map<String, EventTemplate> deployments = new LinkedHashMap<>();
        loaded.forEach((id, action) -> {
            if (action.getSpawnType() == EventSpawnType.WARTECH_ARTILLERY) {
                deployments.put(id, EventTemplate.containedArtillery(action, actionRevisions.get(id), deploymentStages.get(id)));
            }
        });
        return new Configuration(loaded, templates, deployments);
    }

    private static Integer validateTransportDefinition(File file, ScheduledEventDefinition definition) {
        if (!net.minecraftforge.fml.common.Loader.isModLoaded("mcheli")
                || !com.rdp.militarycore.integration.McHeliVehicleProvider.isVerified()) {
            LOGGER.warn("Event definition {}: variant={} needs the optional verified McHeliCE transport provider",
                    file.getName(), definition.getVariant());
            return null;
        }
        int capacity = com.rdp.militarycore.integration.McHeliGround.passengerCapacity(definition.getVariant());
        if (capacity == 0) {
            throw new IllegalArgumentException("variant has no compatible McHeliCE passenger seats: " + definition.getVariant());
        }
        return capacity;
    }

    public synchronized void publish(Configuration configuration) {
        definitions.clear();
        definitions.putAll(configuration.actions);
        linkedEvents.useTemplates(configuration.templates, configuration.deployments);
    }

    public static final class Configuration {
        private final Map<String, ScheduledEventDefinition> actions;
        private final Map<String, EventTemplate> templates;
        private final Map<String, EventTemplate> deployments;

        public boolean hasWarFront(String id, String attacker, String defender, int dimension) {
            EventTemplate template = templates.get(id);
            return template != null && template.enabled && template.trigger == EventTemplate.Trigger.WAR_FRONT
                    && template.faction.equals(attacker) && template.value.equals(defender) && template.dimension == dimension;
        }

        private Configuration(Map<String, ScheduledEventDefinition> actions, Map<String, EventTemplate> templates,
                              Map<String, EventTemplate> deployments) {
            this.actions = Collections.unmodifiableMap(actions);
            this.templates = Collections.unmodifiableMap(templates);
            this.deployments = Collections.unmodifiableMap(deployments);
        }
    }

    public synchronized void start(FactionEventBus eventBus) {
        Objects.requireNonNull(eventBus, "eventBus");
        if (started) {
            return;
        }
        phaseSubscription = eventBus.subscribe(PhaseAdvanceEvent.class, this::onPhaseAdvance);
        escalationSubscription = eventBus.subscribe(
                MilitaryEscalationAdvanceEvent.class, this::onMilitaryEscalationAdvance);
        civilizationPhaseSubscription =
                eventBus.subscribe(CivilizationPhaseAdvanceEvent.class, this::onCivilizationPhaseAdvance);
        reconSubscription = eventBus.subscribe(FactionReconReportEvent.class, this::onReconReport);
        incidentSubscription = eventBus.subscribe(PlayerSiteIncidentEvent.class, this::onPlayerIncident);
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
        if (escalationSubscription != null) {
            escalationSubscription.close();
            escalationSubscription = null;
        }
        if (civilizationPhaseSubscription != null) {
            civilizationPhaseSubscription.close();
            civilizationPhaseSubscription = null;
        }
        if (reconSubscription != null) {
            reconSubscription.close();
            reconSubscription = null;
        }
        if (incidentSubscription != null) {
            incidentSubscription.close();
            incidentSubscription = null;
        }
        for (ActiveEvent event : new ArrayList<ActiveEvent>(active.values())) {
            releaseTicket(event);
        }
        active.clear();
        pending.clear();
        completed.clear();
        linkedEvents.reset();
        started = false;
    }

    public List<String> combatScenarioIds() {
        return linkedEvents.combatScenarioIds();
    }

    public Map<String, TestScenario> linkedTestScenarios() {
        return linkedEvents.testScenarios();
    }

    public boolean withdrawTestContact(UUID event) {
        return linkedEvents.withdrawTestContact(event);
    }

    public enum Cancellation {
        UNAVAILABLE, BUSY, NOT_FOUND, ALREADY_TERMINAL, CANCELLED, RECALL_REQUESTED, NATIVE_RECOVERY_REQUIRED
    }

    /** Submits a one-step native artillery deployment whose effects are confined by the pinned adapter.
     * The caller owns zone validation and retains authority only while the live session remains valid.
     * Admission is acknowledged separately through EventExecutionChangedEvent.
     */
    public UUID offerContainedArtillery(String definition, UUID run, WorldServer world,
                                        EntityPlayerMP operator,
                                        EventExecution.Containment containment, BlockPos target,
                                        boolean bypassProgression, BooleanSupplier permits) {
        if (!started || world == null || !Objects.requireNonNull(world.getMinecraftServer()).isCallingFromMinecraftThread()) return null;
        Objects.requireNonNull(containment, "containment");
        return linkedEvents.offerContainedArtillery(definition, Objects.requireNonNull(run, "run"), world,
                new ContainedArtillery.Authority(Objects.requireNonNull(operator, "operator"), containment.zone,
                        bypassProgression, Objects.requireNonNull(permits, "permits")), containment,
                Objects.requireNonNull(target, "target"));
    }

    /**
     * Stops a linked execution before dispatch or requests a saved native recon recall.
     * The caller authorizes the operator. A cancellation result does not certify world cleanup.
     */
    public CompletableFuture<Cancellation> cancelLinkedEvent(WorldServer world, UUID executionId) {
        return linkedEvents.cancel(world, Objects.requireNonNull(executionId, "executionId"));
    }

    public boolean offerFactionTestRecon(String manualTemplate, UUID source, WorldServer world,
                                         String faction, BlockPos objective) {
        if (manualTemplate != null) {
            return linkedEvents.offerFactionTestRecon(manualTemplate, source, world, faction, objective);
        }
        return linkedEvents.offer(EventTemplate.Trigger.FACTION_RECON, null, source, world,
                faction, objective, null, LinkedEventRunner.now(world));
    }

    /** A read-only view of the validated configuration used by the scheduler. */
    public static final class TestScenario {
        public final String id, revision, faction, trigger, value;
        public final int dimension, timeout, cooldown;
        public final boolean enabled, contact, recon;
        public final List<TestStep> steps;

        public boolean observesCampaign() {
            return "WAR_FRONT".equals(trigger) || "PLAYER_INCIDENT".equals(trigger);
        }

        TestScenario(EventTemplate template) {
            id = template.id;
            revision = template.revision;
            faction = template.faction;
            trigger = template.trigger.name();
            value = template.value;
            dimension = template.dimension;
            timeout = template.timeoutTicks;
            cooldown = template.cooldownTicks;
            enabled = template.enabled;
            contact = template.trigger.isCombatContact();
            recon = template.trigger == EventTemplate.Trigger.FACTION_RECON;
            List<TestStep> configured = new ArrayList<>();
            template.steps.values().forEach(step -> configured.add(new TestStep(step)));
            steps = Collections.unmodifiableList(configured);
        }
    }

    public static final class TestStep {
        public final String id, expected, requiredPhase, fallback, next;
        public final ScheduledEventDefinition action;
        public final boolean ownedPad, siteOrigin;
        public final int stock, minimumPassengers;

        private TestStep(EventTemplate.Step step) {
            id = step.id;
            expected = step.outcome().name();
            requiredPhase = step.requiredPhase;
            fallback = step.onUnavailable;
            next = step.onSuccess;
            action = step.action;
            ownedPad = step.ownedHbmPad;
            siteOrigin = step.siteOrigin;
            stock = step.stockCost;
            minimumPassengers = step.action.getSpawnType() == EventSpawnType.SITE_TRANSPORT ? step.minimumPassengers : 0;
        }
    }

    public boolean offerWarFront(String template, UUID source, WorldServer world, SimulationData.Site origin,
                                 SimulationData.Site objective, BlockPos target, long plannedAt) {
        return linkedEvents.offerWarFront(template, source, world, origin, objective, target, plannedAt);
    }

    public boolean usesCombatContacts() {
        return linkedEvents.usesCombatContacts();
    }

    public UUID offerCombatContact(String template, WorldServer world, SimulationData.Site site,
                                   Entity subject, boolean factionContact, String subjectType) {
        return linkedEvents.offerContact(template, world, site, subject, factionContact, subjectType);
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
        List<String> ids = new ArrayList<>(definitions.keySet());
        ids.addAll(linkedEvents.ids());
        return Collections.unmodifiableList(ids);
    }

    public synchronized ScheduledEventDefinition getDefinition(String id) {
        return definitions.get(id);
    }

    private synchronized void onPhaseAdvance(PhaseAdvanceEvent phaseEvent) {
        scheduleMatchingPhase(phaseEvent.getNextPhase(), phaseEvent.getOperationId(), phaseEvent.getFactionId());
    }

    private synchronized void onCivilizationPhaseAdvance(CivilizationPhaseAdvanceEvent phaseEvent) {
        scheduleMatchingPhase(phaseEvent.getTriggerPhase(), phaseEvent.getOperationId(), null);
    }

    private void scheduleMatchingPhase(String triggerPhase, UUID operationId, String faction) {
        for (WorldServer world : DimensionManager.getWorlds()) {
            linkedEvents.offer(EventTemplate.Trigger.PHASE, triggerPhase, operationId, world,
                    faction, null, null, LinkedEventRunner.now(world));
        }
        for (ScheduledEventDefinition definition : definitions.values()) {
            if (!definition.isEnabled() || !definition.getTriggerPhase().equals(triggerPhase)) {
                continue;
            }
            ScheduleKey key = new ScheduleKey(definition.getId(), operationId);
            if (completed.contains(key) || pending.containsKey(key) || active.containsKey(key)) {
                continue;
            }
            pending.put(key, new PendingEvent(definition, definition.getDelayTicks(), null));
            LOGGER.info("Scheduled event {} for phase {} in operation {}.",
                    definition.getId(), triggerPhase, operationId);
        }
    }

    private synchronized void onMilitaryEscalationAdvance(MilitaryEscalationAdvanceEvent event) {
        for (ScheduledEventDefinition definition : selectMilitaryEscalationEvents(
                definitions.values(), event.getFactionId(), event.getLevel())) {
            ScheduleKey key = new ScheduleKey(definition.getId(), event.getOperationId());
            if (completed.contains(key) || pending.containsKey(key) || active.containsKey(key)) {
                continue;
            }
            pending.put(key, new PendingEvent(definition, definition.getDelayTicks(), null));
            LOGGER.info("Scheduled military escalation event {} at level {} for operation {}.",
                    definition.getId(), event.getLevel(), event.getOperationId());
        }
    }

    static List<ScheduledEventDefinition> selectMilitaryEscalationEvents(
            Iterable<ScheduledEventDefinition> candidates, String faction, int level) {
        List<ScheduledEventDefinition> selected = new ArrayList<>();
        if (faction == null || level < 1) {
            return Collections.emptyList();
        }
        for (ScheduledEventDefinition definition : candidates) {
            ScheduledEventDefinition.MilitaryEscalationTrigger trigger =
                    definition.getMilitaryEscalationTrigger();
            if (definition.isEnabled() && trigger != null
                    && faction.equals(definition.getFactionId())
                    && trigger.getLevel() == level) {
                selected.add(definition);
            }
        }
        selected.sort(Comparator.comparing(ScheduledEventDefinition::getId));
        return Collections.unmodifiableList(selected);
    }

    private synchronized void onPlayerIncident(PlayerSiteIncidentEvent event) {
        PlayerIncident incident = event.getIncident();
        if (incident.kind == PlayerIncident.Kind.RESTRICTED_ACCESS
                || incident.position == null || FactionCore.INSTANCE == null
                || FactionCore.INSTANCE.getSimulation() == null) {
            return;
        }
        SimulationData.Site site = FactionCore.INSTANCE.getSimulation().data().getSite(incident.site);
        if (site == null) {
            return;
        }
        WorldServer world = DimensionManager.getWorld(site.bounds.dimension);
        if (world == null || world.isRemote || !FactionCore.INSTANCE.getSimulation().registeredSites()
                .permitsPlayerIncidentResponse(world, incident)) {
            return;
        }
        if (linkedEvents.offer(EventTemplate.Trigger.PLAYER_INCIDENT, null, incident.id, world,
                incident.faction, incident.position, incident.player, incident.observedAt)) return;
        // Only MLRS currently has an enrolled launch asset for this response path.
        List<ScheduledEventDefinition> qualified = new ArrayList<>();
        if (WarTechProvider.verified()) {
            for (ScheduledEventDefinition candidate : definitions.values()) {
                if (candidate.getSpawnType() == EventSpawnType.WARTECH_MLRS_DEPLOYMENT) qualified.add(candidate);
            }
        }
        ScheduledEventDefinition definition = selectPlayerIncidentResponse(qualified,
                incident.faction, world.provider.getDimension(), event.getCurrentReputation(),
                incident.id);
        if (definition == null) {
            return;
        }
        ScheduleKey key = new ScheduleKey(definition.getId(), incident.id);
        if (pending.size() >= 128 || pending.containsKey(key) || active.containsKey(key)
                || completed.contains(key)) return;
        long age = world.getMinecraftServer().getWorld(0).getTotalWorldTime() - incident.observedAt;
        pending.put(key, new PendingEvent(definition, (int) Math.max(0L, definition.getDelayTicks() - age), null));
    }

    static ScheduledEventDefinition selectPlayerIncidentResponse(
            Iterable<ScheduledEventDefinition> candidates, String sourceFaction, int dimension,
            int reputation, UUID incidentId) {
        int strongestThreshold = Integer.MAX_VALUE;
        List<ScheduledEventDefinition> strongest = new ArrayList<ScheduledEventDefinition>();
        for (ScheduledEventDefinition definition : candidates) {
            ScheduledEventDefinition.EscalationTrigger trigger = definition.getEscalationTrigger();
            if (!definition.isEnabled() || trigger == null
                    || trigger.getMode()
                    != ScheduledEventDefinition.EscalationTrigger.Mode.HOSTILE_PLAYER_INCIDENT
                    || !sourceFaction.equals(trigger.getSourceFaction())
                    || reputation > trigger.getMinimumReputation()
                    || definition.getDimension() != dimension) {
                continue;
            }
            if (trigger.getMinimumReputation() < strongestThreshold) {
                strongestThreshold = trigger.getMinimumReputation();
                strongest.clear();
            }
            if (trigger.getMinimumReputation() == strongestThreshold) {
                strongest.add(definition);
            }
        }
        if (strongest.isEmpty()) {
            return null;
        }
        Collections.sort(strongest, (left, right) -> left.getId().compareTo(right.getId()));
        return strongest.get(Math.floorMod(incidentId.hashCode(), strongest.size()));
    }

    static TargetSelector.Target selectConfiguredTarget(TargetSelector.WorldView world,
                                                         ScheduledEventDefinition definition) {
        return TargetSelector.select(world, definition.getTargetQuery());
    }

    private synchronized void onReconReport(FactionReconReportEvent event) {
        FactionReconReport report = event.getReport();
        if (!report.isTargetingUnlocked() || report.getContacts().isEmpty()) {
            return;
        }
        WorldServer world = DimensionManager.getWorld(report.getDimension());
        if (world == null || world.isRemote || FactionCore.INSTANCE == null
                || FactionCore.INSTANCE.getSimulation() == null) {
            return;
        }
        long now = world.getTotalWorldTime();
        for (FactionReconReport.Contact contact : report.getContacts()) {
            if (contact.getUuid() == null || contact.isFriendly()
                    || contact.getType() == FactionReconReport.Contact.TYPE_PLAYER
                    || contact.getRelation() != FactionReconReport.Contact.RELATION_HOSTILE) {
                continue;
            }
            long age = now - contact.getLastSeen();
            if (age < 0L) {
                continue;
            }
            UUID contactId;
            try {
                contactId = UUID.fromString(contact.getUuid());
            } catch (IllegalArgumentException invalid) {
                LOGGER.warn("Ignoring recon contact with invalid entity UUID from faction {}.",
                        event.getFactionId());
                continue;
            }
            String targetFaction = verifiedHostileFaction(world, contactId,
                    event.getFactionId());
            if (targetFaction == null) {
                continue;
            }
            UUID operation = UUID.nameUUIDFromBytes((event.getFactionId() + "/"
                    + event.getReporterId() + "/" + contactId + "/" + contact.getLastSeen())
                    .getBytes(StandardCharsets.UTF_8));
            if (age <= 1200) {
                SimulationRuntime runtime = FactionCore.INSTANCE.getSimulation();
                if (runtime.belongsToServer(world) && runtime.isLoaded()) {
                    runtime.registeredSites().offerNuclearRecon(world, operation, event.getFactionId(), targetFaction,
                            contactId, new BlockPos(contact.getX(), contact.getY(), contact.getZ()), contact.getLastSeen());
                }
            }
            if (age <= 1200 && linkedEvents.offer(EventTemplate.Trigger.FACTION_RECON, null, operation, world,
                        event.getFactionId(), new BlockPos(contact.getX(), contact.getY(), contact.getZ()),
                        null, LinkedEventRunner.now(world) - age)) continue;
            ScheduledEventDefinition definition = selectFactionReconResponse(
                    definitions.values(), event.getFactionId(), report.getDimension(), age, operation);
            if (definition != null) {
                TargetSelector.Target target = selectConfiguredTarget(
                        new MinecraftTargetWorld(world), definition);
                if (target != null) {
                    scheduleEscalation(definition, operation, target);
                } else {
                    LOGGER.info("Event {} skipped recon contact {} because its configured target was unavailable.",
                            definition.getId(), contactId);
                }
            }
        }
    }

    static ScheduledEventDefinition selectFactionReconResponse(
            Iterable<ScheduledEventDefinition> candidates, String sourceFaction,
            int dimension, long contactAgeTicks, UUID operationId) {
        if (sourceFaction == null || operationId == null || contactAgeTicks < 0L) {
            return null;
        }
        List<ScheduledEventDefinition> eligible = new ArrayList<ScheduledEventDefinition>();
        for (ScheduledEventDefinition definition : candidates) {
            ScheduledEventDefinition.EscalationTrigger trigger = definition.getEscalationTrigger();
            if (definition.isEnabled() && trigger != null
                    && trigger.getMode()
                    == ScheduledEventDefinition.EscalationTrigger.Mode.HOSTILE_FACTION_RECON
                    && sourceFaction.equals(trigger.getSourceFaction())
                    && contactAgeTicks <= trigger.getMaxContactAgeTicks()
                    && definition.getDimension() == dimension) {
                eligible.add(definition);
            }
        }
        if (eligible.isEmpty()) {
            return null;
        }
        int selected = Math.floorMod(operationId.hashCode(), eligible.size());
        return eligible.get(selected);
    }

    private String verifiedHostileFaction(WorldServer world, UUID entityId, String sourceFaction) {
        FactionCore core = FactionCore.INSTANCE;
        if (core == null || core.getSimulation() == null) {
            return null;
        }
        SimulationData.Asset asset = core.getSimulation().data().getAsset(entityId);
        if (asset != null && asset.status != SimulationData.AssetState.RETIRED
                && asset.dimension == world.provider.getDimension()
                && !sourceFaction.equals(asset.owner) && core.areHostile(sourceFaction, asset.owner)) {
            return asset.owner;
        }
        Entity entity = world.getEntityFromUuid(entityId);
        if (entity == null || entity.isDead) {
            return null;
        }
        ResourceLocation faction = core.getEntityFaction(entity);
        if (faction == null && entity.getClass().getName()
                .startsWith("com.wartec.wartecmod.port.entity.")) {
            try {
                String team = (String) entity.getClass().getMethod("getOwnerTeam").invoke(entity);
                if (team != null && !team.isEmpty()) {
                    faction = new ResourceLocation(team);
                }
            } catch (ReflectiveOperationException failure) {
                LOGGER.warn("Could not resolve WarTech recon contact faction for {}.", entityId, failure);
                return null;
            }
        }
        String factionId = faction == null ? null : faction.toString();
        return factionId != null && !sourceFaction.equals(factionId)
                && core.areHostile(sourceFaction, factionId) ? factionId : null;
    }

    private void scheduleEscalation(ScheduledEventDefinition definition, UUID operationId,
                                    TargetSelector.Target target) {
        ScheduleKey key = new ScheduleKey(definition.getId(), operationId);
        if (completed.contains(key) || pending.containsKey(key) || active.containsKey(key)) {
            return;
        }
        pending.put(key, new PendingEvent(definition, definition.getDelayTicks(), target));
        LOGGER.info("Scheduled {} escalation event {} from verified evidence {}.",
                definition.getEscalationTrigger().getMode(), definition.getId(), operationId);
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
        linkedEvents.unload(world);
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

    /** Queues attributed stationary entities for cleanup, including entities restored with a saved chunk. */
    @SubscribeEvent
    public void onContainedEntityJoin(EntityJoinWorldEvent event) {
        linkedEvents.observeContained(event.getEntity());
    }

    public void onMissionCompleted(WorldServer world, com.rdp.militarycore.simulation.MissionContract mission) {
        if (mission.phase == com.rdp.militarycore.simulation.MissionContract.Phase.COMPLETED) {
            linkedEvents.offer(EventTemplate.Trigger.MISSION_COMPLETED, mission.definition, mission.id, world,
                    mission.faction, null, null, mission.changedAt);
        }
    }

    public boolean permitsNativeImpact(Entity entity) {
        return linkedEvents.mayImpact(entity);
    }

    public UUID nativeImpactOperation(Entity entity) {
        return entity.getEntityData().hasUniqueId(LinkedEventRunner.EXECUTION_TAG) && permitsNativeImpact(entity)
                ? entity.getEntityData().getUniqueId(LinkedEventRunner.EXECUTION_TAG) : null;
    }

    public void observeNativeImpact(Entity entity) {
        linkedEvents.recordImpact(entity);
    }

    public void observeNativeRecon(Entity entity) {
        if (!entity.world.isRemote && entity.getEntityData().hasUniqueId(LinkedEventRunner.EXECUTION_TAG)) {
            entity.getEntityData().setBoolean(LinkedEventRunner.RECON_COMPLETED_TAG, true);
        }
    }

    public boolean permitsAssignedLaunch(Entity launcher, UUID event, BlockPos target) {
        return linkedEvents.permitsAssignedLaunch(launcher, event, target);
    }

    public boolean identifyAssignedShot(Entity shot, Entity launcher, UUID event, BlockPos target) {
        return linkedEvents.identifyAssignedShot(shot, launcher, event, target);
    }

    public void observeHbmInterception(WorldServer world, String faction, Entity target) {
        linkedEvents.offer(EventTemplate.Trigger.HBM_INTERCEPTION, null, target.getUniqueID(),
                world, faction, target.getPosition(), null, LinkedEventRunner.now(world));
    }

    private void tick(WorldServer world) {
        linkedEvents.tick(world);
        if (world.provider.getDimension() == 0 && world.getTotalWorldTime() % 100 == 0) {
            FactionCore core = FactionCore.INSTANCE;
            SimulationRuntime runtime = core == null ? null : core.getSimulation();
            if (runtime != null && runtime.belongsToServer(world) && runtime.isLoaded()
                    && !runtime.data().requiresMigration() && runtime.data().getReadError() == null) {
                long now = world.getTotalWorldTime();
                int warning = core.getV3Profile() == null ? 0 : core.getV3Profile().sites.warWarningTicks;
                for (PlayerIncident incident : runtime.data().recentPlayerResponseEvidence(now, warning + 1200)) {
                    onPlayerIncident(new PlayerSiteIncidentEvent(incident,
                            runtime.data().getStanding(incident.player, incident.faction).reputation));
                }
            }
        }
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
        ScheduledEventDefinition.EscalationTrigger trigger = definition.getEscalationTrigger();
        boolean playerResponse = trigger != null && trigger.getMode()
                == ScheduledEventDefinition.EscalationTrigger.Mode.HOSTILE_PLAYER_INCIDENT;
        FactionCore core = FactionCore.INSTANCE;
        SimulationRuntime runtime = core == null ? null : core.getSimulation();
        synchronized (this) {
            if (pending.get(key) != pendingEvent) {
                return;
            }
            if (!hasActiveCapacity(definition)
                    || (playerResponse && runtime != null && runtime.isWritePending())) {
                return;
            }
            pending.remove(key);
        }
        if (playerResponse) {
            dispatchPlayerResponse(world, key, definition, runtime);
            return;
        }
        TargetSelector.Target target = pendingEvent.target == null
                ? TargetSelector.select(new MinecraftTargetWorld(world), definition.getTargetQuery())
                : pendingEvent.target;
        if (target == null) {
            LOGGER.error("Event {} did not run: target selection returned no match.",
                    definition.getId());
            markCompleted(key);
            return;
        }

        ActiveEvent running = new ActiveEvent(key, definition, world);
        boolean ticketTransferred = false;
        try {
            if (pendingEvent.target != null
                    && definition.getSpawnType() == EventSpawnType.WARTECH_MLRS_DEPLOYMENT) {
                boolean launched;
                try {
                    launched = core != null && core.getSimulation() != null
                            && core.getSimulation().registeredSites().fireAssignedArtillery(
                            world, definition.getFactionId(), definition.getVariant(), target.getPosition());
                } catch (ReflectiveOperationException | RuntimeException failure) {
                    throw new EventSpawnException("Could not command the assigned WarTech artillery platform.",
                            failure);
                }
                if (!launched) {
                    throw new EventSpawnException("No active, lifecycle-managed assigned artillery platform "
                            + "is available for " + definition.getVariant() + ".");
                }
                markCompleted(key);
                return;
            }
            if (definition.getSpawnType() == EventSpawnType.WARTECH_ARTILLERY) {
                running.ticket = forceStrikeChunks(world, target.getPosition());
            }
            Vec3d spawnOrigin = definition.getSpawnOrigin();
            if (definition.getSpawnOriginMode()
                    == ScheduledEventDefinition.SpawnOriginMode.NEAREST_CONFIGURED_RDUC_DEFENSE_SITE) {
                Vec3d resolvedOrigin = core == null || core.getSimulation() == null ? null
                        : core.getSimulation().registeredSites().resolveAirDefenseNetworkOrigin(
                                world, target.getPosition(), definition.getFactionId());
                if (resolvedOrigin == null) {
                    throw new EventSpawnException("No loaded, operable configured RDUC defense site "
                            + "is available for the air-defense network.");
                }
                spawnOrigin = resolvedOrigin;
            }
            List<Entity> spawnedEntities = spawner.spawn(world, definition, target, spawnOrigin);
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

    private void dispatchPlayerResponse(WorldServer world, ScheduleKey key, ScheduledEventDefinition definition,
                                        SimulationRuntime runtime) {
        PlayerIncident incident = runtime == null || !runtime.isLoaded() ? null
                : runtime.data().getPlayerIncident(key.operationId);
        if (incident == null || !definition.getFactionId().equals(incident.faction)
                || !supportsPlayerIncidentResponse(definition.getSpawnType())
                || !runtime.registeredSites().permitsPlayerIncidentResponse(world, incident)) {
            LOGGER.info("Event {} ended because incident {} lost local authority.", definition.getId(), key.operationId);
            markCompleted(key);
            return;
        }
        long admissionTime = world.getMinecraftServer().getWorld(0).getTotalWorldTime();
        runtime.submit(() -> runtime.data().preparePlayerResponse(incident.id, admissionTime, definition.getId())).thenCompose(prepared -> {
            if (prepared == null) return java.util.concurrent.CompletableFuture.completedFuture(false);
            long now = world.getMinecraftServer().getWorld(0).getTotalWorldTime();
            boolean issued = false;
            if (now < prepared.deadline && runtime.registeredSites().permitsPlayerIncidentResponse(world, incident)) {
                TargetSelector.Target target = TargetSelector.Target.coordinates(
                        new Vec3d(incident.position.getX() + 0.5D, incident.position.getY(), incident.position.getZ() + 0.5D));
                try {
                    if (definition.getSpawnType() == EventSpawnType.WARTECH_MLRS_DEPLOYMENT
                            && WarTechProvider.verified()) {
                        issued = runtime.registeredSites().fireAssignedArtillery(
                                world, definition.getFactionId(), definition.getVariant(),
                                target.getPosition(), incident.site);
                    } else {
                        LOGGER.info("Faction mission {} held: no qualified native reservation for {}.",
                                prepared.id, definition.getId());
                    }
                } catch (ReflectiveOperationException | RuntimeException failure) {
                    LOGGER.error("Provider request failed for incident {}", incident.id, failure);
                }
            }
            boolean requested = issued;
            return runtime.submit(() -> runtime.data().recordPlayerResponseDispatch(prepared.id, now, requested))
                    .thenApply(recorded -> recorded && requested);
        }).whenComplete((issued, failure) -> {
            if (failure != null) {
                LOGGER.error("Could not persist response for incident {}", incident.id, failure);
            }
        });
    }

    private static boolean supportsPlayerIncidentResponse(EventSpawnType spawnType) {
        return spawnType == EventSpawnType.WARTECH_MLRS_DEPLOYMENT
                || spawnType == EventSpawnType.WARTECH_ISKANDER_MISSILE
                || spawnType == EventSpawnType.WARTECH_LOITERING_MUNITION
                || spawnType == EventSpawnType.HBM_MISSILE;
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
                "module", "variant", "target", "networkNodes", "networkLinks",
                "escalationTrigger", "militaryEscalationTrigger", "spawnOriginMode", "containedGameStage");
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
        String containedStage = optionalString(object, "containedGameStage");
        if (containedStage != null && (spawnType != EventSpawnType.WARTECH_ARTILLERY
                || !containedStage.matches("[a-z0-9_./:-]{1,64}"))) {
            throw new IllegalArgumentException("Invalid containedGameStage for " + spawnType);
        }
        Vec3d origin = parseVector(requiredObject(object, "spawnOrigin"));
        String faction = FactionIds.requireValid(
                requireResourceLocation(requiredString(object, "faction"), "faction"));
        String module = optionalString(object, "module");
        String variant = optionalString(object, "variant");
        TargetSelector.Query target = parseTarget(requiredObject(object, "target"));
        List<FactionNetworkNode> nodes =
                parseNetworkNodes(optionalArray(object, "networkNodes"));
        List<FactionNetworkLink> links =
                parseNetworkLinks(optionalArray(object, "networkLinks"), nodes);
        ScheduledEventDefinition.EscalationTrigger escalationTrigger =
                parseEscalationTrigger(object);
        ScheduledEventDefinition.MilitaryEscalationTrigger militaryEscalationTrigger =
                parseMilitaryEscalationTrigger(object);
        String spawnOriginModeValue = optionalString(object, "spawnOriginMode");
        ScheduledEventDefinition.SpawnOriginMode spawnOriginMode = spawnOriginModeValue == null
                ? ScheduledEventDefinition.SpawnOriginMode.STATIC
                : enumValue(ScheduledEventDefinition.SpawnOriginMode.class, spawnOriginModeValue,
                        "spawnOriginMode");

        if ((spawnType == EventSpawnType.SITE_PATROL || spawnType == EventSpawnType.SITE_TRANSPORT)
                && (enabled || escalationTrigger != null
                || variant == null || !variant.matches("mcheli:[a-z0-9_./-]+"))) {
            throw new IllegalArgumentException(spawnType + " is a linked-only action with a McHeliCE variant: " + variant);
        }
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
                && variant != null && !("TOMAHAWK".equals(variant) || "KALIBR".equals(variant)
                || "KH555".equals(variant))) {
            throw new IllegalArgumentException("Cruise missile variant must be TOMAHAWK, KALIBR or KH555.");
        }
        if (spawnType == EventSpawnType.WARTECH_ISKANDER_MISSILE
                && variant != null && !"ISKANDER".equals(variant)) {
            throw new IllegalArgumentException("Iskander missile variant must be ISKANDER.");
        }
        if (spawnType == EventSpawnType.WARTECH_MLRS_DEPLOYMENT
                && variant != null && !("GRAD".equals(variant) || "SMERCH".equals(variant)
                || "URAGAN".equals(variant))) {
            throw new IllegalArgumentException("MLRS variant must be GRAD, SMERCH or URAGAN.");
        }
        if (spawnType == EventSpawnType.WARTECH_LOITERING_MUNITION
                && variant != null && !("GERAN2".equals(variant) || "GERAN5".equals(variant))) {
            throw new IllegalArgumentException("Loitering munition variant must be GERAN2 or GERAN5.");
        }
        if (spawnType == EventSpawnType.WARTECH_MULTI_DRONE_STRIKE
                && variant != null && !("MQ9".equals(variant) || "GERAN2".equals(variant)
                || "GERAN5".equals(variant))) {
            throw new IllegalArgumentException("Multi-drone variant must be MQ9, GERAN2 or GERAN5.");
        }
        if (spawnType == EventSpawnType.WARTECH_UAV
                && variant != null && !"MQ9".equals(variant)) {
            throw new IllegalArgumentException("WARTECH_UAV variant must be MQ9.");
        }
        if (spawnType == EventSpawnType.HBM_MISSILE
                && variant != null
                && !com.rdp.militarycore.integration.HbmMissileDefense.supportsVariant(variant)) {
            throw new IllegalArgumentException("Unsupported HBM_MISSILE variant " + variant + ".");
        }
        if (spawnType == EventSpawnType.WARTECH_AIR_DEFENSE_NETWORK && nodes.isEmpty()) {
            throw new IllegalArgumentException("Air-defense networks require networkNodes.");
        }
        if (militaryEscalationTrigger != null
                && spawnType != EventSpawnType.WARTECH_AIR_DEFENSE_NETWORK) {
            throw new IllegalArgumentException(
                    "militaryEscalationTrigger is only supported for WARTECH_AIR_DEFENSE_NETWORK.");
        }
        if (spawnOriginMode != ScheduledEventDefinition.SpawnOriginMode.STATIC
                && spawnType != EventSpawnType.WARTECH_AIR_DEFENSE_NETWORK) {
            throw new IllegalArgumentException(
                    "Configured RDUC defense-site origins require WARTECH_AIR_DEFENSE_NETWORK.");
        }
        if (spawnType != EventSpawnType.WARTECH_AIR_DEFENSE_NETWORK
                && (!nodes.isEmpty() || !links.isEmpty())) {
            throw new IllegalArgumentException("Network topology is only valid for air-defense networks.");
        }
        if (spawnType == EventSpawnType.WARTECH_CRUISE_MISSILE && variant == null) {
            variant = "TOMAHAWK";
        }
        if (spawnType == EventSpawnType.WARTECH_ISKANDER_MISSILE && variant == null) {
            variant = "ISKANDER";
        }
        if (spawnType == EventSpawnType.WARTECH_MLRS_DEPLOYMENT && variant == null) {
            variant = "GRAD";
        }
        if (spawnType == EventSpawnType.WARTECH_LOITERING_MUNITION && variant == null) {
            variant = "GERAN2";
        }
        if (spawnType == EventSpawnType.WARTECH_MULTI_DRONE_STRIKE && variant == null) {
            variant = "MQ9";
        }
        return new ScheduledEventDefinition(id, enabled, trigger, dimension, delay, duration,
                spawnType, origin, faction, module, variant, target, nodes, links,
                escalationTrigger, spawnOriginMode, militaryEscalationTrigger);
    }

    private static ScheduledEventDefinition.MilitaryEscalationTrigger parseMilitaryEscalationTrigger(
            JsonObject object) {
        if (!object.has("militaryEscalationTrigger")) {
            return null;
        }
        JsonObject trigger = requiredObject(object, "militaryEscalationTrigger");
        requireOnlyKeys(trigger, "level");
        return new ScheduledEventDefinition.MilitaryEscalationTrigger(
                boundedInt(trigger, "level", 1, 100));
    }

    private static ScheduledEventDefinition.EscalationTrigger parseEscalationTrigger(JsonObject object) {
        if (!object.has("escalationTrigger")) {
            return null;
        }
        JsonObject trigger = requiredObject(object, "escalationTrigger");
        ScheduledEventDefinition.EscalationTrigger.Mode mode = enumValue(
                ScheduledEventDefinition.EscalationTrigger.Mode.class,
                requiredString(trigger, "mode"), "escalationTrigger.mode");
        String sourceFaction = FactionIds.requireValid(requireResourceLocation(
                requiredString(trigger, "sourceFaction"), "escalationTrigger.sourceFaction"));
        int minimumReputation = -50;
        long maxContactAgeTicks = 6000L;
        switch (mode) {
            case HOSTILE_PLAYER_INCIDENT:
                requireOnlyKeys(trigger, "mode", "sourceFaction", "minimumReputation");
                minimumReputation = boundedInt(trigger, "minimumReputation", -100, -1);
                break;
            case HOSTILE_FACTION_RECON:
                requireOnlyKeys(trigger, "mode", "sourceFaction", "maxContactAgeTicks");
                maxContactAgeTicks = boundedLong(trigger, "maxContactAgeTicks", 1L, 72000L);
                break;
            default:
                throw new IllegalArgumentException("Unsupported escalation trigger mode.");
        }
        return new ScheduledEventDefinition.EscalationTrigger(
                mode, sourceFaction, minimumReputation, maxContactAgeTicks);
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
            requireOnlyKeys(node, "id", "role", "offset", "coverageBlocks");
            String id = requiredString(node, "id");
            if (!ids.add(id)) {
                throw new IllegalArgumentException("Duplicate network node id: " + id);
            }
            nodes.add(new FactionNetworkNode(id,
                    enumValue(FactionNetworkRole.class,
                            requiredString(node, "role"), "network node role"),
                    parseVector(requiredObject(node, "offset")),
                    node.has("coverageBlocks") ? boundedInt(node, "coverageBlocks", 1, 4096) : 0));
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

    static void requireOnlyKeys(JsonObject object, String... keys) {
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

    static JsonArray requiredArray(JsonObject object, String name) {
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

    static String requiredString(JsonObject object, String name) {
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

    static String optionalString(JsonObject object, String name) {
        return object.has(name) ? requiredString(object, name) : null;
    }

    static boolean requiredBoolean(JsonObject object, String name) {
        JsonElement element = object.get(name);
        if (element == null || !element.isJsonPrimitive()
                || !element.getAsJsonPrimitive().isBoolean()) {
            throw new IllegalArgumentException(name + " must be a boolean.");
        }
        return element.getAsBoolean();
    }

    static int requiredInt(JsonObject object, String name) {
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

    static int boundedInt(JsonObject object, String name, int min, int max) {
        int value = requiredInt(object, name);
        if (value < min || value > max) {
            throw new IllegalArgumentException(name + " must be in range " + min + ".." + max + ".");
        }
        return value;
    }

    private static long boundedLong(JsonObject object, String name, long min, long max) {
        JsonElement element = object.get(name);
        if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException(name + " must be an integer.");
        }
        long value;
        try {
            value = element.getAsBigDecimal().longValueExact();
        } catch (ArithmeticException | NumberFormatException exception) {
            throw new IllegalArgumentException(name + " must be an integer.", exception);
        }
        if (value < min || value > max) {
            throw new IllegalArgumentException(name + " must be between " + min + " and " + max + ".");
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
        private final TargetSelector.Target target;
        private int remainingTicks;

        private PendingEvent(ScheduledEventDefinition definition, int remainingTicks,
                             TargetSelector.Target target) {
            this.definition = definition;
            this.remainingTicks = remainingTicks;
            this.target = target;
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
