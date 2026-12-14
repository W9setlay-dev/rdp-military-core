package com.rdp.militarycore.warfare;

import net.minecraft.util.math.BlockPos;
import java.util.*;

/** Bounded highway graph. A grade-separated crossing never becomes an invented junction. */
public final class HighwayRoute {
    public interface MapView { Road at(int chunkX, int chunkZ); }
    public static final class Road {
        public final int xLevel, zLevel;
        public Road(int xLevel, int zLevel) { this.xLevel = xLevel; this.zLevel = zLevel; }
        public int level(boolean xAxis) { return xAxis ? xLevel : zLevel; }
    }
    public static final class Step {
        public final int x, z, level; public final boolean xAxis;
        Step(int x, int z, int level, boolean xAxis) { this.x = x; this.z = z; this.level = level; this.xAxis = xAxis; }
        public BlockPos center(int height) { return new BlockPos(x * 16 + 8, height, z * 16 + 8); }
        @Override public boolean equals(Object other) {
            if (!(other instanceof Step)) return false; Step s = (Step)other;
            return x == s.x && z == s.z && level == s.level && xAxis == s.xAxis;
        }
        @Override public int hashCode() { return Objects.hash(x, z, level, xAxis); }
    }
    private HighwayRoute() {}
    public static List<Step> find(int fromX, int fromZ, int toX, int toZ, MapView map) {
        if (Math.abs((long)fromX) > 1874999 || Math.abs((long)fromZ) > 1874999
                || Math.abs((long)toX) > 1874999 || Math.abs((long)toZ) > 1874999
                || Math.abs((long)fromX - toX) + Math.abs((long)fromZ - toZ) > 256) return Collections.emptyList();
        Map<Long, Road> roads = new HashMap<>(); Map<Step, Step> previous = new LinkedHashMap<>();
        ArrayDeque<Step> pending = new ArrayDeque<>(); Road start = road(map, roads, fromX, fromZ);
        if (start == null) return Collections.emptyList();
        for (boolean xAxis : new boolean[]{true, false}) if (start.level(xAxis) >= 0) {
            Step s = new Step(fromX, fromZ, start.level(xAxis), xAxis); pending.add(s); previous.put(s, null);
        }
        while (!pending.isEmpty() && previous.size() <= 1024) {
            Step current = pending.removeFirst();
            if (current.x == toX && current.z == toZ) {
                List<Step> route = new ArrayList<>(); for (Step s = current; s != null; s = previous.get(s)) route.add(s);
                Collections.reverse(route); return Collections.unmodifiableList(route);
            }
            Road here = road(map, roads, current.x, current.z);
            if (here.level(!current.xAxis) == current.level) add(new Step(current.x, current.z, current.level, !current.xAxis), current, previous, pending);
            for (int direction : new int[]{-1, 1}) {
                int x = current.x + (current.xAxis ? direction : 0), z = current.z + (current.xAxis ? 0 : direction);
                if (Math.abs((long)x - fromX) + Math.abs((long)z - fromZ) > 256) continue;
                Road next = road(map, roads, x, z);
                if (next != null && next.level(current.xAxis) == current.level) add(new Step(x, z, current.level, current.xAxis), current, previous, pending);
            }
        }
        return Collections.emptyList();
    }
    private static Road road(MapView map, Map<Long, Road> roads, int x, int z) {
        long key = ((long)x << 32) ^ (z & 0xffffffffL);
        if (!roads.containsKey(key)) roads.put(key, map.at(x, z));
        return roads.get(key);
    }
    private static void add(Step s, Step parent, Map<Step, Step> previous, ArrayDeque<Step> pending) {
        if (!previous.containsKey(s) && previous.size() < 1024) { previous.put(s, parent); pending.addLast(s); }
    }
}
