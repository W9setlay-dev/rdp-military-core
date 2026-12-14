package com.rdp.militarycore.integration;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.events.ProjectileInterceptionEvent;
import com.rdp.militarycore.projectile.CoreGuidedProjectile;
import com.rdp.militarycore.simulation.EventExecution;
import com.wartec.wartecmod.port.entity.EntityWarTechMissile;
import com.rdp.militarycore.simulation.SimulationData;
import com.wartec.wartecmod.port.network.MissileTrackingService;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.Objects;
import java.util.UUID;

/** Persists the site and target authorized by a faction defense launch. */
public final class WarTechDefenseFlight {
    private static final String ENGAGEMENT = "RdpWarTechDefense";
    private static final String ENGAGEMENT_REPORTED = "EngagementReported";
    private static final String DESTRUCTION_REPORTED = "DestructionReported";
    private static final String BLOCK_IDENTITY = "RdpWarTechDefenseIdentity";
    private static final Logger LOGGER = LogManager.getLogger("rdp-military-core-wartec-defense");

    private WarTechDefenseFlight() {}

    /** Applies faction hostility to a core projectile before the provider selects or guides a shot. */
    public static boolean hostileProjectile(String defender, CoreGuidedProjectile projectile) {
        return SiteCombat.hostileProjectile(defender, projectile);
    }

    public static void bindBlock(TileEntity launcher, EntityWarTechMissile missile, Entity target) {
        if (!(launcher.getWorld() instanceof WorldServer) || !WarTechProvider.verified()) return;
        RegisteredSites sites = RegisteredSites.current();
        if (sites == null) return;
        bind(sites, sites.nativeMissileSite((WorldServer) launcher.getWorld(), launcher.getPos()), missile, target);
        NBTTagCompound engagement = missile.getEntityData().getCompoundTag(ENGAGEMENT);
        if (engagement.hasUniqueId("Site")) {
            if (!launcher.getTileData().hasUniqueId(BLOCK_IDENTITY)) {
                launcher.getTileData().setUniqueId(BLOCK_IDENTITY, UUID.randomUUID());
                launcher.markDirty();
            }
            engagement.setUniqueId("BlockIdentity", launcher.getTileData().getUniqueId(BLOCK_IDENTITY));
            engagement.setLong("BlockLauncher", launcher.getPos().toLong());
            engagement.setString("BlockLauncherType", launcher.getClass().getName());
        }
    }

    public static void bindVehicle(Entity launcher, EntityWarTechMissile missile, Entity target) {
        if (!(launcher.world instanceof WorldServer) || !WarTechProvider.verified()) return;
        RegisteredSites sites = RegisteredSites.current();
        if (sites == null) return;
        bind(sites, sites.defenseVehicleSite((WorldServer) launcher.world, launcher), missile, target);
        NBTTagCompound engagement = missile.getEntityData().getCompoundTag(ENGAGEMENT);
        if (engagement.hasUniqueId("Site")) {
            engagement.setUniqueId("Launcher", launcher.getUniqueID());
            engagement.setInteger("Tier", WarTechProvider.defenseTier(launcher));
        }
    }

    private static void bind(RegisteredSites sites, SimulationData.Site site,
                             EntityWarTechMissile missile, Entity target) {
        if (target == null || !sites.configuredDefenseSite(site)) return;
        NBTTagCompound engagement = new NBTTagCompound();
        engagement.setUniqueId("Site", site.id);
        engagement.setString("Faction", site.owner);
        engagement.setUniqueId("Target", target.getUniqueID());
        missile.getEntityData().setTag(ENGAGEMENT, engagement);
    }

