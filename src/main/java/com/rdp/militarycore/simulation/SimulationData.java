package com.rdp.militarycore.simulation;

import com.rdp.militarycore.faction.FactionIds;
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
    private static final int VERSION = 2;
    private static final int MAX_RECORDS = 16_384;

    public enum AssetState { RESERVED, ACTIVE, UNLOADED, RETIRED }
    public enum Registration { CREATED, REPLAYED, CONFLICT }
    public enum Completion { APPLIED, REPLAYED, INSUFFICIENT_STOCK }

    private final DurableSimulationFile file;
    private final Thread owner = Thread.currentThread();
    private State state = new State();
    private String readError;

    SimulationData(DurableSimulationFile file) {
        this.file = file;
        try {
            NBTTagCompound saved = file.read();
            if (saved != null) {
                state = State.read(saved);
            }
        } catch (IOException | RuntimeException error) {
            readError = "Military simulation data could not be read from " + file;
            LOGGER.error(readError, error);
        }
    }

    public String getReadError() {
        return readError;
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

    List<Asset> getActiveAssets(int dimension) {
        List<Asset> active = new ArrayList<>();
        for (Asset asset : state.assets.values()) {
            if (asset.dimension == dimension && asset.status == AssetState.ACTIVE) {
                active.add(asset);
            }
        }
        return active;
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
                || (observation != AssetState.ACTIVE && (prior.status != AssetState.ACTIVE
                || prior.dimension != dimension))) {
            return false;
        }
        State next = new State(state);
        next.assets.put(id, new Asset(id, prior.siteId, dimension, observation));
        commit(next, false);
        return true;
    }

    public boolean transferSite(UUID siteId, String expectedOwner, String nextOwner) throws IOException {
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
        next.sites.put(siteId, new Site(site.id, site.bounds, site.archetype, nextOwner, site.stock));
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

    /** Returns the first admission for this source and template, including after reload. */
    public OperationRecord admitOperation(OperationRecord proposed) throws IOException {
        requireWritable();
        OperationRecord prior = getOperation(proposed.id);
        if (prior != null) {
            return prior;
        }
        if (proposed.phase != OperationRecord.Phase.PROPOSED
                || requireSite(proposed.site).bounds.dimension != proposed.dimension) {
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

    /** Completes one server-validated contract. The supplied UUID identifies its instance. */
    public Completion completeContract(UUID contract, UUID player, UUID siteId, String faction,
                                       int stockDebit, int reputation, int trust, int credits) throws IOException {
        requireWritable();
        String key = standingKey(player, faction);
        Receipt receipt = new Receipt(contract, player, siteId, faction, stockDebit, reputation, trust, credits);
        Receipt prior = state.receipts.get(contract);
        if (prior != null) {
            if (!prior.write().equals(receipt.write())) {
                throw new IllegalArgumentException("Contract receipt conflicts with the completed instance");
            }
            return Completion.REPLAYED;
        }
        Site site = requireSite(siteId);
        if (!site.owner.equals(faction)) {
            throw new IllegalArgumentException("Contract issuer no longer owns the site");
        }
        if (site.stock < stockDebit) {
            return Completion.INSUFFICIENT_STOCK;
        }
        Standing old = getStanding(player, faction);
        State next = new State(state);
        next.sites.put(siteId, new Site(site.id, site.bounds, site.archetype, site.owner, site.stock - stockDebit));
        next.standings.put(key, new Standing(clamp(old.reputation + reputation), clamp(old.trust + trust),
                Math.addExact(old.credits, credits)));
        next.receipts.put(contract, receipt);
        commit(next, true);
        LOGGER.info("Settled contract {} for player {} at site {} in dimension {}", contract, player,
                siteId, site.bounds.dimension);
        return Completion.APPLIED;
    }

    private void requireWritable() throws IOException {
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

        public Site(UUID id, SiteBounds bounds, String archetype, String owner, int stock) {
            this.id = Objects.requireNonNull(id, "id");
            this.bounds = Objects.requireNonNull(bounds, "bounds");
            if (!archetype.matches("[a-z][a-z0-9_]{0,63}") || stock < 0) {
                throw new IllegalArgumentException("Invalid site archetype or stock");
            }
            this.archetype = archetype;
            this.owner = FactionIds.requireValid(owner);
            this.stock = stock;
        }

        private NBTTagCompound write() {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setUniqueId("Id", id);
            bounds.write(tag);
            tag.setString("Archetype", archetype);
            tag.setString("Owner", owner);
            tag.setInteger("Stock", stock);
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
        Map<Integer, Map<Long, List<Site>>> siteIndex = new HashMap<>();

        State() { }

        State(State old) {
            sites.putAll(old.sites);
            assets.putAll(old.assets);
            standings.putAll(old.standings);
            relations.putAll(old.relations);
            receipts.putAll(old.receipts);
            operations.putAll(old.operations);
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
                    || relations.size() > MAX_RECORDS || operations.size() > MAX_RECORDS) {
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
            return root;
        }

        static State read(NBTTagCompound root) {
            if (requireInt(root, "SchemaVersion") != VERSION) {
                throw new IllegalArgumentException("Unsupported military simulation schema version");
            }
            State loaded = new State();
            NBTTagList siteRows = requireList(root, "Sites");
            for (int i = 0; i < siteRows.tagCount(); i++) {
                NBTTagCompound row = siteRows.getCompoundTagAt(i);
                Site site = new Site(requireUuid(row, "Id"), SiteBounds.read(row),
                        row.getString("Archetype"), row.getString("Owner"), requireInt(row, "Stock"));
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
            loaded.rebuildIndex();
            return loaded;
        }
    }
}
