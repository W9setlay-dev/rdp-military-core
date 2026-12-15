package com.rdp.militarycore.warfare;

import net.minecraft.util.math.Vec3d;
import java.util.*;

/** Motion estimates use observations, never a provider's hidden guidance target. Units are blocks/tick. */
public final class ProjectileTrack {
    public enum Weapon { MISSILE, ROCKET, SHELL, ATTACK_DRONE }
    public final ThreatBoard.Observation latest, first;
    public final Vec3d acceleration;
    public final Weapon weapon;
    public final int samples;
    public final boolean corroborated;
    public ProjectileTrack(List<ThreatBoard.Observation> observations, Weapon weapon) {
        if (observations.isEmpty()) throw new IllegalArgumentException("Track needs an observation");
        this.weapon = Objects.requireNonNull(weapon);
        TreeMap<Long, ThreatBoard.Observation> ordered = new TreeMap<>();
        Set<UUID> observers = new HashSet<>();
        Set<ThreatBoard.Sensor> sensors = EnumSet.noneOf(ThreatBoard.Sensor.class);
        ThreatBoard.Observation identity = observations.get(0);
        for (ThreatBoard.Observation row : observations) {
            if (!row.target.equals(identity.target) || row.dimension != identity.dimension || !row.faction.equals(identity.faction))
                throw new IllegalArgumentException("Mixed track identities");
            ordered.put(row.tick, row); observers.add(row.observer); sensors.add(row.sensor);
        }
        first = ordered.firstEntry().getValue(); latest = ordered.lastEntry().getValue(); samples = ordered.size();
        corroborated = observers.size() >= 2 && sensors.size() >= 2;
        Vec3d estimate = Vec3d.ZERO;
        if (weapon == Weapon.SHELL && samples >= 3 && latest.tick > first.tick) {
            Vec3d measured = latest.velocity.subtract(first.velocity).scale(1D / (latest.tick - first.tick));
            // A maneuvering/accelerating weapon cannot become a ballistic source solution.
            if (Math.abs(measured.x) < .02 && Math.abs(measured.z) < .02 && measured.y < 0 && measured.y >= -.2)
                estimate = new Vec3d(0, measured.y, 0);
        }
        acceleration = estimate;
    }
    public Vec3d projected(double ticks) {
        double t = Math.max(0, Math.min(200, ticks));
        return latest.position.add(latest.velocity.scale(t)).add(acceleration.scale(.5 * t * t));
    }
    /** Earliest intersection with a protected horizontal rectangle, including the uncertainty margin. */
    public int arrival(double minX, double minZ, double maxX, double maxZ, double margin, int horizon) {
        // The ballistic model accelerates vertically. Horizontal slab intersection also catches
        // a fast rocket crossing the entire footprint between two whole-tick samples.
        double enter = 0, leave = Math.min(200, horizon);
        double[] position = {latest.position.x, latest.position.z}, velocity = {latest.velocity.x, latest.velocity.z};
        double[] min = {minX - margin, minZ - margin}, max = {maxX + margin, maxZ + margin};
        for (int axis = 0; axis < 2; axis++) {
            if (Math.abs(velocity[axis]) < 1E-9) {
                if (position[axis] < min[axis] || position[axis] > max[axis]) return -1;
                continue;
            }
            double first = (min[axis] - position[axis]) / velocity[axis], last = (max[axis] - position[axis]) / velocity[axis];
            enter = Math.max(enter, Math.min(first, last)); leave = Math.min(leave, Math.max(first, last));
            if (leave < enter) return -1;
        }
        return leave >= enter ? (int)Math.ceil(enter) : -1;
    }
    /** Only a corroborated ballistic arc produces a search area. Recon must still confirm a source. */
    public Vec3d sourceAtHeight(double groundY) {
        if (weapon != Weapon.SHELL || !corroborated || samples < 3 || acceleration.y >= 0) return null;
        double a = .5 * acceleration.y, b = -latest.velocity.y, c = latest.position.y - groundY;
        double discriminant = b * b - 4 * a * c;
        if (discriminant < 0) return null;
        double t = (-b - Math.sqrt(discriminant)) / (2 * a);
        if (t <= latest.tick - first.tick || t > 200) return null;
        return latest.position.subtract(latest.velocity.scale(t)).add(acceleration.scale(.5 * t * t));
    }
    /** Closest horizontal approach to a moving friendly vehicle, checked against predicted height. */
    public int vehicleArrival(Vec3d position, Vec3d velocity, double radius, long now) {
        if (now < latest.tick || now - latest.tick > 200) return -1;
        double age = now - latest.tick;
        Vec3d current = projected(age), relative = current.subtract(position), closing = latest.velocity.subtract(velocity);
        double speed = closing.x * closing.x + closing.z * closing.z;
        double time = speed > 1E-9 ? -(relative.x * closing.x + relative.z * closing.z) / speed
                : closing.squareDistanceTo(Vec3d.ZERO) > 1E-9 ? -relative.dotProduct(closing) / closing.squareDistanceTo(Vec3d.ZERO) : 0;
        time = Math.max(0, Math.min(200 - age, time));
        return projected(age + time).squareDistanceTo(position.add(velocity.scale(time))) <= radius * radius ? (int)Math.ceil(time) : -1;
    }
}
