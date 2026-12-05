package com.rdp.militarycore.integration;

import com.norwood.mcheli.aircraft.MCH_EntityAircraft;
import com.norwood.mcheli.aircraft.MCH_EntitySeat;
import com.norwood.mcheli.aircraft.MCH_SeatInfo;
import com.norwood.mcheli.tank.MCH_EntityTank;
import com.rdp.militarycore.ai.squad.SquadRecord;
import com.rdp.militarycore.simulation.EventExecution;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import com.rdp.militarycore.simulation.TransportAssignment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Ground transport uses native McHeli seats and the existing site tank controller. */
public final class McHeliTransport {
    private static final Logger LOGGER = LogManager.getLogger("RDPMilitaryCore/Transport");
    private static final String ASSIGNMENT = ParkedVehicleAccess.MCHELI_ASSIGNMENT;
    private static final String EVENT = "TransportEvent";
    private static final String STAGE = "TransportStage";
    private static final String RESULT = "TransportResult";
    private static final String BLOCKED = "TransportBlockedSince";
    private static final int PICKUP_RADIUS = 8;

    private McHeliTransport() {}

    static boolean readyForReservation(MCH_EntityTank vehicle) {
        NBTTagCompound state = vehicle.getEntityData().getCompoundTag(ASSIGNMENT);
        if (!state.hasUniqueId(EVENT)) return true;
        SimulationRuntime runtime = McHeliGround.runtime(vehicle);
        // Keep active carriers visible to the scheduler for contention diagnostics. A finished carrier
        // must release its mounted passengers before a new reservation can replace the native state.
        return runtime != null && runtime.isLoaded()
                && assigned(vehicle, runtime.data().getEventExecution(state.getUniqueId(EVENT)));
    }

    public static TransportAssignment plan(Entity entity, SquadRecord squad, int minimumPassengers,
                                           SimulationRuntime runtime, SimulationData.Site home) {
        MCH_EntityTank vehicle = (MCH_EntityTank) entity;
        BlockPos pad = BlockPos.fromLong(vehicle.getEntityData().getCompoundTag(ASSIGNMENT).getLong("Pad"));
        BlockPos post = BlockPos.fromLong(vehicle.getEntityData().getCompoundTag(ASSIGNMENT).getLong("Post"));
        if (pad.equals(post) || pad.getY() != post.getY() || !home.bounds.contains(post)) return null;
        Map<Integer, UUID> seats = new LinkedHashMap<>();
        Set<UUID> waiting = new LinkedHashSet<>();
        for (UUID id : squad.members) {
            Entity passenger = ((WorldServer) vehicle.world).getEntityFromUuid(id);
            if (!readyAtPickup(runtime, home, squad.id, passenger, pad)) continue;
            int seat = freeSeat(vehicle, passenger, seats);
            if (seat == 0) waiting.add(id);
            else seats.put(seat, id);
        }
        return seats.size() < minimumPassengers ? null
                : new TransportAssignment(squad.id, vehicle.getRiddenByEntity().getUniqueID(), seats, waiting);
    }

    private static int freeSeat(MCH_EntityTank vehicle, Entity passenger, Map<Integer, UUID> planned) {
        for (int index = 1; index < Math.min(vehicle.getAcInfo().getNumSeat(), SquadRecord.MAX_MEMBERS); index++) {
            if (!isPassengerSeat(vehicle, index) || planned.containsKey(index)
                    || vehicle.getEntityBySeatId(index) != null || !vehicle.canRideSeatOrRack(index, passenger)) continue;
            int proposed = index;
            if (vehicle.getAcInfo().exclusionSeatList.stream().anyMatch(group -> {
                java.util.List<Integer> mutuallyExclusive = java.util.Arrays.asList(group);
                return mutuallyExclusive.contains(proposed) && planned.keySet().stream().anyMatch(mutuallyExclusive::contains);
            })) continue;
            return index;
        }
        return 0;
    }

