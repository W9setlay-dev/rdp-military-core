package com.rdp.militarycore.integration;

import com.rdp.militarycore.ai.adapters.ProviderArchive;
import net.minecraft.world.World;
import net.minecraft.util.math.BlockPos;
import net.minecraft.entity.Entity;
import java.util.UUID;

import java.nio.file.Path;

public final class WarTechProvider {
    private static final String LEGACY_SHA256 = "6bbe1a31bb3efce6af35e4501e38c4cbad31cf137f70ef0173950658becda4e0";
    public static final String GARRISON_SHA256 = com.rdp.militarycore.ai.adapters.NativeActorProviders.WARTECH_GARRISON_SHA256;
    private static final Path SOURCE = ProviderArchive.sourceOf("wartecmod");
    private static final String ACTIVE_SHA256 = ProviderArchive.matchedHash(SOURCE, GARRISON_SHA256, LEGACY_SHA256);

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
            String legacy = legacyDefenseType(entity);
            if (legacy != null) {
                if (!(entity instanceof ParkedVehicleAccess.DefenseGuarded)) return null;
                return isRadarType(legacy) ? com.rdp.militarycore.network.FactionNetworkRole.RADAR_TRUCK
                        : com.rdp.militarycore.network.FactionNetworkRole.MOBILE_AIR_DEFENSE;
            }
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

    static boolean isRadarType(String type) {
        return "RADAR_9S18".equals(type) || "RADAR_TRUCK".equals(type) || "S400_RADAR".equals(type);
    }

    static boolean isLegacyDefenseType(String type) {
        return "TOR_M1".equals(type) || "PANTSIR_S2".equals(type)
                || "RADAR_TRUCK".equals(type) || "S400_RADAR".equals(type);
    }

    static String legacyDefenseType(Entity entity) {
        if (!(entity instanceof com.wartec.wartecmod.port.entity.EntityWarTechGroundVehicle)) return null;
        com.wartec.wartecmod.port.entity.EntityWarTechBase vehicle =
                (com.wartec.wartecmod.port.entity.EntityWarTechBase) entity;
        switch (vehicle.getProfile()) {
            case MOBILE_AIR_DEFENSE:
                if (vehicle.getVisualVariant() == 0) return "TOR_M1";
                if (vehicle.getVisualVariant() == 1) return "PANTSIR_S2";
                return null;
            case RADAR_TRUCK: return "RADAR_TRUCK";
            case S400_RADAR: return "S400_RADAR";
            default: return null;
        }
    }

    static int defenseTier(Entity entity) {
        if (entity instanceof com.wartec.wartecmod.port.entity.EntityModernVehicle) {
            return ((com.wartec.wartecmod.port.entity.EntityModernVehicle) entity).modernProfile().tier;
        }
        String legacy = legacyDefenseType(entity);
        return "TOR_M1".equals(legacy) ? 2 : "PANTSIR_S2".equals(legacy) ? 1 : 0;
    }

    static boolean blockDefenseReady(net.minecraft.tileentity.TileEntity tile, String owner) {
        if (!verified() || tile == null || tile.isInvalid()
                || !(tile instanceof com.wartec.wartecmod.port.gameplay.TileEntityWarTechMachine)) return false;
        com.wartec.wartecmod.port.gameplay.TileEntityWarTechMachine launcher =
                (com.wartec.wartecmod.port.gameplay.TileEntityWarTechMachine) tile;
        if (!launcher.isAnimatedSam() || !owner.equals(launcher.getOwnerTeam())) return false;
        net.minecraft.nbt.NBTTagCompound state = launcher.commandDefenseTelemetry();
        return state.getBoolean("Enabled") && state.getBoolean("Deployed")
                && launcher.getSamAmmoCount() > 0 && launcher.getPower() >= launcher.getCommandLaunchPower(false)
                && !launcher.isCrewBlocked() && launcher.getSamNetworkRadars() > 0;
    }

    public static int mobileDefenseCoverage(Entity entity, String owner, int configuredCoverage, boolean radar) {
        return mobileDefenseReadiness(entity, owner, configuredCoverage, radar).coverage;
    }
    public static void observeMobileRadar(Entity entity, String owner, long now, int freshness) {
        if (entity == null || !(entity.world instanceof net.minecraft.world.WorldServer)
                || !entity.world.getMinecraftServer().isCallingFromMinecraftThread()) return;
        if (mobileDefenseRole(entity, owner) != com.rdp.militarycore.network.FactionNetworkRole.RADAR_TRUCK) return;
        if (entity.getEntityData().hasKey(com.rdp.militarycore.warfare.MobileRadarState.TAG)
                && !entity.getEntityData().hasKey(com.rdp.militarycore.warfare.MobileRadarState.TAG, 10)) return;
        try {
            boolean powered = Boolean.TRUE.equals(entity.getClass().getMethod("isLegacyOperational").invoke(entity));
            net.minecraft.nbt.NBTTagCompound state = entity.getEntityData().getCompoundTag(com.rdp.militarycore.warfare.MobileRadarState.TAG);
            boolean unsettled = !powered || entity.motionX * entity.motionX + entity.motionZ * entity.motionZ > .0025;
            if (com.rdp.militarycore.warfare.MobileRadarState.observe(state, entity.dimension, entity.posX, entity.posZ, unsettled, now, freshness))
                entity.getEntityData().setTag(com.rdp.militarycore.warfare.MobileRadarState.TAG, state);
        } catch (ReflectiveOperationException | LinkageError unavailable) { /* Missing observations hold radar coverage. */ }
    }

