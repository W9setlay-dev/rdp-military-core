package com.rdp.militarycore.integration;

import com.rdp.militarycore.ai.adapters.ProviderArchive;
import com.rdp.militarycore.warfare.HighwayRoute;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.Loader;
import java.lang.reflect.*;
import java.util.*;

/** Optional metadata adapter; never generates a chunk or treats planned asphalt as physical proof. */
public final class LostCitiesHighways {
    private static final String VERIFIED = "12be287e6358d6c58e4bcdd0ba2998b861501beb71d817b23c95e1ac5bb9bbb9";
    public enum State { READY, ABSENT, UNVERIFIED, WRONG_GENERATOR, NO_LOADED_ROUTE, API_UNAVAILABLE }
    public static final class Result {
        public final State state; public final List<BlockPos> waypoints;
        Result(State state, List<BlockPos> waypoints) { this.state = state; this.waypoints = Collections.unmodifiableList(new ArrayList<>(waypoints)); }
    }
    private static boolean failed;
    private LostCitiesHighways() {}
    public static Result route(WorldServer world, BlockPos from, BlockPos to) {
        if (!world.getMinecraftServer().isCallingFromMinecraftThread()) throw new IllegalStateException("Highway planning requires server thread");
        if (!Loader.isModLoaded("lostcities")) return result(State.ABSENT);
        if (failed) return result(State.API_UNAVAILABLE);
        if (!ProviderArchive.matches(ProviderArchive.sourceOf("lostcities"), VERIFIED)) return result(State.UNVERIFIED);
        Object generator = world.getChunkProvider().chunkGenerator;
        if (!generator.getClass().getName().equals("mcjty.lostcities.dimensions.world.LostCityChunkGenerator")) return result(State.WRONG_GENERATOR);
        try {
            Object planning = generator.getClass().getMethod("planning").invoke(generator);
            if (planning == null) return result(State.WRONG_GENERATOR);
            Object planner = planning.getClass().getField("highways").get(planning);
            Method info = planner.getClass().getMethod("getHighwayInfo", int.class, int.class);
            Class<?> type = Class.forName("mcjty.lostcities.worldgen.highway.HighwayInfo");
            Method xLevel = type.getMethod("xLevel"), zLevel = type.getMethod("zLevel");
            Method chunkInfo = generator.getClass().getMethod("getChunkInfo", int.class, int.class);
            Field groundLevel = Class.forName("mcjty.lostcities.dimensions.world.lost.BuildingInfo").getField("groundLevel");
            List<HighwayRoute.Step> steps = HighwayRoute.find(from.getX() >> 4, from.getZ() >> 4, to.getX() >> 4, to.getZ() >> 4, (x, z) -> {
                if (world.getChunkProvider().getLoadedChunk(x, z) == null) return null;
                try {
                    Object row = info.invoke(planner, x, z); int xl = (Integer)xLevel.invoke(row), zl = (Integer)zLevel.invoke(row);
                    BlockPos endpoint = x == (from.getX() >> 4) && z == (from.getZ() >> 4) ? from : x == (to.getX() >> 4) && z == (to.getZ() >> 4) ? to : null;
                    if (endpoint != null) {
                        int ground = groundLevel.getInt(chunkInfo.invoke(generator, x, z));
                        if (Math.abs((long)ground + (long)xl * 6 + 1 - endpoint.getY()) > 2) xl = -1;
                        if (Math.abs((long)ground + (long)zl * 6 + 1 - endpoint.getY()) > 2) zl = -1;
                    }
                    return new HighwayRoute.Road(xl, zl);
                }
                catch (ReflectiveOperationException error) { throw new IllegalStateException("Native highway query failed", error); }
            });
            if (steps.isEmpty()) return result(State.NO_LOADED_ROUTE);
            List<BlockPos> points = new ArrayList<>();
            for (HighwayRoute.Step step : steps) {
                // Verified native templates place their floor at groundLevel+level*6, feet one above.
                // Do not search upwards into a stacked crossing or a tunnel roof.
                int ground = groundLevel.getInt(chunkInfo.invoke(generator, step.x, step.z));
                BlockPos deck = step.center(Math.addExact(Math.addExact(ground, Math.multiplyExact(step.level, 6)), 1));
                if (deck.getY() <= 1 || deck.getY() >= world.getHeight() - 3 || !world.isBlockLoaded(deck, false)
                        || !world.getBlockState(deck.down()).isSideSolid(world, deck.down(), net.minecraft.util.EnumFacing.UP)
                        || !world.isAirBlock(deck) || !world.isAirBlock(deck.up()) || !world.isAirBlock(deck.up(2))
                        || world.getTileEntity(deck.down()) != null) return result(State.NO_LOADED_ROUTE);
                if (points.isEmpty() || !points.get(points.size() - 1).equals(deck)) points.add(deck);
            }
            return new Result(State.READY, points);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            failed = true;
            org.apache.logging.log4j.LogManager.getLogger("rdp_military_war").warn("Lost Cities highway adapter unavailable; convoy highway routing held", error);
            return result(State.API_UNAVAILABLE);
        }
    }
    private static Result result(State state) { return new Result(state, Collections.emptyList()); }
}
