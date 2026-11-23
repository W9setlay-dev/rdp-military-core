package com.rdp.militarycore.simulation;

import com.rdp.militarycore.ai.actor.ActorLoss;
import com.rdp.militarycore.ai.actor.FactionActorRecord;
import com.rdp.militarycore.ai.actor.SpawnProvenance;
import com.rdp.militarycore.ai.actor.RoutineSchedule;
import com.rdp.militarycore.ai.squad.SquadRecord;
import com.rdp.militarycore.ai.learning.FactionExperienceLedger;
import com.rdp.militarycore.faction.FactionIds;
import com.rdp.militarycore.faction.MissionEligibility;
import com.rdp.militarycore.faction.MissionEligibility.Conflict;
import com.rdp.militarycore.faction.MissionEligibility.Decision;
import com.rdp.militarycore.faction.MissionEligibility.Parties;
import com.rdp.militarycore.config.ConfigSnapshot;
import com.rdp.militarycore.config.V3Profile;
import com.rdp.militarycore.faction.FactionRelation;
import com.rdp.militarycore.claims.SiteAction;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * Save-scoped ownership and transaction records. Access is confined to the owning server
 * thread. Multi-record changes publish only after the durable snapshot is replaced.
 */
public final class SimulationData {
    private static final Logger LOGGER = LogManager.getLogger("rdp_military_simulation");
    private static final int VERSION = 4;
    private static final int MAX_RECORDS = 16_384;
    private static final int MAX_LEARNING_SITES = 512;

    public enum AssetState { RESERVED, ACTIVE, UNLOADED, RETIRED, PREPARED, SUBMITTED, RECONCILE_NEEDED }
    public enum Registration { CREATED, REPLAYED, CONFLICT }
    public enum Completion { APPLIED, REPLAYED, INSUFFICIENT_STOCK }
    public enum SiteCondition { PLACED, DAMAGED, CONTESTED, EVACUATED, ABANDONED, CAPTURED, RESTORED, DESTROYED }
    public enum ZoneKind { PERIMETER, PUBLIC, STAFF, COMMAND, POWER, WAREHOUSE, HANGAR, HAZARD }
    public enum FactionStatus { ACTIVE, DEGRADED, FRAGMENTED, REMNANT, EXTINCT }

    public boolean canUseSite(UUID siteId) {
        Site site = state.sites.get(siteId);
        return site != null && canOperate(site);
    }

    public boolean serviceAvailable(UUID siteId) {
        Site site = state.sites.get(siteId);
        CheckpointRecord checkpoint = getCheckpoint(siteId);
        return site != null && canOperate(site) && site.condition != SiteCondition.DAMAGED
                && (checkpoint == null || checkpoint.commissioned
                && site.owner.equals(requireSquad(checkpoint.challenger).faction));
    }

    private final DurableSimulationFile file;
    private final java.util.function.Supplier<ConfigSnapshot> configuration;
    private final Thread owner = Thread.currentThread();
    private State state = new State();
    private String readError;
    private boolean migrationRequired;
    private boolean preparing;
    private State prepared;
    private boolean writePending;

    SimulationData(DurableSimulationFile file) {
        this(file, () -> null);
    }

    SimulationData(DurableSimulationFile file, java.util.function.Supplier<ConfigSnapshot> configuration) {
        this.file = file;
        this.configuration = configuration;
        try {
            int version = VERSION;
            NBTTagCompound saved = file.read();
            if (saved == null) {
                version = 3;
                saved = file.readPrevious();
            }
            if (saved == null) {
                version = 2;
                saved = file.readLegacy();
            }
            if (saved != null) {
                state = State.read(saved, version);
                migrationRequired = version < VERSION;
            }
        } catch (IOException | RuntimeException error) {
            readError = "Military simulation data could not be read from " + file;
            LOGGER.error(readError, error);
        }
    }

    public String getReadError() {
        return readError;
    }

    public boolean requiresMigration() {
        return migrationRequired;
    }

    @FunctionalInterface
    public interface Mutation<T> {
        T apply() throws IOException;
    }

    /** Prepares one immutable snapshot on the server, then publishes it after the writer acknowledges it. */
    <T> CompletableFuture<T> submit(Mutation<T> mutation, Executor writer, Executor publisher) {
        return submit(mutation, writer, publisher, false);
    }

    private <T> CompletableFuture<T> submit(Mutation<T> mutation, Executor writer, Executor publisher,
                                            boolean allowMigration) {
        CompletableFuture<T> result = new CompletableFuture<>();
        if (writePending || preparing) {
            result.completeExceptionally(new IOException("Military snapshot write is pending; retry after acknowledgment"));
            return result;
        }
        try {
            requireOwner();
            if (migrationRequired && !allowMigration) {
                throw new IOException("Apply the Military save migration before submitting transactions");
            }
            preparing = true;
            T value;
            try {
                value = mutation.apply();
            } finally {
                preparing = false;
            }
            State next = prepared;
            prepared = null;
            if (next == null) {
                result.complete(value);
            } else {
                writePending = true;
                CompletableFuture.runAsync(() -> {
                    try {
                        file.replace(next.write());
                    } catch (IOException error) {
                        throw new java.util.concurrent.CompletionException(error);
                    }
                }, writer).whenCompleteAsync((ignored, failure) -> {
                    writePending = false;
                    if (failure == null) {
                        state = next;
                        result.complete(value);
                    } else {
                        LOGGER.error("Military transaction failed before publishing {}", file, failure);
                        result.completeExceptionally(failure);
                    }
                }, publisher);
            }
        } catch (IOException | RuntimeException failure) {
            prepared = null;
            writePending = false;
            result.completeExceptionally(failure);
        }
        return result;
    }

    boolean isWritePending() {
        return writePending;
    }

    int reconcileAssets(Map<UUID, Integer> active, Map<UUID, Integer> absent, Map<UUID, Integer> retired)
            throws IOException {
        return reconcileAssets(active, absent, retired, java.util.Collections.emptyMap());
    }

    int reconcileAssets(Map<UUID, Integer> active, Map<UUID, Integer> absent, Map<UUID, Integer> retired,
                        Map<UUID, ActorLoss> nativeLosses) throws IOException {
        requireWritable();
        State next = new State(state);
        int changes = 0;
        for (Map.Entry<UUID, Integer> row : retired.entrySet()) {
            changes += reconcileAsset(next, row.getKey(), row.getValue(), AssetState.RETIRED,
                    nativeLosses.get(row.getKey()));
        }
        for (Map.Entry<UUID, Integer> row : active.entrySet()) {
            changes += reconcileAsset(next, row.getKey(), row.getValue(), AssetState.ACTIVE);
        }
        for (Map.Entry<UUID, Integer> row : absent.entrySet()) {
            if (!active.containsKey(row.getKey())) {
                changes += reconcileAsset(next, row.getKey(), row.getValue(), AssetState.UNLOADED);
            }
        }
        if (changes != 0) commit(next, false);
        return changes;
    }

    private static int reconcileAsset(State next, UUID id, int dimension, AssetState status) {
        return reconcileAsset(next, id, dimension, status, null);
    }

    private static int reconcileAsset(State next, UUID id, int dimension, AssetState status, ActorLoss loss) {
        Asset prior = next.assets.get(id);
        if (prior == null || prior.status == AssetState.RETIRED
                || (prior.deploymentRevision != null && prior.owner == null && status != AssetState.RETIRED)
                || (prior.status == status && prior.dimension == dimension)
                || (status == AssetState.UNLOADED
                && (prior.status != AssetState.ACTIVE || prior.dimension != dimension))) return 0;
        next.assets.put(id, new Asset(id, prior.siteId, dimension, status, prior.registryId,
                prior.owner, prior.role, prior.operator, prior.deploymentRevision));

        FactionActorRecord actor = next.actors.get(id);
        if (actor != null) {
            next.actors.put(id, actor.observe(status, dimension, loss));
            if (status == AssetState.RETIRED) {
                UUID squadId = next.actorSquads.remove(id);
                if (squadId != null) {
                    SquadRecord squad = next.squads.get(squadId);
                    next.squads.put(squadId, squad.withMember(id, false));
                }
            }
        }
        return 1;
    }

    public String civilizationPhase(String phenomenon) {
        return state.civilizationPhases.getOrDefault(phenomenon, "UNDETERMINED");
    }

    /** Receives a monotonic, replayable view from the Core campaign. */
    public void recordCivilizationPhases(String harvest, long harvestTick, String flood, long floodRevision)
            throws IOException {
        requireWritable();
        if (harvestTick < 0 || floodRevision < 0 || !validPhase("harvest", harvest) || !validPhase("flood", flood)) {
            throw new IllegalArgumentException("Invalid civilization phase record");
        }
        if (harvestTick < state.harvestTick || floodRevision < state.floodRevision) {
            throw new IllegalArgumentException("Core phase view is behind Military's recorded state");
        }
        if (harvest.equals(civilizationPhase("harvest")) && flood.equals(civilizationPhase("flood"))
                && harvestTick == state.harvestTick && floodRevision == state.floodRevision) {
            return;
        }
        State next = new State(state);
        next.civilizationPhases.put("harvest", harvest);
        next.civilizationPhases.put("flood", flood);
        next.harvestTick = harvestTick;
        next.floodRevision = floodRevision;
        commit(next, false);
        LOGGER.info("Recorded Core civilization phases Harvest {} at {} and Flood {} revision {}",
                harvest, harvestTick, flood, floodRevision);
    }

    /** Records the current Core contract without inventing a Harvest phase it does not expose. */
    public void recordFloodPhase(String flood, long floodRevision) throws IOException {
        requireWritable();
        if (floodRevision < 0 || !validPhase("flood", flood)) {
            throw new IllegalArgumentException("Invalid Core Flood phase record");
        }
        if (floodRevision < state.floodRevision) {
            throw new IllegalArgumentException("Core Flood phase view is behind Military's recorded state");
        }
        if ("UNAVAILABLE".equals(civilizationPhase("harvest")) && flood.equals(civilizationPhase("flood"))
                && floodRevision == state.floodRevision) {
            return;
        }
        State next = new State(state);
        next.civilizationPhases.put("harvest", "UNAVAILABLE");
        next.civilizationPhases.put("flood", flood);
        next.floodRevision = floodRevision;
        commit(next, false);
        LOGGER.info("Recorded Core Flood phase {} revision {}; Harvest phase is unavailable", flood, floodRevision);
    }

    private static boolean validPhase(String phenomenon, String phase) {
        return "harvest".equals(phenomenon)
                ? phase.matches("UNAVAILABLE|DORMANT|INITIAL_OCCLUSION|DISSONANCE|HARVEST_WINDOW|AFTERMATH")
                : "flood".equals(phenomenon)
                && phase.matches("DORMANT|OMEN|CONVERGENCE|INUNDATION|TRANSCENDENCE|AFTERMATH");
    }

    /** Leaves the original snapshot in place for rollback. */
    public boolean applyMigration() throws IOException {
        requireOwner();
        if (!migrationRequired) {
            return false;
        }
        commit(new State(state), false);
        migrationRequired = false;
        return true;
    }

    CompletableFuture<Boolean> submitMigration(Executor writer, Executor publisher) {
        if (!migrationRequired) return CompletableFuture.completedFuture(false);
        return submit(() -> {
            commit(new State(state), false);
            return true;
        }, writer, publisher, true).thenApply(applied -> {
            migrationRequired = false;
            return applied;
        });
    }

    public List<Site> getSites() {
        return Collections.unmodifiableList(new ArrayList<>(state.sites.values()));
    }

    public Site getSite(UUID siteId) {
        return state.sites.get(siteId);
    }

    public Site findSite(int dimension, BlockPos position) {
        Map<Long, List<Site>> dimensionIndex = state.siteIndex.get(dimension);
        if (dimensionIndex == null) {
            return null;
        }
        for (Site site : dimensionIndex.getOrDefault(chunkKey(position.getX() >> 4,
                position.getZ() >> 4), Collections.emptyList())) {
            if (site.bounds.contains(position)) {
                return site;
            }
        }
        return null;
    }

    public Registration registerSite(Site site) throws IOException {
        requireWritable();
        Site prior = state.sites.get(site.id);
        if (prior != null) {
            return prior.sameFootprint(site) ? Registration.REPLAYED : Registration.CONFLICT;
        }
        if (state.overlaps(site.bounds)) {
            return Registration.CONFLICT;
        }
        State next = new State(state);
        next.sites.put(site.id, site);
        commit(next, true);
        return Registration.CREATED;
    }

    /** Binds the initial owner receipt and its default subzone in one transaction. */
    public Registration registerAuthoredSite(Site proposed, String template, ZoneKind kind, BlockPos marker)
            throws IOException {
        requireWritable();
        Site prior = state.sites.get(proposed.id);
        if (prior == null ? state.overlaps(proposed.bounds) : !prior.sameFootprint(proposed)) {
            return Registration.CONFLICT;
        }
        if (prior != null && !prior.authoredTemplate.isEmpty()) {
            return prior.authoredTemplate.equals(template) ? Registration.REPLAYED : Registration.CONFLICT;
        }
        Site site = (prior == null ? proposed : prior).withAuthoredTemplate(template);
        if (!site.bounds.contains(marker)) throw new IllegalArgumentException("Authored marker outside its site");
        State next = new State(state);
        next.sites.put(site.id, site);
        // Existing operator subzones take precedence when attaching receipts to an older save.
        List<Zone> zones = getZones(site.id);
        if (zones.size() < 16 && zones.stream().noneMatch(zone -> zone.bounds.contains(marker))) {
            next.addZone(site, new Zone(site.id, kind, new SiteBounds(site.bounds.dimension, marker, marker)));
        }
        commit(next, true);
        return prior == null ? Registration.CREATED : Registration.REPLAYED;
    }

    public Asset getAsset(UUID entityId) {
        return state.assets.get(entityId);
    }

    public List<Asset> getAssets() {
        return Collections.unmodifiableList(new ArrayList<>(state.assets.values()));
    }

    public boolean bindAsset(UUID entityId, UUID siteId, int dimension, String registryId,
                             String role, UUID operator) throws IOException {
        requireWritable();
        Site site = requireSite(siteId);
        if (site.bounds.dimension != dimension || !canOperate(site)) {
            throw new IllegalArgumentException("Binding requires an operating site in the entity's dimension");
        }
        Asset prior = state.assets.get(entityId);
        if (prior != null && (!prior.awaitingBinding() || !prior.siteId.equals(siteId)
                || prior.dimension != dimension)) {
            throw new IllegalArgumentException("Entity UUID already has a Military record");
        }
        State next = new State(state);
        next.assets.put(entityId, new Asset(entityId, siteId, dimension, AssetState.ACTIVE,
                registryId, site.owner, role, operator, prior == null ? null : prior.deploymentRevision));
        commit(next, false);
        return true;
    }

    public boolean bindVehicleAsset(UUID entityId, UUID siteId, int dimension, String registryId,
                                    String role, UUID operator, String providerClass, String providerSha256)
            throws IOException {
        requireWritable();
        Site site = requireSite(siteId);
        if (site.bounds.dimension != dimension || !canOperate(site)) {
            throw new IllegalArgumentException("Vehicle enrollment requires an operating site in the entity's dimension");
        }
        if (registryId == null || registryId.length() > 192
                || !registryId.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")
                || role == null || !role.matches("[a-z][a-z0-9_]{0,31}")
                || operator == null
                || providerClass == null || providerClass.length() > 192
                || providerSha256 == null || !providerSha256.matches("[0-9a-f]{64}")) {
            throw new IllegalArgumentException("Invalid vehicle registry, role, or provider provenance");
        }
        if (state.actors.containsKey(entityId)) {
            throw new IllegalArgumentException("An enrolled actor cannot also be enrolled as a vehicle");
        }
        Asset prior = state.assets.get(entityId);
        VehicleOrderRecord vehicle = state.vehicleOrders.get(entityId);
        if (prior != null && !prior.awaitingBinding()) {
            if (vehicle != null && prior.status == AssetState.ACTIVE && prior.siteId.equals(siteId)
                    && prior.dimension == dimension && prior.owner.equals(site.owner) && prior.role.equals(role)
                    && prior.registryId.equals(registryId) && vehicle.providerClass.equals(providerClass)
                    && vehicle.providerSha256.equals(providerSha256)) {
                return false;
            }
            throw new IllegalArgumentException("Entity UUID already has a conflicting Military record");
        }
        if (prior != null && (!prior.awaitingBinding() || prior.deploymentRevision == null
                || !prior.siteId.equals(siteId) || prior.dimension != dimension || vehicle != null)) {
            throw new IllegalArgumentException("Vehicle deployment receipt does not match the selected site");
        }
        State next = new State(state);
        next.assets.put(entityId, new Asset(entityId, siteId, dimension, AssetState.ACTIVE,
                registryId, site.owner, role, operator, prior == null ? null : prior.deploymentRevision));
        next.vehicleOrders.put(entityId, VehicleOrderRecord.enrolled(entityId, providerClass, providerSha256));
        commit(next, false);
        return true;
    }

