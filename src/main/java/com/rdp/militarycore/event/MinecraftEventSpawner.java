package com.rdp.militarycore.event;

import net.minecraft.entity.Entity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import com.rdp.militarycore.integration.WarTechProvider;
import com.rdp.militarycore.integration.HbmMissileDefense;
import com.rdp.militarycore.network.FactionNetworkNode;
import com.rdp.militarycore.network.FactionNetworkRole;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class MinecraftEventSpawner {
    public static final String SITE_STRIKE_OPERATION_TAG = "RdpSiteStrikeOperation";
    public static final String SITE_STRIKE_SITE_TAG = "RdpSiteStrikeSite";
    private final java.util.function.Consumer<Entity> prepareEntity;
    private final boolean linked;

    public MinecraftEventSpawner() {
        this(entity -> { }, false);
    }

    MinecraftEventSpawner(java.util.function.Consumer<Entity> prepareEntity) {
        this(prepareEntity, true);
    }

    private MinecraftEventSpawner(java.util.function.Consumer<Entity> prepareEntity, boolean linked) {
        this.prepareEntity = prepareEntity;
        this.linked = linked;
    }

    public List<Entity> spawn(WorldServer world, ScheduledEventDefinition event,
                              TargetSelector.Target target) throws EventSpawnException {
        if (world == null || world.isRemote) {
            throw new IllegalArgumentException("Event entities must be spawned on a server world.");
        }
        switch (event.getSpawnType()) {
            case WARTECH_ARTILLERY:
                return spawnWarTechArtillery(world, event, event.getSpawnOrigin());
            case WARTECH_MLRS_DEPLOYMENT:
                return spawnWarTechMlrs(world, event, target);
            case WARTECH_CRUISE_MISSILE:
                return spawnWarTechMissile(world, event, target);
            case WARTECH_ISKANDER_MISSILE:
                return spawnWarTechIskander(world, event, target);
            case WARTECH_LOITERING_MUNITION:
                return spawnWarTechLoiteringMunition(world, event, target);
            case WARTECH_MULTI_DRONE_STRIKE:
                return spawnWarTechMultiDrone(world, event, target, event.getSpawnOrigin());
            case WARTECH_UAV:
                return spawnWarTechUav(world, event, target, event.getSpawnOrigin());
            case WARTECH_AIR_DEFENSE_NETWORK:
                return spawnWarTechNetwork(world, event, event.getSpawnOrigin());
            case HBM_MISSILE:
                return spawnHbmMissile(world, event, target);
            default:
                throw new EventSpawnException("No spawner is registered for " + event.getSpawnType());
        }
    }

    public List<Entity> spawn(WorldServer world, ScheduledEventDefinition event,
                              TargetSelector.Target target, Vec3d spawnOrigin)
            throws EventSpawnException {
        if (world == null || world.isRemote) {
            throw new IllegalArgumentException("Event entities must be spawned on a server world.");
        }
        if (event.getSpawnType() == EventSpawnType.WARTECH_ARTILLERY) {
            return spawnWarTechArtillery(world, event, spawnOrigin);
        }
        if (linked && event.getSpawnType() == EventSpawnType.WARTECH_UAV) {
            return spawnWarTechRecon(world, event, target, spawnOrigin, 1);
        }
        if (linked && event.getSpawnType() == EventSpawnType.WARTECH_MULTI_DRONE_STRIKE) {
            if ("MQ9".equals(event.getVariant())) return spawnWarTechRecon(world, event, target, spawnOrigin, 3);
            return spawnWarTechMultiDrone(world, event, target, spawnOrigin);
        }
        if (event.getSpawnType() == EventSpawnType.WARTECH_AIR_DEFENSE_NETWORK) {
            return spawnWarTechNetwork(world, event, spawnOrigin);
        }
        return spawn(world, event, target);
    }

    public Entity spawnSiteIskander(WorldServer world, Vec3d origin, Vec3d target, String faction,
                                    UUID entityId, UUID operationId, UUID siteId)
            throws EventSpawnException {
        if (world == null || world.isRemote || origin == null || target == null || entityId == null
                || operationId == null || siteId == null || !WarTechProvider.verified()) {
            throw new EventSpawnException("The pinned WarTech Iskander provider is unavailable.");
        }
        try {
            if (!WarTechProvider.hasFlightCapacity(world)) {
                throw new EventSpawnException("WarTech has no bounded native flight-ticket capacity.");
            }
        } catch (ReflectiveOperationException | LinkageError unavailable) {
            throw new EventSpawnException("WarTech missile flight-admission API is unavailable.", unavailable);
        }
        Entity missile = createWarTechEntity(
                "com.wartec.wartecmod.port.entity.LegacyEntityTypes$IskanderMissile", world);
        setPosition(missile, origin);
        missile.setUniqueId(entityId);
        setOwnerTeam(missile, faction);
        invokeRequired(missile, "setGuidanceTarget", new Class<?>[]{double.class, double.class, double.class},
                new Object[]{target.x, target.y, target.z});
        invokeRequired(missile, "setArmed", new Class<?>[]{boolean.class}, new Object[]{true});
        missile.getEntityData().setUniqueId(SITE_STRIKE_OPERATION_TAG, operationId);
        missile.getEntityData().setUniqueId(SITE_STRIKE_SITE_TAG, siteId);
        if (!isClearSiteLaunch(world, missile)) {
            throw new EventSpawnException("The registered site has no safe loaded Iskander launch position.");
        }
        spawnEntities(world, missile);
        return missile;
    }

    private List<Entity> spawnWarTechArtillery(WorldServer world, ScheduledEventDefinition event, Vec3d origin)
            throws EventSpawnException {
        Entity artillery = createWarTechEntity(
                "com.wartec.wartecmod.port.entity.LegacyEntityTypes$MobileArtillery", world);
        // WarTech 2.0.0's EntityWarTechGroundVehicle.installArtilleryModule uses visual variants
        // 1 and 2 for the Greg and Henry modules and applies them with EntityWarTechBase.setVisual.
        invokeRequired(artillery, "setVisual",
                new Class<?>[]{String.class, int.class},
                new Object[]{"mobileartillery", "GREG".equals(event.getModule()) ? 1 : 2});
        setPosition(artillery, origin);
        setOwnerTeam(artillery, event.getFactionId());
        return spawnEntities(world, artillery);
    }

    private List<Entity> spawnWarTechMlrs(WorldServer world, ScheduledEventDefinition event,
                                          TargetSelector.Target target)
            throws EventSpawnException {
        try {
            Class<?> profileClass = Class.forName(
                    "com.wartec.wartecmod.port.entity.ModernVehicleProfile");
            Object profile = profileClass.getField(event.getVariant()).get(null);
            Class<?> vehicleClass = Class.forName(
                    "com.wartec.wartecmod.port.entity.EntityModernVehicle");
            Constructor<?> constructor = vehicleClass.getConstructor(World.class, profileClass);
            Entity vehicle = (Entity) constructor.newInstance(world, profile);
            setPosition(vehicle, event.getSpawnOrigin());
            setOwnerTeam(vehicle, event.getFactionId());
            invokeRequired(vehicle, "setDeployed", new Class<?>[]{boolean.class}, new Object[]{true});
            invokeRequired(vehicle, "setLegacyPower", new Class<?>[]{int.class},
                    new Object[]{2_000_000});
            invokeRequired(vehicle, "setLegacyState", new Class<?>[]{int.class}, new Object[]{2});
            invokeRequired(vehicle, "setLegacyFireMode", new Class<?>[]{int.class}, new Object[]{1});
            invokeRequired(vehicle, "setGuidanceTarget",
                    new Class<?>[]{double.class, double.class, double.class},
                    new Object[]{target.getPosition().x, target.getPosition().y,
                            target.getPosition().z});
            return spawnEntities(world, vehicle);
        } catch (ClassNotFoundException | NoSuchMethodException | NoSuchFieldException
                 | IllegalAccessException | InstantiationException | InvocationTargetException error) {
            throw new EventSpawnException("WarTech MLRS entity API unavailable: "
                    + event.getVariant(), error);
        }
    }

    private List<Entity> spawnWarTechLoiteringMunition(WorldServer world,
                                                        ScheduledEventDefinition event,
                                                        TargetSelector.Target target)
            throws EventSpawnException {
        String entityClass = "GERAN5".equals(event.getVariant())
                ? "com.wartec.wartecmod.port.entity.LegacyEntityTypes$Geran5Missile"
                : "com.wartec.wartecmod.port.entity.LegacyEntityTypes$GeranMissile";
        Entity munition = createWarTechEntity(entityClass, world);
        setPosition(munition, event.getSpawnOrigin());
        setOwnerTeam(munition, event.getFactionId());
        invokeRequired(munition, "setGuidanceTarget",
                new Class<?>[]{double.class, double.class, double.class},
                new Object[]{target.getPosition().x, target.getPosition().y,
                        target.getPosition().z});
        invokeRequired(munition, "setArmed", new Class<?>[]{boolean.class},
                new Object[]{true});
        return spawnEntities(world, munition);
    }

    private List<Entity> spawnWarTechMultiDrone(WorldServer world,
                                                 ScheduledEventDefinition event,
                                                 TargetSelector.Target target, Vec3d origin)
            throws EventSpawnException {
        String entityClass;
        int count;
        if ("MQ9".equals(event.getVariant())) {
            entityClass = "com.wartec.wartecmod.port.entity.LegacyEntityTypes$Mq9Drone";
            count = 3;
        } else if ("GERAN5".equals(event.getVariant())) {
            entityClass = "com.wartec.wartecmod.port.entity.LegacyEntityTypes$Geran5Missile";
            count = 4;
        } else if ("GERAN2".equals(event.getVariant())) {
            entityClass = "com.wartec.wartecmod.port.entity.LegacyEntityTypes$GeranMissile";
            count = 6;
        } else {
            throw new EventSpawnException("Unsupported WarTech drone swarm variant " + event.getVariant());
        }
        List<Entity> spawned = new ArrayList<Entity>();
        for (int index = 0; index < count; index++) {
            Entity drone = createWarTechEntity(entityClass, world);
            setPosition(drone, new Vec3d(origin.x + (index % 3) * 4.0D,
                    origin.y + (index / 3) * 3.0D, origin.z + (index % 2) * 4.0D));
            setOwnerTeam(drone, event.getFactionId());
            invokeRequired(drone, "setGuidanceTarget",
                    new Class<?>[]{double.class, double.class, double.class},
                    new Object[]{target.getPosition().x, target.getPosition().y,
                            target.getPosition().z});
            invokeRequired(drone, "setArmed", new Class<?>[]{boolean.class}, new Object[]{true});
            spawned.addAll(spawnEntities(world, drone));
        }
        return spawned;
    }

    private List<Entity> spawnWarTechMissile(WorldServer world, ScheduledEventDefinition event,
                                              TargetSelector.Target target)
            throws EventSpawnException {
        String entityClass = "KALIBR".equals(event.getVariant())
                ? "com.wartec.wartecmod.port.entity.LegacyEntityTypes$KalibrMissile"
                : "com.wartec.wartecmod.port.entity.LegacyEntityTypes$TomahawkMissile";
        Entity missile = createWarTechEntity(entityClass, world);
        setPosition(missile, event.getSpawnOrigin());
        setOwnerTeam(missile, event.getFactionId());
        invokeRequired(missile, "setGuidanceTarget",
                new Class<?>[]{double.class, double.class, double.class},
                new Object[]{target.getPosition().x, target.getPosition().y, target.getPosition().z});
        invokeRequired(missile, "setArmed", new Class<?>[]{boolean.class}, new Object[]{true});
        return spawnEntities(world, missile);
    }

    private List<Entity> spawnWarTechIskander(WorldServer world, ScheduledEventDefinition event,
                                               TargetSelector.Target target)
            throws EventSpawnException {
        Entity missile = createWarTechEntity(
                "com.wartec.wartecmod.port.entity.LegacyEntityTypes$IskanderMissile", world);
        setPosition(missile, event.getSpawnOrigin());
        setOwnerTeam(missile, event.getFactionId());
        invokeRequired(missile, "setGuidanceTarget",
                new Class<?>[]{double.class, double.class, double.class},
                new Object[]{target.getPosition().x, target.getPosition().y,
                        target.getPosition().z});
        invokeRequired(missile, "setArmed", new Class<?>[]{boolean.class}, new Object[]{true});
        return spawnEntities(world, missile);
    }

    private List<Entity> spawnWarTechUav(WorldServer world, ScheduledEventDefinition event,
                                          TargetSelector.Target target, Vec3d origin)
            throws EventSpawnException {
        Entity uav = createWarTechEntity(
                "com.wartec.wartecmod.port.entity.LegacyEntityTypes$Mq9Drone", world);
        setPosition(uav, origin);
        setOwnerTeam(uav, event.getFactionId());
        invokeRequired(uav, "setGuidanceTarget",
                new Class<?>[]{double.class, double.class, double.class},
                new Object[]{target.getPosition().x, target.getPosition().y, target.getPosition().z});
        return spawnEntities(world, uav);
    }

    private List<Entity> spawnWarTechRecon(WorldServer world, ScheduledEventDefinition event,
                                          TargetSelector.Target target, Vec3d origin, int count)
            throws EventSpawnException {
        List<Entity> deployed = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            Entity drone = createWarTechEntity("com.wartec.wartecmod.port.entity.EntityCustomUav", world);
            setPosition(drone, new Vec3d(origin.x + index * 4D, origin.y, origin.z));
            try {
                WarTechProvider.configureRecon(drone, new BlockPos(target.getPosition()), event.getFactionId());
                if (!isClearSiteLaunch(world, drone)) throw EventSpawnException.obstructedReconLaunch();
                deployed.addAll(spawnEntities(world, drone));
                if (!WarTechProvider.launchRecon(drone)) throw new EventSpawnException("WarTech declined recon takeoff");
            } catch (ReflectiveOperationException unavailable) {
                throw new EventSpawnException("WarTech reconnaissance API unavailable", unavailable);
            }
        }
        return deployed;
    }

    private List<Entity> spawnWarTechNetwork(WorldServer world, ScheduledEventDefinition event,
                                              Vec3d origin)
            throws EventSpawnException {
        List<Entity> nodes = new ArrayList<Entity>();
        for (FactionNetworkNode node : event.getNetworkNodes()) {
            Entity entity = createWarTechEntity(networkEntityClass(node.getRole()), world);
            Vec3d offset = node.getOffset();
            setPosition(entity, new Vec3d(origin.x + offset.x, origin.y + offset.y,
                    origin.z + offset.z));
            setOwnerTeam(entity, event.getFactionId());
            if (!isClearNetworkPlacement(world, entity)) {
                throw new EventSpawnException("Air-defense node " + node.getId()
                        + " has no safe loaded placement at " + entity.getPositionVector() + ".");
            }
            nodes.add(entity);
        }

        List<Entity> spawned = new ArrayList<Entity>();
        try {
            for (Entity node : nodes) {
                prepareEntity.accept(node);
                if (!world.spawnEntity(node)) {
                    throw new EventSpawnException("WarTech rejected an air-defense network node.");
                }
                spawned.add(node);
            }
        } catch (EventSpawnException exception) {
            for (Entity node : nodes) {
                node.setDead();
            }
            throw exception;
        } catch (RuntimeException exception) {
            for (Entity node : nodes) {
                node.setDead();
            }
            throw new EventSpawnException("Could not spawn the complete WarTech network.", exception);
        }
        return spawned;
    }

    private static boolean isClearNetworkPlacement(WorldServer world, Entity entity) {
        AxisAlignedBB bounds = entity.getEntityBoundingBox();
        BlockPos min = new BlockPos(Math.floor(bounds.minX), Math.floor(bounds.minY),
                Math.floor(bounds.minZ));
        BlockPos max = new BlockPos(Math.floor(bounds.maxX), Math.floor(bounds.maxY),
                Math.floor(bounds.maxZ));
        BlockPos feet = new BlockPos(entity.posX, entity.posY, entity.posZ);
        BlockPos ground = feet.down();
        return world.isAreaLoaded(min, max, false)
                && world.getWorldBorder().contains(feet)
                && world.getWorldBorder().contains(min)
                && world.getWorldBorder().contains(max)
                && world.getCollisionBoxes(entity, bounds).isEmpty()
                && world.getEntitiesWithinAABBExcludingEntity(entity, bounds).isEmpty()
                && !world.containsAnyLiquid(bounds)
                && world.getBlockState(ground).isSideSolid(world, ground, EnumFacing.UP);
    }

    private static boolean isClearSiteLaunch(WorldServer world, Entity entity) {
        AxisAlignedBB bounds = entity.getEntityBoundingBox();
        BlockPos min = new BlockPos(Math.floor(bounds.minX), Math.floor(bounds.minY),
                Math.floor(bounds.minZ));
        BlockPos max = new BlockPos(Math.floor(bounds.maxX), Math.floor(bounds.maxY),
                Math.floor(bounds.maxZ));
        BlockPos feet = new BlockPos(entity.posX, entity.posY, entity.posZ);
        return world.isAreaLoaded(min, max, false)
                && world.getWorldBorder().contains(feet)
                && world.getWorldBorder().contains(min)
                && world.getWorldBorder().contains(max)
                && world.getCollisionBoxes(entity, bounds).isEmpty()
                && world.getEntitiesWithinAABBExcludingEntity(entity, bounds).isEmpty()
                && !world.containsAnyLiquid(bounds);
    }

    private List<Entity> spawnHbmMissile(WorldServer world, ScheduledEventDefinition event,
                                          TargetSelector.Target target)
            throws EventSpawnException {
        // NTM-CE 2.6.1.0 exposes the generic missile constructor with launch XYZ and target XZ.
        String className = "com.hbm.entity.missile.EntityMissileTier1$EntityMissileGeneric";
        try {
            Class<?> missileClass = Class.forName(className);
            Constructor<?> constructor = missileClass.getConstructor(
                    World.class, float.class, float.class, float.class, int.class, int.class);
            Entity missile = (Entity) constructor.newInstance(world,
                    (float) event.getSpawnOrigin().x, (float) event.getSpawnOrigin().y,
                    (float) event.getSpawnOrigin().z,
                    (int) Math.floor(target.getPosition().x),
                    (int) Math.floor(target.getPosition().z));
            HbmMissileDefense.recordOrigin(missile, event.getFactionId());
            return spawnEntities(world, missile);
        } catch (ClassNotFoundException | NoSuchMethodException | InstantiationException
                 | IllegalAccessException | InvocationTargetException exception) {
            throw new EventSpawnException("Could not create the configured HBM generic missile.", exception);
        }
    }

    private static String networkEntityClass(FactionNetworkRole role) {
        switch (role) {
            case COMMAND_TRUCK:
                return "com.wartec.wartecmod.port.entity.LegacyEntityTypes$CommandTruck";
            case MOBILE_AIR_DEFENSE:
                return "com.wartec.wartecmod.port.entity.LegacyEntityTypes$MobileAirDefense";
            case RADAR_TRUCK:
                return "com.wartec.wartecmod.port.entity.LegacyEntityTypes$RadarTruck";
            case S400_RADAR:
                return "com.wartec.wartecmod.port.entity.LegacyEntityTypes$S400Radar";
            default:
                throw new IllegalArgumentException("Unsupported WarTech network role: " + role);
        }
    }

    private static Entity createWarTechEntity(String className, WorldServer world)
            throws EventSpawnException {
        // Verified against WarTech Reforged 2.0.0 optimized:
        // WarTech 2.0.0 registers these legacy entity classes and exposes public
        // (World) constructors plus the shared ownership and guidance methods.
        try {
            Class<?> entityClass = Class.forName(className);
            Constructor<?> constructor = entityClass.getConstructor(World.class);
            return (Entity) constructor.newInstance(world);
        } catch (ClassNotFoundException | NoSuchMethodException | InstantiationException
                 | IllegalAccessException | InvocationTargetException exception) {
            throw new EventSpawnException("WarTech entity API unavailable: " + className, exception);
        }
    }

    private static void setOwnerTeam(Entity entity, String factionId) throws EventSpawnException {
        invokeRequired(entity, "setOwnerTeam", new Class<?>[]{String.class},
                new Object[]{factionId});
    }

    private static void setPosition(Entity entity, Vec3d position) {
        entity.setPosition(position.x, position.y, position.z);
    }

    private static void invokeRequired(Object target, String methodName,
                                       Class<?>[] parameterTypes, Object[] arguments)
            throws EventSpawnException {
        try {
            Method method = target.getClass().getMethod(methodName, parameterTypes);
            method.invoke(target, arguments);
        } catch (NoSuchMethodException | IllegalAccessException | InvocationTargetException exception) {
            throw new EventSpawnException("WarTech entity API method unavailable: " + methodName, exception);
        }
    }

    private List<Entity> spawnEntities(WorldServer world, Entity entity)
            throws EventSpawnException {
        try {
            prepareEntity.accept(entity);
            if (!world.spawnEntity(entity)) {
                throw new EventSpawnException("The server rejected the scheduled event entity.");
            }
        } catch (EventSpawnException exception) {
            entity.setDead();
            throw exception;
        } catch (RuntimeException exception) {
            entity.setDead();
            throw new EventSpawnException("Could not spawn the scheduled event entity.", exception);
        }
        List<Entity> spawned = new ArrayList<Entity>(1);
        spawned.add(entity);
        return spawned;
    }
}
