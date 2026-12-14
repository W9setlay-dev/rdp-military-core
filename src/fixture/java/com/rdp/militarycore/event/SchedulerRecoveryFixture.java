package com.rdp.militarycore.event;

import com.rdp.militarycore.FactionEventBus;
import com.rdp.militarycore.events.PhaseAdvanceEvent;
import com.rdp.militarycore.world.EscalationTracker;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.UUID;

/** Opt-in disposable storage/recovery verification. Never asserts native combat outcomes. */
@Mod(modid = "rdpschedulerfixture", version = "1.0", dependencies = "required-after:rdp-military-core")
public final class SchedulerRecoveryFixture {
    private int ticks;
    private boolean complete;
    private static UUID operation(int index) { return new UUID(820261213L, index); }

    @Mod.EventHandler public void init(FMLInitializationEvent event) {
        if (Boolean.getBoolean("rdp.scheduler.fixture")) MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent public void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || complete || ++ticks < 240) return;
        MinecraftServer server = net.minecraftforge.fml.common.FMLCommonHandler.instance().getMinecraftServerInstance();
        WorldServer world = server.getWorld(0);
        try {
            File directory = new File(world.getSaveHandler().getWorldDirectory(), "scheduler-fixture");
            Files.createDirectories(directory.toPath());
            String json = "{\"schemaVersion\":1,\"id\":\"recovery-fixture\",\"enabled\":true,"
                    + "\"triggerPhase\":\"fixture_phase\",\"dimension\":0,\"delayTicks\":60000,"
                    + "\"durationTicks\":200,\"spawnType\":\"WARTECH_ARTILLERY\",\"module\":\"GREG\","
                    + "\"spawnOrigin\":{\"x\":0,\"y\":64,\"z\":0},\"faction\":\"rdp:remnant\","
                    + "\"target\":{\"mode\":\"SHARED_COORDINATES\",\"coordinates\":{\"x\":0,\"y\":64,\"z\":0}}}";
            Files.write(new File(directory, "event.json").toPath(), json.getBytes(StandardCharsets.UTF_8));
            String unloadedJson = json.replace("recovery-fixture", "unloaded-fixture").replace("\"dimension\":0", "\"dimension\":99");
            Files.write(new File(directory, "unloaded.json").toPath(), unloadedJson.getBytes(StandardCharsets.UTF_8));
            String revision = EventTemplate.fingerprint(json);
            final String storageName = "rdp_scheduler_recovery_fixture";
            ScheduledEventSavedData data = (ScheduledEventSavedData) world.getPerWorldStorage()
                    .getOrLoadData(ScheduledEventSavedData.class, storageName);
            if (data == null) {
                data = new ScheduledEventSavedData(storageName);
                world.getPerWorldStorage().setData(storageName, data);
            }
            boolean reopen = Boolean.getBoolean("rdp.scheduler.reopen");
            if (!reopen) {
                for (int index = 1; index <= 5; index++) {
                    NBTTagCompound row = new NBTTagCompound();
                    row.setString("Definition", "recovery-fixture");
                    row.setUniqueId("Operation", operation(index));
                    row.setInteger("Dimension", 0);
                    row.setInteger("Remaining", index == 4 ? 200 : 60000);
                    row.setString("Revision", index == 5 ? "changed" : revision);
                    row.setString("State", index == 3 ? "DISPATCHING" : index == 4 ? "ACTIVE" : "PENDING");
                    NBTTagCompound target = new NBTTagCompound();
                    target.setDouble("X", 0); target.setDouble("Y", 64); target.setDouble("Z", 0);
                    row.setTag("Target", target);
                    data.record(row);
                }
                EscalationTracker legacy = new EscalationTracker("legacy");
                legacy.recordAssetOperation("rdp:remnant");
                require(EscalationTracker.get(world).importLegacy(77, legacy), "initial legacy import");
            }
            final ScheduledEventSavedData fixtureData = data;
            JsonEventScheduler scheduler = new JsonEventScheduler(directory, ignored -> fixtureData);
            scheduler.load();
            FactionEventBus bus = new FactionEventBus();
            scheduler.start(bus);
            require(scheduler.savedOperations(world, null).size() == 5, "five stable receipts");
            require(scheduler.getActiveEventIds().size() == 1, "active timer restored without respawning");
            require("RECONCILE_NEEDED".equals(data.find(id(3)).getString("State")), "interrupted dispatch held");
            require("RECONCILE_NEEDED".equals(data.find(id(5)).getString("State")), "changed revision held");
            require(scheduler.cancelSavedOperation(world, id(2)).startsWith("ABORTED"), "pending cancellation");
            require(scheduler.cancelSavedOperation(world, id(2)).startsWith("ABORTED"), "idempotent cancellation");
            bus.post(new PhaseAdvanceEvent(operation(2), "before", "fixture_phase"));
            require(java.util.Collections.frequency(scheduler.getScheduledEventIds(), "recovery-fixture") == 1,
                    "cancelled receipt blocks replay");
            require(data.records(99).size() == 1, "unloaded dimension pending receipt persists without loading dimension");
            require("PENDING".equals(data.records(99).get(0).getString("State")), "unloaded dimension delay preserved");
            require(data.find(id(1)).getInteger("Remaining") == 60000, "pending delay survives cold reopen");
            require(EscalationTracker.get(world).getAssetOperationCount("rdp:remnant") == 1, "legacy counter preserved");
            require(!EscalationTracker.get(world).importLegacy(77, new EscalationTracker("legacy")), "legacy import deduplicated");
            // Reload must preserve queued definition identity and the last good configuration.
            Files.write(new File(directory, "event.json").toPath(), json.replace("60000", "59999").getBytes(StandardCharsets.UTF_8));
            try { scheduler.load(); throw new IllegalStateException("changed queued definition accepted"); }
            catch (IllegalArgumentException expected) { /* Required negative control. */ }
            scheduler.stop();
            world.getPerWorldStorage().saveAllData();
            complete = true;
            System.out.println("[scheduler-fixture] " + (reopen ? "REOPEN_PASS" : "INITIAL_PASS")
                    + " pending, active, cancel, duplicate guard, revision guard, dispatch boundary, migration");
            server.initiateShutdown();
        } catch (Throwable failure) {
            complete = true;
            System.out.println("[scheduler-fixture] FAIL " + failure);
            failure.printStackTrace();
            server.initiateShutdown();
        }
    }

    private static UUID id(int index) { return ScheduledEventSavedData.identity("recovery-fixture", operation(index)); }
    private static void require(boolean value, String assertion) {
        if (!value) throw new IllegalStateException(assertion);
    }
}
