package com.rdp.militarycore.warfare;

import com.rdp.militarycore.faction.FactionIds;
import net.minecraft.util.math.Vec3d;
import java.util.*;

/** Session-local observations. Repetition by one sensor never manufactures corroboration. */
public final class ThreatBoard {
    public enum Kind { FIXED_WING, ROTARY, UAV, MUNITION, ARMOR, INFANTRY, LOGISTICS, UNDERGROUND, ENVIRONMENTAL }
    public enum Sensor { RADAR, SATELLITE, RWR, ACOUSTIC, SEISMIC, VISUAL, LAUNCH }
    public enum Iff { FRIENDLY, HOSTILE, UNKNOWN }
    public static final class Observation {
        public final UUID target, observer;
        public final String faction;
        public final int dimension;
        public final Kind kind;
        public final Sensor sensor;
        public final Iff iff;
        public final Vec3d position, velocity;
        public final long tick;
        public final double confidence;
        public Observation(UUID target, UUID observer, String faction, int dimension, Kind kind, Sensor sensor,
                           Iff iff, Vec3d position, Vec3d velocity, long tick, double confidence) {
            this.target = Objects.requireNonNull(target); this.observer = Objects.requireNonNull(observer);
            this.faction = FactionIds.requireValid(faction); this.dimension = dimension;
            this.kind = Objects.requireNonNull(kind); this.sensor = Objects.requireNonNull(sensor);
            this.iff = Objects.requireNonNull(iff); this.position = finite(position); this.velocity = finite(velocity);
            if (tick < 0 || !Double.isFinite(confidence) || confidence <= 0 || confidence > 1
                    || kind == Kind.UNDERGROUND && sensor != Sensor.SEISMIC) {
                throw new IllegalArgumentException("Invalid sensor observation");
            }
            this.tick = tick; this.confidence = confidence;
        }
    }
    public static final class Contact {
        public final UUID target;
        public final String faction;
        public final int dimension;
        public final Kind kind;
        public final Iff iff;
        public final Vec3d position, velocity;
        public final long tick;
        public final double confidence;
        public final Set<Sensor> sensors;
        public final Set<UUID> observers;
        private Contact(List<Observation> rows, long now, int lifetime) {
            Observation newest = rows.get(0);
            EnumMap<Sensor, Double> evidence = new EnumMap<>(Sensor.class);
            boolean friendly = false, hostile = false;
            Set<UUID> sources = new HashSet<>();
            for (Observation row : rows) {
                sources.add(row.observer);
                if (row.tick > newest.tick) newest = row;
                double strength = row.confidence * (1 - (double)(now - row.tick) / lifetime);
                evidence.merge(row.sensor, strength, Math::max);
                friendly |= row.iff == Iff.FRIENDLY; hostile |= row.iff == Iff.HOSTILE;
            }
            target = newest.target; faction = newest.faction; dimension = newest.dimension; kind = newest.kind;
            iff = friendly ? Iff.FRIENDLY : hostile ? Iff.HOSTILE : Iff.UNKNOWN;
            position = newest.position; velocity = newest.velocity; tick = newest.tick;
            double uncertainty = 1;
            for (double value : evidence.values()) uncertainty *= 1 - value;
            confidence = 1 - uncertainty;
            sensors = Collections.unmodifiableSet(EnumSet.copyOf(evidence.keySet()));
            observers = Collections.unmodifiableSet(sources);
        }
        public Vec3d projected(int ticks) { return position.add(velocity.scale(Math.max(0, Math.min(200, ticks)))); }
        public boolean strategic() { return kind == Kind.MUNITION || kind == Kind.FIXED_WING; }
    }
    private final Map<String, LinkedHashMap<String, Observation>> rows = new LinkedHashMap<>();
    private final Map<String, Deque<Observation>> histories = new HashMap<>();
    private final int capacity, lifetime;
    public ThreatBoard(int capacity, int lifetime) {
        if (capacity < 1 || capacity > 16384 || lifetime < 10 || lifetime > 72000) throw new IllegalArgumentException("Invalid board limits");
        this.capacity = capacity; this.lifetime = lifetime;
    }
    public boolean observe(Observation row, long now) {
        if (row.tick > now || now - row.tick >= lifetime) return false;
        expire(now);
        String key = row.faction + "/" + row.dimension + "/" + row.target;
        LinkedHashMap<String, Observation> contact = rows.get(key);
        if (contact == null) {
            if (rows.size() >= capacity) return false;
            contact = new LinkedHashMap<>(); rows.put(key, contact);
        }
        String source = row.observer + "/" + row.sensor;
        Observation previous = contact.get(source);
        if (previous != null && previous.tick >= row.tick) return false;
        if (previous == null && contact.size() >= 32) return false;
        contact.put(source, row);
        if (row.kind == Kind.MUNITION || row.kind == Kind.UAV) {
            Deque<Observation> history = histories.computeIfAbsent(key, ignored -> new ArrayDeque<>());
            history.addLast(row);
            while (history.size() > 32) history.removeFirst();
        }
        return true;
    }
    public List<Observation> history(String faction, int dimension, UUID target, long now) {
        expire(now);
        Deque<Observation> history = histories.get(faction + "/" + dimension + "/" + target);
        return history == null ? Collections.emptyList() : Collections.unmodifiableList(new ArrayList<>(history));
    }
    public List<Contact> contacts(String faction, int dimension, long now) {
        expire(now);
        List<Contact> result = new ArrayList<>();
        for (Map<String, Observation> row : rows.values()) {
            Observation first = row.values().iterator().next();
            if (first.dimension == dimension && first.faction.equals(faction)) result.add(new Contact(new ArrayList<>(row.values()), now, lifetime));
        }
        result.sort(Comparator.comparingDouble((Contact c) -> -c.confidence).thenComparing(c -> c.target));
        return Collections.unmodifiableList(result);
    }
    public void expire(long now) {
        rows.values().forEach(contact -> contact.values().removeIf(row -> row.tick > now || now - row.tick >= lifetime));
        rows.values().removeIf(Map::isEmpty);
        histories.entrySet().removeIf(entry -> {
            entry.getValue().removeIf(row -> row.tick > now || now - row.tick >= lifetime);
            return entry.getValue().isEmpty() || !rows.containsKey(entry.getKey());
        });
    }
    public void unload(int dimension) {
        rows.values().removeIf(row -> row.values().iterator().next().dimension == dimension);
        histories.values().removeIf(history -> history.getFirst().dimension == dimension);
    }
    public static double signature(Sensor sensor, boolean masked, boolean moving, boolean emitting) {
        if (!masked || moving || sensor == Sensor.RADAR || sensor == Sensor.LAUNCH || sensor == Sensor.RWR) return 1;
        return sensor == Sensor.SEISMIC ? .65 : sensor == Sensor.ACOUSTIC ? .35 : .25;
    }
    public static boolean radarEnvelope(Vec3d origin, Vec3d target, double range, double ceiling, boolean terrainClear, boolean enabled) {
        return enabled && terrainClear && range > 0 && target.y <= ceiling && origin.squareDistanceTo(target) <= range * range;
    }
    private static Vec3d finite(Vec3d p) {
        if (p == null || !Double.isFinite(p.x) || !Double.isFinite(p.y) || !Double.isFinite(p.z)) throw new IllegalArgumentException("Non-finite contact");
        return p;
    }
}
