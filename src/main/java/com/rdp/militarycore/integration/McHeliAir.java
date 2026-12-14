package com.rdp.militarycore.integration;

import com.norwood.mcheli.aircraft.MCH_EntityAircraft;
import com.norwood.mcheli.helicopter.MCH_EntityHeli;
import com.norwood.mcheli.plane.MCH_EntityPlane;
import com.norwood.mcheli.wingman.block.MarkerType;
import com.norwood.mcheli.wingman.block.WingmanMarkerTileEntity;
import com.norwood.mcheli.wingman.mission.AutonomousState;
import com.norwood.mcheli.wingman.mission.MissionOrder;
import com.norwood.mcheli.wingman.mission.MissionType;
import com.norwood.mcheli.wingman.mission.TaxiRoute;
import com.norwood.mcheli.wingman.registry.MarkerRegistry;
import com.norwood.mcheli.wingman.registry.TaxiRouteRegistry;
import com.norwood.mcheli.wingman.wingman.WingmanEntry;
import com.norwood.mcheli.wingman.wingman.WingmanRegistry;
import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.simulation.AircraftProfile;
import com.rdp.militarycore.simulation.AirSortieData;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import com.rdp.militarycore.simulation.SiteBounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import org.jetbrains.annotations.NotNull;

import java.util.EnumSet;
import java.util.Objects;
import java.util.UUID;

/** Submits site sorties to Wingman and observes its native phase. */
public final class McHeliAir {
    private static final int MINIMUM_FUEL = 12;
    private static final int ORBIT = 4;
    private static final int RETURN_MARGIN = 16;
    private static final int NO_PROGRESS_TICKS = 240;
    private static final int TAKEOFF_PROGRESS_TICKS = 480;
    private static final int MAX_SORTIE_TICKS = 2400;
    private static final int MAX_RETURN_TICKS = 600;
    private static final String ASSIGNMENT = ParkedVehicleAccess.MCHELI_ASSIGNMENT;
    private static final EnumSet<AutonomousState> FIXED_WING_RETURN_PHASES = EnumSet.of(
            AutonomousState.DESCEND, AutonomousState.CIRCUIT_DOWNWIND, AutonomousState.CIRCUIT_BASE,
            AutonomousState.CIRCUIT_FINAL, AutonomousState.LANDING, AutonomousState.TAXI_IN);

    private McHeliAir() {}

    private static final class SiteSortie extends WingmanEntry {
        final MCH_EntityAircraft aircraft;
        final UUID site;
        final boolean fpv;
        final boolean fixedWing;
        long started;
        private long lastProgress;
        private long returningSince = -1;
        private Vec3d lastPosition;
        private AutonomousState lastPhase;

        SiteSortie(MCH_EntityAircraft aircraft, UUID site, MissionOrder mission,
                   MarkerRegistry.MarkerInfo pad, TaxiRoute taxiRoute,
                   AutonomousState initialPhase, boolean fpv) {
            this.aircraft = aircraft;
            this.site = site;
            this.fpv = fpv;
            fixedWing = aircraft instanceof MCH_EntityPlane;
            started = aircraft.world.getTotalWorldTime();
            lastProgress = started;
            lastPosition = aircraft.getPositionVector();
            lastPhase = initialPhase;
            if (initialPhase == AutonomousState.RTB) returningSince = started;
            order = mission;
            assignedParkingId = pad.id;
            if (fixedWing) {
                departureRouteId = taxiRoute.routeId;
                order.arrivalRouteId = taxiRoute.routeId;
            }
            if (fpv) {
                strikePassesRemaining = mission.strikePasses;
                weaponType = "bomb";
            }
            if (!fixedWing) {
                autoTargetX = pad.pos.getX() + .5;
                autoTargetY = pad.pos.getY() + 1;
                autoTargetZ = pad.pos.getZ() + .5;
            }
            autoState = initialPhase;
        }

        boolean returning() {
            return autoState == AutonomousState.RTB || autoState == AutonomousState.VTOL_LAND
                    || fixedWing && FIXED_WING_RETURN_PHASES.contains(autoState);
        }

        void observe(long now) {
            Vec3d position = aircraft.getPositionVector();
            if (autoState != lastPhase || position.squareDistanceTo(lastPosition) >= 1.0) {
                lastProgress = now;
                lastPosition = position;
                lastPhase = autoState;
            }
            if (returningSince < 0 && returning()) returningSince = now;
        }

        void returnToPad(long now, String reason) {
            autoState = AutonomousState.RTB;
            returningSince = now;
            missionNodeTimer = 0;
            rtbReason = reason;
            observe(now);
        }
    }

    static int reserve(int capacity) {
        return Math.max(MINIMUM_FUEL, (capacity + 4) / 5);
    }

    static boolean assigned(MCH_EntityAircraft aircraft) {
        if (!ParkedVehicleAccess.mcheliAssigned(aircraft)) return false;
        String duty = aircraft.getEntityData().getCompoundTag(ASSIGNMENT).getString("Duty");
        if (McHeliGround.Duty.AIR_PATROL.name().equals(duty)) {
            return !aircraft.isUAV() && (aircraft instanceof MCH_EntityHeli || aircraft instanceof MCH_EntityPlane);
        }
        return aircraft instanceof MCH_EntityHeli
                && (McHeliFpvCombat.assigned(aircraft) || McHeliInterceptorCombat.assigned(aircraft));
    }

    public static void relinquishToPlayer(Entity entity) {
        if (!(entity instanceof MCH_EntityAircraft) || !assigned((MCH_EntityAircraft) entity)) return;
        WingmanEntry entry = WingmanRegistry.get(entity.getUniqueID());
        if (entry instanceof SiteSortie && ((SiteSortie) entry).aircraft == entity) {
            NBTTagCompound assignment = entity.getEntityData().getCompoundTag(ASSIGNMENT);
            release((SiteSortie) entry);
            if (((SiteSortie) entry).fpv) {
                assignment.setBoolean("FpvSortieAttempted", true);
                setState(assignment, "PLAYER", "FPV_CONTROL_HANDOFF");
            } else {
                assignment.setBoolean("ResumeAirSortie", true);
                setState(assignment, "PLAYER", "CONTROL_HANDOFF");
            }
        }
    }

