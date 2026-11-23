package com.rdp.militarycore.integration;

import com.norwood.mcheli.aircraft.MCH_EntityAircraft;
import com.norwood.mcheli.helicopter.MCH_EntityHeli;
import com.norwood.mcheli.wingman.block.MarkerType;
import com.norwood.mcheli.wingman.block.WingmanMarkerTileEntity;
import com.norwood.mcheli.wingman.mission.AutonomousState;
import com.norwood.mcheli.wingman.mission.MissionOrder;
import com.norwood.mcheli.wingman.mission.MissionType;
import com.norwood.mcheli.wingman.registry.MarkerRegistry;
import com.norwood.mcheli.wingman.wingman.WingmanEntry;
import com.norwood.mcheli.wingman.wingman.WingmanRegistry;
import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.simulation.CheckpointRecord;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SiteBounds;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

import java.util.UUID;

/** Submits site sorties to Wingman and observes its native phase. */
public final class McHeliAir {
    private static final int MINIMUM_FUEL = 12;
    private static final int ORBIT = 4;
    private static final int RETURN_MARGIN = 16;
    private static final String ASSIGNMENT = ParkedVehicleAccess.MCHELI_ASSIGNMENT;

    private McHeliAir() {}

    private static final class SiteSortie extends WingmanEntry {
        final WorldServer world;
        final UUID site;

        SiteSortie(WorldServer world, UUID site, MissionOrder mission, MarkerRegistry.MarkerInfo pad) {
            this.world = world;
            this.site = site;
            order = mission;
            assignedParkingId = pad.id;
            autoTargetX = pad.pos.getX() + .5;
            autoTargetY = pad.pos.getY() + 1;
            autoTargetZ = pad.pos.getZ() + .5;
            autoState = AutonomousState.VTOL_TAKEOFF;
        }
    }

    static int reserve(int capacity) {
        return Math.max(MINIMUM_FUEL, (capacity + 4) / 5);
    }

    static boolean assigned(MCH_EntityAircraft aircraft) {
        return aircraft instanceof MCH_EntityHeli && ParkedVehicleAccess.mcheliAssigned(aircraft)
                && McHeliGround.Duty.AIR_PATROL.name().equals(
                        aircraft.getEntityData().getCompoundTag(ASSIGNMENT).getString("Duty"));
    }

    static void detach(Entity entity) {
        if (!(entity instanceof MCH_EntityHeli) || !assigned((MCH_EntityAircraft) entity)) return;
        WingmanEntry entry = WingmanRegistry.get(entity.getUniqueID());
        if (entry instanceof SiteSortie && ((SiteSortie) entry).world == entity.world) {
            WingmanRegistry.remove(entity.getUniqueID());
        }
    }

    static boolean onMission(MCH_EntityAircraft aircraft) {
        WingmanEntry entry = WingmanRegistry.get(aircraft.getUniqueID());
        return entry instanceof SiteSortie && ((SiteSortie) entry).world == aircraft.world
                && entry.order != null && entry.autoState == AutonomousState.ON_STATION;
    }

    static boolean inAirspace(SimulationData.Site site, BlockPos pos) {
        SiteBounds bounds = site.bounds;
        return pos.getX() >= bounds.min.getX() && pos.getX() <= bounds.max.getX()
                && pos.getZ() >= bounds.min.getZ() && pos.getZ() <= bounds.max.getZ()
                && pos.getY() >= bounds.min.getY() && pos.getY() <= Math.min(252, bounds.max.getY() + 32);
    }

    static boolean validRoute(WorldServer world, SimulationData.Site site, BlockPos pad, BlockPos post) {
        if (post == null || post.getY() - pad.getY() < 8 || post.getY() - pad.getY() > 32
                || post.distanceSq(pad) > 64 * 64) return false;
        BlockPos min = new BlockPos(Math.min(pad.getX() - 2, post.getX() - ORBIT - 2), pad.getY(),
                Math.min(pad.getZ() - 2, post.getZ() - ORBIT - 2));
        BlockPos max = new BlockPos(Math.max(pad.getX() + 2, post.getX() + ORBIT + 2), post.getY() + 3,
                Math.max(pad.getZ() + 2, post.getZ() + ORBIT + 2));
        return inAirspace(site, min) && inAirspace(site, max)
                && RegisteredSites.loaded(world, new SiteBounds(site.bounds.dimension, min, max));
    }

