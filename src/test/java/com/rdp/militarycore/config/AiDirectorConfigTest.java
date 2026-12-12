package com.rdp.militarycore.config;

import com.rdp.militarycore.ai.config.AiDirectorConfig;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.*;

public class AiDirectorConfigTest {
    @Rule public TemporaryFolder directory = new TemporaryFolder();

    @Test
    public void authoredShiftsWrapAndDefaultRolesHaveDifferentHours() throws IOException {
        AiDirectorConfig config = AiDirectorConfig.load(directory.getRoot().toPath());
        assertTrue(config.roles.get("guard").onDuty(19_000));
        assertFalse(config.roles.get("medic").onDuty(19_000));
        assertTrue(config.roles.get("medic").onDuty(27_000));
        assertFalse(config.roles.get("guard").onDuty(27_000));
        assertEquals(1_500, config.budgetMicros);
        assertEquals(8, config.evaluationsPerTick);
        assertEquals(200, config.pathTimeoutTicks);
        assertNotNull(config.roles.get("trooper"));
        assertNotNull(config.roles.get("missile_launcher_crew"));
        assertNotNull(config.roles.get("missile_launch_control"));
        assertNotNull(config.roles.get("frontline_rifleman"));
    }

    @Test
    public void rejectsDuplicateJsonAndLeavesPriorSnapshotUsable() throws IOException {
        Path root = directory.getRoot().toPath();
        AiDirectorConfig valid = AiDirectorConfig.load(root);
        Files.write(root.resolve("director.json"),
                "{\"schemaVersion\":1,\"schemaVersion\":2}".getBytes(StandardCharsets.UTF_8));
        try {
            AiDirectorConfig.load(root);
            fail("Duplicate keys must be rejected");
        } catch (IOException failure) {
            assertTrue(failure.getMessage().contains("Duplicate JSON key"));
        }
        assertTrue(valid.roles.get("guard").onDuty(19_000));
    }
}
