package com.rdp.militarycore.event;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import com.rdp.militarycore.network.FactionNetworkNode;
import com.rdp.militarycore.network.FactionNetworkRole;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

public final class MinecraftEventSpawner {
    public List<Entity> spawn(WorldServer world, ScheduledEventDefinition event,
                              TargetSelector.Target target) throws EventSpawnException {
        if (world == null || world.isRemote) {
            throw new IllegalArgumentException("Event entities must be spawned on a server world.");
        }
        switch (event.getSpawnType()) {
            case WARTECH_ARTILLERY:
                return spawnWarTechArtillery(world, event);
            case WARTECH_CRUISE_MISSILE:
                return spawnWarTechMissile(world, event, target);
            case WARTECH_UAV:
                return spawnWarTechUav(world, event, target);
            case WARTECH_AIR_DEFENSE_NETWORK:
                return spawnWarTechNetwork(world, event);
            case HBM_MISSILE:
                return spawnHbmMissile(world, event, target);
            default:
                throw new EventSpawnException("No spawner is registered for " + event.getSpawnType());
        }
    }

    private List<Entity> spawnWarTechArtillery(WorldServer world,
                                                ScheduledEventDefinition event)
            throws EventSpawnException {
        Entity artillery = createWarTechEntity(
                "com.wartec.wartecmod.port.entity.LegacyEntityTypes$MobileArtillery", world);
        // WarTech 2.0.0's EntityWarTechGroundVehicle.installArtilleryModule uses visual variants
        // 1 and 2 for the Greg and Henry modules and applies them with EntityWarTechBase.setVisual.
        invokeRequired(artillery, "setVisual",
                new Class<?>[]{String.class, int.class},
                new Object[]{"mobileartillery", "GREG".equals(event.getModule()) ? 1 : 2});
        setPosition(artillery, event.getSpawnOrigin());
        setOwnerTeam(artillery, event.getFactionId());
        return spawnEntities(world, artillery);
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

    private List<Entity> spawnWarTechUav(WorldServer world, ScheduledEventDefinition event,
                                          TargetSelector.Target target)
            throws EventSpawnException {
        Entity uav = createWarTechEntity(
                "com.wartec.wartecmod.port.entity.LegacyEntityTypes$Mq9Drone", world);
        setPosition(uav, event.getSpawnOrigin());
        setOwnerTeam(uav, event.getFactionId());
        invokeRequired(uav, "setGuidanceTarget",
                new Class<?>[]{double.class, double.class, double.class},
                new Object[]{target.getPosition().x, target.getPosition().y, target.getPosition().z});
        return spawnEntities(world, uav);
    }

    private List<Entity> spawnWarTechNetwork(WorldServer world, ScheduledEventDefinition event)
            throws EventSpawnException {
        List<Entity> nodes = new ArrayList<Entity>();
        for (FactionNetworkNode node : event.getNetworkNodes()) {
            Entity entity = createWarTechEntity(networkEntityClass(node.getRole()), world);
            Vec3d offset = node.getOffset();
            Vec3d origin = event.getSpawnOrigin();
            setPosition(entity, new Vec3d(origin.x + offset.x, origin.y + offset.y,
                    origin.z + offset.z));
            setOwnerTeam(entity, event.getFactionId());
            nodes.add(entity);
        }

        List<Entity> spawned = new ArrayList<Entity>();
        try {
            for (Entity node : nodes) {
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
        // MobileArtillery, TomahawkMissile, KalibrMissile, Mq9Drone and MobileAirDefense
        // each expose a public (World) constructor; their shared base exposes setOwnerTeam
        // and setGuidanceTarget. No WarTech JSON scheduler API is used.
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

    private static List<Entity> spawnEntities(WorldServer world, Entity entity)
            throws EventSpawnException {
        try {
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
