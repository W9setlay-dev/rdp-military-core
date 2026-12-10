package com.rdp.militarycore.simulation;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Saved RDP sortie receipts, indexed by the existing aircraft UUID. */
public final class AirSortieData extends WorldSavedData {
    private static final String NAME = "rdp_military_air_sorties";
    private static final int LIMIT = 256;
    private final Map<UUID, NBTTagCompound> sorties = new LinkedHashMap<>();

    public AirSortieData(String name) {
        super(name);
    }

    public static AirSortieData get(WorldServer world) {
        if (!world.getMinecraftServer().isCallingFromMinecraftThread()) {
            throw new IllegalStateException("Sortie access requires the server thread");
        }
        MapStorage storage = world.getPerWorldStorage();
        AirSortieData data = (AirSortieData) storage.getOrLoadData(AirSortieData.class, NAME);
        if (data == null) {
            data = new AirSortieData(NAME);
            storage.setData(NAME, data);
        }
        return data;
    }

    public boolean canRecord(UUID aircraft) {
        return sorties.containsKey(aircraft) || sorties.size() < LIMIT;
    }

    public NBTTagCompound find(UUID aircraft) {
        NBTTagCompound record = sorties.get(aircraft);
        return record == null ? null : record.copy();
    }

    public void record(UUID aircraft, NBTTagCompound record) {
        if (!record.hasUniqueId("Site") || !record.hasUniqueId("Sortie") || !record.hasKey("Phase", 8)
                || !record.hasKey("Dimension", 3) || !record.hasKey("Assignment", 10)) {
            throw new IllegalArgumentException("Incomplete sortie receipt");
        }
        if (!sorties.containsKey(aircraft) && sorties.size() >= LIMIT) {
            throw new IllegalStateException("Sortie receipt capacity reached");
        }
        NBTTagCompound copy = record.copy();
        copy.setUniqueId("Aircraft", aircraft);
        if (!copy.equals(sorties.get(aircraft))) {
            sorties.put(aircraft, copy);
            markDirty();
        }
    }

    public void close(UUID aircraft) {
        if (sorties.remove(aircraft) != null) markDirty();
    }

    @Override
    public void readFromNBT(NBTTagCompound root) {
        if (root.getInteger("SchemaVersion") != 1 || !root.hasKey("Sorties", 9)) {
            throw new IllegalArgumentException("Unsupported sortie data");
        }
        NBTTagList rows = root.getTagList("Sorties", 10);
        if (rows.tagCount() > LIMIT) throw new IllegalArgumentException("Too many sortie receipts");
        AirSortieData parsed = new AirSortieData(NAME);
        for (int index = 0; index < rows.tagCount(); index++) {
            NBTTagCompound row = rows.getCompoundTagAt(index);
            if (!row.hasUniqueId("Aircraft") || parsed.find(row.getUniqueId("Aircraft")) != null) {
                throw new IllegalArgumentException("Missing or duplicate aircraft receipt");
            }
            parsed.record(row.getUniqueId("Aircraft"), row);
        }
        sorties.clear();
        sorties.putAll(parsed.sorties);
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound root) {
        root.setInteger("SchemaVersion", 1);
        NBTTagList rows = new NBTTagList();
        sorties.values().forEach(record -> rows.appendTag(record.copy()));
        root.setTag("Sorties", rows);
        return root;
    }
}
