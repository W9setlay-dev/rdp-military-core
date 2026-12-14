package com.rdp.militarycore.warfare;

import com.rdp.militarycore.faction.FactionIds;
import net.minecraft.nbt.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** A mission is distinct from its reusable airframe and from the provider's flight-control record. */
public final class StrikeLedgerSavedData extends com.rdp.militarycore.persistence.ValidatedSavedData {
    private static final String NAME = "rdp_military_strikes";
    public enum Phase { PLANNED, ASSEMBLING, STAGED, IN_FLIGHT, ON_STATION, ENGAGED, RTB, RECOVERED, RETIRED, ABORTED, DESTROYED, RECONCILE_NEEDED }
    public enum Profile { CAS, BAI, SEAD, STRIKE, STRATEGIC, RECON, INTERDICTION, CAP, TRANSPORT, MEDEVAC }
    private final Map<UUID, NBTTagCompound> operations = new LinkedHashMap<>();
    private final Map<UUID, NBTTagCompound> airframes = new LinkedHashMap<>();
    public StrikeLedgerSavedData(String name) { super(name); }
    public static StrikeLedgerSavedData get(WorldServer world) {
        if (world.isRemote || !world.getMinecraftServer().isCallingFromMinecraftThread()) throw new IllegalStateException("Strike access requires server thread");
        return load(world.getMinecraftServer().getWorld(0), StrikeLedgerSavedData.class, NAME, () -> new StrikeLedgerSavedData(NAME));
    }
    public static UUID identity(String definition, UUID operation) {
        return UUID.nameUUIDFromBytes((definition + ":" + operation).getBytes(StandardCharsets.UTF_8));
    }
    public NBTTagCompound find(UUID id) { NBTTagCompound row = operations.get(id); return row == null ? null : row.copy(); }
    public NBTTagCompound airframe(UUID id) { NBTTagCompound row = airframes.get(id); return row == null ? null : row.copy(); }
    public List<NBTTagCompound> records() { List<NBTTagCompound> rows = new ArrayList<>(); operations.values().forEach(row -> rows.add(row.copy())); return rows; }
    public NBTTagCompound plan(String definition, UUID operation, String faction, int dimension, UUID site, UUID aircraft,
                               UUID pilot, Profile profile, BlockPos target, long now, WarfareConfig policy) {
        if (definition == null || !definition.matches("[a-z0-9_:.-]{1,128}") || now < 0) throw new IllegalArgumentException("Invalid strike identity");
        FactionIds.requireValid(faction); Objects.requireNonNull(site); Objects.requireNonNull(aircraft); Objects.requireNonNull(pilot); Objects.requireNonNull(profile);
        UUID id = identity(definition, operation);
        NBTTagCompound prior = operations.get(id);
        if (prior != null) {
            if (!faction.equals(prior.getString("Faction")) || !aircraft.equals(prior.getUniqueId("Aircraft"))
                    || !pilot.equals(prior.getUniqueId("Pilot")) || !site.equals(prior.getUniqueId("Site"))
                    || profile != Profile.valueOf(prior.getString("Profile")) || dimension != prior.getInteger("Dimension")
                    || target.toLong() != prior.getLong("Target")) throw new IllegalArgumentException("Strike identity conflict");
            return prior.copy();
        }
        if (operations.size() >= 16384 || !airframes.containsKey(aircraft) && airframes.size() >= 4096) throw new IllegalArgumentException("Strike ledger full");
        NBTTagCompound airframe = airframes.get(aircraft);
        if (airframe != null && (!faction.equals(airframe.getString("Faction")) || airframe.getBoolean("Destroyed")
                || airframe.getBoolean("Retired") || now < airframe.getLong("ReadyAt"))) throw new IllegalArgumentException("Airframe unavailable or in turnaround");
        int factionCount = 0, dimensionCount = 0, categoryCount = 0;
        for (NBTTagCompound row : operations.values()) {
            Phase phase = Phase.valueOf(row.getString("Phase"));
            boolean active = !terminal(phase) || phase == Phase.RECONCILE_NEEDED || row.getBoolean("RecoveryPending");
            if (active && (aircraft.equals(row.getUniqueId("Aircraft")) || pilot.equals(row.getUniqueId("Pilot")))) throw new IllegalArgumentException("Airframe or pilot already reserved");
            if (active) {
                if (row.getInteger("Dimension") == dimension) dimensionCount++;
                if (faction.equals(row.getString("Faction"))) {
                    factionCount++;
                    if (category(Profile.valueOf(row.getString("Profile"))).equals(category(profile))) categoryCount++;
                }
            }
            if (attack(profile) && attack(Profile.valueOf(row.getString("Profile"))) && row.getInteger("Dimension") == dimension
                    && !row.getBoolean("AssessedFailed") && phase != Phase.ABORTED && phase != Phase.RECONCILE_NEEDED
                    && sameGrid(BlockPos.fromLong(row.getLong("Target")), target, policy.gridSize)
                    && (active || now - row.getLong("ChangedAt") < policy.deconflictionTicks)) throw new IllegalArgumentException("Target grid reserved");
        }
        int limit = profile == Profile.STRATEGIC ? policy.strategicLimit : profile == Profile.SEAD ? policy.seadLimit
                : profile == Profile.INTERDICTION ? policy.interdictionLimit : policy.casLimit;
        if (factionCount >= policy.factionLimit || dimensionCount >= policy.dimensionLimit || categoryCount >= limit) throw new IllegalArgumentException("Mission concurrency limit");
        NBTTagCompound row = new NBTTagCompound(); row.setUniqueId("Id", id); row.setUniqueId("Operation", operation);
        row.setString("Definition", definition); row.setString("Faction", faction); row.setInteger("Dimension", dimension);
        row.setUniqueId("Site", site); row.setUniqueId("Aircraft", aircraft); row.setUniqueId("Pilot", pilot);
        row.setString("Profile", profile.name()); row.setString("Phase", Phase.PLANNED.name());
        row.setLong("Target", target.toLong()); row.setLong("CreatedAt", now); row.setLong("ChangedAt", now); row.setString("Reason", "admitted");
        operations.put(id, row);
        if (airframe == null) {
            airframe = new NBTTagCompound(); airframe.setUniqueId("Id", aircraft); airframe.setString("Serial", "RDP-" + aircraft);
            airframe.setString("Faction", faction); airframe.setLong("FlightTicks", 0); airframe.setInteger("Missions", 0); airframe.setLong("ReadyAt", 0);
            airframes.put(aircraft, airframe);
        }
        markDirty(); return row.copy();
    }
    public boolean advance(UUID id, Phase next, long now, String receipt) {
        NBTTagCompound row = require(id); Phase current = Phase.valueOf(row.getString("Phase"));
        if (current == next) return false;
        if (!permits(current, next) || now < row.getLong("ChangedAt") || receipt == null || receipt.isEmpty() || receipt.length() > 256) throw new IllegalArgumentException("Invalid strike transition " + current + " -> " + next);
        NBTTagCompound airframe = airframes.get(row.getUniqueId("Aircraft")).copy();
        if (next == Phase.RECOVERED) {
            airframe.setLong("FlightTicks", Math.addExact(airframe.getLong("FlightTicks"), Math.max(0, now - row.getLong("AirborneAt"))));
            airframe.setInteger("Missions", Math.addExact(airframe.getInteger("Missions"), 1));
            airframe.setLong("ReadyAt", Math.addExact(now, 200));
        }
        if (next == Phase.DESTROYED) airframe.setBoolean("Destroyed", true);
        if (next == Phase.RETIRED) airframe.setBoolean("Retired", true);
        airframes.put(row.getUniqueId("Aircraft"), airframe);
        row.setString("Phase", next.name()); row.setLong("ChangedAt", now); row.setString("Reason", receipt);
        if (next == Phase.IN_FLIGHT) row.setLong("AirborneAt", now);
        markDirty(); return true;
    }
    public boolean cancel(UUID id, long now) {
        return cancel(id, now, false);
    }
    public boolean cancel(UUID id, long now, boolean requireRecovery) {
        NBTTagCompound row = require(id); Phase phase = Phase.valueOf(row.getString("Phase"));
        if (phase == Phase.ABORTED) return false;
        if (phase != Phase.PLANNED && phase != Phase.ASSEMBLING && phase != Phase.STAGED && phase != Phase.IN_FLIGHT && phase != Phase.ON_STATION) throw new IllegalArgumentException("Mission cannot cancel in " + phase);
        boolean changed = advance(id, Phase.ABORTED, now, "operator_cancelled");
        row.setBoolean("RecoveryPending", phase == Phase.IN_FLIGHT || phase == Phase.ON_STATION || requireRecovery);
        return changed;
    }
    public void confirmCancelledRecovery(UUID id, long now, boolean destroyed) {
        NBTTagCompound row = require(id);
        if (!"ABORTED".equals(row.getString("Phase")) || !row.getBoolean("RecoveryPending")) return;
        row.setBoolean("RecoveryPending", false); row.setLong("ChangedAt", now); row.setString("Reason", destroyed ? "cancelled_airframe_destroyed" : "cancelled_airframe_landed");
        NBTTagCompound airframe = airframes.get(row.getUniqueId("Aircraft"));
        if (destroyed) airframe.setBoolean("Destroyed", true); else airframe.setLong("ReadyAt", Math.addExact(now, 200)); markDirty();
    }
    public void assessFailure(UUID id, String nativeReceipt) {
        NBTTagCompound row = require(id); if (nativeReceipt == null || nativeReceipt.isEmpty()) throw new IllegalArgumentException("Native assessment required");
        row.setBoolean("AssessedFailed", true); row.setString("Assessment", nativeReceipt); markDirty();
    }
    /** Explicit reconciliation releases the lease without certifying a successful mission or a native kill. */
    public boolean resolve(UUID id, long now, boolean retire) {
        NBTTagCompound row = require(id);
        String receipt = retire ? "operator_retired_unresolved_airframe" : "native_parked_reconciliation";
        if (receipt.equals(row.getString("Reason")) && (retire ? "RETIRED" : "ABORTED").equals(row.getString("Phase"))) return false;
        if (!"RECONCILE_NEEDED".equals(row.getString("Phase")) || now < row.getLong("ChangedAt")) throw new IllegalArgumentException("Only an unresolved mission can be reconciled");
        long ready = Math.addExact(now, 200);
        NBTTagCompound frame = airframes.get(row.getUniqueId("Aircraft"));
        if (retire) frame.setBoolean("Retired", true); else frame.setLong("ReadyAt", ready);
        row.setString("Phase", retire ? "RETIRED" : "ABORTED"); row.setString("Reason", receipt);
        row.setBoolean("RecoveryPending", false); row.setLong("ChangedAt", now); markDirty(); return true;
    }
    private NBTTagCompound require(UUID id) { NBTTagCompound row = operations.get(id); if (row == null) throw new IllegalArgumentException("Unknown strike"); return row; }
    public static boolean terminal(Phase phase) { return phase == Phase.RECOVERED || phase == Phase.RETIRED || phase == Phase.ABORTED || phase == Phase.DESTROYED || phase == Phase.RECONCILE_NEEDED; }
    private static boolean permits(Phase from, Phase to) {
        if (terminal(from)) return from == Phase.RECOVERED && to == Phase.RETIRED;
        if (to == Phase.RECONCILE_NEEDED) return true;
        if (to == Phase.DESTROYED) return from.ordinal() >= Phase.IN_FLIGHT.ordinal();
        if (to == Phase.ABORTED) return from.ordinal() < Phase.ENGAGED.ordinal();
        if (to == Phase.RTB) return from == Phase.IN_FLIGHT || from == Phase.ON_STATION || from == Phase.ENGAGED;
        return to.ordinal() == from.ordinal() + 1;
    }
    private static boolean attack(Profile profile) { return profile != Profile.RECON && profile != Profile.CAP && profile != Profile.TRANSPORT && profile != Profile.MEDEVAC; }
    private static String category(Profile profile) { return profile == Profile.CAS || profile == Profile.BAI ? "CAS" : profile.name(); }
    private static boolean sameGrid(BlockPos a, BlockPos b, int size) { return Math.floorDiv(a.getX(), size) == Math.floorDiv(b.getX(), size) && Math.floorDiv(a.getZ(), size) == Math.floorDiv(b.getZ(), size); }
    @Override protected void readValidated(NBTTagCompound root) {
        if (root.getInteger("Version") != 1 || !root.hasKey("Operations", 9) || !root.hasKey("Airframes", 9)) throw new IllegalArgumentException("Unsupported strike ledger");
        Map<UUID, NBTTagCompound> parsed = new LinkedHashMap<>(), frames = new LinkedHashMap<>();
        NBTTagList rows = SavedLists.require(root, "Airframes", 10); if (rows.tagCount() > 4096) throw new IllegalArgumentException("Airframe capacity exceeded");
        for (int i = 0; i < rows.tagCount(); i++) {
            NBTTagCompound row = rows.getCompoundTagAt(i); FactionIds.requireValid(row.getString("Faction"));
            if (!row.hasUniqueId("Id") || row.getString("Serial").isEmpty() || !row.hasKey("FlightTicks", 4) || row.getLong("FlightTicks") < 0
                    || !row.hasKey("Missions", 3) || row.getInteger("Missions") < 0 || !row.hasKey("ReadyAt", 4) || row.getLong("ReadyAt") < 0
                    || frames.put(row.getUniqueId("Id"), row.copy()) != null) throw new IllegalArgumentException("Malformed airframe");
        }
        Set<UUID> reservedFrames = new HashSet<>(), reservedPilots = new HashSet<>();
        rows = SavedLists.require(root, "Operations", 10); if (rows.tagCount() > 16384) throw new IllegalArgumentException("Strike capacity exceeded");
        for (int i = 0; i < rows.tagCount(); i++) {
            NBTTagCompound row = rows.getCompoundTagAt(i); FactionIds.requireValid(row.getString("Faction"));
            Phase phase = Phase.valueOf(row.getString("Phase")); Profile.valueOf(row.getString("Profile"));
            if (!row.hasUniqueId("Id") || !row.hasUniqueId("Operation") || !row.hasUniqueId("Site") || !row.hasUniqueId("Aircraft") || !row.hasUniqueId("Pilot")
                    || !identity(row.getString("Definition"), row.getUniqueId("Operation")).equals(row.getUniqueId("Id"))
                    || !row.getString("Definition").matches("[a-z0-9_:.-]{1,128}") || !row.hasKey("Dimension", 3) || !row.hasKey("Target", 4)
                    || !row.hasKey("CreatedAt", 4) || row.getLong("CreatedAt") < 0 || !row.hasKey("ChangedAt", 4)
                    || row.getLong("ChangedAt") < row.getLong("CreatedAt") || row.getString("Reason").isEmpty()
                    || !frames.containsKey(row.getUniqueId("Aircraft")) || parsed.put(row.getUniqueId("Id"), row.copy()) != null) throw new IllegalArgumentException("Malformed strike");
            if (!row.getString("Faction").equals(frames.get(row.getUniqueId("Aircraft")).getString("Faction"))
                    || row.getBoolean("RecoveryPending") && phase != Phase.ABORTED) throw new IllegalArgumentException("Strike ownership or recovery conflict");
            if ((!terminal(phase) || phase == Phase.RECONCILE_NEEDED || row.getBoolean("RecoveryPending"))
                    && (!reservedFrames.add(row.getUniqueId("Aircraft")) || !reservedPilots.add(row.getUniqueId("Pilot")))) throw new IllegalArgumentException("Duplicate active airframe or pilot");
        }
        operations.clear(); operations.putAll(parsed); airframes.clear(); airframes.putAll(frames);
    }
    @Override protected NBTTagCompound writeValidated(NBTTagCompound root) {
        root.setInteger("Version", 1); NBTTagList rows = new NBTTagList(); operations.values().forEach(row -> rows.appendTag(row.copy())); root.setTag("Operations", rows);
        NBTTagList frames = new NBTTagList(); airframes.values().forEach(row -> frames.appendTag(row.copy())); root.setTag("Airframes", frames); return root;
    }
}
