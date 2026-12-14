package com.rdp.militarycore.warfare.uid;

import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import java.util.*;

/** Bounded weighted A* over one-block burrows; prioritizes progress rather than shortest-path optimality. */
public final class UidRoute {
    private UidRoute() {}
    public static List<BlockPos> find(WorldServer world, BlockPos start, BlockPos goal) {
        if (start.distanceSq(goal) > 96 * 96 || !UidTerrain.passable(world, start) && !UidTerrain.permits(world, start)) return Collections.emptyList();
        PriorityQueue<Node> open = new PriorityQueue<>(Comparator.comparingInt((Node n) -> n.score).thenComparing(n -> n.pos.toLong()));
        Map<BlockPos, Integer> scores = new HashMap<>(); Map<BlockPos, BlockPos> previous = new HashMap<>();
        scores.put(start, 0); open.add(new Node(start, 0, 3 * distance(start, goal)));
        int visited = 0;
        while (!open.isEmpty() && visited++ < 1024) {
            Node node = open.remove(); if (scores.get(node.pos) != node.cost) continue;
            if (node.pos.distanceSq(goal) <= 1) {
                List<BlockPos> path = new ArrayList<>(); BlockPos current = node.pos;
                while (!current.equals(start)) { path.add(current); current = previous.get(current); }
                Collections.reverse(path); if (path.isEmpty()) path.add(start); return path;
            }
            for (EnumFacing direction : EnumFacing.values()) {
                BlockPos next = node.pos.offset(direction);
                if (next.getY() > Math.max(start.getY(), goal.getY()) || next.distanceSq(start) > 96 * 96
                        || !UidTerrain.passable(world, next) && !UidTerrain.permits(world, next)) continue;
                int cost = node.cost + (UidTerrain.passable(world, next) ? 1 : 2);
                if (cost >= scores.getOrDefault(next, Integer.MAX_VALUE)) continue;
                scores.put(next, cost); previous.put(next, node.pos); open.add(new Node(next, cost, cost + 3 * distance(next, goal)));
            }
        }
        return Collections.emptyList();
    }
    private static int distance(BlockPos a, BlockPos b) { return Math.abs(a.getX() - b.getX()) + Math.abs(a.getY() - b.getY()) + Math.abs(a.getZ() - b.getZ()); }
    private static final class Node {
        final BlockPos pos; final int cost, score;
        Node(BlockPos pos, int cost, int score) { this.pos = pos; this.cost = cost; this.score = score; }
    }
}