    static void detach(Entity entity) {
        if (!(entity instanceof MCH_EntityAircraft) || !assigned((MCH_EntityAircraft) entity)) return;
        WingmanEntry entry = WingmanRegistry.get(entity.getUniqueID());
        if (!(entry instanceof SiteSortie) || ((SiteSortie) entry).aircraft != entity) return;
        if (entity.isDead || ((MCH_EntityAircraft) entity).isDestroyed()) {
            McHeliMissionLedger.finish((MCH_EntityAircraft) entity,
                    entity.getEntityData().getCompoundTag(ASSIGNMENT), "NATIVE_AIRFRAME_REMOVED");
            release((SiteSortie) entry);
        } else {
            persist((MCH_EntityAircraft) entity);
            WingmanRegistry.remove(entity.getUniqueID());
        }
    }
    static boolean onMission(MCH_EntityAircraft aircraft) {
        WingmanEntry entry = WingmanRegistry.get(aircraft.getUniqueID());
        return entry instanceof SiteSortie && ((SiteSortie) entry).aircraft == aircraft
                && (((SiteSortie) entry).fpv
                    ? !(aircraft.getRiddenByEntity() instanceof EntityPlayer) && aircraft.getUavStation() == null
                    : !externallyControlled(aircraft))
                && entry.order != null && entry.autoState == AutonomousState.ON_STATION;
    }

    static boolean inAirspace(WorldServer world, SimulationData.Site site, BlockPos pos) {
        SiteBounds bounds = site.bounds;
        return world.provider.getDimension() == bounds.dimension
                && pos.getX() >= bounds.min.getX() && pos.getX() <= bounds.max.getX()
                && pos.getZ() >= bounds.min.getZ() && pos.getZ() <= bounds.max.getZ()
                && pos.getY() >= bounds.min.getY()
                && pos.getY() <= ceiling(world, bounds, 32);
    }

    private static int ceiling(WorldServer world, SiteBounds bounds, int margin) {
        return (int) Math.min(world.getActualHeight() - 4L, (long) bounds.max.getY() + margin);
    }

    static boolean validRoute(WorldServer world, SimulationData.Site site, BlockPos pad, BlockPos post) {
        if (post == null || post.getY() - pad.getY() < 8 || post.getY() - pad.getY() > 32
                || post.distanceSq(pad) > 64 * 64) return false;
        BlockPos min = new BlockPos(Math.min(pad.getX() - 2, post.getX() - ORBIT - 2), pad.getY(),
                Math.min(pad.getZ() - 2, post.getZ() - ORBIT - 2));
        BlockPos max = new BlockPos(Math.max(pad.getX() + 2, post.getX() + ORBIT + 2), post.getY() + 3,
                Math.max(pad.getZ() + 2, post.getZ() + ORBIT + 2));
        return inAirspace(world, site, min) && inAirspace(world, site, max)
                && RegisteredSites.loaded(world, new SiteBounds(site.bounds.dimension, min, max));
    }

    private static void tickFpv(MCH_EntityAircraft aircraft, NBTTagCompound assignment, SimulationData.Site site) {
        boolean interceptor = McHeliInterceptorCombat.assigned(aircraft);
        WorldServer world = (WorldServer) aircraft.world;
        WingmanEntry active = WingmanRegistry.get(aircraft.getUniqueID());
        SiteSortie sortie = active instanceof SiteSortie && ((SiteSortie) active).aircraft == aircraft
                && ((SiteSortie) active).fpv ? (SiteSortie) active : null;
        Entity operator = aircraft.getRiddenByEntity();
        if (operator instanceof EntityPlayer || aircraft.getUavStation() != null) {
            if (sortie != null) release(sortie);
            if (sortie != null) assignment.setBoolean("FpvSortieAttempted", true);
            setState(assignment, "PLAYER", "FPV_CONTROL_HANDOFF");
            return;
        }
        if (site == null || aircraft.isDead || aircraft.isDestroyed()
                || !(interceptor ? McHeliInterceptorCombat.weapon(aircraft) != null : McHeliFpvCombat.isManaged(aircraft))
                || !("rdp:rduc".equals(site.owner) || "rdp:chaos_insurgency".equals(site.owner))) {
            finish(sortie, assignment, "FPV_SITE_OR_PROVIDER_UNAVAILABLE");
            return;
        }
        if (!(interceptor ? McHeliInterceptorCombat.armOnce(aircraft, assignment)
                : McHeliFpvCombat.armOnce(aircraft, assignment))) {
            finish(sortie, assignment, "FPV_PAYLOAD_UNAVAILABLE");
            return;
        }

        BlockPos pad = BlockPos.fromLong(assignment.getLong("Pad"));
        BlockPos post = BlockPos.fromLong(assignment.getLong("Post"));
        MarkerRegistry.MarkerInfo marker = helipad(world, site, pad);
        boolean loaded = validRoute(world, site, pad, post);
        boolean parked = marker != null && parkedAt(aircraft, pad);
        boolean alert = interceptor ? site.defenseArmed && StationedDefenseCrew.authorizes(world, site, aircraft)
                && McHeliInterceptorCombat.hasAmmunition(aircraft)
                : SiteCombat.frontlineAlert(FactionCore.INSTANCE, world, site);
        long now = world.getTotalWorldTime();

        if (sortie != null) {
            if (sortie.order == null) {
                finish(sortie, assignment, parked ? "SORTIE_PARKED" : "NATIVE_OUTCOME_UNVERIFIED");
                return;
            }
            if (!site.id.equals(sortie.site) || !loaded || marker == null
                    || !marker.id.equals(sortie.assignedParkingId) || !marker.baseId.equals(sortie.order.baseId)) {
                finish(sortie, assignment, "FPV_ROUTE_UNAVAILABLE");
                return;
            }
            if (sortie.returning() && parked) {
                finish(sortie, assignment, "SORTIE_PARKED");
                assignment.setString("FpvLastSortie", assignment.getBoolean("FpvPayloadReleased")
                        ? "NATIVE_PAYLOAD_RELEASED_RETURNED" : "NATIVE_NO_PAYLOAD_RETURNED");
                setState(assignment, "SUSPENDED", assignment.getString("FpvLastSortie"));
                return;
            }
            BlockPos position = aircraft.getPosition();
            if (!canReturn(world, site, position, pad)) {
                finish(sortie, assignment, "FPV_RECOVERY_REQUIRED");
                return;
            }
            BlockPos projected = new BlockPos(aircraft.posX + aircraft.motionX * 5,
                    aircraft.posY + aircraft.motionY * 5, aircraft.posZ + aircraft.motionZ * 5);
            boolean outside = !inAirspace(world, site, position) || !inAirspace(world, site, projected);
            boolean lowFuel = aircraft.getFuel() <= reserve(aircraft.getMaxFuel());
            sortie.observe(now);
            int progressLimit = sortie.autoState == AutonomousState.VTOL_TAKEOFF
                    ? TAKEOFF_PROGRESS_TICKS : NO_PROGRESS_TICKS;
            boolean stalled = now - sortie.lastProgress >= progressLimit;
            if (sortie.returning()) {
                if (stalled || now - sortie.returningSince >= MAX_RETURN_TICKS) {
                    finish(sortie, assignment, "FPV_RETURN_TIMED_OUT");
                    return;
                }
            } else if (!alert || lowFuel || outside || stalled || now - sortie.started >= MAX_SORTIE_TICKS) {
                sortie.returnToPad(now, outside ? "site airspace boundary"
                        : lowFuel ? "site fuel reserve" : stalled ? "flight stalled" : "frontline engagement ended");
            }
            setState(assignment, "CORE_WINGMAN", sortie.autoState.name());
            return;
        }

        if (active != null) {
            setState(assignment, "EXTERNAL_WINGMAN", "FPV_FLIGHT_ORDER_CONFLICT");
            return;
        }
        if (assignment.getBoolean("FpvSortieAttempted")) {
            setState(assignment, "SUSPENDED", parked
                    ? (assignment.getBoolean("FpvPayloadReleased")
                        ? "NATIVE_PAYLOAD_RELEASED_RETURNED" : "RECONCILE_NEEDED")
                    : "RECONCILE_NEEDED");
        } else if (marker == null || !loaded) {
            setState(assignment, "SUSPENDED", marker == null ? "HELIPAD_REQUIRED" : "ROUTE_UNAVAILABLE");
        } else if (!parked) {
            setState(assignment, "SUSPENDED", "RECOVERY_REQUIRED");
        } else if (!alert) {
            setState(assignment, "SUSPENDED", "NO_FRONTLINE_TARGET");
        } else if (aircraft.getFuel() <= reserve(aircraft.getMaxFuel()) + MINIMUM_FUEL) {
            setState(assignment, "SUSPENDED", "LOW_FUEL");
        } else {
            aircraft.throttleDown = false;
            launch(aircraft, assignment, site, marker, post, AutonomousState.VTOL_TAKEOFF);
        }
    }

