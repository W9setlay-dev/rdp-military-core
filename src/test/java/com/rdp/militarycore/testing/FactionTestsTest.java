package com.rdp.militarycore.testing;

import com.rdp.militarycore.simulation.EventExecution;
import com.rdp.militarycore.event.JsonEventScheduler;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.math.BlockPos;
import org.junit.Test;
import org.junit.Rule;
import org.junit.rules.TemporaryFolder;

import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertEquals;

public class FactionTestsTest {
    @Rule public TemporaryFolder temporary = new TemporaryFolder();

    @Test
    public void strikePresetsLoadWithNativeImpactOutcomes() throws Exception {
        Path events = temporary.newFolder("events").toPath();
        Path source = Paths.get("config", "rdp-military-core");
        String[][] definitions = {
                {"wartech-grad-strike", "test-wartech-grad-recon"},
                {"wartech-smerch-strike", "test-wartech-smerch-recon"},
                {"wartech-uragan-strike", "test-wartech-uragan-recon"},
                {"hbm-generic-missile", "test-hbm-generic-recon"}
        };
        for (String[] definition : definitions) {
            Files.copy(source.resolve("events").resolve(definition[0] + ".json"), events.resolve(definition[0] + ".json"));
            Files.copy(source.resolve("examples/faction-tests").resolve(definition[1] + ".json"),
                    events.resolve(definition[1] + ".json"));
        }
        JsonEventScheduler scheduler = new JsonEventScheduler(events.toFile());
        scheduler.load();
        for (String[] definition : definitions) {
            assertEquals("IMPACT", scheduler.linkedTestScenarios().get(definition[1]).steps.get(0).expected);
        }
    }
    @Test(expected = CommandException.class)
    public void rejectsOperatorLevelThree() throws CommandException {
        FactionTests.requirePermission(sender(3));
    }

    @Test
    public void acceptsOperatorLevelFour() throws CommandException {
        FactionTests.requirePermission(sender(4));
    }

    @Test
    public void queuedAndFailedOutcomesCannotPass() {
        String scenario = "test-flight";
        String revision = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
        EventExecution queued = new EventExecution(UUID.randomUUID(), scenario, revision, "rdp:rduc",
                0, BlockPos.ORIGIN, null, 0, 0, 100, 5, "observe");
        assertFalse(FactionTests.verifiedOutcome(queued, scenario, false));
        assertFalse(FactionTests.verifiedOutcome(
                queued.close(EventExecution.Phase.FAILED, "native_launcher_declined", 20),
                scenario, false));
    }

    private static ICommandSender sender(int level) {
        return (ICommandSender) Proxy.newProxyInstance(ICommandSender.class.getClassLoader(),
                new Class<?>[]{ICommandSender.class}, (object, method, args) -> {
                    if ("canUseCommand".equals(method.getName())) return (int) args[0] <= level;
                    throw new UnsupportedOperationException(method.getName());
                });
    }
}
