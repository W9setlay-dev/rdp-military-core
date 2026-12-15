package com.rdp.militarycore.warfare;

import net.minecraft.nbt.*;
import net.minecraft.util.math.BlockPos;
import org.junit.Test;
import java.util.UUID;
import static org.junit.Assert.*;

public class TrackingSavedDataTest {
    private final UUID site = UUID.randomUUID(), projectile = UUID.randomUUID(), actor = UUID.randomUUID();
    @Test public void enrollmentRequiresExplicitRemovalBeforeFactionOrStationReassignment() {
        TrackingSavedData data = new TrackingSavedData("test");
        UUID id = data.enroll("rdp:rduc", site, 0, BlockPos.ORIGIN, 42);
        assertEquals(id, data.enroll("rdp:rduc", site, 0, BlockPos.ORIGIN, 42));
        assertThrows(IllegalArgumentException.class, () -> data.enroll("rdp:chaos_insurgency", site, 0, BlockPos.ORIGIN, 42));
        assertThrows(IllegalArgumentException.class, () -> data.enroll("rdp:rduc", site, 0, BlockPos.ORIGIN, 43));
        assertTrue(data.removeSatellite(id));
        assertEquals(id, data.enroll("rdp:chaos_insurgency", site, 0, new BlockPos(20, 64, 0), 42));
        NBTTagCompound copy = data.satellites().get(0); copy.setString("Owner", "rdp:rduc");
        assertEquals("rdp:chaos_insurgency", data.satellites().get(0).getString("Owner"));
    }
    @Test public void uncertainSourcesNeedFreshNearbyReconAndDoNotBecomeFreshOnRead() {
        TrackingSavedData data = new TrackingSavedData("test"); UUID id = source(data, projectile, actor, 100, false);
        assertFalse(TrackingSavedData.fresh(data.source(id, false), 101, 1200, false));
        assertTrue(TrackingSavedData.fresh(data.source(id, false), 101, 1200, true));
        assertFalse(data.confirm(id, actor, new BlockPos(100, 0, 0), 101));
        assertFalse(data.confirm(id, UUID.randomUUID(), BlockPos.ORIGIN, 101));
        assertFalse(data.confirm(id, actor, BlockPos.ORIGIN, 99));
        assertTrue(data.confirm(id, actor, new BlockPos(1, 0, 0), 101));
        assertFalse(data.confirm(id, actor, BlockPos.ORIGIN, 101));
        assertTrue(TrackingSavedData.fresh(data.source(id, false), 101, 1200, false));
        assertFalse(TrackingSavedData.fresh(data.source(id, false), 1300, 1200, false));
        assertFalse(TrackingSavedData.fresh(data.source(id, false), 99, 1200, false));
        assertTrue(data.confirm(id, actor, new BlockPos(1, 0, 0), 102, .95, ThreatBoard.Sensor.SATELLITE));
        assertEquals(.95, data.source(id, false).getDouble("Confidence"), 0);
        assertTrue((data.source(id, false).getInteger("SensorMask") & 1 << ThreatBoard.Sensor.SATELLITE.ordinal()) != 0);
        assertEquals(id, data.source(TrackingSavedData.reconId(id), true).getUniqueId("Id"));
    }
    @Test public void launchEvidenceSalvosAndOwnershipSurviveColdReopenWithoutRefresh() {
        TrackingSavedData data = new TrackingSavedData("test"); UUID id = source(data, projectile, actor, 100, true);
        data.enroll("rdp:rduc", site, 0, BlockPos.ORIGIN, 42);
        UUID salvoMember = UUID.randomUUID(); assertEquals(id, source(data, salvoMember, actor, 101, true));
        assertFalse(data.source(id, false).getBoolean("Threatened"));
        assertFalse(data.threaten("rdp:rduc", 1, salvoMember, 300));
        assertTrue(data.threaten("rdp:rduc", 0, salvoMember, 300));
        TrackingSavedData reopened = new TrackingSavedData("reopened"); reopened.readFromNBT(data.writeToNBT(new NBTTagCompound()));
        assertEquals(id, source(reopened, projectile, actor, 5000, true));
        assertEquals(id, source(reopened, salvoMember, actor, 5000, true));
        assertEquals(100, reopened.source(id, false).getLong("ObservedAt"));
        assertTrue(reopened.source(id, false).getBoolean("Threatened")); assertEquals(300, reopened.source(id, false).getLong("ThreatAt"));
        assertEquals(data.satellites(), reopened.satellites());
        assertNotEquals(id, source(reopened, UUID.randomUUID(), actor, 1300, true));
        assertNotEquals(id, reopened.evidence("rdp:chaos_insurgency", "rdp:rduc", 0, projectile, actor, BlockPos.ORIGIN, true, 100, 1200));
        assertNotEquals(id, reopened.evidence("rdp:rduc", "rdp:chaos_insurgency", 1, projectile, actor, BlockPos.ORIGIN, true, 100, 1200));
    }
    @Test public void malformedReopenCannotPartiallyReplaceGoodState() {
        TrackingSavedData data = new TrackingSavedData("test"); UUID id = source(data, projectile, actor, 100, true);
        NBTTagCompound good = data.writeToNBT(new NBTTagCompound()), bad = good.copy();
        bad.getTagList("Sources", 10).getCompoundTagAt(0).setLong("ConfirmedAt", 99);
        assertThrows(IllegalArgumentException.class, () -> data.readFromNBT(bad));
        assertEquals(100, data.source(id, false).getLong("ConfirmedAt"));
        assertEquals(good, data.writeToNBT(new NBTTagCompound()));
        NBTTagCompound duplicate = good.copy(); duplicate.getTagList("Sources", 10).appendTag(duplicate.getTagList("Sources", 10).getCompoundTagAt(0).copy());
        assertThrows(IllegalArgumentException.class, () -> data.readFromNBT(duplicate));
    }
    private UUID source(TrackingSavedData data, UUID target, UUID launcher, long tick, boolean launch) {
        return data.evidence("rdp:rduc", "rdp:chaos_insurgency", 0, target, launcher, BlockPos.ORIGIN, launch, tick, 1200);
    }
}
