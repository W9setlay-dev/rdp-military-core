package com.rdp.militarycore.config;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;

import static org.junit.Assert.*;

public class V2ConfigLoaderTest {
    @Rule public TemporaryFolder profile = new TemporaryFolder();

    @Test
    public void bundledSnapshotIsCompleteAndDeterministic() throws IOException {
        V2ConfigLoader loader = new V2ConfigLoader(profile.getRoot().toPath());
        ConfigSnapshot snapshot = loader.reload();
        assertEquals(4, snapshot.factions.size());
        assertEquals("rpuc", snapshot.normalizeFactionId("rduc"));
        assertEquals("rdp:remnant", snapshot.normalizeFactionId("rdp:remnant"));
        assertEquals(10, snapshot.maxActiveOperationsGlobal);
        assertEquals(snapshot.revision, loader.validate().revision);
    }

    @Test
    public void failedReloadRetainsPriorSnapshot() throws IOException {
        Path root = profile.getRoot().toPath();
        V2ConfigLoader loader = new V2ConfigLoader(root);
        ConfigSnapshot original = loader.reload();
        String core = bundledSource("core.json");
        Files.write(root.resolve("core.json"), core.replace("\"maxActiveOperationsGlobal\": 10",
                "\"maxActiveOperationsGlobal\": 3").getBytes(StandardCharsets.UTF_8));
        assertRejected(loader, original, "maxActiveOperationsGlobal");
        Files.write(root.resolve("core.json"), core.replace("\"maxActiveOperationsGlobal\": 10",
                "\"maxActiveOperationsGlobal\": 11").getBytes(StandardCharsets.UTF_8));
        ConfigSnapshot replacement = loader.reload();
        assertNotEquals(original.revision, replacement.revision);
        assertEquals(11, replacement.maxActiveOperationsGlobal);
    }

    @Test
    public void rejectsUnknownNestedKeysAndUnverifiedNativeVehicleBindings() throws IOException {
        Path root = profile.getRoot().toPath();
        V2ConfigLoader loader = new V2ConfigLoader(root);
        ConfigSnapshot original = loader.reload();
        Files.write(root.resolve("vehicles.json"), bundledSource("vehicles.json")
                .replace("\"enabled\": false", "\"enabled\": true").getBytes(StandardCharsets.UTF_8));
        assertRejected(loader, original, "No verified vehicle");
        Files.write(root.resolve("vehicles.json"), bundledSource("vehicles.json")
                .replace("\"maxPerSite\": 2", "\"maxPerSite\": 2, \"unknown\":2")
                .getBytes(StandardCharsets.UTF_8));
        assertRejected(loader, original, "unknown");
    }

    @Test
    public void facilityAndMissionSnapshotsPreserveResolvedInputsAcrossReload() throws IOException {
        Path root = profile.getRoot().toPath();
        V2ConfigLoader loader = new V2ConfigLoader(root);
        ConfigSnapshot original = loader.reload();
        ConfigSnapshot.Facility facility = original.facilities.get("rpuc_forward_base");
        assertEquals("rpuc", facility.owner);
        assertEquals("base", facility.category);
        assertEquals(Arrays.asList("rest", "repair", "mission_board"), facility.services);
        assertEquals(4, facility.assetSlots);

        ConfigSnapshot.Mission repair = original.missions.get("rpuc_facility_repair");
        assertEquals(Arrays.asList("accept_contract", "visit_facility", "complete_repair_checks", "report_result"),
                repair.objectives);
        assertEquals(15, repair.minimumReputation);
        assertEquals(8, repair.reputationReward);
        assertEquals(24_000, repair.cooldownTicks);
        Files.write(root.resolve("missions.json"), bundledSource("missions.json")
                .replace("\"reputation\": 8", "\"reputation\": 9").getBytes(StandardCharsets.UTF_8));
        ConfigSnapshot replacement = loader.reload();
        assertNotEquals(original.revision, replacement.revision);
        assertEquals(9, replacement.missions.get("rpuc_facility_repair").reputationReward);
        assertEquals(8, repair.reputationReward);
    }

    @Test
    public void rejectsUnresolvedFacilityResourcesAndInvalidMissionRewards() throws IOException {
        Path root = profile.getRoot().toPath();
        V2ConfigLoader loader = new V2ConfigLoader(root);
        ConfigSnapshot original = loader.reload();
        Path facilities = root.resolve("facilities.json");
        Files.write(facilities, bundledSource("facilities.json")
                .replace("\"energy\"", "\"unknown_resource\"").getBytes(StandardCharsets.UTF_8));
        assertRejected(loader, original, "Unknown required resource");
        Files.delete(facilities);
        Files.write(root.resolve("missions.json"), bundledSource("missions.json")
                .replace("\"resourceCredits\": 12", "\"resourceCredits\": -1").getBytes(StandardCharsets.UTF_8));
        assertRejected(loader, original, "resourceCredits");
    }

    private static void assertRejected(V2ConfigLoader loader, ConfigSnapshot original, String diagnostic)
            throws IOException {
        try {
            loader.reload();
            fail("Expected snapshot to be rejected");
        } catch (IOException error) {
            assertTrue(error.getMessage(), error.getMessage().contains(diagnostic));
            assertSame(original, loader.current());
        }
    }

    private static String bundledSource(String name) throws IOException {
        return new String(Files.readAllBytes(Paths.get("docs", "rdp-military-core-v2", "config",
                "rdp-military-core", name)), StandardCharsets.UTF_8);
    }
}
