package com.rdp.militarycore.warfare.uid;

import com.rdp.militarycore.persistence.ValidatedSavedData;
import com.rdp.militarycore.faction.FactionIds;
import net.minecraft.nbt.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import java.util.*;

/** Global stock and operation journal. Copies prevent callers bypassing validation. */
public final class UidLedger extends ValidatedSavedData {
    public static final String NAME = "rdp_military_uid";
    public enum State { RESERVED, BURROWING, ARMED, DETONATING, DETONATED, CANCELLED, FAILED, RECONCILE_NEEDED }
    private final Map<UUID, NBTTagCompound> sensors = new LinkedHashMap<>(), operations = new LinkedHashMap<>();
    public UidLedger(String name) { super(name); }
    public static UidLedger get(WorldServer world) {
        WorldServer root = world.getMinecraftServer().getWorld(0);
        return load(root, UidLedger.class, NAME, () -> new UidLedger(NAME));
    }
    public NBTTagCompound sensor(UUID id) { NBTTagCompound row = sensors.get(id); return row == null ? null : row.copy(); }
    public NBTTagCompound operation(UUID id) { NBTTagCompound row = operations.get(id); return row == null ? null : row.copy(); }
    public List<NBTTagCompound> sensors() { return copies(sensors); }
    public List<NBTTagCompound> operations() { return copies(operations); }
    private static List<NBTTagCompound> copies(Map<UUID, NBTTagCompound> map) {
        List<NBTTagCompound> result = new ArrayList<>(); map.values().forEach(row -> result.add(row.copy())); return result;
    }
    public boolean commission(UUID id, UUID site, String owner, int dimension, BlockPos pos, int stock, long now) {
        NBTTagCompound prior = sensors.get(id);
        if (prior != null) {
            if (!prior.getUniqueId("Site").equals(site) || !prior.getString("Owner").equals(owner)
                    || prior.getInteger("Dimension") != dimension || prior.getLong("Pos") != pos.toLong())
                throw new IllegalArgumentException("UID anchor identity changed; reconcile existing sensor");
            return false;
        }
        if (sensors.size() >= 4096) throw new IllegalStateException("UID sensor ledger full");
        NBTTagCompound row = new NBTTagCompound(); row.setUniqueId("Id", id); row.setUniqueId("Site", site);
        row.setString("Owner", owner); row.setInteger("Dimension", dimension); row.setLong("Pos", pos.toLong());
        row.setInteger("Drills", stock); row.setInteger("Charges", stock); row.setLong("LastDispatch", -1);
        row.setLong("Commissioned", now); validateSensor(row); sensors.put(id, row); markDirty(); return true;
    }
    public void restock(UUID id, int units) {
        NBTTagCompound row = sensor(id);
        if (row == null || units < 1 || units > 64 || row.getInteger("Drills") + units > 64 || row.getInteger("Charges") + units > 64)
            throw new IllegalArgumentException("UID stock capacity is 64");
        row.setInteger("Drills", row.getInteger("Drills") + units); row.setInteger("Charges", row.getInteger("Charges") + units);
        sensors.put(id, row); markDirty();
    }
    public NBTTagCompound reserve(UUID id, UUID sensor, UUID target, BlockPos goal, long now, UidPolicy policy) {
        if (operations.containsKey(id)) throw new IllegalArgumentException("UID operation already exists");
        NBTTagCompound source = sensor(sensor);
        if (source == null || source.getInteger("Drills") < 1 || source.getInteger("Charges") < 1)
            throw new IllegalStateException("UID stock exhausted");
        if (operations.size() >= policy.maxOperations) throw new IllegalStateException("UID history full; operator archival required");
        for (NBTTagCompound row : operations.values()) if (row.getUniqueId("Site").equals(source.getUniqueId("Site"))
                && holds(row)) throw new IllegalStateException("UID already active at site");
        long last = source.getLong("LastDispatch");
        if (now < source.getLong("Commissioned") || last >= 0 && (now < last || now - last < policy.cooldown))
            throw new IllegalStateException("UID dispatch cooldown");
        NBTTagCompound row = new NBTTagCompound(); row.setUniqueId("Id", id); row.setUniqueId("Sensor", sensor);
        row.setUniqueId("Site", source.getUniqueId("Site")); row.setUniqueId("Target", target); row.setString("Owner", source.getString("Owner"));
        row.setInteger("Dimension", source.getInteger("Dimension")); row.setLong("Goal", goal.toLong()); row.setLong("ContactAt", now);
        row.setLong("Position", BlockPos.fromLong(source.getLong("Pos")).down().toLong());
        row.setLong("Created", now); row.setInteger("Fuse", policy.fuse); row.setInteger("Travel", policy.lifetime);
        row.setString("State", State.RESERVED.name()); row.setString("Reason", "stock reserved before entity spawn");
        validateOperation(row); source.setInteger("Drills", source.getInteger("Drills") - 1);
        source.setInteger("Charges", source.getInteger("Charges") - 1); source.setLong("LastDispatch", now);
        sensors.put(sensor, source); operations.put(id, row); markDirty(); return row.copy();
    }
    public void update(NBTTagCompound row) {
        validateOperation(row); UUID id = row.getUniqueId("Id"); NBTTagCompound old = operations.get(id);
        if (old == null) throw new IllegalArgumentException("Unknown UID operation");
        for (String key : Arrays.asList("Id", "Sensor", "Site", "Target", "Owner", "Dimension", "Created"))
            if (old.hasUniqueId(key) ? !old.getUniqueId(key).equals(row.getUniqueId(key))
                    : !Objects.equals(old.getTag(key), row.getTag(key))) throw new IllegalArgumentException("UID identity mutation " + key);
        State before = State.valueOf(old.getString("State")), after = State.valueOf(row.getString("State"));
        if (before != after && !transition(before, after))
            throw new IllegalArgumentException("Invalid UID state transition");
        if (row.getInteger("Fuse") > old.getInteger("Fuse") || row.getInteger("Travel") > old.getInteger("Travel"))
            throw new IllegalArgumentException("UID timers cannot increase");
        operations.put(id, row.copy()); markDirty();
    }
    private static boolean transition(State from, State to) {
        if (from == State.RECONCILE_NEEDED || from == State.DETONATED || from == State.CANCELLED || from == State.FAILED) return false;
        if (from == State.DETONATING) return to == State.DETONATED || to == State.RECONCILE_NEEDED;
        if (to == State.CANCELLED || to == State.FAILED || to == State.RECONCILE_NEEDED) return true;
        return from == State.RESERVED && to == State.BURROWING || from == State.BURROWING && to == State.ARMED || from == State.ARMED && to == State.DETONATING;
    }
    public void state(UUID id, State state, String reason) {
        NBTTagCompound row = operation(id); if (row == null) throw new IllegalArgumentException("Unknown UID operation");
        row.setString("State", state.name()); row.setString("Reason", reason); update(row);
    }
    public static boolean holds(NBTTagCompound row) {
        State state = State.valueOf(row.getString("State"));
        return state != State.DETONATED && state != State.CANCELLED && state != State.FAILED;
    }
    private static void identity(NBTTagCompound row, String... keys) {
        for (String key : keys) if (!row.hasUniqueId(key)) throw new IllegalArgumentException("Missing UID " + key);
    }
    private static void require(NBTTagCompound row, String key, int type) {
        if (!row.hasKey(key, type)) throw new IllegalArgumentException("Invalid UID " + key);
    }
    private static void validateSensor(NBTTagCompound row) {
        identity(row, "Id", "Site"); require(row, "Owner", 8); FactionIds.requireValid(row.getString("Owner"));
        require(row, "Dimension", 3); require(row, "Pos", 4); require(row, "Commissioned", 4); require(row, "LastDispatch", 4);
        for (String key : Arrays.asList("Drills", "Charges")) { require(row, key, 3);
            if (row.getInteger(key) < 0 || row.getInteger(key) > 64) throw new IllegalArgumentException("Invalid UID stock"); }
        if (row.getLong("Commissioned") < 0 || row.getLong("LastDispatch") < -1) throw new IllegalArgumentException("Invalid UID timestamp");
    }
    private static void validateOperation(NBTTagCompound row) {
        identity(row, "Id", "Sensor", "Site", "Target"); require(row, "Owner", 8); FactionIds.requireValid(row.getString("Owner"));
        require(row, "Dimension", 3); require(row, "Goal", 4); require(row, "Position", 4); require(row, "Created", 4); require(row, "ContactAt", 4);
        require(row, "Fuse", 3); require(row, "Travel", 3); require(row, "State", 8); require(row, "Reason", 8);
        State.valueOf(row.getString("State"));
        if (row.getInteger("Fuse") < 0 || row.getInteger("Fuse") > 200 || row.getInteger("Travel") < 0
                || row.getInteger("Travel") > 72000 || row.getLong("Created") < 0 || row.getLong("ContactAt") < row.getLong("Created")
                || row.getString("Reason").length() > 256) throw new IllegalArgumentException("Invalid UID operation counters");
    }
    @Override protected void readValidated(NBTTagCompound root) {
        if (!root.hasKey("Version", 3) || root.getInteger("Version") != 1) throw new IllegalArgumentException("Unknown UID schema");
        Map<UUID, NBTTagCompound> ss = read(root, "Sensors", true, 4096), oo = read(root, "Operations", false, 16384);
        Set<UUID> activeSites = new HashSet<>();
        for (NBTTagCompound row : oo.values()) {
            NBTTagCompound sensor = ss.get(row.getUniqueId("Sensor"));
            if (sensor == null || !sensor.getUniqueId("Site").equals(row.getUniqueId("Site"))
                    || !sensor.getString("Owner").equals(row.getString("Owner")) || sensor.getInteger("Dimension") != row.getInteger("Dimension"))
                throw new IllegalArgumentException("Orphan UID operation");
            if (holds(row) && !activeSites.add(row.getUniqueId("Site"))) throw new IllegalArgumentException("Duplicate active UID site");
        }
        sensors.clear(); sensors.putAll(ss); operations.clear(); operations.putAll(oo);
    }
    private static Map<UUID, NBTTagCompound> read(NBTTagCompound root, String key, boolean sensor, int max) {
        if (!root.hasKey(key, 9)) throw new IllegalArgumentException("Missing UID list " + key);
        NBTTagList list = (NBTTagList)root.getTag(key);
        if (list.tagCount() > 0 && list.getTagType() != 10) throw new IllegalArgumentException("Wrong UID list type");
        if (list.tagCount() > max) throw new IllegalArgumentException("UID ledger capacity");
        Map<UUID, NBTTagCompound> result = new LinkedHashMap<>();
        for (int i = 0; i < list.tagCount(); i++) { NBTTagCompound row = list.getCompoundTagAt(i).copy();
            if (sensor) validateSensor(row); else validateOperation(row);
            if (result.put(row.getUniqueId("Id"), row) != null) throw new IllegalArgumentException("Duplicate UID record"); }
        return result;
    }
    @Override protected NBTTagCompound writeValidated(NBTTagCompound root) {
        root.setInteger("Version", 1); NBTTagList ss = new NBTTagList(), oo = new NBTTagList();
        sensors.values().forEach(row -> ss.appendTag(row.copy())); operations.values().forEach(row -> oo.appendTag(row.copy()));
        root.setTag("Sensors", ss); root.setTag("Operations", oo); return root;
    }
    public static void flush(WorldServer world) { world.getMinecraftServer().getWorld(0).getPerWorldStorage().saveAllData(); }
}
