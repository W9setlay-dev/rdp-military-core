package com.rdp.militarycore.simulation;

import com.rdp.militarycore.faction.FactionIds;
import com.rdp.militarycore.config.ConfigSnapshot;
import com.rdp.militarycore.faction.FactionRelation;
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

/**
 * Save-scoped ownership and transaction records. Access is confined to the owning server
 * thread. Multi-record changes publish only after the durable snapshot is replaced.
 */
public final class SimulationData {
    private static final Logger LOGGER = LogManager.getLogger("rdp_military_simulation");
    private static final int VERSION = 3;
    private static final int MAX_RECORDS = 16_384;

    public enum AssetState { RESERVED, ACTIVE, UNLOADED, RETIRED }
    public enum Registration { CREATED, REPLAYED, CONFLICT }
    public enum Completion { APPLIED, REPLAYED, INSUFFICIENT_STOCK }
    public enum SiteCondition { PLACED, DAMAGED, CONTESTED, EVACUATED, ABANDONED, CAPTURED, RESTORED, DESTROYED }
    public enum FactionStatus { ACTIVE, DEGRADED, FRAGMENTED, REMNANT, EXTINCT }

    public boolean canUseSite(UUID siteId) {
        Site site = state.sites.get(siteId);
        return site != null && canOperate(site);
    }

    private final DurableSimulationFile file;
    private final Thread owner = Thread.currentThread();
    private State state = new State();
    private String readError;
    private boolean migrationRequired;

