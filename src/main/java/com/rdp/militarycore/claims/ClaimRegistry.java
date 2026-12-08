package com.rdp.militarycore.claims;

import com.rdp.militarycore.faction.FactionIds;
import com.rdp.militarycore.simulation.SiteBounds;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraft.util.math.BlockPos;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public final class ClaimRegistry extends WorldSavedData {
    public static final String DATA_NAME = "rdp_military_core_claims";
    private static final int SCHEMA_VERSION = 1;
    private static final String VERSION_KEY = "SchemaVersion";
    private static final String BLOCKS_KEY = "BlockClaims";
    private static final String ENTITIES_KEY = "EntityClaims";

    private final Map<BlockClaimKey, String> blockClaims = new HashMap<BlockClaimKey, String>();
    private final Map<EntityClaimKey, String> entityClaims = new HashMap<EntityClaimKey, String>();
    private transient Integer boundDimension;

    public ClaimRegistry(String name) {
        super(name);
    }

    public static ClaimRegistry get(WorldServer world) {
        Objects.requireNonNull(world, "world");
        MapStorage storage = world.getPerWorldStorage();
        ClaimRegistry registry = (ClaimRegistry) storage.getOrLoadData(ClaimRegistry.class, DATA_NAME);
        if (registry == null) {
            registry = new ClaimRegistry(DATA_NAME);
            storage.setData(DATA_NAME, registry);
        }
        registry.bindToDimension(world.provider.getDimension());
        return registry;
    }

    public void claimBlock(WorldServer world, BlockPos position, String factionId) {
        requireBoundWorld(world);
        putBlockClaim(new BlockClaimKey(world.provider.getDimension(),
                Objects.requireNonNull(position, "position")), factionId);
    }

    public boolean releaseBlock(WorldServer world, BlockPos position) {
        requireBoundWorld(world);
        boolean removed = blockClaims.remove(new BlockClaimKey(world.provider.getDimension(),
                Objects.requireNonNull(position, "position"))) != null;
        if (removed) {
            markDirty();
        }
        return removed;
    }

    public String getBlockOwner(int dimension, BlockPos position) {
        return blockClaims.get(new BlockClaimKey(dimension, Objects.requireNonNull(position, "position")));
    }

    public boolean intersects(SiteBounds bounds) {
        return intersectsForeignClaim(bounds, null);
    }

    /** Detects a block claim in the area whose faction differs from the explicitly allowed owner. */
    public boolean intersectsForeignClaim(SiteBounds bounds, String allowedOwner) {
        return blockClaims.entrySet().stream().anyMatch(claim -> claim.getKey().dimension == bounds.dimension
                && bounds.contains(claim.getKey().position) && !Objects.equals(allowedOwner, claim.getValue()));
    }

    public int countBlockClaims(int dimension, String factionId) {
        String validFactionId = FactionIds.requireValid(factionId);
        int count = 0;
        for (Map.Entry<BlockClaimKey, String> claim : blockClaims.entrySet()) {
            if (claim.getKey().dimension == dimension && validFactionId.equals(claim.getValue())) {
                count++;
            }
        }
        return count;
    }

    public void claimEntity(WorldServer world, Entity entity, String factionId) {
        requireBoundWorld(world);
        Objects.requireNonNull(entity, "entity");
        if (entity.world != world) {
            throw new IllegalArgumentException("Entity must belong to the supplied server world.");
        }
        putEntityClaim(new EntityClaimKey(world.provider.getDimension(), entity.getUniqueID()), factionId);
    }

    public void claimEntity(WorldServer world, UUID entityId, String factionId) {
        requireBoundWorld(world);
        putEntityClaim(new EntityClaimKey(world.provider.getDimension(),
                Objects.requireNonNull(entityId, "entityId")), factionId);
    }

    public boolean releaseEntity(WorldServer world, UUID entityId) {
        requireBoundWorld(world);
        boolean removed = entityClaims.remove(new EntityClaimKey(world.provider.getDimension(),
                Objects.requireNonNull(entityId, "entityId"))) != null;
        if (removed) {
            markDirty();
        }
        return removed;
    }

    public String getEntityOwner(int dimension, UUID entityId) {
        return entityClaims.get(new EntityClaimKey(dimension, Objects.requireNonNull(entityId, "entityId")));
    }

    public int countEntityClaims(int dimension, String factionId) {
        String validFactionId = FactionIds.requireValid(factionId);
        int count = 0;
        for (Map.Entry<EntityClaimKey, String> claim : entityClaims.entrySet()) {
            if (claim.getKey().dimension == dimension && validFactionId.equals(claim.getValue())) {
                count++;
            }
        }
        return count;
    }

    @Override
    public void readFromNBT(NBTTagCompound compound) {
        Objects.requireNonNull(compound, "compound");
        if (compound.hasKey(VERSION_KEY) && compound.getInteger(VERSION_KEY) != SCHEMA_VERSION) {
            throw new IllegalArgumentException("Unsupported claim registry schema version: "
                    + compound.getInteger(VERSION_KEY));
        }

        Map<BlockClaimKey, String> loadedBlocks = new HashMap<BlockClaimKey, String>();
        Map<EntityClaimKey, String> loadedEntities = new HashMap<EntityClaimKey, String>();
        readBlockClaims(compound, loadedBlocks);
        readEntityClaims(compound, loadedEntities);

        blockClaims.clear();
        blockClaims.putAll(loadedBlocks);
        entityClaims.clear();
        entityClaims.putAll(loadedEntities);
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound compound) {
        Objects.requireNonNull(compound, "compound");
        compound.setInteger(VERSION_KEY, SCHEMA_VERSION);

        NBTTagList blocks = new NBTTagList();
        List<BlockClaimKey> sortedBlocks = new ArrayList<BlockClaimKey>(blockClaims.keySet());
        Collections.sort(sortedBlocks, Comparator
                .comparingInt(BlockClaimKey::getDimension)
                .thenComparingInt(key -> key.position.getX())
                .thenComparingInt(key -> key.position.getY())
                .thenComparingInt(key -> key.position.getZ()));
        for (BlockClaimKey key : sortedBlocks) {
            NBTTagCompound entry = new NBTTagCompound();
            entry.setInteger("Dimension", key.dimension);
            entry.setInteger("X", key.position.getX());
            entry.setInteger("Y", key.position.getY());
            entry.setInteger("Z", key.position.getZ());
            entry.setString("FactionId", blockClaims.get(key));
            blocks.appendTag(entry);
        }
        compound.setTag(BLOCKS_KEY, blocks);

        NBTTagList entities = new NBTTagList();
        List<EntityClaimKey> sortedEntities = new ArrayList<EntityClaimKey>(entityClaims.keySet());
        Collections.sort(sortedEntities, Comparator
                .comparingInt(EntityClaimKey::getDimension)
                .thenComparing(key -> key.entityId.toString()));
        for (EntityClaimKey key : sortedEntities) {
            NBTTagCompound entry = new NBTTagCompound();
            entry.setInteger("Dimension", key.dimension);
            entry.setLong("EntityUUIDMost", key.entityId.getMostSignificantBits());
            entry.setLong("EntityUUIDLeast", key.entityId.getLeastSignificantBits());
            entry.setString("FactionId", entityClaims.get(key));
            entities.appendTag(entry);
        }
        compound.setTag(ENTITIES_KEY, entities);
        return compound;
    }

    void putBlockClaim(BlockClaimKey key, String factionId) {
        blockClaims.put(Objects.requireNonNull(key, "key"), FactionIds.requireValid(factionId));
        markDirty();
    }

    void putEntityClaim(EntityClaimKey key, String factionId) {
        entityClaims.put(Objects.requireNonNull(key, "key"), FactionIds.requireValid(factionId));
        markDirty();
    }

    private void bindToDimension(int dimension) {
        if (boundDimension != null && boundDimension.intValue() != dimension) {
            throw new IllegalStateException("Claim registry is already bound to another dimension.");
        }
        boundDimension = dimension;
    }

    private void requireBoundWorld(WorldServer world) {
        Objects.requireNonNull(world, "world");
        int dimension = world.provider.getDimension();
        if (boundDimension == null || boundDimension.intValue() != dimension) {
            throw new IllegalStateException("Load this registry with ClaimRegistry.get(world) before mutation.");
        }
    }

    private static void readBlockClaims(NBTTagCompound root, Map<BlockClaimKey, String> output) {
        NBTTagList list = getList(root, BLOCKS_KEY);
        for (int index = 0; index < list.tagCount(); index++) {
            NBTTagCompound entry = list.getCompoundTagAt(index);
            requireInteger(entry, "Dimension");
            requireInteger(entry, "X");
            requireInteger(entry, "Y");
            requireInteger(entry, "Z");
            String factionId = FactionIds.requireValid(requireString(entry, "FactionId"));
            BlockClaimKey key = new BlockClaimKey(entry.getInteger("Dimension"),
                    new BlockPos(entry.getInteger("X"), entry.getInteger("Y"), entry.getInteger("Z")));
            if (output.put(key, factionId) != null) {
                throw new IllegalArgumentException("Duplicate block claim at NBT entry " + index + ".");
            }
        }
    }

    private static void readEntityClaims(NBTTagCompound root, Map<EntityClaimKey, String> output) {
        NBTTagList list = getList(root, ENTITIES_KEY);
        for (int index = 0; index < list.tagCount(); index++) {
            NBTTagCompound entry = list.getCompoundTagAt(index);
            requireInteger(entry, "Dimension");
            requireLong(entry, "EntityUUIDMost");
            requireLong(entry, "EntityUUIDLeast");
            String factionId = FactionIds.requireValid(requireString(entry, "FactionId"));
            UUID entityId = new UUID(entry.getLong("EntityUUIDMost"), entry.getLong("EntityUUIDLeast"));
            EntityClaimKey key = new EntityClaimKey(entry.getInteger("Dimension"), entityId);
            if (output.put(key, factionId) != null) {
                throw new IllegalArgumentException("Duplicate entity claim at NBT entry " + index + ".");
            }
        }
    }

    private static NBTTagList getList(NBTTagCompound root, String key) {
        if (!root.hasKey(key)) {
            return new NBTTagList();
        }
        if (!root.hasKey(key, 9)) {
            throw new IllegalArgumentException("Claim registry tag " + key + " must be an NBT list.");
        }
        return root.getTagList(key, 10);
    }

    private static String requireString(NBTTagCompound compound, String key) {
        if (!compound.hasKey(key, 8)) {
            throw new IllegalArgumentException("Claim entry is missing string tag " + key + ".");
        }
        return compound.getString(key);
    }

    private static void requireInteger(NBTTagCompound compound, String key) {
        if (!compound.hasKey(key, 3)) {
            throw new IllegalArgumentException("Claim entry is missing integer tag " + key + ".");
        }
    }

    private static void requireLong(NBTTagCompound compound, String key) {
        if (!compound.hasKey(key, 4)) {
            throw new IllegalArgumentException("Claim entry is missing long tag " + key + ".");
        }
    }

    static final class BlockClaimKey {
        private final int dimension;
        private final BlockPos position;

        BlockClaimKey(int dimension, BlockPos position) {
            this.dimension = dimension;
            this.position = Objects.requireNonNull(position, "position");
        }

        int getDimension() {
            return dimension;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof BlockClaimKey)) {
                return false;
            }
            BlockClaimKey key = (BlockClaimKey) other;
            return dimension == key.dimension && position.equals(key.position);
        }

        @Override
        public int hashCode() {
            return 31 * dimension + position.hashCode();
        }
    }

    static final class EntityClaimKey {
        private final int dimension;
        private final UUID entityId;

        EntityClaimKey(int dimension, UUID entityId) {
            this.dimension = dimension;
            this.entityId = Objects.requireNonNull(entityId, "entityId");
        }

        int getDimension() {
            return dimension;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof EntityClaimKey)) {
                return false;
            }
            EntityClaimKey key = (EntityClaimKey) other;
            return dimension == key.dimension && entityId.equals(key.entityId);
        }

        @Override
        public int hashCode() {
            return 31 * dimension + entityId.hashCode();
        }
    }
}
