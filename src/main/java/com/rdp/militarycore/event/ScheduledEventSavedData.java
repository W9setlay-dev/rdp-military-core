package com.rdp.militarycore.event;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Durable legacy scheduler receipts. Linked events retain their existing owner. */
public final class ScheduledEventSavedData extends com.rdp.militarycore.persistence.ValidatedSavedData {
    public static final String NATIVE_OPERATION_TAG = "RdpScheduledNativeOperation";
    public static final String NAME = "rdp_military_scheduled_events";
    private static final int LIMIT = 16384;
    private final Map<UUID, NBTTagCompound> records = new LinkedHashMap<>();

    public ScheduledEventSavedData(String name) { super(name); }

    public static ScheduledEventSavedData get(WorldServer world) {
        if (!world.getMinecraftServer().isCallingFromMinecraftThread()) {
            throw new IllegalStateException("Scheduler storage requires the server thread");
        }
        WorldServer overworld = world.getMinecraftServer().getWorld(0);
        if (overworld == null) throw new IllegalStateException("Overworld is unavailable");
        return load(overworld, ScheduledEventSavedData.class, NAME, () -> new ScheduledEventSavedData(NAME));
    }

    public void record(NBTTagCompound row) {
        validate(row);
        UUID id = identity(row.getString("Definition"), row.getUniqueId("Operation"));
        row = row.copy();
        NBTTagCompound previous = records.get(id);
        if (previous != null && previous.hasKey("Target", 10) && !row.hasKey("Target")) row.setTag("Target", previous.getCompoundTag("Target").copy());
        if (previous != null && previous.hasKey("NativeBodies", 9) && !row.hasKey("NativeBodies")) row.setTag("NativeBodies", previous.getTag("NativeBodies").copy());
        if (!records.containsKey(id) && records.size() >= LIMIT) {
            throw new IllegalStateException("Scheduler receipt capacity reached");
        }
        if (!row.equals(records.get(id))) {
            records.put(id, row.copy());
            markDirty();
        }
    }

    public boolean canRecord(String definition, UUID operation) {
        return records.size() < LIMIT || records.containsKey(identity(definition, operation));
    }

    /** Journal identity before native dispatch; a partially dispatched flight must never be replayed. */
    public void prepareNativeBody(UUID operation, UUID body) {
        NBTTagCompound row = find(operation);
        if (row == null || !"DISPATCHING".equals(row.getString("State"))) throw new IllegalStateException("No native dispatch intent");
        NBTTagList bodies = row.getTagList("NativeBodies", 10);
        for (int i = 0; i < bodies.tagCount(); i++) if (body.equals(bodies.getCompoundTagAt(i).getUniqueId("Id"))) throw new IllegalArgumentException("Duplicate native body");
        if (bodies.tagCount() >= 16) throw new IllegalStateException("Too many native bodies");
        NBTTagCompound entry = new NBTTagCompound(); entry.setUniqueId("Id", body); entry.setBoolean("Impact", false); bodies.appendTag(entry);
        row.setTag("NativeBodies", bodies); record(row);
    }

    /** Only a provider impact callback supplies this receipt. Absence, unload and elapsed time do not. */
    public boolean observeNativeImpact(UUID operation, UUID body, int dimension) {
        NBTTagCompound row = find(operation);
        if (row == null || row.getInteger("Dimension") != dimension
                || !("ACTIVE".equals(row.getString("State")) || "DISPATCHING".equals(row.getString("State")))) return false;
        NBTTagList bodies = row.getTagList("NativeBodies", 10);
        for (int i = 0; i < bodies.tagCount(); i++) {
            NBTTagCompound entry = bodies.getCompoundTagAt(i);
            if (body.equals(entry.getUniqueId("Id")) && !entry.getBoolean("Impact")) {
                entry.setBoolean("Impact", true); record(row); return true;
            }
        }
        return false;
    }

    public static boolean nativeFlightComplete(NBTTagCompound row) {
        NBTTagList bodies = row.getTagList("NativeBodies", 10);
        if (bodies.tagCount() == 0) return false;
        for (int i = 0; i < bodies.tagCount(); i++) if (!bodies.getCompoundTagAt(i).getBoolean("Impact")) return false;
        return true;
    }