    private static boolean isPassengerSeat(MCH_EntityAircraft vehicle, int index) {
        MCH_SeatInfo info = vehicle.getSeatInfo(index);
        Entity seat = vehicle.getSeat(index - 1);
        return info != null && !info.gunner && !info.switchgunner && seat != null && !seat.isDead;
    }

    private static boolean readyAtPickup(SimulationRuntime runtime, SimulationData.Site home, UUID squad,
                                         Entity passenger, BlockPos pad) {
        return passenger instanceof EntityLiving && passenger.isEntityAlive() && !passenger.isRiding()
                && passenger.getDistanceSqToCenter(pad) <= PICKUP_RADIUS * PICKUP_RADIUS
                && home.bounds.contains(passenger.getPosition()) && runtime.activeAsset(passenger) != null
                && runtime.data().groundPassengerEligible(squad, passenger.getUniqueID());
    }

    public static void start(Entity entity, EventExecution event) {
        NBTTagCompound state = entity.getEntityData().getCompoundTag(ASSIGNMENT);
        state.setUniqueId(EVENT, event.id);
        state.setString(STAGE, "PICKUP");
        state.removeTag(RESULT);
        state.removeTag(BLOCKED);
        LOGGER.info("Transport {} carrier={} pilot={} squad={} reservedSeats={} leftAtPickup={}", event.id,
                entity.getUniqueID(), event.transport.pilot, event.transport.squad, event.transport.seats,
                event.transport.waiting);
    }

    static boolean permits(MCH_EntityTank vehicle, MCH_EntitySeat seat, Entity passenger) {
        SimulationRuntime runtime = McHeliGround.runtime(vehicle);
        NBTTagCompound state = vehicle.getEntityData().getCompoundTag(ASSIGNMENT);
        if (runtime == null || !runtime.isLoaded() || !state.hasUniqueId(EVENT) || passenger.world != vehicle.world) return false;
        EventExecution event = runtime.data().getEventExecution(state.getUniqueId(EVENT));
        return assigned(vehicle, event) && !"RETURN".equals(state.getString(STAGE))
                && passenger.getUniqueID().equals(event.transport.seats.get(seat.seatID + 1));
    }

    private static boolean assigned(MCH_EntityTank vehicle, EventExecution event) {
        return event != null && !event.phase.terminal() && event.transport != null
                && ("entity/" + vehicle.getUniqueID()).equals(event.assignedLauncher);
    }

    static void control(MCH_EntityTank vehicle, NBTTagCompound state, SimulationData.Site home) {
        if (!state.hasUniqueId(EVENT)) {
            McHeliGround.stop(vehicle, state, "PARKED");
            return;
        }
        SimulationRuntime runtime = McHeliGround.runtime(vehicle);
        if (runtime == null || !runtime.isLoaded()) return;
        EventExecution event = runtime.data().getEventExecution(state.getUniqueId(EVENT));
        if (!assigned(vehicle, event)) {
            release(vehicle, state, event);
            return;
        }
        if (!state.getString(RESULT).isEmpty()) return;
        WorldServer world = (WorldServer) vehicle.world;
        // Native seat entities and the saved asset registry can become available after the carrier.
        if (world.getMinecraftServer().getTickCounter() < 100 || vehicle.ticksExisted < 40) return;
        SquadRecord squad = runtime.data().getSquad(event.transport.squad);
        if (home == null || !event.supplySite.equals(home.id) || squad == null
                || squad.order != SquadRecord.Order.ROUTINE || !runtime.data().squadCanOperate(squad)) {
            fail(vehicle, state, "transport_authority_lost");
            return;
        }
        if (vehicle.getRiddenByEntity() == null
                || !event.transport.pilot.equals(vehicle.getRiddenByEntity().getUniqueID())) {
            fail(vehicle, state, "transport_pilot_changed");
            return;
        }
        String stage = state.getString(STAGE);
        boolean delivery = "DELIVERY".equals(stage);
        BlockPos pad = BlockPos.fromLong(state.getLong("Pad"));
        if (delivery && !allMounted(vehicle, event)) {
            fail(vehicle, state, "transport_passenger_lost");
            return;
        }
        McHeliGround.drive(vehicle, state, home, delivery);
        switch (state.getString("State")) {
            case "PARKED":
                if ("RETURN".equals(stage)) {
                    state.setString(RESULT, "returned");
                    LOGGER.info("Transport {} returned carrier={} pad={}", event.id, vehicle.getUniqueID(), pad);
                } else if (board(vehicle, event, runtime, home, pad)) {
                    state.setString(STAGE, "DELIVERY");
                } else {
                    fail(vehicle, state, "transport_pickup_unavailable");
                }
                break;
            case "AT_FRONTLINE":
                if (unload(vehicle, state, event, home, pad)) state.setString(STAGE, "RETURN");
                else fail(vehicle, state, "transport_dropoff_unavailable");
                break;
            case "NO_CREW_OR_FUEL":
                fail(vehicle, state, "transport_crew_or_fuel_lost");
                break;
            case "ROUTE_BLOCKED":
                long now = world.getTotalWorldTime();
                if (!state.hasKey(BLOCKED, 4)) state.setLong(BLOCKED, now);
                if (now - state.getLong(BLOCKED) >= 100) fail(vehicle, state, "transport_route_blocked");
                return;
            default:
                break;
        }
        state.removeTag(BLOCKED);
    }

