package com.rdp.militarycore.integration;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hbm.saveddata.satellites.*;
import com.hbm.tileentity.machine.TileEntityMachineSatLink;
import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.ai.actor.SpawnProvenance;
import com.rdp.militarycore.simulation.*;
import com.rdp.militarycore.warfare.*;
import com.wartec.wartecmod.port.garrison.EntityGarrisonNpc;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.*;
import net.minecraft.world.*;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.items.IItemHandlerModifiable;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Native sensor/launch evidence in a disposable scene, followed by a separate JVM reopening it. */
final class NativeCounterstrikeFixture {
    private static final UUID SITE = new UUID(20261214, 1101), HOSTILE_SITE = new UUID(20261214, 1102);
    private static final String OWNER = "rdp:rduc", HOSTILE = "rdp:chaos_insurgency";
    private static final int FREQUENCY = 20261214;
    private BlockPos origin, stationPos, padPos;
    private Entity incoming;
    private UUID binding, evidence;
    private EntityGarrisonNpc crew;
    private boolean fused;
    private int stage, started;
    boolean step(SimulationRuntime runtime, WorldServer world, int tick) throws Exception {
        if (Boolean.getBoolean("rdp.airDefense.fixtureTrackingResume")) return reopen(runtime, world, tick);
        if (stage == 0) {
            if (tick < 40) return false;
            origin = new BlockPos(world.getSpawnPoint().getX() + 32, 64, world.getSpawnPoint().getZ() + 32);
            stationPos = origin.add(20, 1, 20); padPos = origin.add(40, 1, 20);
            world.getGameRules().setOrCreateGameRule("doMobSpawning", "false");
            for (int x = 0; x <= 320; x += 16) for (int z = 0; z <= 96; z += 16)
                world.getChunkProvider().provideChunk((origin.getX() + x) >> 4, (origin.getZ() + z) >> 4);
            for (BlockPos point : BlockPos.getAllInBox(origin, origin.add(64, 0, 40))) world.setBlockState(point, Blocks.STONE.getDefaultState());
            runtime.data().registerSite(new SimulationData.Site(SITE, new SiteBounds(0, origin, origin.add(96, 160, 96)), "rpuc_forward_base", OWNER, 32));
            runtime.data().registerSite(new SimulationData.Site(HOSTILE_SITE, new SiteBounds(0, origin.add(160, 0, 0), origin.add(320, 160, 96)), "rpuc_forward_base", HOSTILE, 32));
            runtime.data().setSiteDefenseArmed(SITE, OWNER, true);
            runtime.data().setRelation(OWNER, HOSTILE, com.rdp.militarycore.faction.FactionRelation.HOSTILE);
            PostureRegistry.get(world).order(SITE, PostureRegistry.Defense.BLACK);
            RcSiteConfig.Slot slot = new RcSiteConfig.Slot(new JsonParser().parse("{\"id\":\"crew\",\"type\":\"wartecmod:garrison_npc\",\"role\":\"air_defense_crew\",\"garrisonRole\":\"RIFLEMAN\",\"offset\":[8,1,8],\"facing\":\"north\"}").getAsJsonObject(), false, false);
            crew = (EntityGarrisonNpc)NativeSiteNpc.createGarrison(world, slot, origin.add(8, 1, 8), OWNER, SITE);
            crew.setPosition(origin.getX() + 8, 65, origin.getZ() + 8);
            runtime.data().enrollActor(crew.getUniqueID(), SITE, 0, "wartecmod:garrison_npc", OWNER, StationedDefenseCrew.ROLE,
                    new SpawnProvenance(UUID.randomUUID(), SITE, crew.getClass().getName(), WarTechProvider.activeHash()));
            StationedDefenseCrew.bind(crew, SITE, OWNER, StationedDefenseCrew.ROLE); check(world.spawnEntity(crew), "native crew spawned");
            Block link = (Block)Class.forName("com.hbm.blocks.ModBlocks").getField("machine_satlink").get(null);
            com.hbm.lib.ForgeDirection linkDirection = com.hbm.lib.ForgeDirection.NORTH;
            world.setBlockState(stationPos, link.getStateFromMeta(linkDirection.ordinal() + 10), 3);
            java.lang.reflect.Method fillLink = link.getClass().getDeclaredMethod("fillSpace", World.class, int.class, int.class, int.class, com.hbm.lib.ForgeDirection.class, int.class);
            fillLink.setAccessible(true);
            fillLink.invoke(link, world, stationPos.getX() - linkDirection.offsetX, stationPos.getY(), stationPos.getZ() - linkDirection.offsetZ, linkDirection, 1);
            TileEntityMachineSatLink station = (TileEntityMachineSatLink)world.getTileEntity(stationPos); station.freq = FREQUENCY; ((TileEntity)station).markDirty();
            SatelliteRadar satellite = new SatelliteRadar(); satellite.setTarget(origin.getX() + 160, origin.getZ() + 32);
            SatelliteSavedData.getData(world).sats.put(FREQUENCY, satellite); SatelliteSavedData.getData(world).markDirty();
            placePad(world);
            JsonObject action = new JsonObject(); action.addProperty("schemaVersion", 1); action.addProperty("id", "fixture-counterstrike-action");
            action.addProperty("enabled", true); action.addProperty("triggerPhase", "military:linked-only"); action.addProperty("dimension", 0);
            action.addProperty("delayTicks", 20); action.addProperty("durationTicks", 0); action.addProperty("spawnType", "HBM_MISSILE");
            action.addProperty("variant", "GENERIC"); action.addProperty("faction", OWNER); action.add("spawnOrigin", position(0, 64, 0));
            JsonObject target = new JsonObject(); target.addProperty("mode", "SHARED_COORDINATES"); target.add("coordinates", position(0, 64, 0)); action.add("target", target);
            Path definition = Paths.get("config/rdp-military-core/events/fixture-counterstrike-action.json");
            if (!Files.exists(definition)) Files.write(definition, action.toString().getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE_NEW);
            else check(new String(Files.readAllBytes(definition), StandardCharsets.UTF_8).equals(action.toString()), "existing fixture definition is identical");
            FactionCore.INSTANCE.getEventScheduler().load(); started = tick; stage = 1; return false;
        }
        crew.setPosition(origin.getX() + 8, 65, origin.getZ() + 8);
        if (tick % 100 == 0) System.out.println("[counterstrike-fixture] tick=" + tick + " stage=" + stage + " sources=" + TrackingSavedData.get(world).sources()
                + " events=" + runtime.data().getEventExecutions().size() + " crew=" + StationedDefenseCrew.authorizes(world, runtime.data().getSite(SITE), null)
                + " armed=" + FactionCore.INSTANCE.warfare().weaponsFree(world, runtime.data().getSite(SITE))
                + " pad=" + HbmMissileDefense.padReady(world.getTileEntity(padPos), "GENERIC") + " write=" + runtime.isWritePending());
        if (stage == 1) {
            TileEntityMachineSatLink station = (TileEntityMachineSatLink)world.getTileEntity(stationPos);
            if (!station.connected || runtime.activeAsset(crew) == null) return false;
            binding = HbmSatelliteTracking.enroll(world, runtime, runtime.data().getSite(SITE), stationPos, FREQUENCY);
            check("operational".equals(HbmSatelliteTracking.status(world, runtime, TrackingSavedData.get(world).satellites().get(0))), "native enrolled satellite operational");
            station.freq = FREQUENCY + 1;
            check(!"operational".equals(HbmSatelliteTracking.status(world, runtime, TrackingSavedData.get(world).satellites().get(0))), "frequency mismatch suspends coverage");
            station.freq = FREQUENCY; stage = 2;
        }
        if (stage == 2) {
            // Launch immediately before an actual scheduled native satellite survey.
            if (world.getTotalWorldTime() % 20 != 19) return false;
            incoming = (Entity)Class.forName(HbmMissileDefense.missileClassName("GENERIC"))
                    .getConstructor(World.class, float.class, float.class, float.class, int.class, int.class)
                    .newInstance(world, (float)(origin.getX() + 224), 90F, (float)(origin.getZ() + 32), origin.getX() + 48, origin.getZ() + 80);
            HbmMissileDefense.recordOrigin(incoming, HOSTILE); check(world.spawnEntity(incoming), "native hostile ballistic missile spawned");
            stage = 3; started = tick; return false;
        }
        if (stage == 3) {
            if (tick - started > 500) throw new AssertionError("No native satellite launch evidence: " + FactionCore.INSTANCE.warfare().tracking().describe(world, OWNER));
            List<ThreatBoard.Contact> contacts = FactionCore.INSTANCE.warfare().board().contacts(OWNER, 0, world.getTotalWorldTime());
            for (ThreatBoard.Contact contact : contacts) if (incoming.getUniqueID().equals(contact.target) && contact.sensors.contains(ThreatBoard.Sensor.SATELLITE)) {
                check(!contact.sensors.contains(ThreatBoard.Sensor.RADAR), "satellite-only native projectile observation");
                check(FactionCore.INSTANCE.warfare().tracking().defenseContact(world, incoming, new Vec3d(padPos), OWNER), "satellite track supports authorized defense acquisition");
                TileEntityMachineSatLink station = (TileEntityMachineSatLink)world.getTileEntity(stationPos); station.freq++;
                check(!FactionCore.INSTANCE.warfare().tracking().defenseContact(world, incoming, new Vec3d(padPos), OWNER), "lost station revokes cached satellite acquisition");
                station.freq--;
                Block radarBlock = (Block)Class.forName("com.hbm.blocks.ModBlocks").getField("machine_radar").get(null);
                BlockPos radarPosition = origin.add(20, 1, 60); world.setBlockState(radarPosition, radarBlock.getDefaultState());
                TileEntity radar = world.getTileEntity(radarPosition); check(radar != null, "native ground radar placed");
                radar.getClass().getField("scanMissiles").setBoolean(radar, true); radar.getClass().getField("power").setLong(radar, 1_000_000L);
                stage = 4; break;
            }
            return false;
        }
        for (ThreatBoard.Contact contact : FactionCore.INSTANCE.warfare().board().contacts(OWNER, 0, world.getTotalWorldTime()))
            if (incoming.getUniqueID().equals(contact.target) && contact.sensors.contains(ThreatBoard.Sensor.RADAR)
                    && contact.sensors.contains(ThreatBoard.Sensor.SATELLITE)) fused = true;
        for (NBTTagCompound row : TrackingSavedData.get(world).sources()) if (incoming.getUniqueID().equals(row.getUniqueId("Projectile"))) evidence = row.getUniqueId("Id");
        if (evidence == null) return false;
        NBTTagCompound source = TrackingSavedData.get(world).source(evidence, false);
        check(source.getBoolean("LaunchObserved") && source.getLong("ConfirmedAt") >= 0, "observed launch authorizes counterstrike source");
        for (EventExecution event : runtime.data().getEventExecutions()) if (event.source.equals(evidence) && event.phase == EventExecution.Phase.OBSERVING) {
            if (!fused) continue;
            Entity shot = world.getEntityFromUuid(event.nativeId(0)); if (shot == null || shot.isDead) continue;
            check(OWNER.equals(HbmMissileDefense.originFaction(shot)), "native counterstrike preserves firing faction for IFF");
            IItemHandlerModifiable inventory = (IItemHandlerModifiable)world.getTileEntity(padPos).getClass().getField("inventory").get(world.getTileEntity(padPos));
            check(inventory.getStackInSlot(0).isEmpty(), "native counterstrike consumes its single loaded round");
            check(runtime.data().getSite(SITE).stock == 31, "counterstrike consumes site stock exactly once");
            check(runtime.data().eventLauncherReserved(event.assignedLauncher), "counterstrike reservation retained in native flight");
            NBTTagCompound journal = RegisteredSites.Journal.get(world).operation(SITE, "tracking-fixture", true);
            journal.setUniqueId("Binding", binding); journal.setUniqueId("Evidence", evidence); journal.setUniqueId("Execution", event.id);
            journal.setUniqueId("Shot", shot.getUniqueID()); journal.setLong("Pad", padPos.toLong()); journal.setLong("Station", stationPos.toLong());
            journal.setLong("ObservedAt", source.getLong("ObservedAt"));
            journal.setBoolean("Fused", fused);
            ((net.minecraft.world.storage.WorldSavedData)RegisteredSites.Journal.get(world)).markDirty();
            world.getMinecraftServer().getCommandManager().executeCommand(world.getMinecraftServer(), "save-all flush");
            System.out.println("[counterstrike-fixture] PASS native satellite tracking, coverage loss and finite counterstrike flight"); return true;
        }
        return false;
    }
    private boolean reopen(SimulationRuntime runtime, WorldServer world, int tick) throws Exception {
        if (tick < 40) return false;
        NBTTagCompound journal = RegisteredSites.Journal.get(world).operation(SITE, "tracking-fixture", false);
        EventExecution event = runtime.data().getEventExecution(journal.getUniqueId("Execution"));
        check(event != null, "same counterstrike execution restored");
        check(journal.getBoolean("Fused"), "initial run fused actual native radar and satellite observations");
        Entity restoredShot = world.getEntityFromUuid(journal.getUniqueId("Shot"));
        if (restoredShot != null) check(restoredShot instanceof ProjectileSpawnState && ((ProjectileSpawnState)restoredShot).rdpProjectileSpawnTick() < 0,
                "restored projectile cannot masquerade as a newly observed launch");
        NBTTagCompound source = TrackingSavedData.get(world).source(journal.getUniqueId("Evidence"), false);
        check(source != null && source.getLong("ObservedAt") == journal.getLong("ObservedAt"), "source evidence survives without freshness reset");
        check(TrackingSavedData.get(world).satellites().stream().anyMatch(row -> row.getUniqueId("Id").equals(journal.getUniqueId("Binding"))), "same native satellite binding restored");
        IItemHandlerModifiable inventory = (IItemHandlerModifiable)world.getTileEntity(BlockPos.fromLong(journal.getLong("Pad"))).getClass().getField("inventory")
                .get(world.getTileEntity(BlockPos.fromLong(journal.getLong("Pad"))));
        check(inventory.getStackInSlot(0).isEmpty() && runtime.data().getSite(SITE).stock == 31, "cold reopen neither refills ammo nor repeats stock debit");
        check(runtime.data().getEventExecutions().stream().filter(row -> row.source.equals(event.source)).count() == 1, "source causes one execution across restart");
        if (event.phase != EventExecution.Phase.COMPLETED) {
            if (event.phase.terminal()) throw new AssertionError("Native impact not observed after restart: " + event.phase + " " + event.detail);
            return false;
        }
        check(event.allReceipts() && !runtime.data().eventLauncherReserved(event.assignedLauncher), "observed native impact releases original reservation");
        System.out.println("[counterstrike-fixture] PASS process-restart same evidence, native impact and no duplicate counterstrike"); return true;
    }
    private void placePad(WorldServer world) throws Exception {
        Block block = (Block)Class.forName("com.hbm.blocks.ModBlocks").getField("launch_pad").get(null);
        com.hbm.lib.ForgeDirection direction = com.hbm.lib.ForgeDirection.NORTH;
        world.setBlockState(padPos, block.getStateFromMeta(direction.ordinal() + 10), 3);
        block.getClass().getMethod("fillSpace", World.class, int.class, int.class, int.class, com.hbm.lib.ForgeDirection.class, int.class)
                .invoke(block, world, padPos.getX() - direction.offsetX, padPos.getY(), padPos.getZ() - direction.offsetZ, direction, 1);
        TileEntity pad = world.getTileEntity(padPos); check(pad != null, "native HBM launch pad placed");
        pad.getClass().getMethod("setPower", long.class).invoke(pad, pad.getClass().getMethod("getMaxPower").invoke(pad));
        ((IItemHandlerModifiable)pad.getClass().getField("inventory").get(pad)).setStackInSlot(0,
                new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation("hbm:missile_generic"))));
        Object missile = ForgeRegistries.ITEMS.getValue(new ResourceLocation("hbm:missile_generic"));
        pad.getClass().getMethod("setFuel", Class.forName("com.hbm.items.weapon.ItemMissileStandard")).invoke(pad, missile);
        int fuel = missile.getClass().getField("fuelCap").getInt(missile);
        for (Object tank : (Object[])pad.getClass().getField("tanks").get(pad)) ((com.hbm.inventory.fluid.tank.FluidTankNTM)tank).setFill(fuel);
    }
    private static JsonObject position(int x, int y, int z) { JsonObject p = new JsonObject(); p.addProperty("x", x); p.addProperty("y", y); p.addProperty("z", z); return p; }
    private static void check(boolean value, String detail) { if (!value) throw new AssertionError(detail); }
}
