package com.rdp.militarycore.integration;

import com.norwood.mcheli.aircraft.MCH_EntityAircraft;
import com.norwood.mcheli.wingman.block.MarkerType;
import com.norwood.mcheli.wingman.block.WingmanMarkerTileEntity;
import com.norwood.mcheli.wingman.config.WingmanConfig;
import com.norwood.mcheli.wingman.mission.AutonomousState;
import com.norwood.mcheli.wingman.mission.MissionOrder;
import com.norwood.mcheli.wingman.mission.MissionType;
import com.norwood.mcheli.wingman.mission.TaxiRoute;
import com.norwood.mcheli.wingman.registry.MarkerRegistry;
import com.norwood.mcheli.wingman.registry.TaxiRouteRegistry;
import com.norwood.mcheli.wingman.wingman.WingmanEntry;
import com.norwood.mcheli.wingman.wingman.WingmanRegistry;
import com.rdp.militarycore.simulation.AircraftProfile;
import com.rdp.militarycore.simulation.AviationRelocation;
import com.rdp.militarycore.simulation.SimulationData;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.Potion;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Adapter for the installed McHeliCE Wingman ferry path. It only owns the exact order it submitted. */
public final class McHeliRelocation extends WingmanEntry {
    private static final ResourceLocation CALL_OF_THE_HIVE = new ResourceLocation("srparasites", "coth");
    private static final int PARKING_SETTLE_TICKS = 40;
    private static final EnumSet<AutonomousState> ARRIVAL_PHASES = EnumSet.of(AutonomousState.VTOL_LAND,
            AutonomousState.DESCEND, AutonomousState.CIRCUIT_DOWNWIND, AutonomousState.CIRCUIT_BASE,
            AutonomousState.CIRCUIT_FINAL, AutonomousState.LANDING, AutonomousState.TAXI_IN);

    private final MCH_EntityAircraft aircraft;
    private final AviationRelocation flight;
    private final boolean rotorcraft;
    private AviationRelocation.Leg observed = AviationRelocation.Leg.PREPARED;
    private boolean landingAuthorized;
    private long parkingObservedAt = -1;
    private long progressTick;
    private Vec3d progressPosition;
    private AutonomousState progressPhase = AutonomousState.NONE;
    private int aircraftTick;
    private long aircraftTickObservedAt;
    private String failureReason;
    private List<Entity> disembarked;

    private McHeliRelocation(MCH_EntityAircraft aircraft, AviationRelocation flight, long now) {
        this.aircraft = aircraft;
        this.flight = flight;
        rotorcraft = flight.takeoff.route.isEmpty();
        progressTick = now;
        progressPosition = aircraft.getPositionVector();
        aircraftTick = aircraft.ticksExisted;
        aircraftTickObservedAt = now;
        assignedParkingId = flight.takeoff.marker;
        departureRouteId = flight.takeoff.route;
        attackMode = ATK_NONE;
        order = new MissionOrder();
        order.missionTypes.add(MissionType.FERRY);
        order.baseId = flight.takeoff.base;
        order.targetX = flight.landing.position.getX() + .5;
        order.targetZ = flight.landing.position.getZ() + .5;
        // The pinned Wingman VTOL state uses one field for both liftoff and cruise.
        // Give the rotorcraft a short vertical departure before requesting its route altitude.
        order.cruiseAlt = rotorcraft ? Math.min(flight.cruiseY, flight.takeoff.position.getY() + 8)
                : flight.cruiseY;
        if (rotorcraft) {
            autoState = AutonomousState.VTOL_TAKEOFF;
            autoTargetX = flight.takeoff.position.getX() + .5;
            autoTargetY = flight.takeoff.position.getY() + 1;
            autoTargetZ = flight.takeoff.position.getZ() + .5;
        }
    }

    public static String registerFacilityMarker(WorldServer world, SimulationData.Site site, BlockPos pos) {
        if (site.bounds.dimension != world.provider.getDimension() || !site.bounds.contains(pos)
                || !world.isBlockLoaded(pos, false)) {
            throw new IllegalArgumentException("Aviation marker must be loaded inside the selected facility");
        }
        TileEntity tile = world.getTileEntity(pos);
        if (!(tile instanceof WingmanMarkerTileEntity)) {
            throw new IllegalArgumentException("Select an installed native Wingman marker");
        }
        WingmanMarkerTileEntity wingman = (WingmanMarkerTileEntity) tile;
        String base = wingman.getBaseId();
        String id = wingman.getMarkerId();
        if (base.trim().isEmpty() || id.trim().isEmpty() || base.length() > 96 || id.length() > 96) {
            throw new IllegalArgumentException("Give the native marker bounded base and marker IDs");
        }
        MarkerRegistry.MarkerInfo prior = MarkerRegistry.findById(world, wingman.getMarkerType(), id, base);
        if (prior != null && !pos.equals(prior.pos)) {
            throw new IllegalArgumentException("This native base and marker ID already identify another position");
        }
        MarkerRegistry.register(world, pos, wingman);
        return "Registered " + wingman.getMarkerType() + " " + base + "/" + id;
    }