    static void tick(MCH_EntityAircraft aircraft, NBTTagCompound assignment, SimulationData.Site site) {
        if (!McHeliMissionLedger.readable((WorldServer)aircraft.world)) {
            WingmanEntry held = WingmanRegistry.get(aircraft.getUniqueID());
            if (held instanceof SiteSortie && !((SiteSortie)held).returning()) ((SiteSortie)held).returnToPad(aircraft.world.getTotalWorldTime(), "persistence unavailable");
            setState(assignment, "SUSPENDED", "PERSISTENCE_UNREADABLE"); return;
        }
        NBTTagCompound frame = com.rdp.militarycore.warfare.StrikeLedgerSavedData.get((WorldServer)aircraft.world).airframe(aircraft.getUniqueID());
        if (frame != null && frame.getBoolean("Retired")) { setState(assignment, "SUSPENDED", "AIRFRAME_RETIRED"); return; }
        if (assignment.hasUniqueId("WarTarget") && !assignment.hasKey("WarProfile", 8)
                && WingmanRegistry.get(aircraft.getUniqueID()) == null && AirSortieData.get((WorldServer)aircraft.world).find(aircraft.getUniqueID()) == null) {
            NBTTagCompound previous = assignment.hasUniqueId("StrikeLedger")
                    ? com.rdp.militarycore.warfare.StrikeLedgerSavedData.get((WorldServer)aircraft.world).find(assignment.getUniqueId("StrikeLedger")) : null;
            if (previous != null && !previous.getBoolean("RecoveryPending") && ("RECOVERED".equals(previous.getString("Phase")) || "ABORTED".equals(previous.getString("Phase")))) clearRequest(assignment);
        }
        restore(aircraft, assignment, site);
        WingmanEntry current = WingmanRegistry.get(aircraft.getUniqueID());
        if (current instanceof SiteSortie && McHeliMissionLedger.cancelled(aircraft, assignment)
                && McHeliMissionLedger.notAirborne(aircraft, assignment) && parkedAt(aircraft, BlockPos.fromLong(assignment.getLong("Pad")))) {
            finish((SiteSortie)current, assignment, "OPERATOR_CANCELLED_BEFORE_TAKEOFF"); return;
        }
        if (current instanceof SiteSortie && McHeliMissionLedger.cancelled(aircraft, assignment) && !((SiteSortie) current).returning()) {
            ((SiteSortie) current).returnToPad(aircraft.world.getTotalWorldTime(), "operator cancelled");
        }
        try {
            tickLoaded(aircraft, assignment, site);
        } finally {
            persist(aircraft);
        }
    }

