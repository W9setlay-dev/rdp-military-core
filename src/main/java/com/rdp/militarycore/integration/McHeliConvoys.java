package com.rdp.militarycore.integration;

import com.norwood.mcheli.tank.MCH_EntityTank;
import com.norwood.mcheli.aircraft.MCH_EntityAircraft;
import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.simulation.*;
import com.rdp.militarycore.warfare.*;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.*;
import net.minecraft.world.WorldServer;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/** Native finite-fuel tank-chassis convoy control. Existing vehicles and pilots are leased, never created. */
public final class McHeliConvoys {
    private static final String MEMBER = ConvoyActor.MEMBER_TAG;
    private static final Set<UUID> WRITING = new HashSet<>();
    private McHeliConvoys() {}
    public static boolean assigned(Entity entity) { return entity.getEntityData().hasKey(MEMBER, 10); }
    static boolean awaitingRestoration(MCH_EntityAircraft vehicle) {
        FactionCore core = FactionCore.INSTANCE;
        if (!(vehicle instanceof MCH_EntityTank) || assigned(vehicle) || core == null || core.getSimulation() == null
                || !core.getSimulation().data().convoyMemberReserved(vehicle.getUniqueID())) return false;
        McHeliGround.stop(vehicle, vehicle.getEntityData().getCompoundTag(ParkedVehicleAccess.MCHELI_ASSIGNMENT), "CONVOY_RESTORE_REQUIRED");
        return true;
    }
    public static CompletableFuture<String> start(WorldServer world, UUID request, UUID destinationId, int units,
                                                  LinkedHashMap<UUID, ConvoyActor.Role> members) {
        FactionCore core = FactionCore.INSTANCE; SimulationRuntime runtime = core.getSimulation();
        if (!world.getMinecraftServer().isCallingFromMinecraftThread() || !McHeliVehicleProvider.isVerified() || core.warfare() == null) throw new IllegalArgumentException("Verified native convoy controller unavailable");
        UUID commander = members.entrySet().stream().filter(e -> e.getValue() == ConvoyActor.Role.COMMAND).map(Map.Entry::getKey).findFirst().orElseThrow(() -> new IllegalArgumentException("Command vehicle required"));
        Entity command = world.getEntityFromUuid(commander); SimulationData.Asset commandAsset = command == null ? null : runtime.activeAsset(command);
        SimulationData.Site origin = commandAsset == null ? null : runtime.data().getSite(commandAsset.siteId), destination = runtime.data().getSite(destinationId);
        if (origin == null || destination == null || origin.bounds.dimension != world.provider.getDimension() || destination.bounds.dimension != world.provider.getDimension()
                || !origin.owner.equals(destination.owner) || !runtime.data().canUseSite(origin.id) || !runtime.data().canUseSite(destination.id)
                || !runtime.data().serviceAvailable(origin.id) || !runtime.data().serviceAvailable(destination.id)) throw new IllegalArgumentException("Choose two operating faction sites in this dimension");
        if (com.rdp.militarycore.world.EscalationTracker.get(world).factionTier(origin.owner) < 1) throw new IllegalArgumentException("Convoys require faction tier 1");
        if (runtime.data().getOperation(SimulationData.convoyOperation(request)) != null) throw new IllegalArgumentException("Convoy request already exists; inspect its original command vehicle");
        List<MCH_EntityTank> vehicles = new ArrayList<>();
        for (UUID id : members.keySet()) {
            Entity entity = world.getEntityFromUuid(id);
            if (!(entity instanceof MCH_EntityTank) || !ready((MCH_EntityTank)entity, runtime, origin) || !entity.onGround
                    || ((MCH_EntityTank)entity).getCurrentThrottle() > .01 || assigned(entity)
                    || runtime.data().eventLauncherReserved("entity/" + id) || reservedMember(runtime.data(), id) || entity.getDistanceSq(command) > 48 * 48
                    || !origin.bounds.contains(entity.getPosition())) throw new IllegalArgumentException("Each member must be an unreserved parked enrolled native tank-chassis vehicle with finite fuel and its original pilot at the origin");
            NBTTagCompound assignment = entity.getEntityData().getCompoundTag(ParkedVehicleAccess.MCHELI_ASSIGNMENT);
            if (!"FRONTLINE".equals(assignment.getString("Duty")) || assignment.hasUniqueId("PatrolEvent")) throw new IllegalArgumentException("Convoy members require idle FRONTLINE duty");
            vehicles.add((MCH_EntityTank)entity);
        }
        BlockPos pickup = command.getPosition(), drop = arrival(world, destination, pickup);
        LostCitiesHighways.Result highway = LostCitiesHighways.route(world, pickup, drop);
        List<BlockPos> route = new ArrayList<>(); route.add(pickup);
        if (highway.state == LostCitiesHighways.State.READY) route.addAll(highway.waypoints);
        else if (pickup.distanceSq(drop) > 64 * 64) throw new IllegalArgumentException("Loaded highway route held: " + highway.state);
        route.add(drop);
        long now = world.getMinecraftServer().getWorld(0).getTotalWorldTime();
        ConvoyActor convoy = new ConvoyActor(request, origin.id, destination.id, origin.owner, world.provider.getDimension(), units, now, pickup, drop, members, route);
        BlockPos homeRally = arrival(world, origin, drop);
        for (int index = 0; index < members.size(); index++) {
            for (boolean returning : new boolean[]{false, true}) {
                BlockPos parking = convoy.parkingPosition(returning ? homeRally : drop, returning, index);
                SimulationData.Site station = returning ? origin : destination;
                if (!station.bounds.contains(parking) || !world.isBlockLoaded(parking, false)
                        || !world.getBlockState(parking.down()).isSideSolid(world, parking.down(), EnumFacing.UP)
                        || !world.isAirBlock(parking) || !world.isAirBlock(parking.up()) || !world.isAirBlock(parking.up(2)))
                    throw new IllegalArgumentException("Loaded destination and home roads must fit the entire convoy parking column");
            }
        }
        if (!core.warfare().admit(world, "convoy/" + request, origin.owner, convoy.dimension, MissionBudget.Category.OTHER)) throw new IllegalArgumentException("Shared faction operation capacity is full");
        // Publish the prepared composition before the durable debit. An interrupted write holds the same UUIDs.
        command.getEntityData().setTag(ConvoyActor.TAG, convoy.write());
        for (MCH_EntityTank vehicle : vehicles) {
            NBTTagCompound lease = new NBTTagCompound(); lease.setUniqueId("Id", request); lease.setUniqueId("Command", commander); lease.setString("Revision", convoy.revision());
            vehicle.getEntityData().setTag(MEMBER, lease); McHeliGround.stop(vehicle, vehicle.getEntityData().getCompoundTag(ParkedVehicleAccess.MCHELI_ASSIGNMENT), "CONVOY_ASSEMBLING");
        }
        WRITING.add(request);
        return runtime.submit(() -> runtime.data().reserveConvoyCargo(convoy))
                .handle((receipt, failure) -> { WRITING.remove(request);
                    if (failure != null) return "Convoy held for reconciliation: " + failure.getMessage();
                    return "Convoy " + request + " reserved " + units + " cargo; command=" + commander;
                });
    }
    public static String status(Entity command) {
        if (!command.getEntityData().hasKey(ConvoyActor.TAG, 10)) throw new IllegalArgumentException("This entity has no convoy journal");
        ConvoyActor convoy = ConvoyActor.read(command.getEntityData().getCompoundTag(ConvoyActor.TAG));
        return convoy.id + " " + convoy.phase + " " + convoy.reason + " cargo=" + convoy.units + " members=" + convoy.members.size() + " waypoint=" + convoy.cursor + "/" + convoy.route.size();
    }