    public static AviationRelocation.Endpoint facility(WorldServer world, SimulationData.Site site,
                                                        AircraftProfile.Category category, String base,
                                                        String parking, String routeId) {
        boolean rotor = category == AircraftProfile.Category.HELICOPTER;
        MarkerType type = rotor ? MarkerType.HELIPAD : MarkerType.PARKING;
        MarkerRegistry.MarkerInfo marker = MarkerRegistry.findById(world, type, parking, base);
        if (!matchesLoadedMarker(world, site, marker)
                || (rotor && (!routeId.isEmpty() || MarkerRegistry.findAllByBase(world, base, type).size() != 1))) {
            throw new IllegalArgumentException("Load the registered aviation parking marker in the selected facility");
        }
        if (!rotor) verifyRunway(world, site, base, parking, routeId);
        return new AviationRelocation.Endpoint(base, parking, marker.pos, routeId);
    }

    private static void verifyRunway(WorldServer world, SimulationData.Site site, String base,
                                     String parking, String routeId) {
        TaxiRoute route = routeId.isEmpty() ? null : TaxiRouteRegistry.findById(world, routeId);
        if (route == null || !base.equals(route.baseId) || !parking.equals(route.parkingId)
                || !route.runwayId.equals(route.effectiveArrivalEntry())
                || !matchesLoadedMarker(world, site,
                        MarkerRegistry.findById(world, MarkerType.RUNWAY_A, route.runwayId, base))
                || !matchesLoadedMarker(world, site, route.runwayBId.isEmpty()
                        ? MarkerRegistry.findByBase(world, base, MarkerType.RUNWAY_B)
                        : MarkerRegistry.findById(world, MarkerType.RUNWAY_B, route.runwayBId, base))) {
            throw new IllegalArgumentException("Fixed-wing relocation needs a loaded paired runway and taxi route");
        }
        for (String waypoint : route.waypointIds) {
            if (!matchesLoadedMarker(world, site, MarkerRegistry.findById(world, MarkerType.WAYPOINT, waypoint, base))) {
                throw new IllegalArgumentException("Fixed-wing departure taxi waypoint is missing or unloaded");
            }
        }
        for (String waypoint : route.arrivalWaypointIds) {
            if (!matchesLoadedMarker(world, site, MarkerRegistry.findById(world, MarkerType.WAYPOINT, waypoint, base))) {
                throw new IllegalArgumentException("Fixed-wing arrival taxi waypoint is missing or unloaded");
            }
        }
    }

    private static boolean matchesLoadedMarker(WorldServer world, SimulationData.Site site,
                                                MarkerRegistry.MarkerInfo marker) {
        if (site == null || marker == null || site.bounds.dimension != world.provider.getDimension()
                || !site.bounds.contains(marker.pos) || !world.getWorldBorder().contains(marker.pos)
                || !world.isBlockLoaded(marker.pos, false)) return false;
        TileEntity tile = world.getTileEntity(marker.pos);
        if (!(tile instanceof WingmanMarkerTileEntity)) return false;
        WingmanMarkerTileEntity wingman = (WingmanMarkerTileEntity) tile;
        return wingman.getMarkerType() == marker.type && marker.id.equals(wingman.getMarkerId())
                && marker.baseId.equals(wingman.getBaseId());
    }

