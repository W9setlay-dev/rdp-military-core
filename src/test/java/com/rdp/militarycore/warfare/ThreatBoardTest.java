package com.rdp.militarycore.warfare;

import net.minecraft.util.math.Vec3d;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class ThreatBoardTest {
    private final UUID target = UUID.randomUUID(), observer = UUID.randomUUID();
    private ThreatBoard.Observation observation(ThreatBoard.Sensor sensor, UUID source, long tick) {
        return new ThreatBoard.Observation(target, source, "rdp:rduc", 0, ThreatBoard.Kind.ROTARY, sensor,
                ThreatBoard.Iff.HOSTILE, new Vec3d(0, 120, 0), Vec3d.ZERO, tick, .6);
    }
    @Test public void repeatedSensorsDoNotInventCorroborationAndFactionsStayIsolated() {
        ThreatBoard board = new ThreatBoard(8, 200);
        board.observe(observation(ThreatBoard.Sensor.VISUAL, observer, 10), 10);
        board.observe(observation(ThreatBoard.Sensor.VISUAL, UUID.randomUUID(), 10), 10);
        assertEquals(.6, board.contacts("rdp:rduc", 0, 10).get(0).confidence, .0001);
        board.observe(observation(ThreatBoard.Sensor.ACOUSTIC, observer, 10), 10);
        assertEquals(.84, board.contacts("rdp:rduc", 0, 10).get(0).confidence, .0001);
        assertTrue(board.contacts("rdp:chaos_insurgency", 0, 10).isEmpty());
        assertTrue(board.contacts("rdp:rduc", 1, 10).isEmpty());
        assertTrue(board.contacts("rdp:rduc", 0, 210).isEmpty());
    }
    @Test public void undergroundRadarIsRejectedAndMaskDoesNotDefeatRadarOrSeismic() {
        assertThrows(IllegalArgumentException.class, () -> new ThreatBoard.Observation(target, observer, "rdp:rduc", 0,
                ThreatBoard.Kind.UNDERGROUND, ThreatBoard.Sensor.RADAR, ThreatBoard.Iff.HOSTILE, Vec3d.ZERO, Vec3d.ZERO, 0, 1));
        assertEquals(1, ThreatBoard.signature(ThreatBoard.Sensor.RADAR, true, false, true), 0);
        assertTrue(ThreatBoard.signature(ThreatBoard.Sensor.SEISMIC, true, false, false) > 0);
        assertFalse(ThreatBoard.radarEnvelope(Vec3d.ZERO, new Vec3d(0, 901, 0), 1200, 900, true, true));
        assertFalse(ThreatBoard.radarEnvelope(Vec3d.ZERO, new Vec3d(0, 100, 0), 1200, 900, false, true));
    }
    @Test public void staleAndFutureReportsCannotResurrectContacts() {
        ThreatBoard board = new ThreatBoard(1, 200);
        assertFalse(board.observe(observation(ThreatBoard.Sensor.RADAR, observer, 101), 100));
        assertFalse(board.observe(observation(ThreatBoard.Sensor.RADAR, observer, 0), 200));
        assertTrue(board.observe(observation(ThreatBoard.Sensor.RADAR, observer, 100), 100));
        assertFalse(board.observe(observation(ThreatBoard.Sensor.RADAR, observer, 99), 100));
        board.unload(0); assertTrue(board.contacts("rdp:rduc", 0, 100).isEmpty());
    }
}
