package com.rdp.militarycore.warfare;

import com.rdp.militarycore.faction.FactionIds;
import net.minecraft.nbt.*;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.*;
import java.util.*;

/** Explicitly enrolled personnel. UUIDs remain retired after native death and are never replaced. */
public final class PersonnelSavedData extends com.rdp.militarycore.persistence.ValidatedSavedData {
    private static final String NAME = "rdp_military_personnel";
    private final Map<UUID, NBTTagCompound> people = new LinkedHashMap<>();
    public PersonnelSavedData(String name) { super(name); }
    public static PersonnelSavedData get(WorldServer world) {
        if (!world.getMinecraftServer().isCallingFromMinecraftThread()) throw new IllegalStateException("Personnel requires server thread");
        return load(world.getMinecraftServer().getWorld(0), PersonnelSavedData.class, NAME, () -> new PersonnelSavedData(NAME));
    }
    public NBTTagCompound find(UUID id) { NBTTagCompound row = people.get(id); return row == null ? null : row.copy(); }
    public Collection<NBTTagCompound> records() { List<NBTTagCompound> rows = new ArrayList<>(); people.values().forEach(p -> rows.add(p.copy())); return rows; }
    public void enroll(UUID id, String faction, UUID site, String role, String name, long now) {
        Objects.requireNonNull(id); Objects.requireNonNull(site); FactionIds.requireValid(faction);
        if (people.containsKey(id)) {
            NBTTagCompound prior = people.get(id);
            if (!faction.equals(prior.getString("Faction")) || !site.equals(prior.getUniqueId("Site"))) throw new IllegalArgumentException("Personnel affiliation conflict");
            return;
        }
        if (people.size() >= 16384 || now < 0 || role == null || role.isEmpty() || name == null || name.length() > 128) throw new IllegalArgumentException("Invalid personnel enrollment");
        NBTTagCompound row = new NBTTagCompound(); row.setUniqueId("Id", id); row.setUniqueId("Site", site);
        row.setString("Faction", faction); row.setString("Role", role); row.setString("Name", name);
        row.setString("State", "AVAILABLE"); row.setInteger("Experience", 0); row.setInteger("Fatigue", 0);
        row.setInteger("Missions", 0); row.setLong("LastTick", now); row.setTag("Receipts", new NBTTagList());
        people.put(id, row); markDirty();
    }
    public void assign(UUID id, UUID operation) {
        NBTTagCompound row = require(id); Objects.requireNonNull(operation);
        if (row.hasUniqueId("Operation") && operation.equals(row.getUniqueId("Operation")) && "ASSIGNED".equals(row.getString("State"))) return;
        if (!availableForMission(id)) throw new IllegalArgumentException("Crew unavailable, exhausted or career history full");
        row.setUniqueId("Operation", operation); row.setString("State", "ASSIGNED"); markDirty();
    }
    public boolean availableForMission(UUID id) {
        NBTTagCompound row = people.get(id);
        return row != null && "AVAILABLE".equals(row.getString("State")) && !row.hasUniqueId("Operation")
                && row.getInteger("Fatigue") < 80 && row.getTagList("Receipts", 8).tagCount() < 256;
    }
    public boolean ready(UUID id, long tick) {
        NBTTagCompound row = people.get(id);
        return row == null || ("AVAILABLE".equals(row.getString("State")) || "ASSIGNED".equals(row.getString("State")))
                && row.getInteger("Fatigue") < 80;
    }
    public void observe(UUID id, long tick, boolean loaded, boolean confirmedDead) {
        NBTTagCompound row = require(id);
        if (confirmedDead) { if (!"DEAD".equals(row.getString("State"))) { row.setString("State", "DEAD"); markDirty(); } return; }
        if (!loaded || "DEAD".equals(row.getString("State")) || "RETIRED".equals(row.getString("State"))) return;
        long elapsed = Math.min(200, Math.max(0, tick - row.getLong("LastTick")));
        if (elapsed < 200 && tick >= row.getLong("LastTick")) return;
        int fatigue = row.getInteger("Fatigue");
        row.setInteger("Fatigue", Math.max(0, Math.min(100, fatigue + (row.hasUniqueId("Operation") ? 1 : -2))));
        row.setLong("LastTick", tick); markDirty();
    }
    public void release(UUID id, UUID operation, UUID receipt, boolean recovered, int experience) {
        NBTTagCompound row = require(id); Objects.requireNonNull(receipt);
        if (experience < 0 || experience > 10) throw new IllegalArgumentException("Invalid career award");
        NBTTagList receipts = row.getTagList("Receipts", 8);
        for (int i = 0; i < receipts.tagCount(); i++) if (receipt.toString().equals(receipts.getStringTagAt(i))) return;
        if (!row.hasUniqueId("Operation") || !operation.equals(row.getUniqueId("Operation")) || receipts.tagCount() >= 256) throw new IllegalArgumentException("Crew receipt mismatch or history full");
        receipts.appendTag(new NBTTagString(receipt.toString())); row.setTag("Receipts", receipts);
        row.removeTag("OperationMost"); row.removeTag("OperationLeast");
        if (!"DEAD".equals(row.getString("State"))) row.setString("State", recovered ? "AVAILABLE" : "MISSING");
        if (recovered && experience > 0) {
            row.setInteger("Experience", Math.min(100, row.getInteger("Experience") + experience));
            row.setInteger("Missions", Math.addExact(row.getInteger("Missions"), 1));
        }
        markDirty();
    }
    public boolean recoverMissing(UUID id, UUID receipt, long now) {
        NBTTagCompound row = require(id);
        if ("AVAILABLE".equals(row.getString("State"))) return false;
        NBTTagList history = row.getTagList("Receipts", 8);
        if (!"MISSING".equals(row.getString("State")) || row.hasUniqueId("Operation") || history.tagCount() == 0
                || !receipt.toString().equals(history.getStringTagAt(history.tagCount() - 1)) || now < row.getLong("LastTick")) throw new IllegalArgumentException("Personnel recovery does not match the unresolved receipt");
        row.setString("State", "AVAILABLE"); row.setLong("LastTick", now); markDirty(); return true;
    }
    private NBTTagCompound require(UUID id) { NBTTagCompound row = people.get(id); if (row == null) throw new IllegalArgumentException("Unknown enrolled crew"); return row; }
    @Override protected void readValidated(NBTTagCompound root) {
        if (root.getInteger("Version") != 1 || !root.hasKey("People", 9)) throw new IllegalArgumentException("Unsupported personnel data");
        Map<UUID, NBTTagCompound> parsed = new LinkedHashMap<>(); NBTTagList rows = SavedLists.require(root, "People", 10);
        if (rows.tagCount() > 16384) throw new IllegalArgumentException("Personnel capacity exceeded");
        for (int i = 0; i < rows.tagCount(); i++) {
            NBTTagCompound row = rows.getCompoundTagAt(i);
            if (!row.hasUniqueId("Id") || !row.hasUniqueId("Site") || !row.hasKey("Name", 8) || row.getString("Name").length() > 128
                    || row.getString("Role").isEmpty() || !Arrays.asList("AVAILABLE", "ASSIGNED", "DEAD", "RETIRED", "MISSING").contains(row.getString("State"))
                    || !row.hasKey("Experience", 3) || row.getInteger("Experience") < 0 || row.getInteger("Experience") > 100
                    || !row.hasKey("Fatigue", 3) || row.getInteger("Fatigue") < 0 || row.getInteger("Fatigue") > 100
                    || !row.hasKey("Missions", 3) || row.getInteger("Missions") < 0 || row.getInteger("Missions") > 256 || !row.hasKey("LastTick", 4) || row.getLong("LastTick") < 0
                    || !row.hasKey("Receipts", 9) || row.getTagList("Receipts", 8).tagCount() > 256
                    || "ASSIGNED".equals(row.getString("State")) && !row.hasUniqueId("Operation")) throw new IllegalArgumentException("Malformed personnel record");
            FactionIds.requireValid(row.getString("Faction"));
            Set<UUID> receipts = new HashSet<>(); NBTTagList history = SavedLists.require(row, "Receipts", 8);
            for (int j = 0; j < history.tagCount(); j++) if (!receipts.add(UUID.fromString(history.getStringTagAt(j)))) throw new IllegalArgumentException("Duplicate crew receipt");
            NBTTagCompound restored = row.copy();
            // Earlier version-one releases removed the UUID prefix rather than its two native long tags.
            if ("AVAILABLE".equals(restored.getString("State")) || "MISSING".equals(restored.getString("State"))) {
                restored.removeTag("OperationMost"); restored.removeTag("OperationLeast");
            }
            if (parsed.put(row.getUniqueId("Id"), restored) != null) throw new IllegalArgumentException("Duplicate personnel");
        }
        people.clear(); people.putAll(parsed);
    }
    @Override protected NBTTagCompound writeValidated(NBTTagCompound root) {
        root.setInteger("Version", 1); NBTTagList rows = new NBTTagList(); people.values().forEach(row -> rows.appendTag(row.copy())); root.setTag("People", rows); return root;
    }
}
