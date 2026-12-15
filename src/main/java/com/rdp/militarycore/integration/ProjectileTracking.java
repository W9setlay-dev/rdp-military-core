package com.rdp.militarycore.integration;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.simulation.*;
import com.rdp.militarycore.warfare.*;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.*;
import net.minecraft.world.WorldServer;
import java.util.*;

/** Sensor-owned tracks and evidence-driven responses. No world-wide projectile scan or hidden launch coordinates. */
public final class ProjectileTracking {
    private final FactionCore core;
    private final SimulationRuntime runtime;
    private final WarfareRuntime warfare;
    private final Map<Integer, Integer> cursors = new HashMap<>();
    private final Map<Integer, Integer> sourceCursors = new HashMap<>();
    private final Map<Integer, Set<String>> satellitePublications = new HashMap<>();
    private final HbmSatelliteTracking satellites;
    public ProjectileTracking(FactionCore core, SimulationRuntime runtime, WarfareRuntime warfare) {
        this.core = core; this.runtime = runtime; this.warfare = warfare;
        satellites = net.minecraftforge.fml.common.Loader.isModLoaded("hbm") ? new HbmSatelliteTracking() : null;
    }
    public void sensors(WorldServer world) { if (satellites != null) satellites.tick(world, runtime, warfare); }
    private static long now(WorldServer world) { return world.getMinecraftServer().getWorld(0).getTotalWorldTime(); }
    public void tick(WorldServer world) {
        long local = world.getTotalWorldTime();
        List<ThreatBoard.Contact> contacts = new ArrayList<>(); Set<String> factions = new LinkedHashSet<>();
        for (SimulationData.Site site : runtime.data().getSites()) if (site.bounds.dimension == world.provider.getDimension()
                && runtime.data().canUseSite(site.id) && runtime.data().serviceAvailable(site.id)) factions.add(site.owner);
        for (String faction : factions) for (ThreatBoard.Contact contact : warfare.board().contacts(faction, world.provider.getDimension(), local))
            if ((contact.kind == ThreatBoard.Kind.MUNITION || contact.kind == ThreatBoard.Kind.UAV) && contact.iff == ThreatBoard.Iff.HOSTILE
                    && contact.confidence >= .6 && local >= contact.tick && local - contact.tick <= warfare.policy().trackFreshTicks) contacts.add(contact);
        int start = cursors.getOrDefault(world.provider.getDimension(), 0), processed = Math.min(contacts.size(), warfare.policy().trackingBudget);
        for (int i = 0; i < processed; i++) process(world, contacts.get((start + i) % contacts.size()));
        cursors.put(world.provider.getDimension(), contacts.isEmpty() ? 0 : (start + processed) % contacts.size());
        TrackingSavedData ledger = TrackingSavedData.get(world);
        if (core.getEventScheduler() != null && net.minecraftforge.fml.common.Loader.isModLoaded("wartecmod") && WarTechProvider.garrisonVerified()) {
            int reconBudget = 0;
            for (EventExecution execution : runtime.data().activeEventExecutions()) {
                if (execution.dimension != world.provider.getDimension() || !core.getEventScheduler().isCounterstrikeRecon(execution)) continue;
                if (++reconBudget > warfare.policy().trackingBudget) break;
                readRecon(world, execution);
            }
        }
        List<NBTTagCompound> sources = ledger.sources();
        sources.removeIf(source -> source.getInteger("Dimension") != world.provider.getDimension()
                || !TrackingSavedData.fresh(source, now(world), warfare.policy().sourceLifetime, true));
        int sourceStart = sourceCursors.getOrDefault(world.provider.getDimension(), 0), sourceCount = Math.min(sources.size(), warfare.policy().trackingBudget);
        for (int i = 0; i < sourceCount; i++) {
            NBTTagCompound source = sources.get((sourceStart + i) % sources.size());
            confirm(world, source);
            source = ledger.source(source.getUniqueId("Id"), false);
            boolean recon = source.getLong("ConfirmedAt") < 0;
            if (!authorizes(world, source.getUniqueId("Id"), false, true)) continue;
            if (core.getEventScheduler() == null) { ledger.reason(source.getUniqueId("Id"), "scheduler_unavailable"); continue; }
            UUID id = core.getEventScheduler().offerCounterstrike(world, source, recon);
            ledger.reason(source.getUniqueId("Id"), id == null ? (recon ? "recon_asset_or_template_unavailable" : "no_eligible_counterstrike")
                    : recon ? "recon_requested" : "counterstrike_queued_or_recorded");
        }
        sourceCursors.put(world.provider.getDimension(), sources.isEmpty() ? 0 : (sourceStart + sourceCount) % sources.size());
    }
    private void process(WorldServer world, ThreatBoard.Contact contact) {
        Entity entity = world.getEntityFromUuid(contact.target);
        if (entity == null || entity.isDead || !entity.isAddedToWorld()) return;
        TrackedProjectile projectile = TrackedProjectile.read(entity);
        if (projectile == null || !projectile.hostile(contact.faction)) return;
        ProjectileTrack track = track(world, contact.faction, entity);
        if (track == null) return;
        IncomingThreat threatened = threatened(world, contact.faction, track);
        if (threatened != null) warfare.threatPosture(world, threatened.site, ThreatBoard.Kind.MUNITION);
        // Player retaliation must go through the existing incident reservation, never a coordinate-only bypass.
        if (projectile.playerOwned || projectile.faction == null) return;
        TrackingSavedData ledger = TrackingSavedData.get(world);
        if (threatened != null) ledger.threaten(contact.faction, world.provider.getDimension(), entity.getUniqueID(), now(world));
        Vec3d source = null; boolean launch = false;
        long birth = entity instanceof ProjectileSpawnState ? ((ProjectileSpawnState)entity).rdpProjectileSpawnTick() : -1;
        long ageAtFirst = track.first.tick - birth;
        if (birth >= 0 && ageAtFirst >= 0 && ageAtFirst <= 2 && contact.confidence * 100 >= warfare.policy().sourceConfidencePercent
                && (track.first.sensor == ThreatBoard.Sensor.RADAR || track.first.sensor == ThreatBoard.Sensor.SATELLITE || track.first.sensor == ThreatBoard.Sensor.VISUAL)
                && Math.sqrt(track.first.velocity.squareDistanceTo(Vec3d.ZERO)) * ageAtFirst <= warfare.policy().sourceUncertaintyBlocks) {
            source = track.first.position; launch = true;
        } else if (track.weapon == ProjectileTrack.Weapon.SHELL && track.corroborated && world.isBlockLoaded(new BlockPos(track.latest.position), false)) {
            source = track.sourceAtHeight(world.getHeight(new BlockPos(track.latest.position)).getY() + 1);
            if (source != null && world.isBlockLoaded(new BlockPos(source), false))
                source = track.sourceAtHeight(world.getHeight(new BlockPos(source)).getY() + 1);
        }
        if (source == null || !world.isBlockLoaded(new BlockPos(source), false) || !world.getWorldBorder().contains(new BlockPos(source))) return;
        UUID actor = projectile.shooter != null && !(projectile.shooter instanceof EntityPlayer)
                && projectile.shooter.getDistanceSq(source.x, source.y, source.z) <= 32D * 32D ? projectile.shooter.getUniqueID() : null;
        long observed = now(world) - (world.getTotalWorldTime() - (launch ? track.first.tick : track.latest.tick));
        if (observed < 0) return;
        int mask = 0; for (ThreatBoard.Sensor sensor : contact.sensors) mask |= 1 << sensor.ordinal();
        ledger.evidence(contact.faction, projectile.faction, world.provider.getDimension(), entity.getUniqueID(),
                actor, new BlockPos(source), launch, observed, warfare.policy().counterstrikeCooldown, mask, contact.confidence,
                launch ? Math.max(1, Math.sqrt(track.first.velocity.squareDistanceTo(Vec3d.ZERO)) * ageAtFirst) : 32);
        if (threatened != null) ledger.threaten(contact.faction, world.provider.getDimension(), entity.getUniqueID(), now(world));
    }
    private ProjectileTrack track(WorldServer world, String owner, Entity entity) {
        ProjectileTrack.Weapon weapon = TrackedProjectile.weapon(entity.getClass());
        List<ThreatBoard.Observation> history = warfare.board().history(owner, world.provider.getDimension(), entity.getUniqueID(), world.getTotalWorldTime());
        return weapon == null || history.isEmpty() ? null : new ProjectileTrack(history, weapon);
    }
    private static final class IncomingThreat {
        final SimulationData.Site site; final UUID vehicle; final int eta;
        IncomingThreat(SimulationData.Site site, UUID vehicle, int eta) { this.site = site; this.vehicle = vehicle; this.eta = eta; }
    }
    private IncomingThreat threatened(WorldServer world, String owner, ProjectileTrack track) {
        IncomingThreat best = null; int soonest = Integer.MAX_VALUE;
        for (SimulationData.Site site : runtime.data().getSites()) {
            if (!owner.equals(site.owner) || site.bounds.dimension != world.provider.getDimension()
                    || !runtime.data().canUseSite(site.id) || !runtime.data().serviceAvailable(site.id)) continue;
            int arrival = track.arrival(site.bounds.min.getX(), site.bounds.min.getZ(), site.bounds.max.getX() + 1,
                    site.bounds.max.getZ() + 1, 16, 200);
            if (arrival >= 0 && arrival < soonest) { best = new IncomingThreat(site, null, arrival); soonest = arrival; }
        }
        for (SimulationData.Asset asset : runtime.data().getAssets()) {
            if (asset.dimension != world.provider.getDimension() || asset.status != SimulationData.AssetState.ACTIVE || !owner.equals(asset.owner)) continue;
            Entity vehicle = world.getEntityFromUuid(asset.id);
            if (vehicle == null || vehicle instanceof net.minecraft.entity.EntityLivingBase || vehicle.isDead || !vehicle.isAddedToWorld()
                    || runtime.activeAsset(vehicle) == null) continue;
            SimulationData.Site home = runtime.data().getSite(asset.siteId);
            if (home == null || !owner.equals(home.owner) || !runtime.data().canUseSite(home.id) || !runtime.data().serviceAvailable(home.id)) continue;
            int arrival = track.vehicleArrival(vehicle.getPositionVector(), new Vec3d(vehicle.motionX, vehicle.motionY, vehicle.motionZ), 16, world.getTotalWorldTime());
            if (arrival >= 0 && arrival < soonest) { best = new IncomingThreat(home, asset.id, arrival); soonest = arrival; }
        }
        return best;
    }
    private void confirm(WorldServer world, NBTTagCompound source) {
        if (source.getLong("ConfirmedAt") >= 0) return;
        long local = world.getTotalWorldTime();
        for (ThreatBoard.Contact contact : warfare.board().contacts(source.getString("Owner"), world.provider.getDimension(), local)) {
            if (contact.iff != ThreatBoard.Iff.HOSTILE || contact.confidence * 100 < warfare.policy().sourceConfidencePercent || local < contact.tick || local - contact.tick > warfare.policy().trackFreshTicks
                    || !contact.sensors.contains(ThreatBoard.Sensor.VISUAL) && !contact.sensors.contains(ThreatBoard.Sensor.SATELLITE)) continue;
            Entity actor = world.getEntityFromUuid(contact.target);
            if (actor == null || actor instanceof net.minecraft.entity.EntityLivingBase || actor.isDead || TrackedProjectile.weapon(actor.getClass()) != null
                    || !source.getString("Hostile").equals(SiteOperations.faction(core, actor))) continue;
            // A random hostile infantryman near an estimated battery position is not a launcher confirmation.
            SimulationData.Asset asset = runtime.activeAsset(actor);
            if (asset == null || !sourceRole(actor, asset.role)) continue;
            long observed = now(world) - (local - contact.tick);
            if (observed >= 0) TrackingSavedData.get(world).confirm(source.getUniqueId("Id"), actor.getUniqueID(), new BlockPos(contact.position), observed,
                    contact.confidence, contact.sensors.contains(ThreatBoard.Sensor.VISUAL) ? ThreatBoard.Sensor.VISUAL : ThreatBoard.Sensor.SATELLITE);
        }
    }
    public boolean authorizes(WorldServer world, UUID id, boolean recon, boolean search) {
        NBTTagCompound source = TrackingSavedData.get(world).source(id, recon);
        if (source == null || source.getInteger("Dimension") != world.provider.getDimension()
                || !source.getBoolean("Threatened")
                || !TrackingSavedData.fresh(source, now(world), warfare.policy().sourceLifetime, search || recon)
                || !search && !recon && (source.getDouble("Confidence") * 100 < warfare.policy().sourceConfidencePercent
                    || source.getDouble("Uncertainty") > warfare.policy().sourceUncertaintyBlocks)
                || !core.areHostile(source.getString("Owner"), source.getString("Hostile"))
                || "rdp:civilian_settlements".equals(source.getString("Hostile"))) return false;
        BlockPos position = BlockPos.fromLong(source.getLong("Position"));
        if (!world.isBlockLoaded(position, false) || !world.getWorldBorder().contains(position)) return false;
        SimulationData.Site territorial = runtime.data().findSite(world.provider.getDimension(), position);
        if (territorial != null && (!core.areHostile(source.getString("Owner"), territorial.owner) || "rdp:civilian_settlements".equals(territorial.owner))) return false;
        if (!recon && !search && source.hasUniqueId("Actor")) {
            Entity actor = world.getEntityFromUuid(Objects.requireNonNull(source.getUniqueId("Actor")));
            if (actor == null || actor instanceof EntityPlayer || actor.isDead || !actor.isAddedToWorld()
                    || actor.getPosition().distanceSq(position) > 16D * 16D || !source.getString("Hostile").equals(SiteOperations.faction(core, actor))) return false;
        }
        return true;
    }
    public boolean publishSatellite(WorldServer world, String owner, UUID target) {
        Set<String> published = satellitePublications.computeIfAbsent(world.provider.getDimension(), ignored -> new HashSet<>());
        String key = owner + "/" + target;
        if (!published.contains(key) && published.size() >= 4096) return false;
        published.add(key); return true;
    }
    public boolean satellitePublished(WorldServer world, String owner, UUID target) {
        return satellitePublications.getOrDefault(world.provider.getDimension(), Collections.emptySet()).contains(owner + "/" + target);
    }
    public void confirmRecon(WorldServer world, String owner, UUID actorId, BlockPos position, long localObserved, float quality) {
        Entity actor = world.getEntityFromUuid(actorId);
        if (!Float.isFinite(quality) || quality * 100 < warfare.policy().sourceConfidencePercent || quality > 1
                || actor == null || actor instanceof net.minecraft.entity.EntityLivingBase || actor.isDead || !actor.isAddedToWorld() || TrackedProjectile.weapon(actor.getClass()) != null
                || localObserved < 0 || localObserved > world.getTotalWorldTime() || world.getTotalWorldTime() - localObserved > warfare.policy().trackFreshTicks
                || actor.getPosition().distanceSq(position) > 16D * 16D) return;
        SimulationData.Asset asset = runtime.activeAsset(actor);
        if (asset == null || !sourceRole(actor, asset.role) || !core.areHostile(owner, asset.owner)) return;
        TrackingSavedData ledger = TrackingSavedData.get(world);
        for (NBTTagCompound row : ledger.sources()) if (owner.equals(row.getString("Owner")) && asset.owner.equals(row.getString("Hostile"))
                && row.getInteger("Dimension") == world.provider.getDimension() && TrackingSavedData.fresh(row, now(world), warfare.policy().sourceLifetime, true))
            ledger.confirm(row.getUniqueId("Id"), actorId, position, now(world) - (world.getTotalWorldTime() - localObserved), quality, ThreatBoard.Sensor.VISUAL);
    }
    private static boolean sourceRole(Entity actor, String role) {
        if (role.contains("artillery") || role.contains("missile") || role.contains("mlrs") || role.contains("launcher")) return true;
        if (net.minecraftforge.fml.common.Loader.isModLoaded("wartecmod") && WarTechProvider.garrisonVerified()
                && actor instanceof com.wartec.wartecmod.port.entity.EntityWarTechBase) {
            com.wartec.wartecmod.port.entity.EntityWarTechBase vehicle = (com.wartec.wartecmod.port.entity.EntityWarTechBase)actor;
            com.wartec.wartecmod.port.entity.ModernVehicleProfile modern = com.wartec.wartecmod.port.entity.ModernVehicleProfile.of(vehicle.getProfile());
            return modern != null && modern.isMlrs() || com.wartec.wartecmod.port.entity.TubeArtilleryProfile.of(vehicle.getProfile()) != null
                    || actor instanceof com.wartec.wartecmod.port.entity.EntityStrategicTel;
        }
        return false;
    }
    private void readRecon(WorldServer world, EventExecution execution) {
        if (execution.phase != EventExecution.Phase.OBSERVING || !authorizes(world, execution.source, true, execution.faction, execution.contact)) return;
        Entity body = world.getEntityFromUuid(execution.nativeId(0));
        if (!(body instanceof com.wartec.wartecmod.port.entity.EntityCustomUav) || body.isDead || !body.isAddedToWorld()
                || !execution.ownsEntity(body.getUniqueID()) || !execution.faction.equals(SiteOperations.faction(core, body))) return;
        com.wartec.wartecmod.port.uav.UavReconReport report = ((com.wartec.wartecmod.port.entity.EntityCustomUav)body).getReconReport();
        if (report == null || !report.hasDimension() || report.getDimension() != world.provider.getDimension()) return;
        int seen = 0;
        for (com.wartec.wartecmod.port.uav.UavReconReport.ReconContact contact : report.getContacts()) {
            if (++seen > 128) break;
            if (contact.uuid == null || contact.friendly || contact.relation != com.rdp.militarycore.player.FactionReconReport.Contact.RELATION_HOSTILE) continue;
            try { confirmRecon(world, execution.faction, UUID.fromString(contact.uuid), new BlockPos(contact.x, contact.y, contact.z), contact.lastSeen, contact.quality); }
            catch (IllegalArgumentException malformedIdentity) { /* A malformed native contact never confirms a source. */ }
        }
    }
    public boolean authorizes(WorldServer world, UUID id, boolean recon, String owner, BlockPos target) {
        if (!authorizes(world, id, recon, false)) return false;
        NBTTagCompound source = TrackingSavedData.get(world).source(id, recon);
        return owner.equals(source.getString("Owner")) && target != null && (recon
                ? target.distanceSq(BlockPos.fromLong(source.getLong("Position"))) <= 32D * 32D : target.toLong() == source.getLong("Position"));
    }
    /** Shared satellite tracks may supplement native acquisition only at the station's own staffed site. */
    public boolean defenseContact(WorldServer world, Entity target, Vec3d origin, String owner) {
        if (world.isRemote || !world.getMinecraftServer().isCallingFromMinecraftThread() || !runtime.belongsToServer(world)) return false;
        TrackedProjectile projectile = TrackedProjectile.read(target);
        if (projectile == null || !projectile.hostile(owner)) return false;
        SimulationData.Site site = runtime.data().findSite(world.provider.getDimension(), new BlockPos(origin));
        if (site == null || !site.owner.equals(owner) || !runtime.data().canUseSite(site.id) || !runtime.data().serviceAvailable(site.id)
                || !warfare.weaponsFree(world, site) || !StationedDefenseCrew.authorizes(world, site, null)) return false;
        for (ThreatBoard.Contact contact : warfare.board().contacts(owner, world.provider.getDimension(), world.getTotalWorldTime())) {
            if (!contact.target.equals(target.getUniqueID()) || contact.iff != ThreatBoard.Iff.HOSTILE || contact.confidence < .6
                    || world.getTotalWorldTime() < contact.tick || world.getTotalWorldTime() - contact.tick > warfare.policy().trackFreshTicks) continue;
            for (NBTTagCompound binding : TrackingSavedData.get(world).satellites()) if (binding.getInteger("Dimension") == world.provider.getDimension()
                    && site.id.equals(binding.getUniqueId("Site")) && owner.equals(binding.getString("Owner")) && contact.observers.contains(binding.getUniqueId("Id"))
                    && satellites != null && "operational".equals(HbmSatelliteTracking.status(world, runtime, binding))) return true;
        }
        return false;
    }
    public double urgency(WorldServer world, Entity target, String owner) {
        ProjectileTrack track = track(world, owner, target);
        if (track == null || world.getTotalWorldTime() - track.latest.tick > warfare.policy().trackFreshTicks) return Double.POSITIVE_INFINITY;
        IncomingThreat threat = threatened(world, owner, track);
        return threat == null ? Double.POSITIVE_INFINITY : threat.eta;
    }
    public List<String> describe(WorldServer world, String owner) {
        List<String> result = new ArrayList<>();
        for (ThreatBoard.Contact contact : warfare.board().contacts(owner, world.provider.getDimension(), world.getTotalWorldTime())) {
            Entity entity = world.getEntityFromUuid(contact.target); if (entity == null) continue;
            ProjectileTrack track = track(world, owner, entity); if (track == null) continue;
            IncomingThreat threat = threatened(world, owner, track);
            result.add(contact.target + " " + track.weapon + " samples=" + track.samples + " sensors=" + contact.sensors
                    + " iff=" + contact.iff
                    + " age=" + (world.getTotalWorldTime() - contact.tick) + " threatenedSite=" + (threat == null ? "none" : threat.site.id)
                    + " threatenedVehicle=" + (threat == null ? "none" : threat.vehicle)
                    + " eta=" + urgency(world, entity, owner));
        }
        for (NBTTagCompound source : TrackingSavedData.get(world).sources()) if (owner.equals(source.getString("Owner"))
                && source.getInteger("Dimension") == world.provider.getDimension()) result.add(source.getUniqueId("Id") + " source="
                        + BlockPos.fromLong(source.getLong("Position")) + " confirmed=" + (source.getLong("ConfirmedAt") >= 0)
                        + " confidence=" + source.getDouble("Confidence") + " uncertainty=" + source.getDouble("Uncertainty")
                        + " sensorMask=" + source.getInteger("SensorMask")
                        + " incoming=" + source.getBoolean("Threatened")
                        + " fresh=" + TrackingSavedData.fresh(source, now(world), warfare.policy().sourceLifetime, false) + " " + source.getString("Reason"));
        return result;
    }
    public void unload(int dimension) { cursors.remove(dimension); sourceCursors.remove(dimension); satellitePublications.remove(dimension); if (satellites != null) satellites.unload(dimension); }
}
