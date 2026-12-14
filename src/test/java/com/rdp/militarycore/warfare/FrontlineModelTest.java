package com.rdp.militarycore.warfare;

import com.rdp.militarycore.simulation.*;
import net.minecraft.util.math.*;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class FrontlineModelTest {
    @Test public void hostileObservationContestsHomeAndBlocksUnescortedSupplyAcrossCorridor() {
        SimulationData.Site home = new SimulationData.Site(UUID.randomUUID(), new SiteBounds(0, new BlockPos(0, 0, 0), new BlockPos(32, 100, 32)), "test", "rdp:rduc", 4);
        ThreatBoard board = new ThreatBoard(8, 200);
        board.observe(new ThreatBoard.Observation(UUID.randomUUID(), UUID.randomUUID(), "rdp:rduc", 0, ThreatBoard.Kind.ARMOR,
                ThreatBoard.Sensor.VISUAL, ThreatBoard.Iff.HOSTILE, new Vec3d(60, 64, 16), Vec3d.ZERO, 10, .9), 10);
        FrontlineModel model = new FrontlineModel(Arrays.asList(home), board.contacts("rdp:rduc", 0, 10), "rdp:rduc", 0, (a, b) -> !a.equals(b));
        assertEquals(FrontlineModel.Zone.CONTESTED, model.zone(new BlockPos(16, 64, 16)));
        assertFalse(model.safeTransportCorridor(new BlockPos(-80, 64, 16), new BlockPos(160, 64, 16), false));
        assertTrue(model.safeTransportCorridor(new BlockPos(-80, 64, 16), new BlockPos(160, 64, 16), true));
        assertFalse(model.permitsArmorAssault(new BlockPos(60, 64, 16), false, true, true));
        assertFalse(model.permitsArmorAssault(new BlockPos(60, 64, 16), true, false, true));
        assertTrue(model.permitsArmorAssault(new BlockPos(60, 64, 16), true, true, true));
    }
}