    public VehicleOrderRecord getVehicleOrder(UUID entityId) {
        return state.vehicleOrders.get(entityId);
    }

    public FactionActorRecord getActor(UUID id) {
        return state.actors.get(id);
    }

    public SquadRecord getSquad(UUID id) {
        return state.squads.get(id);
    }

    public SquadRecord getActorSquad(UUID entity) {
        UUID squad = state.actorSquads.get(entity);
        return squad == null ? null : state.squads.get(squad);
    }

    public int actorCount() {
        return state.actors.size();
    }

    public int squadCount() {
        return state.squads.size();
    }

    public UUID enrollActor(UUID entity, UUID siteId, int dimension, String registryId,
                            String faction, String role, SpawnProvenance provenance) throws IOException {
        return enrollActor(entity, siteId, dimension, registryId, faction, role, provenance, null);
    }

    public UUID enrollActor(UUID entity, UUID siteId, int dimension, String registryId, String faction, String role,
                            SpawnProvenance provenance, RoutineSchedule schedule) throws IOException {
        requireWritable();
        String owner = FactionIds.requireValid(faction);
        Site site = requireSite(siteId);
        if (!site.owner.equals(owner) || site.bounds.dimension != dimension || !canOperate(site)) {
            throw new IllegalArgumentException("Enrollment requires an operating site owned by the requested faction");
        }
        Asset prior = state.assets.get(entity);
        if (prior != null && (prior.status == AssetState.RETIRED || prior.status == AssetState.PREPARED
                || !siteId.equals(prior.siteId)
                || (prior.owner != null && (!owner.equals(prior.owner) || !role.equals(prior.role)
                || !registryId.equals(prior.registryId))))) {
            throw new IllegalArgumentException("Existing entity ownership or lifecycle conflicts with enrollment");
        }
        FactionActorRecord existing = getActor(entity);
        if (existing != null) {
            SpawnProvenance original = existing.provenance;
            if (!original.providerClass.equals(provenance.providerClass)
                    || !original.providerSha256.equals(provenance.providerSha256)) {
                throw new IllegalArgumentException("Existing actor provider conflicts with enrollment");
            }
            return original.receipt;
        }
        validateRoutineBounds(site, schedule);
        State next = new State(state);
        UUID operator = prior != null && prior.operator != null ? prior.operator : provenance.operator;
        next.assets.put(entity, new Asset(entity, siteId, dimension, AssetState.ACTIVE, registryId, owner,
                role, operator, prior == null ? null : prior.deploymentRevision));
        next.actors.put(entity, new FactionActorRecord(entity, provenance, dimension).withSchedule(schedule));
        commit(next, false);
        return provenance.receipt;
    }

    public boolean setActorSchedule(UUID id, RoutineSchedule schedule) throws IOException {
        requireWritable();
        FactionActorRecord actor = getActor(id);
        Asset asset = getAsset(id);
        if (actor == null || asset.status == AssetState.RETIRED) {
            throw new IllegalArgumentException("Routine requires an enrolled living actor");
        }
        if (schedule != null) {
            Site home = requireSite(asset.siteId);
            if (!asset.owner.equals(home.owner) || !canOperate(home)) {
                throw new IllegalArgumentException("Routine anchors must be inside the actor's operating home site");
            }
            validateRoutineBounds(home, schedule);
        }
        State next = new State(state);
        next.actors.put(id, actor.withSchedule(schedule));
        commit(next, false);
        return true;
    }

    private static void validateRoutineBounds(Site site, RoutineSchedule schedule) {
        if (schedule != null && (!site.bounds.contains(schedule.duty) || !site.bounds.contains(schedule.rest))) {
            throw new IllegalArgumentException("Routine anchors must be inside the actor's operating home site");
        }
    }

    public boolean createSquad(UUID id, UUID siteId) throws IOException {
        requireWritable();
        Site site = requireSite(siteId);
        if (!canOperate(site)) throw new IllegalArgumentException("Squad requires an operating site");
        SquadRecord prior = getSquad(id);
        if (prior != null) {
            if (!prior.site.equals(siteId)) throw new IllegalArgumentException("Squad ID belongs to another site");
            return false;
        }
        State next = new State(state);
        next.squads.put(id, new SquadRecord(id, site.owner, siteId));
        commit(next, false);
        return true;
    }

    public boolean setSquadMember(UUID squadId, UUID entity, boolean join) throws IOException {
        requireWritable();
        SquadRecord squad = requireSquad(squadId);
        if (checkpointLeases(squadId)) throw new IllegalArgumentException("Checkpoint has reserved this squad");
        UUID prior = state.actorSquads.get(entity);
        Asset asset = getAsset(entity);
        if (join && (!squadCanOperate(squad) || getActor(entity) == null || asset.status == AssetState.RETIRED
                || !squad.faction.equals(asset.owner) || !squad.site.equals(asset.siteId)
                || (prior != null && !prior.equals(squadId)))) {
            throw new IllegalArgumentException("Actor must belong to the squad's site and faction and have no other squad");
        }
        SquadRecord updated = squad.withMember(entity, join);
        if (updated == squad) return false;
        State next = new State(state);
        next.squads.put(squadId, updated);
        if (join) next.actorSquads.put(entity, squadId);
        else next.actorSquads.remove(entity);
        commit(next, false);
        return true;
    }

    public boolean orderSquad(UUID squadId, SquadRecord.Order order) throws IOException {
        requireWritable();
        SquadRecord squad = requireSquad(squadId);
        if (order != SquadRecord.Order.STAND_DOWN && checkpointLeases(squadId)) {
            throw new IllegalArgumentException("Checkpoint has reserved this squad");
        }
        if (order != SquadRecord.Order.STAND_DOWN && !squadCanOperate(squad)) {
            throw new IllegalArgumentException("Squad site is unavailable or no longer under faction control");
        }
        SquadRecord updated = squad.withOrder(order);
        if (updated == squad) return false;
        State next = new State(state);
        next.squads.put(squadId, updated);
        commit(next, false);
        return true;
    }

    public boolean squadCanOperate(SquadRecord squad) {
        Site site = state.sites.get(squad.site);
        return site != null && site.owner.equals(squad.faction) && canOperate(site);
    }

    private SquadRecord requireSquad(UUID id) {
        SquadRecord squad = getSquad(id);
        if (squad == null) throw new IllegalArgumentException("Unknown squad " + id);
        return squad;
    }

    public boolean hasSiteGrant(UUID siteId, UUID playerId, SiteAction action) {
        return hasSiteGrant(siteId, playerId, action, null);
    }

    public boolean hasSiteGrant(UUID siteId, UUID playerId, SiteAction action, UUID zone) {
        Site site = state.sites.get(siteId);
        return site != null && state.siteGrants.containsKey(grantKey(site, playerId, action, zone));
    }

    public boolean setSiteGrant(UUID siteId, UUID playerId, SiteAction action, boolean allowed)
            throws IOException {
        return setSiteGrant(siteId, playerId, action, null, allowed);
    }

    public boolean setSiteGrant(UUID siteId, UUID playerId, SiteAction action, UUID zone, boolean allowed)
            throws IOException {
        requireWritable();
        Site site = requireSite(siteId);
        if (zone != null && !site.id.equals(getZone(zone).site)) {
            throw new IllegalArgumentException("Zone belongs to another site");
        }
        String key = grantKey(site, playerId, action, zone);
        if (state.siteGrants.containsKey(key) == allowed) {
            return false;
        }
        State next = new State(state);
        if (allowed) {
            next.siteGrants.put(key, new SiteGrant(siteId, playerId, site.owner, action, zone));
            String reason = action.name().toLowerCase(java.util.Locale.ROOT);
            next.accessEvidence.replaceAll((id, evidence) -> {
                OperationRecord notice = next.operations.get(id);
                return evidence.permitCanResolve && evidence.state == AccessEvidence.State.OPEN
                        && evidence.actor.equals(playerId) && site.owner.equals(evidence.faction)
                        && Objects.equals(evidence.zone, zone) && notice.site.equals(siteId) && reason.equals(notice.reason)
                        ? evidence.withState(AccessEvidence.State.PERMITTED) : evidence;
            });
        } else {
            next.siteGrants.remove(key);
        }
        commit(next, false);
        return true;
    }

    private static String grantKey(Site site, UUID player, SiteAction action, UUID zone) {
        return site.id + "/" + site.owner + "/" + player + "/" + action.name() + "/" + zone;
    }

    public Zone findZone(UUID site, BlockPos position) {
        for (Zone zone : state.zones.getOrDefault(site, Collections.emptyList())) {
            if (zone.bounds.contains(position)) return zone;
        }
        return null;
    }

    public Zone getZone(UUID id) {
        for (List<Zone> zones : state.zones.values()) {
            for (Zone zone : zones) {
                if (zone.id.equals(id)) return zone;
            }
        }
        throw new IllegalArgumentException("Unknown zone " + id);
    }

    public List<Zone> getZones(UUID site) {
        return state.zones.getOrDefault(site, Collections.emptyList());
    }

    public UUID registerZone(UUID siteId, ZoneKind kind, SiteBounds bounds) throws IOException {
        requireWritable();
        Site site = requireSite(siteId);
        Zone zone = new Zone(siteId, kind, bounds);
        List<Zone> previous = getZones(siteId);
        if (previous.stream().anyMatch(existing -> existing.id.equals(zone.id))) return zone.id;
        State next = new State(state);
        next.addZone(site, zone);
        commit(next, false);
        return zone.id;
    }

    public boolean reserveAsset(UUID entityId, UUID siteId, int dimension) throws IOException {
        return reserveAsset(entityId, siteId, dimension, null);
    }

    public boolean prepareDeployment(UUID entityId, UUID siteId, int dimension, UUID revision) throws IOException {
        return reserveAsset(entityId, siteId, dimension, Objects.requireNonNull(revision, "revision"));
    }

    private boolean reserveAsset(UUID entityId, UUID siteId, int dimension, UUID revision) throws IOException {
        requireWritable();
        Asset prior = state.assets.get(entityId);
        if (prior != null) {
            if (!prior.siteId.equals(siteId) || prior.dimension != dimension
                    || !Objects.equals(prior.deploymentRevision, revision)) {
                throw new IllegalArgumentException("Asset UUID is already reserved");
            }
            return false;
        }
        Site site = requireSite(siteId);
        if (site.bounds.dimension != dimension) {
            throw new IllegalArgumentException("Asset must be reserved in its site's dimension");
        }
        if (!canOperate(site)) {
            throw new IllegalArgumentException("Site cannot reserve new assets");
        }
        State next = new State(state);
        AssetState phase = revision == null ? AssetState.RESERVED : AssetState.PREPARED;
        next.assets.put(entityId, new Asset(entityId, siteId, dimension, phase, null, null, null, null, revision));
        commit(next, false);
        return true;
    }

    public boolean advanceDeployment(UUID id, UUID revision, AssetState target) throws IOException {
        requireWritable();
        Asset prior = state.assets.get(id);
        if (prior == null || revision == null || !revision.equals(prior.deploymentRevision)) {
            throw new IllegalArgumentException("Deployment intent does not match the pinned slot");
        }
        boolean submit = target == AssetState.SUBMITTED && prior.status == AssetState.PREPARED
                && canOperate(requireSite(prior.siteId));
        boolean reconcile = target == AssetState.RECONCILE_NEEDED && prior.status == AssetState.SUBMITTED;
        if (prior.owner != null || (!submit && !reconcile)) return false;
        State next = new State(state);
        next.assets.put(id, new Asset(id, prior.siteId, prior.dimension, target, null, null, null, null, revision));
        commit(next, false);
        return true;
    }

    public boolean observeAsset(UUID id, int dimension, AssetState observation) throws IOException {
        requireWritable();
        if (observation != AssetState.ACTIVE && observation != AssetState.UNLOADED
                && observation != AssetState.RETIRED) {
            throw new IllegalArgumentException("Expected an observed asset lifecycle state");
        }
        State next = new State(state);
        if (reconcileAsset(next, id, dimension, observation) == 0) return false;
        commit(next, false);
        return true;
    }

    public boolean transferSite(UUID siteId, String expectedOwner, String nextOwner, long now) throws IOException {
        requireWritable();
        Site site = requireSite(siteId);
        String currentOwner = FactionIds.requireValid(expectedOwner);
        String newOwner = FactionIds.requireValid(nextOwner);
        if (!site.owner.equals(currentOwner)) {
            return false;
        }
        if (site.owner.equals(newOwner)) {
            return true;
        }
        State next = new State(state);
        transferAuthority(next, site, newOwner, site.condition, now);
        commit(next, true);
        LOGGER.info("Transferred site {} in dimension {} from {} to {}", site.id, site.bounds.dimension,
                currentOwner, newOwner);
        return true;
    }

    private static void transferAuthority(State next, Site site, String owner, SiteCondition condition, long now) {
        UUID siteId = site.id;
        next.sites.put(siteId, site.withState(owner, site.stock, condition));
        next.siteGrants.values().removeIf(grant -> grant.site.equals(siteId));
        next.experience.remove(siteId);
        next.accessEvidence.replaceAll((id, evidence) -> next.operations.get(id).site.equals(siteId)
                ? evidence.withState(AccessEvidence.State.AUTHORITY_CHANGED) : evidence);
        invalidateSiteWork(next, changed -> changed.id.equals(siteId), now, "ownership_changed");
    }

    boolean checkpointHostile(String defender, String challenger) {
        ConfigSnapshot config = configuration.get();
        FactionRelation fallback = config == null ? FactionRelation.NEUTRAL : config.initialRelation(defender, challenger);
        return getRelation(defender, challenger, fallback) == FactionRelation.HOSTILE;
    }

    private boolean checkpointLeases(UUID squad) {
        return state.checkpoints.values().stream().anyMatch(row -> !row.phase.terminal() && row.involves(squad));
    }

    boolean isActorCommitted(UUID actor) {
        SquadRecord squad = getActorSquad(actor);
        return squad != null && (checkpointLeases(squad.id)
                || squad.order == SquadRecord.Order.RELIEF || squad.order == SquadRecord.Order.EVACUATE);
    }

    public CheckpointRecord getCheckpoint(UUID site) {
        return state.checkpoints.get(site);
    }

    public List<CheckpointRecord> checkpoints() {
        return new ArrayList<>(state.checkpoints.values());
    }

    public boolean stageCheckpoint(CheckpointRecord record) throws IOException {
        requireWritable();
        Site site = requireSite(record.site);
        SquadRecord defense = requireSquad(record.defender);
        SquadRecord challenge = requireSquad(record.challenger);
        Site defenseHome = requireSite(defense.site);
        Site challengeHome = requireSite(challenge.site);
        if (state.checkpoints.containsKey(site.id)) return false;
        if (state.checkpoints.size() >= CheckpointRecord.LIMIT || !canOperate(site)
                || !squadCanOperate(defense) || !squadCanOperate(challenge)
                || !site.owner.equals(defense.faction) || defense.faction.equals(challenge.faction)
                || site.id.equals(defenseHome.id) || site.id.equals(challengeHome.id)
                || defenseHome.id.equals(challengeHome.id)
                || site.bounds.dimension != record.dimension || defenseHome.bounds.dimension != record.dimension
                || challengeHome.bounds.dimension != record.dimension || !site.bounds.contains(record.objective)
                || !site.bounds.contains(record.objective.down()) || !site.bounds.contains(record.relay)
                || !defenseHome.bounds.contains(record.defensePost)
                || !challengeHome.bounds.contains(record.challengePost)
                || state.checkpoints.values().stream().anyMatch(row -> !row.phase.terminal()
                && (row.involves(defense.id) || row.involves(challenge.id)))) {
            throw new IllegalArgumentException("Checkpoint, faction and squad home assignments must agree");
        }
        State next = new State(state);
        next.checkpoints.put(site.id, record);
        commit(next, false);
        return true;
    }

