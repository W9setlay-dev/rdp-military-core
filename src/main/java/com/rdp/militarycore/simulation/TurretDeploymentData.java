package com.rdp.militarycore.simulation;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Durable carried-item placement receipts. Completed IDs remain reserved. */
public final class TurretDeploymentData extends WorldSavedData {
    private static final String NAME = "rdp_turret_deployments";
    private final Map<UUID, NBTTagCompound> records = new LinkedHashMap<>();

    public TurretDeploymentData(String name) { super(name); }

    public static TurretDeploymentData get(WorldServer world) {
        if (!world.getMinecraftServer().isCallingFromMinecraftThread()) throw new IllegalStateException("Server thread required");
        MapStorage storage = world.getPerWorldStorage();
        TurretDeploymentData data = (TurretDeploymentData) storage.getOrLoadData(TurretDeploymentData.class, NAME);
        if (data == null) { data = new TurretDeploymentData(NAME); storage.setData(NAME, data); }
        return data;
    }

    public NBTTagCompound find(UUID id) {
        NBTTagCompound row = records.get(id);
        return row == null ? null : row.copy();
    }

    public void prepare(UUID id, NBTTagCompound specification) {
        NBTTagCompound row = specification.copy();
        row.setUniqueId("Deployment", id);
        row.setBoolean("Committed", false);
        validate(row);
        NBTTagCompound previous = records.get(id);
        if (previous != null) {
            NBTTagCompound original = previous.copy();
            original.setBoolean("Committed", false);
            if (!original.equals(row)) throw new IllegalArgumentException("Deployment ID already belongs to another request");
            return;
        }
        if (records.size() >= 4096) throw new IllegalStateException("Deployment receipt capacity reached");
        records.put(id, row);
        markDirty();
    }

    public void commit(UUID id) {
        NBTTagCompound row = records.get(id);
        if (row == null) throw new IllegalArgumentException("Unknown deployment");
        if (!row.getBoolean("Committed")) { row.setBoolean("Committed", true); markDirty(); }
    }

    private static void validate(NBTTagCompound row) {
        if (!row.hasUniqueId("Deployment") || !row.hasUniqueId("Actor") || !row.hasUniqueId("HomeSite")
                || !row.hasUniqueId("Marker") || !row.hasKey("Position", 4) || !row.hasKey("Dimension", 3)
                || row.getInteger("InitialCount") < 1 || row.getString("Item").isEmpty()) {
            throw new IllegalArgumentException("Invalid deployment receipt");
        }
        com.rdp.militarycore.faction.FactionIds.requireValid(row.getString("Owner"));
    }

    @Override public void readFromNBT(NBTTagCompound root) {
        if (root.getInteger("Version") != 1 || !root.hasKey("Records", 9)) throw new IllegalArgumentException("Invalid deployment data");
        NBTTagList rows = root.getTagList("Records", 10);
        if (rows.tagCount() > 4096) throw new IllegalArgumentException("Too many deployment receipts");
        Map<UUID, NBTTagCompound> loaded = new LinkedHashMap<>();
        for (int i = 0; i < rows.tagCount(); i++) {
            NBTTagCompound row = rows.getCompoundTagAt(i).copy();
            validate(row);
            if (loaded.put(row.getUniqueId("Deployment"), row) != null) throw new IllegalArgumentException("Duplicate deployment ID");
        }
        records.clear(); records.putAll(loaded);
    }

    @Override public NBTTagCompound writeToNBT(NBTTagCompound root) {
        root.setInteger("Version", 1);
        NBTTagList rows = new NBTTagList();
        records.values().forEach(row -> rows.appendTag(row.copy()));
        root.setTag("Records", rows);
        return root;
    }
}
