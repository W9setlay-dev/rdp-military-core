package com.rdp.militarycore.integration;

import com.hbm.api.entity.RadarEntry;
import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.warfare.*;
import net.minecraft.entity.Entity;
import net.minecraft.world.WorldServer;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Reads the provider's completed contact list, never its global candidate scan. */
public final class HbmRadarContacts {
    private static boolean enabled = true;
    private HbmRadarContacts() {}
    public static void observed(net.minecraft.tileentity.TileEntity radar) {
        if (!enabled) return;
        try { read(radar); }
        catch (ReflectiveOperationException | LinkageError | RuntimeException incompatible) {
            enabled = false;
            org.apache.logging.log4j.LogManager.getLogger("rdp_military_adapters").warn("HBM radar contact bridge disabled after native API failure: {}", incompatible.toString());
        }
    }
    @SuppressWarnings("unchecked")
    private static void read(net.minecraft.tileentity.TileEntity radar) throws ReflectiveOperationException {
        FactionCore core = FactionCore.INSTANCE;
        if (!(radar.getWorld() instanceof WorldServer) || core == null || core.warfare() == null || core.getSimulation() == null
                || !core.getSimulation().isLoaded() || radar.getClass().getField("jammed").getBoolean(radar)
                || (Long)radar.getClass().getMethod("getPower").invoke(radar) < radar.getClass().getField("consumption").getInt(null)) return;
        WorldServer world = (WorldServer) radar.getWorld();
        if (!world.getMinecraftServer().isCallingFromMinecraftThread() || !core.getSimulation().belongsToServer(world)) return;
        SimulationData.Site site = core.getSimulation().data().findSite(world.provider.getDimension(), radar.getPos());
        if (site == null || !core.getSimulation().data().canUseSite(site.id)
                || !core.getSimulation().data().serviceAvailable(site.id) || !StationedDefenseCrew.authorizes(world, site, null)
                || PostureRegistry.get(world).defense(site.id, site.defenseArmed) == PostureRegistry.Defense.GREEN) return;
        List<RadarEntry> entries = (List<RadarEntry>)radar.getClass().getField("entries").get(radar);
        if (entries == null) return;
        UUID sensor = UUID.nameUUIDFromBytes(("hbm-radar/" + site.id + "/" + radar.getPos().toLong()).getBytes(StandardCharsets.UTF_8));
        core.warfare().sensorAnchor(world, site, sensor, radar.getPos());
        int count = 0;
        for (RadarEntry entry : new ArrayList<>(entries)) {
            if (++count > 128) break;
            if (entry.dim != world.provider.getDimension()) continue;
            Entity target = world.getEntityByID(entry.entityID);
            TrackedProjectile projectile = target == null ? null : TrackedProjectile.read(target);
            ThreatBoard.Iff iff = projectile == null ? ThreatBoard.Iff.HOSTILE : projectile.iff(site.owner);
            if (target == null || target.isDead || !target.isAddedToWorld()
                    || target.getDistanceSq(entry.posX, entry.posY, entry.posZ) > 32 * 32
                    || !(projectile != null ? iff != ThreatBoard.Iff.FRIENDLY : target instanceof com.rdp.militarycore.projectile.CoreGuidedProjectile
                    ? SiteCombat.hostileProjectile(site.owner, (com.rdp.militarycore.projectile.CoreGuidedProjectile)target)
                    : SiteCombat.hostile(core, core.getSimulation().data(), site.owner, target))) continue;
            core.warfare().board().observe(new ThreatBoard.Observation(target.getUniqueID(), sensor, site.owner,
                    world.provider.getDimension(), WarfareRuntime.classify(target), ThreatBoard.Sensor.RADAR, iff,
                    target.getPositionVector(), new net.minecraft.util.math.Vec3d(target.motionX, target.motionY, target.motionZ),
                    world.getTotalWorldTime(), .85), world.getTotalWorldTime());
            if (iff == ThreatBoard.Iff.HOSTILE) core.warfare().threatPosture(world, site, WarfareRuntime.classify(target));
        }
    }
}
