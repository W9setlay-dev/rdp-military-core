package com.rdp.militarycore.event;

import com.rdp.militarycore.FactionEventBus;
import com.rdp.militarycore.events.CivilizationPhaseAdvanceEvent;
import com.rdp.militarycore.network.FactionNetworkLink;
import com.rdp.militarycore.network.FactionNetworkNode;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import org.junit.Test;
import org.junit.Rule;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class JsonEventSchedulerTest {
    @Rule
    public final TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void validatesLinkedTemplatesWithoutReplacingTheActiveConfigOnFailure() throws IOException {
        File directory = temporaryFolder.newFolder("linked");
        write(directory, "action.json", validEvent("hbm-action", ""));
        String prefix = "{\"schemaVersion\":3,\"id\":\"linked-trial\",\"enabled\":true,"
                + "\"faction\":\"rdp:remnant\",\"dimension\":0,\"trigger\":\"PHASE\","
                + "\"value\":\"test:phase\",\"timeoutTicks\":200,\"steps\":[";
        String first = "{\"id\":\"first\",\"action\":\"hbm-action\",\"onSuccess\":\"second\"}";
        String second = "{\"id\":\"second\",\"action\":\"hbm-action\"}";
        write(directory, "linked.json", prefix + first + "," + second + "]}");
        JsonEventScheduler scheduler = new JsonEventScheduler(directory);
        assertEquals(Arrays.asList("hbm-action", "linked-trial"), scheduler.load());

        write(directory, "linked.json", prefix + first + "," + second.replace("}",
                ",\"onUnavailable\":\"first\"}") + "]}");
        try {
            scheduler.load();
            fail("Cyclic linked templates must be rejected");
        } catch (IOException expected) {
            assertTrue(expected.getMessage(), expected.getMessage().contains("cycle"));
            assertEquals(Arrays.asList("hbm-action", "linked-trial"), scheduler.getDefinitionIds());
        }
    }

    @Test
    public void bundledDefaultsLoadAndPreserveNetworkTopology() throws IOException {
        File directory = temporaryFolder.newFolder("defaults");
        JsonEventScheduler.installDefaultFiles(directory);
        JsonEventScheduler scheduler = new JsonEventScheduler(directory);

        List<String> ids = scheduler.load();

        assertTrue(ids.contains("early-artillery"));
        assertTrue(ids.contains("early-air-defense-network"));
        assertTrue(ids.contains("hbm-generic-missile"));
        assertTrue(ids.contains("late-game-air-defense-network"));
        assertTrue(ids.contains("midgame-air-defense-network"));
        assertTrue(ids.contains("midgame-cruise-missile"));
        assertTrue(ids.contains("rdp-rduc-grad-escalation"));
        assertTrue(ids.contains("rdp-chaos-geran5-escalation"));
        assertTrue(ids.contains("rdp-rduc-iskander-counterstrike"));
        assertTrue(ids.contains("rdp-rduc-hbm-escalation"));
        assertTrue(ids.contains("rdp-rduc-local-military-aid"));
        assertTrue(ids.contains("rdp-chaos-rduc-interdiction"));
        assertTrue(ids.contains("rdp-rduc-evacuation-relocation"));
        assertTrue(ids.contains("wartech-kh555-faction-recon"));
        assertTrue(ids.contains("wartech-kh555-linked-recon"));
        assertEquals(ids, scheduler.getDefinitionIds());
        ScheduledEventDefinition network = scheduler.getDefinition("late-game-air-defense-network");
        assertEquals(3, network.getNetworkNodes().size());
        assertEquals(2, network.getNetworkLinks().size());
        assertEquals(ScheduledEventDefinition.SpawnOriginMode.NEAREST_CONFIGURED_RDUC_DEFENSE_SITE,
                network.getSpawnOriginMode());
        assertEquals("harvest:INITIAL_OCCLUSION",
                scheduler.getDefinition("early-artillery").getTriggerPhase());
        assertEquals("flood:CONVERGENCE",
                scheduler.getDefinition("midgame-cruise-missile").getTriggerPhase());
        assertEquals("flood:INUNDATION", network.getTriggerPhase());
        ScheduledEventDefinition earlyNetwork = scheduler.getDefinition("early-air-defense-network");
        assertEquals("harvest:INITIAL_OCCLUSION", earlyNetwork.getTriggerPhase());
        assertEquals(EventSpawnType.WARTECH_AIR_DEFENSE_NETWORK, earlyNetwork.getSpawnType());
        assertEquals(3, earlyNetwork.getNetworkNodes().size());
        assertEquals(2, earlyNetwork.getNetworkLinks().size());
        assertEquals(ScheduledEventDefinition.SpawnOriginMode.NEAREST_CONFIGURED_RDUC_DEFENSE_SITE,
                earlyNetwork.getSpawnOriginMode());
        ScheduledEventDefinition midgameNetwork = scheduler.getDefinition("midgame-air-defense-network");
        assertEquals("flood:CONVERGENCE", midgameNetwork.getTriggerPhase());
        assertEquals(EventSpawnType.WARTECH_AIR_DEFENSE_NETWORK, midgameNetwork.getSpawnType());
        assertEquals(3, midgameNetwork.getNetworkNodes().size());
        assertEquals(2, midgameNetwork.getNetworkLinks().size());
        assertEquals(ScheduledEventDefinition.SpawnOriginMode.NEAREST_CONFIGURED_RDUC_DEFENSE_SITE,
                midgameNetwork.getSpawnOriginMode());
        assertEquals(ScheduledEventDefinition.EscalationTrigger.Mode.HOSTILE_FACTION_RECON,
                earlyNetwork.getEscalationTrigger().getMode());
        assertEquals(ScheduledEventDefinition.EscalationTrigger.Mode.HOSTILE_FACTION_RECON,
                midgameNetwork.getEscalationTrigger().getMode());
        assertEquals("rdp:rduc", earlyNetwork.getEscalationTrigger().getSourceFaction());
        assertEquals("rdp:rduc", midgameNetwork.getEscalationTrigger().getSourceFaction());
        assertEquals(1, earlyNetwork.getMilitaryEscalationTrigger().getLevel());
        assertEquals(2, midgameNetwork.getMilitaryEscalationTrigger().getLevel());
        assertEquals(3, network.getMilitaryEscalationTrigger().getLevel());
        List<ScheduledEventDefinition> airDefenseNetworks =
                Arrays.asList(earlyNetwork, midgameNetwork, network);
        assertEquals("early-air-defense-network",
                JsonEventScheduler.selectMilitaryEscalationEvents(
                        airDefenseNetworks, "rdp:rduc", 1).get(0).getId());
        assertEquals("midgame-air-defense-network",
                JsonEventScheduler.selectMilitaryEscalationEvents(
                        airDefenseNetworks, "rdp:rduc", 2).get(0).getId());
        assertEquals("late-game-air-defense-network",
                JsonEventScheduler.selectMilitaryEscalationEvents(
                        airDefenseNetworks, "rdp:rduc", 3).get(0).getId());
        assertTrue(JsonEventScheduler.selectMilitaryEscalationEvents(
                airDefenseNetworks, "rdp:rduc", 4).isEmpty());
        assertTrue(JsonEventScheduler.selectMilitaryEscalationEvents(
                airDefenseNetworks, "rdp:chaos_insurgency", 2).isEmpty());
        ScheduledEventDefinition reconResponse = JsonEventScheduler.selectFactionReconResponse(
                airDefenseNetworks, "rdp:rduc", 0, 6000L, UUID.randomUUID());
        assertTrue(reconResponse != null
                && airDefenseNetworks.stream().anyMatch(event -> event.getId().equals(reconResponse.getId())));
        assertNull(JsonEventScheduler.selectFactionReconResponse(
                airDefenseNetworks, "rdp:rduc", 0, 6001L, UUID.randomUUID()));
        assertNull(JsonEventScheduler.selectFactionReconResponse(
                airDefenseNetworks, "rdp:rduc", 1, 0L, UUID.randomUUID()));
        assertNull(JsonEventScheduler.selectFactionReconResponse(
                airDefenseNetworks, "rdp:chaos_insurgency", 0, 0L, UUID.randomUUID()));
        ScheduledEventDefinition grad = scheduler.getDefinition("wartech-grad-strike");
        assertEquals(ScheduledEventDefinition.EscalationTrigger.Mode.HOSTILE_PLAYER_INCIDENT,
                grad.getEscalationTrigger().getMode());
        assertEquals("rdp:rduc", grad.getEscalationTrigger().getSourceFaction());
        assertEquals(-50, grad.getEscalationTrigger().getMinimumReputation());
        assertEquals(-20, scheduler.getDefinition("early-artillery")
                .getEscalationTrigger().getMinimumReputation());
        assertEquals(-80, scheduler.getDefinition("hbm-generic-missile")
                .getEscalationTrigger().getMinimumReputation());
        assertEquals(ScheduledEventDefinition.EscalationTrigger.Mode.HOSTILE_FACTION_RECON,
                network.getEscalationTrigger().getMode());
        assertEquals(ScheduledEventDefinition.EscalationTrigger.Mode.HOSTILE_FACTION_RECON,
                scheduler.getDefinition("wartech-smerch-strike").getEscalationTrigger().getMode());
        assertEquals(ScheduledEventDefinition.EscalationTrigger.Mode.HOSTILE_FACTION_RECON,
                scheduler.getDefinition("wartech-uragan-strike").getEscalationTrigger().getMode());
        assertEquals("rdp:rduc",
                scheduler.getDefinition("wartech-iskander-faction-recon").getFactionId());
        assertEquals(EventSpawnType.WARTECH_ISKANDER_MISSILE,
                scheduler.getDefinition("wartech-iskander-faction-recon").getSpawnType());
        assertEquals("ISKANDER",
                scheduler.getDefinition("wartech-iskander-faction-recon").getVariant());
        assertEquals(EventSpawnType.WARTECH_CRUISE_MISSILE,
                scheduler.getDefinition("wartech-kh555-faction-recon").getSpawnType());
        assertEquals("KH555",
                scheduler.getDefinition("wartech-kh555-faction-recon").getVariant());
        assertFalse(scheduler.getDefinition("wartech-kh555-faction-recon").isEnabled());
        assertEquals("rdp:chaos_insurgency",
                scheduler.getDefinition("wartech-chaos-geran2-recon").getFactionId());
        assertEquals("GERAN2",
                scheduler.getDefinition("wartech-chaos-geran2-recon").getVariant());
        assertEquals("GERAN5",
                scheduler.getDefinition("wartech-chaos-geran5-recon").getVariant());
        TargetSelector.WorldView emptyWorld = new TargetSelector.WorldView() {
            @Override
            public List<TargetSelector.EntityTarget> getEntities(AxisAlignedBB bounds) {
                return Collections.emptyList();
            }

            @Override
            public TargetSelector.EntityTarget getEntity(UUID entityId) {
                return null;
            }

            @Override
            public List<TargetSelector.BlockTarget> getBlocks(
                    AxisAlignedBB bounds, Set<ResourceLocation> blockTypes) {
                return Collections.emptyList();
            }
        };
        assertEquals(new Vec3d(0.0D, 64.0D, 0.0D),
                JsonEventScheduler.selectConfiguredTarget(emptyWorld,
                        scheduler.getDefinition("wartech-iskander-faction-recon")).getPosition());
        assertEquals(new Vec3d(0.0D, 64.0D, 128.0D),
                JsonEventScheduler.selectConfiguredTarget(emptyWorld,
                        scheduler.getDefinition("wartech-chaos-geran2-recon")).getPosition());
        assertEquals(new Vec3d(0.0D, 64.0D, 256.0D),
                JsonEventScheduler.selectConfiguredTarget(emptyWorld,
                        scheduler.getDefinition("wartech-chaos-geran5-recon")).getPosition());
        assertEquals("wartech-iskander-player-response",
                JsonEventScheduler.selectPlayerIncidentResponse(ids.stream()
                                .map(scheduler::getDefinition).filter(java.util.Objects::nonNull).collect(java.util.stream.Collectors.toList()),
                        "rdp:rduc", 0, -95, UUID.randomUUID()).getId());
        assertEquals("rdp-chaos-geran5-escalation",
                JsonEventScheduler.selectPlayerIncidentResponse(ids.stream()
                                .map(scheduler::getDefinition).filter(java.util.Objects::nonNull).collect(java.util.stream.Collectors.toList()),
                        "rdp:chaos_insurgency", 0, -70, UUID.randomUUID()).getId());
        assertEquals("wartech-chaos-geran5-player-response",
                JsonEventScheduler.selectPlayerIncidentResponse(ids.stream()
                                .map(scheduler::getDefinition).filter(java.util.Objects::nonNull).collect(java.util.stream.Collectors.toList()),
                        "rdp:chaos_insurgency", 0, -90, UUID.randomUUID()).getId());
    }

    @Test
    public void escalationTriggersSupportArtilleryAndConfiguredDefenseOrigins() throws IOException {
        File directory = temporaryFolder.newFolder("evidence-triggers");
        String trigger = ",\"escalationTrigger\":{\"mode\":\"HOSTILE_FACTION_RECON\","
                + "\"sourceFaction\":\"rdp:rduc\",\"maxContactAgeTicks\":6000}";
        write(directory, "artillery.json",
                validEvent("artillery", "military:escalation-only",
                        ",\"spawnType\":\"WARTECH_ARTILLERY\",\"module\":\"GREG\"" + trigger)
                        .replace("\"durationTicks\":0,", "\"durationTicks\":600,")
                        .replace("\"spawnType\":\"HBM_MISSILE\",", ""));
        write(directory, "network.json",
                validEvent("network", "military:escalation-only",
                        ",\"spawnType\":\"WARTECH_AIR_DEFENSE_NETWORK\","
                                + "\"spawnOriginMode\":\"NEAREST_CONFIGURED_RDUC_DEFENSE_SITE\","
                                + "\"networkNodes\":[{\"id\":\"command\","
                                + "\"role\":\"COMMAND_TRUCK\","
                                + "\"offset\":{\"x\":0,\"y\":0,\"z\":0}}]" + trigger)
                        .replace("\"spawnType\":\"HBM_MISSILE\",", ""));
        JsonEventScheduler scheduler = new JsonEventScheduler(directory);

        assertEquals(Arrays.asList("artillery", "network"), scheduler.load());
        assertEquals(EventSpawnType.WARTECH_ARTILLERY,
                scheduler.getDefinition("artillery").getSpawnType());
        assertEquals(6000L,
                scheduler.getDefinition("artillery").getEscalationTrigger().getMaxContactAgeTicks());
        assertEquals(ScheduledEventDefinition.SpawnOriginMode.NEAREST_CONFIGURED_RDUC_DEFENSE_SITE,
                scheduler.getDefinition("network").getSpawnOriginMode());

        write(directory, "invalid-origin.json",
                validEvent("invalid-origin", "military:escalation-only",
                        ",\"spawnOriginMode\":\"NEAREST_CONFIGURED_RDUC_DEFENSE_SITE\""));
        try {
            scheduler.load();
            fail("Configured defense-site origins must be limited to network events.");
        } catch (IOException expected) {
            assertTrue(expected.getMessage(),
                    expected.getMessage().contains("require WARTECH_AIR_DEFENSE_NETWORK"));
        }
    }

    @Test
    public void acceptsGameStageOnlyForContainedArtilleryDeployments() throws IOException {
        File directory = temporaryFolder.newFolder("contained-stage");
        String stage = ",\"containedGameStage\":\"rdp:deployment_training\"";
        write(directory, "artillery.json",
                validEvent("artillery", ",\"spawnType\":\"WARTECH_ARTILLERY\",\"module\":\"GREG\"" + stage)
                        .replace("\"durationTicks\":0,", "\"durationTicks\":600,")
                        .replace("\"spawnType\":\"HBM_MISSILE\",", ""));
        JsonEventScheduler scheduler = new JsonEventScheduler(directory);
        assertEquals(Collections.singletonList("artillery"), scheduler.load());
        assertTrue(scheduler.getScheduledEventIds().isEmpty());
        write(directory, "hbm.json", validEvent("hbm", stage));
        try {
            scheduler.readConfiguration();
            fail("Expected a GameStage on an unsupported deployment to be rejected");
        } catch (IOException expected) {
            assertTrue(expected.getMessage(), expected.getMessage().contains("Invalid containedGameStage"));
        }
    }

    @Test
    public void playerIncidentSelectsOnlyTheStrongestEligibleEscalationTier() {
        List<ScheduledEventDefinition> definitions = Arrays.asList(
                playerIncidentDefinition("early", -20, true, 0),
                playerIncidentDefinition("grad", -50, true, 0),
                playerIncidentDefinition("missile", -80, true, 0),
                playerIncidentDefinition("disabled", -100, false, 0),
                playerIncidentDefinition("other-dimension", -100, true, 1));
        UUID incident = UUID.fromString("00000000-0000-0000-0000-000000000123");

        assertEquals("early", JsonEventScheduler.selectPlayerIncidentResponse(
                definitions, "rdp:rduc", 0, -35, incident).getId());
        assertEquals("grad", JsonEventScheduler.selectPlayerIncidentResponse(
                definitions, "rdp:rduc", 0, -50, incident).getId());
        assertEquals("missile", JsonEventScheduler.selectPlayerIncidentResponse(
                definitions, "rdp:rduc", 0, -90, incident).getId());
        assertNull(JsonEventScheduler.selectPlayerIncidentResponse(
                definitions, "rdp:rduc", 0, -19, incident));
    }

    @Test
    public void civilizationPhaseTransitionsScheduleOnlyMatchingEventsOnce() throws IOException {
        File directory = temporaryFolder.newFolder("phase-events");
        write(directory, "matching.json",
                validEvent("matching", "harvest:INITIAL_OCCLUSION", ""));
        write(directory, "other.json", validEvent("other", "flood:OMEN", ""));
        write(directory, "dual-trigger.json",
                validEvent("dual-trigger", "flood:INUNDATION",
                        ",\"escalationTrigger\":{\"mode\":\"HOSTILE_FACTION_RECON\","
                                + "\"sourceFaction\":\"rdp:rduc\",\"maxContactAgeTicks\":6000}"));
        JsonEventScheduler scheduler = new JsonEventScheduler(directory);
        scheduler.load();
        FactionEventBus eventBus = new FactionEventBus();
        scheduler.start(eventBus);

        CivilizationPhaseAdvanceEvent transition = CivilizationPhaseAdvanceEvent.fromRevision(
                "harvest", "DORMANT", "INITIAL_OCCLUSION", 12L);
        eventBus.post(transition);
        eventBus.post(CivilizationPhaseAdvanceEvent.fromRevision(
                "harvest", "DORMANT", "INITIAL_OCCLUSION", 12L));
        eventBus.post(CivilizationPhaseAdvanceEvent.fromRevision(
                "flood", "CONVERGENCE", "INUNDATION", 13L));

        assertEquals(Arrays.asList("dual-trigger", "matching"), scheduler.getScheduledEventIds());
        scheduler.stop();
    }

    @Test
    public void loaderRejectsUnknownSchemaProperties() throws IOException {
        File directory = temporaryFolder.newFolder("invalid");
        write(directory, "invalid.json", validEvent("unexpected", ",\"unexpected\":true"));
        JsonEventScheduler scheduler = new JsonEventScheduler(directory);

        try {
            scheduler.load();
            fail("Unknown schema fields must fail validation.");
        } catch (IOException expected) {
            assertTrue(expected.getMessage(), expected.getMessage().contains("Unknown property"));
        }
    }

    @Test
    public void loaderRejectsDuplicateEventIdsAcrossFiles() throws IOException {
        File directory = temporaryFolder.newFolder("duplicate");
        write(directory, "one.json", validEvent("same-id", ""));
        write(directory, "two.json", validEvent("same-id", ""));
        JsonEventScheduler scheduler = new JsonEventScheduler(directory);

        try {
            scheduler.load();
            fail("Duplicate IDs must fail validation.");
        } catch (IOException expected) {
            assertTrue(expected.getMessage(), expected.getMessage().contains("Duplicate event id"));
        }
    }

    @Test
    public void activeDurationEventsRespectFactionAndWorldCaps() {
        ScheduledEventDefinition candidate =
                definition("candidate", 2, "rdp:remnant", 100);
        List<ScheduledEventDefinition> sameFactionAcrossDimensions = Arrays.asList(
                definition("one", 0, "rdp:remnant", 100),
                definition("two", 1, "rdp:remnant", 100));
        List<ScheduledEventDefinition> fullWorld = Arrays.asList(
                definition("one", 0, "rdp:one", 100),
                definition("two", 0, "rdp:two", 100),
                definition("three", 0, "rdp:three", 100),
                definition("four", 0, "rdp:four", 100),
                definition("five", 0, "rdp:five", 100));

        assertFalse(JsonEventScheduler.hasCapacityFor(
                sameFactionAcrossDimensions, candidate));
        assertFalse(JsonEventScheduler.hasCapacityFor(fullWorld,
                definition("six", 0, "rdp:six", 100)));
        assertTrue(JsonEventScheduler.hasCapacityFor(fullWorld,
                definition("other-world", 1, "rdp:six", 100)));
    }

    @Test
    public void oneShotEventsDoNotConsumeActiveDurationCapacity() {
        List<ScheduledEventDefinition> fullWorld = Arrays.asList(
                definition("one", 0, "rdp:one", 100),
                definition("two", 0, "rdp:two", 100),
                definition("three", 0, "rdp:three", 100),
                definition("four", 0, "rdp:four", 100),
                definition("five", 0, "rdp:five", 100));

        assertTrue(JsonEventScheduler.hasCapacityFor(fullWorld,
                definition("one-shot", 0, "rdp:one", 0)));
    }

    @Test
    public void hbmVariantsLoadAndRejectUnknownVariants() throws IOException {
        File directory = temporaryFolder.newFolder("hbm-strikes");
        write(directory, "nuclear.json",
                validEvent("nuclear", "phase_test",
                        ",\"variant\":\"NUCLEAR\""));
        write(directory, "mirv.json",
                validEvent("mirv", "phase_test",
                        ",\"variant\":\"MIRV\""));

        JsonEventScheduler scheduler = new JsonEventScheduler(directory);
        assertEquals(Arrays.asList("mirv", "nuclear"), scheduler.load());
        assertEquals("NUCLEAR", scheduler.getDefinition("nuclear").getVariant());
        assertEquals("MIRV", scheduler.getDefinition("mirv").getVariant());

        write(directory, "bad.json",
                validEvent("bad", "phase_test",
                        ",\"variant\":\"NOT_A_MISSILE\""));
        try {
            scheduler.load();
            fail("Expected unknown HBM variant to be rejected");
        } catch (IOException expected) {
            assertTrue(expected.getMessage(), expected.getMessage().contains("HBM_MISSILE variant"));
        }
    }

    @Test
    public void exactWorkspaceEventDirectoryLoadsWithoutEventOrTemplateErrors() throws IOException {
        String property = System.getProperty("rdp.workspaceEventDir");
        if (property == null || property.trim().isEmpty()) {
            property = "D:\\Forge Modding\\RDP-V3\\runtime\\RDP-V3-Lab\\minecraft\\config\\rdp-military-core\\events";
        }
        JsonEventScheduler scheduler = new JsonEventScheduler(new File(property));
        List<String> ids = scheduler.load();
        assertEquals(ids, scheduler.getDefinitionIds());
        assertTrue(ids.size() > 0);
    }

    @Test
    public void extendedWarTechVariantsLoadAndRejectUnknownVariants() throws IOException {
        File directory = temporaryFolder.newFolder("extended-strikes");
        write(directory, "grad.json",
                validEvent("grad", "phase_test",
                        ",\"spawnType\":\"WARTECH_MLRS_DEPLOYMENT\",\"variant\":\"GRAD\"")
                        .replace("\"spawnType\":\"HBM_MISSILE\",", ""));
        write(directory, "geran.json",
                validEvent("geran", "phase_test",
                        ",\"spawnType\":\"WARTECH_LOITERING_MUNITION\",\"variant\":\"GERAN5\"")
                        .replace("\"spawnType\":\"HBM_MISSILE\",", ""));
        write(directory, "iskander.json",
                validEvent("iskander", "phase_test",
                        ",\"spawnType\":\"WARTECH_ISKANDER_MISSILE\",\"variant\":\"ISKANDER\"")
                        .replace("\"spawnType\":\"HBM_MISSILE\",", ""));
        write(directory, "swarm.json",
                validEvent("swarm", "phase_test",
                        ",\"spawnType\":\"WARTECH_MULTI_DRONE_STRIKE\",\"variant\":\"MQ9\"")
                        .replace("\"spawnType\":\"HBM_MISSILE\",", ""));
        JsonEventScheduler scheduler = new JsonEventScheduler(directory);
        List<String> loaded = scheduler.load();
        assertTrue(loaded.containsAll(Arrays.asList("geran", "grad", "iskander", "swarm")));
        assertEquals(5, loaded.size());
        assertEquals(1, scheduler.linkedTestScenarios().values().stream().filter(s -> "COUNTERSTRIKE".equals(s.trigger)).count());
        assertEquals(EventSpawnType.WARTECH_MLRS_DEPLOYMENT,
                scheduler.getDefinition("grad").getSpawnType());
        assertEquals("GERAN5", scheduler.getDefinition("geran").getVariant());
        assertEquals(EventSpawnType.WARTECH_ISKANDER_MISSILE,
                scheduler.getDefinition("iskander").getSpawnType());
        assertEquals("ISKANDER", scheduler.getDefinition("iskander").getVariant());
        assertEquals("MQ9", scheduler.getDefinition("swarm").getVariant());

        write(directory, "bad.json",
                validEvent("bad", "phase_test",
                        ",\"spawnType\":\"WARTECH_MLRS_DEPLOYMENT\",\"variant\":\"UNKNOWN\"")
                        .replace("\"spawnType\":\"HBM_MISSILE\",", ""));
        try {
            scheduler.load();
            fail("Expected unknown MLRS variant to be rejected");
        } catch (IOException expected) {
            assertTrue(expected.getMessage(), expected.getMessage().contains("MLRS variant"));
        }

        java.nio.file.Files.delete(new File(directory, "bad.json").toPath());
        write(directory, "bad-iskander.json",
                validEvent("bad-iskander", "phase_test",
                        ",\"spawnType\":\"WARTECH_ISKANDER_MISSILE\",\"variant\":\"TOMAHAWK\"")
                        .replace("\"spawnType\":\"HBM_MISSILE\",", ""));
        try {
            scheduler.load();
            fail("Expected an unsupported Iskander variant to be rejected");
        } catch (IOException expected) {
            assertTrue(expected.getMessage(), expected.getMessage().contains("Iskander missile variant"));
        }
    }

    private static ScheduledEventDefinition definition(String id, int dimension,
                                                       String factionId, int durationTicks) {
        return new ScheduledEventDefinition(id, true, "phase_test", dimension, 0, durationTicks,
                durationTicks == 0 ? EventSpawnType.HBM_MISSILE : EventSpawnType.WARTECH_ARTILLERY,
                new Vec3d(0.0D, 64.0D, 0.0D), factionId,
                durationTicks == 0 ? null : "GREG", null,
                TargetSelector.Query.sharedCoordinates(
                        new Vec3d(0.0D, 64.0D, 0.0D)),
                Collections.<FactionNetworkNode>emptyList(),
                Collections.<FactionNetworkLink>emptyList());
    }

    private static ScheduledEventDefinition playerIncidentDefinition(String id, int threshold,
                                                                       boolean enabled, int dimension) {
        return new ScheduledEventDefinition(id, enabled, "military:escalation-only", dimension,
                0, 0, EventSpawnType.HBM_MISSILE, new Vec3d(0.0D, 64.0D, 0.0D), "rdp:rduc",
                null, null, TargetSelector.Query.sharedCoordinates(new Vec3d(0.0D, 64.0D, 0.0D)),
                Collections.<FactionNetworkNode>emptyList(),
                Collections.<FactionNetworkLink>emptyList(),
                new ScheduledEventDefinition.EscalationTrigger(
                        ScheduledEventDefinition.EscalationTrigger.Mode.HOSTILE_PLAYER_INCIDENT,
                        "rdp:rduc", threshold, 6000L));
    }

    private static String validEvent(String id, String extraProperty) {
        return validEvent(id, "phase_test", extraProperty);
    }

    private static String validEvent(String id, String triggerPhase, String extraProperty) {
        return "{"
                + "\"schemaVersion\":1,"
                + "\"id\":\"" + id + "\","
                + "\"enabled\":true,"
                + "\"triggerPhase\":\"" + triggerPhase + "\","
                + "\"dimension\":0,"
                + "\"delayTicks\":0,"
                + "\"durationTicks\":0,"
                + "\"spawnType\":\"HBM_MISSILE\","
                + "\"spawnOrigin\":{\"x\":0,\"y\":64,\"z\":0},"
                + "\"faction\":\"rdp:remnant\","
                + "\"target\":{\"mode\":\"SHARED_COORDINATES\","
                + "\"coordinates\":{\"x\":4,\"y\":64,\"z\":8}}"
                + extraProperty
                + "}";
    }

    private static void write(File directory, String name, String content) throws IOException {
        java.nio.file.Files.write(new File(directory, name).toPath(),
                content.getBytes(StandardCharsets.UTF_8));
    }
}
