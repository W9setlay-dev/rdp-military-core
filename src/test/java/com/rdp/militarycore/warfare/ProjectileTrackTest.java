package com.rdp.militarycore.warfare;

import net.minecraft.util.math.Vec3d;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class ProjectileTrackTest {
    private final UUID target = UUID.randomUUID(), radar = UUID.randomUUID(), satellite = UUID.randomUUID();
    private ThreatBoard.Observation row(long tick, Vec3d position, Vec3d velocity, ThreatBoard.Sensor sensor, UUID observer) {
        return new ThreatBoard.Observation(target, observer, "rdp:rduc", 0, ThreatBoard.Kind.MUNITION, sensor,
                ThreatBoard.Iff.HOSTILE, position, velocity, tick, .85);
    }
    @Test public void incomingCrossingAndRecedingTracksHaveDifferentArrivalTimes() {
        ProjectileTrack incoming = new ProjectileTrack(Collections.singletonList(row(0, new Vec3d(100, 80, 0), new Vec3d(-2, 0, 0), ThreatBoard.Sensor.RADAR, radar)), ProjectileTrack.Weapon.MISSILE);
        assertEquals(45, incoming.arrival(-10, -10, 10, 10, 0, 200));
        ProjectileTrack receding = new ProjectileTrack(Collections.singletonList(row(0, new Vec3d(100, 80, 0), new Vec3d(2, 0, 0), ThreatBoard.Sensor.RADAR, radar)), ProjectileTrack.Weapon.MISSILE);
        assertEquals(-1, receding.arrival(-10, -10, 10, 10, 0, 200));
        ProjectileTrack crossing = new ProjectileTrack(Collections.singletonList(row(0, new Vec3d(100, 80, 100), new Vec3d(-2, 0, 0), ThreatBoard.Sensor.RADAR, radar)), ProjectileTrack.Weapon.MISSILE);
        assertEquals(-1, crossing.arrival(-10, -10, 10, 10, 0, 200));
        ProjectileTrack fast = new ProjectileTrack(Collections.singletonList(row(0, new Vec3d(100, 80, 0), new Vec3d(-1000, 0, 0), ThreatBoard.Sensor.RADAR, radar)), ProjectileTrack.Weapon.ROCKET);
        assertEquals(1, fast.arrival(-10, -10, 10, 10, 0, 200));
    }
    @Test public void corroboratedBallisticArcProducesSearchAreaButGuidedWeaponDoesNot() {
        List<ThreatBoard.Observation> history = Arrays.asList(
                row(10, new Vec3d(20, 73.5, 0), new Vec3d(2, 1.7, 0), ThreatBoard.Sensor.RADAR, radar),
                row(20, new Vec3d(40, 89, 0), new Vec3d(2, 1.4, 0), ThreatBoard.Sensor.SATELLITE, satellite),
                row(30, new Vec3d(60, 101.5, 0), new Vec3d(2, 1.1, 0), ThreatBoard.Sensor.RADAR, radar));
        ProjectileTrack ballistic = new ProjectileTrack(history, ProjectileTrack.Weapon.SHELL);
        assertTrue(ballistic.corroborated); assertEquals(-.03, ballistic.acceleration.y, .00001);
        assertEquals(0, ballistic.sourceAtHeight(55).x, .0001);
        assertNull(new ProjectileTrack(history, ProjectileTrack.Weapon.MISSILE).sourceAtHeight(55));
        assertNull(new ProjectileTrack(history, ProjectileTrack.Weapon.ATTACK_DRONE).sourceAtHeight(55));
    }
    @Test public void repeatedRadarSamplesAndManeuveringShellCannotLocateSource() {
        List<ThreatBoard.Observation> history = Arrays.asList(
                row(10, new Vec3d(20, 73.5, 0), new Vec3d(2, 1.7, 0), ThreatBoard.Sensor.RADAR, radar),
                row(20, new Vec3d(40, 89, 0), new Vec3d(2, 1.4, 0), ThreatBoard.Sensor.RADAR, radar),
                row(30, new Vec3d(60, 101.5, 0), new Vec3d(2, 1.1, 0), ThreatBoard.Sensor.RADAR, radar));
        assertFalse(new ProjectileTrack(history, ProjectileTrack.Weapon.SHELL).corroborated);
        assertNull(new ProjectileTrack(history, ProjectileTrack.Weapon.SHELL).sourceAtHeight(55));
        history = new ArrayList<>(history);
        history.set(2, row(30, new Vec3d(60, 101.5, 0), new Vec3d(8, 1.1, 0), ThreatBoard.Sensor.SATELLITE, satellite));
        assertNull(new ProjectileTrack(history, ProjectileTrack.Weapon.SHELL).sourceAtHeight(55));
    }
    @Test public void historiesRejectMixedIdentityAndDeduplicateObservationTimes() {
        ThreatBoard.Observation sample = row(10, Vec3d.ZERO, Vec3d.ZERO, ThreatBoard.Sensor.RADAR, radar);
        assertEquals(1, new ProjectileTrack(Arrays.asList(sample, sample), ProjectileTrack.Weapon.ROCKET).samples);
        ThreatBoard.Observation other = new ThreatBoard.Observation(UUID.randomUUID(), radar, "rdp:rduc", 0,
                ThreatBoard.Kind.MUNITION, ThreatBoard.Sensor.RADAR, ThreatBoard.Iff.HOSTILE, Vec3d.ZERO, Vec3d.ZERO, 10, .8);
        assertThrows(IllegalArgumentException.class, () -> new ProjectileTrack(Arrays.asList(sample, other), ProjectileTrack.Weapon.ROCKET));
    }
    @Test public void movingFriendlyVehiclesAndOverflyingWeaponsHaveDifferentRisk() {
        ProjectileTrack track = new ProjectileTrack(Collections.singletonList(row(10, new Vec3d(100, 80, 0), new Vec3d(-2, 0, 0), ThreatBoard.Sensor.RADAR, radar)), ProjectileTrack.Weapon.MISSILE);
        assertEquals(34, track.vehicleArrival(new Vec3d(0, 80, 0), new Vec3d(1, 0, 0), 16, 10));
        assertEquals(-1, track.vehicleArrival(new Vec3d(0, 10, 0), new Vec3d(1, 0, 0), 16, 10));
        assertEquals(-1, track.vehicleArrival(new Vec3d(0, 80, 0), new Vec3d(-3, 0, 0), 16, 10));
        assertEquals(-1, track.vehicleArrival(Vec3d.ZERO, Vec3d.ZERO, 16, 9));
    }
    @Test public void boardHistoryIsBoundedIsolatedAndExpiresWithContact() {
        ThreatBoard board = new ThreatBoard(1, 200);
        for (int i = 0; i < 50; i++) assertTrue(board.observe(row(i, Vec3d.ZERO, Vec3d.ZERO, ThreatBoard.Sensor.RADAR, radar), i));
        assertFalse(board.observe(row(49, new Vec3d(999, 0, 0), Vec3d.ZERO, ThreatBoard.Sensor.RADAR, radar), 49));
        assertEquals(32, board.history("rdp:rduc", 0, target, 49).size());
        assertTrue(board.history("rdp:chaos_insurgency", 0, target, 49).isEmpty());
        assertTrue(board.history("rdp:rduc", 1, target, 49).isEmpty());
        assertTrue(board.history("rdp:rduc", 0, target, 249).isEmpty());
        assertTrue(board.observe(row(250, Vec3d.ZERO, Vec3d.ZERO, ThreatBoard.Sensor.SATELLITE, satellite), 250));
        board.unload(0); assertTrue(board.history("rdp:rduc", 0, target, 250).isEmpty());
    }
}