    boolean acknowledgeCheckpointOrder(CheckpointRecord current, CheckpointOrder order, UUID officer,
                                       CheckpointReport.Channel channel, long now) throws IOException {
        requireWritable();
        if (getCheckpoint(current.site) != current || current.phase.terminal()
                || order.phase.ordinal() >= CheckpointOrder.Phase.STARTED.ordinal()
                || (order != current.defenseOrder && order != current.challengeOrder)) return false;
        SquadRecord squad = requireSquad(order.squad);
        Asset actor = getAsset(officer);
        if (!squad.members.contains(officer) || actor == null || actor.status != AssetState.ACTIVE
                || !("officer".equals(actor.role) || "deputy".equals(actor.role))
                || !squadCanOperate(squad)) return false;
        CheckpointOrder updated = order.advance(CheckpointOrder.Phase.values()[order.phase.ordinal() + 1],
                officer, channel, now);
        State next = new State(state);
        next.checkpoints.put(current.site, current.update(current.phase, now,
                order == current.defenseOrder ? updated : current.defenseOrder,
                order == current.challengeOrder ? updated : current.challengeOrder,
                current.contact, current.handover, current.reason, current.alternative));
        commit(next, false);
        return true;
    }

    boolean reviseCheckpointOrderAfterLoss(CheckpointRecord current, CheckpointOrder order, long now) throws IOException {
        requireWritable();
        if (getCheckpoint(current.site) != current || current.phase.terminal() || now >= order.expires
                || order.phase.ordinal() > CheckpointOrder.Phase.STARTED.ordinal()
                || (order != current.defenseOrder && order != current.challengeOrder)) return false;
        Asset officer = order.officer == null ? null : getAsset(order.officer);
        if (officer == null || officer.status != AssetState.RETIRED) return false;
        CheckpointOrder replacement = order.revise(current.site, order.task, now);
        State next = new State(state);
        next.checkpoints.put(current.site, current.update(current.phase, now,
                order == current.defenseOrder ? replacement : current.defenseOrder,
                order == current.challengeOrder ? replacement : current.challengeOrder,
                current.contact, current.handover, "command_loss_reissue", "continue_superseded_order"));
        commit(next, false);
        return true;
    }

    boolean recordCheckpointContact(CheckpointRecord current, CheckpointReport report, long now) throws IOException {
        requireWritable();
        if (getCheckpoint(current.site) != current || current.phase != CheckpointRecord.Phase.ENGAGING
                || !report.freshAt(now) || report.localAt > now || report.commandChannel != null || (current.contact != null
                && current.contact.observedAt >= report.observedAt)) return false;
        State next = new State(state);
        next.checkpoints.put(current.site, current.update(current.phase, now, current.defenseOrder,
                current.challengeOrder, report, current.handover, current.reason, current.alternative));
        commit(next, false);
        return true;
    }

    boolean relayCheckpointReport(CheckpointRecord current, CheckpointReport report, long now) throws IOException {
        requireWritable();
        if (getCheckpoint(current.site) != current || current.contact == null
                || !current.contact.id.equals(report.id) || current.contact.commandChannel != null
                || report.commandChannel == null || report.commandAt != now || !current.contact.freshAt(now)
                || !current.contact.atCommand(now, report.commandChannel).write().equals(report.write())) return false;
        State next = new State(state);
        next.checkpoints.put(current.site, current.update(current.phase, now, current.defenseOrder,
                current.challengeOrder, report, current.handover, current.reason, current.alternative));
        commit(next, false);
        return true;
    }

