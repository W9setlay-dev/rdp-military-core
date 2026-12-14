package com.rdp.militarycore.integration;

import com.norwood.mcheli.aircraft.MCH_AircraftInfo;
import com.norwood.mcheli.aircraft.MCH_EntityAircraft;
import com.norwood.mcheli.aircraft.MCH_EntitySeat;
import com.norwood.mcheli.aircraft.MCH_ItemAircraft;
import com.norwood.mcheli.helicopter.MCH_ItemHeli;
import com.norwood.mcheli.mob.MCH_EntityGunner;
import com.norwood.mcheli.plane.MCP_ItemPlane;
import com.norwood.mcheli.tank.MCH_EntityTank;
import com.norwood.mcheli.tank.MCH_ItemTank;
import com.norwood.mcheli.vehicle.MCH_ItemVehicle;
import com.norwood.mcheli.weapon.MCH_WeaponInfo;
import com.norwood.mcheli.weapon.MCH_WeaponMachineGun1;
import com.norwood.mcheli.weapon.MCH_WeaponMachineGun2;
import com.norwood.mcheli.weapon.MCH_WeaponSet;
import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.simulation.EventExecution;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import com.rdp.militarycore.simulation.SiteBounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.util.Comparator;
import java.util.Objects;
import java.util.UUID;

public final class McHeliGround {
    public interface GunnerGuarded {}
    public interface AccessGuarded {}
    public interface TankControl {}
    private static final String ASSIGNMENT = ParkedVehicleAccess.MCHELI_ASSIGNMENT;
    private static final String CREW = "RdpMcHeliCrewVehicle";
    private static final int RANGE = 28;
    private static final java.util.Map<MCH_EntityTank, RouteProgress> ROUTES = new java.util.WeakHashMap<>();

    private static final class RouteProgress {
        final BlockPos destination;
        final java.util.ArrayDeque<BlockPos> waypoints;
        final long retryAt;

        RouteProgress(BlockPos destination, java.util.List<BlockPos> points, long retryAt) {
            this.destination = destination;
            this.waypoints = new java.util.ArrayDeque<>(points);
            this.retryAt = retryAt;
        }
    }

    private McHeliGround() {}

    enum Duty { PARKED, TURRET, FRONTLINE, AIR_PATROL, FPV, INTERCEPTOR, TRANSPORT }

    static boolean allowsGunnerEngagement(String duty) {
        return Duty.TURRET.name().equals(duty) || Duty.FRONTLINE.name().equals(duty);
    }

