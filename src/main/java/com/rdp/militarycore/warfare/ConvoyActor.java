package com.rdp.militarycore.warfare;

import com.rdp.militarycore.faction.FactionIds;
import net.minecraft.nbt.*;
import net.minecraft.util.math.BlockPos;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;

/** Composite actor carried by its existing command vehicle's entity NBT; never spawns replacement members. */
public final class ConvoyActor {
    public static final String TAG = "RdpConvoy";
    public static final String MEMBER_TAG = "RdpConvoyMember";
    public enum Role { COMMAND, ESCORT, LOGISTICS, RADAR }
    public enum Phase { ASSEMBLING, MOVE, HALT, DEFEND, BREAK_CONTACT, REGROUP, RETURNING_EMPTY, DELIVERED, RETURNED, RECOVERED, LOST, RECONCILE_NEEDED }
    public final UUID id, origin, destination, command;
    public final String faction;
    public final int dimension, units;
    public final long started;
    public final BlockPos pickup, drop;
    public final Map<UUID, Role> members;
    public final List<BlockPos> route;
    public final Phase phase;
    public final int cursor;
    public final long stoppedAt;
    public final String reason;
    public ConvoyActor(UUID id, UUID origin, UUID destination, String faction, int dimension, int units, long started,
                       BlockPos pickup, BlockPos drop, Map<UUID, Role> members, List<BlockPos> route) {
        this(id, origin, destination, faction, dimension, units, started, pickup, drop, members, route, Phase.ASSEMBLING, 0, started, "assembly");
    }
    private ConvoyActor(UUID id, UUID origin, UUID destination, String faction, int dimension, int units, long started,
                        BlockPos pickup, BlockPos drop, Map<UUID, Role> members, List<BlockPos> route,
                        Phase phase, int cursor, long stoppedAt, String reason) {
        this.id = Objects.requireNonNull(id); this.origin = Objects.requireNonNull(origin); this.destination = Objects.requireNonNull(destination);
        this.faction = FactionIds.requireValid(faction); this.dimension = dimension; this.units = units; this.started = started;
        if (origin.equals(destination) || units < 1 || units > 384 || started < 0 || stoppedAt < started || reason == null || !reason.matches("[a-z_]{1,64}")
                || members.size() < 4 || members.size() > 11 || route.isEmpty() || route.size() > 260 || cursor < 0 || cursor >= route.size()) throw new IllegalArgumentException("Invalid convoy bounds");
        EnumMap<Role, Integer> counts = new EnumMap<>(Role.class); UUID leader = null;
        for (Map.Entry<UUID, Role> member : members.entrySet()) {
            Objects.requireNonNull(member.getKey()); Objects.requireNonNull(member.getValue()); counts.merge(member.getValue(), 1, Integer::sum);
            if (member.getValue() == Role.COMMAND) leader = member.getKey();
        }
        if (counts.getOrDefault(Role.COMMAND, 0) != 1 || counts.getOrDefault(Role.ESCORT, 0) < 1 || counts.getOrDefault(Role.ESCORT, 0) > 3
                || counts.getOrDefault(Role.LOGISTICS, 0) < 2 || counts.getOrDefault(Role.LOGISTICS, 0) > 6 || counts.getOrDefault(Role.RADAR, 0) > 1
                || units > counts.getOrDefault(Role.LOGISTICS, 0) * 64) throw new IllegalArgumentException("Convoy requires one command, 1-3 escorts, 2-6 cargo vehicles and at most one radar");
        this.command = leader; this.pickup = bounded(pickup); this.drop = bounded(drop);
        LinkedHashMap<UUID, Role> ordered = new LinkedHashMap<>(); ordered.put(leader, Role.COMMAND);
        members.forEach((member, role) -> { if (role != Role.COMMAND) ordered.put(member, role); });
        this.members = Collections.unmodifiableMap(ordered);
        List<BlockPos> points = new ArrayList<>(); BlockPos last = null;
        for (BlockPos point : route) {
            BlockPos p = bounded(point); if (last != null && last.distanceSq(p) > 64 * 64) throw new IllegalArgumentException("Discontinuous convoy route");
            points.add(p); last = p;
        }
        if (points.get(0).distanceSq(pickup) > 64 * 64 || last.distanceSq(drop) > 64 * 64) throw new IllegalArgumentException("Convoy route misses endpoints");
        this.route = Collections.unmodifiableList(points); this.phase = Objects.requireNonNull(phase); this.cursor = cursor; this.stoppedAt = stoppedAt; this.reason = reason;
    }
    public boolean terminal() { return phase == Phase.DELIVERED || phase == Phase.RETURNED || phase == Phase.RECOVERED || phase == Phase.LOST; }
    public ConvoyActor advance(Phase next, int cursor, long now, String reason) {
        if (terminal() || now < stoppedAt || cursor < this.cursor && next != Phase.BREAK_CONTACT && next != Phase.REGROUP && next != Phase.RETURNING_EMPTY) throw new IllegalArgumentException("Invalid convoy transition");
        long stopped = next == Phase.MOVE || phase == Phase.MOVE || next != phase ? now : stoppedAt;
        return new ConvoyActor(id, origin, destination, faction, dimension, units, started, pickup, drop, members, route, next, cursor, stopped, reason);
    }
    public double radarScale(long now, int spinup) {
        if (terminal() || phase == Phase.RECONCILE_NEEDED) return 0;
        return phase == Phase.MOVE || phase == Phase.RETURNING_EMPTY || phase == Phase.BREAK_CONTACT || now < stoppedAt || now - stoppedAt < spinup ? .35 : 1;
    }
    /** Recover forward progress from a unique nearest route segment, never a waypoint behind the body. */
    public int restoredCursor(BlockPos position) {
        double closest = Double.POSITIVE_INFINITY;
        int cursor = -1; boolean ambiguous = false;
        for (int i = 0; i < route.size() - 1; i++) {
            BlockPos from = route.get(i), to = route.get(i + 1);
            double dx = (double)to.getX() - from.getX(), dy = (double)to.getY() - from.getY(), dz = (double)to.getZ() - from.getZ();
            double length = dx * dx + dy * dy + dz * dz;
            if (length == 0) continue;
            double px = (double)position.getX() - from.getX(), py = (double)position.getY() - from.getY(), pz = (double)position.getZ() - from.getZ();
            double fraction = Math.max(0, Math.min(1, (px * dx + py * dy + pz * dz) / length));
            double x = px - fraction * dx, y = py - fraction * dy, z = pz - fraction * dz;
            double distance = x * x + y * y + z * z;
            int next = fraction <= 0 ? i : i + 1;
            if (distance < closest - 1.0e-6) { closest = distance; cursor = next; ambiguous = false; }
            else if (Math.abs(distance - closest) <= 1.0e-6 && cursor != next) ambiguous = true;
        }
        if (cursor < 0 || closest > 16 * 16 || ambiguous) throw new IllegalArgumentException("Original convoy route progress is ambiguous or too distant");
        return cursor;
    }
    /** Park the column along its local approach, rather than compressing every body onto one goal. */
    public BlockPos parkingPosition(BlockPos rally, boolean returning, int index) {
        if (index < 0 || index >= members.size()) throw new IllegalArgumentException("Unknown convoy parking member");
        for (int i = 0; i < route.size(); i++) {
            BlockPos approach = route.get(returning ? i : route.size() - 1 - i);
            double dx = (double)rally.getX() - approach.getX(), dz = (double)rally.getZ() - approach.getZ(), length = Math.sqrt(dx * dx + dz * dz);
            if (length > .01) return bounded(new BlockPos(rally.getX() - dx / length * index * 12, rally.getY(), rally.getZ() - dz / length * index * 12));
        }
        throw new IllegalArgumentException("Convoy parking requires a horizontal approach");
    }

