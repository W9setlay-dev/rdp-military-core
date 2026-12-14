package com.rdp.militarycore.integration;

import com.google.gson.JsonObject;
import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.event.*;
import com.rdp.militarycore.events.PhaseAdvanceEvent;
import com.rdp.militarycore.simulation.SimulationRuntime;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.UUID;

/** Native zero-duration missile dispatch is saved in flight, then observed after a separate JVM opens it. */
final class NativeScheduledStrikeFixture {
    private static final String DEFINITION = "fixture-scheduled-native-strike";
    private static final UUID SOURCE = new UUID(20261214L, 901), JOURNAL = new UUID(20261214L, 902);
    private static final UUID ID = ScheduledEventSavedData.identity(DEFINITION, SOURCE);
    private int stage;
    boolean step(SimulationRuntime runtime, WorldServer world, int tick) throws Exception {
        if (tick < 40) return false;
        ScheduledEventSavedData data = ScheduledEventSavedData.get(world);
        JsonEventScheduler scheduler = FactionCore.INSTANCE.getEventScheduler();
        if (Boolean.getBoolean("rdp.airDefense.fixtureStrikeResume")) {
            NBTTagCompound row = data.find(ID);
            check(row != null && row.getTagList("NativeBodies", 10).tagCount() == 1, "same durable native body after cold reopen");
            UUID body = RegisteredSites.Journal.get(world).operation(JOURNAL, "strike-fixture", false).getUniqueId("Body");
            check(body.equals(row.getTagList("NativeBodies", 10).getCompoundTagAt(0).getUniqueId("Id")), "projectile UUID never replaced");
            if ("RECONCILE_NEEDED".equals(row.getString("State"))) throw new AssertionError("Native missile outcome unresolved");
            if (!"COMPLETED".equals(row.getString("State"))) return false;
            check(ScheduledEventSavedData.nativeFlightComplete(row), "completion requires observed native impact");
            FactionCore.INSTANCE.getEventBus().post(new PhaseAdvanceEvent(SOURCE, "before", DEFINITION));
            check(!scheduler.getScheduledEventIds().contains(DEFINITION), "terminal native operation cannot replay");
            System.out.println("[scheduled-strike-fixture] PASS process-restart same missile, observed impact and no replay");
            return true;
        }
        if (stage == 0) {
            BlockPos base = world.getSpawnPoint().add(16, 0, 16);
            int x = base.getX(), z = base.getZ();
            for (int dx = -16; dx <= 128; dx += 16) for (int dz = -16; dz <= 16; dz += 16)
                world.getChunkProvider().provideChunk((x + dx) >> 4, (z + dz) >> 4);
            for (BlockPos p : BlockPos.getAllInBox(new BlockPos(x - 8, 64, z - 8), new BlockPos(x + 112, 64, z + 8))) world.setBlockState(p, Blocks.STONE.getDefaultState());
            JsonObject root = new JsonObject(); root.addProperty("schemaVersion", 1); root.addProperty("id", DEFINITION);
            root.addProperty("enabled", true); root.addProperty("triggerPhase", DEFINITION); root.addProperty("dimension", 0);
            root.addProperty("delayTicks", 0); root.addProperty("durationTicks", 0); root.addProperty("spawnType", "WARTECH_CRUISE_MISSILE");
            root.addProperty("variant", "TOMAHAWK"); root.addProperty("faction", "rdp:rduc"); root.add("spawnOrigin", position(x, 72, z));
            JsonObject target = new JsonObject(); target.addProperty("mode", "SHARED_COORDINATES"); target.add("coordinates", position(x + 96, 64, z)); root.add("target", target);
            Path file = Paths.get("config/rdp-military-core/events", DEFINITION + ".json");
            Files.write(file, root.toString().getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE_NEW);
            scheduler.load(); FactionCore.INSTANCE.getEventBus().post(new PhaseAdvanceEvent(SOURCE, "before", DEFINITION)); stage = 1;
            return false;
        }
        NBTTagCompound row = data.find(ID);
        if (row == null || !"ACTIVE".equals(row.getString("State"))) return false;
        check(!ScheduledEventSavedData.nativeFlightComplete(row), "zero-duration dispatch retains unresolved reservation");
        check(data.reservations().stream().anyMatch(r -> SOURCE.equals(r.getUniqueId("Operation"))), "native flight consumes shared reservation");
        UUID body = row.getTagList("NativeBodies", 10).getCompoundTagAt(0).getUniqueId("Id");
        Entity missile = world.getEntityFromUuid(body);
        check(missile != null && !missile.isDead, "original native missile exists before interrupted save");
        NBTTagCompound journal = RegisteredSites.Journal.get(world).operation(JOURNAL, "strike-fixture", true); journal.setUniqueId("Body", body);
        ((net.minecraft.world.storage.WorldSavedData)RegisteredSites.Journal.get(world)).markDirty();
        world.getMinecraftServer().getCommandManager().executeCommand(world.getMinecraftServer(), "save-all flush");
        System.out.println("[scheduled-strike-fixture] PASS zero-duration native missile retains reservation in flight"); return true;
    }
    private static JsonObject position(int x, int y, int z) { JsonObject p = new JsonObject(); p.addProperty("x", x); p.addProperty("y", y); p.addProperty("z", z); return p; }
    private static void check(boolean value, String detail) { if (!value) throw new AssertionError(detail); }
}
