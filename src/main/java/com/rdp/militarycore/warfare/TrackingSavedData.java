package com.rdp.militarycore.warfare;

import com.rdp.militarycore.faction.FactionIds;
import com.rdp.militarycore.persistence.ValidatedSavedData;
import net.minecraft.nbt.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Durable ownership and source evidence. EventExecution remains the owner of launch/stock receipts. */
public final class TrackingSavedData extends ValidatedSavedData {
    private static final String NAME = "rdp_military_tracking";
    private final Map<UUID, NBTTagCompound> satellites = new LinkedHashMap<>(), sources = new LinkedHashMap<>();
    public TrackingSavedData(String name) { super(name); }
    public static TrackingSavedData get(WorldServer world) {
        return load(world.getMinecraftServer().getWorld(0), TrackingSavedData.class, NAME, () -> new TrackingSavedData(NAME));
    }
    public static UUID identity(String value) { return UUID.nameUUIDFromBytes(value.getBytes(StandardCharsets.UTF_8)); }
    public static UUID reconId(UUID id) { return identity("projectile-recon/" + id); }
    public List<NBTTagCompound> satellites() { return copies(satellites); }
    public List<NBTTagCompound> sources() { return copies(sources); }
    private static List<NBTTagCompound> copies(Map<UUID, NBTTagCompound> map) {
        List<NBTTagCompound> result = new ArrayList<>(); map.values().forEach(row -> result.add(row.copy())); return result;
    }
    public NBTTagCompound source(UUID id, boolean recon) {
        if (!recon) { NBTTagCompound row = sources.get(id); return row == null ? null : row.copy(); }
        for (Map.Entry<UUID, NBTTagCompound> entry : sources.entrySet()) if (reconId(entry.getKey()).equals(id)) return entry.getValue().copy();
        return null;
    }
    public UUID enroll(String owner, UUID site, int dimension, BlockPos station, int frequency) {
        FactionIds.requireValid(owner); Objects.requireNonNull(site); Objects.requireNonNull(station);
        UUID id = identity("satellite/" + frequency);
        NBTTagCompound row = new NBTTagCompound(); row.setUniqueId("Id", id); row.setUniqueId("Site", site);
        row.setString("Owner", owner); row.setInteger("Dimension", dimension); row.setLong("Station", station.toLong()); row.setInteger("Frequency", frequency);
        validateSatellite(row);
        NBTTagCompound existing = satellites.get(id);
        if (existing != null && !existing.equals(row)) throw new IllegalArgumentException("Satellite already enrolled; remove its binding before reassignment");
        for (NBTTagCompound other : satellites.values()) if (other.getInteger("Dimension") == dimension && other.getLong("Station") == station.toLong()
                && !other.getUniqueId("Id").equals(id)) throw new IllegalArgumentException("Ground station already enrolled");
        if (existing == null && satellites.size() >= 256) throw new IllegalStateException("Satellite enrollment capacity reached");
        satellites.put(id, row); markDirty(); return id;
    }
    public boolean removeSatellite(UUID id) { boolean changed = satellites.remove(id) != null; if (changed) markDirty(); return changed; }
    public UUID evidence(String defender, String hostile, int dimension, UUID projectile, UUID actor, BlockPos position,
                         boolean launch, long now, int cooldown) {
        return evidence(defender, hostile, dimension, projectile, actor, position, launch, now, cooldown,
                1 << ThreatBoard.Sensor.RADAR.ordinal(), .85, 16);
    }
    public UUID evidence(String defender, String hostile, int dimension, UUID projectile, UUID actor, BlockPos position,
                         boolean launch, long now, int cooldown, int sensorMask, double confidence, double uncertainty) {
        FactionIds.requireValid(defender); FactionIds.requireValid(hostile);
        if (defender.equals(hostile) || now < 0 || cooldown < 1 || sensorMask <= 0 || sensorMask >= 1 << ThreatBoard.Sensor.values().length
                || !Double.isFinite(confidence) || confidence <= 0 || confidence > 1 || !Double.isFinite(uncertainty) || uncertainty < 0 || uncertainty > 32)
            throw new IllegalArgumentException("Invalid source evidence");
        UUID id = identity("source/" + defender + "/" + dimension + "/" + projectile);
        if (sources.containsKey(id)) return id;
        for (NBTTagCompound previous : sources.values()) if (previous.getString("Owner").equals(defender) && previous.getInteger("Dimension") == dimension) {
            NBTTagList salvo = previous.getTagList("Salvo", 10);
            for (int i = 0; i < salvo.tagCount(); i++) if (projectile.equals(salvo.getCompoundTagAt(i).getUniqueId("Projectile"))) return previous.getUniqueId("Id");
        }
        for (NBTTagCompound previous : sources.values()) {
            if (!previous.getString("Owner").equals(defender) || previous.getInteger("Dimension") != dimension
                    || !previous.getString("Hostile").equals(hostile)) continue;
            boolean same = actor != null && previous.hasUniqueId("Actor") && actor.equals(previous.getUniqueId("Actor"))
                    || BlockPos.fromLong(previous.getLong("Position")).distanceSq(position) <= 32D * 32D;
            if (same && (now < previous.getLong("ObservedAt") || now - previous.getLong("ObservedAt") < cooldown)) {
                NBTTagList salvo = previous.getTagList("Salvo", 10);
                if (salvo.tagCount() >= 256) return null;
                NBTTagCompound member = new NBTTagCompound(); member.setUniqueId("Projectile", projectile); salvo.appendTag(member);
                markDirty(); return previous.getUniqueId("Id");
            }
        }
        if (sources.size() >= 4096) return null;
        NBTTagCompound row = new NBTTagCompound(); row.setUniqueId("Id", id); row.setUniqueId("Projectile", projectile);
        row.setString("Owner", defender); row.setString("Hostile", hostile); row.setInteger("Dimension", dimension);
        row.setLong("Position", position.toLong()); row.setLong("ObservedAt", now); row.setLong("ConfirmedAt", launch ? now : -1);
        row.setBoolean("LaunchObserved", launch); row.setString("Reason", launch ? "observed_launch" : "recon_confirmation_required");
        row.setBoolean("Threatened", false); row.setLong("ThreatAt", -1);
        row.setInteger("SensorMask", sensorMask); row.setDouble("Confidence", confidence); row.setDouble("Uncertainty", uncertainty);
        NBTTagList salvo = new NBTTagList(); NBTTagCompound member = new NBTTagCompound(); member.setUniqueId("Projectile", projectile); salvo.appendTag(member);
        row.setTag("Salvo", salvo);
        if (actor != null) row.setUniqueId("Actor", actor);
        validateSource(row); sources.put(id, row); markDirty(); return id;
    }
    /** A seen launch is not attack authority until a current track threatens a friendly site or vehicle. */
    public boolean threaten(String owner, int dimension, UUID projectile, long tick) {
        FactionIds.requireValid(owner);
        if (tick < 0) return false;
        for (NBTTagCompound row : sources.values()) {
            if (!owner.equals(row.getString("Owner")) || row.getInteger("Dimension") != dimension || tick < row.getLong("ObservedAt")) continue;
            NBTTagList salvo = row.getTagList("Salvo", 10);
            for (int i = 0; i < salvo.tagCount(); i++) if (projectile.equals(salvo.getCompoundTagAt(i).getUniqueId("Projectile"))) {
                if (!row.getBoolean("Threatened")) { row.setBoolean("Threatened", true); row.setLong("ThreatAt", tick); markDirty(); }
                return true;
            }
        }
        return false;
    }
    /** Confirmation must come from a fresh actual hostile contact, never a search-area arrival receipt. */
    public boolean confirm(UUID id, UUID actor, BlockPos observed, long tick) {
        return confirm(id, actor, observed, tick, .85, ThreatBoard.Sensor.VISUAL);
    }
    public boolean confirm(UUID id, UUID actor, BlockPos observed, long tick, double confidence, ThreatBoard.Sensor sensor) {
        if (!Double.isFinite(confidence) || confidence <= 0 || confidence > 1
                || sensor != ThreatBoard.Sensor.VISUAL && sensor != ThreatBoard.Sensor.SATELLITE)
            throw new IllegalArgumentException("Invalid source confirmation");
        NBTTagCompound row = sources.get(id);
        if (row == null || tick < row.getLong("ObservedAt") || tick <= row.getLong("ConfirmedAt")
                || row.hasUniqueId("Actor") && !actor.equals(row.getUniqueId("Actor"))
                || BlockPos.fromLong(row.getLong("Position")).distanceSq(observed) > 16D * 16D) return false;
        row.setUniqueId("Actor", actor); row.setLong("Position", observed.toLong()); row.setLong("ConfirmedAt", tick);
        row.setDouble("Confidence", confidence); row.setDouble("Uncertainty", 1);
        row.setInteger("SensorMask", row.getInteger("SensorMask") | 1 << sensor.ordinal());
        row.setString("Reason", "source_recon_confirmed"); markDirty(); return true;
    }
    public void reason(UUID id, String reason) {
        NBTTagCompound row = sources.get(id);
        if (row != null && !reason.equals(row.getString("Reason"))) { row.setString("Reason", reason); markDirty(); }
    }
    public static boolean fresh(NBTTagCompound row, long now, int lifetime, boolean recon) {
        long observed = row.getLong("ObservedAt"), confirmed = row.getLong("ConfirmedAt");
        return now >= observed && now - observed < lifetime && (recon || confirmed >= observed && now >= confirmed && now - confirmed < lifetime);
    }
    private static void validateSatellite(NBTTagCompound row) {
        FactionIds.requireValid(row.getString("Owner"));
        if (!row.hasUniqueId("Id") || !row.hasUniqueId("Site") || !row.hasKey("Dimension", 3) || !row.hasKey("Station", 4)
                || !row.hasKey("Frequency", 3) || !identity("satellite/" + row.getInteger("Frequency")).equals(row.getUniqueId("Id")))
            throw new IllegalArgumentException("Malformed satellite enrollment");
    }
    private static void validateSource(NBTTagCompound row) {
        String owner = FactionIds.requireValid(row.getString("Owner")), hostile = FactionIds.requireValid(row.getString("Hostile"));
        if (owner.equals(hostile) || !row.hasUniqueId("Id") || !row.hasUniqueId("Projectile") || !row.hasKey("Dimension", 3)
                || !row.hasKey("Position", 4) || !row.hasKey("ObservedAt", 4) || row.getLong("ObservedAt") < 0
                || !row.hasKey("ConfirmedAt", 4) || row.getLong("ConfirmedAt") < -1
                || row.getLong("ConfirmedAt") >= 0 && row.getLong("ConfirmedAt") < row.getLong("ObservedAt")
                || !identity("source/" + owner + "/" + row.getInteger("Dimension") + "/" + row.getUniqueId("Projectile")).equals(row.getUniqueId("Id"))
                || row.getString("Reason").isEmpty() || row.getString("Reason").length() > 128)
            throw new IllegalArgumentException("Malformed projectile source");
        if (!row.hasKey("SensorMask", 3) || row.getInteger("SensorMask") <= 0 || row.getInteger("SensorMask") >= 1 << ThreatBoard.Sensor.values().length
                || !row.hasKey("Confidence", 6) || !Double.isFinite(row.getDouble("Confidence")) || row.getDouble("Confidence") <= 0 || row.getDouble("Confidence") > 1
                || !row.hasKey("Uncertainty", 6) || !Double.isFinite(row.getDouble("Uncertainty")) || row.getDouble("Uncertainty") < 0 || row.getDouble("Uncertainty") > 32)
            throw new IllegalArgumentException("Malformed source confidence");
        if (!row.hasKey("Threatened", 1) || !row.hasKey("ThreatAt", 4)
                || (row.getBoolean("Threatened") ? row.getLong("ThreatAt") < row.getLong("ObservedAt") : row.getLong("ThreatAt") != -1))
            throw new IllegalArgumentException("Malformed incoming threat receipt");
        NBTTagList salvo = SavedLists.require(row, "Salvo", 10); Set<UUID> seen = new HashSet<>();
        if (salvo.tagCount() < 1 || salvo.tagCount() > 256) throw new IllegalArgumentException("Invalid salvo size");
        for (int i = 0; i < salvo.tagCount(); i++) {
            NBTTagCompound member = salvo.getCompoundTagAt(i);
            if (!member.hasUniqueId("Projectile") || !seen.add(member.getUniqueId("Projectile"))) throw new IllegalArgumentException("Duplicate salvo projectile");
        }
        if (!seen.contains(row.getUniqueId("Projectile"))) throw new IllegalArgumentException("Missing original source projectile");
    }
    @Override protected void readValidated(NBTTagCompound root) {
        if (root.getInteger("Version") != 1 || !root.hasKey("Satellites", 9) || !root.hasKey("Sources", 9)) throw new IllegalArgumentException("Unsupported tracking ledger");
        Map<UUID, NBTTagCompound> parsedSatellites = new LinkedHashMap<>(), parsedSources = new LinkedHashMap<>();
        NBTTagList list = SavedLists.require(root, "Satellites", 10);
        if (list.tagCount() > 256) throw new IllegalArgumentException("Satellite capacity exceeded");
        Set<String> stations = new HashSet<>();
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound row = list.getCompoundTagAt(i); validateSatellite(row);
            if (parsedSatellites.put(row.getUniqueId("Id"), row.copy()) != null
                    || !stations.add(row.getInteger("Dimension") + "/" + row.getLong("Station"))) throw new IllegalArgumentException("Duplicate satellite binding");
        }
        list = SavedLists.require(root, "Sources", 10);
        if (list.tagCount() > 4096) throw new IllegalArgumentException("Source capacity exceeded");
        Set<String> projectiles = new HashSet<>();
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound row = list.getCompoundTagAt(i); validateSource(row);
            if (parsedSources.put(row.getUniqueId("Id"), row.copy()) != null) throw new IllegalArgumentException("Duplicate projectile source");
            NBTTagList salvo = row.getTagList("Salvo", 10);
            for (int j = 0; j < salvo.tagCount(); j++) if (!projectiles.add(row.getString("Owner") + "/" + row.getInteger("Dimension")
                    + "/" + salvo.getCompoundTagAt(j).getUniqueId("Projectile"))) throw new IllegalArgumentException("Projectile reused by another source");
        }
        satellites.clear(); satellites.putAll(parsedSatellites); sources.clear(); sources.putAll(parsedSources);
    }
    @Override protected NBTTagCompound writeValidated(NBTTagCompound root) {
        root.setInteger("Version", 1); NBTTagList sat = new NBTTagList(), evidence = new NBTTagList();
        satellites.values().forEach(row -> sat.appendTag(row.copy())); sources.values().forEach(row -> evidence.appendTag(row.copy()));
        root.setTag("Satellites", sat); root.setTag("Sources", evidence); return root;
    }
}