    private static boolean board(MCH_EntityTank vehicle, EventExecution event, SimulationRuntime runtime,
                                 SimulationData.Site home, BlockPos pad) {
        for (Map.Entry<Integer, UUID> entry : event.transport.seats.entrySet()) {
            int index = entry.getKey();
            Entity passenger = ((WorldServer) vehicle.world).getEntityFromUuid(entry.getValue());
            if (passenger != null && passenger == vehicle.getEntityBySeatId(index)) continue;
            if (!readyAtPickup(runtime, home, event.transport.squad, passenger, pad)
                    || !isPassengerSeat(vehicle, index) || vehicle.getEntityBySeatId(index) != null
                    || !vehicle.canRideSeatOrRack(index, passenger)
                    || !passenger.startRiding(vehicle.getSeat(index - 1), true)) return false;
            LOGGER.info("Transport {} boarded {} nativeSeat={} carrier={}", event.id, entry.getValue(),
                    index, vehicle.getUniqueID());
        }
        return allMounted(vehicle, event);
    }

    private static boolean allMounted(MCH_EntityTank vehicle, EventExecution event) {
        return event.transport.seats.entrySet().stream().allMatch(entry -> {
            Entity passenger = vehicle.getEntityBySeatId(entry.getKey());
            return passenger != null && passenger.isEntityAlive() && entry.getValue().equals(passenger.getUniqueID());
        });
    }

    static boolean clearOfCollisions(WorldServer world, MCH_EntityTank vehicle, AxisAlignedBB footprint) {
        if (!world.getCollisionBoxes(null, footprint).isEmpty()) return false;
        // The provider attaches seat entities outside Minecraft's riding chain. Vanilla collision
        // queries can include those seats and their riders in the carrier's own swept footprint.
        for (Entity entity : world.getEntitiesWithinAABBExcludingEntity(vehicle, footprint.grow(.25))) {
            if (vehicle == McHeliGround.mountedVehicle(entity) || vehicle.isMountedEntity(entity)) continue;
            AxisAlignedBB nativeBox = entity.getCollisionBoundingBox();
            AxisAlignedBB vehicleBox = vehicle.getCollisionBox(entity);
            if (nativeBox != null && footprint.intersects(nativeBox)
                    || vehicleBox != null && footprint.intersects(vehicleBox)) return false;
        }
        return true;
    }

