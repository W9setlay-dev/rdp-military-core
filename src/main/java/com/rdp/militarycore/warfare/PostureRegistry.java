package com.rdp.militarycore.warfare;

import com.rdp.militarycore.faction.FactionIds;
import net.minecraft.nbt.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.*;
import java.util.*;

/** Per-dimension construction receipts and commander orders; no entity absence implies death. */
public final class PostureRegistry extends com.rdp.militarycore.persistence.ValidatedSavedData {
    private static final String NAME = "rdp_military_postures";
    public enum Defense { GREEN, YELLOW, RED, BLACK }
    public enum State { PREPARED, DIGGING, COMMITTED, DAMAGED, ROLLED_BACK, RECONCILE_NEEDED }
    private final Map<UUID, NBTTagCompound> trenches = new LinkedHashMap<>();
    private final Map<UUID, Defense> sites = new LinkedHashMap<>();
    public PostureRegistry(String name) { super(name); }
    public static PostureRegistry get(WorldServer world) {
        if (world.isRemote || !world.getMinecraftServer().isCallingFromMinecraftThread()) throw new IllegalStateException("Posture access requires server thread");
        return load(world, PostureRegistry.class, NAME, () -> new PostureRegistry(NAME));
    }
    public Defense defense(UUID site, boolean armed) { return sites.getOrDefault(site, armed ? Defense.RED : Defense.GREEN); }
    public void order(UUID site, Defense posture) {
        Objects.requireNonNull(site); Objects.requireNonNull(posture);
        if (!sites.containsKey(site) && sites.size() >= 4096) throw new IllegalStateException("Posture capacity reached");
        sites.put(site, posture); markDirty();
    }
    public NBTTagCompound find(UUID id) { NBTTagCompound row = trenches.get(id); return row == null ? null : row.copy(); }
    public List<NBTTagCompound> records() {
        List<NBTTagCompound> result = new ArrayList<>(); trenches.values().forEach(row -> result.add(row.copy())); return result;
    }
    public void record(NBTTagCompound row) {
        validate(row);
        UUID id = row.getUniqueId("Id");
        NBTTagCompound previous = trenches.get(id);
        if (previous == null && trenches.size() >= 512) throw new IllegalStateException("Trench capacity reached");
        if (previous != null && (!previous.getUniqueId("Site").equals(row.getUniqueId("Site"))
                || previous.getLong("Min") != row.getLong("Min") || previous.getLong("Max") != row.getLong("Max")
                || !previous.getString("Owner").equals(row.getString("Owner"))
                || !previous.getTagList("Original", 10).equals(row.getTagList("Original", 10)))) throw new IllegalArgumentException("Trench identity conflict");
        if (!row.equals(previous)) { trenches.put(id, row.copy()); markDirty(); }
    }
    public boolean overlaps(BlockPos min, BlockPos max) {
        for (NBTTagCompound row : trenches.values()) {
            if (State.ROLLED_BACK.name().equals(row.getString("State"))) continue;
            BlockPos a = BlockPos.fromLong(row.getLong("Min")), b = BlockPos.fromLong(row.getLong("Max"));
            if (min.getX() <= b.getX() + 1 && max.getX() >= a.getX() - 1 && min.getY() <= b.getY() + 1
                    && max.getY() >= a.getY() - 1 && min.getZ() <= b.getZ() + 1 && max.getZ() >= a.getZ() - 1) return true;
        }
        return false;
    }
    public NBTTagCompound cover(BlockPos position) {
        for (NBTTagCompound row : trenches.values()) if (State.COMMITTED.name().equals(row.getString("State"))) {
            BlockPos min = BlockPos.fromLong(row.getLong("Min")), max = BlockPos.fromLong(row.getLong("Max"));
            if (position.getX() >= min.getX() && position.getX() <= max.getX()
                    && position.getZ() >= min.getZ() && position.getZ() <= max.getZ()
                    && position.getY() >= min.getY() && position.getY() <= max.getY()) return row.copy();
        }
        return null;
    }
    private static void validate(NBTTagCompound row) {
        if (!row.hasUniqueId("Id") || !row.hasUniqueId("Site") || !row.hasKey("Owner", 8)
                || !row.hasKey("Min", 4) || !row.hasKey("Max", 4) || !row.hasKey("Original", 9)
                || !row.hasKey("Cost", 3) || row.getInteger("Cost") < 1 || row.getInteger("Cost") > 4096) throw new IllegalArgumentException("Incomplete trench receipt");
        FactionIds.requireValid(row.getString("Owner")); State.valueOf(row.getString("State"));
        BlockPos min = BlockPos.fromLong(row.getLong("Min")), max = BlockPos.fromLong(row.getLong("Max"));
        int width = max.getX() - min.getX() + 1, length = max.getZ() - min.getZ() + 1;
        if (min.getY() < 2 || max.getY() > 253 || max.getY() - min.getY() != 1 || width < 1 || length < 1
                || Math.min(width, length) > 3 || Math.max(width, length) < 5 || Math.max(width, length) > 24) throw new IllegalArgumentException("Invalid trench dimensions");
        NBTTagList original = SavedLists.require(row, "Original", 10);
        if (original.tagCount() != width * length * 2) throw new IllegalArgumentException("Incomplete terrain snapshot");
        Set<Long> positions = new HashSet<>();
        for (int i = 0; i < original.tagCount(); i++) {
            NBTTagCompound cell = original.getCompoundTagAt(i);
            BlockPos p = BlockPos.fromLong(cell.getLong("Pos"));
            boolean named = cell.hasKey("BlockName", 8) && cell.getString("BlockName").matches("[a-z0-9_.-]+:[a-z0-9_./-]+")
                    && cell.hasKey("Meta", 3) && cell.getInteger("Meta") >= 0 && cell.getInteger("Meta") <= 15;
            boolean legacy = cell.hasKey("Block", 3) && cell.getInteger("Block") > 0;
            if (!cell.hasKey("Pos", 4) || !named && !legacy
                    || p.getX() < min.getX() || p.getX() > max.getX() || p.getY() < min.getY() || p.getY() > max.getY()
                    || p.getZ() < min.getZ() || p.getZ() > max.getZ() || !positions.add(cell.getLong("Pos"))) throw new IllegalArgumentException("Invalid terrain snapshot cell");
        }
    }
    @Override protected void readValidated(NBTTagCompound root) {
        if (root.getInteger("Version") != 1 || !root.hasKey("Trenches", 9) || !root.hasKey("Sites", 9)) throw new IllegalArgumentException("Unsupported posture data");
        PostureRegistry parsed = new PostureRegistry(NAME);
        NBTTagList list = SavedLists.require(root, "Trenches", 10);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound row = list.getCompoundTagAt(i);
            if (parsed.find(row.getUniqueId("Id")) != null) throw new IllegalArgumentException("Duplicate trench");
            parsed.record(row);
        }
        list = SavedLists.require(root, "Sites", 10);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound row = list.getCompoundTagAt(i);
            if (!row.hasUniqueId("Site") || parsed.sites.containsKey(row.getUniqueId("Site"))) throw new IllegalArgumentException("Invalid site posture");
            parsed.order(row.getUniqueId("Site"), Defense.valueOf(row.getString("Defense")));
        }
        trenches.clear(); trenches.putAll(parsed.trenches); sites.clear(); sites.putAll(parsed.sites);
    }
    @Override protected NBTTagCompound writeValidated(NBTTagCompound root) {
        root.setInteger("Version", 1); NBTTagList list = new NBTTagList();
        trenches.values().forEach(row -> list.appendTag(row.copy())); root.setTag("Trenches", list);
        NBTTagList orders = new NBTTagList(); sites.forEach((id, defense) -> {
            NBTTagCompound row = new NBTTagCompound(); row.setUniqueId("Site", id); row.setString("Defense", defense.name()); orders.appendTag(row);
        }); root.setTag("Sites", orders); return root;
    }
}
