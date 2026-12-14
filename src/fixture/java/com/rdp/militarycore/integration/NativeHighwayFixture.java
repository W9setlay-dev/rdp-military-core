package com.rdp.militarycore.integration;

import com.rdp.militarycore.simulation.*;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import java.lang.reflect.*;
import java.util.*;

/** Disposable setup generates native terrain around a planned road; production routing never generates chunks. */
final class NativeHighwayFixture {
    private NativeHighwayFixture() {}
    static BlockPos find(SimulationRuntime runtime, WorldServer world) throws Exception {
        Object generator = world.getChunkProvider().chunkGenerator;
        check(generator.getClass().getName().equals("mcjty.lostcities.dimensions.world.LostCityChunkGenerator"), "actual Lost Cities chunk generator active");
        Object planning = generator.getClass().getMethod("planning").invoke(generator), planner = planning.getClass().getField("highways").get(planning);
        Method highway = planner.getClass().getMethod("getHighwayInfo", int.class, int.class), chunkInfo = generator.getClass().getMethod("getChunkInfo", int.class, int.class);
        Method xLevel = Class.forName("mcjty.lostcities.worldgen.highway.HighwayInfo").getMethod("xLevel");
        Field ground = Class.forName("mcjty.lostcities.dimensions.world.lost.BuildingInfo").getField("groundLevel");
        prepare(world, planner);
        List<Chunk> chunks = new ArrayList<>(world.getChunkProvider().getLoadedChunks());
        chunks.removeIf(c -> Math.abs(c.x - (world.getSpawnPoint().getX() >> 4)) > 10 || Math.abs(c.z - (world.getSpawnPoint().getZ() >> 4)) > 10);
        chunks.sort(Comparator.comparingInt((Chunk c) -> c.x).thenComparingInt(c -> c.z));
        int queries = 0, roads = 0, spans = 0, clear = 0;
        for (Chunk start : chunks) {
            if (++queries > 625) break;
            int level = (Integer)xLevel.invoke(highway.invoke(planner, start.x, start.z)); if (level < 0) continue;
            roads++;
            int floor = ground.getInt(chunkInfo.invoke(generator, start.x, start.z)) + level * 6;
            if (floor < 1 || floor > 230) continue;
            boolean connected = true;
            for (int dx = 1; dx <= 6; dx++) {
                if (world.getChunkProvider().getLoadedChunk(start.x + dx, start.z) == null
                        || (Integer)xLevel.invoke(highway.invoke(planner, start.x + dx, start.z)) != level
                        || ground.getInt(chunkInfo.invoke(generator, start.x + dx, start.z)) + level * 6 != floor) { connected = false; break; }
            }
            if (!connected) continue;
            spans++;
            BlockPos base = new BlockPos(start.x * 16 + 4, floor, start.z * 16 + 8 - 20);
            SiteBounds source = new SiteBounds(0, base.add(-4,0,0), base.add(40,20,40)), destination = new SiteBounds(0, base.add(41,0,0), base.add(96,20,40));
            if (runtime.data().getSites().stream().anyMatch(site -> site.bounds.overlaps(source) || site.bounds.overlaps(destination))) continue;
            for (int x = -3; x <= 106 && connected; x++) for (int z = 18; z <= 22; z++) {
                BlockPos feet = base.add(x,1,z);
                if (!world.isBlockLoaded(feet, false) || !world.getBlockState(feet.down()).isSideSolid(world, feet.down(), EnumFacing.UP)
                        || !world.isAirBlock(feet) || !world.isAirBlock(feet.up()) || !world.isAirBlock(feet.up(2))) {
                    if (spans <= 3) System.out.println("[highway-fixture] blocked candidate=" + base + " feet=" + feet + " floor=" + world.getBlockState(feet.down()) + " clearance=" + world.getBlockState(feet));
                    connected = false; break;
                }
            }
            if (!connected) continue;
            clear++;
            LostCitiesHighways.Result route = LostCitiesHighways.route(world, base.add(36,1,20), base.add(88,1,20));
            System.out.println("[highway-fixture] clear candidate=" + base + " route=" + route.state + " points=" + route.waypoints.size());
            if (route.state != LostCitiesHighways.State.READY || route.waypoints.size() < 3) continue;
            int loaded = world.getChunkProvider().getLoadedChunkCount();
            BlockPos deck = route.waypoints.get(route.waypoints.size() / 2).down(); IBlockState original = world.getBlockState(deck);
            world.setBlockState(deck, Blocks.AIR.getDefaultState());
            try { check(LostCitiesHighways.route(world, base.add(36,1,20), base.add(88,1,20)).state == LostCitiesHighways.State.NO_LOADED_ROUTE, "missing physical deck rejects planned highway"); }
            finally { world.setBlockState(deck, original); }
            check(world.getChunkProvider().getLoadedChunkCount() == loaded, "highway adapter does not load or generate chunks");
            check(LostCitiesHighways.route(world, base.add(36,1,20), base.add(88,1,20)).state == LostCitiesHighways.State.READY, "restored native road validates without paving");
            System.out.println("[highway-fixture] PASS native generated highway metadata, physical deck and no chunk generation base=" + base);
            return base;
        }
        throw new AssertionError("No intact seven-chunk generated east-west highway among " + queries + " loaded candidates; roads=" + roads + " spans=" + spans + " clear=" + clear);
    }
    private static void prepare(WorldServer world, Object planner) throws Exception {
        // Fixture setup only: sparse intercity roads need not cross the vanilla spawn region.
        // Use public native metadata, then let the provider build its own unmodified road.
        Class<?> hubType = Class.forName("mcjty.lostcities.worldgen.highway.HighwayHub");
        Method key = hubType.getMethod("key");
        Method routes = planner.getClass().getMethod("getOwnedRoutes", Class.forName("mcjty.lostcities.worldgen.highway.HubKey"));
        List<?> hubs = (List<?>)planner.getClass().getMethod("getNearbyHubs", int.class, int.class)
                .invoke(planner, world.getSpawnPoint().getX() >> 4, world.getSpawnPoint().getZ() >> 4);
        int examined = 0;
        for (Object hub : hubs) for (Object route : (List<?>)routes.invoke(planner, key.invoke(hub))) {
            if (++examined > 64) throw new AssertionError("Native road setup exceeded bounded route search");
            for (Object segment : (List<?>)route.getClass().getMethod("segments").invoke(route)) {
                Class<?> type = segment.getClass();
                int x1 = (Integer)type.getMethod("startX").invoke(segment), x2 = (Integer)type.getMethod("endX").invoke(segment);
                int z1 = (Integer)type.getMethod("startZ").invoke(segment), z2 = (Integer)type.getMethod("endZ").invoke(segment);
                if (z1 != z2 || Math.abs((long)x2 - x1) < 10) continue;
                int x = Math.min(x1, x2) + 2;
                for (int dx = -1; dx <= 8; dx++) for (int dz = -2; dz <= 2; dz++) world.getChunkProvider().provideChunk(x + dx, z1 + dz);
                world.setSpawnPoint(new BlockPos((x + 3) * 16 + 8, 80, z1 * 16 + 8));
                System.out.println("[highway-fixture] SETUP native generated corridor chunk=" + x + "," + z1 + " metadataRoutes=" + examined);
                return;
            }
        }
        throw new AssertionError("No native horizontal road segment near spawn hubs; examined=" + examined);
    }
    static void verifyReopen(WorldServer world, BlockPos base) {
        check(LostCitiesHighways.route(world, base.add(36,1,20), base.add(88,1,20)).state == LostCitiesHighways.State.READY, "same generated highway remains navigable after restart");
    }
    private static void check(boolean test, String detail) { if (!test) throw new AssertionError(detail); System.out.println("[highway-fixture] PASS " + detail); }
}