    private static boolean unload(MCH_EntityTank vehicle, NBTTagCompound state, EventExecution event,
                                   SimulationData.Site home, BlockPos pad) {
        BlockPos post = BlockPos.fromLong(state.getLong("Post"));
        boolean lateralX = Math.abs(post.getZ() - pad.getZ()) >= Math.abs(post.getX() - pad.getX());
        Map<Entity, BlockPos> destinations = new LinkedHashMap<>();
        for (Integer seat : event.transport.seats.keySet()) {
            Entity passenger = vehicle.getEntityBySeatId(seat);
            BlockPos destination = unloadPosition(vehicle, passenger, home, post, lateralX, destinations);
            if (destination == null) return false;
            destinations.put(passenger, destination);
        }
        destinations.forEach((passenger, pos) -> {
            vehicle.unmountEntityFromSeat(passenger);
            if (!passenger.isRiding()) {
                passenger.setPositionAndUpdate(pos.getX() + .5, pos.getY(), pos.getZ() + .5);
                LOGGER.info("Transport {} unloaded {} at {} from {}", event.id, passenger.getUniqueID(),
                        pos, vehicle.getUniqueID());
            }
        });
        return destinations.keySet().stream().noneMatch(Entity::isRiding);
    }

    private static BlockPos unloadPosition(MCH_EntityTank vehicle, Entity passenger, SimulationData.Site home,
                                           BlockPos post, boolean lateralX, Map<Entity, BlockPos> destinations) {
        WorldServer world = (WorldServer) vehicle.world;
        for (int side = 3; side <= 6; side++) {
            for (int along = -2; along <= 2; along++) {
                for (int sign : new int[]{1, -1}) {
                    BlockPos pos = post.add(lateralX ? sign * side : along, 0, lateralX ? along : sign * side);
                    if (destinations.containsValue(pos) || !home.bounds.contains(pos.up())
                            || !home.bounds.contains(pos.down()) || !world.isBlockLoaded(pos, false)) continue;
                    AxisAlignedBB box = passenger.getEntityBoundingBox().offset(pos.getX() + .5 - passenger.posX,
                            pos.getY() - passenger.posY, pos.getZ() + .5 - passenger.posZ);
                    if (!box.intersects(vehicle.getEntityBoundingBox()) && world.checkNoEntityCollision(box, passenger)
                            && world.getCollisionBoxes(passenger, box).isEmpty() && !world.containsAnyLiquid(box)
                            && world.getBlockState(pos.down()).isSideSolid(world, pos.down(), EnumFacing.UP)) return pos;
                }
            }
        }
        return null;
    }

    private static void fail(MCH_EntityTank vehicle, NBTTagCompound state, String reason) {
        state.setString(RESULT, reason);
        McHeliGround.stop(vehicle, state, "TRANSPORT_STOPPED");
    }

    private static void release(MCH_EntityTank vehicle, NBTTagCompound state, EventExecution event) {
        for (int seat = 1; seat <= vehicle.getSeatNum(); seat++) {
            Entity passenger = vehicle.getEntityBySeatId(seat);
            if (passenger instanceof EntityLiving && !McHeliGround.crew(passenger)) {
                vehicle.unmountEntityFromSeat(passenger);
            }
        }
        if (event != null) LOGGER.info("Transport {} released carrier={} result={}", event.id,
                vehicle.getUniqueID(), state.getString(RESULT));
        state.removeTag(EVENT + "Most");
        state.removeTag(EVENT + "Least");
        McHeliGround.stop(vehicle, state, "TRANSPORT_RELEASED");
    }

    public static String result(Entity entity, UUID event) {
        if (!(entity instanceof MCH_EntityTank)) return "";
        NBTTagCompound state = entity.getEntityData().getCompoundTag(ASSIGNMENT);
        if (!event.equals(state.getUniqueId(EVENT))) return "";
        return ((MCH_EntityTank) entity).isDestroyed() ? "transport_vehicle_destroyed" : state.getString(RESULT);
    }

    static String status(MCH_EntityAircraft vehicle, NBTTagCompound state) {
        Map<Integer, UUID> mounted = new LinkedHashMap<>();
        for (int seat = 1; seat <= vehicle.getSeatNum(); seat++) {
            Entity passenger = vehicle.getEntityBySeatId(seat);
            if (passenger != null) mounted.put(seat, passenger.getUniqueID());
        }
        return " transportStage=" + state.getString(STAGE) + " transportResult=" + state.getString(RESULT)
                + " mountedSeats=" + mounted;
    }
}
