package com.rdp.militarycore.simulation;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;

import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

/** The dependent flight activities of one durable aircraft relocation operation. */
public final class AviationRelocation {
    static final String SOURCE = "military_aviation";
    static final String TEMPLATE = "aviation_relocation";

    public enum Leg {
        PREPARED, DEPARTURE, TRANSIT, ARRIVAL, PARKED;

        boolean precedes(Leg next) {
            return next.ordinal() == ordinal() + 1;
        }
    }

    public static final class Endpoint {
        public final String base;
        public final String marker;
        public final BlockPos position;
        public final String route;

        public Endpoint(String base, String marker, BlockPos position, String route) {
            this.base = identifier(base, false);
            this.marker = identifier(marker, false);
            this.position = Objects.requireNonNull(position, "position").toImmutable();
            this.route = identifier(route, true);
        }

        private static String identifier(String value, boolean optional) {
            if (value == null || value.length() > 96 || (!optional && value.trim().isEmpty())
                    || value.chars().anyMatch(Character::isISOControl)) {
                throw new IllegalArgumentException("Invalid native aviation marker or route identity");
            }
            return value;
        }

        private NBTTagCompound write() {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setString("Base", base);
            tag.setString("Marker", marker);
            tag.setInteger("X", position.getX());
            tag.setInteger("Y", position.getY());
            tag.setInteger("Z", position.getZ());
            tag.setString("Route", route);
            return tag;
        }

        private static Endpoint read(NBTTagCompound tag) {
            if (!tag.hasKey("Base", 8) || !tag.hasKey("Marker", 8) || !tag.hasKey("Route", 8)) {
                throw new IllegalArgumentException("Malformed native aviation endpoint");
            }
            return new Endpoint(tag.getString("Base"), tag.getString("Marker"),
                    new BlockPos(SimulationData.requireInt(tag, "X"), SimulationData.requireInt(tag, "Y"),
                            SimulationData.requireInt(tag, "Z")), tag.getString("Route"));
        }
    }

    public final UUID aircraft;
    public final UUID pilot;
    public final UUID destination;
    public final int cruiseY;
    public final Endpoint takeoff;
    public final Endpoint landing;
    public final Leg leg;
    public final Map<Integer, UUID> passengers;

    public AviationRelocation(UUID aircraft, UUID pilot, UUID destination, int cruiseY, Endpoint takeoff,
                              Endpoint landing) {
        this(aircraft, pilot, destination, cruiseY, takeoff, landing, Collections.emptyMap());
    }

    public AviationRelocation(UUID aircraft, UUID pilot, UUID destination, int cruiseY, Endpoint takeoff,
                              Endpoint landing, Map<Integer, UUID> passengers) {
        this(aircraft, pilot, destination, cruiseY, takeoff, landing, Leg.PREPARED, passengers);
    }

    private AviationRelocation(UUID aircraft, UUID pilot, UUID destination, int cruiseY, Endpoint takeoff,
                               Endpoint landing, Leg leg, Map<Integer, UUID> passengers) {
        this.aircraft = Objects.requireNonNull(aircraft, "aircraft");
        this.pilot = Objects.requireNonNull(pilot, "pilot");
        this.destination = Objects.requireNonNull(destination, "destination");
        this.takeoff = Objects.requireNonNull(takeoff, "takeoff");
        this.landing = Objects.requireNonNull(landing, "landing");
        this.leg = Objects.requireNonNull(leg, "leg");
        if (aircraft.equals(pilot) || takeoff.base.equals(landing.base)
                || cruiseY <= Math.max(takeoff.position.getY(), landing.position.getY())
                || takeoff.route.isEmpty() != landing.route.isEmpty()) {
            throw new IllegalArgumentException("Aviation relocation needs distinct bases and a valid flight level");
        }
        this.cruiseY = cruiseY;
        this.passengers = validatePassengers(aircraft, pilot, passengers);
    }

    private static Map<Integer, UUID> validatePassengers(UUID aircraft, UUID pilot, Map<Integer, UUID> seats) {
        if (seats.size() > 16) throw new IllegalArgumentException("An aviation operation can carry at most 16 passengers");
        Set<UUID> identities = new HashSet<>();
        identities.add(aircraft);
        identities.add(pilot);
        for (Map.Entry<Integer, UUID> row : seats.entrySet()) {
            if (row.getKey() < 1 || row.getKey() > 63 || row.getValue() == null || !identities.add(row.getValue())) {
                throw new IllegalArgumentException("Passenger identities and native seat numbers must be distinct");
            }
        }
        return Collections.unmodifiableMap(new TreeMap<>(seats));
    }

    AviationRelocation withLeg(Leg stage) {
        if (!leg.precedes(stage)) throw new IllegalArgumentException("Invalid next aviation flight activity");
        return new AviationRelocation(aircraft, pilot, destination, cruiseY, takeoff, landing, stage, passengers);
    }

    boolean matchesRequest(AviationRelocation request) {
        return aircraft.equals(request.aircraft) && pilot.equals(request.pilot)
                && destination.equals(request.destination) && cruiseY == request.cruiseY
                && passengers.equals(request.passengers)
                && takeoff.write().equals(request.takeoff.write()) && landing.write().equals(request.landing.write());
    }

    NBTTagCompound write() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setUniqueId("Aircraft", aircraft);
        tag.setUniqueId("Pilot", pilot);
        tag.setUniqueId("Destination", destination);
        tag.setInteger("CruiseY", cruiseY);
        tag.setTag("Takeoff", takeoff.write());
        tag.setTag("Landing", landing.write());
        tag.setString("Leg", leg.name());
        if (!passengers.isEmpty()) {
            NBTTagList seats = new NBTTagList();
            passengers.forEach((seat, id) -> {
                NBTTagCompound row = new NBTTagCompound();
                row.setInteger("Seat", seat);
                row.setUniqueId("Entity", id);
                seats.appendTag(row);
            });
            tag.setTag("Passengers", seats);
        }
        return tag;
    }

    static AviationRelocation read(NBTTagCompound tag) {
        if (!tag.hasKey("Takeoff", 10) || !tag.hasKey("Landing", 10) || !tag.hasKey("Leg", 8)) {
            throw new IllegalArgumentException("Malformed aviation relocation");
        }
        Map<Integer, UUID> passengers = new TreeMap<>();
        if (tag.hasKey("Passengers")) {
            NBTTagList seats = SimulationData.requireList(tag, "Passengers");
            if (seats.tagCount() > 16) throw new IllegalArgumentException("Too many aviation passengers");
            for (int i = 0; i < seats.tagCount(); i++) {
                NBTTagCompound row = seats.getCompoundTagAt(i);
                if (passengers.put(SimulationData.requireInt(row, "Seat"), SimulationData.requireUuid(row, "Entity"))
                        != null) throw new IllegalArgumentException("Duplicate aviation passenger seat");
            }
        }
        return new AviationRelocation(SimulationData.requireUuid(tag, "Aircraft"),
                SimulationData.requireUuid(tag, "Pilot"), SimulationData.requireUuid(tag, "Destination"),
                SimulationData.requireInt(tag, "CruiseY"), Endpoint.read(tag.getCompoundTag("Takeoff")),
                Endpoint.read(tag.getCompoundTag("Landing")), Leg.valueOf(tag.getString("Leg")), passengers);
    }
}
