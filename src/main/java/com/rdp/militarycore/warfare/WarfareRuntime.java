package com.rdp.militarycore.warfare;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.simulation.*;
import com.rdp.militarycore.ai.actor.FactionActorRecord;
import com.rdp.militarycore.player.FactionPlayerCapability;
import net.minecraft.entity.*;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.*;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.*;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import java.nio.file.Path;
import java.io.IOException;
import java.util.*;

/** Server owner for loaded sensor policy. Radar observations enter only from native contact checks. */
public final class WarfareRuntime {
    private final FactionCore core;
    private final SimulationRuntime runtime;
    private final Path policyPath;
    private WarfareConfig policy;
    private ThreatBoard board;
    private final Map<Integer, Integer> cursors = new HashMap<>();
    private final Map<UUID, Long> lastAlert = new HashMap<>();
    private final Map<Integer, Integer> validationCursors = new HashMap<>();
    private final Map<UUID, Entity> defenseFlights = new LinkedHashMap<>();
    private final Map<UUID, LivingDeathEvent> pendingPersonnelDeaths = new LinkedHashMap<>();
    private final Map<UUID, SensorAnchor> anchors = new LinkedHashMap<>();
    private final Map<String, DominanceSnapshot> dominanceCache = new LinkedHashMap<>();
    private MissionBudget admission;
    private long admissionTick = -1;
    private static final class DominanceSnapshot {
        final AirDominance.Result result; final long tick; final int dimension;
        DominanceSnapshot(AirDominance.Result result, long tick, int dimension) { this.result = result; this.tick = tick; this.dimension = dimension; }
    }
    private static final class SensorAnchor {
        final UUID site; final BlockPos position; final int dimension; final long tick;
        SensorAnchor(UUID site, BlockPos position, int dimension, long tick) { this.site = site; this.position = position.toImmutable(); this.dimension = dimension; this.tick = tick; }
    }
    private final LaunchWarnings launchWarnings;
    private final com.rdp.militarycore.integration.ProjectileTracking tracking;
    public WarfareRuntime(FactionCore core, SimulationRuntime runtime, Path policyPath) throws IOException {
        this.core = core; this.runtime = runtime; this.policyPath = policyPath;
        WarfareConfig.installDefault(policyPath); policy = WarfareConfig.read(policyPath);
        board = new ThreatBoard(4096, policy.contactLifetime);
        launchWarnings = net.minecraftforge.fml.common.Loader.isModLoaded("mcheli")
                ? new com.rdp.militarycore.integration.McHeliLaunchWarning() : LaunchWarnings.NONE;
        tracking = new com.rdp.militarycore.integration.ProjectileTracking(core, runtime, this);
    }
    public WarfareConfig policy() { return policy; }
    public ThreatBoard board() { return board; }
    public com.rdp.militarycore.integration.ProjectileTracking tracking() { return tracking; }
    public boolean admit(WorldServer world, String id, String faction, int dimension, MissionBudget.Category category) {
        return admit(world, id, faction, dimension, category, null, false);
    }
    public boolean admit(WorldServer world, String id, String faction, int dimension, MissionBudget.Category category, BlockPos target, boolean attack) {
        if (!ready(world) || runtime.isWritePending()) return false;
        long now = world.getMinecraftServer().getWorld(0).getTotalWorldTime();
        try {
            if (admission == null || admissionTick != now) {
                MissionBudget candidate = new MissionBudget();
                for (NBTTagCompound operation : com.rdp.militarycore.warfare.uid.UidLedger.get(world).operations()) {
                    if (com.rdp.militarycore.warfare.uid.UidLedger.holds(operation)) {
                        String idOwner = "uid/" + operation.getUniqueId("Id");
                        candidate.add(idOwner, operation.getString("Owner"), operation.getInteger("Dimension"), MissionBudget.Category.OTHER);
                        candidate.occupy(idOwner, operation.getInteger("Dimension"), BlockPos.fromLong(operation.getLong("Goal")), true, operation.getLong("Created"));
                    }
                }
                for (OperationRecord operation : runtime.data().getOperations()) if ("convoy".equals(operation.sourceOwner) && operation.phase != OperationRecord.Phase.PROPOSED && !operation.phase.isTerminal()) {
                    candidate.add("convoy/" + operation.sourceId, operation.faction, operation.dimension, MissionBudget.Category.OTHER);
                }
                for (NBTTagCompound row : StrikeLedgerSavedData.get(world).records()) {
                    StrikeLedgerSavedData.Phase phase = StrikeLedgerSavedData.Phase.valueOf(row.getString("Phase"));
                    boolean active = !StrikeLedgerSavedData.terminal(phase) || phase == StrikeLedgerSavedData.Phase.RECONCILE_NEEDED || row.getBoolean("RecoveryPending");
                    StrikeLedgerSavedData.Profile profile = StrikeLedgerSavedData.Profile.valueOf(row.getString("Profile"));
                    String owner = "strike/" + row.getUniqueId("Id");
                    if (active) candidate.add(owner, row.getString("Faction"), row.getInteger("Dimension"), MissionBudget.profile(profile));
                    if (MissionBudget.attack(profile) && !row.getBoolean("AssessedFailed") && (active || phase != StrikeLedgerSavedData.Phase.ABORTED
                            && now - row.getLong("ChangedAt") < policy.deconflictionTicks)) candidate.occupy(owner, row.getInteger("Dimension"), BlockPos.fromLong(row.getLong("Target")), active, row.getLong("ChangedAt"));
                }
                for (EventExecution event : runtime.data().getEventExecutions()) {
                    boolean active = event.phase != EventExecution.Phase.QUEUED && (!event.phase.terminal() || event.phase == EventExecution.Phase.RECONCILE_NEEDED);
                    if (active) candidate.add("linked/" + event.id, event.faction, event.dimension, core.getEventScheduler() == null ? null : core.getEventScheduler().missionCategory(event));
                    boolean held = active || event.phase == EventExecution.Phase.QUEUED && !event.previousSteps.isEmpty();
                    if ((held || event.phase == EventExecution.Phase.COMPLETED && now - event.dueAt < policy.deconflictionTicks)
                            && (core.getEventScheduler() == null || core.getEventScheduler().attacks(event))) candidate.occupy("linked/" + event.id, event.dimension, event.contact, held, event.dueAt);
                }
                for (NBTTagCompound row : com.rdp.militarycore.event.ScheduledEventSavedData.get(world).records()) {
                    com.rdp.militarycore.event.ScheduledEventDefinition definition = core.getEventScheduler() == null ? null : core.getEventScheduler().getDefinition(row.getString("Definition"));
                    String owner = "legacy/" + com.rdp.militarycore.event.ScheduledEventSavedData.identity(row.getString("Definition"), row.getUniqueId("Operation"));
                    boolean active = Arrays.asList("DISPATCHING", "ACTIVE", "RECONCILE_NEEDED").contains(row.getString("State"));
                    if (active) candidate.add(owner,
                            row.hasKey("Faction", 8) ? row.getString("Faction") : definition == null ? null : definition.getFactionId(), row.getInteger("Dimension"),
                            row.hasKey("Category", 8) ? MissionBudget.Category.valueOf(row.getString("Category")) : definition == null ? null : MissionBudget.event(definition.getSpawnType()));
                    boolean offensive = row.hasKey("Attack", 1) ? row.getBoolean("Attack") : definition == null || MissionBudget.attack(definition.getSpawnType());
                    if (offensive && (active || "COMPLETED".equals(row.getString("State")) && row.hasKey("ChangedAt", 4) && now - row.getLong("ChangedAt") < policy.deconflictionTicks)) {
                        NBTTagCompound position = row.getCompoundTag("Target");
                        candidate.occupy(owner, row.getInteger("Dimension"), row.hasKey("Target", 10) ? new BlockPos(position.getDouble("X"), position.getDouble("Y"), position.getDouble("Z")) : null,
                                active, row.hasKey("ChangedAt", 4) ? row.getLong("ChangedAt") : 0);
                    }
                }
                admission = candidate; admissionTick = now;
            }
            return admission.reserve(id, faction, dimension, category, target, attack, now, policy);
        } catch (com.rdp.militarycore.persistence.ValidatedSavedData.Unavailable unreadable) { return false; }
    }
    public FrontlineModel frontline(WorldServer world, String faction) {
        return new FrontlineModel(runtime.data().getSites(), board.contacts(faction, world.provider.getDimension(), world.getTotalWorldTime()),
                faction, world.provider.getDimension(), core::areHostile);
    }
    public AirDominance.Result dominance(WorldServer world, String faction, BlockPos objective) {
        com.rdp.militarycore.faction.FactionIds.requireValid(faction);
        if (!ready(world)) return AirDominance.assess(false, 0, 0, 0, 0, 0);
        long now = world.getTotalWorldTime();
        String key = faction + "/" + world.provider.getDimension() + "/" + Math.floorDiv(objective.getX(), 32) + "/" + Math.floorDiv(objective.getZ(), 32);
        DominanceSnapshot cached = dominanceCache.get(key);
        if (cached != null && now >= cached.tick && now - cached.tick < 100) return cached.result;
        AirDominance.Result result = computeDominance(world, faction, objective);
        dominanceCache.values().removeIf(row -> row.dimension == world.provider.getDimension() && (now < row.tick || now - row.tick >= 100));
        if (dominanceCache.size() < 256) dominanceCache.put(key, new DominanceSnapshot(result, now, world.provider.getDimension()));
        return result;
    }
    private AirDominance.Result computeDominance(WorldServer world, String faction, BlockPos objective) {
        int radars = 0, interceptors = 0, sams = 0, recovered = 0, lost = 0;
        boolean coverageKnown = false;
        if (net.minecraftforge.fml.common.Loader.isModLoaded("wartecmod") && com.rdp.militarycore.integration.WarTechProvider.verified()) {
            for (com.rdp.militarycore.network.FactionAirDefenseNetwork.Node node : com.rdp.militarycore.network.FactionAirDefenseNetwork.read(
                    world, com.rdp.militarycore.network.FactionNetworkRegistry.get(world), faction::equals)) {
                if (node.position == null || node.activeCoverage <= 0 || node.position.distanceSq(objective) > (double)node.activeCoverage * node.activeCoverage) continue;
                Entity entity = world.getEntityFromUuid(node.entity); SimulationData.Asset asset = entity == null ? null : runtime.activeAsset(entity);
                SimulationData.Site site = asset == null ? null : runtime.data().getSite(asset.siteId);
                if (site == null || !runtime.data().serviceAvailable(site.id)
                        || !com.rdp.militarycore.integration.StationedDefenseCrew.authorizes(world, site, entity)) continue;
                if (node.isRadar()) { radars++; coverageKnown = true; }
                else if (node.loadedRounds != null && node.loadedRounds > 0) interceptors++;
            }
            for (ThreatBoard.Contact contact : board.contacts(faction, world.provider.getDimension(), world.getTotalWorldTime())) {
                if (contact.iff != ThreatBoard.Iff.HOSTILE || contact.confidence < .6 || contact.position.squareDistanceTo(new Vec3d(objective)) > 256 * 256) continue;
                Entity entity = world.getEntityFromUuid(contact.target); SimulationData.Asset asset = entity == null ? null : runtime.activeAsset(entity);
                if (asset != null && com.rdp.militarycore.integration.WarTechProvider.mobileDefenseReadiness(entity, asset.owner, 0, false).coverage > 0) sams++;
            }
        }
        long now = world.getTotalWorldTime(); Set<UUID> counted = new HashSet<>();
        for (NBTTagCompound mission : StrikeLedgerSavedData.get(world).records()) {
            if (!faction.equals(mission.getString("Faction")) || mission.getInteger("Dimension") != world.provider.getDimension()) continue;
            String phase = mission.getString("Phase");
            if (now >= mission.getLong("ChangedAt") && now - mission.getLong("ChangedAt") <= 24000) {
                if ("RECOVERED".equals(phase)) recovered++;
                if ("DESTROYED".equals(phase)) lost++;
            }
            if ("CAP".equals(mission.getString("Profile")) && !StrikeLedgerSavedData.terminal(StrikeLedgerSavedData.Phase.valueOf(phase))
                    && counted.add(mission.getUniqueId("Aircraft")) && net.minecraftforge.fml.common.Loader.isModLoaded("mcheli")) {
                Entity aircraft = world.getEntityFromUuid(mission.getUniqueId("Aircraft"));
                if (aircraft != null && aircraft.getDistanceSqToCenter(objective) <= 256 * 256
                        && com.rdp.militarycore.integration.McHeliInterceptorCombat.readyForDominance(aircraft)) interceptors++;
            }
        }
        return AirDominance.assess(coverageKnown, radars, interceptors, sams, recovered, lost);
    }
    public void sensorAnchor(WorldServer world, SimulationData.Site site, UUID sensor, BlockPos position) {
        if (!ready(world) || site == null || site.bounds.dimension != world.provider.getDimension() || !site.bounds.contains(position)
                || !world.isBlockLoaded(position) || world.getTileEntity(position) == null || anchors.size() >= 4096 && !anchors.containsKey(sensor)) return;
        anchors.put(sensor, new SensorAnchor(site.id, position, world.provider.getDimension(), world.getTotalWorldTime()));
    }
    public int mobileRadarCoverage(Entity radar, int configured) {
        if (!(radar.world instanceof WorldServer) || !ready((WorldServer)radar.world)) return 0;
        SimulationData.Asset asset = runtime.activeAsset(radar);
        if (asset == null || !runtime.data().canUseSite(asset.siteId) || !runtime.data().serviceAvailable(asset.siteId)) return 0;
        return MobileRadarState.coverage(radar.getEntityData().getCompoundTag(MobileRadarState.TAG), radar.dimension,
                radar.world.getTotalWorldTime(), configured, policy.convoySpinupTicks, policy.movingRadarPercent, policy.fusionTicks * 2);
    }
    public void threatPosture(WorldServer world, SimulationData.Site site, ThreatBoard.Kind kind) {
        if (!ready(world) || site == null) return;
        PostureRegistry registry = PostureRegistry.get(world);
        PostureRegistry.Defense posture = registry.defense(site.id, site.defenseArmed);
        if (kind == ThreatBoard.Kind.MUNITION) registry.order(site.id, PostureRegistry.Defense.BLACK);
        else if (posture == PostureRegistry.Defense.GREEN) registry.order(site.id, PostureRegistry.Defense.YELLOW);
    }
    public void reload() throws IOException {
        WarfareConfig candidate = WarfareConfig.read(policyPath);
        if (candidate.contactLifetime != policy.contactLifetime) board = new ThreatBoard(4096, candidate.contactLifetime);
        policy = candidate;
        admission = null;
    }
    public boolean weaponsFree(WorldServer world, SimulationData.Site site) {
        try { return PostureRegistry.get(world).defense(site.id, site.defenseArmed).ordinal() >= PostureRegistry.Defense.RED.ordinal(); }
        catch (com.rdp.militarycore.persistence.ValidatedSavedData.Unavailable unreadable) { return false; }
    }
    public void nativeContact(WorldServer world, SimulationData.Site site, Entity observer, Entity target, ThreatBoard.Sensor sensor) {
        nativeContact(world, site, observer, target, sensor, ThreatBoard.Iff.HOSTILE);
    }
    public void nativeContact(WorldServer world, SimulationData.Site site, Entity observer, Entity target, ThreatBoard.Sensor sensor, ThreatBoard.Iff iff) {
        if (!ready(world) || site == null || observer == null || target == null || target.world != world
                || observer.world != world || !target.isEntityAlive() || !observer.isEntityAlive()) return;
        if (sensor == ThreatBoard.Sensor.VISUAL && (!(observer instanceof EntityLivingBase)
                || !((EntityLivingBase) observer).canEntityBeSeen(target))) return;
        observe(world, site.owner, observer, target, sensor, iff, .85);
    }
    private boolean ready(WorldServer world) {
        if (!runtime.belongsToServer(world) || !runtime.isLoaded() || runtime.data().getReadError() != null
                || runtime.data().requiresMigration() || !world.getMinecraftServer().isCallingFromMinecraftThread()) return false;
        try { PostureRegistry.get(world); PersonnelSavedData.get(world); StrikeLedgerSavedData.get(world); TrackingSavedData.get(world); return true; }
        catch (com.rdp.militarycore.persistence.ValidatedSavedData.Unavailable unreadable) { return false; }
    }
    @SubscribeEvent public void tick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.world instanceof WorldServer)) return;
        WorldServer world = (WorldServer) event.world;
        if (!ready(world)) return;
        try { tickWorld(world); }
        catch (com.rdp.militarycore.persistence.ValidatedSavedData.Unavailable unreadable) { /* Owner reports once; hold affected policy. */ }
    }
    private void tickWorld(WorldServer world) {
        runtime.data().configureEventLimits(policy.factionLimit, policy.dimensionLimit);
        long now = world.getTotalWorldTime();
        tracking.sensors(world);
        if (now % policy.fusionTicks != 0) return;
        observeDefenseFlights(world);
        launchWarnings.tick(world);
        Iterator<LivingDeathEvent> deaths = pendingPersonnelDeaths.values().iterator();
        while (deaths.hasNext()) {
            LivingDeathEvent death = deaths.next(); if (death.getEntityLiving().world != world) continue;
            if (!death.isCanceled() && death.getEntityLiving().getHealth() <= 0 && !death.getEntityLiving().isEntityAlive()) {
                PersonnelSavedData.get(world).observe(death.getEntityLiving().getUniqueID(), now, true, true);
            }
            deaths.remove();
        }
        List<SimulationData.Asset> assets = new ArrayList<>(runtime.data().getAssets());
        int dimension = world.provider.getDimension(), start = cursors.getOrDefault(dimension, 0);
        // Read cheap native readiness separately from contact scans. Infantry sensor rotation must
        // not starve an operational radar's movement history. The persisted asset table is bounded.
        if (net.minecraftforge.fml.common.Loader.isModLoaded("wartecmod")) for (SimulationData.Asset asset : assets) {
            if (asset.dimension != dimension || asset.status != SimulationData.AssetState.ACTIVE || !asset.registryId.startsWith("wartecmod:")) continue;
            Entity radar = world.getEntityFromUuid(asset.id);
            if (radar != null && runtime.activeAsset(radar) != null)
                com.rdp.militarycore.integration.WarTechProvider.observeMobileRadar(radar, asset.owner, now, policy.fusionTicks * 2);
        }
        int inspected = 0, processed = 0;
        while (inspected < assets.size() && processed < policy.sensorBudget) {
            SimulationData.Asset asset = assets.get((start + inspected++) % assets.size());
            if (asset.dimension != dimension || asset.status != SimulationData.AssetState.ACTIVE) continue;
            Entity observer = world.getEntityFromUuid(asset.id);
            SimulationData.Site site = runtime.data().getSite(asset.siteId);
            if (observer == null || !observer.isEntityAlive() || runtime.activeAsset(observer) == null
                    || site == null || !runtime.data().canUseSite(site.id) || !runtime.data().serviceAvailable(site.id)) continue;
            processed++;
            reconcileDefenseFlights(world, observer);
            updateMask(world, observer, now);
            FactionActorRecord actor = runtime.data().getActor(asset.id);
            if (actor != null && actor.loss == null && ("customnpcs:customnpc".equals(asset.registryId)
                    ? runtime.isVerifiedCustomNpc(observer) : observer instanceof EntityLivingBase)) {
                PersonnelSavedData personnel = PersonnelSavedData.get(world);
                if (personnel.find(asset.id) == null) personnel.enroll(asset.id, asset.owner, site.id, asset.role,
                        observer.getName().substring(0, Math.min(128, observer.getName().length())), now);
                personnel.observe(asset.id, now, true, false);
            }
            List<Entity> nearby = world.getEntitiesWithinAABB(Entity.class, observer.getEntityBoundingBox().grow(policy.sensorRange),
                    target -> target != observer && target.isEntityAlive() && target.isAddedToWorld());
            EntityLivingBase eyes = observer instanceof EntityLivingBase ? (EntityLivingBase)observer
                    : net.minecraftforge.fml.common.Loader.isModLoaded("mcheli") ? com.rdp.militarycore.integration.McHeliGround.sensorEyes(observer) : null;
            int count = 0;
            for (Entity target : nearby) {
                if (++count > 128) break;
                SimulationData.Asset targetAsset = runtime.activeAsset(target);
                com.rdp.militarycore.integration.TrackedProjectile projectile = com.rdp.militarycore.integration.TrackedProjectile.read(target);
                ThreatBoard.Iff iff = projectile == null ? ThreatBoard.Iff.HOSTILE : projectile.iff(asset.owner);
                if (projectile == null ? targetAsset == null || !core.areHostile(asset.owner, targetAsset.owner)
                        || "rdp:civilian_settlements".equals(targetAsset.owner) : iff == ThreatBoard.Iff.FRIENDLY) continue;
                ThreatBoard.Kind kind = classify(target);
                boolean underground = world.isBlockLoaded(target.getPosition().up())
                        && world.getBlockState(target.getPosition().up()).isFullBlock();
                if (underground) kind = ThreatBoard.Kind.UNDERGROUND;
                double distance = observer.getDistanceSq(target);
                if (!underground && eyes != null && eyes.canEntityBeSeen(target) && facing(eyes, target)) {
                    observe(world, asset.owner, observer, target, ThreatBoard.Sensor.VISUAL, iff, .7);
                }
                boolean engine = kind == ThreatBoard.Kind.ARMOR || kind == ThreatBoard.Kind.LOGISTICS
                        || kind == ThreatBoard.Kind.ROTARY || kind == ThreatBoard.Kind.UAV;
                if (!underground && engine && distance <= 32 * 32 && moving(target)) {
                    observe(world, asset.owner, observer, target, ThreatBoard.Sensor.ACOUSTIC, ThreatBoard.Iff.HOSTILE, .55);
                }
                if (!underground && target.onGround && engine && moving(target) && distance <= 48 * 48
                        && PostureRegistry.get(world).defense(site.id, site.defenseArmed) == PostureRegistry.Defense.BLACK) {
                    observe(world, asset.owner, observer, target, ThreatBoard.Sensor.SEISMIC, ThreatBoard.Iff.HOSTILE, underground ? .8 : .6, kind);
                }
            }
        }
        cursors.put(dimension, assets.isEmpty() ? 0 : (start + inspected) % assets.size());
        board.expire(now);
        tracking.tick(world);
        anchors.values().removeIf(anchor -> anchor.dimension == dimension && (now < anchor.tick || now - anchor.tick >= policy.contactLifetime));
        if (now % 100 == 0) { validateOneTrench(world); reportToSquads(world, now); deliver(world, now); }
    }
    private void observe(WorldServer world, String owner, Entity observer, Entity target, ThreatBoard.Sensor sensor,
                         ThreatBoard.Iff iff, double strength) {
        observe(world, owner, observer, target, sensor, iff, strength, classify(target));
    }
    private void observe(WorldServer world, String owner, Entity observer, Entity target, ThreatBoard.Sensor sensor,
                         ThreatBoard.Iff iff, double strength, ThreatBoard.Kind kind) {
        if (kind == ThreatBoard.Kind.UNDERGROUND && sensor != ThreatBoard.Sensor.SEISMIC) return;
        boolean masked = masked(world, target);
        double signature = ThreatBoard.signature(sensor, masked, moving(target), false);
        board.observe(new ThreatBoard.Observation(target.getUniqueID(), observer.getUniqueID(), owner,
                world.provider.getDimension(), kind, sensor, iff, target.getPositionVector(),
                new Vec3d(target.motionX, target.motionY, target.motionZ), world.getTotalWorldTime(), strength * signature), world.getTotalWorldTime());
        SimulationData.Asset observingAsset = runtime.activeAsset(observer);
        if (iff == ThreatBoard.Iff.HOSTILE && observingAsset != null && strength * signature >= .5) threatPosture(world, runtime.data().getSite(observingAsset.siteId), kind);
        if (iff == ThreatBoard.Iff.HOSTILE && (sensor == ThreatBoard.Sensor.VISUAL || sensor == ThreatBoard.Sensor.SEISMIC && kind == ThreatBoard.Kind.UNDERGROUND) && strength * signature >= .5
                && (kind == ThreatBoard.Kind.ROTARY || kind == ThreatBoard.Kind.UNDERGROUND || kind == ThreatBoard.Kind.LOGISTICS || kind == ThreatBoard.Kind.INFANTRY || kind == ThreatBoard.Kind.ARMOR)) {
            FactionWarPolicy.Force force = kind == ThreatBoard.Kind.ROTARY ? FactionWarPolicy.Force.HELICOPTER
                    : kind == ThreatBoard.Kind.UNDERGROUND ? FactionWarPolicy.Force.TUNNEL
                    : kind == ThreatBoard.Kind.LOGISTICS ? FactionWarPolicy.Force.CONVOY : kind == ThreatBoard.Kind.ARMOR ? FactionWarPolicy.Force.ARMOR : FactionWarPolicy.Force.INFANTRY;
            UUID evidence = UUID.nameUUIDFromBytes(("observed/" + owner + "/" + target.getUniqueID() + "/" + force)
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8));
            try { com.rdp.militarycore.world.EscalationTracker.get(world).recordObservedForce(owner, evidence, force, world.getTotalWorldTime()); }
            catch (com.rdp.militarycore.persistence.ValidatedSavedData.Unavailable unreadable) { /* No escalation credit from unreadable history. */ }
        }
    }
    @SubscribeEvent public void joined(net.minecraftforge.event.entity.EntityJoinWorldEvent event) {
        if (!(event.getWorld() instanceof WorldServer) || !ready((WorldServer)event.getWorld())) return;
        if (event.getEntity() instanceof ProjectileSpawnState
                && com.rdp.militarycore.integration.TrackedProjectile.weapon(event.getEntity().getClass()) != null)
            ((ProjectileSpawnState)event.getEntity()).rdpRecordProjectileSpawn(event.getWorld().getTotalWorldTime());
        trackDefenseFlight(event.getEntity());
        launchWarnings.launched(event.getEntity());
    }
    public void trackDefenseFlight(Entity missile) {
        if (!(missile.world instanceof WorldServer) || !ready((WorldServer)missile.world)) return;
        WorldServer world = (WorldServer)missile.world;
        NBTTagCompound flight = missile.getEntityData().getCompoundTag("RdpWarTechDefense");
        if (!flight.hasUniqueId("Launcher") || !flight.hasUniqueId("Target") || defenseFlights.size() >= 4096) return;
        Entity launcher = world.getEntityFromUuid(flight.getUniqueId("Launcher"));
        if (launcher == null || runtime.activeAsset(launcher) == null) return;
        NBTTagCompound node = launcher.getEntityData().getCompoundTag(AirDefenseNode.TAG);
        try { AirDefenseNode.launched(node, missile.getUniqueID(), flight.getUniqueId("Target"), world.getTotalWorldTime()); }
        catch (IllegalArgumentException | IllegalStateException corrupt) { return; }
        launcher.getEntityData().setTag(AirDefenseNode.TAG, node); defenseFlights.put(missile.getUniqueID(), missile);
    }
    private void observeDefenseFlights(WorldServer world) {
        int count = 0; Iterator<Entity> iterator = defenseFlights.values().iterator();
        while (iterator.hasNext() && count++ < 128) {
            Entity missile = iterator.next(); if (missile.world != world || !missile.isDead) continue;
            NBTTagCompound flight = missile.getEntityData().getCompoundTag("RdpWarTechDefense");
            Entity launcher = world.getEntityFromUuid(flight.getUniqueId("Launcher"));
            if (launcher == null) continue;
            NBTTagCompound node = launcher.getEntityData().getCompoundTag(AirDefenseNode.TAG);
            AirDefenseNode.assessed(node, missile.getUniqueID(), missile.getEntityData().getBoolean("RdpConfirmedIntercept"), world.getTotalWorldTime());
            launcher.getEntityData().setTag(AirDefenseNode.TAG, node); iterator.remove();
        }
    }
    private void reconcileDefenseFlights(WorldServer world, Entity launcher) {
        NBTTagCompound node = launcher.getEntityData().getCompoundTag(AirDefenseNode.TAG);
        net.minecraft.nbt.NBTTagList rows = node.getTagList("Flights", 10);
        for (int i = 0; i < Math.min(512, rows.tagCount()); i++) {
            NBTTagCompound row = rows.getCompoundTagAt(i);
            if (!"IN_FLIGHT".equals(row.getString("State")) || defenseFlights.containsKey(row.getUniqueId("Missile"))) continue;
            Entity missile = world.getEntityFromUuid(row.getUniqueId("Missile"));
            if (missile != null) trackDefenseFlight(missile);
        }
    }
    private static boolean moving(Entity entity) { return entity.motionX * entity.motionX + entity.motionZ * entity.motionZ > .0025; }
    private static boolean facing(Entity observer, Entity target) {
        Vec3d direction = target.getPositionVector().subtract(observer.getPositionVector()).normalize();
        return observer.getLookVec().dotProduct(direction) >= .5;
    }
    private void updateMask(WorldServer world, Entity entity, long now) {
        NBTTagCompound data = entity.getEntityData();
        BlockPos position = entity.getPosition();
        boolean changed = !data.hasKey("RdpMaskPosition", 4) || data.getLong("RdpMaskPosition") != position.toLong();
        if (moving(entity) || changed || data.getLong("RdpFiredAt") > data.getLong("RdpStationarySince")) {
            data.setLong("RdpStationarySince", now); data.setLong("RdpMaskPosition", position.toLong());
        }
        data.setBoolean("RdpMasked", !moving(entity) && now - data.getLong("RdpStationarySince") >= policy.maskTicks
                && PostureRegistry.get(world).cover(position) != null);
    }
    public boolean masked(WorldServer world, Entity entity) {
        return entity.getEntityData().getBoolean("RdpMasked") && !moving(entity)
                && PostureRegistry.get(world).cover(entity.getPosition()) != null;
    }
    private void validateOneTrench(WorldServer world) {
        List<NBTTagCompound> rows = PostureRegistry.get(world).records(); if (rows.isEmpty()) return;
        int dimension = world.provider.getDimension(), cursor = validationCursors.getOrDefault(dimension, 0) % rows.size();
        NBTTagCompound row = rows.get(cursor); validationCursors.put(dimension, cursor + 1);
        BlockPos min = BlockPos.fromLong(row.getLong("Min")), max = BlockPos.fromLong(row.getLong("Max"));
        if (!world.isAreaLoaded(min.add(-1, -1, -1), max.add(1, 1, 1))) return;
        if ("COMMITTED".equals(row.getString("State")) && !TerrainTrenches.intact(world, row)) {
            row.setString("State", "DAMAGED"); PostureRegistry.get(world).record(row);
        }
    }
    private void deliver(WorldServer world, long now) {
        for (EntityPlayerMP player : world.getMinecraftServer().getPlayerList().getPlayers()) {
            if (player.world != world || now - lastAlert.getOrDefault(player.getUniqueID(), -200L) < 200) continue;
            String faction = FactionPlayerCapability.get(player).getFactionId(); if (faction == null) continue;
            for (ThreatBoard.Contact contact : board.contacts(faction, world.provider.getDimension(), now)) {
                if (contact.iff != ThreatBoard.Iff.HOSTILE || contact.confidence < .5 || !canReceive(world, contact, player, now)) continue;
                double bearing = Math.toDegrees(Math.atan2(contact.position.x - player.posX, -(contact.position.z - player.posZ)));
                AlertPacket.send(player, contact.kind, (int)((bearing + 360) % 360), (int)(contact.confidence * 100));
                lastAlert.put(player.getUniqueID(), now); break;
            }
        }
        lastAlert.keySet().removeIf(id -> world.getMinecraftServer().getPlayerList().getPlayerByUUID(id) == null);
    }
    private void reportToSquads(WorldServer world, long now) {
        int budget = 16;
        for (com.rdp.militarycore.ai.squad.SquadRecord squad : runtime.data().getSquads()) {
            SimulationData.Site site = runtime.data().getSite(squad.site);
            if (site == null || site.bounds.dimension != world.provider.getDimension() || !runtime.data().canUseSite(site.id)
                    || squad.order == com.rdp.militarycore.ai.squad.SquadRecord.Order.STAND_DOWN) continue;
            for (UUID member : squad.members) {
                Entity recipient = world.getEntityFromUuid(member);
                if (!(recipient instanceof EntityLiving) || runtime.activeAsset(recipient) == null) continue;
                for (ThreatBoard.Contact contact : board.contacts(squad.faction, world.provider.getDimension(), now)) {
                    if (contact.iff != ThreatBoard.Iff.HOSTILE || contact.confidence < .5 || !canReceive(world, contact, recipient, now)) continue;
                    runtime.receiveActorReport(member, contact.target, new BlockPos(contact.position), contact.tick + policy.contactLifetime);
                    if (--budget == 0) return;
                    break;
                }
            }
        }
    }
    private boolean canReceive(WorldServer world, ThreatBoard.Contact contact, Entity recipient, long now) {
        for (UUID observerId : contact.observers) {
            Entity observer = world.getEntityFromUuid(observerId);
            SimulationData.Asset source = observer == null ? null : runtime.activeAsset(observer);
            if (source != null && observer.isEntityAlive() && contact.faction.equals(source.owner)
                    && runtime.data().canUseSite(source.siteId) && runtime.data().serviceAvailable(source.siteId)) {
                if (recipient.getDistanceSq(observer) <= 32 * 32) return true;
                if (runtime.registeredSites().canRelayContact(world, contact.faction, observer.getPosition(), recipient.getPosition())) return true;
            }
            SensorAnchor anchor = anchors.get(observerId);
            SimulationData.Site site = anchor == null ? null : runtime.data().getSite(anchor.site);
            if (anchor != null && anchor.dimension == world.provider.getDimension() && now >= anchor.tick && now - anchor.tick < policy.contactLifetime
                    && site != null && contact.faction.equals(site.owner) && runtime.data().canUseSite(site.id) && runtime.data().serviceAvailable(site.id)
                    && world.isBlockLoaded(anchor.position) && world.getTileEntity(anchor.position) != null
                    && (recipient.getDistanceSqToCenter(anchor.position) <= 32 * 32
                    || runtime.registeredSites().canRelayContact(world, contact.faction, anchor.position, recipient.getPosition()))) return true;
        }
        return false;
    }
    @SubscribeEvent(priority = EventPriority.LOWEST) public void attacked(LivingAttackEvent event) {
        if (event.isCanceled() || !(event.getEntityLiving().world instanceof WorldServer)) return;
        WorldServer world = (WorldServer) event.getEntityLiving().world; if (!ready(world)) return;
        Entity source = event.getSource().getTrueSource();
        if (source != null) { source.getEntityData().setLong("RdpFiredAt", world.getTotalWorldTime()); source.getEntityData().setBoolean("RdpMasked", false); }
        SimulationData.Asset victim = runtime.activeAsset(event.getEntityLiving());
        if (victim != null && source != null && runtime.activeAsset(source) != null) {
            SimulationData.Asset attacker = runtime.activeAsset(source);
            if (core.areHostile(victim.owner, attacker.owner)) {
                SimulationData.Site site = runtime.data().getSite(victim.siteId);
                if (site != null && site.bounds.contains(event.getEntityLiving().getPosition())) PostureRegistry.get(world).order(site.id, PostureRegistry.Defense.BLACK);
                UUID receipt = UUID.nameUUIDFromBytes(("asset-attacked/" + attacker.id + "/" + victim.id).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                try { com.rdp.militarycore.world.EscalationTracker.get(world).recordFactionAction(attacker.owner, receipt, FactionWarPolicy.Action.ASSET_ATTACKED, world.getTotalWorldTime()); }
                catch (com.rdp.militarycore.persistence.ValidatedSavedData.Unavailable unreadable) { /* Hold escalation only. */ }
            }
        }
    }
    @SubscribeEvent(priority = EventPriority.LOW) public void cover(LivingHurtEvent event) {
        if (!(event.getEntityLiving().world instanceof WorldServer) || event.getAmount() <= 0) return;
        WorldServer world = (WorldServer) event.getEntityLiving().world;
        if (!ready(world) || event.getSource().isUnblockable() || (!event.getSource().isProjectile() && !event.getSource().isExplosion())) return;
        NBTTagCompound trench = PostureRegistry.get(world).cover(event.getEntityLiving().getPosition());
        if (trench == null || !TerrainTrenches.intact(world, trench)) return;
        Entity source = event.getSource().getImmediateSource(); if (source == null || source.world != world) return;
        Vec3d from = source.getPositionVector(), to = event.getEntityLiving().getPositionVector().add(0, .5, 0);
        RayTraceResult obstruction = world.rayTraceBlocks(from, to, false, true, false);
        if (obstruction != null && obstruction.typeOfHit == RayTraceResult.Type.BLOCK) {
            event.setAmount(event.getAmount() * (event.getSource().isExplosion() ? .75F : .65F));
            event.getEntityLiving().getEntityData().setLong("RdpSuppressedUntil", world.getTotalWorldTime() + 60);
        }
    }
    @SubscribeEvent(priority = EventPriority.LOWEST) public void death(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntityLiving().world instanceof WorldServer)) return;
        WorldServer world = (WorldServer) event.getEntityLiving().world; if (!ready(world)) return;
        PersonnelSavedData data = PersonnelSavedData.get(world);
        if (data.find(event.getEntityLiving().getUniqueID()) != null && pendingPersonnelDeaths.size() < 4096) pendingPersonnelDeaths.put(event.getEntityLiving().getUniqueID(), event);
    }
    @SubscribeEvent public void unload(WorldEvent.Unload event) {
        if (event.getWorld() instanceof WorldServer) { int dim = event.getWorld().provider.getDimension(); board.unload(dim); cursors.remove(dim); validationCursors.remove(dim);
            pendingPersonnelDeaths.values().removeIf(death -> death.getEntityLiving().world == event.getWorld());
            anchors.values().removeIf(anchor -> anchor.dimension == dim);
            dominanceCache.values().removeIf(row -> row.dimension == dim);
            defenseFlights.values().removeIf(entity -> entity.world == event.getWorld()); }
        if (event.getWorld() instanceof WorldServer) launchWarnings.unload((WorldServer)event.getWorld());
        if (event.getWorld() instanceof WorldServer) tracking.unload(event.getWorld().provider.getDimension());
    }
    public static ThreatBoard.Kind classify(Entity target) {
        if (target.getEntityData().hasKey(ConvoyActor.MEMBER_TAG, 10)) return ThreatBoard.Kind.LOGISTICS;
        ProjectileTrack.Weapon weapon = com.rdp.militarycore.integration.TrackedProjectile.weapon(target.getClass());
        if (weapon != null) return weapon == ProjectileTrack.Weapon.ATTACK_DRONE ? ThreatBoard.Kind.UAV : ThreatBoard.Kind.MUNITION;
        String type = target.getClass().getName();
        if (type.contains("Missile") || type.contains("Bullet") || type.contains("Projectile")) return ThreatBoard.Kind.MUNITION;
        if (type.endsWith("AttackHelicopter") || type.endsWith("MCH_EntityHeli")) return ThreatBoard.Kind.ROTARY;
        if (type.contains("Uav") || type.contains("UAV")) return ThreatBoard.Kind.UAV;
        if (type.endsWith("MCH_EntityPlane") || type.endsWith("EntityWarTechAircraft")) return ThreatBoard.Kind.FIXED_WING;
        if (type.endsWith("MCH_EntityTank") || type.endsWith("EntityModernVehicle")) return ThreatBoard.Kind.ARMOR;
        return target instanceof EntityLivingBase ? ThreatBoard.Kind.INFANTRY : ThreatBoard.Kind.LOGISTICS;
    }
}
