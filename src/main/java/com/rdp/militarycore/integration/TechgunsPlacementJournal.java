package com.rdp.militarycore.integration;

import com.rdp.militarycore.simulation.SiteBounds;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.storage.WorldSavedData;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Completed native placements survive delayed admission and server restarts. */
public final class TechgunsPlacementJournal extends WorldSavedData {
    private static final String NAME = "rdp_techguns_placements";
    private final Map<UUID, Receipt> receipts = new LinkedHashMap<>();

    public TechgunsPlacementJournal(String name) { super(name); }

    static TechgunsPlacementJournal get(World world) {
        TechgunsPlacementJournal data = (TechgunsPlacementJournal) world.getPerWorldStorage()
                .getOrLoadData(TechgunsPlacementJournal.class, NAME);
        if (data == null) {
            data = new TechgunsPlacementJournal(NAME);
            world.getPerWorldStorage().setData(NAME, data);
        }
        return data;
    }

    void record(String structure, SiteBounds bounds) {
        UUID id = identity(structure, bounds);
        if (receipts.putIfAbsent(id, new Receipt(id, structure, bounds)) == null) markDirty();
    }

    static UUID identity(String structure, SiteBounds bounds) {
        return RegisteredSites.uuid("techguns:" + structure + ":" + bounds.dimension + ":"
                + bounds.min + ":" + bounds.max);
    }

    List<Receipt> receipts() { return new ArrayList<>(receipts.values()); }

    @Override public void readFromNBT(NBTTagCompound tag) {
        receipts.clear();
        NBTTagList rows = tag.getTagList("Placements", 10);
        for (int i = 0; i < rows.tagCount(); i++) {
            NBTTagCompound row = rows.getCompoundTagAt(i);
            String structure = row.getString("Structure");
            int[] min = row.getIntArray("Min"), max = row.getIntArray("Max");
            if (structure.isEmpty() || min.length != 3 || max.length != 3)
                throw new IllegalArgumentException("Invalid Techguns placement receipt");
            record(structure, new SiteBounds(row.getInteger("Dimension"),
                    new BlockPos(min[0], min[1], min[2]), new BlockPos(max[0], max[1], max[2])));
        }
    }

    @Override public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        NBTTagList rows = new NBTTagList();
        receipts.values().forEach(receipt -> {
            NBTTagCompound row = new NBTTagCompound();
            row.setString("Structure", receipt.structure);
            row.setInteger("Dimension", receipt.bounds.dimension);
            row.setIntArray("Min", new int[]{receipt.bounds.min.getX(), receipt.bounds.min.getY(), receipt.bounds.min.getZ()});
            row.setIntArray("Max", new int[]{receipt.bounds.max.getX(), receipt.bounds.max.getY(), receipt.bounds.max.getZ()});
            rows.appendTag(row);
        });
        tag.setTag("Placements", rows);
        return tag;
    }

    static final class Receipt {
        final UUID id;
        final String structure;
        final SiteBounds bounds;
        Receipt(UUID id, String structure, SiteBounds bounds) {
            this.id = id; this.structure = structure; this.bounds = bounds;
        }
    }
}