    /** Reattach an interrupted entity journal to its original loaded bodies. Never creates bodies or changes stock. */
    public static String restore(WorldServer world, UUID request) {
        FactionCore core = FactionCore.INSTANCE; SimulationRuntime runtime = core.getSimulation();
        if (!world.getMinecraftServer().isCallingFromMinecraftThread() || !McHeliVehicleProvider.isVerified() || WRITING.contains(request)) throw new IllegalArgumentException("Convoy restoration unavailable while writing or outside its native server");
        OperationRecord receipt = runtime.data().getOperation(SimulationData.convoyOperation(request));
        ConvoyActor original = receipt == null ? null : receipt.convoy;
        OperationRecord recovery = runtime.data().getOperation(SimulationData.convoyRecoveryOperation(request));
        if (original == null || original.dimension != world.provider.getDimension() || !authorized(runtime, original)
                || receipt.phase.isTerminal() && (recovery == null || recovery.phase.isTerminal())) throw new IllegalArgumentException("No active original convoy journal with current site authority in this dimension");
        List<MCH_EntityTank> vehicles = new ArrayList<>();
        for (UUID id : original.members.keySet()) {
            Entity entity = world.getEntityFromUuid(id);
            if (!(entity instanceof MCH_EntityTank) || !ready((MCH_EntityTank)entity, runtime, runtime.data().getSite(original.origin))
                    || !entity.onGround || ((MCH_EntityTank)entity).getCurrentThrottle() > .01) throw new IllegalArgumentException("Every original member must be loaded, intact, parked and retain its authorized crew");
            NBTTagCompound lease = entity.getEntityData().getCompoundTag(MEMBER);
            if (entity.getEntityData().hasKey(MEMBER) && (!lease.hasUniqueId("Id") || !request.equals(lease.getUniqueId("Id"))
                    || !original.command.equals(lease.getUniqueId("Command")) || !original.revision().equals(lease.getString("Revision")))) throw new IllegalArgumentException("Original member has a conflicting lease");
            if (reservedByOther(runtime.data(), id, request)) throw new IllegalArgumentException("Original member is reserved by another convoy");
            vehicles.add((MCH_EntityTank)entity);
        }
        Entity command = world.getEntityFromUuid(original.command);
        ConvoyActor convoy = original;
        if (command.getEntityData().hasKey(ConvoyActor.TAG)) {
            convoy = ConvoyActor.read(command.getEntityData().getCompoundTag(ConvoyActor.TAG));
            if (!convoy.revision().equals(original.revision()) || !convoy.route.equals(original.route) || convoy.terminal()) throw new IllegalArgumentException("Command journal conflicts with its original reservation");
        }
        int cursor = convoy.cursor;
        if (convoy == original) cursor = original.restoredCursor(command.getPosition());
        // Keep restored movement paused until the operator explicitly resumes it.
        save(command, convoy.advance(ConvoyActor.Phase.HALT, cursor, clock(command), "operator_halt"));
        for (MCH_EntityTank vehicle : vehicles) {
            NBTTagCompound lease = new NBTTagCompound(); lease.setUniqueId("Id", request); lease.setUniqueId("Command", original.command); lease.setString("Revision", original.revision());
            vehicle.getEntityData().setTag(MEMBER, lease); McHeliGround.stop(vehicle, vehicle.getEntityData().getCompoundTag(ParkedVehicleAccess.MCHELI_ASSIGNMENT), "CONVOY_HOLD");
        }
        return "Original convoy restored and halted: " + status(command);
    }