    public static final class MobileDefenseReadiness {
        private static final MobileDefenseReadiness UNKNOWN = new MobileDefenseReadiness(0, null);
        public final int coverage;
        public final Integer loadedRounds;

        private MobileDefenseReadiness(int coverage, Integer loadedRounds) {
            this.coverage = coverage;
            this.loadedRounds = loadedRounds;
        }
    }

    /** Reads the same native readiness and ammunition used by the airspace policy. */
    public static MobileDefenseReadiness mobileDefenseReadiness(
            Entity entity, String owner, int configuredCoverage, boolean radar) {
        if (configuredCoverage < 0) return MobileDefenseReadiness.UNKNOWN;
        com.rdp.militarycore.network.FactionNetworkRole role = mobileDefenseRole(entity, owner);
        if (role != (radar ? com.rdp.militarycore.network.FactionNetworkRole.RADAR_TRUCK
                : com.rdp.militarycore.network.FactionNetworkRole.MOBILE_AIR_DEFENSE)) return MobileDefenseReadiness.UNKNOWN;
        try {
            Class<?> type = entity.getClass();
            if (!Boolean.TRUE.equals(type.getMethod("isLegacyOperational").invoke(entity))) return MobileDefenseReadiness.UNKNOWN;
            if (radar) {
                int coverage = configuredCoverage;
                if (role == com.rdp.militarycore.network.FactionNetworkRole.RADAR_TRUCK) {
                    com.rdp.militarycore.FactionCore core = com.rdp.militarycore.FactionCore.INSTANCE;
                    coverage = core == null || core.warfare() == null ? 0 : core.warfare().mobileRadarCoverage(entity, configuredCoverage);
                }
                return new MobileDefenseReadiness(coverage, null);
            }
            int loaded;
            String legacy = legacyDefenseType(entity);
            if (legacy != null) {
                com.wartec.wartecmod.port.entity.EntityWarTechBase vehicle =
                        (com.wartec.wartecmod.port.entity.EntityWarTechBase) entity;
                loaded = 0;
                for (int i = 0; i < ("TOR_M1".equals(legacy) ? 8 : 12); i++) {
                    if (vehicle.isRequiredInterceptor(vehicle.getStackInSlot(i))) loaded++;
                }
            } else loaded = (Integer) type.getMethod("loadedCount").invoke(entity);
            if (loaded <= 0) return new MobileDefenseReadiness(0, 0);
            int nativeRange = (Integer) type.getMethod("getDefenseEngagementRange").invoke(entity);
            return new MobileDefenseReadiness(
                    configuredCoverage > 0 ? Math.min(configuredCoverage, nativeRange) : nativeRange, loaded);
        } catch (ReflectiveOperationException | LinkageError incompatible) {
            return MobileDefenseReadiness.UNKNOWN;
        }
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
                    + (legacyDefenseType(entity) == null ? "" : " variant=" + legacyDefenseType(entity))
                    + " available=" + (operational && !entity.isBeingRidden())
                    + (entity.isBeingRidden() ? " reason=operator_control" : operational ? "" : " reason=provider_hold");
        } catch (ReflectiveOperationException | LinkageError incompatible) {
            return "unavailable=unsupported_telemetry";
        }
    }

    public enum ReconRecall { UNAVAILABLE, RETURNING, RETURNED }

    public static ReconRecall recallSiteRecon(Entity entity, String faction) {
        if (!verified() || !(entity instanceof com.wartec.wartecmod.port.entity.EntityCustomUav)
                || entity.world.isRemote || !entity.isEntityAlive() || entity.isBeingRidden()) {
            return ReconRecall.UNAVAILABLE;
        }
        com.wartec.wartecmod.port.entity.EntityCustomUav uav =
                (com.wartec.wartecmod.port.entity.EntityCustomUav) entity;
        if (!faction.equals(uav.getOwnerTeam()) || uav.hasStrikeWarhead()) return ReconRecall.UNAVAILABLE;
        int state = uav.getLegacyState();
        // Native EntityCustomUav states on the verified provider archives.
        final int ready = 0;
        final int takeoff = 1;
        final int outbound = 2;
        final int loiter = 3;
        final int returnToOrigin = 4;
        final int landing = 5;
        if (state == ready) return ReconRecall.RETURNED;
        if (state == returnToOrigin || state == landing) return ReconRecall.RETURNING;
        if (state != takeoff && state != outbound && state != loiter) return ReconRecall.UNAVAILABLE;
        uav.setLegacyState(returnToOrigin);
        return ReconRecall.RETURNING;
    }

    public static boolean verified() {
        return ACTIVE_SHA256 != null;
    }

    public static boolean garrisonVerified() {
        return GARRISON_SHA256.equals(ACTIVE_SHA256);
    }

    static String activeHash() {
        if (!verified()) throw new IllegalStateException("WarTech provider is unverified");
        return ACTIVE_SHA256;
    }

    static boolean acceptsStoredHash(String stored) {
        return stored != null && (stored.equals(ACTIVE_SHA256)
                || (GARRISON_SHA256.equals(ACTIVE_SHA256) && LEGACY_SHA256.equals(stored)));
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

    public static boolean spawnFlight(Entity entity) throws ReflectiveOperationException {
        if (!verified() || entity == null || entity.world == null || entity.world.isRemote
                || !hasFlightCapacity(entity.world)) return false;
        Class<?> loader = Class.forName("com.wartec.wartecmod.port.integration.MissileChunkLoader");
        return (Boolean) loader.getMethod("spawnFlight", Entity.class).invoke(null, entity);
    }
}
