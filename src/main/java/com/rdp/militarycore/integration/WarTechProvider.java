package com.rdp.militarycore.integration;

import com.rdp.militarycore.ai.adapters.ProviderArchive;
import net.minecraft.world.World;
import net.minecraft.util.math.BlockPos;
import net.minecraft.entity.Entity;
import java.util.UUID;

import java.nio.file.Path;

public final class WarTechProvider {
    public static final String SHA256 = "6bbe1a31bb3efce6af35e4501e38c4cbad31cf137f70ef0173950658becda4e0";
    private static final Path SOURCE = ProviderArchive.sourceOf("wartecmod");
    private static final boolean VERIFIED = ProviderArchive.matches(SOURCE, SHA256);

    private WarTechProvider() {}

    public interface LinkedMlrs {
        boolean rdpQueueLinkedShot(BlockPos target, UUID event);
    }

    static boolean acceptsMlrsTarget(Entity launcher, BlockPos target) throws ReflectiveOperationException {
        Object vehicleProfile = launcher.getClass().getMethod("modernProfile").invoke(launcher);
        Object ammunition = vehicleProfile.getClass().getMethod("ammunition").invoke(vehicleProfile);
        if (ammunition == null) return false;
        Object missile = ammunition.getClass().getMethod("getProfile").invoke(ammunition);
        Class<?> profile = Class.forName("com.wartec.wartecmod.port.entity.ModernMissileProfile");
        Object ballistic = profile.getMethod("of", missile.getClass()).invoke(null, missile);
        return (Boolean) profile.getMethod("accepts", double.class).invoke(ballistic,
                Math.hypot(target.getX() - launcher.posX, target.getZ() - launcher.posZ));
    }

    public static void configureRecon(Entity entity, BlockPos waypoint, String faction) throws ReflectiveOperationException {
        String prefix = "com.wartec.wartecmod.port.uav.";
        Class<?> airframe = Class.forName(prefix + "UavAirframe");
        Class<?> buildType = Class.forName(prefix + "UavBuild");
        Class<?> missionType = Class.forName(prefix + "UavMission");
        Class<?> waypointType = Class.forName(prefix + "UavWaypoint");
        Class<?> mode = Class.forName(prefix + "UavWaypointMode");
        Object build = buildType.getMethod("starter", airframe).invoke(null, airframe.getField("RECON").get(null));
        Object mission = missionType.getConstructor().newInstance();
        Object observation = waypointType.getConstructor(int.class, int.class, int.class, mode)
                .newInstance(waypoint.getX(), waypoint.getY(), waypoint.getZ(), mode.getField("OBSERVE").get(null));
        missionType.getMethod("add", waypointType).invoke(mission, observation);
        if (!(Boolean) missionType.getMethod("isValidFor", buildType).invoke(mission, build)) {
            throw new IllegalArgumentException("WarTech rejected the configured observation waypoint");
        }
        entity.getClass().getMethod("configure", buildType, missionType, net.minecraft.entity.player.EntityPlayer.class)
                .invoke(entity, build, mission, null);
        entity.getClass().getMethod("setOwnerTeam", String.class).invoke(entity, faction);
    }

    public static boolean launchRecon(Entity entity) throws ReflectiveOperationException {
        java.lang.reflect.Method launch = entity.getClass().getDeclaredMethod("launchAutonomous");
        launch.setAccessible(true);
        launch.invoke(entity);
        return (Integer) entity.getClass().getMethod("getLegacyState").invoke(entity) == 1;
    }

    public static com.rdp.militarycore.network.FactionNetworkRole mobileDefenseRole(Entity entity, String owner) {
        if (!verified() || entity == null || !entity.isEntityAlive()
                || !owner.equals(SiteDeployment.Vehicle.team(entity))) return null;
        try {
            Object profile = entity.getClass().getMethod("modernProfile").invoke(entity);
            if (Boolean.TRUE.equals(profile.getClass().getMethod("isRadar").invoke(profile))) {
                return com.rdp.militarycore.network.FactionNetworkRole.RADAR_TRUCK;
            }
            if (Boolean.TRUE.equals(entity.getClass().getMethod("isDefenseVehicle").invoke(entity))) {
                return com.rdp.militarycore.network.FactionNetworkRole.MOBILE_AIR_DEFENSE;
            }
        } catch (ReflectiveOperationException | LinkageError incompatible) {
            return null;
        }
        return null;
    }

    public static String mobileDefenseStatus(Entity entity, String owner) {
        if (entity == null) return "unavailable=unloaded_or_removed";
        if (!verified()) return "unavailable=provider";
        if (!entity.isEntityAlive()) return "unavailable=destroyed";
        if (!owner.equals(SiteDeployment.Vehicle.team(entity))) return "unavailable=owner_changed";
        try {
            Class<?> type = entity.getClass();
            boolean operational = Boolean.TRUE.equals(type.getMethod("isLegacyOperational").invoke(entity));
            net.minecraft.util.ResourceLocation key = net.minecraft.entity.EntityList.getKey(entity);
            return "position=" + entity.getPosition() + " definition=" + key
                    + " available=" + (operational && !entity.isBeingRidden())
                    + (entity.isBeingRidden() ? " reason=operator_control" : operational ? "" : " reason=provider_hold");
        } catch (ReflectiveOperationException | LinkageError incompatible) {
            return "unavailable=unsupported_telemetry";
        }
    }

    public static boolean verified() {
        return VERIFIED;
    }

    static boolean hasDefenseReservation(Entity target) {
        return verified() && com.wartec.wartecmod.port.network.MissileTrackingService
                .reservationInfo(target.world, target.getEntityId()).getBoolean("Assigned");
    }

    public static boolean isScopedImpact(Entity source) {
        if (!verified() || !(source instanceof com.wartec.wartecmod.port.entity.EntityWarTechMissile)) return false;
        com.wartec.wartecmod.port.entity.EntityWarTechMissile missile =
                (com.wartec.wartecmod.port.entity.EntityWarTechMissile) source;
        com.wartec.wartecmod.port.entity.ModernMissileProfile profile =
                com.wartec.wartecmod.port.entity.ModernMissileProfile.of(missile.getMissileProfile());
        return profile != null && profile.isMlrs() && missile.getVisualVariant() == 0;
    }

    public static boolean hasFlightCapacity(World world) throws ReflectiveOperationException {
        if (!verified() || world == null || world.isRemote) return false;
        Class<?> loader = Class.forName("com.wartec.wartecmod.port.integration.MissileChunkLoader");
        return (Boolean) loader.getMethod("hasCapacity", World.class).invoke(null, world);
    }
}