    public static void checkDeparture(Entity entity, AviationRelocation flight, SimulationData.Site origin,
                                       SimulationData.Site destination) {
        if (!(entity instanceof MCH_EntityAircraft) || !(entity.world instanceof WorldServer)
                || ParkedVehicleAccess.mcheliAssigned(entity)) {
            throw new IllegalArgumentException("Use a live independently enrolled McHeliCE aircraft");
        }
        MCH_EntityAircraft aircraft = (MCH_EntityAircraft) entity;
        WorldServer world = (WorldServer) aircraft.world;
        AircraftProfile profile = McHeliVehicleProvider.aircraftProfile(entity);
        Entity pilot = aircraft.getRiddenByEntity();
        if (WingmanConfig.forceChunkload) {
            throw new IllegalArgumentException("Relocation requires Wingman flight chunk forcing to be disabled");
        }
        if (world.playerEntities.isEmpty() && world.getPersistentChunks().isEmpty()) {
            throw new IllegalArgumentException("Relocation requires a world with active entity ticking");
        }
        if (profile == null || profile.uav || aircraft.isDestroyed() || pilot == null || pilot.isDead
                || pilot instanceof EntityPlayer || !flight.pilot.equals(pilot.getUniqueID())
                || aircraft.getMaxFuel() <= 0 || aircraft.isInfinityFuel(pilot, true)
                || aircraft.getFuel() < Math.max(1, (aircraft.getMaxFuel() + 4L) / 5L)
                || WingmanRegistry.get(aircraft.getUniqueID()) != null) {
            throw new IllegalArgumentException("The aircraft needs its enrolled pilot, finite fuel and vacant flight control");
        }
        if (!passengersMounted(aircraft, flight)) {
            throw new IllegalArgumentException("Each enrolled passenger must occupy the matching native seat");
        }
        if (pilotHasCallOfTheHive(pilot)) {
            throw new IllegalArgumentException("The enrolled pilot has the active Call of the Hive effect");
        }
        if (flight.cruiseY >= world.getActualHeight() - 4) {
            throw new IllegalArgumentException("Cruise height exceeds the operating dimension's flight ceiling");
        }
        if (!flight.takeoff.position.equals(facility(world, origin, profile.category, flight.takeoff.base,
                        flight.takeoff.marker, flight.takeoff.route).position)
                || !flight.landing.position.equals(facility(world, destination, profile.category, flight.landing.base,
                        flight.landing.marker, flight.landing.route).position)
                || !parked(aircraft, flight.takeoff.position)
                || flight.takeoff.position.distanceSq(flight.landing.position) > 1024L * 1024L) {
            throw new IllegalArgumentException("The validated departure, destination or loaded flight level changed");
        }
    }

    private static boolean pilotHasCallOfTheHive(Entity pilot) {
        Potion effect = ForgeRegistries.POTIONS.getValue(CALL_OF_THE_HIVE);
        return effect != null && pilot instanceof EntityLivingBase
                && "com.dhanantry.scapeandrunparasites.potion.PotionCOTH".equals(effect.getClass().getName())
                && ((EntityLivingBase) pilot).isPotionActive(effect);
    }

    private static boolean passengersMounted(MCH_EntityAircraft aircraft, AviationRelocation flight) {
        for (Map.Entry<Integer, UUID> seat : flight.passengers.entrySet()) {
            Entity passenger = aircraft.getEntityBySeatId(seat.getKey());
            if (passenger == null || passenger.isDead || passenger instanceof EntityPlayer
                    || !seat.getValue().equals(passenger.getUniqueID())) return false;
        }
        return true;
    }

    public static void verifyOriginRecovery(Entity entity, AviationRelocation flight, SimulationData.Site origin) {
        MCH_EntityAircraft aircraft = (MCH_EntityAircraft) entity;
        WorldServer world = (WorldServer) entity.world;
        AircraftProfile.Category category = flight.takeoff.route.isEmpty()
                ? AircraftProfile.Category.HELICOPTER : AircraftProfile.Category.FIXED_WING;
        if (aircraft.isDestroyed() || aircraft.getRiddenByEntity() instanceof EntityPlayer
                || WingmanRegistry.get(aircraft.getUniqueID()) != null
                || !flight.takeoff.position.equals(facility(world, origin, category, flight.takeoff.base,
                        flight.takeoff.marker, flight.takeoff.route).position)
                || !parked(aircraft, flight.takeoff.position)) {
            throw new IllegalArgumentException("Reconciliation requires the same aircraft parked at its origin");
        }
    }