    private static void tickLoaded(MCH_EntityAircraft aircraft, NBTTagCompound assignment, SimulationData.Site site) {
        if ("FPV".equals(assignment.getString("Duty")) || "INTERCEPTOR".equals(assignment.getString("Duty"))) {
            tickFpv(aircraft, assignment, site);
            return;
        }
        WorldServer world = (WorldServer) aircraft.world;
        WingmanEntry active = WingmanRegistry.get(aircraft.getUniqueID());
        SiteSortie sortie = active instanceof SiteSortie && ((SiteSortie) active).aircraft == aircraft
                ? (SiteSortie) active : null;
        Entity pilot = aircraft.getRiddenByEntity();
        if (externallyControlled(aircraft)) {
            if (sortie != null) {
                release(sortie);
                assignment.setBoolean("ResumeAirSortie", true);
            }
            setState(assignment, pilot instanceof EntityPlayer ? "PLAYER" : "UAV", "CONTROL_HANDOFF");
            return;
        }
        if (active != null && sortie == null) {
            setState(assignment, "EXTERNAL_WINGMAN", "EXTERNAL_FLIGHT_ORDER");
            return;
        }
        if (site == null || aircraft.isDead || aircraft.isDestroyed()
                || !McHeliGround.permittedCrewMount(pilot, aircraft)) {
            finish(sortie, assignment, "SITE_OR_CREW_UNAVAILABLE");
            return;
        }
        if (!Double.isFinite(aircraft.posX) || !Double.isFinite(aircraft.posY)
                || !Double.isFinite(aircraft.posZ)) {
            finish(sortie, assignment, "INVALID_COORDINATES");
            return;
        }

        BlockPos pad = BlockPos.fromLong(assignment.getLong("Pad"));
        BlockPos post = BlockPos.fromLong(assignment.getLong("Post"));
        boolean alert = McHeliStrikeCombat.assigned(aircraft) ? McHeliStrikeCombat.taskValid(aircraft, site)
                : SiteCombat.frontlineAlert(FactionCore.INSTANCE, world, site);
        if (!alert) assignment.setBoolean("SortieAttempted", false);
        MarkerRegistry.MarkerInfo marker = patrolMarker(world, site, aircraft, pad);
        boolean loaded = validRoute(world, site, pad, post);
        boolean parked = marker != null && parkedAt(aircraft, pad);
        long now = world.getTotalWorldTime();

        if (sortie != null && sortie.order != null) {
            if (!site.id.equals(sortie.site) || !loaded || marker == null
                    || !marker.id.equals(sortie.assignedParkingId) || !marker.baseId.equals(sortie.order.baseId)) {
                finish(sortie, assignment, "ROUTE_UNAVAILABLE");
                return;
            }
            BlockPos position = aircraft.getPosition();
            if (!canReturn(world, site, position, pad)) {
                finish(sortie, assignment, "RECOVERY_REQUIRED");
                return;
            }
            BlockPos projected = new BlockPos(aircraft.posX + aircraft.motionX * 5,
                    aircraft.posY + aircraft.motionY * 5, aircraft.posZ + aircraft.motionZ * 5);
            boolean outside = !inAirspace(world, site, position) || !inAirspace(world, site, projected);
            boolean lowFuel = aircraft.getFuel() <= reserve(aircraft.getMaxFuel());
            sortie.observe(now);
            int progressLimit = sortie.autoState == AutonomousState.VTOL_TAKEOFF
                    ? TAKEOFF_PROGRESS_TICKS : NO_PROGRESS_TICKS;
            boolean stalled = now - sortie.lastProgress >= progressLimit;
            if (sortie.returning()) {
                if (verifiedParking(sortie.fixedWing, sortie.autoState, parked)) {
                    finish(sortie, assignment, "SORTIE_PARKED"); return;
                }
                if (stalled || now - sortie.returningSince >= MAX_RETURN_TICKS) {
                    finish(sortie, assignment, "RETURN_TIMED_OUT");
                    return;
                }
            } else if (!alert || lowFuel || outside || stalled || now - sortie.started >= MAX_SORTIE_TICKS) {
                // Wingman owns the return path and landing sequence.
                sortie.returnToPad(now, outside ? "site airspace boundary"
                        : lowFuel ? "site fuel reserve" : stalled ? "flight stalled" : "site sortie ended");
            }
            setState(assignment, "CORE_WINGMAN", sortie.autoState.name());
            return;
        }

        if (sortie != null) {
            finish(sortie, assignment, verifiedParking(sortie.fixedWing, sortie.autoState, parked)
                    ? "SORTIE_PARKED" : "NATIVE_OUTCOME_UNVERIFIED");
            return;
        }
        if (parked) {
            aircraft.throttleDown = true;
            if ("VTOL_LAND".equals(assignment.getString("State"))) {
                assignment.setString("LastAirSortie", "SORTIE_PARKED");
            }
        }
        boolean resume = assignment.getBoolean("ResumeAirSortie");
        if (marker == null || !loaded) {
            setState(assignment, "SUSPENDED", marker == null
                    ? (aircraft instanceof MCH_EntityPlane ? "RUNWAY_ROUTE_REQUIRED" : "HELIPAD_REQUIRED")
                    : "ROUTE_UNAVAILABLE");
        } else if (!parked && (!resume || !canReturn(world, site, aircraft.getPosition(), pad))) {
            setState(assignment, "SUSPENDED", "RECOVERY_REQUIRED");
        } else if (aircraft.getFuel() <= (parked ? reserve(aircraft.getMaxFuel()) + MINIMUM_FUEL : 0)) {
            setState(assignment, "SUSPENDED", "LOW_FUEL");
        } else if ((!parked && resume) || (alert && (resume || !assignment.getBoolean("SortieAttempted")))) {
            launch(aircraft, assignment, site, marker, post,
                    parked ? (aircraft instanceof MCH_EntityPlane ? AutonomousState.NONE : AutonomousState.VTOL_TAKEOFF)
                            : AutonomousState.RTB);
        } else {
            assignment.removeTag("ResumeAirSortie");
            setState(assignment, "SUSPENDED", "PARKED");
        }
    }

    private static boolean parkedAt(MCH_EntityAircraft aircraft, BlockPos pad) {
        return Math.abs(aircraft.posY - pad.getY()) < 1.5
                && Math.hypot(aircraft.posX - pad.getX() - .5, aircraft.posZ - pad.getZ() - .5) < 1.5
                && Math.hypot(aircraft.motionX, aircraft.motionZ) < .12 && Math.abs(aircraft.motionY) < .12
                && (aircraft.onGround || !aircraft.world.getCollisionBoxes(aircraft,
                        aircraft.getEntityBoundingBox().offset(0, -.2, 0)).isEmpty());
    }

    private static boolean externallyControlled(MCH_EntityAircraft aircraft) {
        return aircraft.getRiddenByEntity() instanceof EntityPlayer || aircraft.isUAV();
    }

