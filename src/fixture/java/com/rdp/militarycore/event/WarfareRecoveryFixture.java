package com.rdp.militarycore.event;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.simulation.*;
import com.rdp.militarycore.warfare.*;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import java.util.UUID;

/** Opt-in disposable physical terrain and saved-policy acceptance, not a native combat claim. */
@Mod(modid = "rdpwarfarefixture", version = "1.0", dependencies = "required-after:rdp-military-core")
public final class WarfareRecoveryFixture {
    private static final UUID SITE = new UUID(820261213L, 100), TRENCH = new UUID(820261213L, 101), PERSON = new UUID(820261213L, 102);
    private int ticks, stage;
    private boolean busy, complete;
    private Throwable failure;
    @Mod.EventHandler public void init(FMLInitializationEvent event) {
        if (Boolean.getBoolean("rdp.warfare.fixture")) MinecraftForge.EVENT_BUS.register(this);
    }
    @SubscribeEvent public void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || complete || ++ticks < 240 || busy) return;
        MinecraftServer server = net.minecraftforge.fml.common.FMLCommonHandler.instance().getMinecraftServerInstance();
        WorldServer world = server.getWorld(0); SimulationRuntime runtime = FactionCore.INSTANCE.getSimulation();
        if (runtime == null || !runtime.isLoaded() || runtime.isWritePending()) return;
        try {
            if (failure != null) throw new IllegalStateException("Async construction failed", failure);
            if (Boolean.getBoolean("rdp.warfare.reopen")) { verify(world, runtime, true); finish(server, "REOPEN_PASS"); return; }
            if (stage == 0) {
                BlockPos center = new BlockPos(world.getSpawnPoint().getX() + 32, 64, world.getSpawnPoint().getZ() + 32);
                SiteBounds bounds = new SiteBounds(0, center.add(-2, -5, -2), center.add(13, 5, 13));
                for (int x = bounds.min.getX() >> 4; x <= bounds.max.getX() >> 4; x++)
                    for (int z = bounds.min.getZ() >> 4; z <= bounds.max.getZ() >> 4; z++) world.getChunkProvider().provideChunk(x, z);
                for (BlockPos p : BlockPos.getAllInBox(center.add(-1, -3, -1), center.add(11, 0, 5))) world.setBlockState(p, Blocks.DIRT.getDefaultState(), 2);
                busy = true;
                runtime.submit(() -> runtime.data().registerSite(new SimulationData.Site(SITE, bounds, "rpuc_forward_base", "rdp:rduc", 12)))
                        .whenComplete((result, error) -> { failure = error; busy = false; stage = 1; }); return;
            }
            if (stage == 1) {
                SimulationData.Site site = runtime.data().getSite(SITE); BlockPos min = site.bounds.min.add(2, 4, 2), max = min.add(4, 1, 0);
                busy = true;
                TerrainTrenches.dig(world, runtime, TRENCH, site, min, max, 4).whenComplete((result, error) -> {
                    failure = error; busy = false; stage = 2;
                }); return;
            }
            if (stage == 2) {
                verify(world, runtime, false);
                PersonnelSavedData people = PersonnelSavedData.get(world);
                people.enroll(PERSON, "rdp:rduc", SITE, "pilot", "Fixture policy identity", world.getTotalWorldTime());
                people.assign(PERSON, TRENCH); people.release(PERSON, TRENCH, TRENCH, true, 2);
                PostureRegistry.get(world).order(SITE, PostureRegistry.Defense.YELLOW);
                require(!FactionCore.INSTANCE.warfare().weaponsFree(world, runtime.data().getSite(SITE)), "yellow weapons hold");
                require((Object)new com.rdp.militarycore.projectile.CoreGuidedProjectile(world) instanceof com.hbm.api.entity.IRadarDetectableNT, "native HBM detectability interface applied");
                world.getPerWorldStorage().saveAllData(); world.saveAllChunks(true, null);
                finish(server, "INITIAL_PASS");
            }
        } catch (Throwable error) {
            complete = true; System.out.println("[warfare-fixture] FAIL " + error); error.printStackTrace(); server.initiateShutdown();
        }
    }
    private void verify(WorldServer world, SimulationRuntime runtime, boolean reopen) {
        SimulationData.Site site = runtime.data().getSite(SITE); require(site != null && site.stock == 8, "finite stock reserved once");
        NBTTagCompound row = PostureRegistry.get(world).find(TRENCH); require(row != null && "COMMITTED".equals(row.getString("State")), "committed trench receipt");
        BlockPos min = BlockPos.fromLong(row.getLong("Min")), max = BlockPos.fromLong(row.getLong("Max"));
        require(world.isAirBlock(min) && world.isAirBlock(max) && TerrainTrenches.intact(world, row), "real excavated cells and physical cover");
        require(PostureRegistry.get(world).cover(min) != null, "validated posture zone");
        require(runtime.data().getOperation(row.getUniqueId("Operation")).phase == OperationRecord.Phase.COMPLETED, "construction operation settled");
        require(TerrainTrenches.dig(world, runtime, TRENCH, site, min, max, 4).join().startsWith("Existing trench"), "duplicate dig returns existing receipt");
        require(runtime.data().getSite(SITE).stock == 8, "duplicate dig has no stock debit");
        if (reopen) {
            require(PersonnelSavedData.get(world).find(PERSON).getInteger("Experience") == 2, "career receipt persisted");
            require(PostureRegistry.get(world).defense(SITE, true) == PostureRegistry.Defense.YELLOW, "commander posture persisted");
        } else {
            BlockPos wall = min.add(-1, 0, 0); world.setBlockState(wall, Blocks.AIR.getDefaultState(), 2);
            require(!TerrainTrenches.intact(world, row), "broken wall invalidates physical cover");
            world.setBlockState(wall, Blocks.DIRT.getDefaultState(), 2); require(TerrainTrenches.intact(world, row), "restored fixture wall validates");
            BlockPos obstacle = min.add(6, 0, 3); world.setBlockState(obstacle, Blocks.CHEST.getDefaultState(), 2);
            try {
                TerrainTrenches.dig(world, runtime, UUID.randomUUID(), site, obstacle, obstacle.add(4, 1, 0), 4);
                throw new IllegalStateException("tile entity excavation accepted");
            } catch (IllegalArgumentException expected) { require(runtime.data().getSite(SITE).stock == 8, "rejected excavation cannot debit stock"); }
            world.setBlockState(obstacle, Blocks.DIRT.getDefaultState(), 2);
        }
    }
    private void finish(MinecraftServer server, String marker) {
        complete = true; System.out.println("[warfare-fixture] " + marker + " physical excavation, stock, duplicate guard, posture, personnel, cold reopen"); server.initiateShutdown();
    }
    private static void require(boolean condition, String assertion) { if (!condition) throw new IllegalStateException(assertion); }
}
