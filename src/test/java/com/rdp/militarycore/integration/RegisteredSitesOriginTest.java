package com.rdp.militarycore.integration;

import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SiteBounds;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.junit.Assert.assertEquals;

public class RegisteredSitesOriginTest {
    @Test
    public void selectsNearestConfiguredRducDefenseSiteInTheRequestedDimension() {
        SimulationData.Site distant = site("00000000-0000-0000-0000-000000000001",
                0, 0, 10, "airfield", "rdp:rduc");
        SimulationData.Site nearest = site("00000000-0000-0000-0000-000000000002",
                90, 0, 10, "airfield", "rdp:rduc");
        SimulationData.Site wrongOwner = site("00000000-0000-0000-0000-000000000003",
                100, 0, 10, "airfield", "rdp:meridian");
        SimulationData.Site wrongArchetype = site("00000000-0000-0000-0000-000000000004",
                95, 0, 10, "outpost", "rdp:rduc");
        SimulationData.Site wrongDimension = site("00000000-0000-0000-0000-000000000005",
                95, 1, 10, "airfield", "rdp:rduc");
        List<SimulationData.Site> sites = Arrays.asList(
                distant, wrongOwner, wrongArchetype, wrongDimension, nearest);

        SimulationData.Site selected = RegisteredSites.nearestConfiguredDefenseSite(
                sites, Collections.singleton("airfield"), "rdp:rduc", 0,
                new Vec3d(94.0D, 65.0D, 5.0D));

        assertEquals(nearest.id, selected.id);
    }

    @Test
    public void choosesSiteByStableIdWhenDistancesAreEqual() {
        SimulationData.Site higherId = site("00000000-0000-0000-0000-00000000000b",
                -10, 0, 10, "airfield", "rdp:rduc");
        SimulationData.Site lowerId = site("00000000-0000-0000-0000-00000000000a",
                0, 0, 10, "airfield", "rdp:rduc");

        SimulationData.Site selected = RegisteredSites.nearestConfiguredDefenseSite(
                Arrays.asList(higherId, lowerId), Collections.singleton("airfield"),
                "rdp:rduc", 0, new Vec3d(0.5D, 65.0D, 5.5D));

        assertEquals(lowerId.id, selected.id);
    }

    private static SimulationData.Site site(String id, int x, int dimension, int size,
                                             String archetype, String owner) {
        SiteBounds bounds = new SiteBounds(dimension, new BlockPos(x, 64, 0),
                new BlockPos(x + size, 70, size));
        return new SimulationData.Site(UUID.fromString(id), bounds, archetype, owner, 0);
    }
}