    private static boolean reservedMember(SimulationData data, UUID member) { return data.convoyMemberReserved(member); }
    private static boolean reservedByOther(SimulationData data, UUID member, UUID excluding) {
        for (OperationRecord operation : data.getOperations()) {
            if (operation.convoy == null || operation.sourceId.equals(excluding) || !operation.convoy.members.containsKey(member)) continue;
            OperationRecord recovery = data.getOperation(SimulationData.convoyRecoveryOperation(operation.sourceId));
            if (!operation.phase.isTerminal() || recovery != null && !recovery.phase.isTerminal()) return true;
        }
        return false;
    }
    static SimulationData.Site combatHome(MCH_EntityAircraft aircraft) {
        if (!(aircraft instanceof MCH_EntityTank)) return null;
        MCH_EntityTank vehicle = (MCH_EntityTank)aircraft;
        if (!assigned(vehicle) || !(vehicle.world instanceof WorldServer)) return null;
        WorldServer world = (WorldServer)vehicle.world; FactionCore core = FactionCore.INSTANCE;
        if (core == null || core.warfare() == null || core.getSimulation() == null || !world.getMinecraftServer().isCallingFromMinecraftThread()) return null;
        NBTTagCompound lease = vehicle.getEntityData().getCompoundTag(MEMBER);
        Entity command = lease.hasUniqueId("Command") ? world.getEntityFromUuid(lease.getUniqueId("Command")) : null;
        if (command == null || !command.isEntityAlive() || command.getDistanceSq(vehicle) > 128 * 128 || !command.getEntityData().hasKey(ConvoyActor.TAG, 10)) return null;
        try {
            ConvoyActor convoy = ConvoyActor.read(command.getEntityData().getCompoundTag(ConvoyActor.TAG));
            SimulationRuntime runtime = core.getSimulation(); SimulationData.Site home = runtime.data().getSite(convoy.origin);
            OperationRecord operation = runtime.data().getOperation(SimulationData.convoyOperation(convoy.id));
            if (operation != null && operation.phase.isTerminal()) operation = runtime.data().getOperation(SimulationData.convoyRecoveryOperation(convoy.id));
            if (!convoy.command.equals(command.getUniqueID()) || !convoy.id.equals(lease.getUniqueId("Id")) || !convoy.revision().equals(lease.getString("Revision"))
                    || convoy.members.get(vehicle.getUniqueID()) != ConvoyActor.Role.ESCORT || operation == null || operation.phase.isTerminal()
                    || !operation.revision.equals(convoy.revision()) || !authorized(runtime, convoy) || !ready(vehicle, runtime, home)
                    || !(convoy.phase == ConvoyActor.Phase.MOVE || convoy.phase == ConvoyActor.Phase.DEFEND || convoy.phase == ConvoyActor.Phase.BREAK_CONTACT || convoy.phase == ConvoyActor.Phase.RETURNING_EMPTY)
                    || !core.warfare().weaponsFree(world, home)) return null;
            return home;
        } catch (IllegalArgumentException | com.rdp.militarycore.persistence.ValidatedSavedData.Unavailable invalid) { return null; }
    }
    static boolean observedTarget(MCH_EntityAircraft vehicle, Entity target) {
        SimulationData.Site home = combatHome(vehicle); if (home == null) return false;
        ConvoyActor convoy = ConvoyActor.read(((WorldServer)vehicle.world).getEntityFromUuid(
                vehicle.getEntityData().getCompoundTag(MEMBER).getUniqueId("Command")).getEntityData().getCompoundTag(ConvoyActor.TAG));
        return FactionCore.INSTANCE.warfare().board().contacts(convoy.faction, convoy.dimension, vehicle.world.getTotalWorldTime()).stream()
                .anyMatch(row -> row.target.equals(target.getUniqueID()) && row.iff == ThreatBoard.Iff.HOSTILE && row.confidence >= .6
                        && row.observers.stream().anyMatch(convoy.members::containsKey));
    }
    public static String halt(Entity command) {
        ConvoyActor convoy = ConvoyActor.read(command.getEntityData().getCompoundTag(ConvoyActor.TAG));
        if (!convoy.command.equals(command.getUniqueID()) || convoy.terminal()) throw new IllegalArgumentException("Choose the active command vehicle");
        save(command, convoy.advance(ConvoyActor.Phase.HALT, convoy.cursor, clock(command), "operator_halt")); return status(command);
    }
    public static String resume(Entity command) {
        ConvoyActor convoy = ConvoyActor.read(command.getEntityData().getCompoundTag(ConvoyActor.TAG));
        if (!convoy.command.equals(command.getUniqueID()) || convoy.terminal()) throw new IllegalArgumentException("Choose the active command vehicle");
        save(command, convoy.advance(ConvoyActor.Phase.ASSEMBLING, convoy.cursor, clock(command), "assembly")); return status(command);
    }
    /** Called from the native tank control hook, including while outside the home footprint. */
    public static void control(MCH_EntityTank vehicle) {
        NBTTagCompound assignment = vehicle.getEntityData().getCompoundTag(ParkedVehicleAccess.MCHELI_ASSIGNMENT);
        McHeliGround.stop(vehicle, assignment, "CONVOY_HOLD");
        if (!(vehicle.world instanceof WorldServer)) return;
        try {
            WorldServer world = (WorldServer)vehicle.world; NBTTagCompound lease = vehicle.getEntityData().getCompoundTag(MEMBER);
            Entity command = lease.hasUniqueId("Command") ? world.getEntityFromUuid(lease.getUniqueId("Command")) : null;
            if (!(command instanceof MCH_EntityTank) || !command.getEntityData().hasKey(ConvoyActor.TAG, 10)) return;
            ConvoyActor convoy = ConvoyActor.read(command.getEntityData().getCompoundTag(ConvoyActor.TAG));
            if (!convoy.command.equals(command.getUniqueID()) || !convoy.id.equals(lease.getUniqueId("Id")) || !convoy.revision().equals(lease.getString("Revision")) || !convoy.members.containsKey(vehicle.getUniqueID())) return;
            if (vehicle == command && world.getTotalWorldTime() % 10 == 0) convoy = update(world, (MCH_EntityTank)command, convoy);
            if (convoy.terminal()) { vehicle.getEntityData().removeTag(MEMBER); return; }
            if (convoy.phase != ConvoyActor.Phase.MOVE && convoy.phase != ConvoyActor.Phase.BREAK_CONTACT && convoy.phase != ConvoyActor.Phase.REGROUP && convoy.phase != ConvoyActor.Phase.RETURNING_EMPTY) { assignment.setString("State", "CONVOY_" + convoy.phase); return; }
            FactionCore core = FactionCore.INSTANCE; SimulationRuntime runtime = core.getSimulation(); SimulationData.Site origin = runtime.data().getSite(convoy.origin);
            if (!ready(vehicle, runtime, origin) || !authorized(runtime, convoy) || WRITING.contains(convoy.id)) return;
            BlockPos goal;
            List<UUID> order = travelOrder(convoy);
            boolean parking = convoy.phase == ConvoyActor.Phase.MOVE && convoy.cursor == convoy.route.size() - 1
                    || convoy.phase == ConvoyActor.Phase.RETURNING_EMPTY && convoy.cursor == 0 && "returning_to_home_rally".equals(convoy.reason);
            if (parking) {
                BlockPos rally = convoy.phase == ConvoyActor.Phase.RETURNING_EMPTY ? arrival(world, origin, convoy.drop) : convoy.drop;
                goal = convoy.parkingPosition(rally, convoy.phase == ConvoyActor.Phase.RETURNING_EMPTY, order.indexOf(vehicle.getUniqueID()));
            }
            else if (order.get(0).equals(vehicle.getUniqueID())) {
                if (convoy.phase == ConvoyActor.Phase.REGROUP) return;
                goal = convoy.route.get(convoy.cursor);
            }
            else {
                int index = order.indexOf(vehicle.getUniqueID());
                Entity predecessor = world.getEntityFromUuid(order.get(index - 1));
                if (predecessor == null || predecessor.getDistanceSq(vehicle) < 16 * 16) return;
                goal = predecessor.getPosition();
            }
            drive(vehicle, convoy, goal, parking);
        } catch (RuntimeException | LinkageError failure) {
            if (!vehicle.getEntityData().getBoolean("RdpConvoyFailureLogged")) {
                vehicle.getEntityData().setBoolean("RdpConvoyFailureLogged", true);
                org.apache.logging.log4j.LogManager.getLogger("rdp_military_war").warn("Convoy native controller held for {}", vehicle.getUniqueID(), failure);
            }
        }
    }
    private static ConvoyActor update(WorldServer world, MCH_EntityTank command, ConvoyActor convoy) {
        if (convoy.terminal() || WRITING.contains(convoy.id)) return convoy;
        FactionCore core = FactionCore.INSTANCE; SimulationRuntime runtime = core.getSimulation(); long now = clock(command);
        OperationRecord receipt = runtime.data().getOperation(SimulationData.convoyOperation(convoy.id));
        if (receipt == null || !receipt.revision.equals(convoy.revision()) || !authorized(runtime, convoy)) return save(command, convoy.advance(ConvoyActor.Phase.RECONCILE_NEEDED, convoy.cursor, now, "cargo_or_authority_unresolved"));
        if ("operator_halt".equals(convoy.reason)) return convoy;
        if (receipt.phase.isTerminal()) {
            OperationRecord recovery = runtime.data().getOperation(SimulationData.convoyRecoveryOperation(convoy.id));
            if ((receipt.phase == OperationRecord.Phase.COMPLETED || receipt.phase == OperationRecord.Phase.CANCELLED) && recovery != null)
                return recover(world, command, convoy, recovery, receipt.phase == OperationRecord.Phase.CANCELLED, now);
            ConvoyActor.Phase phase = receipt.phase == OperationRecord.Phase.COMPLETED ? ConvoyActor.Phase.DELIVERED : receipt.phase == OperationRecord.Phase.CANCELLED ? ConvoyActor.Phase.RETURNED : ConvoyActor.Phase.LOST;
            return save(command, convoy.advance(phase, convoy.cursor, now, "cargo_receipt_settled"));
        }
        if (convoy.phase == ConvoyActor.Phase.RECONCILE_NEEDED || "operator_halt".equals(convoy.reason)) return convoy;
        List<BlockPos> cargo = new ArrayList<>(); boolean present = true, allReady = true, cargoDead = false;
        for (Map.Entry<UUID, ConvoyActor.Role> member : convoy.members.entrySet()) {
            Entity entity = world.getEntityFromUuid(member.getKey());
            if (member.getValue() == ConvoyActor.Role.LOGISTICS && (runtime.observedAssetDestruction(world, member.getKey())
                    || entity instanceof MCH_EntityTank && ((MCH_EntityTank)entity).isDestroyed())) cargoDead = true;
            if (!(entity instanceof MCH_EntityTank) || !entity.isEntityAlive()) { present = false; continue; }
            NBTTagCompound lease = entity.getEntityData().getCompoundTag(MEMBER);
            if (!lease.hasUniqueId("Id") || !convoy.id.equals(lease.getUniqueId("Id")) || !convoy.revision().equals(lease.getString("Revision"))) return save(command, convoy.advance(ConvoyActor.Phase.RECONCILE_NEEDED, convoy.cursor, now, "member_lease_mismatch"));
            allReady &= ready((MCH_EntityTank)entity, runtime, runtime.data().getSite(convoy.origin));
            if (member.getValue() == ConvoyActor.Role.LOGISTICS) cargo.add(entity.getPosition());
        }
        if (cargoDead) { settle(runtime, command, convoy, cargo, false, true, now); return save(command, convoy.advance(ConvoyActor.Phase.HALT, convoy.cursor, now, "native_cargo_loss")); }
        if (!present) return save(command, convoy.advance(ConvoyActor.Phase.HALT, convoy.cursor, now, "member_unloaded"));
        if (!allReady) return save(command, convoy.advance(ConvoyActor.Phase.HALT, convoy.cursor, now, "crew_or_fuel_unavailable"));
        if (now >= receipt.deadline) return save(command, convoy.advance(ConvoyActor.Phase.RECONCILE_NEEDED, convoy.cursor, now, "cargo_deadline_review"));
        SimulationData.Site destination = runtime.data().getSite(convoy.destination);
        if (cargo.stream().allMatch(destination.bounds::contains) && destination.bounds.contains(command.getPosition())) {
            settle(runtime, command, convoy, cargo, false, false, now); return save(command, convoy.advance(ConvoyActor.Phase.HALT, convoy.cursor, now, "settling_cargo"));
        }
        if (convoy.phase == ConvoyActor.Phase.BREAK_CONTACT && cargo.stream().allMatch(runtime.data().getSite(convoy.origin).bounds::contains) && command.getDistanceSq(convoy.pickup) < 16) {
            settle(runtime, command, convoy, cargo, true, false, now); return save(command, convoy.advance(ConvoyActor.Phase.HALT, convoy.cursor, now, "settling_returned_cargo"));
        }
        int threats = 0;
        for (ThreatBoard.Contact contact : core.warfare().board().contacts(convoy.faction, convoy.dimension, world.getTotalWorldTime())) {
            if (contact.iff != ThreatBoard.Iff.HOSTILE || contact.confidence < .6 || contact.position.squareDistanceTo(command.posX, command.posY, command.posZ) > 96 * 96) continue;
            if (contact.observers.stream().noneMatch(convoy.members::containsKey)
                    && !runtime.registeredSites().canRelayContact(world, convoy.faction, new BlockPos(contact.position), command.getPosition())) continue;
            threats++;
        }
        int escorts = (int)convoy.members.values().stream().filter(r -> r == ConvoyActor.Role.ESCORT).count();
        if (threats > escorts * 3 || convoy.phase == ConvoyActor.Phase.BREAK_CONTACT) {
            int rally = convoy.phase == ConvoyActor.Phase.BREAK_CONTACT ? convoy.cursor : Math.max(0, convoy.cursor - 1);
            while (rally > 0 && command.getDistanceSq(convoy.route.get(rally)) < 9) rally--;
            return save(command, convoy.advance(ConvoyActor.Phase.BREAK_CONTACT, rally, now, "overwhelming_observed_threat"));
        }
        if (threats > 0) return save(command, convoy.advance(ConvoyActor.Phase.DEFEND, convoy.cursor, now, "observed_threat"));
        if (convoy.members.keySet().stream().anyMatch(id -> world.getEntityFromUuid(id).getDistanceSq(command) > 96 * 96)) return save(command, convoy.advance(ConvoyActor.Phase.REGROUP, convoy.cursor, now, "formation_split"));
        int cursor = convoy.cursor;
        while (cursor < convoy.route.size() - 1 && command.getDistanceSq(convoy.route.get(cursor)) < 9) cursor++;
        if (!segmentClear(command, convoy, convoy.route.get(cursor))) return save(command, convoy.advance(ConvoyActor.Phase.HALT, cursor, now, "route_blocked"));
        return save(command, convoy.advance(ConvoyActor.Phase.MOVE, cursor, now, "following_route"));
    }
    private static ConvoyActor recover(WorldServer world, Entity command, ConvoyActor convoy, OperationRecord recovery, boolean recalled, long now) {
        SimulationRuntime runtime = FactionCore.INSTANCE.getSimulation(); SimulationData.Site home = runtime.data().getSite(convoy.origin);
        if (!recovery.revision.equals(convoy.revision())) return save(command, convoy.advance(ConvoyActor.Phase.RECONCILE_NEEDED, convoy.cursor, now, "return_lease_mismatch"));
        if (recovery.phase == OperationRecord.Phase.COMPLETED) return save(command, convoy.advance(recalled ? ConvoyActor.Phase.RETURNED : ConvoyActor.Phase.RECOVERED, convoy.cursor, now, "native_fleet_recovered"));
        if (recovery.phase != OperationRecord.Phase.RESERVED || now >= recovery.deadline || convoy.phase == ConvoyActor.Phase.RECONCILE_NEEDED)
            return save(command, convoy.advance(ConvoyActor.Phase.RECONCILE_NEEDED, convoy.cursor, now, "return_receipt_review"));
        List<BlockPos> positions = new ArrayList<>();
        for (UUID id : convoy.members.keySet()) {
            Entity entity = world.getEntityFromUuid(id);
            if (!(entity instanceof MCH_EntityTank) || !entity.isEntityAlive()) return save(command, convoy.advance(ConvoyActor.Phase.HALT, convoy.cursor, now, "return_member_unloaded"));
            NBTTagCompound lease = entity.getEntityData().getCompoundTag(MEMBER);
            if (!convoy.id.equals(lease.getUniqueId("Id")) || !convoy.revision().equals(lease.getString("Revision"))) return save(command, convoy.advance(ConvoyActor.Phase.RECONCILE_NEEDED, convoy.cursor, now, "return_member_lease_mismatch"));
            if (!ready((MCH_EntityTank)entity, runtime, home)) return save(command, convoy.advance(ConvoyActor.Phase.HALT, convoy.cursor, now, "return_crew_or_fuel_unavailable"));
            positions.add(entity.getPosition());
        }
        if (positions.stream().allMatch(home.bounds::contains)) {
            if (WRITING.add(convoy.id)) runtime.submit(() -> runtime.data().settleConvoyRecovery(convoy.id, convoy.faction, convoy.revision(), positions, now))
                    .whenComplete((changed, failure) -> { WRITING.remove(convoy.id);
                        if (failure != null) save(command, convoy.advance(ConvoyActor.Phase.RECONCILE_NEEDED, convoy.cursor, Math.max(now, clock(command)), "native_return_settlement_failed"));
                    });
            return save(command, convoy.advance(ConvoyActor.Phase.HALT, convoy.cursor, now, "settling_empty_return"));
        }
        List<UUID> order = new ArrayList<>(convoy.members.keySet()); Collections.reverse(order);
        Entity front = world.getEntityFromUuid(order.get(0));
        int cursor = convoy.phase == ConvoyActor.Phase.RETURNING_EMPTY ? convoy.cursor : Math.max(0, convoy.route.size() - 2);
        while (cursor > 0 && (front.getDistanceSq(convoy.route.get(cursor)) < 9
                || convoy.phase != ConvoyActor.Phase.RETURNING_EMPTY && front.getDistanceSq(convoy.route.get(cursor - 1)) < front.getDistanceSq(convoy.route.get(cursor)))) cursor--;
        return save(command, convoy.advance(ConvoyActor.Phase.RETURNING_EMPTY, cursor, now,
                cursor == 0 && home.bounds.contains(front.getPosition()) ? "returning_to_home_rally" : "returning_same_empty_fleet"));
    }
    private static List<UUID> travelOrder(ConvoyActor convoy) {
        List<UUID> order = new ArrayList<>(convoy.members.keySet()); if (convoy.phase == ConvoyActor.Phase.RETURNING_EMPTY) Collections.reverse(order); return order;
    }
    private static void settle(SimulationRuntime runtime, Entity command, ConvoyActor convoy, List<BlockPos> positions, boolean returning, boolean lost, long now) {
        if (!WRITING.add(convoy.id)) return;
        runtime.submit(() -> runtime.data().settleConvoyCargo(convoy.id, convoy.destination, convoy.faction, convoy.revision(), convoy.units, positions, returning, lost, now))
                .whenComplete((changed, failure) -> { WRITING.remove(convoy.id);
                    if (failure != null) save(command, convoy.advance(ConvoyActor.Phase.RECONCILE_NEEDED, convoy.cursor, Math.max(now, clock(command)), "cargo_settlement_failed"));
                });
    }
    private static boolean authorized(SimulationRuntime runtime, ConvoyActor convoy) {
        SimulationData.Site origin = runtime.data().getSite(convoy.origin), destination = runtime.data().getSite(convoy.destination);
        return origin != null && destination != null && convoy.faction.equals(origin.owner) && convoy.faction.equals(destination.owner)
                && runtime.data().canUseSite(origin.id) && runtime.data().canUseSite(destination.id) && runtime.data().serviceAvailable(origin.id) && runtime.data().serviceAvailable(destination.id);
    }
    private static boolean ready(MCH_EntityTank vehicle, SimulationRuntime runtime, SimulationData.Site origin) {
        SimulationData.Asset asset = runtime.activeAsset(vehicle); Entity pilot = vehicle.getRiddenByEntity();
        return origin != null && asset != null && asset.siteId.equals(origin.id) && asset.owner.equals(origin.owner)
                && vehicle instanceof McHeliGround.TankControl && !vehicle.isDestroyed() && vehicle.isEntityAlive()
                && !(pilot instanceof EntityPlayer) && McHeliGround.permittedCrewMount(pilot, vehicle)
                && vehicle.getFuel() > 1 && !vehicle.isInfinityFuel(pilot, true);
    }
    private static void drive(MCH_EntityTank vehicle, ConvoyActor convoy, BlockPos goal, boolean parking) {
        if (vehicle.getDistanceSq(goal) < 9 || !segmentClear(vehicle, convoy, goal, parking)) return;
        double dx = goal.getX() + .5 - vehicle.posX, dz = goal.getZ() + .5 - vehicle.posZ;
        ConvoySteering steering = ConvoySteering.toward(dx, dz, vehicle.getYaw(), Math.sqrt(vehicle.motionX * vehicle.motionX + vehicle.motionZ * vehicle.motionZ),
                vehicle.getCurrentThrottle(), convoy.phase == ConvoyActor.Phase.RETURNING_EMPTY || convoy.phase == ConvoyActor.Phase.BREAK_CONTACT,
                vehicle.getAcInfo() != null && vehicle.getAcInfo().enableBack, parking);
        vehicle.setRotYaw(vehicle.getYaw() + steering.turn); vehicle.setBrake(steering.brake);
        vehicle.throttleUp = steering.forward; vehicle.throttleDown = steering.backward;
        vehicle.getEntityData().getCompoundTag(ParkedVehicleAccess.MCHELI_ASSIGNMENT).setString("State", "CONVOY_" + convoy.phase);
    }
    private static boolean segmentClear(MCH_EntityTank vehicle, ConvoyActor convoy, BlockPos goal) {
        return segmentClear(vehicle, convoy, goal, false);
    }
    private static boolean segmentClear(MCH_EntityTank vehicle, ConvoyActor convoy, BlockPos goal, boolean parking) {
        double dx = goal.getX() + .5 - vehicle.posX, dz = goal.getZ() + .5 - vehicle.posZ, distance = Math.sqrt(dx * dx + dz * dz);
        if (distance < .01) return true; WorldServer world = (WorldServer)vehicle.world;
        double stopDistance = parking || travelOrder(convoy).get(0).equals(vehicle.getUniqueID()) ? 0 : 12;
        // Native inertia and extra chassis collision boxes extend beyond the entity's central box.
        // Stop followers before their predecessor's occupied destination. The leader must inspect its
        // entire goal: truncating the last three blocks hides an obstacle immediately before a waypoint.
        for (double step = 1; step <= Math.min(16, Math.max(0, distance - stopDistance)) + .01; step += 1) {
            double x = vehicle.posX + dx / distance * step, z = vehicle.posZ + dz / distance * step;
            AxisAlignedBB box = vehicle.getEntityBoundingBox().offset(x - vehicle.posX, 0, z - vehicle.posZ);
            BlockPos min = new BlockPos(box.minX, box.minY, box.minZ), max = new BlockPos(box.maxX - .001, box.maxY - .001, box.maxZ - .001);
            if (!RegisteredSites.loaded(world, new SiteBounds(convoy.dimension, min, max)) || world.containsAnyLiquid(box) || !McHeliTransport.clearOfCollisions(world, vehicle, box)) return false;
            for (int bx = min.getX(); bx <= max.getX(); bx++) for (int bz = min.getZ(); bz <= max.getZ(); bz++) {
                BlockPos floor = new BlockPos(bx, min.getY() - 1, bz); SimulationData.Site claim = FactionCore.INSTANCE.getSimulation().data().findSite(convoy.dimension, floor.up());
                if (claim != null && !claim.owner.equals(convoy.faction) || !world.getBlockState(floor).isSideSolid(world, floor, EnumFacing.UP)) return false;
            }
        }
        return true;
    }
    private static BlockPos arrival(WorldServer world, SimulationData.Site site, BlockPos from) {
        int x = (site.bounds.min.getX() + site.bounds.max.getX()) / 2, z = (site.bounds.min.getZ() + site.bounds.max.getZ()) / 2;
        if (Math.abs(x - from.getX()) >= Math.abs(z - from.getZ())) x = x > from.getX() ? site.bounds.max.getX() - 8 : site.bounds.min.getX() + 8;
        else z = z > from.getZ() ? site.bounds.max.getZ() - 8 : site.bounds.min.getZ() + 8;
        for (int offset = 0; offset <= 12; offset++) for (int sign : new int[]{1, -1}) {
            BlockPos p = new BlockPos(x, from.getY() + offset * sign, z);
            if (p.getY() < 1 || p.getY() > 252 || !site.bounds.contains(p) || !world.isBlockLoaded(p, false)) continue;
            if (world.getBlockState(p.down()).isSideSolid(world, p.down(), EnumFacing.UP) && world.isAirBlock(p) && world.isAirBlock(p.up()) && world.isAirBlock(p.up(2))) return p;
        }
        throw new IllegalArgumentException("No loaded destination road deck near convoy elevation");
    }
    private static long clock(Entity e) { return e.world.getMinecraftServer().getWorld(0).getTotalWorldTime(); }
    private static ConvoyActor save(Entity command, ConvoyActor convoy) { command.getEntityData().setTag(ConvoyActor.TAG, convoy.write()); return convoy; }
}