    /** Stable cargo provenance excludes transient route progress and defense posture. */
    public String revision() {
        StringBuilder text = new StringBuilder().append(id).append('/').append(origin).append('/').append(destination).append('/').append(faction)
                .append('/').append(dimension).append('/').append(units).append('/').append(started).append('/').append(pickup.toLong()).append('/').append(drop.toLong());
        members.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e -> text.append('/').append(e.getKey()).append(':').append(e.getValue()));
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(text.toString().getBytes(StandardCharsets.UTF_8)); StringBuilder result = new StringBuilder(64);
            for (byte b : hash) { result.append(Character.forDigit((b >>> 4) & 15, 16)); result.append(Character.forDigit(b & 15, 16)); } return result.toString();
        } catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
    public NBTTagCompound write() {
        NBTTagCompound root = new NBTTagCompound(); root.setInteger("Version", 1); root.setUniqueId("Id", id); root.setUniqueId("Origin", origin); root.setUniqueId("Destination", destination);
        root.setString("Faction", faction); root.setInteger("Dimension", dimension); root.setInteger("Units", units); root.setLong("Started", started);
        root.setLong("Pickup", pickup.toLong()); root.setLong("Drop", drop.toLong()); root.setString("Phase", phase.name()); root.setInteger("Cursor", cursor); root.setLong("StoppedAt", stoppedAt); root.setString("Reason", reason);
        NBTTagList rows = new NBTTagList(); members.forEach((id, role) -> { NBTTagCompound row = new NBTTagCompound(); row.setUniqueId("Id", id); row.setString("Role", role.name()); rows.appendTag(row); }); root.setTag("Members", rows);
        NBTTagList points = new NBTTagList(); route.forEach(p -> points.appendTag(new NBTTagLong(p.toLong()))); root.setTag("Route", points); return root;
    }
    public static ConvoyActor read(NBTTagCompound root) {
        if (root.getInteger("Version") != 1) throw new IllegalArgumentException("Unsupported convoy data");
        for (String name : new String[]{"Id", "Origin", "Destination"}) if (!root.hasUniqueId(name)) throw new IllegalArgumentException("Missing convoy identity");
        for (String name : new String[]{"Pickup", "Drop", "Started", "StoppedAt"}) if (!root.hasKey(name, 4)) throw new IllegalArgumentException("Missing convoy time/position");
        for (String name : new String[]{"Dimension", "Units", "Cursor"}) if (!root.hasKey(name, 3)) throw new IllegalArgumentException("Missing convoy number");
        NBTTagList rows = SavedLists.require(root, "Members", 10), points = SavedLists.require(root, "Route", 4);
        if (rows.tagCount() > 11 || points.tagCount() > 260) throw new IllegalArgumentException("Convoy capacity exceeded");
        Map<UUID, Role> members = new LinkedHashMap<>();
        for (int i = 0; i < rows.tagCount(); i++) { NBTTagCompound row = rows.getCompoundTagAt(i);
            if (!row.hasUniqueId("Id") || members.put(row.getUniqueId("Id"), Role.valueOf(row.getString("Role"))) != null) throw new IllegalArgumentException("Duplicate convoy member"); }
        List<BlockPos> route = new ArrayList<>(); for (int i = 0; i < points.tagCount(); i++) route.add(BlockPos.fromLong(((NBTTagLong)points.get(i)).getLong()));
        return new ConvoyActor(root.getUniqueId("Id"), root.getUniqueId("Origin"), root.getUniqueId("Destination"), root.getString("Faction"), root.getInteger("Dimension"), root.getInteger("Units"), root.getLong("Started"),
                BlockPos.fromLong(root.getLong("Pickup")), BlockPos.fromLong(root.getLong("Drop")), members, route, Phase.valueOf(root.getString("Phase")), root.getInteger("Cursor"), root.getLong("StoppedAt"), root.getString("Reason"));
    }
    private static BlockPos bounded(BlockPos p) {
        Objects.requireNonNull(p); if (Math.abs((long)p.getX()) > 29999999 || Math.abs((long)p.getZ()) > 29999999 || p.getY() < 1 || p.getY() > 252) throw new IllegalArgumentException("Invalid convoy coordinate"); return p.toImmutable();
    }
}