    public static boolean parkedArrivalAfterRestart(Entity entity, AviationRelocation flight,
                                                     SimulationData.Site destination, List<Entity> passengers) {
        MCH_EntityAircraft aircraft = (MCH_EntityAircraft) entity;
        WorldServer world = (WorldServer) aircraft.world;
        Entity pilot = aircraft.getRiddenByEntity();
        AircraftProfile.Category category = flight.landing.route.isEmpty()
                ? AircraftProfile.Category.HELICOPTER : AircraftProfile.Category.FIXED_WING;
        if (aircraft.isDestroyed() || pilot == null || pilot.isDead || !flight.pilot.equals(pilot.getUniqueID())
                || WingmanRegistry.get(aircraft.getUniqueID()) != null || !parked(aircraft, flight.landing.position)
                || !matchesEndpoint(world, destination, category, flight.landing)) return false;
        return passengers.stream().allMatch(passenger -> !passenger.isDead && passenger.world == world
                && !aircraft.isMountedEntity(passenger) && destination.bounds.contains(passenger.getPosition()));
    }

    public static McHeliRelocation start(Entity entity, AviationRelocation flight, long now) {
        UUID id = entity.getUniqueID();
        synchronized (WingmanRegistry.class) {
            if (WingmanRegistry.get(id) != null) return null;
            McHeliRelocation entry = new McHeliRelocation((MCH_EntityAircraft) entity, flight, now);
            WingmanRegistry.put(id, entry);
            return entry;
        }
    }

    public String observe(Entity current, long now, SimulationData.Site destination) {
        if (failureReason != null) return failureReason;
        if (current != aircraft || aircraft.isDead || aircraft.isDestroyed()) return "aircraft_unavailable";
        Entity pilot = aircraft.getRiddenByEntity();
        if (pilot == null || pilot.isDead || !flight.pilot.equals(pilot.getUniqueID())) return "pilot_control_changed";
        if (disembarked == null && !passengersMounted(aircraft, flight)) return "passenger_seat_changed";
        WingmanEntry owner = WingmanRegistry.get(aircraft.getUniqueID());
        if (owner != this && (owner != null || order != null || autoState != AutonomousState.PARKED)) {
            return "movement_owner_changed";
        }
        if (!Double.isFinite(aircraft.posX) || !Double.isFinite(aircraft.posY) || !Double.isFinite(aircraft.posZ)
                || !Double.isFinite(aircraft.motionX) || !Double.isFinite(aircraft.motionY)
                || !Double.isFinite(aircraft.motionZ)) return "invalid_coordinates";
        if (order != null && !aircraft.canUseFuel(true)) return "fuel_exhausted";
        if (aircraft.ticksExisted != aircraftTick) {
            aircraftTick = aircraft.ticksExisted;
            aircraftTickObservedAt = now;
        }
        if (order != null && now - aircraftTickObservedAt >= 40) return "aircraft_tick_paused";
        WorldServer world = (WorldServer) aircraft.world;
        BlockPos projected = new BlockPos(aircraft.posX + aircraft.motionX * 20,
                aircraft.posY + aircraft.motionY * 20, aircraft.posZ + aircraft.motionZ * 20);
        if (projected.getY() < 0 || projected.getY() >= world.getActualHeight()
                || !world.getWorldBorder().contains(projected)
                || !world.isBlockLoaded(projected, false)) return "flight_segment_unavailable";
        Vec3d position = aircraft.getPositionVector();
        if (autoState == AutonomousState.CIRCUIT_FINAL) {
            // The first landing tick can run the native ground roll before its taxi handler refreshes these fields.
            taxiPreX = position.x;
            taxiPreZ = position.z;
        }
        if (autoState != progressPhase || position.squareDistanceTo(progressPosition) >= 1) {
            progressPosition = position;
            progressPhase = autoState;
            progressTick = now;
        }
        int progressLimit = autoState == AutonomousState.VTOL_TAKEOFF ? 480 : 240;
        if (order != null && now - progressTick >= progressLimit) return "flight_stalled";
        if (observed == AviationRelocation.Leg.PREPARED
                && aircraft.posY > flight.takeoff.position.getY() + (rotorcraft ? 2 : 3)) {
            observed = AviationRelocation.Leg.DEPARTURE;
        }
        if (observed == AviationRelocation.Leg.DEPARTURE
                && (autoState == AutonomousState.TRANSIT_TO || autoState == AutonomousState.ON_STATION)) {
            if (order != null) order.cruiseAlt = flight.cruiseY;
            observed = AviationRelocation.Leg.TRANSIT;
        }
        if (autoState == AutonomousState.ON_STATION && observed == AviationRelocation.Leg.TRANSIT && !landingAuthorized) {
            if (!prepareArrival(world, destination)) return "destination_marker_changed";
        }
        if (landingAuthorized && ARRIVAL_PHASES.contains(autoState)) observed = AviationRelocation.Leg.ARRIVAL;
        if (order == null) {
            if ((observed != AviationRelocation.Leg.ARRIVAL && observed != AviationRelocation.Leg.PARKED)
                    || autoState != AutonomousState.PARKED) {
                return "native_arrival_unverified";
            }
            if (!destinationMarkerMatches(world, destination)) return "destination_marker_changed";
            if (parkingObservedAt < 0) parkingObservedAt = now;
            if (!parked(aircraft, flight.landing.position)) {
                return observed == AviationRelocation.Leg.ARRIVAL && now - parkingObservedAt < PARKING_SETTLE_TICKS
                        ? null : "native_arrival_unverified";
            }
            if (!verifyDisembarkation(destination)) return "passenger_arrival_unverified";
            observed = AviationRelocation.Leg.PARKED;
        }
        return null;
    }

