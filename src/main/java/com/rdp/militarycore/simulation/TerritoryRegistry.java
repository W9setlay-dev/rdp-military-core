package com.rdp.militarycore.simulation;

import com.rdp.militarycore.ai.squad.SquadRecord;
import com.rdp.militarycore.faction.FactionIds;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public final class TerritoryRegistry extends WorldSavedData {
    static final String DATA_NAME = "rdp_military_core_territory";
    private static final int SCHEMA_VERSION = 1;
    private static final int MAX_CLAIMS = 16384;

    enum CaptureResult {
        CREATED, UPDATED, REPLAYED, FULL, INVALID
    }

    private final Map<TerritoryKey, TerritoryClaim> claims = new HashMap<>();
    private final Map<ChunkKey, Map<UUID, TerritoryClaim>> chunkClaims =
            new HashMap<>();
    private transient Integer boundDimension;

    public TerritoryRegistry(String name) {
        super(name);
    }

    static TerritoryRegistry get(WorldServer world) {
        Objects.requireNonNull(world, "world");
        MapStorage storage = world.getPerWorldStorage();
        TerritoryRegistry registry = (TerritoryRegistry) storage.getOrLoadData(
                TerritoryRegistry.class, DATA_NAME);
        if (registry == null) {
            registry = new TerritoryRegistry(DATA_NAME);
            storage.setData(DATA_NAME, registry);
        }
        registry.bindToDimension(world.provider.getDimension());
        return registry;
    }

    String ownerAt(WorldServer world, BlockPos position) {
        requireBoundWorld(world);
        return ownerAt(world.provider.getDimension(), position);
    }

    String ownerAt(int dimension, BlockPos position) {
        Objects.requireNonNull(position, "position");
        Map<UUID, TerritoryClaim> atChunk = chunkClaims.get(new ChunkKey(
                dimension, position.getX() >> 4, position.getZ() >> 4));
        if (atChunk == null || atChunk.isEmpty()) return null;

        String owner = null;
        for (TerritoryClaim claim : atChunk.values()) {
            if (owner == null) owner = claim.owner;
            else if (!owner.equals(claim.owner)) return null;
        }
        return owner;
    }

    boolean allowsAirspace(int dimension, BlockPos position, java.util.function.Predicate<String> allowedOwner) {
        Map<UUID, TerritoryClaim> atChunk = chunkClaims.get(new ChunkKey(
                dimension, position.getX() >> 4, position.getZ() >> 4));
        return atChunk == null || atChunk.values().stream().allMatch(claim -> allowedOwner.test(claim.owner));
    }
    boolean intersectsForeignClaim(SiteBounds bounds, String allowedOwner) {
        for (int x = bounds.min.getX() >> 4; x <= bounds.max.getX() >> 4; x++) {
            for (int z = bounds.min.getZ() >> 4; z <= bounds.max.getZ() >> 4; z++) {
                Map<UUID, TerritoryClaim> claimsAtChunk = chunkClaims.get(new ChunkKey(bounds.dimension, x, z));
                if (claimsAtChunk != null && claimsAtChunk.values().stream()
                        .anyMatch(claim -> !Objects.equals(allowedOwner, claim.owner))) return true;
            }
        }
        return false;
    }

    CaptureResult recordCapture(WorldServer world, SimulationData data, CheckpointRecord checkpoint) {
        requireBoundWorld(world);
        return recordCapture(world.provider.getDimension(), data, checkpoint);
    }

    CaptureResult recordCapture(int dimension, SimulationData data, CheckpointRecord checkpoint) {
        if (data == null || checkpoint == null || checkpoint.handover == null
                || checkpoint.phase.ordinal() < CheckpointRecord.Phase.CAPTURED.ordinal()
                || checkpoint.dimension != dimension) {
            return CaptureResult.INVALID;
        }
        SimulationData.Site site = data.getSite(checkpoint.site);
        SquadRecord challenger = data.getSquad(checkpoint.challenger);
        if (site == null || challenger == null
                || site.bounds.dimension != dimension
                || !site.bounds.contains(checkpoint.objective)
                || !site.owner.equals(challenger.faction)) {
            return CaptureResult.INVALID;
        }

        int minChunkX = site.bounds.min.getX() >> 4;
        int maxChunkX = site.bounds.max.getX() >> 4;
        int minChunkZ = site.bounds.min.getZ() >> 4;
        int maxChunkZ = site.bounds.max.getZ() >> 4;
        Set<TerritoryKey> desiredKeys = new HashSet<>();
        boolean replayed = true;
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                TerritoryKey key = new TerritoryKey(site.id, dimension, chunkX, chunkZ);
                desiredKeys.add(key);
                TerritoryClaim current = claims.get(key);
                if (current == null || !checkpoint.handover.equals(current.receipt)
                        || !site.owner.equals(current.owner)) {
                    replayed = false;
                }
            }
        }
        int currentSiteClaims = 0;
        for (TerritoryKey key : claims.keySet()) {
            if (key.site.equals(site.id)) currentSiteClaims++;
        }
        if (claims.size() - currentSiteClaims + desiredKeys.size() > MAX_CLAIMS) {
            return CaptureResult.FULL;
        }

        if (replayed && currentSiteClaims == desiredKeys.size()) return CaptureResult.REPLAYED;
        boolean created = currentSiteClaims == 0;
        Iterator<TerritoryKey> iterator = claims.keySet().iterator();
        while (iterator.hasNext()) {
            TerritoryKey key = iterator.next();
            if (key.site.equals(site.id) && !desiredKeys.contains(key)) {
                iterator.remove();
                removeFromChunkIndex(key);
            }
        }
        for (TerritoryKey key : desiredKeys) {
            put(new TerritoryClaim(key, site.owner, checkpoint.handover));
        }
        return created ? CaptureResult.CREATED : CaptureResult.UPDATED;
    }

    @Override
    public void readFromNBT(NBTTagCompound root) {
        Objects.requireNonNull(root, "root");
        if (!root.hasKey("SchemaVersion", 3) || root.getInteger("SchemaVersion") != SCHEMA_VERSION) {
            throw new IllegalArgumentException("Unsupported territory registry schema version");
        }
        if (!root.hasKey("ChunkClaims", 9)) {
            throw new IllegalArgumentException("Missing territory chunk claims");
        }
        NBTTagList rows = root.getTagList("ChunkClaims", 10);
        if (rows.tagCount() > MAX_CLAIMS) {
            throw new IllegalArgumentException("Too many territory chunk claims");
        }

        Map<TerritoryKey, TerritoryClaim> loaded = new HashMap<TerritoryKey, TerritoryClaim>();
        for (int index = 0; index < rows.tagCount(); index++) {
            NBTTagCompound row = rows.getCompoundTagAt(index);
            if (!row.hasKey("SiteMost", 4) || !row.hasKey("SiteLeast", 4)
                    || !row.hasKey("ReceiptMost", 4) || !row.hasKey("ReceiptLeast", 4)
                    || !row.hasKey("Dimension", 3) || !row.hasKey("ChunkX", 3)
                    || !row.hasKey("ChunkZ", 3) || !row.hasKey("Owner", 8)) {
                throw new IllegalArgumentException("Invalid territory chunk claim at entry " + index);
            }
            TerritoryKey key = new TerritoryKey(row.getUniqueId("Site"), row.getInteger("Dimension"),
                    row.getInteger("ChunkX"), row.getInteger("ChunkZ"));
            TerritoryClaim claim = new TerritoryClaim(key,
                    FactionIds.requireValid(row.getString("Owner")), row.getUniqueId("Receipt"));
            if (loaded.put(key, claim) != null) {
                throw new IllegalArgumentException("Duplicate territory chunk claim at entry " + index);
            }
        }

        claims.clear();
        chunkClaims.clear();
        for (TerritoryClaim claim : loaded.values()) add(claim);
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound root) {
        Objects.requireNonNull(root, "root");
        root.setInteger("SchemaVersion", SCHEMA_VERSION);
        NBTTagList rows = new NBTTagList();
        List<TerritoryKey> keys = new ArrayList<>(claims.keySet());
        Collections.sort(keys, Comparator
                .comparingInt(TerritoryKey::getDimension)
                .thenComparingInt(TerritoryKey::getChunkX)
                .thenComparingInt(TerritoryKey::getChunkZ)
                .thenComparing(key -> key.site.toString()));
        for (TerritoryKey key : keys) {
            TerritoryClaim claim = claims.get(key);
            NBTTagCompound row = new NBTTagCompound();
            row.setUniqueId("Site", key.site);
            row.setUniqueId("Receipt", claim.receipt);
            row.setInteger("Dimension", key.dimension);
            row.setInteger("ChunkX", key.chunkX);
            row.setInteger("ChunkZ", key.chunkZ);
            row.setString("Owner", claim.owner);
            rows.appendTag(row);
        }
        root.setTag("ChunkClaims", rows);
        return root;
    }

    private void put(TerritoryClaim claim) {
        claims.put(claim.key, claim);
        chunkClaims.computeIfAbsent(new ChunkKey(claim.key.dimension, claim.key.chunkX, claim.key.chunkZ),
                key -> new HashMap<>()).put(claim.key.site, claim);
        markDirty();
    }

    private void add(TerritoryClaim claim) {
        claims.put(claim.key, claim);
        chunkClaims.computeIfAbsent(new ChunkKey(claim.key.dimension, claim.key.chunkX, claim.key.chunkZ),
                key -> new HashMap<UUID, TerritoryClaim>()).put(claim.key.site, claim);
    }

    private void removeFromChunkIndex(TerritoryKey key) {
        ChunkKey chunkKey = new ChunkKey(key.dimension, key.chunkX, key.chunkZ);
        Map<UUID, TerritoryClaim> atChunk = chunkClaims.get(chunkKey);
        if (atChunk == null) return;
        atChunk.remove(key.site);
        if (atChunk.isEmpty()) chunkClaims.remove(chunkKey);
    }

    private void bindToDimension(int dimension) {
        if (boundDimension != null && boundDimension != dimension) {
            throw new IllegalStateException("Territory registry is already bound to another dimension.");
        }
        for (TerritoryKey key : claims.keySet()) {
            if (key.dimension != dimension) {
                throw new IllegalStateException("Territory registry contains a claim for another dimension.");
            }
        }
        boundDimension = dimension;
    }

    private void requireBoundWorld(WorldServer world) {
        Objects.requireNonNull(world, "world");
        int dimension = world.provider.getDimension();
        if (boundDimension == null || boundDimension.intValue() != dimension) {
            throw new IllegalStateException("Load this registry with TerritoryRegistry.get(world) before use.");
        }
    }

    private static final class TerritoryClaim {
        final TerritoryKey key;
        final String owner;
        final UUID receipt;

        TerritoryClaim(TerritoryKey key, String owner, UUID receipt) {
            this.key = Objects.requireNonNull(key, "key");
            this.owner = FactionIds.requireValid(owner);
            this.receipt = Objects.requireNonNull(receipt, "receipt");
        }
    }

    private static final class TerritoryKey {
        final UUID site;
        final int dimension;
        final int chunkX;
        final int chunkZ;

        TerritoryKey(UUID site, int dimension, int chunkX, int chunkZ) {
            this.site = Objects.requireNonNull(site, "site");
            this.dimension = dimension;
            this.chunkX = chunkX;
            this.chunkZ = chunkZ;
        }

        int getDimension() { return dimension; }
        int getChunkX() { return chunkX; }
        int getChunkZ() { return chunkZ; }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof TerritoryKey)) return false;
            TerritoryKey key = (TerritoryKey) other;
            return dimension == key.dimension && chunkX == key.chunkX && chunkZ == key.chunkZ
                    && site.equals(key.site);
        }

        @Override
        public int hashCode() {
            return Objects.hash(site, dimension, chunkX, chunkZ);
        }
    }

    private static final class ChunkKey {
        final int dimension;
        final int chunkX;
        final int chunkZ;

        ChunkKey(int dimension, int chunkX, int chunkZ) {
            this.dimension = dimension;
            this.chunkX = chunkX;
            this.chunkZ = chunkZ;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof ChunkKey)) return false;
            ChunkKey key = (ChunkKey) other;
            return dimension == key.dimension && chunkX == key.chunkX && chunkZ == key.chunkZ;
        }

        @Override
        public int hashCode() {
            return Objects.hash(dimension, chunkX, chunkZ);
        }
    }
}