    public static boolean permitsGuidance(EntityWarTechMissile missile) {
        if (!(missile.world instanceof WorldServer) || !missile.getEntityData().hasKey(ENGAGEMENT, 10)) return true;
        int trackedId = missile.getTrackedEntityId();
        WorldServer world = (WorldServer) missile.world;
        NBTTagCompound engagement = missile.getEntityData().getCompoundTag(ENGAGEMENT);
        if (trackedId < 0 || !engagement.hasUniqueId("Site") || !engagement.hasUniqueId("Target")) return hold(engagement, "native_target_unbound");
        String faction = engagement.getString("Faction");
        RegisteredSites sites = RegisteredSites.current();
        // The provider may restore an old numeric entity ID when a saved missile rejoins.
        if (sites == null || !faction.equals(missile.getOwnerTeam())) return hold(engagement, "provider_or_missile_owner");
        UUID site = engagement.getUniqueId("Site");
        Entity launcher = engagement.hasUniqueId("Launcher")
                ? world.getEntityFromUuid(Objects.requireNonNull(engagement.getUniqueId("Launcher"))) : null;
        com.rdp.militarycore.simulation.SimulationRuntime runtime = FactionCore.INSTANCE == null
                ? null : FactionCore.INSTANCE.getSimulation();
        if (runtime == null || !runtime.isLoaded() || !runtime.belongsToServer(world)) return hold(engagement, "simulation_unavailable");
        SimulationData.Site station = runtime.data().getSite(site);
        if (engagement.hasUniqueId("Launcher")) {
            SimulationData.Asset asset = launcher == null ? null : runtime.activeAsset(launcher);
            if (asset == null || !site.equals(asset.siteId) || !faction.equals(asset.owner)
                    || launcher.isBeingRidden() || !faction.equals(SiteDeployment.Vehicle.team(launcher))) return hold(engagement, "launcher_authority_changed");
        }
        if (engagement.hasKey("BlockLauncher", 4)) {
            net.minecraft.util.math.BlockPos position = net.minecraft.util.math.BlockPos.fromLong(engagement.getLong("BlockLauncher"));
            if (!world.isBlockLoaded(position)) return false;
            TileEntity tile = world.getTileEntity(position);
            if (tile == null || tile.isInvalid() || !tile.getClass().getName().equals(engagement.getString("BlockLauncherType"))
                    || station == null || !station.bounds.contains(position)) return false;
            if (engagement.hasUniqueId("BlockIdentity") && (!tile.getTileData().hasUniqueId(BLOCK_IDENTITY)
                    || !engagement.getUniqueId("BlockIdentity").equals(tile.getTileData().getUniqueId(BLOCK_IDENTITY)))) return false;
            try {
                if (!faction.equals(tile.getClass().getMethod("getOwnerTeam").invoke(tile))) return false;
            } catch (ReflectiveOperationException | LinkageError incompatible) {
                return false;
            }
        }
        if (!StationedDefenseCrew.authorizes(world, station, launcher)) return hold(engagement, "live_stationed_crew_required");
        InterceptionAuthority.Resolution resolution = InterceptionAuthority.resolve(world, engagement.getUniqueId("Target"),
                null, target -> sites.permitsDefenseFlight(world, site, faction, target)
                        && (!McHeliVehicleProvider.radarInvisible(target) || engagement.getInteger("Tier") == 1
                        && StationedDefenseCrew.visualAuthorizes(world, station, target, launcher)));
        if (resolution.decision != InterceptionAuthority.Decision.INTERCEPT) return hold(engagement, "target_" + resolution.decision.name().toLowerCase(java.util.Locale.ROOT));
        engagement.removeTag("GuidanceHold");
        engagement.setString("ContactType", McHeliVehicleProvider.radarInvisible(resolution.target) ? "VISUAL" : "RADAR");
        engagement.setLong("ContactValidUntil", world.getTotalWorldTime() + 1);
        if (trackedId != resolution.target.getEntityId()) missile.setTrackedEntity(resolution.target);
        if (resolution.target instanceof CoreGuidedProjectile && !engagement.getBoolean(ENGAGEMENT_REPORTED)) {
            engagement.setBoolean(ENGAGEMENT_REPORTED, true);
            publish(missile, resolution.target, faction, ProjectileInterceptionEvent.Outcome.ENGAGED);
        }
        return true;
    }
    private static boolean hold(NBTTagCompound engagement, String reason) {
        engagement.setString("GuidanceHold", reason); return false;
    }

    /** Records native destruction of the authorized core projectile after the terminal callback. */
    public static void recordCoreDestruction(EntityWarTechMissile missile, Entity target) {
        if (target != null && target.isDead) missile.getEntityData().setBoolean("RdpConfirmedIntercept", true);
        if (!(target instanceof CoreGuidedProjectile) || !(missile.world instanceof WorldServer)
                || target.world != missile.world || !target.isDead || !missile.isDead) return;
        NBTTagCompound engagement = missile.getEntityData().getCompoundTag(ENGAGEMENT);
        if (!engagement.getBoolean(ENGAGEMENT_REPORTED) || engagement.getBoolean(DESTRUCTION_REPORTED)
                || !target.getUniqueID().equals(engagement.getUniqueId("Target"))) return;
        engagement.setBoolean(DESTRUCTION_REPORTED, true);
        publish(missile, target, engagement.getString("Faction"), ProjectileInterceptionEvent.Outcome.DESTROYED);
    }

    private static void publish(Entity interceptor, Entity target, String faction, ProjectileInterceptionEvent.Outcome outcome) {
        FactionCore core = FactionCore.INSTANCE;
        if (core == null) return;
        core.getEventBus().postObservation(new ProjectileInterceptionEvent(outcome, "wartech", faction,
                interceptor.dimension, interceptor.getUniqueID(), target.getUniqueID(), executionId(interceptor),
                executionId(target)), failure -> LOGGER.warn("WarTech interception observer failed for {}", target.getUniqueID(), failure));
    }

    private static UUID executionId(Entity entity) {
        return entity.getEntityData().hasUniqueId(EventExecution.NATIVE_TAG)
                ? entity.getEntityData().getUniqueId(EventExecution.NATIVE_TAG) : null;
    }

    public static void abort(EntityWarTechMissile missile) {
        int trackedId = missile.getTrackedEntityId();
        if (trackedId >= 0) {
            MissileTrackingService.releaseReservation(missile.world, trackedId, missile.getEntityId());
        }
        missile.setDead();
    }
}
