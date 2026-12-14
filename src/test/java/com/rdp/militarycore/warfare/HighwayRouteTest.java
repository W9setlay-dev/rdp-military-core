package com.rdp.militarycore.warfare;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class HighwayRouteTest {
    @Test public void crossingRequiresSameDeckAndMissingChunksNeverBecomeRoad() {
        HighwayRoute.MapView same = (x,z) -> z == 0 && x >= -1 && x <= 0 ? new HighwayRoute.Road(1, x == 0 ? 1 : -1)
                : x == 0 && z == 1 ? new HighwayRoute.Road(-1, 1) : null;
        assertFalse(HighwayRoute.find(-1, 0, 0, 1, same).isEmpty());
        HighwayRoute.MapView stacked = (x,z) -> z == 0 && x >= -1 && x <= 0 ? new HighwayRoute.Road(1, x == 0 ? 2 : -1)
                : x == 0 && z == 1 ? new HighwayRoute.Road(-1, 2) : null;
        assertTrue(HighwayRoute.find(-1, 0, 0, 1, stacked).isEmpty());
        assertTrue(HighwayRoute.find(-1, 0, 1, 0, (x,z) -> x == 0 ? null : new HighwayRoute.Road(1, -1)).isEmpty());
    }
    @Test public void boundedSearchAndNegativeCoordinatesStayDeterministic() {
        int[] queries = {0}; HighwayRoute.MapView map = (x,z) -> { queries[0]++; return new HighwayRoute.Road(0, 0); };
        assertTrue(HighwayRoute.find(0, 0, 257, 0, map).isEmpty()); assertEquals(0, queries[0]);
        List<HighwayRoute.Step> route = HighwayRoute.find(-3, -2, -1, -2, map);
        assertEquals(3, route.size()); assertEquals(-40, route.get(0).center(64).getX());
        assertEquals(route, HighwayRoute.find(-3, -2, -1, -2, map));
    }
}