    SimulationData(DurableSimulationFile file) {
        this.file = file;
        try {
            NBTTagCompound saved = file.read();
            if (saved == null) {
                saved = file.readLegacy();
                migrationRequired = saved != null;
            }
            if (saved != null) {
                state = State.read(saved, migrationRequired ? 2 : VERSION);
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

    private static boolean validPhase(String phenomenon, String phase) {
        return "harvest".equals(phenomenon)
                ? phase.matches("DORMANT|INITIAL_OCCLUSION|DISSONANCE|HARVEST_WINDOW|AFTERMATH")
                : "flood".equals(phenomenon)
                && phase.matches("DORMANT|OMEN|CONVERGENCE|INUNDATION|TRANSCENDENCE|AFTERMATH");
    }

    /** Leaves the original V2 snapshot in place for rollback. */
    public boolean applyMigration() throws IOException {
        requireOwner();
        if (!migrationRequired) {
            return false;
        }
        commit(new State(state), false);
        migrationRequired = false;
        return true;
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
            return prior.bounds.overlaps(site.bounds) && prior.bounds.min.equals(site.bounds.min)
                    && prior.bounds.max.equals(site.bounds.max) && prior.archetype.equals(site.archetype)
                    ? Registration.REPLAYED : Registration.CONFLICT;
        }
        if (state.overlaps(site.bounds)) {
            return Registration.CONFLICT;
        }
        State next = new State(state);
        next.sites.put(site.id, site);
        commit(next, true);
        return Registration.CREATED;
    }

    public Asset getAsset(UUID entityId) {
        return state.assets.get(entityId);
    }

    public boolean reserveAsset(UUID entityId, UUID siteId, int dimension) throws IOException {
        requireWritable();
        Asset prior = state.assets.get(entityId);
        if (prior != null) {
            if (!prior.siteId.equals(siteId) || prior.dimension != dimension) {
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
        next.assets.put(entityId, new Asset(entityId, siteId, dimension, AssetState.RESERVED));
        commit(next, false);
        return true;
    }

    public boolean observeAsset(UUID id, int dimension, AssetState observation) throws IOException {
        requireWritable();
        if (observation == AssetState.RESERVED) {
            throw new IllegalArgumentException("Reservation requires reserveAsset");
        }
        Asset prior = state.assets.get(id);
        if (prior == null || (prior.status == observation && prior.dimension == dimension)
                || prior.status == AssetState.RETIRED
                || (observation == AssetState.UNLOADED && (prior.status != AssetState.ACTIVE
                || prior.dimension != dimension))) {
            return false;
        }
        State next = new State(state);
        next.assets.put(id, new Asset(id, prior.siteId, dimension, observation));
        commit(next, false);
        return true;
    }

    public boolean transferSite(UUID siteId, String expectedOwner, String nextOwner, long now) throws IOException {
        requireWritable();
        Site site = requireSite(siteId);
        FactionIds.requireValid(nextOwner);
        if (!site.owner.equals(expectedOwner)) {
            return false;
        }
        if (site.owner.equals(nextOwner)) {
            return true;
        }
        State next = new State(state);
        next.sites.put(siteId, new Site(site.id, site.bounds, site.archetype, nextOwner, site.stock, site.condition));
        invalidateSiteWork(next, changed -> changed.id.equals(siteId), now, "ownership_changed");
        commit(next, true);
        LOGGER.info("Transferred site {} in dimension {} from {} to {}", site.id, site.bounds.dimension,
                expectedOwner, nextOwner);
        return true;
    }

    public Standing getStanding(UUID player, String faction) {
        return state.standings.getOrDefault(standingKey(player, faction), Standing.INITIAL);
    }

    public FactionRelation getRelation(String first, String second) {
        return getRelation(first, second, FactionRelation.NEUTRAL);
    }

    public FactionRelation getRelation(String first, String second, FactionRelation fallback) {
        String pair = relationKey(first, second);
        if (first.equals(second)) {
            return FactionRelation.ALLIED;
        }
        return state.relations.getOrDefault(pair, fallback);
    }

    public OperationRecord getOperation(UUID operationId) {
        return state.operations.get(operationId);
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
        if (getFactionStatus(faction) != expected || expected == status) {
            return false;
        }
        State next = new State(state);
        next.factionStatuses.put(faction, status);
        if (status == FactionStatus.EXTINCT) {
            invalidateSiteWork(next, site -> faction.equals(site.owner), now, "faction_extinct");
        }
        commit(next, false);
        LOGGER.info("Military faction {} transitioned from {} to {}", faction, expected, status);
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
        next.sites.put(siteId, new Site(site.id, site.bounds, site.archetype, site.owner,
                Math.max(0, site.stock - stockLoss), condition));
        next.siteIncidents.put(receipt, incident);
        if (!hasOperatingCondition(condition)) {
            invalidateSiteWork(next, changed -> changed.id.equals(siteId), now, "site_unavailable");
        }
        commit(next, true);
        LOGGER.info("Applied military site incident {} to {} in dimension {} ({})",
                receipt, siteId, site.bounds.dimension, condition);
        return true;
    }

    private static void invalidateSiteWork(State next, java.util.function.Predicate<Site> affected, long now,
                                           String reason) {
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
        String pair = relationKey(first, second);
        Objects.requireNonNull(relation, "relation");
        if (first.equals(second)) {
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
        if (rules == null || facility == null || !MissionContract.supports(rules) || !canOperate(site)
                || !site.owner.equals("rdp:" + rules.owner) || !rules.siteCategories.contains(facility.category)
                || getStanding(player, site.owner).reputation < rules.minimumReputation) {
            return false;
        }
        return state.missions.values().stream().noneMatch(mission -> mission.player.equals(player)
                && ((mission.isOpen() && now < mission.deadline)
                || (mission.phase == MissionContract.Phase.COMPLETED && mission.site.equals(site.id)
                && mission.definition.equals(definition) && now - mission.changedAt < mission.cooldown)));
    }

    public MissionContract acceptMission(UUID player, UUID siteId, ConfigSnapshot config, String definition, long now)
            throws IOException {
        requireWritable();
        Site site = requireSite(siteId);
        if (!offersMission(player, site, config, definition, now)) {
            throw new IllegalArgumentException("Mission is unavailable at this site");
        }
        State next = new State(state);
        MissionContract expired = currentMission(player);
        if (expired != null) {
            next.missions.put(expired.id, expired.advance(MissionContract.Phase.EXPIRED, now));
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
            throw new IllegalArgumentException("No active mission");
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
                && ((action == MissionContract.Phase.INSPECTED && mission.phase == MissionContract.Phase.ACCEPTED)
                || (action == MissionContract.Phase.COMPLETED && mission.phase == MissionContract.Phase.INSPECTED))) {
            nextPhase = action;
        } else {
            throw new IllegalArgumentException("Visit the assigned site and complete the current objective");
        }
        State next = new State(state);
        MissionContract moved = mission.advance(nextPhase, now);
        next.missions.put(mission.id, moved);
        if (nextPhase == MissionContract.Phase.COMPLETED) {
            applySettlement(next, site, new Receipt(mission.id, player, site.id, site.owner, 0,
                    mission.reputation, mission.trust, mission.credits));
        }
        commit(next, false);
        LOGGER.info("Military mission {} at site {} moved from {} to {}", mission.id, site.id, mission.phase, nextPhase);
        return moved;
    }

    /** Completes one server-validated contract. The supplied UUID identifies its instance. */
    public Completion completeContract(UUID contract, UUID player, UUID siteId, String faction,
                                       int stockDebit, int reputation, int trust, int credits) throws IOException {
        requireWritable();
        Receipt receipt = new Receipt(contract, player, siteId, faction, stockDebit, reputation, trust, credits);
        Receipt prior = state.receipts.get(contract);
        if (prior != null) {
            if (!prior.write().equals(receipt.write())) {
                throw new IllegalArgumentException("Contract receipt conflicts with the completed instance");
            }
            return Completion.REPLAYED;
        }
        Site site = requireSite(siteId);
        if (!site.owner.equals(faction) || !canOperate(site)) {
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
            next.sites.put(site.id, new Site(site.id, site.bounds, site.archetype, site.owner,
                    site.stock - receipt.debit, site.condition));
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
            throw new IOException("Apply the Military V2 save migration before changing simulation state");
        }
    }

    private void requireOwner() throws IOException {
        if (Thread.currentThread() != owner) {
            throw new IllegalStateException("Military simulation mutations require the owning server thread");
        }
        if (readError != null) {
            throw new IOException(readError);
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
        FactionIds.requireValid(first);
        FactionIds.requireValid(second);
        return first.compareTo(second) <= 0 ? first + "|" + second : second + "|" + first;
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

        public Site(UUID id, SiteBounds bounds, String archetype, String owner, int stock) {
            this(id, bounds, archetype, owner, stock, SiteCondition.PLACED);
        }

        private Site(UUID id, SiteBounds bounds, String archetype, String owner, int stock, SiteCondition condition) {
            this.id = Objects.requireNonNull(id, "id");
            this.bounds = Objects.requireNonNull(bounds, "bounds");
            if (!archetype.matches("[a-z][a-z0-9_]{0,63}") || stock < 0) {
                throw new IllegalArgumentException("Invalid site archetype or stock");
            }
            this.archetype = archetype;
            this.owner = FactionIds.requireValid(owner);
            this.stock = stock;
            this.condition = Objects.requireNonNull(condition, "condition");
        }

        private NBTTagCompound write() {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setUniqueId("Id", id);
            bounds.write(tag);
            tag.setString("Archetype", archetype);
            tag.setString("Owner", owner);
            tag.setInteger("Stock", stock);
            tag.setString("Condition", condition.name());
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

        private Asset(UUID id, UUID siteId, int dimension, AssetState status) {
            this.id = Objects.requireNonNull(id, "id");
            this.siteId = siteId;
            this.dimension = dimension;
            this.status = status;
        }

        private NBTTagCompound write() {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setUniqueId("Id", id);
            tag.setUniqueId("Site", siteId);
            tag.setInteger("Dimension", dimension);
            tag.setString("Status", status.name());
            return tag;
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
        final Map<String, Standing> standings = new TreeMap<>();
        final Map<String, FactionRelation> relations = new TreeMap<>();
        final Map<UUID, Receipt> receipts = new TreeMap<>();
        final Map<UUID, OperationRecord> operations = new TreeMap<>();
        final Map<String, FactionStatus> factionStatuses = new TreeMap<>();
        final Map<UUID, SiteIncident> siteIncidents = new TreeMap<>();
        final Map<UUID, MissionContract> missions = new TreeMap<>();
        final Map<String, String> civilizationPhases = new TreeMap<>();
        long harvestTick;
        long floodRevision;
        Map<Integer, Map<Long, List<Site>>> siteIndex = new HashMap<>();

        State() { }

        State(State old) {
            sites.putAll(old.sites);
            assets.putAll(old.assets);
            standings.putAll(old.standings);
            relations.putAll(old.relations);
            receipts.putAll(old.receipts);
            operations.putAll(old.operations);
            factionStatuses.putAll(old.factionStatuses);
            siteIncidents.putAll(old.siteIncidents);
            missions.putAll(old.missions);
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
            if (sites.size() > MAX_RECORDS || assets.size() > MAX_RECORDS
                    || standings.size() > MAX_RECORDS || receipts.size() > MAX_RECORDS
                    || relations.size() > MAX_RECORDS || operations.size() > MAX_RECORDS
                    || factionStatuses.size() > MAX_RECORDS || siteIncidents.size() > MAX_RECORDS
                    || missions.size() > MAX_RECORDS) {
                throw new IOException("Military simulation record limit reached");
            }
            NBTTagCompound root = new NBTTagCompound();
            root.setInteger("SchemaVersion", VERSION);
            NBTTagList siteRows = new NBTTagList();
            sites.values().forEach(site -> siteRows.appendTag(site.write()));
            root.setTag("Sites", siteRows);
            NBTTagList assetRows = new NBTTagList();
            assets.values().forEach(asset -> assetRows.appendTag(asset.write()));
            root.setTag("Assets", assetRows);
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
                Site site = new Site(requireUuid(row, "Id"), SiteBounds.read(row),
                        row.getString("Archetype"), row.getString("Owner"), requireInt(row, "Stock"),
                        version == 2 ? SiteCondition.PLACED : SiteCondition.valueOf(row.getString("Condition")));
                putUnique(loaded.sites, site.id, site);
            }
            NBTTagList assetRows = requireList(root, "Assets");
            for (int i = 0; i < assetRows.tagCount(); i++) {
                NBTTagCompound row = assetRows.getCompoundTagAt(i);
                Asset asset = new Asset(requireUuid(row, "Id"), requireUuid(row, "Site"),
                        requireInt(row, "Dimension"), AssetState.valueOf(row.getString("Status")));
                if (!loaded.sites.containsKey(asset.siteId)) {
                    throw new IllegalArgumentException("Asset references a missing site " + asset.id);
                }
                putUnique(loaded.assets, asset.id, asset);
            }
            NBTTagList standingRows = requireList(root, "Standings");
            for (int i = 0; i < standingRows.tagCount(); i++) {
                NBTTagCompound row = standingRows.getCompoundTagAt(i);
                String key = row.getString("Key");
                int separator = key.indexOf('/');
                if (separator < 0 || !key.equals(standingKey(UUID.fromString(key.substring(0, separator)),
                        key.substring(separator + 1)))) {
                    throw new IllegalArgumentException("Invalid standing key");
                }
                putUnique(loaded.standings, key, new Standing(requireInt(row, "Reputation"),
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
                if (separator < 0 || !key.equals(relationKey(key.substring(0, separator),
                        key.substring(separator + 1)))) {
                    throw new IllegalArgumentException("Invalid relation key");
                }
                putUnique(loaded.relations, key, FactionRelation.valueOf(row.getString("Relation")));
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
            if (version == VERSION) {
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
            loaded.rebuildIndex();
            return loaded;
        }
    }
}