    static void tick(MCH_EntityAircraft aircraft, NBTTagCompound assignment, SimulationData.Site site) {
        WorldServer world = (WorldServer) aircraft.world;
        UUID id = aircraft.getUniqueID();
        WingmanEntry active = WingmanRegistry.get(id);
        SiteSortie sortie = active instanceof SiteSortie && ((SiteSortie) active).world == world
                ? (SiteSortie) active : null;
        if (site == null || aircraft.isDead || aircraft.isDestroyed()
                || !McHeliGround.permittedCrewMount(aircraft.getRiddenByEntity(), aircraft)) {
            if (sortie != null) WingmanRegistry.remove(id);
            assignment.setString("State", "SITE_OR_CREW_UNAVAILABLE");
            return;
        }

        BlockPos pad = BlockPos.fromLong(assignment.getLong("Pad"));
        BlockPos post = BlockPos.fromLong(assignment.getLong("Post"));
        SimulationData data = FactionCore.INSTANCE.getSimulation().data();
        CheckpointRecord checkpoint = data.getCheckpoint(site.id);
        boolean alert = checkpoint != null && checkpoint.phase == CheckpointRecord.Phase.ENGAGING
                || world.playerEntities.stream().anyMatch(player -> site.bounds.contains(player.getPosition())
                        && SiteCombat.hostile(FactionCore.INSTANCE, data, site.owner, player));
        if (!alert) assignment.setBoolean("SortieAttempted", false);
        MarkerRegistry.MarkerInfo marker = helipad(world, pad);
        boolean loaded = validRoute(world, site, pad, post);
        boolean parked = Math.abs(aircraft.posY - pad.getY()) < 1.5
                && Math.hypot(aircraft.posX - pad.getX() - .5, aircraft.posZ - pad.getZ() - .5) < 1.5;

        if (sortie != null && sortie.order != null) {
            if (!site.id.equals(sortie.site) || !loaded || marker == null
                    || !marker.id.equals(sortie.assignedParkingId) || !marker.baseId.equals(sortie.order.baseId)) {
                WingmanRegistry.remove(id);
                assignment.setString("State", "ROUTE_UNAVAILABLE");
                return;
            }
            BlockPos position = aircraft.getPosition();
            if (!canReturn(world, site, position, pad)) {
                WingmanRegistry.remove(id);
                assignment.setString("State", "RECOVERY_REQUIRED");
                return;
            }
            BlockPos projected = new BlockPos(aircraft.posX + aircraft.motionX * 5,
                    aircraft.posY + aircraft.motionY * 5, aircraft.posZ + aircraft.motionZ * 5);
            boolean outside = !inAirspace(site, position) || !inAirspace(site, projected);
            boolean lowFuel = aircraft.getFuel() <= reserve(aircraft.getMaxFuel());
            if ((!alert || lowFuel || outside) && sortie.autoState != AutonomousState.RTB
                    && sortie.autoState != AutonomousState.VTOL_LAND) {
                // Wingman owns the return path and landing sequence.
                sortie.autoState = AutonomousState.RTB;
                sortie.missionNodeTimer = 0;
                sortie.rtbReason = outside ? "site airspace boundary" : lowFuel ? "site fuel reserve" : "site alert cleared";
            }
            assignment.setString("State", sortie.autoState.name());
            return;
        }

        if (sortie != null) WingmanRegistry.remove(id);
        if (parked && (active == null || sortie != null)) aircraft.throttleDown = true;
        if (active != null && sortie == null) {
            assignment.setString("State", "EXTERNAL_FLIGHT_ORDER");
        } else if (!parked) {
            assignment.setString("State", "RECOVERY_REQUIRED");
        } else if (marker == null || !loaded) {
            assignment.setString("State", marker == null ? "HELIPAD_REQUIRED" : "ROUTE_UNAVAILABLE");
        } else if (aircraft.getFuel() <= reserve(aircraft.getMaxFuel()) + MINIMUM_FUEL) {
            assignment.setString("State", "LOW_FUEL");
        } else if (alert && !assignment.getBoolean("SortieAttempted")) {
            MissionOrder order = new MissionOrder();
            // Native reconnaissance never selects a Wingman weapon target. The site gunner
            // uses the existing faction, visibility, seat and ammunition checks.
            order.missionTypes.add(MissionType.RECON);
            order.baseId = marker.baseId;
            order.targetX = post.getX() + .5;
            order.targetZ = post.getZ() + .5;
            order.cruiseAlt = post.getY();
            order.orbitRadius = ORBIT;
            order.timeLimitSeconds = 60;
            assignment.setBoolean("SortieAttempted", true);
            aircraft.throttleDown = false;
            WingmanRegistry.put(id, new SiteSortie(world, site.id, order, marker));
            assignment.setString("State", "VTOL_TAKEOFF");
        } else {
            assignment.setString("State", "PARKED");
        }
    }

    private static boolean canReturn(WorldServer world, SimulationData.Site site, BlockPos position, BlockPos pad) {
        SiteBounds bounds = site.bounds;
        if (position.getX() < bounds.min.getX() - RETURN_MARGIN
                || position.getX() > bounds.max.getX() + RETURN_MARGIN
                || position.getZ() < bounds.min.getZ() - RETURN_MARGIN
                || position.getZ() > bounds.max.getZ() + RETURN_MARGIN
                || position.getY() < bounds.min.getY()
                || position.getY() > Math.min(252, bounds.max.getY() + 32 + RETURN_MARGIN)) return false;
        return RegisteredSites.loaded(world, new SiteBounds(bounds.dimension,
                new BlockPos(Math.min(position.getX(), pad.getX()), bounds.min.getY(),
                        Math.min(position.getZ(), pad.getZ())),
                new BlockPos(Math.max(position.getX(), pad.getX()), bounds.max.getY(),
                        Math.max(position.getZ(), pad.getZ()))));
    }

    private static MarkerRegistry.MarkerInfo helipad(WorldServer world, BlockPos pad) {
        BlockPos markerPos = pad.down();
        if (!world.isBlockLoaded(markerPos)) return null;
        TileEntity tile = world.getTileEntity(markerPos);
        if (!(tile instanceof WingmanMarkerTileEntity)) return null;
        WingmanMarkerTileEntity marker = (WingmanMarkerTileEntity) tile;
        if (marker.getMarkerType() != MarkerType.HELIPAD || marker.getBaseId().isEmpty()
                || marker.getMarkerId().isEmpty()) return null;
        MarkerRegistry.MarkerInfo registered = MarkerRegistry.findByBase(world, marker.getBaseId(), MarkerType.HELIPAD);
        if (registered == null) {
            MarkerRegistry.register(world, markerPos, marker);
            registered = MarkerRegistry.findByBase(world, marker.getBaseId(), MarkerType.HELIPAD);
        }
        return registered != null && markerPos.equals(registered.pos)
                && marker.getMarkerId().equals(registered.id) ? registered : null;
    }
}