    public static String cancelOperation(WorldServer world, UUID id) {
        com.rdp.militarycore.warfare.StrikeLedgerSavedData ledger = com.rdp.militarycore.warfare.StrikeLedgerSavedData.get(world);
        NBTTagCompound row = ledger.find(id);
        if (row == null || row.getInteger("Dimension") != world.provider.getDimension()) throw new IllegalArgumentException("Unknown strike in this dimension");
        Entity nativeActor = world.getEntityFromUuid(row.getUniqueId("Aircraft"));
        boolean recovery = nativeActor == null || !nativeActor.onGround;
        ledger.cancel(id, world.getTotalWorldTime(), recovery);
        world.getMinecraftServer().getWorld(0).getPerWorldStorage().saveAllData();
        return "ABORTED " + id + (recovery ? "; native return pending" : "; grounded flight controller will release");
    }
    public static String reconcileOperation(WorldServer world, UUID id, boolean retire) {
        if (!world.getMinecraftServer().isCallingFromMinecraftThread() || !McHeliMissionLedger.readable(world)) throw new IllegalArgumentException("Readable server ledgers required");
        com.rdp.militarycore.warfare.StrikeLedgerSavedData ledger = com.rdp.militarycore.warfare.StrikeLedgerSavedData.get(world);
        NBTTagCompound row = ledger.find(id);
        if (row == null || row.getInteger("Dimension") != world.provider.getDimension()) throw new IllegalArgumentException("Choose an operation in this dimension");
        if (WingmanRegistry.get(row.getUniqueId("Aircraft")) != null) throw new IllegalArgumentException("Recall and stop the native flight before reconciliation");
        Entity entity = world.getEntityFromUuid(row.getUniqueId("Aircraft"));
        FactionCore core = FactionCore.INSTANCE; SimulationRuntime runtime = core == null ? null : core.getSimulation();
        if (runtime == null || !runtime.isLoaded() || runtime.isWritePending()) throw new IllegalArgumentException("Idle simulation writer required");
        SimulationData.Site site = runtime.data().getSite(row.getUniqueId("Site"));
        if (site == null || !site.owner.equals(row.getString("Faction"))) throw new IllegalArgumentException("Operation's home authority changed; review its owner before reconciliation");
        MCH_EntityAircraft aircraft = entity instanceof MCH_EntityAircraft ? (MCH_EntityAircraft)entity : null;
        if (!retire || entity != null) {
            SimulationData.Asset asset = aircraft == null ? null : runtime.activeAsset(aircraft);
            NBTTagCompound assignment = aircraft == null ? null : aircraft.getEntityData().getCompoundTag(ASSIGNMENT);
            BlockPos pad = assignment == null ? null : BlockPos.fromLong(assignment.getLong("Pad"));
            if (asset == null || !site.id.equals(asset.siteId) || !site.owner.equals(asset.owner) || aircraft.isDestroyed()
                    || !ParkedVehicleAccess.mcheliAssigned(aircraft) || !parkedAt(aircraft, pad)
                    || patrolMarker(world, site, aircraft, pad) == null) throw new IllegalArgumentException("Actual assigned airframe must be intact and parked at its valid home marker");
            if (!retire) {
                Entity pilot = world.getEntityFromUuid(row.getUniqueId("Pilot"));
                if (pilot == null || !pilot.isEntityAlive() || pilot.getDistanceSq(aircraft) > 64
                        || !McHeliGround.permittedCrewMount(pilot, aircraft)
                        || com.rdp.militarycore.ai.adapters.NativeActorProviders.hasCallOfTheHive(pilot)) throw new IllegalArgumentException("Original native pilot must be alive and verified beside the recovered airframe");
            }
        }
        long now = world.getTotalWorldTime();
        com.rdp.militarycore.warfare.PersonnelSavedData personnel = com.rdp.militarycore.warfare.PersonnelSavedData.get(world);
        NBTTagCompound person = personnel.find(row.getUniqueId("Pilot"));
        if (!retire && person != null) {
            String state = person.getString("State"); NBTTagList history = person.getTagList("Receipts", 8);
            if ("DEAD".equals(state) || "RETIRED".equals(state) || person.hasUniqueId("Operation") && !id.equals(person.getUniqueId("Operation"))
                    || "MISSING".equals(state) && (history.tagCount() == 0 || !id.toString().equals(history.getStringTagAt(history.tagCount() - 1)) || now < person.getLong("LastTick"))) throw new IllegalArgumentException("Original pilot's career requires a separate personnel review");
        }
        ledger.resolve(id, now, retire);
        if (!retire) {
            if (person != null && person.hasUniqueId("Operation") && id.equals(person.getUniqueId("Operation"))) personnel.release(row.getUniqueId("Pilot"), id, id, true, 0);
            else if (person != null && "MISSING".equals(person.getString("State"))) personnel.recoverMissing(row.getUniqueId("Pilot"), id, now);
        } else if (person != null && person.hasUniqueId("Operation") && id.equals(person.getUniqueId("Operation"))) {
            personnel.release(row.getUniqueId("Pilot"), id, id, false, 0);
        }
        AirSortieData.get(world).close(row.getUniqueId("Aircraft"));
        if (aircraft != null) clearRequest(aircraft.getEntityData().getCompoundTag(ASSIGNMENT));
        world.getMinecraftServer().getWorld(0).getPerWorldStorage().saveAllData(); world.getPerWorldStorage().saveAllData();
        return retire ? "Unresolved airframe retired by operator; no entity deleted, refund or kill credited" : "Native parked recovery reconciled; no mission reward credited";
    }

