package com.rdp.militarycore.integration;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.simulation.*;
import com.rdp.militarycore.warfare.*;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.*;
import java.lang.reflect.*;
import java.util.*;

/** Reads only per-radar native detection receipts, not the provider's global track candidates. */
public final class WarTechTracking {
    private static boolean enabled = true;
    private WarTechTracking() {}
    public static void radar(World world, int radarId, String owner, double range) {
        FactionCore core = FactionCore.INSTANCE;
        if (!enabled || !(world instanceof WorldServer) || !world.getMinecraftServer().isCallingFromMinecraftThread()
                || core == null || core.warfare() == null || core.getSimulation() == null || !core.getSimulation().isLoaded()
                || !core.getSimulation().belongsToServer(world)) return;
        SimulationRuntime runtime = core.getSimulation(); Entity radar = world.getEntityByID(radarId);
        SimulationData.Asset asset = radar == null ? null : runtime.activeAsset(radar);
        SimulationData.Site site = asset == null ? null : runtime.data().getSite(asset.siteId);
        if (site == null || !site.owner.equals(owner) || !runtime.data().canUseSite(site.id) || !runtime.data().serviceAvailable(site.id)
                || !StationedDefenseCrew.authorizes((WorldServer)world, site, radar)
                || WarTechProvider.mobileDefenseReadiness(radar, owner, (int)Math.min(32768, range), true).coverage <= 0) return;
        try {
            Class<?> service = Class.forName("com.wartec.wartecmod.port.network.MissileTrackingService");
            Method getter = service.getDeclaredMethod("getWorldTracks", World.class); getter.setAccessible(true);
            Object state = getter.invoke(null, world);
            Map<?, ?> tracks = (Map<?, ?>)field(state, "tracks");
            int inspected = 0, accepted = 0;
            for (Object track : tracks.values()) {
                if (++inspected > 16384 || accepted >= 128) break;
                Object seen = ((Map<?, ?>)field(track, "radarSeen")).get(radarId);
                if (!(seen instanceof Long) || (Long)seen != world.getTotalWorldTime()) continue;
                Entity target = (Entity)field(track, "entity");
                TrackedProjectile projectile = target == null ? null : TrackedProjectile.read(target);
                ThreatBoard.Iff iff = projectile == null ? ThreatBoard.Iff.HOSTILE : projectile.iff(owner);
                if (target == null || target.world != world || target.isDead || !target.isAddedToWorld()
                        || (projectile == null ? !SiteCombat.hostile(core, runtime.data(), owner, target) : iff == ThreatBoard.Iff.FRIENDLY)) continue;
                core.warfare().nativeContact((WorldServer)world, site, radar, target, ThreatBoard.Sensor.RADAR, iff); accepted++;
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException incompatible) {
            enabled = false;
            org.apache.logging.log4j.LogManager.getLogger("rdp_military_adapters").warn("WarTech radar receipt bridge disabled", incompatible);
        }
    }
    private static Object field(Object instance, String name) throws ReflectiveOperationException {
        Field field = instance.getClass().getDeclaredField(name); field.setAccessible(true); return field.get(instance);
    }
    public static boolean satelliteContact(World world, Entity target, Vec3d origin, String owner, boolean nativeContact) {
        FactionCore core = FactionCore.INSTANCE;
        if (!(world instanceof WorldServer) || core == null || core.warfare() == null || core.getSimulation() == null
                || !core.getSimulation().isLoaded() || !core.getSimulation().belongsToServer(world)
                || !Objects.requireNonNull(world.getMinecraftServer()).isCallingFromMinecraftThread() || target == null) return nativeContact;
        SimulationData.Site site = core.getSimulation().data().findSite(world.provider.getDimension(), new net.minecraft.util.math.BlockPos(origin));
        if (site == null || !site.owner.equals(owner)) return nativeContact;
        boolean satelliteOnly = core.warfare().tracking().satellitePublished((WorldServer)world, owner, target.getUniqueID());
        for (ThreatBoard.Contact contact : core.warfare().board().contacts(owner, world.provider.getDimension(), world.getTotalWorldTime()))
            if (contact.target.equals(target.getUniqueID()) && !contact.sensors.equals(Collections.singleton(ThreatBoard.Sensor.SATELLITE))) satelliteOnly = false;
        try {
            boolean satellite = core.warfare().tracking().defenseContact((WorldServer)world, target, origin, owner);
            return satelliteOnly ? satellite : nativeContact || satellite;
        } catch (com.rdp.militarycore.persistence.ValidatedSavedData.Unavailable unreadable) { return false; }
    }
    public static double priority(World world, String owner, Entity target, double original) {
        FactionCore core = FactionCore.INSTANCE;
        if (!(world instanceof WorldServer) || core == null || core.warfare() == null || core.getSimulation() == null
                || !core.getSimulation().isLoaded() || !core.getSimulation().belongsToServer(world)
                || !Objects.requireNonNull(world.getMinecraftServer()).isCallingFromMinecraftThread()) return original;
        double eta = core.warfare().tracking().urgency((WorldServer)world, target, owner);
        return Double.isFinite(eta) ? original * Math.max(.25, Math.min(1, .25 + eta / 200D)) : original;
    }
}
