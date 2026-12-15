package com.rdp.militarycore.integration;

import com.hbm.saveddata.satellites.*;
import com.hbm.tileentity.machine.TileEntityMachineSatLink;
import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.ai.adapters.ProviderArchive;
import com.rdp.militarycore.simulation.*;
import com.rdp.militarycore.warfare.*;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.*;
import net.minecraft.world.WorldServer;
import java.util.*;

/** Requests actual native surveys. Cached entity references become immutable observations only once per survey. */
public final class HbmSatelliteTracking {
    private final Map<Integer, Integer> cursors = new HashMap<>();
    private boolean enabled = true;
    public static boolean available() { return ProviderArchive.matches(ProviderArchive.sourceOf("hbm"), HbmMissileDefense.SHA256); }
    public static String status(WorldServer world, SimulationRuntime runtime, NBTTagCompound binding) {
        if (!available()) return "native_satellite_api_unavailable";
        SimulationData.Site site = runtime.data().getSite(binding.getUniqueId("Site"));
        if (site == null || site.bounds.dimension != world.provider.getDimension() || !site.owner.equals(binding.getString("Owner"))
                || !runtime.data().canUseSite(site.id) || !runtime.data().serviceAvailable(site.id)) return "site_unavailable_or_captured";
        BlockPos position = BlockPos.fromLong(binding.getLong("Station"));
        if (!site.bounds.contains(position) || !world.isBlockLoaded(position)) return "station_unloaded";
        TileEntity tile = world.getTileEntity(position);
        if (!(tile instanceof TileEntityMachineSatLink) || tile.isInvalid()) return "station_missing";
        TileEntityMachineSatLink station = (TileEntityMachineSatLink)tile;
        if (!station.connected || station.freq != binding.getInteger("Frequency")) return "station_disconnected";
        Satellite satellite = SatelliteSavedData.getData(world).getSatFromFreq(station.freq);
        return satellite instanceof SatelliteRadar ? "operational" : "native_radar_satellite_missing";
    }
    public static UUID enroll(WorldServer world, SimulationRuntime runtime, SimulationData.Site site, BlockPos position, int frequency) {
        NBTTagCompound binding = new NBTTagCompound(); binding.setUniqueId("Site", site.id); binding.setString("Owner", site.owner);
        binding.setLong("Station", position.toLong()); binding.setInteger("Frequency", frequency);
        String state = status(world, runtime, binding);
        if (!"operational".equals(state)) throw new IllegalStateException(state);
        UUID id = TrackingSavedData.get(world).enroll(site.owner, site.id, world.provider.getDimension(), position, frequency);
        TerrainTrenches.flush(world.getMinecraftServer().getWorld(0)); return id;
    }
    public void tick(WorldServer world, SimulationRuntime runtime, WarfareRuntime warfare) {
        if (!enabled || !available() || world.getTotalWorldTime() % warfare.policy().satelliteScanTicks != 0) return;
        try {
            List<NBTTagCompound> bindings = TrackingSavedData.get(world).satellites();
            bindings.removeIf(row -> row.getInteger("Dimension") != world.provider.getDimension());
            if (bindings.isEmpty()) return;
            int start = cursors.getOrDefault(world.provider.getDimension(), 0), count = Math.min(2, bindings.size());
            for (int i = 0; i < count; i++) {
                NBTTagCompound row = bindings.get((start + i) % bindings.size());
                if (!"operational".equals(status(world, runtime, row))) continue;
                SatelliteRadar satellite = (SatelliteRadar)SatelliteSavedData.getData(world).getSatFromFreq(row.getInteger("Frequency"));
                satellite.onCommandImpl(world, "survey");
                SimulationData.Site site = runtime.data().getSite(row.getUniqueId("Site"));
                int budget = 0;
                for (Entity target : new ArrayList<>(satellite.cachedRadarResults)) {
                    if (++budget > 128) break;
                    if (target == null || target.world != world || target.isDead || !target.isAddedToWorld()
                            || !world.isBlockLoaded(target.getPosition(), false)
                            || Math.hypot(target.posX - satellite.targetX, target.posZ - satellite.targetZ) > SatelliteRadar.MAX_SCAN_RANGE) continue;
                    TrackedProjectile projectile = TrackedProjectile.read(target);
                    ThreatBoard.Iff iff = projectile == null ? ThreatBoard.Iff.HOSTILE : projectile.iff(site.owner);
                    if (projectile != null ? iff == ThreatBoard.Iff.FRIENDLY : !SiteCombat.hostile(FactionCore.INSTANCE, runtime.data(), site.owner, target)) continue;
                    warfare.board().observe(new ThreatBoard.Observation(target.getUniqueID(), row.getUniqueId("Id"), site.owner,
                            world.provider.getDimension(), WarfareRuntime.classify(target), ThreatBoard.Sensor.SATELLITE, iff,
                            target.getPositionVector(), new Vec3d(target.motionX, target.motionY, target.motionZ), world.getTotalWorldTime(), .8), world.getTotalWorldTime());
                    if (projectile != null && iff == ThreatBoard.Iff.HOSTILE && net.minecraftforge.fml.common.Loader.isModLoaded("wartecmod") && WarTechProvider.garrisonVerified()
                            && warfare.tracking().publishSatellite(world, site.owner, target.getUniqueID()))
                        com.wartec.wartecmod.port.network.MissileTrackingService.reportReconContact(world, site.owner, target, .8F);
                }
            }
            cursors.put(world.provider.getDimension(), (start + count) % bindings.size());
        } catch (RuntimeException | LinkageError incompatible) {
            if (incompatible instanceof com.rdp.militarycore.persistence.ValidatedSavedData.Unavailable) throw incompatible;
            enabled = false;
            org.apache.logging.log4j.LogManager.getLogger("rdp_military_adapters").warn("Satellite tracking disabled after native API failure", incompatible);
        }
    }
    public void unload(int dimension) { cursors.remove(dimension); }
}