    private static void launch(MCH_EntityAircraft aircraft, NBTTagCompound assignment, SimulationData.Site site,
                               MarkerRegistry.MarkerInfo marker, BlockPos post, AutonomousState phase) {
        TaxiRoute taxiRoute = aircraft instanceof MCH_EntityPlane
                ? fixedWingRoute((WorldServer) aircraft.world, site, marker) : null;
        if (aircraft instanceof MCH_EntityPlane && taxiRoute == null) {
            setState(assignment, "SUSPENDED", "RUNWAY_ROUTE_REQUIRED");
            return;
        }
        if (!com.rdp.militarycore.simulation.AirSortieData.get((WorldServer) aircraft.world)
                .canRecord(aircraft.getUniqueID())) {
            setState(assignment, "SUSPENDED", "SORTIE_CAPACITY_REACHED");
            return;
        }
        if (!McHeliMissionLedger.prepare(aircraft, assignment, site, post)) return;
        MissionOrder order = new MissionOrder();
        boolean fpv = McHeliFpvCombat.assigned(aircraft);
        boolean interceptor = McHeliInterceptorCombat.assigned(aircraft);
        boolean strike = McHeliStrikeCombat.assigned(aircraft);
        order.missionTypes.add(interceptor ? MissionType.CAP : fpv ? MissionType.STRIKE : strike ? MissionType.CAS : MissionType.RECON);
        if (strike) order.weapons.addAll(MissionType.CAS.defaultWeapons());
        if (interceptor) order.weapons.add("aamissile");
        if (fpv) {
            order.weapons.add("bomb");
            order.strikePasses = 1;
        }
        order.baseId = marker.baseId;
        order.targetX = post.getX() + .5;
        order.targetZ = post.getZ() + .5;
        order.cruiseAlt = post.getY();
        order.orbitRadius = ORBIT;
        order.timeLimitSeconds = 60;
        UUID id = aircraft.getUniqueID();
        synchronized (WingmanRegistry.class) {
            if (WingmanRegistry.get(id) != null) return;
            WingmanRegistry.put(id, new SiteSortie(aircraft, site.id, order, marker, taxiRoute,
                    phase, fpv || interceptor));
        }
        if (!assignment.hasUniqueId("AirSortie") || FactionCore.INSTANCE == null || FactionCore.INSTANCE.warfare() == null) {
            assignment.setUniqueId("AirSortie", UUID.randomUUID());
        }
        if (interceptor) WingmanRegistry.get(id).weaponType = "aamissile";
        assignment.setBoolean(fpv || interceptor ? "FpvSortieAttempted" : "SortieAttempted", true);
        assignment.removeTag("ResumeAirSortie");
        aircraft.throttleDown = false;
        setState(assignment, "CORE_WINGMAN", phase.name());
    }

    /** Saves after a confirmed native release as well as on normal site ticks. */
    public static void persist(MCH_EntityAircraft aircraft) {
        if (!(aircraft.world instanceof WorldServer)) return;
        if (!McHeliMissionLedger.readable((WorldServer)aircraft.world)) return;
        WingmanEntry entry = WingmanRegistry.get(aircraft.getUniqueID());
        if (!(entry instanceof SiteSortie) || ((SiteSortie) entry).aircraft != aircraft) return;
        SiteSortie sortie = (SiteSortie) entry;
        NBTTagCompound assignment = aircraft.getEntityData().getCompoundTag(ASSIGNMENT);
        McHeliMissionLedger.observe(aircraft, assignment, sortie.autoState.name(), sortie.returning());
        if (!assignment.hasUniqueId("AirSortie")) assignment.setUniqueId("AirSortie", UUID.randomUUID());
        NBTTagCompound record = new NBTTagCompound();
        record.setUniqueId("Sortie", Objects.requireNonNull(assignment.getUniqueId("AirSortie")));
        record.setUniqueId("Site", sortie.site);
        record.setInteger("Dimension", aircraft.dimension);
        record.setString("Phase", sortie.autoState.name());
        record.setTag("Assignment", assignment.copy());
        NBTTagList ammunition = createAmmunition(aircraft);
        record.setTag("Ammunition", ammunition);
        record.setLong("Started", sortie.started);
        record.setLong("ReturningSince", sortie.returningSince);
        record.setDouble("TargetX", sortie.autoTargetX);
        record.setDouble("TargetY", sortie.autoTargetY);
        record.setDouble("TargetZ", sortie.autoTargetZ);
        record.setInteger("OrderTimer", sortie.orderTimer);
        record.setInteger("NodeTimer", sortie.missionNodeTimer);
        record.setInteger("StrikePasses", sortie.strikePassesRemaining);
        if (sortie.currentAutoTarget != null) record.setUniqueId("Target", sortie.currentAutoTarget);
        com.rdp.militarycore.simulation.AirSortieData.get((WorldServer) aircraft.world)
                .record(aircraft.getUniqueID(), record);
    }

    @NotNull
    private static NBTTagList createAmmunition(MCH_EntityAircraft aircraft) {
        NBTTagList ammunition = new NBTTagList();
        if (aircraft.getWeapons() != null) {
            for (com.norwood.mcheli.weapon.MCH_WeaponSet weapon : aircraft.getWeapons()) {
                NBTTagCompound round = new NBTTagCompound();
                round.setInteger("Loaded", weapon == null ? 0 : weapon.getAmmo());
                round.setInteger("Reserve", weapon == null ? 0 : weapon.getRestAllAmmoNum());
                ammunition.appendTag(round);
            }
        }
        return ammunition;
    }

