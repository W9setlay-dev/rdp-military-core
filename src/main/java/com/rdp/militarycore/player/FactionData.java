package com.rdp.militarycore.player;

import com.rdp.militarycore.faction.FactionIds;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagLong;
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
    private static final String APPLICATION_KEY = "PendingFactionId";
    private static final String REPUTATION_KEY = "Reputation";
    private static final String RECON_CURSORS_KEY = "ReconReportCursors";
    private static final int MAX_RECON_CURSORS = 128;

    private final EntityPlayer owner;
    private final Map<String, Integer> reputation = new HashMap<String, Integer>();
    private final Map<String, Long> reconReportCursors = new HashMap<String, Long>();
    private String factionId;
    private String pendingFactionId;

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
        if (this.factionId != null) pendingFactionId = null;
    }

    @Override
    public String getPendingFactionId() {
        return pendingFactionId;
    }

    @Override
    public void applyToFaction(String factionId) {
        requireServerMutation();
        if (this.factionId != null) throw new IllegalStateException("You already belong to a faction.");
        String requested = FactionIds.requireValid(factionId);
        if (pendingFactionId != null && !pendingFactionId.equals(requested)) {
            throw new IllegalStateException("Withdraw the pending application before choosing another faction.");
        }
        pendingFactionId = requested;
    }

    @Override
    public boolean withdrawFactionApplication() {
        requireServerMutation();
        if (pendingFactionId == null) return false;
        pendingFactionId = null;
        return true;
    }

    @Override
    public boolean approveFactionApplication(String factionId) {
        requireServerMutation();
        String expected = FactionIds.requireValid(factionId);
        if (this.factionId != null || !expected.equals(pendingFactionId)) return false;
        setFactionId(expected);
        return true;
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
    public long getLastReconReportSequence(String factionId) {
        Long sequence = reconReportCursors.get(FactionIds.requireValid(factionId));
        return sequence == null ? 0L : sequence.longValue();
    }

    @Override
    public void setLastReconReportSequence(String factionId, long sequence) {
        requireServerMutation();
        String validFactionId = FactionIds.requireValid(factionId);
        if (sequence < 0L) {
            throw new IllegalArgumentException("Recon report sequence must not be negative.");
        }
        Long previous = reconReportCursors.get(validFactionId);
        if (previous != null && sequence < previous.longValue()) {
            throw new IllegalArgumentException("Recon report cursor cannot move backwards.");
        }
        if (previous == null && reconReportCursors.size() >= MAX_RECON_CURSORS) {
            throw new IllegalStateException("Faction recon delivery cursor limit has been reached.");
        }
        reconReportCursors.put(validFactionId, sequence);
    }

    @Override
    public NBTTagCompound serializeNBT() {
        NBTTagCompound compound = new NBTTagCompound();
        compound.setInteger(VERSION_KEY, SCHEMA_VERSION);
        if (factionId != null) {
            compound.setString(FACTION_KEY, factionId);
        }
        if (pendingFactionId != null) {
            compound.setString(APPLICATION_KEY, pendingFactionId);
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

        NBTTagList cursors = new NBTTagList();
        List<String> cursorFactionIds = new ArrayList<String>(reconReportCursors.keySet());
        Collections.sort(cursorFactionIds);
        for (String id : cursorFactionIds) {
            NBTTagCompound entry = new NBTTagCompound();
            entry.setString("FactionId", id);
            entry.setTag("Sequence", new NBTTagLong(reconReportCursors.get(id).longValue()));
            cursors.appendTag(entry);
        }
        compound.setTag(RECON_CURSORS_KEY, cursors);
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
        String loadedApplication = null;
        if (compound.hasKey(APPLICATION_KEY)) {
            if (loadedFactionId != null || !compound.hasKey(APPLICATION_KEY, 8)) {
                throw new IllegalArgumentException("Invalid pending faction application.");
            }
            loadedApplication = FactionIds.requireValid(compound.getString(APPLICATION_KEY));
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

        Map<String, Long> loadedCursors = new HashMap<String, Long>();
        if (compound.hasKey(RECON_CURSORS_KEY) && !compound.hasKey(RECON_CURSORS_KEY, 9)) {
            throw new IllegalArgumentException("ReconReportCursors must be an NBT list.");
        }
        NBTTagList cursorTags = compound.getTagList(RECON_CURSORS_KEY, 10);
        if (cursorTags.tagCount() > MAX_RECON_CURSORS) {
            throw new IllegalArgumentException("ReconReportCursors exceeds its bounded limit.");
        }
        for (int index = 0; index < cursorTags.tagCount(); index++) {
            NBTTagCompound entry = cursorTags.getCompoundTagAt(index);
            if (!entry.hasKey("FactionId", 8) || !entry.hasKey("Sequence", 4)) {
                throw new IllegalArgumentException("Invalid recon report cursor NBT at index " + index + ".");
            }
            String id = FactionIds.requireValid(entry.getString("FactionId"));
            long sequence = entry.getLong("Sequence");
            if (sequence < 0L || loadedCursors.put(id, sequence) != null) {
                throw new IllegalArgumentException("Invalid or duplicate recon report cursor at index "
                        + index + ".");
            }
        }

        factionId = loadedFactionId;
        pendingFactionId = loadedApplication;
        reputation.clear();
        reputation.putAll(loadedReputation);
        reconReportCursors.clear();
        reconReportCursors.putAll(loadedCursors);
    }

    private void requireServerMutation() {
        if (owner != null && owner.world.isRemote) {
            throw new IllegalStateException("Faction capability mutations must be performed on the server.");
        }
    }
}