    private static MCH_ItemAircraft item(RcSiteConfig.Slot slot) {
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(slot.type));
        return item instanceof MCH_ItemTank || item instanceof MCH_ItemVehicle || item instanceof MCH_ItemHeli
                || item instanceof MCP_ItemPlane ? (MCH_ItemAircraft) item : null;
    }

    static boolean supportsAutonomousAirPatrol(Class<?> itemClass, boolean uav) {
        return !uav && itemClass != null
                && (MCH_ItemHeli.class.isAssignableFrom(itemClass)
                || MCP_ItemPlane.class.isAssignableFrom(itemClass));
    }

    static boolean isFixedWing(RcSiteConfig.Slot slot) {
        return item(slot) instanceof MCP_ItemPlane;
    }

    static String diagnose(RcSiteConfig.Slot slot) {
        if (slot.duty == Duty.FPV) return McHeliFpvCombat.diagnose(slot);
        if (slot.duty == Duty.INTERCEPTOR) return McHeliInterceptorCombat.diagnose(slot);
        if (!McHeliVehicleProvider.isVerified()) return "Verified McHeliCE provider required";
        if (!AccessGuarded.class.isAssignableFrom(MCH_EntityAircraft.class)
                || !GunnerGuarded.class.isAssignableFrom(MCH_EntityGunner.class)) {
            return "McHeliCE site hooks unavailable";
        }
        MCH_ItemAircraft item = item(slot);
        MCH_AircraftInfo info = item == null ? null : item.getAircraftInfo();
        if (info == null) return "Unknown native McHeliCE site item " + slot.type;
        if (slot.duty == Duty.AIR_PATROL && !supportsAutonomousAirPatrol(item.getClass(), info.isUAV)) {
            return "Air patrol requires a supported crewed helicopter or fixed-wing aircraft; native UAVs are unsupported";
        }
        if (slot.duty == Duty.AIR_PATROL
                && Math.min(info.maxFuel, slot.initialPower) <= McHeliAir.reserve(info.maxFuel)) {
            return "Air patrol requires finite fuel above reserve";
        }
        if ((slot.duty == Duty.FRONTLINE || slot.duty == Duty.TRANSPORT) && (!(item instanceof MCH_ItemTank)
                || !TankControl.class.isAssignableFrom(MCH_EntityTank.class))) {
            return "Frontline movement requires a McHeliCE tank chassis";
        }
        if (slot.duty == Duty.TRANSPORT && passengerCapacity(slot.type) == 0) {
            return "Transport requires a McHeliCE tank chassis with passenger seats: " + slot.type;
        }
        if (slot.duty == Duty.TURRET && (!(info instanceof com.norwood.mcheli.vehicle.MCH_VehicleInfo)
                || ((com.norwood.mcheli.vehicle.MCH_VehicleInfo) info).isEnableMove)) {
            return "Turret assignment requires a fixed McHeliCE vehicle";
        }
        if (slot.gunnerSeat >= info.getNumSeat() || !hasTexture(info, slot.texture)) {
            return "Unavailable McHeliCE gunner seat or texture for " + slot.type;
        }
        return null;
    }

    private static boolean hasTexture(MCH_AircraftInfo info, String texture) {
        if (texture.isEmpty() || texture.equals(info.name)) return true;
        String directory = info instanceof com.norwood.mcheli.vehicle.MCH_VehicleInfo ? "vehicles"
                : info instanceof com.norwood.mcheli.helicopter.MCH_HeliInfo ? "helicopters" : "tanks";
        if (texture.startsWith(info.name + "_") && MCH_EntityAircraft.class.getResource(
                "/assets/mcheli/textures/" + directory + "/" + texture + ".png") != null) return true;
        String next = info.getNextTextureName(info.name);
        for (int i = 0; i < 64 && !info.name.equals(next); i++) {
            if (texture.equals(next)) return true;
            next = info.getNextTextureName(next);
        }
        return false;
    }

    static Entity create(WorldServer world, RcSiteConfig.Slot slot, BlockPos pos,
                                     BlockPos post, EnumFacing facing) {
        MCH_ItemAircraft item = item(slot);
        MCH_EntityAircraft vehicle = item.createAircraft(world, pos.getX() + .5, pos.getY(),
                pos.getZ() + .5, new ItemStack(item));
        if (vehicle == null) return null;
        vehicle.setLocationAndAngles(vehicle.posX, vehicle.posY, vehicle.posZ, facing.getHorizontalAngle(), 0);
        vehicle.setRotYaw(facing.getHorizontalAngle());
        vehicle.changeType(vehicle.getTypeName());
        if (vehicle.isDead || vehicle.getAcInfo() == null) return null;
        vehicle.setTextureName(slot.texture.isEmpty() ? vehicle.getAcInfo().name : slot.texture);
        vehicle.setCommonStatus(3, false);
        vehicle.setCommonStatus(4, false);
        vehicle.setFuel(Math.min(slot.initialPower, vehicle.getMaxFuel()));
        if (slot.duty == Duty.FPV && !McHeliFpvCombat.loadoutMatches(vehicle)
                || slot.duty == Duty.INTERCEPTOR && McHeliInterceptorCombat.weapon(vehicle) == null) {
            vehicle.setDead();
            return null;
        }
        NBTTagCompound assignment = new NBTTagCompound();
        assignment.setString("Duty", slot.duty.name());
        assignment.setLong("Pad", pos.toLong());
        if (post != null) assignment.setLong("Post", post.toLong());
        assignment.setInteger("GunnerSeat", slot.gunnerSeat);
        assignment.setInteger("InitialAmmo", slot.ammunition);
        assignment.setString("State", "PARKED");
        vehicle.getEntityData().setTag(ASSIGNMENT, assignment);
        return vehicle;
    }

    public static boolean crew(Entity entity) {
        return entity instanceof MCH_EntityGunner && entity.getEntityData().hasUniqueId(CREW);
    }

    private static MCH_EntityAircraft parent(Entity mount) {
        if (mount instanceof MCH_EntityAircraft) return (MCH_EntityAircraft) mount;
        if (mount instanceof MCH_EntitySeat) return ((MCH_EntitySeat) mount).getParent();
        return null;
    }

    public static boolean permittedCrewMount(Entity rider, Entity mount) {
        MCH_EntityAircraft vehicle = parent(mount);
        int customSeat = mount instanceof MCH_EntitySeat ? ((MCH_EntitySeat)mount).seatID + 1 : 0;
        if (vehicle != null && net.minecraftforge.fml.common.Loader.isModLoaded("customnpcs")
                && CustomNpcCrew.permitted(rider, vehicle, customSeat)) return true;
        if (!crew(rider)) return false;
        if (vehicle == null || rider.world != vehicle.world || !ParkedVehicleAccess.mcheliAssigned(vehicle)
                || !vehicle.getUniqueID().equals(rider.getEntityData().getUniqueId(CREW))) return false;
        int seat = mount instanceof MCH_EntitySeat ? ((MCH_EntitySeat) mount).seatID + 1 : 0;
        NBTTagCompound assignment = vehicle.getEntityData().getCompoundTag(ASSIGNMENT);
        // Forge restores NBT passengers before the chunk's entities join the world.
        return rider.getEntityData().getInteger("RdpMcHeliCrewSeat") == seat
                && crewId(vehicle, seat).equals(rider.getUniqueID()) && assignment.getBoolean("Crew" + seat);
    }

    static boolean permittedPassengerMount(Entity rider, Entity mount) {
        MCH_EntityAircraft vehicle = parent(mount);
        return vehicle instanceof MCH_EntityTank && mount instanceof MCH_EntitySeat
                && McHeliTransport.permits((MCH_EntityTank) vehicle, (MCH_EntitySeat) mount, rider);
    }

    static boolean permitsCrewDamage(Entity source, Entity target) {
        if (!crew(source)) return false;
        return canEngage((MCH_EntityGunner) source, parent(source.getRidingEntity()), target);
    }

    public static Entity mountedVehicle(Entity mount) { return parent(mount); }

    /** A vehicle contributes visual evidence only through a present authorized living crew member. */
    public static EntityLivingBase sensorEyes(Entity entity) {
        if (!(entity instanceof MCH_EntityAircraft) || !ParkedVehicleAccess.mcheliAssigned(entity)) return null;
        MCH_EntityAircraft aircraft = (MCH_EntityAircraft)entity;
        SimulationData.Site home = site(aircraft, false);
        if (home == null || aircraft.isDestroyed() || !runtime(aircraft).data().serviceAvailable(home.id)) return null;
        for (int seat = 0; seat <= Math.min(aircraft.getSeatNum(), 32); seat++) {
            Entity rider = aircraft.getEntityBySeatId(seat), mount = seat == 0 ? aircraft : aircraft.getSeat(seat - 1);
            if (rider instanceof EntityLivingBase && rider.isEntityAlive() && permittedCrewMount(rider, mount)
                    && !com.rdp.militarycore.ai.adapters.NativeActorProviders.hasCallOfTheHive(rider)
                    && com.rdp.militarycore.warfare.PersonnelSavedData.get((WorldServer)aircraft.world).ready(rider.getUniqueID(), aircraft.world.getTotalWorldTime())) return (EntityLivingBase)rider;
        }
        return null;
    }

    public static boolean mayUse(Entity entity, EntityPlayer player) {
        if (ParkedVehicleAccess.mcheliAssigned(entity)
                && (Duty.FPV.name().equals(entity.getEntityData().getCompoundTag(ASSIGNMENT).getString("Duty"))
                || Duty.INTERCEPTOR.name().equals(entity.getEntityData().getCompoundTag(ASSIGNMENT).getString("Duty")))) {
            return false;
        }
        SimulationRuntime runtime = runtime(entity);
        if (runtime == null || !ParkedVehicleAccess.permitted(entity, player)) return false;
        SimulationData.Asset asset = runtime.activeAsset(entity);
        return asset != null && !SiteCombat.hostile(FactionCore.INSTANCE, runtime.data(), asset.owner, player);
    }

    static SimulationRuntime runtime(Entity vehicle) {
        if (!(vehicle.world instanceof WorldServer) || FactionCore.INSTANCE == null
                || !Objects.requireNonNull(vehicle.world.getMinecraftServer()).isCallingFromMinecraftThread()) return null;
        return FactionCore.INSTANCE.getSimulation();
    }

    private static SimulationData.Site site(MCH_EntityAircraft vehicle) {
        return site(vehicle, true);
    }

    private static SimulationData.Site site(MCH_EntityAircraft vehicle, boolean requirePosition) {
        SimulationRuntime runtime = runtime(vehicle);
        if (runtime == null || !runtime.isLoaded() || runtime.data().getReadError() != null
                || runtime.data().requiresMigration()) return null;
        SimulationData.Asset asset = runtime.activeAsset(vehicle);
        if (asset == null || !Objects.equals(vehicle.getEntityData().getUniqueId(SiteDeployment.VEHICLE_SITE), asset.siteId)) {
            return null;
        }
        SimulationData.Site site = runtime.data().getSite(asset.siteId);
        return site != null && site.owner.equals(asset.owner) && runtime.data().canUseSite(site.id)
                && (!requirePosition || (McHeliAir.assigned(vehicle)
                        ? McHeliAir.inAirspace((WorldServer) vehicle.world, site, vehicle.getPosition())
                        : site.bounds.contains(vehicle.getPosition()))) ? site : null;
    }

    static void tick(Entity entity) {
        if (!ParkedVehicleAccess.mcheliAssigned(entity) || !(entity instanceof MCH_EntityAircraft)) return;
        MCH_EntityAircraft vehicle = (MCH_EntityAircraft) entity;
        NBTTagCompound assignment = vehicle.getEntityData().getCompoundTag(ASSIGNMENT);
        Duty duty = Duty.valueOf(assignment.getString("Duty"));
        if (vehicle.world.getTotalWorldTime() % 10 == 0) {
            for (int seat = 0; seat <= vehicle.getSeatNum(); seat++) {
                Entity rider = vehicle.getEntityBySeatId(seat);
                if (rider instanceof EntityPlayer && !mayUse(vehicle, (EntityPlayer) rider)) {
                    rider.dismountRidingEntity();
                }
            }
        }
        if (duty == Duty.PARKED) return;
        if (McHeliConvoys.assigned(vehicle)) return;
        if (McHeliConvoys.awaitingRestoration(vehicle)) return;
        boolean autonomousAircraft = duty == Duty.AIR_PATROL || duty == Duty.FPV || duty == Duty.INTERCEPTOR;
        SimulationData.Site site = site(vehicle, !autonomousAircraft);
        boolean providerVerified = duty == Duty.FPV ? McHeliVehicleProvider.isFpvVerified()
                : duty == Duty.INTERCEPTOR ? McHeliVehicleProvider.isInterceptorVerified() : McHeliVehicleProvider.isVerified();
        if (site == null || vehicle.isDestroyed() || !providerVerified) {
            if (autonomousAircraft) {
                McHeliAir.tick(vehicle, assignment, null);
                return;
            }
            stop(vehicle, assignment, "SITE_UNAVAILABLE");
            return;
        }
        if (duty == Duty.FPV || duty == Duty.INTERCEPTOR) {
            McHeliAir.tick(vehicle, assignment, site);
            return;
        }
        int seat = assignment.getInteger("GunnerSeat");
        boolean pilotDuty = duty == Duty.FRONTLINE || duty == Duty.AIR_PATROL || duty == Duty.TRANSPORT;
        if (duty != Duty.AIR_PATROL
                || McHeliAir.inAirspace((WorldServer) vehicle.world, site, vehicle.getPosition())) {
            if (pilotDuty) commission(vehicle, assignment, 0);
            if (seat >= 0 && (!pilotDuty || seat != 0)) commission(vehicle, assignment, seat);
        }
        if (duty == Duty.AIR_PATROL) McHeliAir.tick(vehicle, assignment, site);
        if (duty == Duty.TURRET) {
            assignment.setString("State", crew(vehicle.getEntityBySeatId(seat)) ? "ON_STATION" : "UNCREWED");
        }
    }

    public static void control(MCH_EntityTank vehicle) {
        if (vehicle.world.isRemote || !ParkedVehicleAccess.mcheliAssigned(vehicle)) return;
        if (McHeliConvoys.assigned(vehicle)) { McHeliConvoys.control(vehicle); return; }
        if (McHeliConvoys.awaitingRestoration(vehicle)) return;
        NBTTagCompound assignment = vehicle.getEntityData().getCompoundTag(ASSIGNMENT);
        if (Duty.TRANSPORT.name().equals(assignment.getString("Duty"))) {
            McHeliTransport.control(vehicle, assignment, site(vehicle));
            return;
        }
        if (!Duty.FRONTLINE.name().equals(assignment.getString("Duty"))) return;
        SimulationData.Site site = site(vehicle);
        if (site == null || vehicle.isDestroyed()) stop(vehicle, assignment, "SITE_UNAVAILABLE");
        else if (assignment.hasUniqueId("PatrolEvent")) controlPatrol(vehicle, assignment, site);
        else drive(vehicle, assignment, site, SiteCombat.frontlineAlert(FactionCore.INSTANCE,
                (WorldServer) vehicle.world, site));
    }

    public static boolean canStartPatrol(Entity entity, String definition, SimulationData.Site home) {
        return readyGroundVehicle(entity, definition, home, Duty.FRONTLINE);
    }

    public static boolean canStartTransport(Entity entity, String definition, SimulationData.Site home) {
        return readyGroundVehicle(entity, definition, home, Duty.TRANSPORT)
                && ((MCH_EntityTank) entity).isCreatedSeats() && McHeliTransport.readyForReservation((MCH_EntityTank) entity);
    }

    public static int passengerCapacity(String definition) {
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(definition));
        MCH_AircraftInfo info = item instanceof MCH_ItemTank ? ((MCH_ItemTank) item).getAircraftInfo() : null;
        if (info == null) return 0;
        int capacity = 0;
        for (int seat = 1; seat < Math.min(info.getNumSeat(), 32); seat++) {
            if (!info.seatList.get(seat).gunner && !info.seatList.get(seat).switchgunner) capacity++;
        }
        return capacity;
    }

    private static boolean readyGroundVehicle(Entity entity, String definition, SimulationData.Site home, Duty duty) {
        if (!(entity instanceof MCH_EntityTank) || !McHeliVehicleProvider.isVerified()
                || !ParkedVehicleAccess.mcheliAssigned(entity)) return false;
        MCH_EntityTank tank = (MCH_EntityTank) entity;
        NBTTagCompound assignment = tank.getEntityData().getCompoundTag(ASSIGNMENT);
        return duty.name().equals(assignment.getString("Duty"))
                && !McHeliConvoys.assigned(tank)
                && !McHeliConvoys.awaitingRestoration(tank)
                && definition.equals("mcheli:" + tank.getTypeName()) && assignment.hasKey("Post", 4)
                && assignment.hasKey("Pad", 4) && home.bounds.contains(tank.getPosition())
                && !tank.isDestroyed() && permittedCrewMount(tank.getRiddenByEntity(), tank) && tank.getFuel() > 1
                && !tank.isInfinityFuel(tank.getRiddenByEntity(), true);
    }

    public static void startPatrol(Entity entity, UUID event) {
        NBTTagCompound assignment = entity.getEntityData().getCompoundTag(ASSIGNMENT);
        assignment.setUniqueId("PatrolEvent", event);
        assignment.setBoolean("PatrolReturning", false);
        assignment.removeTag("PatrolBlockedSince");
        assignment.removeTag("PatrolResult");
    }

    public static String patrolResult(Entity entity, UUID event) {
        if (!(entity instanceof MCH_EntityTank)) return "";
        NBTTagCompound assignment = entity.getEntityData().getCompoundTag(ASSIGNMENT);
        if (!event.equals(assignment.getUniqueId("PatrolEvent"))) return "";
        return ((MCH_EntityTank) entity).isDestroyed() ? "patrol_vehicle_destroyed" : assignment.getString("PatrolResult");
    }

    private static void controlPatrol(MCH_EntityTank vehicle, NBTTagCompound assignment, SimulationData.Site home) {
        UUID id = assignment.getUniqueId("PatrolEvent");
        EventExecution execution = Objects.requireNonNull(runtime(vehicle)).data().getEventExecution(id);
        if (execution == null || execution.phase.terminal()
                || !("entity/" + vehicle.getUniqueID()).equals(execution.assignedLauncher)
                || !home.id.equals(execution.supplySite)) {
            assignment.removeTag("PatrolEventMost");
            assignment.removeTag("PatrolEventLeast");
            ROUTES.remove(vehicle);
            stop(vehicle, assignment, "PATROL_RELEASED");
            return;
        }
        if (!assignment.getString("PatrolResult").isEmpty()) return;
        if (vehicle.getRiddenByEntity() instanceof EntityPlayer) {
            assignment.setString("PatrolResult", "player_took_control");
            ROUTES.remove(vehicle);
            return;
        }
        boolean returning = assignment.getBoolean("PatrolReturning");
        drive(vehicle, assignment, home, !returning);
        switch (assignment.getString("State")) {
            case "AT_FRONTLINE":
                assignment.setBoolean("PatrolReturning", true);
                break;
            case "PARKED":
                if (returning) assignment.setString("PatrolResult", "returned");
                break;
            case "NO_CREW_OR_FUEL":
                assignment.setString("PatrolResult", "patrol_crew_or_fuel_lost");
                break;
            case "ROUTE_BLOCKED":
                long now = vehicle.world.getTotalWorldTime();
                if (!assignment.hasKey("PatrolBlockedSince", 4)) assignment.setLong("PatrolBlockedSince", now);
                if (now - assignment.getLong("PatrolBlockedSince") >= 100) {
                    assignment.setString("PatrolResult", "patrol_route_blocked");
                }
                return;
            default:
                break;
        }
        assignment.removeTag("PatrolBlockedSince");
    }

    private static UUID crewId(MCH_EntityAircraft vehicle, int seat) {
        return RegisteredSites.uuid("mcheli-crew:" + vehicle.getUniqueID() + ":" + seat);
    }

    private static void commission(MCH_EntityAircraft vehicle, NBTTagCompound assignment, int seatId) {
        String commissioned = "Crew" + seatId;
        if (assignment.getBoolean(commissioned) || vehicle.getAcInfo() == null) return;
        Entity seat = seatId == 0 ? vehicle : vehicle.getSeat(seatId - 1);
        if (seat == null || seat.isDead || seat.isBeingRidden() || !vehicle.isCreatedSeats()) return;
        WorldServer world = (WorldServer) vehicle.world;
        UUID id = crewId(vehicle, seatId);
        assignment.setBoolean(commissioned, true);
        if (world.getEntityFromUuid(id) != null) return;
        MCH_EntityGunner gunner = new MCH_EntityGunner(world, vehicle.posX, vehicle.posY, vehicle.posZ);
        gunner.setUniqueId(id);
        gunner.getEntityData().setUniqueId(CREW, vehicle.getUniqueID());
        gunner.getEntityData().setInteger("RdpMcHeliCrewSeat", seatId);
        if (!(gunner instanceof GunnerGuarded) || !world.spawnEntity(gunner) || !gunner.startRiding(seat, true)) {
            gunner.setDead();
            return;
        }
        vehicle.initCurrentWeapon(gunner);
        if (seatId == assignment.getInteger("GunnerSeat")) {
            MCH_WeaponSet weapon = vehicle.getCurrentWeapon(gunner);
            if (finiteGun(weapon)) {
                int rounds = Math.min(assignment.getInteger("InitialAmmo"), weapon.getMaxAmmo());
                int magazine = Math.min(rounds, weapon.getMagSize());
                weapon.setAmmo(magazine);
                weapon.setReserveAmmo(rounds - magazine);
                vehicle.setGunnerStatus(true);
            }
        }
    }

    static void drive(MCH_EntityTank vehicle, NBTTagCompound assignment,
                              SimulationData.Site site, boolean alert) {
        Entity pilot = vehicle.getRiddenByEntity();
        if (pilot instanceof EntityPlayer) {
            ROUTES.remove(vehicle);
            return;
        }
        if (!permittedCrewMount(pilot, vehicle) || vehicle.getFuel() <= 1 || vehicle.isInfinityFuel(pilot, true)) {
            stop(vehicle, assignment, "NO_CREW_OR_FUEL");
            return;
        }
        WorldServer world = (WorldServer) vehicle.world;
        BlockPos destination = BlockPos.fromLong(assignment.getLong(alert ? "Post" : "Pad"));
        double dx = destination.getX() + .5 - vehicle.posX;
        double dz = destination.getZ() + .5 - vehicle.posZ;
        if (dx * dx + dz * dz < 1.5 && Math.abs(vehicle.posY - destination.getY()) < 1.25) {
            ROUTES.remove(vehicle);
            stop(vehicle, assignment, alert ? "AT_FRONTLINE" : "PARKED");
            return;
        }
        RouteProgress progress = ROUTES.get(vehicle);
        if (progress != null && !progress.destination.equals(destination)) {
            ROUTES.remove(vehicle);
            progress = null;
        }
        BlockPos waypoint = progress == null ? null : nextWaypoint(vehicle, progress);
        if (waypoint != null && !clearSegment(vehicle, site.bounds, waypoint)) {
            progress.waypoints.clear();
            waypoint = null;
        }
        if (waypoint == null && !clearSegment(vehicle, site.bounds, destination)) {
            long now = world.getTotalWorldTime();
            if (progress == null || now >= progress.retryAt) {
                java.util.List<BlockPos> points = GroundRoute.find(vehicle.getPosition(), destination,
                        pos -> passable(vehicle, site.bounds, pos.getX() + .5, pos.getZ() + .5),
                        pos -> clearSegment(vehicle, site.bounds, pos));
                progress = new RouteProgress(destination, points, now + 40);
                ROUTES.put(vehicle, progress);
                waypoint = nextWaypoint(vehicle, progress);
            }
            if (waypoint == null || !clearSegment(vehicle, site.bounds, waypoint)) {
                stop(vehicle, assignment, "ROUTE_BLOCKED");
                return;
            }
        }
        if (waypoint != null) {
            dx = waypoint.getX() + .5 - vehicle.posX;
            dz = waypoint.getZ() + .5 - vehicle.posZ;
        }
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float turn = MathHelper.wrapDegrees(yaw - vehicle.getYaw());
        vehicle.setRotYaw(vehicle.getYaw() + MathHelper.clamp(turn, -5, 5));
        vehicle.setBrake(Math.abs(turn) > 18 || vehicle.getCurrentThrottle() > .30);
        vehicle.throttleUp = Math.abs(turn) <= 18 && vehicle.getCurrentThrottle() < .22;
        assignment.setString("State", waypoint != null ? "REROUTING" : alert ? "TO_FRONTLINE" : "RETURNING");
    }

    private static BlockPos nextWaypoint(MCH_EntityTank vehicle, RouteProgress progress) {
        BlockPos waypoint;
        while ((waypoint = progress.waypoints.peekFirst()) != null) {
            double dx = waypoint.getX() + .5 - vehicle.posX;
            double dz = waypoint.getZ() + .5 - vehicle.posZ;
            if (dx * dx + dz * dz > .16) return waypoint;
            progress.waypoints.removeFirst();
        }
        return null;
    }

    private static boolean clearSegment(MCH_EntityTank vehicle, SiteBounds area, BlockPos target) {
        double dx = target.getX() + .5 - vehicle.posX;
        double dz = target.getZ() + .5 - vehicle.posZ;
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < .001) return true;
        for (int halfBlocks = 1; halfBlocks <= 3; halfBlocks++) {
            double scale = Math.min(halfBlocks * .5 / length, 1);
            if (!passable(vehicle, area, vehicle.posX + dx * scale, vehicle.posZ + dz * scale)) return false;
        }
        return true;
    }

    private static boolean passable(MCH_EntityTank vehicle, SiteBounds area, double x, double z) {
        WorldServer world = (WorldServer) vehicle.world;
        AxisAlignedBB next = vehicle.getEntityBoundingBox().offset(x - vehicle.posX, 0, z - vehicle.posZ);
        BlockPos ahead = new BlockPos(x, vehicle.posY, z);
        BlockPos min = new BlockPos(next.minX, next.minY, next.minZ);
        BlockPos max = new BlockPos(next.maxX - .001, next.maxY - .001, next.maxZ - .001);
        return area.contains(min) && area.contains(max)
                && RegisteredSites.loaded(world, new SiteBounds(vehicle.dimension, min, max))
                && world.getBlockState(ahead.down()).isSideSolid(world, ahead.down(), EnumFacing.UP)
                && !world.containsAnyLiquid(next)
                && (Duty.TRANSPORT.name().equals(vehicle.getEntityData().getCompoundTag(ASSIGNMENT).getString("Duty"))
                        ? McHeliTransport.clearOfCollisions(world, vehicle, next)
                        : world.getCollisionBoxes(vehicle, next).isEmpty()
                        && world.getEntitiesWithinAABB(EntityLivingBase.class, next,
                                candidate -> candidate != null && !vehicle.isMountedEntity(candidate)).isEmpty());
    }

    static void stop(MCH_EntityAircraft vehicle, NBTTagCompound assignment, String reason) {
        if (!(vehicle.getRiddenByEntity() instanceof EntityPlayer)) {
            vehicle.throttleUp = false;
            vehicle.throttleDown = false;
            vehicle.moveLeft = false;
            vehicle.moveRight = false;
            vehicle.setBrake(true);
        }
        assignment.setString("State", reason);
    }

    private static boolean finiteGun(MCH_WeaponSet weapon) {
        if (weapon == null || weapon.getMagSize() <= 0) return false;
        if (!(weapon.getCurrentWeapon() instanceof MCH_WeaponMachineGun1)
                && !(weapon.getCurrentWeapon() instanceof MCH_WeaponMachineGun2)) return false;
        MCH_WeaponInfo info = weapon.getInfo();
        return info != null && info.explosion <= 0 && info.explosionInWater <= 0 && info.explosionBlock <= 0;
    }

    public static boolean canEngage(MCH_EntityGunner gunner, MCH_EntityAircraft vehicle, Entity target) {
        if (vehicle == null || target == null || !target.isEntityAlive() || target.world != vehicle.world
                || vehicle.isDestroyed() || target.getDistanceSq(vehicle) > RANGE * RANGE
                || !permittedCrewMount(gunner, gunner.getRidingEntity()) || vehicle.isMountedEntity(target)) {
            return false;
        }
        if (McHeliConvoys.awaitingRestoration(vehicle)) return false;
        SimulationData.Site site = McHeliConvoys.assigned(vehicle) ? McHeliConvoys.combatHome(vehicle) : site(vehicle);
        String duty = vehicle.getEntityData().getCompoundTag(ASSIGNMENT).getString("Duty");
        if (site == null || !(vehicle.world instanceof WorldServer)
                || McHeliAir.assigned(vehicle) && !McHeliAir.onMission(vehicle)) return false;
        if (!allowsGunnerEngagement(duty)) return false;
        if (McHeliConvoys.assigned(vehicle) && !McHeliConvoys.observedTarget(vehicle, target)) return false;
        if (target instanceof net.minecraft.entity.player.EntityPlayer) {
            return SiteCombat.permitsPlayerPursuit(FactionCore.INSTANCE, (WorldServer) vehicle.world, site,
                    gunner, target);
        }
        return (McHeliConvoys.assigned(vehicle) || site.bounds.contains(target.getPosition()))
                && SiteCombat.hostile(FactionCore.INSTANCE, Objects.requireNonNull(runtime(vehicle)).data(), site.owner, target)
                && (McHeliConvoys.assigned(vehicle) || Duty.TURRET.name().equals(duty) || SiteCombat.frontlineTarget(
                        FactionCore.INSTANCE, (WorldServer) vehicle.world, site, target));
    }

    public static EntityLivingBase target(MCH_EntityGunner gunner, MCH_EntityAircraft vehicle) {
        NBTTagCompound assignment = vehicle.getEntityData().getCompoundTag(ASSIGNMENT);
        MCH_WeaponSet weapon = vehicle.getCurrentWeapon(gunner);
        if ((McHeliConvoys.assigned(vehicle) ? McHeliConvoys.combatHome(vehicle) : site(vehicle)) == null || vehicle.getSeatIdByEntity(gunner) != assignment.getInteger("GunnerSeat")
                || !finiteGun(weapon) || vehicle.isInfinityAmmo(gunner)) return null;
        if (gunner.targetEntity instanceof EntityLivingBase && canEngage(gunner, vehicle, gunner.targetEntity)
                && gunner.canEntityBeSeen(gunner.targetEntity)) return (EntityLivingBase) gunner.targetEntity;
        if (gunner.ticksExisted % 10 != 0) return null;
        return vehicle.world.getEntitiesWithinAABB(EntityLivingBase.class, vehicle.getEntityBoundingBox().grow(RANGE),
                candidate -> canEngage(gunner, vehicle, candidate) && gunner.canEntityBeSeen(candidate)).stream()
                .min(Comparator.comparingDouble(gunner::getDistanceSq)).orElse(null);
    }

    public static String status(Entity vehicle) {
        if (!ParkedVehicleAccess.mcheliAssigned(vehicle) || !(vehicle instanceof MCH_EntityAircraft)) return "";
        MCH_EntityAircraft aircraft = (MCH_EntityAircraft) vehicle;
        NBTTagCompound assignment = vehicle.getEntityData().getCompoundTag(ASSIGNMENT);
        int seat = assignment.getInteger("GunnerSeat");
        Entity gunner = seat < 0 ? null : aircraft.getEntityBySeatId(seat);
        MCH_WeaponSet weapon = gunner == null ? null : aircraft.getCurrentWeapon(gunner);
        return " duty=" + assignment.getString("Duty") + " state=" + assignment.getString("State")
                + (assignment.hasKey("AirControlOwner") ? " movementOwner=" + assignment.getString("AirControlOwner") : "")
                + (assignment.hasKey("LastAirSortie") ? " lastSortie=" + assignment.getString("LastAirSortie") : "")
                + " model=" + aircraft.getTypeName() + " texture=" + aircraft.getTextureName()
                + " fuel=" + aircraft.getFuel() + " pilot=" + (aircraft.getRiddenByEntity() == null ? "-"
                        : aircraft.getRiddenByEntity().getUniqueID())
                + " gunner=" + (gunner == null ? "-" : gunner.getUniqueID())
                + " rounds=" + (finiteGun(weapon) ? weapon.getAmmo() + weapon.getRestAllAmmoNum() : 0)
                + (Duty.TRANSPORT.name().equals(assignment.getString("Duty")) ? McHeliTransport.status(aircraft, assignment) : "")
                + McHeliFpvCombat.status(aircraft);
    }
}