    private static void restore(MCH_EntityAircraft aircraft, NBTTagCompound assignment, SimulationData.Site site) {
        WorldServer world = (WorldServer) aircraft.world;
        WingmanEntry prior = WingmanRegistry.get(aircraft.getUniqueID());
        if (prior instanceof SiteSortie && ((SiteSortie) prior).aircraft != aircraft
                && (((SiteSortie) prior).aircraft.world != world
                    || !((SiteSortie) prior).aircraft.isAddedToWorld() || ((SiteSortie) prior).aircraft.isDead)) {
            WingmanRegistry.remove(aircraft.getUniqueID());
            prior = null;
        }
        if (prior != null || site == null || (McHeliFpvCombat.assigned(aircraft) || McHeliInterceptorCombat.assigned(aircraft)
                ? aircraft.getRiddenByEntity() instanceof EntityPlayer || aircraft.getUavStation() != null
                : externallyControlled(aircraft))) return;
        NBTTagCompound record = com.rdp.militarycore.simulation.AirSortieData.get(world).find(aircraft.getUniqueID());
        if (record == null || !site.id.equals(record.getUniqueId("Site"))
                || record.getInteger("Dimension") != world.provider.getDimension()) return;
        if (assignment.hasUniqueId("AirSortie")
                && !Objects.equals(assignment.getUniqueId("AirSortie"), record.getUniqueId("Sortie"))) return;
        NBTTagCompound saved = record.getCompoundTag("Assignment");
        if (!assignment.getString("Duty").equals(saved.getString("Duty"))
                || assignment.getLong("Pad") != saved.getLong("Pad")
                || assignment.getLong("Post") != saved.getLong("Post")) return;
        BlockPos pad = BlockPos.fromLong(assignment.getLong("Pad"));
        BlockPos post = BlockPos.fromLong(assignment.getLong("Post"));
        MarkerRegistry.MarkerInfo marker = patrolMarker(world, site, aircraft, pad);
        if (marker == null || !validRoute(world, site, pad, post)) return;
        AutonomousState phase;
        try {
            phase = AutonomousState.valueOf(record.getString("Phase"));
        } catch (IllegalArgumentException invalid) {
            setState(assignment, "SUSPENDED", "INVALID_SAVED_SORTIE_PHASE");
            return;
        }
        NBTTagCompound current = assignment.copy();
        assignment.merge(saved);
        assignment.setBoolean("InterceptorAmmoInitialized", current.getBoolean("InterceptorAmmoInitialized")
                || saved.getBoolean("InterceptorAmmoInitialized"));
        assignment.setInteger("InterceptorReleases", Math.max(current.getInteger("InterceptorReleases"),
                saved.getInteger("InterceptorReleases")));
        assignment.setInteger("WarReleases", Math.max(current.getInteger("WarReleases"), saved.getInteger("WarReleases")));
        assignment.setLong("WarLastRelease", Math.max(current.getLong("WarLastRelease"), saved.getLong("WarLastRelease")));
        // A newer entity save may already contain a confirmed release absent from the world receipt.
        assignment.setBoolean("FpvAmmoInitialized", current.getBoolean("FpvAmmoInitialized")
                || saved.getBoolean("FpvAmmoInitialized"));
        if (current.getBoolean("FpvPayloadReleased")) {
            assignment.setBoolean("FpvPayloadReleased", true);
            assignment.setLong("FpvPayloadReleasedAt", current.getLong("FpvPayloadReleasedAt"));
            assignment.setString("FpvPayloadReceipt", current.getString("FpvPayloadReceipt"));
            if (current.hasUniqueId("FpvReleasedTarget")) {
                assignment.setUniqueId("FpvReleasedTarget", Objects.requireNonNull(current.getUniqueId("FpvReleasedTarget")));
            }
        }
        launch(aircraft, assignment, site, marker, post, phase);
        WingmanEntry restored = WingmanRegistry.get(aircraft.getUniqueID());
        if (!(restored instanceof SiteSortie)) return;
        SiteSortie sortie = (SiteSortie) restored;
        assignment.setUniqueId("AirSortie", Objects.requireNonNull(record.getUniqueId("Sortie")));
        net.minecraft.nbt.NBTTagList ammunition = record.getTagList("Ammunition", 10);
        com.norwood.mcheli.weapon.MCH_WeaponSet[] weapons = aircraft.getWeapons();
        if (weapons != null) {
            for (int index = 0; index < weapons.length; index++) {
                if (weapons[index] == null) continue;
                NBTTagCompound round = ammunition.getCompoundTagAt(index);
                weapons[index].setAmmo(Math.max(0, Math.min(weapons[index].getAmmo(), round.getInteger("Loaded"))));
                weapons[index].setReserveAmmo(Math.max(0,
                        Math.min(weapons[index].getRestAllAmmoNum(), round.getInteger("Reserve"))));
            }
        }
        sortie.started = record.getLong("Started");
        sortie.returningSince = record.getLong("ReturningSince");
        sortie.autoTargetX = record.getDouble("TargetX");
        sortie.autoTargetY = record.getDouble("TargetY");
        sortie.autoTargetZ = record.getDouble("TargetZ");
        sortie.orderTimer = record.getInteger("OrderTimer");
        sortie.missionNodeTimer = record.getInteger("NodeTimer");
        sortie.strikePassesRemaining = record.getInteger("StrikePasses");
        sortie.currentAutoTarget = record.hasUniqueId("Target") ? record.getUniqueId("Target") : null;
    }
    private static void release(SiteSortie sortie) {
        MCH_EntityAircraft aircraft = sortie.aircraft;
        UUID id = aircraft.getUniqueID();
        synchronized (WingmanRegistry.class) {
            if (WingmanRegistry.get(id) != sortie) return;
            WingmanRegistry.remove(id);
            try { com.rdp.militarycore.simulation.AirSortieData.get((WorldServer) aircraft.world).close(id); }
            catch (com.rdp.militarycore.persistence.ValidatedSavedData.Unavailable unreadable) { /* Keep unreadable receipt untouched. */ }
        }
        if (!externallyControlled(aircraft)) {
            aircraft.throttleUp = false;
            aircraft.throttleDown = false;
        }
    }

    private static void finish(SiteSortie sortie, NBTTagCompound assignment, String reason) {
        if (sortie != null) {
            McHeliMissionLedger.finish(sortie.aircraft, assignment, reason);
            release(sortie);
            clearRequest(assignment);
            assignment.setString("LastAirSortie", reason);
        }
        setState(assignment, "SUSPENDED", reason);
    }

    private static void clearRequest(NBTTagCompound assignment) {
        for (String key : new String[]{"AirSortie", "WarTarget"}) {
            assignment.removeTag(key); assignment.removeTag(key + "Most"); assignment.removeTag(key + "Least");
        }
        assignment.removeTag("WarProfile"); assignment.removeTag("ResumeAirSortie");
    }

    private static void setState(NBTTagCompound assignment, String owner, String state) {
        assignment.setString("AirControlOwner", owner);
        assignment.setString("State", state);
    }

    static boolean canReturn(WorldServer world, SimulationData.Site site, BlockPos position, BlockPos pad) {
        SiteBounds bounds = site.bounds;
        if (position.getX() < bounds.min.getX() - RETURN_MARGIN
                || position.getX() > bounds.max.getX() + RETURN_MARGIN
                || position.getZ() < bounds.min.getZ() - RETURN_MARGIN
                || position.getZ() > bounds.max.getZ() + RETURN_MARGIN
                || position.getY() < bounds.min.getY()
                || position.getY() > ceiling(world, bounds, 32 + RETURN_MARGIN)) return false;
        return RegisteredSites.loaded(world, new SiteBounds(bounds.dimension,
                new BlockPos(Math.min(position.getX(), pad.getX()), bounds.min.getY(),
                        Math.min(position.getZ(), pad.getZ())),
                new BlockPos(Math.max(position.getX(), pad.getX()), bounds.max.getY(),
                        Math.max(position.getZ(), pad.getZ()))));
    }

