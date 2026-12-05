package com.rdp.militarycore.integration;

import net.minecraft.util.math.BlockPos;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class GroundRouteTest {
    @Test
    public void findsTheOpenRoadAndStopsWhenBothRoadsAreBlocked() {
        BlockPos start = new BlockPos(0, 64, 0);
        BlockPos destination = new BlockPos(4, 64, 0);
        BlockPos blocked = new BlockPos(2, 64, 0);
        List<BlockPos> route = GroundRoute.find(start, destination, pos ->
                pos.getX() >= 0 && pos.getX() <= 4 && pos.getZ() >= 0 && pos.getZ() <= 1 && !pos.equals(blocked),
                pos -> pos.getZ() != 0);
        assertFalse(route.isEmpty());
        assertEquals(start.south(), route.get(0));
        assertEquals(destination, route.get(route.size() - 1));
        assertTrue(route.stream().anyMatch(pos -> pos.getZ() == 1));
        assertTrue(GroundRoute.find(start, destination,
                pos -> pos.getX() >= 0 && pos.getX() <= 4 && pos.getZ() >= 0 && pos.getZ() <= 1 && pos.getX() != 2,
                pos -> true).isEmpty());
    }
}
