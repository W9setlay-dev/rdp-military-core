package com.rdp.militarycore.integration;

import com.rdp.militarycore.simulation.SiteBounds;
import net.minecraft.util.math.BlockPos;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public class TechgunsStructurePlacementTest {
    @Test
    public void rotatedPlacementBoundsSwapWidthAndDepth() {
        SiteBounds bounds = TechgunsStructurePlacement.bounds(0, 10, 20, 30, 3, 4, 5, 1);

        assertEquals(new BlockPos(10, 20, 30), bounds.min);
        assertEquals(new BlockPos(14, 23, 32), bounds.max);
    }

    @Test
    public void invalidRotationDoesNotProduceClaimBounds() {
        assertThrows(IllegalArgumentException.class,
                () -> TechgunsStructurePlacement.bounds(0, 10, 20, 30, 3, 4, 5, 4));
    }
}