    static MarkerRegistry.MarkerInfo helipad(WorldServer world, SimulationData.Site site, BlockPos pad) {
        if (site == null) return null;
        BlockPos markerPos = pad.down();
        if (!world.isBlockLoaded(markerPos)) return null;
        TileEntity tile = world.getTileEntity(markerPos);
        if (!(tile instanceof WingmanMarkerTileEntity)) return null;
        WingmanMarkerTileEntity marker = (WingmanMarkerTileEntity) tile;
        if (marker.getMarkerType() != MarkerType.HELIPAD) return null;
        if (marker.getBaseId().isEmpty()) {
            marker.setBaseId(siteMarkerBaseId(site.id, site.bounds.dimension,
                    site.bounds.min.getX(), site.bounds.min.getZ()));
        }
        if (marker.getMarkerId().isEmpty()) {
            marker.setMarkerId(siteMarkerId(markerPos));
        }
        MarkerRegistry.MarkerInfo registered = MarkerRegistry.findByBase(world, marker.getBaseId(), MarkerType.HELIPAD);
        if (registered == null) {
            MarkerRegistry.register(world, markerPos, marker);
            registered = MarkerRegistry.findByBase(world, marker.getBaseId(), MarkerType.HELIPAD);
        }
        return registered != null && markerPos.equals(registered.pos)
                && marker.getMarkerId().equals(registered.id) ? registered : null;
    }

    static MarkerRegistry.MarkerInfo fixedWingParking(WorldServer world, SimulationData.Site site, BlockPos parking) {
        if (site == null || site.bounds.dimension != world.provider.getDimension()
                || !site.bounds.contains(parking)) return null;
        BlockPos markerPos = parking.down();
        if (!world.isBlockLoaded(markerPos, false)) return null;
        TileEntity tile = world.getTileEntity(markerPos);
        if (!(tile instanceof WingmanMarkerTileEntity)) return null;
        WingmanMarkerTileEntity marker = (WingmanMarkerTileEntity) tile;
        if (marker.getMarkerType() != MarkerType.PARKING) return null;
        if (marker.getBaseId().trim().isEmpty()) {
            marker.setBaseId(siteMarkerBaseId(site.id, site.bounds.dimension,
                    site.bounds.min.getX(), site.bounds.min.getZ()));
        }
        if (marker.getMarkerId().trim().isEmpty()) marker.setMarkerId(fixedWingParkingId(markerPos));
        MarkerRegistry.MarkerInfo prior = MarkerRegistry.findById(world, MarkerType.PARKING,
                marker.getMarkerId(), marker.getBaseId());
        if (prior != null && !markerPos.equals(prior.pos)) return null;
        MarkerRegistry.register(world, markerPos, marker);
        MarkerRegistry.MarkerInfo registered = MarkerRegistry.findById(world, MarkerType.PARKING,
                marker.getMarkerId(), marker.getBaseId());
        return registered != null && markerPos.equals(registered.pos)
                && registered.type == MarkerType.PARKING && marker.getBaseId().equals(registered.baseId)
                && marker.getMarkerId().equals(registered.id)
                && fixedWingRoute(world, site, registered) != null ? registered : null;
    }

    private static MarkerRegistry.MarkerInfo patrolMarker(WorldServer world, SimulationData.Site site,
                                                           MCH_EntityAircraft aircraft, BlockPos parking) {
        return aircraft instanceof MCH_EntityPlane
                ? fixedWingParking(world, site, parking) : helipad(world, site, parking);
    }

    private static TaxiRoute fixedWingRoute(WorldServer world, SimulationData.Site site,
                                            MarkerRegistry.MarkerInfo parking) {
        TaxiRoute route = TaxiRouteRegistry.findByParking(world, parking.id);
        if (!matchesFixedWingRoute(route, parking.baseId, parking.id)) return null;
        try {
            McHeliRelocation.facility(world, site, AircraftProfile.Category.FIXED_WING,
                    parking.baseId, parking.id, route.routeId);
        } catch (IllegalArgumentException unavailable) {
            return null;
        }
        return route;
    }

    static boolean matchesFixedWingRoute(TaxiRoute route, String baseId, String parkingId) {
        return route != null && route.routeId != null && !route.routeId.isEmpty()
                && baseId != null && baseId.equals(route.baseId)
                && parkingId != null && parkingId.equals(route.parkingId)
                && route.runwayId != null && !route.runwayId.isEmpty()
                && route.runwayId.equals(route.effectiveArrivalEntry());
    }

    static boolean verifiedParking(boolean fixedWing, AutonomousState state, boolean parked) {
        return parked && (!fixedWing || state == AutonomousState.PARKED);
    }

    static String fixedWingParkingId(BlockPos markerPos) {
        return "fixedwing_parking_x" + coordinateToken(markerPos.getX())
                + "_y" + coordinateToken(markerPos.getY()) + "_z" + coordinateToken(markerPos.getZ());
    }

    static String siteMarkerBaseId(String siteId, int dimension, int minX, int minZ) {
        return "rdp_" + siteId + "_d" + coordinateToken(dimension)
                + "_x" + coordinateToken(minX) + "_z" + coordinateToken(minZ);
    }

    static String siteMarkerBaseId(UUID siteId, int dimension, int minX, int minZ) {
        return siteMarkerBaseId(siteId.toString(), dimension, minX, minZ);
    }

    static String siteMarkerId(BlockPos markerPos) {
        return "fpv_helipad_x" + coordinateToken(markerPos.getX())
                + "_y" + coordinateToken(markerPos.getY()) + "_z" + coordinateToken(markerPos.getZ());
    }

    private static String coordinateToken(int coordinate) {
        return coordinate < 0 ? "m" + -(long) coordinate : "p" + coordinate;
    }
}