    public static UUID identity(String definition, UUID operation) {
        return UUID.nameUUIDFromBytes((definition + ":" + operation)
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    public List<NBTTagCompound> records(int dimension) {
        List<NBTTagCompound> result = new ArrayList<>();
        for (NBTTagCompound row : records.values()) {
            if (row.getInteger("Dimension") == dimension) result.add(row.copy());
        }
        return java.util.Collections.unmodifiableList(result);
    }

    public NBTTagCompound find(UUID id) {
        NBTTagCompound row = records.get(id);
        return row == null ? null : row.copy();
    }
    public List<NBTTagCompound> records() { List<NBTTagCompound> result = new ArrayList<>(); records.values().forEach(row -> result.add(row.copy())); return java.util.Collections.unmodifiableList(result); }
    public List<NBTTagCompound> reservations() {
        List<NBTTagCompound> result = new ArrayList<>();
        for (NBTTagCompound row : records.values()) if (java.util.Arrays.asList("DISPATCHING", "ACTIVE", "RECONCILE_NEEDED").contains(row.getString("State"))) result.add(row.copy());
        return result;
    }

    private static void validate(NBTTagCompound row) {
        if (row.hasKey("NativeBodies")) {
            if (!row.hasKey("NativeBodies", 9)) throw new IllegalArgumentException("Invalid native bodies");
            NBTTagList bodies = row.getTagList("NativeBodies", 10), raw = (NBTTagList)row.getTag("NativeBodies");
            if (bodies.tagCount() < 1 || bodies.tagCount() > 16 || raw.getTagType() != 10) throw new IllegalArgumentException("Invalid native body list");
            java.util.Set<UUID> ids = new java.util.HashSet<>();
            for (int i = 0; i < bodies.tagCount(); i++) {
                NBTTagCompound body = bodies.getCompoundTagAt(i);
                if (!body.hasUniqueId("Id") || !body.hasKey("Impact", 1) || !ids.add(body.getUniqueId("Id"))) throw new IllegalArgumentException("Invalid native body receipt");
            }
        }
        if (row.hasKey("ChangedAt") && (!row.hasKey("ChangedAt", 4) || row.getLong("ChangedAt") < 0)) throw new IllegalArgumentException("Invalid scheduler receipt timestamp");
        if (row.hasKey("Attack") && !row.hasKey("Attack", 1)) throw new IllegalArgumentException("Invalid scheduler attack classification");
        if (row.hasKey("Faction")) {
            if (!row.hasKey("Faction", 8)) throw new IllegalArgumentException("Invalid scheduler faction");
            com.rdp.militarycore.faction.FactionIds.requireValid(row.getString("Faction"));
        }
        if (row.hasKey("Category")) com.rdp.militarycore.warfare.MissionBudget.Category.valueOf(row.getString("Category"));
        if (!row.hasKey("Definition", 8) || row.getString("Definition").trim().isEmpty()
                || !row.hasUniqueId("Operation") || !row.hasKey("Dimension", 3)
                || !row.hasKey("Remaining", 3) || row.getInteger("Remaining") < 0 || row.getInteger("Remaining") > 72000
                || !row.hasKey("State", 8)) {
            throw new IllegalArgumentException("Incomplete scheduler receipt");
        }
        String state = row.getString("State");
        if (!java.util.Arrays.asList("PENDING", "DISPATCHING", "ACTIVE", "COMPLETED",
                "ABORTED", "RECONCILE_NEEDED").contains(state)) {
            throw new IllegalArgumentException("Unknown scheduler receipt state");
        }
        if (row.hasKey("Target")) {
            if (!row.hasKey("Target", 10)) throw new IllegalArgumentException("Invalid saved target");
            NBTTagCompound target = row.getCompoundTag("Target");
            for (String axis : new String[]{"X", "Y", "Z"}) {
                if (!target.hasKey(axis, 6) || !Double.isFinite(target.getDouble(axis))) {
                    throw new IllegalArgumentException("Invalid saved target coordinate");
                }
            }
        }
    }

    @Override
    protected void readValidated(NBTTagCompound root) {
        if (!root.hasKey("SchemaVersion", 3) || root.getInteger("SchemaVersion") != 1
                || !root.hasKey("Records", 9)) throw new IllegalArgumentException("Unsupported scheduler data");
        NBTTagList rows = root.getTagList("Records", 10);
        if (root.getTag("Records") instanceof NBTTagList) {
            NBTTagList raw = (NBTTagList) root.getTag("Records");
            if (raw.tagCount() > 0 && raw.getTagType() != 10) throw new IllegalArgumentException("Invalid scheduler record list");
        }
        if (rows.tagCount() > LIMIT) throw new IllegalArgumentException("Too many scheduler receipts");
        ScheduledEventSavedData parsed = new ScheduledEventSavedData(NAME);
        for (int index = 0; index < rows.tagCount(); index++) {
            NBTTagCompound row = rows.getCompoundTagAt(index);
            validate(row);
            UUID id = identity(row.getString("Definition"), row.getUniqueId("Operation"));
            if (parsed.records.containsKey(id)) throw new IllegalArgumentException("Duplicate scheduler receipt");
            parsed.records.put(id, row.copy());
        }
        records.clear();
        records.putAll(parsed.records);
    }

    @Override
    protected NBTTagCompound writeValidated(NBTTagCompound root) {
        root.setInteger("SchemaVersion", 1);
        NBTTagList rows = new NBTTagList();
        records.values().forEach(row -> rows.appendTag(row.copy()));
        root.setTag("Records", rows);
        return root;
    }
}
