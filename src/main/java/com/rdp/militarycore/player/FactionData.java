package com.rdp.militarycore.player;

import com.rdp.militarycore.faction.FactionIds;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class FactionData implements IFactionData {
    private static final int SCHEMA_VERSION = 1;
    private static final String VERSION_KEY = "SchemaVersion";
    private static final String FACTION_KEY = "FactionId";
    private static final String REPUTATION_KEY = "Reputation";

    private final EntityPlayer owner;
    private final Map<String, Integer> reputation = new HashMap<String, Integer>();
    private String factionId;

    public FactionData() {
        this(null);
    }

    public FactionData(EntityPlayer owner) {
        this.owner = owner;
    }

    @Override
    public String getFactionId() {
        return factionId;
    }

    @Override
    public void setFactionId(String factionId) {
        requireServerMutation();
        this.factionId = factionId == null ? null : FactionIds.requireValid(factionId);
    }

    @Override
    public int getReputation(String factionId) {
        Integer value = reputation.get(FactionIds.requireValid(factionId));
        return value == null ? 0 : value;
    }

    @Override
    public void setReputation(String factionId, int value) {
        requireServerMutation();
        reputation.put(FactionIds.requireValid(factionId), value);
    }

    @Override
    public Map<String, Integer> getReputationSnapshot() {
        return Collections.unmodifiableMap(new HashMap<String, Integer>(reputation));
    }

    @Override
    public NBTTagCompound serializeNBT() {
        NBTTagCompound compound = new NBTTagCompound();
        compound.setInteger(VERSION_KEY, SCHEMA_VERSION);
        if (factionId != null) {
            compound.setString(FACTION_KEY, factionId);
        }

        NBTTagList entries = new NBTTagList();
        List<String> factionIds = new ArrayList<String>(reputation.keySet());
        Collections.sort(factionIds);
        for (String id : factionIds) {
            NBTTagCompound entry = new NBTTagCompound();
            entry.setString("FactionId", id);
            entry.setInteger("Value", reputation.get(id));
            entries.appendTag(entry);
        }
        compound.setTag(REPUTATION_KEY, entries);
        return compound;
    }

    @Override
    public void deserializeNBT(NBTTagCompound compound) {
        Objects.requireNonNull(compound, "compound");
        if (compound.hasKey(VERSION_KEY) && compound.getInteger(VERSION_KEY) != SCHEMA_VERSION) {
            throw new IllegalArgumentException("Unsupported faction capability schema version: "
                    + compound.getInteger(VERSION_KEY));
        }

        String loadedFactionId = null;
        if (compound.hasKey(FACTION_KEY)) {
            if (!compound.hasKey(FACTION_KEY, 8)) {
                throw new IllegalArgumentException("FactionId must be an NBT string.");
            }
            loadedFactionId = FactionIds.requireValid(compound.getString(FACTION_KEY));
        }

        Map<String, Integer> loadedReputation = new HashMap<String, Integer>();
        if (compound.hasKey(REPUTATION_KEY) && !compound.hasKey(REPUTATION_KEY, 9)) {
            throw new IllegalArgumentException("Reputation must be an NBT list.");
        }
        NBTTagList entries = compound.getTagList(REPUTATION_KEY, 10);
        for (int index = 0; index < entries.tagCount(); index++) {
            NBTTagCompound entry = entries.getCompoundTagAt(index);
            if (!entry.hasKey("FactionId", 8) || !entry.hasKey("Value", 3)) {
                throw new IllegalArgumentException("Invalid reputation NBT entry at index " + index + ".");
            }
            String id = FactionIds.requireValid(entry.getString("FactionId"));
            if (loadedReputation.put(id, entry.getInteger("Value")) != null) {
                throw new IllegalArgumentException("Duplicate reputation entry for " + id + ".");
            }
        }

        factionId = loadedFactionId;
        reputation.clear();
        reputation.putAll(loadedReputation);
    }

    private void requireServerMutation() {
        if (owner != null && owner.world.isRemote) {
            throw new IllegalStateException("Faction capability mutations must be performed on the server.");
        }
    }
}
