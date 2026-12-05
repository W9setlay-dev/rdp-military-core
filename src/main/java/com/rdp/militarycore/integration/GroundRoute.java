package com.rdp.militarycore.integration;

import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

final class GroundRoute {
    private static final int MAX_VISITED = 768;

    private GroundRoute() {}

    static List<BlockPos> find(BlockPos start, BlockPos destination, Predicate<BlockPos> passable,
                               Predicate<BlockPos> reachableFromVehicle) {
        if (start.getY() != destination.getY() || start.distanceSq(destination) > 64 * 64) {
            return Collections.emptyList();
        }
        ArrayDeque<BlockPos> pending = new ArrayDeque<>();
        Map<BlockPos, BlockPos> previous = new HashMap<>();
        pending.add(start);
        previous.put(start, start);
        while (!pending.isEmpty() && previous.size() < MAX_VISITED) {
            BlockPos current = pending.removeFirst();
            for (EnumFacing side : EnumFacing.HORIZONTALS) {
                BlockPos next = current.offset(side);
                if (previous.containsKey(next) || !passable.test(next)
                        || current.equals(start) && !reachableFromVehicle.test(next)) continue;
                previous.put(next, current);
                if (next.equals(destination)) {
                    List<BlockPos> route = new ArrayList<>();
                    for (BlockPos cursor = destination; !cursor.equals(start); cursor = previous.get(cursor)) {
                        route.add(cursor);
                    }
                    Collections.reverse(route);
                    return route;
                }
                pending.addLast(next);
            }
        }
        return Collections.emptyList();
    }
}