    boolean advanceCheckpoint(CheckpointRecord current, CheckpointRecord.Phase phase,
                              long now, String reason, String alternative) throws IOException {
        requireWritable();
        if (getCheckpoint(current.site) != current || current.phase.terminal()
                || (phase != CheckpointRecord.Phase.INTERRUPTED && phase.ordinal() != current.phase.ordinal() + 1)
                || now < current.changedAt || (now >= current.deadline() && phase != CheckpointRecord.Phase.INTERRUPTED)) {
            return false;
        }
        Site site = requireSite(current.site);
        SquadRecord defense = requireSquad(current.defender);
        SquadRecord challenge = requireSquad(current.challenger);
        Site depot = requireSite(challenge.site);
        CheckpointOrder defenseOrder = current.defenseOrder;
        CheckpointOrder challengeOrder = current.challengeOrder;
        UUID handover = current.handover;
        OperationRecord operation = current.operation(depot.id);
        OperationRecord resupply = handover == null ? null : current.resupply(depot.id, current.createdAt);
        State next = new State(state);
        boolean siteChanged = false;
        switch (phase) {
            case ENGAGING: {
                Site home = requireSite(defense.site);
                if (!squadCanOperate(defense) || !squadCanOperate(challenge)
                        || home.stock < CheckpointRecord.ORDER_STOCK || depot.stock < CheckpointRecord.ORDER_STOCK
                        || !site.owner.equals(defense.faction)
                        || !checkpointHostile(defense.faction, challenge.faction)) return false;
                next.sites.put(home.id, home.withState(home.owner, home.stock - CheckpointRecord.ORDER_STOCK,
                        home.condition));
                next.sites.put(depot.id, depot.withState(depot.owner, depot.stock - CheckpointRecord.ORDER_STOCK,
                        depot.condition));
                if (state.operations.containsKey(operation.id)) return false;
                next.operations.put(operation.id, operation.advance(OperationRecord.Phase.VALIDATED, now, "eligible")
                        .advance(OperationRecord.Phase.RESERVED, now, "funded")
                        .advance(OperationRecord.Phase.MATERIALIZING, now, "rosters_admitted")
                        .advance(OperationRecord.Phase.ACTIVE, now, "orders_issued"));
                defenseOrder = new CheckpointOrder(site.id, defense.id, home.id, 1, CheckpointOrder.Task.HOLD,
                        now, current.deadline());
                challengeOrder = new CheckpointOrder(site.id, challenge.id, depot.id, 1, CheckpointOrder.Task.CONTEST,
                        now, current.deadline());
                siteChanged = true;
                break;
            }
            case WITHDRAWING:
                if (current.contact == null || requireSite(defense.site).stock != 0
                        || !current.contact.freshAt(now) || !defenseOrder.started() || !challengeOrder.started()) return false;
                // The current officer already received and accepted the local fallback in the hold order.
                defenseOrder = defenseOrder.revise(site.id, CheckpointOrder.Task.WITHDRAW, now);
                break;
            case CAPTURED:
                if (!site.owner.equals(defense.faction) || !canOperate(site) || !squadCanOperate(challenge)
                        || !checkpointHostile(defense.faction, challenge.faction)) return false;
                handover = UUID.nameUUIDFromBytes((site.id + "/handover/" + current.createdAt)
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8));
                transferAuthority(next, site, challenge.faction, SiteCondition.CAPTURED, now);
                OperationRecord active = state.operations.get(operation.id);
                if (active == null || active.phase != OperationRecord.Phase.ACTIVE) return false;
                next.operations.put(operation.id, active.advance(OperationRecord.Phase.RESOLVING, now, "handover_verified")
                        .advance(OperationRecord.Phase.COMPLETED, now, "control_transferred"));
                challengeOrder = challengeOrder.revise(site.id, CheckpointOrder.Task.COMMISSION_RELAY, now);
                if (defenseOrder.started()) {
                    defenseOrder = defenseOrder.advance(CheckpointOrder.Phase.COMPLETED, defenseOrder.officer,
                            defenseOrder.channel, now);
                }
                siteChanged = true;
                break;
            case COMMISSIONED:
                if (!challengeOrder.started()) return false;
                break;
            case COLLECTING:
                if (resupply == null || state.operations.containsKey(resupply.id) || !canOperate(depot)
                        || !depot.owner.equals(challenge.faction) || depot.stock < 1) return false;
                OperationRecord proposal = current.resupply(depot.id, now);
                next.operations.put(proposal.id, proposal.advance(OperationRecord.Phase.VALIDATED, now, "relay_available")
                        .advance(OperationRecord.Phase.RESERVED, now, "depot_stock_reserved"));
                next.sites.put(depot.id, depot.withState(depot.owner, depot.stock - 1, depot.condition));
                challengeOrder = challengeOrder.revise(site.id, CheckpointOrder.Task.RESUPPLY, now);
                siteChanged = true;
                break;
            case DELIVERING:
                OperationRecord reserved = state.operations.get(resupply.id);
                if (!challengeOrder.started() || reserved == null || reserved.phase != OperationRecord.Phase.RESERVED) {
                    return false;
                }
                next.operations.put(resupply.id, reserved.advance(OperationRecord.Phase.MATERIALIZING, now, "engineer_at_depot")
                        .advance(OperationRecord.Phase.ACTIVE, now, "in_transit"));
                break;
            case COMPLETE:
                if (!site.owner.equals(challenge.faction) || !serviceAvailable(site.id) || site.stock >= 4096
                        || !challengeOrder.started()) return false;
                OperationRecord resolving = state.operations.get(resupply.id);
                if (resolving == null || resolving.phase != OperationRecord.Phase.ACTIVE) return false;
                next.operations.put(resupply.id, resolving.advance(OperationRecord.Phase.RESOLVING, now, "observed_handover")
                        .advance(OperationRecord.Phase.COMPLETED, now, "supply_delivered"));
                next.sites.put(site.id, site.withState(site.owner, site.stock + 1, site.condition));
                challengeOrder = challengeOrder.advance(CheckpointOrder.Phase.COMPLETED, challengeOrder.officer,
                        challengeOrder.channel, now);
                siteChanged = true;
                break;
            case INTERRUPTED:
                OperationRecord open = state.operations.get(resupply == null ? operation.id : resupply.id);
                if (open != null && !open.phase.isTerminal()) {
                    next.operations.put(open.id, open.advance(now >= open.deadline ? OperationRecord.Phase.EXPIRED
                            : OperationRecord.Phase.CANCELLED, now, reason));
                }
                if (current.phase == CheckpointRecord.Phase.COLLECTING && depot.owner.equals(challenge.faction)
                        && depot.stock < 4096) {
                    next.sites.put(depot.id, depot.withState(depot.owner, depot.stock + 1, depot.condition));
                    siteChanged = true;
                }
                break;
            default:
                break;
        }
        next.checkpoints.put(site.id, current.update(phase, now, defenseOrder, challengeOrder,
                current.contact, handover, reason, alternative));
        commit(next, siteChanged);
        return true;
    }
    public FactionExperienceLedger getSiteExperience(UUID site) {
        return state.experience.get(site);
    }

    public SiteRepair getSiteRepair(UUID site) {
        return state.siteRepairs.get(site);
    }

    public boolean recordSiteSupply(UUID receipt, UUID siteId, UUID operator, int units) throws IOException {
        requireWritable();
        Site site = requireSite(siteId);
        SiteSupply supply = new SiteSupply(receipt, siteId, operator, units);
        SiteSupply prior = state.siteSupplies.get(receipt);
        if (prior != null) {
            if (!prior.write().equals(supply.write())) throw new IllegalArgumentException("Supply receipt conflict");
            return false;
        }
        if (!canOperate(site) || units > 4096 - site.stock - (reservedRepair(siteId) ? SiteRepair.COST : 0)) {
            throw new IllegalArgumentException("Site cannot accept this delivery");
        }
        State next = new State(state);
        next.siteSupplies.put(receipt, supply);
        next.sites.put(siteId, site.withState(site.owner, site.stock + units, site.condition));
        commit(next, true);
        return true;
    }

    public boolean transferCitySupply(UUID receipt, UUID from, UUID to, UUID operator, int units) throws IOException {
        requireWritable();
        Site depot = requireSite(from);
        Site shelter = requireSite(to);
        SiteSupply supply = new SiteSupply(receipt, to, operator, units, from);
        SiteSupply prior = state.siteSupplies.get(receipt);
        if (prior != null) {
            if (!prior.write().equals(supply.write())) throw new IllegalArgumentException("Supply receipt conflict");
            return false;
        }
        if (from.equals(to) || depot.bounds.dimension != shelter.bounds.dimension || !depot.owner.equals(shelter.owner)
                || !serviceAvailable(from) || !serviceAvailable(to) || depot.stock < units
                || units > 4096 - shelter.stock - (reservedRepair(to) ? SiteRepair.COST : 0)) {
            throw new IllegalArgumentException("The sites cannot complete this supply transfer");
        }
        State next = new State(state);
        next.siteSupplies.put(receipt, supply);
        next.sites.put(from, depot.withState(depot.owner, depot.stock - units, depot.condition));
        next.sites.put(to, shelter.withState(shelter.owner, shelter.stock + units, shelter.condition));
        commit(next, true);
        return true;
    }

    public SiteRepair.Status reserveMissionRepair(UUID siteId, UUID operator, UUID missionId, long now)
            throws IOException {
        requireWritable();
        MissionContract mission = getMission(missionId);
        if (mission == null) throw new IllegalArgumentException("NO_AUTHORITY");
        requireMissionEligibility(operator, mission, "EXECUTE");
        if (!siteId.equals(mission.site) || mission.phase != MissionContract.Phase.INSPECTED
                || now >= mission.deadline || !"rpuc_facility_repair".equals(mission.definition)
                || !requireSite(siteId).owner.equals(mission.faction)) throw new IllegalArgumentException("NO_AUTHORITY");
        return reserveFactoryRepair(siteId, operator, mission.id);
    }

    public SiteRepair.Status reserveFactoryRepair(UUID siteId, UUID operator) throws IOException {
        return reserveFactoryRepair(siteId, operator, null);
    }

    private SiteRepair.Status reserveFactoryRepair(UUID siteId, UUID operator, UUID mission) throws IOException {
        requireWritable();
        Site site = requireSite(siteId);
        requireMissionParties(operator, mission, Parties.single(site.owner), "EXECUTE");
        SiteRepair prior = getSiteRepair(siteId);
        if (prior != null && prior.status != SiteRepair.Status.RELEASED) {
            if (prior.operator.equals(operator) && Objects.equals(prior.mission, mission)) return prior.status;
            throw new IllegalArgumentException("REPAIR_LEASE_HELD");
        }
        if (!"rdp.site.old_factory".equals(site.authoredTemplate) || !canOperate(site)
                || site.condition != SiteCondition.DAMAGED || site.stock < SiteRepair.COST) {
            throw new IllegalArgumentException("Repair requires an active, damaged authored Old Factory with stock");
        }
        State next = new State(state);
        next.siteRepairs.put(siteId, new SiteRepair(operator, mission, site.owner));
        next.sites.put(siteId, site.withState(site.owner, site.stock - SiteRepair.COST, site.condition));
        commit(next, true);
        return SiteRepair.Status.RESERVED;
    }

    public boolean mayAuthorizeFactoryRepair(UUID siteId, long now) {
        SiteRepair repair = getSiteRepair(siteId);
        if (repair == null || repair.status != SiteRepair.Status.RESERVED) return false;
        Site site = requireSite(siteId);
        if (!repair.faction.equals(site.owner) || site.condition != SiteCondition.DAMAGED || !canOperate(site)
                || MissionEligibility.decide(rducConflict(repair.operator), Parties.single(site.owner), false)
                != Decision.ALLOWED) return false;
        if (repair.mission == null) return true;
        MissionContract mission = getMission(repair.mission);
        return mission != null && mission.phase == MissionContract.Phase.INSPECTED && now < mission.deadline
                && missionEligibility(repair.operator, mission) == Decision.ALLOWED;
    }

    /** Acknowledgment of this transaction grants one in-process dispatch opportunity. */
    public boolean markFactoryRepairSubmitted(UUID siteId, long now) throws IOException {
        requireWritable();
        SiteRepair prior = getSiteRepair(siteId);
        if (!mayAuthorizeFactoryRepair(siteId, now) || prior.phase != SiteRepair.Phase.PREPARED) return false;
        return writeRepair(siteId, prior.submitted());
    }

    /** Records provider evidence independently of settlement. */
    public boolean observeFactoryRepair(UUID siteId, String receipt) throws IOException {
        requireWritable();
        SiteRepair prior = getSiteRepair(siteId);
        if (prior == null || prior.phase != SiteRepair.Phase.SUBMITTED) return false;
        return writeRepair(siteId, prior.observed(receipt));
    }

    public boolean reviewFactoryRepair(UUID siteId, String reason) throws IOException {
        requireWritable();
        SiteRepair prior = getSiteRepair(siteId);
        if (prior == null || !prior.isPending()) return false;
        return writeRepair(siteId, prior.close(SiteRepair.Status.REVIEW, reason));
    }

    private boolean writeRepair(UUID siteId, SiteRepair repair) throws IOException {
        State next = new State(state);
        next.siteRepairs.put(siteId, repair);
        commit(next, false);
        return true;
    }

    public boolean releasePreparedFactoryRepair(UUID siteId) throws IOException {
        requireWritable();
        SiteRepair prior = getSiteRepair(siteId);
        if (prior == null || prior.phase != SiteRepair.Phase.PREPARED) return false;
        Site site = requireSite(siteId);
        State next = new State(state);
        next.siteRepairs.put(siteId, prior.close(SiteRepair.Status.RELEASED, ""));
        if (site.condition != SiteCondition.DESTROYED && site.owner.equals(prior.faction)) {
            next.sites.put(siteId, site.withState(site.owner, site.stock + SiteRepair.COST, site.condition));
        }
        commit(next, true);
        return true;
    }

    public boolean settleObservedFactoryRepair(UUID siteId, long now) throws IOException {
        requireWritable();
        SiteRepair prior = getSiteRepair(siteId);
        if (prior == null || prior.phase != SiteRepair.Phase.OBSERVED) return false;
        Site site = requireSite(siteId);
        State next = new State(state);
        next.siteRepairs.put(siteId, prior.close(SiteRepair.Status.COMMITTED, ""));
        if (mayAuthorizeFactoryRepair(siteId, now)) {
            next.sites.put(siteId, site.withState(site.owner, site.stock, SiteCondition.RESTORED));
        }
        commit(next, true);
        return true;
    }

    private boolean reservedRepair(UUID site) {
        SiteRepair repair = getSiteRepair(site);
        return repair != null && (repair.isPending() || repair.status == SiteRepair.Status.REVIEW);
    }

    public Standing getStanding(UUID player, String faction) {
        String owner = FactionIds.requireValid(faction);
        Standing existing = state.standings.get(standingKey(player, owner));
        if (existing != null) return existing;
        ConfigSnapshot snapshot = configuration.get();
        ConfigSnapshot.Faction defaults = snapshot == null || !owner.startsWith("rdp:")
                ? null : snapshot.factions.get(owner.substring(4));
        return defaults == null ? Standing.INITIAL : new Standing(defaults.defaultReputation, defaults.defaultTrust, 0);
    }

    public FactionRelation getRelation(String first, String second) {
        return getRelation(first, second, FactionRelation.NEUTRAL);
    }

    public FactionRelation getRelation(String first, String second, FactionRelation fallback) {
        String normalizedFirst = FactionIds.requireValid(first);
        String normalizedSecond = FactionIds.requireValid(second);
        String pair = relationKey(normalizedFirst, normalizedSecond);
        if (normalizedFirst.equals(normalizedSecond)) {
            return FactionRelation.ALLIED;
        }
        return state.relations.getOrDefault(pair, fallback);
    }

    public OperationRecord getOperation(UUID operationId) {
        return state.operations.get(operationId);
    }

    public List<OperationRecord> getOperations() {
        return Collections.unmodifiableList(new ArrayList<>(state.operations.values()));
    }

    /**
     * One durable local notice per site and cooldown window. Since a notice has
     * no external effect, it can settle atomically with its operation receipt.
     */
    public OperationRecord recordAccessNotice(UUID siteId, UUID actor, SiteAction action, V3Profile profile, long now)
            throws IOException {
        return recordAccessNotice(siteId, actor, action, null, false, profile, now);
    }

    public OperationRecord recordAccessNotice(UUID siteId, UUID actor, SiteAction action, UUID zone,
                                              boolean permitCanResolve, V3Profile profile, long now) throws IOException {
        requireWritable();
        Objects.requireNonNull(actor, "actor");
        Objects.requireNonNull(action, "action");
        Objects.requireNonNull(profile, "profile");
        if (now < 0) throw new IllegalArgumentException("Invalid access observation tick");
        Site site = requireSite(siteId);
        if (!canOperate(site)) return null;
        if (zone != null && !site.id.equals(getZone(zone).site)) {
            throw new IllegalArgumentException("Notice subzone belongs to another site");
        }
        long window = now / profile.noticeCooldown;
        boolean escalation = permitCanResolve && profile.sites.playerAccessIncidents;
        UUID source = UUID.nameUUIDFromBytes((siteId + "/" + actor + "/" + action + "/"
                + permitCanResolve + "/" + window)
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        OperationRecord proposed = new OperationRecord(source, "military_access", siteId, "restricted_access_notice",
                profile.revision, site.bounds.dimension, now, now + profile.noticeLifetime);
        if (getOperation(proposed.id) != null || escalation && state.playerIncidents.containsKey(proposed.id)) return null;
        if (escalation && state.playerIncidents.size() >= MAX_RECORDS) {
            throw new IOException("Player incident record limit reached");
        }
        State next = new State(state);
        OperationRecord settled = proposed
                .advance(OperationRecord.Phase.VALIDATED, now, "denial_verified")
                .advance(OperationRecord.Phase.RESERVED, now, "no_native_cost")
                .advance(OperationRecord.Phase.MATERIALIZING, now, "local_notice")
                .advance(OperationRecord.Phase.ACTIVE, now, "local_notice")
                .advance(OperationRecord.Phase.RESOLVING, now, "local_notice")
                .advance(OperationRecord.Phase.COMPLETED, now, action.name().toLowerCase(java.util.Locale.ROOT));
        next.operations.put(settled.id, settled);
        next.accessEvidence.put(settled.id,
                new AccessEvidence(actor, site.owner, zone, permitCanResolve, AccessEvidence.State.OPEN));
        if (escalation) {
            PlayerIncident incident = new PlayerIncident(settled.id, actor, site.id, site.owner,
                    profile.revision, PlayerIncident.Kind.RESTRICTED_ACCESS, action, now,
                    profile.sites.accessIncidentReputationPenalty, null);
            next.playerIncidents.put(incident.id, incident);
            Standing old = getStanding(actor, site.owner);
            next.standings.put(standingKey(actor, site.owner),
                    new Standing(clamp(old.reputation + incident.reputationDelta), old.trust, old.credits));
        }
        if (next.accessEvidence.size() > 256) {
            UUID oldest = next.accessEvidence.keySet().stream()
                    .min(java.util.Comparator.comparingLong(id -> next.operations.get(id).createdAt)).get();
            next.accessEvidence.remove(oldest);
            next.operations.remove(oldest);
        }
        commit(next, false);
        return settled;
    }

    public PlayerIncident recordUnauthorizedEntry(UUID player, UUID siteId, int dimension, String expectedOwner,
                                                  BlockPos position, V3Profile profile, long now)
            throws IOException {
        requireWritable();
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(profile, "profile");
        String owner = FactionIds.requireValid(expectedOwner);
        if (now < 0) throw new IllegalArgumentException("Invalid entry observation tick");
        if (!profile.sites.playerAccessIncidents) return null;
        Site site = requireSite(siteId);
        if (site.bounds.dimension != dimension || !site.owner.equals(owner)) return null;
        if (!site.bounds.contains(position)) {
            throw new IllegalArgumentException("Entry observation must be inside the registered site");
        }

        long window = now / profile.noticeCooldown;
        UUID id = UUID.nameUUIDFromBytes((site.id + "/" + site.owner + "/" + player + "/"
                + PlayerIncident.Kind.UNAUTHORIZED_ENTRY + "/" + SiteAction.ENTER_SITE + "/" + window)
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        if (state.playerIncidents.containsKey(id)) return null;
        if (state.playerIncidents.size() >= MAX_RECORDS) {
            throw new IOException("Player incident record limit reached");
        }

        PlayerIncident incident = new PlayerIncident(id, player, site.id, site.owner, profile.revision,
                PlayerIncident.Kind.UNAUTHORIZED_ENTRY, SiteAction.ENTER_SITE, now,
                profile.sites.accessIncidentReputationPenalty, position);
        State next = new State(state);
        next.playerIncidents.put(id, incident);
        if (FactionIds.RDUC.equals(site.owner) && !next.rducConflicts.containsKey(player)) {
            next.rducConflicts.put(player, new ConflictRecord(Conflict.INCIDENT_REVIEW, 1,
                    "incident:" + incident.id, now));
        }
        Standing old = getStanding(player, site.owner);
        next.standings.put(standingKey(player, site.owner),
                new Standing(clamp(old.reputation + incident.reputationDelta), old.trust, old.credits));
        commit(next, false);
        return incident;
    }

    public PlayerIncident recordUnauthorizedExtraction(UUID player, UUID siteId, int dimension,
                                                       BlockPos position, V3Profile profile, long now)
            throws IOException {
        requireWritable();
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(profile, "profile");
        if (now < 0) throw new IllegalArgumentException("Invalid extraction observation tick");
        if (!profile.sites.playerAccessIncidents) return null;
        Site site = requireSite(siteId);
        if (site.bounds.dimension != dimension || !site.bounds.contains(position)) return null;

        long window = now / profile.noticeCooldown;
        UUID id = UUID.nameUUIDFromBytes((site.id + "/" + site.owner + "/" + player + "/"
                + PlayerIncident.Kind.UNAUTHORIZED_EXTRACTION + "/" + SiteAction.EXTRACT_RESOURCE + "/" + window)
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        if (state.playerIncidents.containsKey(id)) return null;
        if (state.playerIncidents.size() >= MAX_RECORDS) {
            throw new IOException("Player incident record limit reached");
        }

        PlayerIncident incident = new PlayerIncident(id, player, site.id, site.owner, profile.revision,
                PlayerIncident.Kind.UNAUTHORIZED_EXTRACTION, SiteAction.EXTRACT_RESOURCE, now,
                profile.sites.accessIncidentReputationPenalty, position);
        State next = new State(state);
        next.playerIncidents.put(id, incident);
        if (FactionIds.RDUC.equals(site.owner) && !next.rducConflicts.containsKey(player)) {
            next.rducConflicts.put(player, new ConflictRecord(Conflict.INCIDENT_REVIEW, 1,
                    "incident:" + incident.id, now));
        }
        Standing old = getStanding(player, site.owner);
        next.standings.put(standingKey(player, site.owner),
                new Standing(clamp(old.reputation + incident.reputationDelta), old.trust, old.credits));
        commit(next, false);
        return incident;
    }

    public PlayerIncident getPlayerIncident(UUID id) {
        return state.playerIncidents.get(Objects.requireNonNull(id, "id"));
    }

    public List<PlayerIncident> getPlayerIncidents(UUID player, String faction) {
        UUID subject = Objects.requireNonNull(player, "player");
        String owner = FactionIds.requireValid(faction);
        List<PlayerIncident> result = new ArrayList<>();
        for (PlayerIncident incident : state.playerIncidents.values()) {
            if (incident.player.equals(subject) && incident.faction.equals(owner)) result.add(incident);
        }
        result.sort(java.util.Comparator.comparingLong((PlayerIncident incident) -> incident.observedAt).reversed());
        return Collections.unmodifiableList(result);
    }

    public List<OperationRecord> localAccessIntel(UUID siteId, UUID subject, long now) {
        return localAccessIntel(siteId, subject, now, AccessEvidence.State.OPEN);
    }

    public List<OperationRecord> permittedAccessIntel(UUID siteId, UUID subject, long now) {
        return localAccessIntel(siteId, subject, now, AccessEvidence.State.PERMITTED);
    }

    private List<OperationRecord> localAccessIntel(UUID siteId, UUID subject, long now, AccessEvidence.State disposition) {
        Site site = requireSite(siteId);
        List<OperationRecord> reports = new ArrayList<>();
        state.accessEvidence.forEach((id, evidence) -> {
            OperationRecord operation = state.operations.get(id);
            if (subject.equals(evidence.actor) && siteId.equals(operation.site)
                    && site.owner.equals(evidence.faction) && disposition == evidence.state
                    && operation.createdAt <= now && now < operation.deadline) {
                reports.add(operation);
            }
        });
        reports.sort(java.util.Comparator.comparingLong((OperationRecord report) -> report.createdAt).reversed());
        return Collections.unmodifiableList(reports);
    }

    public FactionStatus getFactionStatus(String faction) {
        return state.factionStatuses.getOrDefault(FactionIds.requireValid(faction), FactionStatus.ACTIVE);
    }

    private boolean canOperate(Site site) {
        return getFactionStatus(site.owner) != FactionStatus.EXTINCT && hasOperatingCondition(site.condition);
    }

    private static boolean hasOperatingCondition(SiteCondition condition) {
        return condition != SiteCondition.DESTROYED && condition != SiteCondition.ABANDONED
                && condition != SiteCondition.EVACUATED;
    }

    /** Applies an audited, explicit administrative lifecycle transition. */
    public boolean changeFactionStatus(String faction, FactionStatus expected, FactionStatus status, long now)
            throws IOException {
        requireWritable();
        Objects.requireNonNull(status, "status");
        String owner = FactionIds.requireValid(faction);
        if (getFactionStatus(owner) != expected || expected == status) {
            return false;
        }
        State next = new State(state);
        next.factionStatuses.put(owner, status);
        if (status == FactionStatus.EXTINCT) {
            invalidateSiteWork(next, site -> owner.equals(site.owner), now, "faction_extinct");
            next.siteGrants.values().removeIf(grant -> owner.equals(grant.owner));
        }
        commit(next, false);
        LOGGER.info("Military faction {} transitioned from {} to {}", owner, expected, status);
        return true;
    }

    /** Accepts only a distinct owner receipt. Records the effect and its deduplication key together. */
    public boolean applySiteIncident(UUID receipt, UUID siteId, SiteCondition condition, int stockLoss, long now)
            throws IOException {
        requireWritable();
        Site site = requireSite(siteId);
        SiteIncident incident = new SiteIncident(receipt, siteId, condition, stockLoss);
        SiteIncident prior = state.siteIncidents.get(receipt);
        if (prior != null) {
            if (!prior.write().equals(incident.write())) {
                throw new IllegalArgumentException("Site incident receipt conflicts with applied effect");
            }
            return false;
        }
        if (site.condition == SiteCondition.DESTROYED && condition != SiteCondition.RESTORED
                && condition != SiteCondition.DESTROYED) {
            throw new IllegalArgumentException("Destroyed site requires restoration before another state change");
        }
        State next = new State(state);
        next.sites.put(siteId, site.withState(site.owner, Math.max(0, site.stock - stockLoss), condition));
        next.siteIncidents.put(receipt, incident);
        if (condition == SiteCondition.DAMAGED && condition != site.condition && canOperate(site)) {
            FactionExperienceLedger history = next.experience.get(siteId);
            if (history != null || next.experience.size() < MAX_LEARNING_SITES) {
                if (history == null) history = new FactionExperienceLedger(site.owner);
                FactionExperienceLedger updated = history.observeDamage(receipt, now);
                if (updated != history) next.experience.put(siteId, updated);
            }
        }
        interruptRepair(next, siteId);
        if (!hasOperatingCondition(condition)) {
            invalidateSiteWork(next, changed -> changed.id.equals(siteId), now, "site_unavailable");
        }
        commit(next, true);
        LOGGER.info("Applied military site incident {} to {} in dimension {} ({})",
                receipt, siteId, site.bounds.dimension, condition);
        return true;
    }

    private static void interruptRepair(State next, UUID site) {
        SiteRepair repair = next.siteRepairs.get(site);
        if (repair != null && repair.status == SiteRepair.Status.RESERVED) {
            next.siteRepairs.put(site, repair.interrupt());
        }
    }

    private static void interruptMissionRepair(State next, MissionContract mission) {
        SiteRepair repair = next.siteRepairs.get(mission.site);
        if (repair != null && mission.id.equals(repair.mission)) interruptRepair(next, mission.site);
    }

    private static void invalidateSiteWork(State next, java.util.function.Predicate<Site> affected, long now,
                                           String reason) {
        next.siteRepairs.keySet().stream().filter(id -> affected.test(next.sites.get(id)))
                .forEach(id -> interruptRepair(next, id));
        next.squads.replaceAll((id, squad) -> affected.test(next.sites.get(squad.site))
                ? squad.withOrder(SquadRecord.Order.STAND_DOWN) : squad);
        next.missions.replaceAll((id, mission) -> {
            if (!mission.isOpen() || !affected.test(next.sites.get(mission.site))) {
                return mission;
            }
            long changedAt = Math.max(now, mission.changedAt);
            return mission.advance(changedAt >= mission.deadline
                    ? MissionContract.Phase.EXPIRED : MissionContract.Phase.FAILED, changedAt);
        });
        next.operations.replaceAll((id, operation) -> {
            if (operation.phase.isTerminal() || !affected.test(next.sites.get(operation.site))) {
                return operation;
            }
            long changedAt = Math.max(now, operation.changedAt);
            if (changedAt >= operation.deadline) {
                return operation.advance(OperationRecord.Phase.EXPIRED, changedAt, "deadline");
            }
            return operation.advance(OperationRecord.Phase.CANCELLED, changedAt, reason);
        });
    }

    public MissionContract getMission(UUID id) {
        return state.missions.get(id);
    }

    /** Returns the first admission for this source and template, including after reload. */
    public OperationRecord admitOperation(OperationRecord proposed) throws IOException {
        requireWritable();
        OperationRecord prior = getOperation(proposed.id);
        if (prior != null) {
            return prior;
        }
        Site site = requireSite(proposed.site);
        if (proposed.phase != OperationRecord.Phase.PROPOSED
                || site.bounds.dimension != proposed.dimension || !canOperate(site)) {
            throw new IllegalArgumentException("Invalid operation admission");
        }
        State next = new State(state);
        next.operations.put(proposed.id, proposed);
        commit(next, false);
        LOGGER.info("Admitted operation {} from {}/{} in dimension {}", proposed.id, proposed.sourceOwner,
                proposed.sourceId, proposed.dimension);
        return proposed;
    }

    public boolean advanceOperation(UUID operationId, OperationRecord.Phase expected,
                                    OperationRecord.Phase phase, long now, String reason) throws IOException {
        requireWritable();
        OperationRecord operation = getOperation(operationId);
        if (operation == null || operation.phase != expected) {
            return false;
        }
        if (phase != OperationRecord.Phase.CANCELLED && phase != OperationRecord.Phase.EXPIRED
                && phase != OperationRecord.Phase.FAILED && !canOperate(requireSite(operation.site))) {
            return false;
        }
        State next = new State(state);
        next.operations.put(operationId, operation.advance(phase, now, reason));
        commit(next, false);
        LOGGER.info("Operation {} in dimension {} moved from {} to {} ({})", operationId,
                operation.dimension, expected, phase, reason);
        return true;
    }

    public void setRelation(String first, String second, FactionRelation relation) throws IOException {
        requireWritable();
        String normalizedFirst = FactionIds.requireValid(first);
        String normalizedSecond = FactionIds.requireValid(second);
        String pair = relationKey(normalizedFirst, normalizedSecond);
        Objects.requireNonNull(relation, "relation");
        if (normalizedFirst.equals(normalizedSecond)) {
            if (relation != FactionRelation.ALLIED) {
                throw new IllegalArgumentException("A faction must be allied with itself");
            }
            return;
        }
        if (state.relations.get(pair) == relation) {
            return;
        }
        State next = new State(state);
        next.relations.put(pair, relation);
        commit(next, false);
    }

    public Conflict rducConflict(UUID player) {
        return state.rducConflicts.getOrDefault(player, ConflictRecord.PEACE).status;
    }

    public long rducConflictRevision(UUID player) {
        return state.rducConflicts.getOrDefault(player, ConflictRecord.PEACE).revision;
    }

    /** Applies an authenticated political decision and closes the work authorization in the same snapshot. */
    public long setRducConflict(UUID player, Conflict status, String authority, long now) throws IOException {
        requireWritable();
        Objects.requireNonNull(player, "player");
        ConflictRecord old = state.rducConflicts.getOrDefault(player, ConflictRecord.PEACE);
        if (old.status == status) return old.revision;
        if (now < old.changedAt) throw new IllegalArgumentException("STALE_EVIDENCE");
        if (old.status.isActive() && !status.isActive() && status != Conflict.TRUCE
                || status == Conflict.TRUCE && old.status != Conflict.CEASEFIRE_PENDING) {
            throw new IllegalArgumentException("Active conflict closes through CEASEFIRE_PENDING and TRUCE");
        }
        ConflictRecord record = new ConflictRecord(status, Math.addExact(old.revision, 1L), authority, now);
        State next = new State(state);
        next.rducConflicts.put(player, record);
        if (status.isActive()) {
            next.missions.replaceAll((id, mission) -> {
                if (!mission.player.equals(player) || !mission.isOpen() || !mission.parties.involvesRduc()) {
                    return mission;
                }
                SiteRepair repair = next.siteRepairs.get(mission.site);
                if (repair != null && repair.operator.equals(player)) interruptRepair(next, mission.site);
                return mission.advance(MissionContract.Phase.SUSPENDED_HOSTILITY, Math.max(now, mission.changedAt));
            });
        }
        commit(next, false);
        return record.revision;
    }

    /** An operator can close suspended work after truce. The old contract can never pay. */
    public MissionContract closeSuspendedMission(UUID id, long now) throws IOException {
        requireWritable();
        MissionContract mission = getMission(id);
        if (mission == null || mission.phase != MissionContract.Phase.SUSPENDED_HOSTILITY) {
            throw new IllegalArgumentException("NO_AUTHORITY: no suspended mission to review");
        }
        requireMissionParties(mission.player, id, mission.parties, "REVIEW");
        long reviewedAt = Math.max(now, mission.changedAt);
        MissionContract reviewed = mission.advance(reviewedAt >= mission.deadline
                ? MissionContract.Phase.EXPIRED : MissionContract.Phase.ABANDONED, reviewedAt);
        State next = new State(state);
        next.missions.put(id, reviewed);
        commit(next, false);
        return reviewed;
    }

    public Decision missionEligibility(UUID player, MissionContract mission) {
        if (!player.equals(mission.player)) throw new IllegalArgumentException("NO_AUTHORITY");
        return MissionEligibility.decide(rducConflict(player), mission.parties,
                mission.phase == MissionContract.Phase.SUSPENDED_HOSTILITY);
    }

    public void requireMissionEligibility(UUID player, MissionContract mission, String action) {
        requireMissionDecision(player, mission.id, missionEligibility(player, mission), action);
    }

    private void requireMissionParties(UUID player, UUID mission, Parties parties, String action) {
        requireMissionDecision(player, mission, MissionEligibility.decide(rducConflict(player), parties, false), action);
    }

    private void requireMissionDecision(UUID player, UUID mission, Decision decision, String action) {
        if (decision == Decision.ALLOWED) return;
        LOGGER.info("Mission denied {} action={} actor={} mission={} relationshipRevision={}",
                decision, action, player, mission, rducConflictRevision(player));
        throw new IllegalArgumentException(decision.name());
    }

    public MissionContract currentMission(UUID player) {
        return state.missions.values().stream()
                .filter(mission -> mission.player.equals(player) && mission.isOpen())
                .findFirst().orElse(null);
    }

    public MissionContract lastClosedMission(UUID player) {
        return state.missions.values().stream()
                .filter(mission -> mission.player.equals(player) && !mission.isOpen())
                .max(java.util.Comparator.comparingLong((MissionContract mission) -> mission.changedAt)
                        .thenComparing(mission -> mission.id))
                .orElse(null);
    }

    public boolean offersMission(UUID player, Site site, ConfigSnapshot config, String definition, long now) {
        ConfigSnapshot.Mission rules = config.missions.get(definition);
        ConfigSnapshot.Facility facility = config.facilities.get(site.archetype);
        if (rules == null || !rules.enabled || facility == null || !MissionContract.supports(rules) || !canOperate(site)
                || !site.owner.equals(rules.parties.issuer) || !rules.siteCategories.contains(facility.category)
                || MissionEligibility.decide(rducConflict(player), rules.parties, false) != Decision.ALLOWED) {
            return false;
        }
        if ("work_order".equals(rules.type)) {
            SiteRepair repair = getSiteRepair(site.id);
            boolean availableReservation = repair == null || repair.status == SiteRepair.Status.RELEASED;
            if (!"rpuc_facility_repair".equals(definition)
                    || !"rdp.site.old_factory".equals(site.authoredTemplate)
                    || site.condition != SiteCondition.DAMAGED || site.stock < SiteRepair.COST
                    || !availableReservation) return false;
        }
        Standing standing = getStanding(player, site.owner);
        if (standing.reputation < rules.minimumReputation || standing.trust < rules.minimumTrust) return false;
        return state.missions.values().stream().noneMatch(mission -> mission.player.equals(player)
                && ((mission.isOpen() && now < mission.deadline)
                || (mission.phase == MissionContract.Phase.COMPLETED && mission.site.equals(site.id)
                && mission.definition.equals(definition) && now - mission.changedAt < mission.cooldown)));
    }

    public MissionContract acceptMission(UUID player, UUID siteId, ConfigSnapshot config, String definition, long now)
            throws IOException {
        requireWritable();
        Site site = requireSite(siteId);
        ConfigSnapshot.Mission rules = config.missions.get(definition);
        if (rules != null) requireMissionParties(player, null, rules.parties, "ACCEPT");
        if (!offersMission(player, site, config, definition, now)) {
            throw new IllegalArgumentException("Mission is unavailable at this site");
        }
        State next = new State(state);
        MissionContract expired = currentMission(player);
        if (expired != null) {
            next.missions.put(expired.id, expired.advance(MissionContract.Phase.EXPIRED, now));
            interruptMissionRepair(next, expired);
        }
        MissionContract mission = new MissionContract(player, site, definition, config.revision,
                config.missions.get(definition), now);
        next.missions.put(mission.id, mission);
        commit(next, false);
        return mission;
    }

    public MissionContract progressMission(UUID player, UUID presentSite, long now, MissionContract.Phase action)
            throws IOException {
        requireWritable();
        MissionContract mission = currentMission(player);
        if (mission == null) {
            MissionContract last = lastClosedMission(player);
            if (last != null && last.phase == MissionContract.Phase.SUSPENDED_HOSTILITY) {
                requireMissionEligibility(player, last, "ADVANCE");
            }
            throw new IllegalArgumentException("No active mission");
        }
        if (action != MissionContract.Phase.ABANDONED) {
            requireMissionEligibility(player, mission, action == MissionContract.Phase.COMPLETED ? "COMPLETE" : "ADVANCE");
        }
        Site site = requireSite(mission.site);
        MissionContract.Phase nextPhase;
        if (now >= mission.deadline) {
            nextPhase = MissionContract.Phase.EXPIRED;
        } else if (action == MissionContract.Phase.ABANDONED) {
            nextPhase = action;
        } else if (!mission.faction.equals(site.owner) || !canOperate(site)) {
            nextPhase = MissionContract.Phase.FAILED;
        } else if (mission.site.equals(presentSite)
                && action == MissionContract.Phase.INSPECTED && mission.phase == MissionContract.Phase.ACCEPTED) {
            nextPhase = action;
        } else if (mission.site.equals(presentSite) && action == MissionContract.Phase.COMPLETED
                && mission.phase == MissionContract.Phase.INSPECTED
                && mission.inspection) {
            nextPhase = action;
        } else if (mission.site.equals(presentSite) && action == MissionContract.Phase.COMPLETED
                && mission.phase == MissionContract.Phase.INSPECTED
                && missionHasVerifiedRepair(mission, site)) {
            nextPhase = action;
        } else if (mission.site.equals(presentSite) && action == MissionContract.Phase.COMPLETED
                && mission.phase == MissionContract.Phase.INSPECTED
                && "rpuc_facility_repair".equals(mission.definition)) {
            throw new IllegalArgumentException("Complete the assigned Old Factory repair with this player before reporting");
        } else {
            throw new IllegalArgumentException("Visit the assigned site and complete the current objective");
        }
        State next = new State(state);
        MissionContract moved = mission.advance(nextPhase, now);
        next.missions.put(mission.id, moved);
        if (nextPhase == MissionContract.Phase.COMPLETED) {
            requireMissionEligibility(player, mission, "REWARD");
            if (!site.owner.equals(mission.parties.payoutAuthority)) {
                throw new IllegalArgumentException("CAPABILITY_DISABLED: external payout authority requires a funded settlement provider");
            }
            applySettlement(next, site, new Receipt(mission.id, player, site.id, site.owner, 0,
                    mission.reputation, mission.trust, mission.credits));
        }
        if (!moved.isOpen() && nextPhase != MissionContract.Phase.COMPLETED) interruptMissionRepair(next, mission);
        commit(next, false);
        LOGGER.info("Military mission {} at site {} moved from {} to {}", mission.id, site.id, mission.phase, nextPhase);
        return moved;
    }

    private boolean missionHasVerifiedRepair(MissionContract mission, Site site) {
        if (!"rpuc_facility_repair".equals(mission.definition)
                || !"rdp.site.old_factory".equals(site.authoredTemplate)
                || site.condition != SiteCondition.RESTORED) return false;
        SiteRepair repair = getSiteRepair(site.id);
        return repair != null && repair.status == SiteRepair.Status.COMMITTED
                && mission.id.equals(repair.mission) && repair.operator.equals(mission.player)
                && repair.faction.equals(mission.faction)
                && repair.receipt.matches("[0-9a-f]{64}");
    }

    /** Completes one server-validated contract. The supplied UUID identifies its instance. */
    public Completion completeContract(UUID contract, UUID player, UUID siteId, String faction,
                                       int stockDebit, int reputation, int trust, int credits) throws IOException {
        requireWritable();
        String issuer = FactionIds.requireValid(faction);
        Site site = requireSite(siteId);
        MissionContract managed = getMission(contract);
        if (managed != null) {
            requireMissionEligibility(player, managed, "REWARD");
            throw new IllegalArgumentException("NO_AUTHORITY: use the managed mission settlement");
        }
        requireMissionParties(player, contract, new Parties(issuer, issuer, site.owner, site.owner), "REWARD");
        Receipt receipt = new Receipt(contract, player, siteId, issuer, stockDebit, reputation, trust, credits);
        Receipt prior = state.receipts.get(contract);
        if (prior != null) {
            if (!prior.write().equals(receipt.write())) {
                throw new IllegalArgumentException("Contract receipt conflicts with the completed instance");
            }
            return Completion.REPLAYED;
        }
        if (!site.owner.equals(issuer) || !canOperate(site)) {
            throw new IllegalArgumentException("Contract issuer cannot operate this site");
        }
        if (site.stock < stockDebit) {
            return Completion.INSUFFICIENT_STOCK;
        }
        State next = new State(state);
        applySettlement(next, site, receipt);
        commit(next, stockDebit > 0);
        LOGGER.info("Settled contract {} for player {} at site {} in dimension {}", contract, player,
                siteId, site.bounds.dimension);
        return Completion.APPLIED;
    }

    private void applySettlement(State next, Site site, Receipt receipt) {
        Standing old = getStanding(receipt.player, receipt.faction);
        if (receipt.debit > 0) {
            next.sites.put(site.id, site.withState(site.owner, site.stock - receipt.debit, site.condition));
        }
        next.standings.put(standingKey(receipt.player, receipt.faction),
                new Standing(clamp(old.reputation + receipt.reputation), clamp(old.trust + receipt.trust),
                        Math.addExact(old.credits, receipt.credits)));
        if (next.receipts.putIfAbsent(receipt.id, receipt) != null) {
            throw new IllegalArgumentException("Mission reward receipt already exists");
        }
    }

    private void requireWritable() throws IOException {
        requireOwner();
        if (migrationRequired) {
            throw new IOException("Apply the Military save migration before changing simulation state");
        }
    }

    private void requireOwner() throws IOException {
        if (Thread.currentThread() != owner) {
            throw new IllegalStateException("Military simulation mutations require the owning server thread");
        }
        if (readError != null) {
            throw new IOException(readError);
        }
        if (writePending) {
            throw new IOException("Military snapshot write is pending; retry after acknowledgment");
        }
    }

    private Site requireSite(UUID id) {
        return Objects.requireNonNull(state.sites.get(id), "Unknown site " + id);
    }

    private void commit(State next, boolean sitesChanged) throws IOException {
        if (sitesChanged) {
            next.rebuildIndex();
        } else {
            next.siteIndex = state.siteIndex;
        }
        if (preparing) {
            if (prepared != null) throw new IllegalStateException("One snapshot per Military transaction");
            prepared = next;
            return;
        }
        try {
            file.replace(next.write());
        } catch (IOException error) {
            LOGGER.error("Military transaction failed before publishing {}", file, error);
            throw error;
        }
        state = next;
    }

    private static long chunkKey(int x, int z) {
        return ((long) x << 32) | (z & 0xFFFFFFFFL);
    }

    private static int clamp(int value) {
        return Math.max(-100, Math.min(100, value));
    }

    private static String standingKey(UUID player, String faction) {
        return Objects.requireNonNull(player, "player") + "/" + FactionIds.requireValid(faction);
    }

    private static String relationKey(String first, String second) {
        String normalizedFirst = FactionIds.requireValid(first);
        String normalizedSecond = FactionIds.requireValid(second);
        return normalizedFirst.compareTo(normalizedSecond) <= 0
                ? normalizedFirst + "|" + normalizedSecond : normalizedSecond + "|" + normalizedFirst;
    }

    static int requireInt(NBTTagCompound tag, String key) {
        if (!tag.hasKey(key, 3)) {
            throw new IllegalArgumentException("Missing integer " + key);
        }
        return tag.getInteger(key);
    }

    static UUID requireUuid(NBTTagCompound tag, String key) {
        if (!tag.hasKey(key + "Most", 4) || !tag.hasKey(key + "Least", 4)) {
            throw new IllegalArgumentException("Missing UUID " + key);
        }
        return tag.getUniqueId(key);
    }

    static long requireLong(NBTTagCompound tag, String key) {
        if (!tag.hasKey(key, 4)) {
            throw new IllegalArgumentException("Missing long " + key);
        }
        return tag.getLong(key);
    }

    private static NBTTagList requireList(NBTTagCompound tag, String key) {
        if (!tag.hasKey(key, 9)) {
            throw new IllegalArgumentException("Missing list " + key);
        }
        NBTTagList list = (NBTTagList) tag.getTag(key);
        if (list.tagCount() > MAX_RECORDS || (!list.isEmpty() && list.getTagType() != 10)) {
            throw new IllegalArgumentException("Invalid list " + key);
        }
        return list;
    }

    private static <K, V> void putUnique(Map<K, V> map, K key, V value) {
        if (map.putIfAbsent(key, value) != null) {
            throw new IllegalArgumentException("Duplicate military record " + key);
        }
    }

    public static final class Site {
        public final UUID id;
        public final SiteBounds bounds;
        public final String archetype;
        public final String owner;
        public final int stock;
        public final SiteCondition condition;
        public final String authoredTemplate;

        public Site(UUID id, SiteBounds bounds, String archetype, String owner, int stock) {
            this(id, bounds, archetype, owner, stock, SiteCondition.PLACED, "");
        }

        private Site(UUID id, SiteBounds bounds, String archetype, String owner, int stock, SiteCondition condition,
                     String authoredTemplate) {
            this.id = Objects.requireNonNull(id, "id");
            this.bounds = Objects.requireNonNull(bounds, "bounds");
            if (!archetype.matches("[a-z][a-z0-9_]{0,63}") || stock < 0) {
                throw new IllegalArgumentException("Invalid site archetype or stock");
            }
            this.archetype = archetype;
            this.owner = FactionIds.requireValid(owner);
            this.stock = stock;
            this.condition = Objects.requireNonNull(condition, "condition");
            if (!authoredTemplate.isEmpty() && !authoredTemplate.matches("rdp\\.site\\.[a-z_]{1,48}")) {
                throw new IllegalArgumentException("Invalid authored template");
            }
            this.authoredTemplate = authoredTemplate;
        }

        private boolean sameFootprint(Site other) {
            return bounds.dimension == other.bounds.dimension && bounds.min.equals(other.bounds.min)
                    && bounds.max.equals(other.bounds.max) && archetype.equals(other.archetype);
        }

        private Site withState(String newOwner, int newStock, SiteCondition newCondition) {
            return new Site(id, bounds, archetype, newOwner, newStock, newCondition, authoredTemplate);
        }

        private Site withAuthoredTemplate(String template) {
            if (template.isEmpty()) throw new IllegalArgumentException("Authored template required");
            return new Site(id, bounds, archetype, owner, stock, condition, template);
        }

        private NBTTagCompound write() {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setUniqueId("Id", id);
            bounds.write(tag);
            tag.setString("Archetype", archetype);
            tag.setString("Owner", owner);
            tag.setInteger("Stock", stock);
            tag.setString("Condition", condition.name());
            if (!authoredTemplate.isEmpty()) tag.setString("AuthoredTemplate", authoredTemplate);
            return tag;
        }
    }

    private static final class AccessEvidence {
        enum State { OPEN, PERMITTED, AUTHORITY_CHANGED }

        final UUID actor;
        final String faction;
        final UUID zone;
        final boolean permitCanResolve;
        final State state;

        AccessEvidence(UUID actor, String faction, UUID zone, boolean permitCanResolve, State state) {
            this.actor = Objects.requireNonNull(actor);
            this.faction = faction;
            this.zone = zone;
            this.permitCanResolve = permitCanResolve;
            this.state = state;
        }

        AccessEvidence withState(State next) {
            return state == next ? this : new AccessEvidence(actor, faction, zone, permitCanResolve, next);
        }

        NBTTagCompound write(UUID operation) {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setUniqueId("Operation", operation);
            tag.setUniqueId("Actor", actor);
            if (faction != null) tag.setString("Faction", faction);
            if (permitCanResolve) tag.setBoolean("PermitCanResolve", true);
            if (zone != null) tag.setUniqueId("Zone", zone);
            if (state != State.OPEN) tag.setString("Disposition", state.name());
            return tag;
        }
    }

    private static final class SiteSupply {
        final UUID id;
        final UUID site;
        final UUID operator;
        final int units;
        final UUID source;

        SiteSupply(UUID id, UUID site, UUID operator, int units) {
            this(id, site, operator, units, null);
        }

        SiteSupply(UUID id, UUID site, UUID operator, int units, UUID source) {
            if (units < 1 || units > 4096) throw new IllegalArgumentException("Invalid site supply quantity");
            this.id = Objects.requireNonNull(id);
            this.site = Objects.requireNonNull(site);
            this.operator = Objects.requireNonNull(operator);
            this.units = units;
            this.source = source;
        }

        NBTTagCompound write() {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setUniqueId("Id", id);
            tag.setUniqueId("Site", site);
            tag.setUniqueId("Operator", operator);
            tag.setInteger("Units", units);
            if (source != null) tag.setUniqueId("Source", source);
            return tag;
        }
    }

    private static final class SiteIncident {
        final UUID id;
        final UUID site;
        final SiteCondition condition;
        final int stockLoss;

        SiteIncident(UUID id, UUID site, SiteCondition condition, int stockLoss) {
            this.id = Objects.requireNonNull(id, "receipt");
            this.site = Objects.requireNonNull(site, "site");
            this.condition = Objects.requireNonNull(condition, "condition");
            if (stockLoss < 0) {
                throw new IllegalArgumentException("Negative stock loss");
            }
            this.stockLoss = stockLoss;
        }

        NBTTagCompound write() {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setUniqueId("Id", id);
            tag.setUniqueId("Site", site);
            tag.setString("Condition", condition.name());
            tag.setInteger("StockLoss", stockLoss);
            return tag;
        }
    }

    public static final class Asset {
        public final UUID id;
        public final UUID siteId;
        public final int dimension;
        public final AssetState status;
        public final String registryId;
        public final String owner;
        public final String role;
        public final UUID operator;
        public final UUID deploymentRevision;

        private Asset(UUID id, UUID siteId, int dimension, AssetState status) {
            this(id, siteId, dimension, status, null, null, null, null);
        }

        private Asset(UUID id, UUID siteId, int dimension, AssetState status, String registryId,
                      String owner, String role, UUID operator) {
            this(id, siteId, dimension, status, registryId, owner, role, operator, null);
        }

        private Asset(UUID id, UUID siteId, int dimension, AssetState status, String registryId,
                      String owner, String role, UUID operator, UUID deploymentRevision) {
            this.id = Objects.requireNonNull(id, "id");
            this.siteId = siteId;
            this.dimension = dimension;
            this.status = status;
            if (operator != null && (!registryId.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")
                    || registryId.length() > 192 || !role.matches("[a-z][a-z0-9_]{0,31}"))) {
                throw new IllegalArgumentException("Invalid entity registry ID or role");
            }
            this.registryId = registryId;
            this.owner = owner == null ? null : FactionIds.requireValid(owner);
            this.role = role;
            this.operator = operator;
            this.deploymentRevision = deploymentRevision;
            if ((status == AssetState.PREPARED || status == AssetState.SUBMITTED
                    || status == AssetState.RECONCILE_NEEDED) && (deploymentRevision == null || operator != null)) {
                throw new IllegalArgumentException("Invalid pending deployment record");
            }
        }

        private boolean awaitingBinding() {
            return status == AssetState.RESERVED || status == AssetState.SUBMITTED
                    || status == AssetState.RECONCILE_NEEDED;
        }

        private NBTTagCompound write() {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setUniqueId("Id", id);
            tag.setUniqueId("Site", siteId);
            tag.setInteger("Dimension", dimension);
            tag.setString("Status", status.name());
            if (deploymentRevision != null) tag.setUniqueId("DeploymentRevision", deploymentRevision);
            if (operator != null) {
                tag.setString("RegistryId", registryId);
                tag.setString("Owner", owner);
                tag.setString("Role", role);
                tag.setUniqueId("Operator", operator);
            }
            return tag;
        }
    }

    public enum VehicleOrderState { ENROLLED, DISPATCHED, RETURNING, RECONCILE_NEEDED, COMPLETED, ABORTED }

    public static final class VehicleOrderRecord {
        public final UUID entity;
        public final String providerClass;
        public final String providerSha256;
        public final VehicleOrderState state;
        public final UUID operation;
        public final UUID operationSite;
        public final long revision;

        private VehicleOrderRecord(UUID entity, String providerClass, String providerSha256,
                                   VehicleOrderState state, UUID operation, UUID operationSite, long revision) {
            this.entity = Objects.requireNonNull(entity, "entity");
            if (providerClass == null || !providerClass.matches("[A-Za-z0-9_.$]{1,192}")
                    || providerSha256 == null || !providerSha256.matches("[0-9a-f]{64}")
                    || revision < 0 || state == null) {
                throw new IllegalArgumentException("Invalid vehicle provider or order record");
            }
            if (state == VehicleOrderState.ENROLLED
                    ? operation != null || operationSite != null || revision != 0
                    : operation == null || operationSite == null || revision == 0) {
                throw new IllegalArgumentException("Vehicle order state and operation receipt disagree");
            }
            this.providerClass = providerClass;
            this.providerSha256 = providerSha256;
            this.state = state;
            this.operation = operation;
            this.operationSite = operationSite;
            this.revision = revision;
        }

        private static VehicleOrderRecord enrolled(UUID entity, String providerClass, String providerSha256) {
            return new VehicleOrderRecord(entity, providerClass, providerSha256,
                    VehicleOrderState.ENROLLED, null, null, 0);
        }

        private NBTTagCompound write() {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setUniqueId("Entity", entity);
            tag.setString("ProviderClass", providerClass);
            tag.setString("ProviderSha256", providerSha256);
            tag.setString("State", state.name());
            if (operation != null) {
                tag.setUniqueId("Operation", operation);
                tag.setUniqueId("OperationSite", operationSite);
                tag.setLong("Revision", revision);
            }
            return tag;
        }

        private static VehicleOrderRecord read(NBTTagCompound tag) {
            if (!tag.hasKey("ProviderClass", 8) || !tag.hasKey("ProviderSha256", 8)
                    || !tag.hasKey("State", 8)) {
                throw new IllegalArgumentException("Malformed vehicle order provenance");
            }
            boolean hasOperation = tag.hasUniqueId("Operation") || tag.hasUniqueId("OperationSite")
                    || tag.hasKey("Revision");
            UUID operation = hasOperation ? requireUuid(tag, "Operation") : null;
            UUID operationSite = hasOperation ? requireUuid(tag, "OperationSite") : null;
            long revision = hasOperation ? tag.getLong("Revision") : 0;
            return new VehicleOrderRecord(requireUuid(tag, "Entity"), tag.getString("ProviderClass"),
                    tag.getString("ProviderSha256"), VehicleOrderState.valueOf(tag.getString("State")),
                    operation, operationSite, revision);
        }
    }

    private static final class ConflictRecord {
        static final ConflictRecord PEACE = new ConflictRecord(Conflict.PEACE, 0, "baseline", 0);

        final Conflict status;
        final long revision;
        final String authority;
        final long changedAt;

        ConflictRecord(Conflict status, long revision, String authority, long changedAt) {
            if (revision < 0 || changedAt < 0 || authority == null || authority.trim().isEmpty()
                    || authority.length() > 128) throw new IllegalArgumentException("Invalid political decision");
            this.status = Objects.requireNonNull(status, "status");
            this.revision = revision;
            this.authority = authority;
            this.changedAt = changedAt;
        }

        NBTTagCompound write(UUID player) {
            NBTTagCompound row = new NBTTagCompound();
            row.setInteger("Version", 1);
            row.setUniqueId("Player", player);
            row.setString("Status", status.name());
            row.setLong("Revision", revision);
            row.setString("Authority", authority);
            row.setLong("ChangedAt", changedAt);
            return row;
        }

        static ConflictRecord read(NBTTagCompound row) {
            if (requireInt(row, "Version") != 1 || !row.hasKey("Revision", 4) || row.getLong("Revision") <= 0
                    || !row.hasKey("ChangedAt", 4)) throw new IllegalArgumentException("Invalid conflict record");
            return new ConflictRecord(Conflict.valueOf(row.getString("Status")), row.getLong("Revision"),
                    row.getString("Authority"), row.getLong("ChangedAt"));
        }
    }

    private static final class SiteGrant {
        final UUID site;
        final UUID player;
        final String owner;
        final SiteAction action;
        final UUID zone;

        SiteGrant(UUID site, UUID player, String owner, SiteAction action, UUID zone) {
            this.site = site;
            this.player = player;
            this.owner = owner;
            this.action = action;
            this.zone = zone;
        }

        NBTTagCompound write() {
            NBTTagCompound row = new NBTTagCompound();
            row.setUniqueId("Site", site);
            row.setUniqueId("Player", player);
            row.setString("Owner", owner);
            row.setString("Action", action.name());
            if (zone != null) row.setUniqueId("Zone", zone);
            return row;
        }
    }

    public static final class Zone {
        public final UUID id;
        public final UUID site;
        public final ZoneKind kind;
        public final SiteBounds bounds;

        private Zone(UUID site, ZoneKind kind, SiteBounds bounds) {
            this.site = site;
            this.kind = kind;
            this.bounds = bounds;
            id = UUID.nameUUIDFromBytes((site + "/" + kind + "/" + bounds.min + "/" + bounds.max)
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }

        NBTTagCompound write() {
            NBTTagCompound row = new NBTTagCompound();
            row.setUniqueId("Site", site);
            row.setString("Kind", kind.name());
            bounds.write(row);
            return row;
        }
    }

    public static final class Standing {
        private static final Standing INITIAL = new Standing(0, 0, 0);
        public final int reputation;
        public final int trust;
        public final int credits;

        private Standing(int reputation, int trust, int credits) {
            if (reputation != clamp(reputation) || trust != clamp(trust) || credits < 0) {
                throw new IllegalArgumentException("Invalid standing");
            }
            this.reputation = reputation;
            this.trust = trust;
            this.credits = credits;
        }
    }

    private static final class Receipt {
        final UUID id;
        final UUID player;
        final UUID site;
        final String faction;
        final int debit;
        final int reputation;
        final int trust;
        final int credits;

        Receipt(UUID id, UUID player, UUID site, String faction, int debit, int reputation, int trust, int credits) {
            if (debit < 0 || reputation != clamp(reputation) || trust != clamp(trust) || credits < 0) {
                throw new IllegalArgumentException("Invalid contract settlement");
            }
            this.id = Objects.requireNonNull(id, "contract");
            this.player = Objects.requireNonNull(player, "player");
            this.site = Objects.requireNonNull(site, "site");
            this.faction = FactionIds.requireValid(faction);
            this.debit = debit;
            this.reputation = reputation;
            this.trust = trust;
            this.credits = credits;
        }

        NBTTagCompound write() {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setUniqueId("Id", id);
            tag.setUniqueId("Player", player);
            tag.setUniqueId("Site", site);
            tag.setString("Faction", faction);
            tag.setInteger("Debit", debit);
            tag.setInteger("Reputation", reputation);
            tag.setInteger("Trust", trust);
            tag.setInteger("Credits", credits);
            return tag;
        }
    }

    private static final class State {
        final Map<UUID, Site> sites = new TreeMap<>();
        final Map<UUID, Asset> assets = new TreeMap<>();
        final Map<UUID, FactionActorRecord> actors = new TreeMap<>();
        final Map<UUID, SquadRecord> squads = new TreeMap<>();
        final Map<UUID, UUID> actorSquads = new HashMap<>();
        final Map<UUID, VehicleOrderRecord> vehicleOrders = new TreeMap<>();
        final Map<String, Standing> standings = new TreeMap<>();
        final Map<String, FactionRelation> relations = new TreeMap<>();
        final Map<UUID, Receipt> receipts = new TreeMap<>();
        final Map<UUID, SiteSupply> siteSupplies = new TreeMap<>();
        final Map<UUID, SiteRepair> siteRepairs = new TreeMap<>();
        final Map<UUID, FactionExperienceLedger> experience = new TreeMap<>();
        final Map<UUID, OperationRecord> operations = new TreeMap<>();
        final Map<UUID, CheckpointRecord> checkpoints = new TreeMap<>();
        final Map<UUID, AccessEvidence> accessEvidence = new TreeMap<>();
        final Map<UUID, PlayerIncident> playerIncidents = new TreeMap<>();
        final Map<String, FactionStatus> factionStatuses = new TreeMap<>();
        final Map<UUID, SiteIncident> siteIncidents = new TreeMap<>();
        final Map<UUID, MissionContract> missions = new TreeMap<>();
        final Map<UUID, ConflictRecord> rducConflicts = new TreeMap<>();
        final Map<String, SiteGrant> siteGrants = new TreeMap<>();
        final Map<UUID, List<Zone>> zones = new TreeMap<>();
        final Map<String, String> civilizationPhases = new TreeMap<>();
        long harvestTick;
        long floodRevision;
        Map<Integer, Map<Long, List<Site>>> siteIndex = new HashMap<>();

        State() { }

        State(State old) {
            sites.putAll(old.sites);
            assets.putAll(old.assets);
            actors.putAll(old.actors);
            squads.putAll(old.squads);
            actorSquads.putAll(old.actorSquads);
            vehicleOrders.putAll(old.vehicleOrders);
            standings.putAll(old.standings);
            relations.putAll(old.relations);
            receipts.putAll(old.receipts);
            siteSupplies.putAll(old.siteSupplies);
            siteRepairs.putAll(old.siteRepairs);
            experience.putAll(old.experience);
            operations.putAll(old.operations);
            checkpoints.putAll(old.checkpoints);
            accessEvidence.putAll(old.accessEvidence);
            playerIncidents.putAll(old.playerIncidents);
            factionStatuses.putAll(old.factionStatuses);
            siteIncidents.putAll(old.siteIncidents);
            missions.putAll(old.missions);
            rducConflicts.putAll(old.rducConflicts);
            siteGrants.putAll(old.siteGrants);
            zones.putAll(old.zones);
            civilizationPhases.putAll(old.civilizationPhases);
            harvestTick = old.harvestTick;
            floodRevision = old.floodRevision;
        }

        boolean overlaps(SiteBounds bounds) {
            Map<Long, List<Site>> dimension = siteIndex.get(bounds.dimension);
            if (dimension == null) {
                return false;
            }
            for (int x = bounds.min.getX() >> 4; x <= bounds.max.getX() >> 4; x++) {
                for (int z = bounds.min.getZ() >> 4; z <= bounds.max.getZ() >> 4; z++) {
                    for (Site candidate : dimension.getOrDefault(chunkKey(x, z), Collections.emptyList())) {
                        if (candidate.bounds.overlaps(bounds)) {
                            return true;
                        }
                    }
                }
            }
            return false;
        }

        void addZone(Site site, Zone zone) {
            List<Zone> previous = zones.getOrDefault(site.id, Collections.emptyList());
            if (zone.bounds.dimension != site.bounds.dimension || !site.bounds.contains(zone.bounds.min)
                    || !site.bounds.contains(zone.bounds.max) || previous.size() >= 16
                    || previous.stream().anyMatch(existing -> existing.bounds.overlaps(zone.bounds))) {
                throw new IllegalArgumentException("Subzone must be inside its site and disjoint from existing subzones");
            }
            List<Zone> updated = new ArrayList<>(previous);
            updated.add(zone);
            zones.put(site.id, Collections.unmodifiableList(updated));
        }

        void rebuildIndex() {
            int entries = 0;
            for (Site site : sites.values()) {
                SiteBounds bounds = site.bounds;
                if (overlaps(bounds)) {
                    throw new IllegalArgumentException("Overlapping site " + site.id);
                }
                Map<Long, List<Site>> dimension = siteIndex.computeIfAbsent(bounds.dimension, key -> new HashMap<>());
                for (int x = bounds.min.getX() >> 4; x <= bounds.max.getX() >> 4; x++) {
                    for (int z = bounds.min.getZ() >> 4; z <= bounds.max.getZ() >> 4; z++) {
                        if (++entries > 131_072) {
                            throw new IllegalArgumentException("Military site chunk index limit reached");
                        }
                        dimension.computeIfAbsent(chunkKey(x, z), key -> new ArrayList<>()).add(site);
                    }
                }
            }
        }

        NBTTagCompound write() throws IOException {
            if (sites.size() > MAX_RECORDS || assets.size() > MAX_RECORDS || squads.size() > MAX_RECORDS
                    || standings.size() > MAX_RECORDS || receipts.size() > MAX_RECORDS
                    || relations.size() > MAX_RECORDS || operations.size() > MAX_RECORDS
                    || factionStatuses.size() > MAX_RECORDS || siteIncidents.size() > MAX_RECORDS
                    || playerIncidents.size() > MAX_RECORDS
                    || missions.size() > MAX_RECORDS || rducConflicts.size() > MAX_RECORDS
                    || vehicleOrders.size() > MAX_RECORDS || siteGrants.size() > MAX_RECORDS
                    || siteSupplies.size() > MAX_RECORDS || siteRepairs.size() > MAX_RECORDS) {
                throw new IOException("Military simulation record limit reached");
            }
            NBTTagCompound root = new NBTTagCompound();
            root.setInteger("SchemaVersion", VERSION);
            NBTTagList siteRows = new NBTTagList();
            sites.values().forEach(site -> siteRows.appendTag(site.write()));
            root.setTag("Sites", siteRows);
            if (!checkpoints.isEmpty()) {
                NBTTagList rows = new NBTTagList();
                checkpoints.values().forEach(checkpoint -> rows.appendTag(checkpoint.write()));
                root.setTag("Checkpoints", rows);
            }
            if (!siteSupplies.isEmpty()) {
                NBTTagList supplies = new NBTTagList();
                siteSupplies.values().forEach(supply -> supplies.appendTag(supply.write()));
                root.setTag("SiteSupplies", supplies);
            }
            if (!siteRepairs.isEmpty()) {
                NBTTagList repairs = new NBTTagList();
                siteRepairs.forEach((id, repair) -> {
                    NBTTagCompound row = repair.write();
                    row.setUniqueId("Site", id);
                    repairs.appendTag(row);
                });
                root.setTag("SiteRepairs", repairs);
            }
            if (!experience.isEmpty()) {
                NBTTagList rows = new NBTTagList();
                experience.forEach((site, history) -> {
                    NBTTagCompound row = history.write();
                    row.setUniqueId("Site", site);
                    rows.appendTag(row);
                });
                root.setTag("SiteExperience", rows);
            }
            NBTTagList assetRows = new NBTTagList();
            assets.values().forEach(asset -> assetRows.appendTag(asset.write()));
            root.setTag("Assets", assetRows);
            if (!vehicleOrders.isEmpty()) {
                NBTTagList vehicleRows = new NBTTagList();
                vehicleOrders.values().forEach(vehicle -> vehicleRows.appendTag(vehicle.write()));
                root.setTag("VehicleOrders", vehicleRows);
            }
            NBTTagCompound director = new NBTTagCompound();
            director.setInteger("Version", 1);
            NBTTagList actorRows = new NBTTagList();
            actors.values().forEach(actor -> actorRows.appendTag(actor.write()));
            director.setTag("Actors", actorRows);
            NBTTagList squadRows = new NBTTagList();
            squads.values().forEach(squad -> squadRows.appendTag(squad.write()));
            director.setTag("Squads", squadRows);
            root.setTag("AiDirector", director);
            NBTTagList zoneRows = new NBTTagList();
            zones.values().forEach(items -> items.forEach(zone -> zoneRows.appendTag(zone.write())));
            root.setTag("SiteZones", zoneRows);
            NBTTagList grants = new NBTTagList();
            siteGrants.values().forEach(grant -> grants.appendTag(grant.write()));
            root.setTag("SiteGrants", grants);
            NBTTagList standingRows = new NBTTagList();
            standings.forEach((key, standing) -> {
                NBTTagCompound row = new NBTTagCompound();
                row.setString("Key", key);
                row.setInteger("Reputation", standing.reputation);
                row.setInteger("Trust", standing.trust);
                row.setInteger("Credits", standing.credits);
                standingRows.appendTag(row);
            });
            root.setTag("Standings", standingRows);
            NBTTagList relationRows = new NBTTagList();
            relations.forEach((key, relation) -> {
                NBTTagCompound row = new NBTTagCompound();
                row.setString("Pair", key);
                row.setString("Relation", relation.name());
                relationRows.appendTag(row);
            });
            root.setTag("Relations", relationRows);
            NBTTagList receiptRows = new NBTTagList();
            receipts.values().forEach(receipt -> receiptRows.appendTag(receipt.write()));
            root.setTag("Receipts", receiptRows);
            NBTTagList operationRows = new NBTTagList();
            operations.values().forEach(operation -> operationRows.appendTag(operation.write()));
            root.setTag("Operations", operationRows);
            NBTTagList notices = new NBTTagList();
            accessEvidence.forEach((operation, evidence) -> notices.appendTag(evidence.write(operation)));
            root.setTag("NoticeActors", notices);
            NBTTagList playerIncidentRows = new NBTTagList();
            playerIncidents.values().forEach(incident -> playerIncidentRows.appendTag(incident.write()));
            root.setTag("PlayerIncidents", playerIncidentRows);
            NBTTagList statusRows = new NBTTagList();
            factionStatuses.forEach((faction, status) -> {
                NBTTagCompound row = new NBTTagCompound();
                row.setString("Faction", faction);
                row.setString("Status", status.name());
                statusRows.appendTag(row);
            });
            root.setTag("FactionStatuses", statusRows);
            NBTTagList incidentRows = new NBTTagList();
            siteIncidents.values().forEach(incident -> incidentRows.appendTag(incident.write()));
            root.setTag("SiteIncidents", incidentRows);
            NBTTagList missionRows = new NBTTagList();
            missions.values().forEach(mission -> missionRows.appendTag(mission.write()));
            root.setTag("MissionContracts", missionRows);
            NBTTagList conflictRows = new NBTTagList();
            rducConflicts.forEach((player, conflict) -> conflictRows.appendTag(conflict.write(player)));
            root.setTag("RducConflicts", conflictRows);
            if (!civilizationPhases.isEmpty()) {
                NBTTagCompound phases = new NBTTagCompound();
                phases.setString("Harvest", civilizationPhases.get("harvest"));
                phases.setLong("HarvestTick", harvestTick);
                phases.setString("Flood", civilizationPhases.get("flood"));
                phases.setLong("FloodRevision", floodRevision);
                root.setTag("CivilizationPhases", phases);
            }
            return root;
        }

        static State read(NBTTagCompound root, int version) {
            if (requireInt(root, "SchemaVersion") != version) {
                throw new IllegalArgumentException("Unsupported military simulation schema version");
            }
            State loaded = new State();
            NBTTagList siteRows = requireList(root, "Sites");
            for (int i = 0; i < siteRows.tagCount(); i++) {
                NBTTagCompound row = siteRows.getCompoundTagAt(i);
                if (row.hasKey("AuthoredTemplate") && !row.hasKey("AuthoredTemplate", 8)) {
                    throw new IllegalArgumentException("Invalid authored template record");
                }
                Site site = new Site(requireUuid(row, "Id"), SiteBounds.read(row),
                        row.getString("Archetype"), row.getString("Owner"), requireInt(row, "Stock"),
                        version == 2 ? SiteCondition.PLACED : SiteCondition.valueOf(row.getString("Condition")),
                        row.getString("AuthoredTemplate"));
                putUnique(loaded.sites, site.id, site);
            }
            if (root.hasKey("Checkpoints")) {
                NBTTagList rows = requireList(root, "Checkpoints");
                if (rows.tagCount() > CheckpointRecord.LIMIT) throw new IllegalArgumentException("Too many checkpoints");
                for (int i = 0; i < rows.tagCount(); i++) {
                    CheckpointRecord row = CheckpointRecord.read(rows.getCompoundTagAt(i));
                    Site site = loaded.sites.get(row.site);
                    if (site == null || site.bounds.dimension != row.dimension || !site.bounds.contains(row.objective)
                            || !site.bounds.contains(row.relay)) {
                        throw new IllegalArgumentException("Checkpoint references a missing or invalid site");
                    }
                    putUnique(loaded.checkpoints, row.site, row);
                }
            }
            loaded.readSiteRecovery(root);
            NBTTagList assetRows = requireList(root, "Assets");
            for (int i = 0; i < assetRows.tagCount(); i++) {
                NBTTagCompound row = assetRows.getCompoundTagAt(i);
                UUID id = requireUuid(row, "Id");
                UUID siteId = requireUuid(row, "Site");
                int dimension = requireInt(row, "Dimension");
                AssetState status = AssetState.valueOf(row.getString("Status"));
                UUID deployment = row.hasKey("DeploymentRevisionMost") || row.hasKey("DeploymentRevisionLeast")
                        ? requireUuid(row, "DeploymentRevision") : null;
                Asset asset = row.hasKey("RegistryId") || row.hasKey("Owner") || row.hasKey("Role")
                        || row.hasKey("OperatorMost") || row.hasKey("OperatorLeast")
                        ? new Asset(id, siteId, dimension, status, row.getString("RegistryId"),
                        row.getString("Owner"), row.getString("Role"), requireUuid(row, "Operator"), deployment)
                        : new Asset(id, siteId, dimension, status, null, null, null, null, deployment);
                if (!loaded.sites.containsKey(asset.siteId)) {
                    throw new IllegalArgumentException("Asset references a missing site " + asset.id);
                }
                putUnique(loaded.assets, asset.id, asset);
            }
            if (root.hasKey("VehicleOrders")) {
                NBTTagList vehicleRows = requireList(root, "VehicleOrders");
                if (vehicleRows.tagCount() > MAX_RECORDS) {
                    throw new IllegalArgumentException("Too many vehicle order records");
                }
                for (int i = 0; i < vehicleRows.tagCount(); i++) {
                    VehicleOrderRecord vehicle = VehicleOrderRecord.read(vehicleRows.getCompoundTagAt(i));
                    Asset asset = loaded.assets.get(vehicle.entity);
                    if (asset == null || asset.owner == null || !loaded.sites.containsKey(asset.siteId)) {
                        throw new IllegalArgumentException("Vehicle order references an unowned or missing asset "
                                + vehicle.entity);
                    }
                    putUnique(loaded.vehicleOrders, vehicle.entity, vehicle);
                }
            }
            Map<UUID, Zone> knownZones = new HashMap<>();
            if (root.hasKey("SiteZones")) {
                NBTTagList rows = requireList(root, "SiteZones");
                for (int i = 0; i < rows.tagCount(); i++) {
                    NBTTagCompound row = rows.getCompoundTagAt(i);
                    UUID siteId = requireUuid(row, "Site");
                    Site site = loaded.sites.get(siteId);
                    if (site == null) throw new IllegalArgumentException("Subzone references missing site");
                    Zone zone = new Zone(siteId, ZoneKind.valueOf(row.getString("Kind")), SiteBounds.read(row));
                    loaded.addZone(site, zone);
                    putUnique(knownZones, zone.id, zone);
                }
            }
            if (root.hasKey("SiteGrants")) {
                NBTTagList grants = requireList(root, "SiteGrants");
                for (int i = 0; i < grants.tagCount(); i++) {
                    NBTTagCompound row = grants.getCompoundTagAt(i);
                    UUID siteId = requireUuid(row, "Site");
                    UUID player = requireUuid(row, "Player");
                    SiteAction action = SiteAction.valueOf(row.getString("Action"));
                    Site site = loaded.sites.get(siteId);
                    UUID zoneId = row.hasKey("ZoneMost") || row.hasKey("ZoneLeast") ? requireUuid(row, "Zone") : null;
                    String owner = FactionIds.requireValid(row.getString("Owner"));
                    if (site == null || !site.owner.equals(owner)) {
                        throw new IllegalArgumentException("Grant references missing site or stale owner " + siteId);
                    }
                    if (zoneId != null && (!knownZones.containsKey(zoneId)
                            || !knownZones.get(zoneId).site.equals(siteId))) {
                        throw new IllegalArgumentException("Grant references an invalid subzone");
                    }
                    putUnique(loaded.siteGrants, grantKey(site, player, action, zoneId),
                            new SiteGrant(siteId, player, owner, action, zoneId));
                }
            }
            NBTTagList standingRows = requireList(root, "Standings");
            for (int i = 0; i < standingRows.tagCount(); i++) {
                NBTTagCompound row = standingRows.getCompoundTagAt(i);
                String key = row.getString("Key");
                int separator = key.indexOf('/');
                if (separator < 0) {
                    throw new IllegalArgumentException("Invalid standing key");
                }
                String normalizedKey = standingKey(UUID.fromString(key.substring(0, separator)),
                        key.substring(separator + 1));
                putUnique(loaded.standings, normalizedKey, new Standing(requireInt(row, "Reputation"),
                        requireInt(row, "Trust"), requireInt(row, "Credits")));
            }
            NBTTagList receiptRows = requireList(root, "Receipts");
            for (int i = 0; i < receiptRows.tagCount(); i++) {
                NBTTagCompound row = receiptRows.getCompoundTagAt(i);
                Receipt receipt = new Receipt(requireUuid(row, "Id"), requireUuid(row, "Player"),
                        requireUuid(row, "Site"), row.getString("Faction"), requireInt(row, "Debit"),
                        requireInt(row, "Reputation"), requireInt(row, "Trust"), requireInt(row, "Credits"));
                if (!loaded.sites.containsKey(receipt.site)
                        || !loaded.standings.containsKey(standingKey(receipt.player, receipt.faction))) {
                    throw new IllegalArgumentException("Orphaned settlement receipt " + receipt.id);
                }
                putUnique(loaded.receipts, receipt.id, receipt);
            }
            NBTTagList relationRows = requireList(root, "Relations");
            for (int i = 0; i < relationRows.tagCount(); i++) {
                NBTTagCompound row = relationRows.getCompoundTagAt(i);
                String key = row.getString("Pair");
                int separator = key.indexOf('|');
                if (separator < 0) {
                    throw new IllegalArgumentException("Invalid relation key");
                }
                String normalizedKey = relationKey(key.substring(0, separator), key.substring(separator + 1));
                putUnique(loaded.relations, normalizedKey, FactionRelation.valueOf(row.getString("Relation")));
            }
            NBTTagList operationRows = requireList(root, "Operations");
            for (int i = 0; i < operationRows.tagCount(); i++) {
                OperationRecord operation = OperationRecord.read(operationRows.getCompoundTagAt(i));
                Site site = loaded.sites.get(operation.site);
                if (site == null || site.bounds.dimension != operation.dimension) {
                    throw new IllegalArgumentException("Operation references an invalid site " + operation.id);
                }
                putUnique(loaded.operations, operation.id, operation);
            }
            if (root.hasKey("NoticeActors")) {
                NBTTagList noticeRows = requireList(root, "NoticeActors");
                if (noticeRows.tagCount() > 256) throw new IllegalArgumentException("Too many access notices");
                for (int i = 0; i < noticeRows.tagCount(); i++) {
                    NBTTagCompound row = noticeRows.getCompoundTagAt(i);
                    UUID operation = requireUuid(row, "Operation");
                    OperationRecord notice = loaded.operations.get(operation);
                    if (notice == null || !"military_access".equals(notice.sourceOwner)) {
                        throw new IllegalArgumentException("Notice references missing access operation");
                    }
                    String faction = row.hasKey("Faction") ? FactionIds.requireValid(row.getString("Faction")) : null;
                    UUID zone = row.hasUniqueId("Zone") ? requireUuid(row, "Zone") : null;
                    boolean permitCanResolve = row.getBoolean("PermitCanResolve");
                    AccessEvidence.State disposition = row.hasKey("Disposition")
                            ? AccessEvidence.State.valueOf(row.getString("Disposition")) : AccessEvidence.State.OPEN;
                    if ((zone != null && (!knownZones.containsKey(zone) || !knownZones.get(zone).site.equals(notice.site)))
                            || (disposition == AccessEvidence.State.PERMITTED && (!permitCanResolve || faction == null))) {
                        throw new IllegalArgumentException("Notice references invalid authority or subzone");
                    }
                    putUnique(loaded.accessEvidence, operation,
                            new AccessEvidence(requireUuid(row, "Actor"), faction, zone, permitCanResolve, disposition));
                }
            }
            if (root.hasKey("PlayerIncidents")) {
                NBTTagList incidentRows = requireList(root, "PlayerIncidents");
                for (int i = 0; i < incidentRows.tagCount(); i++) {
                    PlayerIncident incident = PlayerIncident.read(incidentRows.getCompoundTagAt(i));
                    if (!loaded.sites.containsKey(incident.site)
                            || !loaded.standings.containsKey(standingKey(incident.player, incident.faction))
                            || incident.position != null
                            && !loaded.sites.get(incident.site).bounds.contains(incident.position)) {
                        throw new IllegalArgumentException("Player incident references missing site or standing");
                    }
                    putUnique(loaded.playerIncidents, incident.id, incident);
                }
            }
            if (version >= 3) {
                NBTTagList statusRows = requireList(root, "FactionStatuses");
                for (int i = 0; i < statusRows.tagCount(); i++) {
                    NBTTagCompound row = statusRows.getCompoundTagAt(i);
                    putUnique(loaded.factionStatuses, FactionIds.requireValid(row.getString("Faction")),
                            FactionStatus.valueOf(row.getString("Status")));
                }
                NBTTagList incidentRows = requireList(root, "SiteIncidents");
                for (int i = 0; i < incidentRows.tagCount(); i++) {
                    NBTTagCompound row = incidentRows.getCompoundTagAt(i);
                    SiteIncident incident = new SiteIncident(requireUuid(row, "Id"), requireUuid(row, "Site"),
                            SiteCondition.valueOf(row.getString("Condition")), requireInt(row, "StockLoss"));
                    if (!loaded.sites.containsKey(incident.site)) {
                        throw new IllegalArgumentException("Site incident references a missing site " + incident.id);
                    }
                    putUnique(loaded.siteIncidents, incident.id, incident);
                }
                if (root.hasKey("RducConflicts")) {
                    NBTTagList rows = requireList(root, "RducConflicts");
                    if (rows.tagCount() > MAX_RECORDS) throw new IllegalArgumentException("Too many conflict cases");
                    for (int i = 0; i < rows.tagCount(); i++) {
                        NBTTagCompound row = rows.getCompoundTagAt(i);
                        putUnique(loaded.rducConflicts, requireUuid(row, "Player"), ConflictRecord.read(row));
                    }
                }
                if (root.hasKey("MissionContracts")) {
                    NBTTagList missionRows = requireList(root, "MissionContracts");
                    java.util.Set<UUID> activePlayers = new java.util.HashSet<>();
                    for (int i = 0; i < missionRows.tagCount(); i++) {
                        MissionContract mission = MissionContract.read(missionRows.getCompoundTagAt(i));
                        Receipt receipt = loaded.receipts.get(mission.id);
                        if (!loaded.sites.containsKey(mission.site)
                                || (mission.isOpen() && !activePlayers.add(mission.player))
                                || (mission.phase == MissionContract.Phase.COMPLETED) != (receipt != null)
                                || (receipt != null && !receipt.write().equals(new Receipt(mission.id,
                                mission.player, mission.site, mission.faction, 0, mission.reputation,
                                mission.trust, mission.credits).write()))) {
                            throw new IllegalArgumentException("Invalid mission and receipt relationship " + mission.id);
                        }
                        putUnique(loaded.missions, mission.id, mission);
                    }
                }
                if (root.hasKey("CivilizationPhases")) {
                    NBTTagCompound phases = root.getCompoundTag("CivilizationPhases");
                    String harvest = phases.getString("Harvest");
                    String flood = phases.getString("Flood");
                    if (!validPhase("harvest", harvest) || !validPhase("flood", flood)
                            || !phases.hasKey("HarvestTick", 4) || !phases.hasKey("FloodRevision", 4)
                            || phases.getLong("HarvestTick") < 0 || phases.getLong("FloodRevision") < 0) {
                        throw new IllegalArgumentException("Invalid saved civilization phases");
                    }
                    loaded.civilizationPhases.put("harvest", harvest);
                    loaded.civilizationPhases.put("flood", flood);
                    loaded.harvestTick = phases.getLong("HarvestTick");
                    loaded.floodRevision = phases.getLong("FloodRevision");
                }
            }
            loaded.siteRepairs.forEach((id, repair) -> {
                if (repair.mission == null) return;
                MissionContract mission = loaded.missions.get(repair.mission);
                if (mission == null || !mission.site.equals(id) || !mission.player.equals(repair.operator)
                        || !mission.faction.equals(repair.faction) || !"rpuc_facility_repair".equals(mission.definition)
                        || repair.status == SiteRepair.Status.RESERVED && mission.phase != MissionContract.Phase.INSPECTED) {
                    throw new IllegalArgumentException("Invalid mission repair lease " + repair.mission);
                }
            });
            loaded.readExperience(root);
            if (version >= 3 && root.hasKey("AiDirector")) {
                loaded.readDirector(root.getCompoundTag("AiDirector"));
            }
            loaded.rebuildIndex();
            for (CheckpointRecord checkpoint : loaded.checkpoints.values()) {
                if (!loaded.squads.containsKey(checkpoint.defender) || !loaded.squads.containsKey(checkpoint.challenger)) {
                    throw new IllegalArgumentException("Checkpoint references missing squads");
                }
            }
            return loaded;
        }

        private void readExperience(NBTTagCompound root) {
            if (!root.hasKey("SiteExperience")) return;
            try {
                NBTTagList rows = requireList(root, "SiteExperience");
                if (rows.tagCount() > MAX_LEARNING_SITES) throw new IllegalArgumentException("Too many learning records");
                for (int i = 0; i < rows.tagCount(); i++) {
                    NBTTagCompound row = rows.getCompoundTagAt(i);
                    UUID id = requireUuid(row, "Site");
                    Site site = sites.get(id);
                    FactionExperienceLedger history = FactionExperienceLedger.read(row);
                    if (site == null || !site.owner.equals(history.faction) || !history.receiptsMatch(receipt -> {
                        SiteIncident cause = siteIncidents.get(receipt);
                        return cause != null && cause.site.equals(id) && cause.condition == SiteCondition.DAMAGED;
                    })) throw new IllegalArgumentException("Learning record lacks matching damage receipts");
                    putUnique(experience, id, history);
                }
            } catch (IllegalArgumentException invalid) {
                // Optional policy data can fall back to baseline without losing ownership or receipts.
                experience.clear();
                LOGGER.warn("Rejected saved maintenance policies. Using baseline weights.", invalid);
            }
        }

        private void readSiteRecovery(NBTTagCompound root) {
            if (root.hasKey("SiteSupplies")) {
                NBTTagList supplies = requireList(root, "SiteSupplies");
                for (int i = 0; i < supplies.tagCount(); i++) {
                    NBTTagCompound row = supplies.getCompoundTagAt(i);
                    SiteSupply supply = new SiteSupply(requireUuid(row, "Id"), requireUuid(row, "Site"),
                            requireUuid(row, "Operator"), requireInt(row, "Units"),
                            row.hasUniqueId("Source") ? row.getUniqueId("Source") : null);
                    if (!sites.containsKey(supply.site)) throw new IllegalArgumentException("Orphaned site supply");
                    putUnique(siteSupplies, supply.id, supply);
                }
            }
            if (root.hasKey("SiteRepairs")) {
                NBTTagList repairs = requireList(root, "SiteRepairs");
                for (int i = 0; i < repairs.tagCount(); i++) {
                    NBTTagCompound row = repairs.getCompoundTagAt(i);
                    UUID id = requireUuid(row, "Site");
                    Site site = sites.get(id);
                    SiteRepair repair = SiteRepair.read(row);
                    if (site == null || !"rdp.site.old_factory".equals(site.authoredTemplate)
                            || repair.status == SiteRepair.Status.RESERVED
                            && (!repair.faction.equals(site.owner) || site.condition != SiteCondition.DAMAGED)) {
                        throw new IllegalArgumentException("Invalid authored site repair");
                    }
                    putUnique(siteRepairs, id, repair);
                }
            }
        }

        private void readDirector(NBTTagCompound director) {
            if (requireInt(director, "Version") != 1) {
                throw new IllegalArgumentException("Unsupported AI director save version");
            }
            NBTTagList actorRows = requireList(director, "Actors");
            java.util.Set<UUID> enrollmentReceipts = new java.util.HashSet<>();
            for (int i = 0; i < actorRows.tagCount(); i++) {
                FactionActorRecord actor = FactionActorRecord.read(actorRows.getCompoundTagAt(i));
                Asset asset = assets.get(actor.entity);
                if (asset == null || asset.owner == null || vehicleOrders.containsKey(actor.entity)
                        || !actor.agreesWith(asset.status, asset.dimension)
                        || !enrollmentReceipts.add(actor.provenance.receipt)) {
                    throw new IllegalArgumentException("Invalid actor link or enrollment receipt " + actor.entity);
                }
                putUnique(actors, actor.entity, actor);
            }
            NBTTagList squadRows = requireList(director, "Squads");
            for (int i = 0; i < squadRows.tagCount(); i++) {
                SquadRecord squad = SquadRecord.read(squadRows.getCompoundTagAt(i));
                if (!sites.containsKey(squad.site)) throw new IllegalArgumentException("Missing squad site");
                for (UUID member : squad.members) {
                    Asset asset = assets.get(member);
                    if (!actors.containsKey(member) || asset.status == AssetState.RETIRED
                            || !squad.site.equals(asset.siteId) || !squad.faction.equals(asset.owner)) {
                        throw new IllegalArgumentException("Invalid squad member " + member);
                    }
                    putUnique(actorSquads, member, squad.id);
                }
                putUnique(squads, squad.id, squad);
            }
        }
    }
}