    private boolean verifyDisembarkation(SimulationData.Site destination) {
        if (flight.passengers.isEmpty()) return true;
        if (disembarked == null) {
            disembarked = new ArrayList<>(flight.passengers.size());
            for (Integer seat : flight.passengers.keySet()) {
                disembarked.add(aircraft.getEntityBySeatId(seat));
            }
            disembarked.forEach(Entity::dismountRidingEntity);
        }
        for (Entity passenger : disembarked) {
            if (passenger.isDead || passenger.world != aircraft.world || aircraft.isMountedEntity(passenger)
                    || !destination.bounds.contains(passenger.getPosition())) return false;
        }
        return true;
    }

    private static boolean matchesEndpoint(WorldServer world, SimulationData.Site site,
                                           AircraftProfile.Category category, AviationRelocation.Endpoint expected) {
        if (site == null) return false;
        try {
            return expected.position.equals(facility(world, site, category, expected.base, expected.marker,
                    expected.route).position);
        } catch (IllegalArgumentException unavailable) {
            return false;
        }
    }

    private boolean destinationMarkerMatches(WorldServer world, SimulationData.Site destination) {
        AircraftProfile.Category category = rotorcraft
                ? AircraftProfile.Category.HELICOPTER : AircraftProfile.Category.FIXED_WING;
        return matchesEndpoint(world, destination, category, flight.landing);
    }

    private boolean prepareArrival(WorldServer world, SimulationData.Site destination) {
        if (!destinationMarkerMatches(world, destination)) return false;
        order.baseId = flight.landing.base;
        order.arrivalRouteId = flight.landing.route;
        assignedParkingId = flight.landing.marker;
        departureRouteId = flight.landing.route;
        autoState = AutonomousState.RTB;
        missionNodeTimer = 0;
        landingAuthorized = true;
        return true;
    }

    public void relinquishToPlayer(Entity mount) {
        if (mount == aircraft) stop("pilot_control_changed");
    }

    public AviationRelocation.Leg observed() {
        return observed;
    }

    public String flightState() {
        return autoState + " position=" + aircraft.getPositionVector() + " throttle=" + aircraft.getCurrentThrottle()
                + " syncedThrottle=" + aircraft.getThrottle() + " hovering=" + aircraft.isHovering()
                + " fuel=" + aircraft.getFuel() + " onGround=" + aircraft.onGround
                + " motion=" + new Vec3d(aircraft.motionX, aircraft.motionY, aircraft.motionZ)
                + " entityTicks=" + aircraft.ticksExisted;
    }

    public void stop(String reason) {
        if (failureReason == null) failureReason = reason;
        release();
    }

    public void release() {
        UUID id = aircraft.getUniqueID();
        synchronized (WingmanRegistry.class) {
            if (WingmanRegistry.get(id) != this) return;
            WingmanRegistry.remove(id);
        }
        if (!(aircraft.getRiddenByEntity() instanceof EntityPlayer)) {
            aircraft.throttleUp = false;
            aircraft.throttleDown = false;
        }
    }

    private static boolean parked(MCH_EntityAircraft aircraft, BlockPos marker) {
        return Math.hypot(aircraft.posX - marker.getX() - .5, aircraft.posZ - marker.getZ() - .5) < 2.5
                && Math.abs(aircraft.posY - marker.getY()) < 2.0
                && Math.hypot(aircraft.motionX, aircraft.motionZ) < .15 && Math.abs(aircraft.motionY) < .12
                && (aircraft.onGround || !aircraft.world.getCollisionBoxes(aircraft,
                        aircraft.getEntityBoundingBox().offset(0, -.25, 0)).isEmpty());
    }
}
