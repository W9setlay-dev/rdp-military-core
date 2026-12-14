package com.rdp.militarycore.warfare;

import com.rdp.militarycore.faction.FactionIds;
import net.minecraft.nbt.*;
import java.util.*;

/** Incident-derived escalation and observed force weights. A clock tick never creates escalation. */
public final class FactionWarPolicy {
    public enum Action { STRIKE, CAPTURE, RESEARCH, ASSET_ATTACKED }
    public enum Force { HELICOPTER, ARTILLERY, LONG_RANGE, CONVOY, TUNNEL, INFANTRY, ARMOR }
    private final Map<UUID, NBTTagCompound> evidence = new LinkedHashMap<>();
    public boolean action(String faction, UUID receipt, Action action, long now) {
        return record(faction, receipt, "ACTION", action.name(), now);
    }
    public boolean force(String faction, UUID receipt, Force force, long now) {
        return record(faction, receipt, "FORCE", force.name(), now);
    }
    private boolean record(String faction, UUID receipt, String type, String kind, long now) {
        FactionIds.requireValid(faction); Objects.requireNonNull(receipt);
        if (now < 0) throw new IllegalArgumentException("Invalid war evidence time");
        NBTTagCompound prior = evidence.get(receipt);
        if (prior != null) {
            if (!faction.equals(prior.getString("Faction")) || !type.equals(prior.getString("Type")) || !kind.equals(prior.getString("Kind"))) throw new IllegalArgumentException("War evidence identity conflict");
            if ("FORCE".equals(type) && now - prior.getLong("Tick") >= 200) { prior.setLong("Tick", now); return true; }
            return false;
        }
        if (evidence.size() >= 16384) evidence.values().removeIf(row -> "FORCE".equals(row.getString("Type")) && now >= row.getLong("Tick") && now - row.getLong("Tick") > 24000);
        if (evidence.size() >= 16384) return false;
        NBTTagCompound row = new NBTTagCompound(); row.setUniqueId("Id", receipt); row.setString("Faction", faction);
        row.setString("Type", type); row.setString("Kind", kind); row.setLong("Tick", now); evidence.put(receipt, row); return true;
    }
    public int points(String faction) {
        int points = 0;
        for (NBTTagCompound row : evidence.values()) if (faction.equals(row.getString("Faction")) && "ACTION".equals(row.getString("Type"))) {
            Action action = Action.valueOf(row.getString("Kind")); points += action == Action.CAPTURE ? 3 : action == Action.RESEARCH ? 2 : 1;
        }
        return points;
    }
    public int tier(String faction) { int p = points(faction); return p >= 70 ? 4 : p >= 35 ? 3 : p >= 15 ? 2 : p >= 5 ? 1 : 0; }
    public Map<Force, Double> responses(String faction, long now) {
        EnumMap<Force, Integer> counts = new EnumMap<>(Force.class); for (Force force : Force.values()) counts.put(force, 1);
        for (NBTTagCompound row : evidence.values()) if (faction.equals(row.getString("Faction")) && "FORCE".equals(row.getString("Type"))
                && now >= row.getLong("Tick") && now - row.getLong("Tick") <= 24000) counts.merge(Force.valueOf(row.getString("Kind")), 1, Integer::sum);
        double total = counts.values().stream().mapToInt(Integer::intValue).sum(); EnumMap<Force, Double> result = new EnumMap<>(Force.class);
        counts.forEach((force, count) -> result.put(force, count / total)); return Collections.unmodifiableMap(result);
    }
    public NBTTagCompound write() {
        NBTTagCompound root = new NBTTagCompound(); root.setInteger("Version", 1); NBTTagList rows = new NBTTagList(); evidence.values().forEach(row -> rows.appendTag(row.copy())); root.setTag("Evidence", rows); return root;
    }
    public static FactionWarPolicy read(NBTTagCompound root) {
        if (root.getInteger("Version") != 1 || !root.hasKey("Evidence", 9)) throw new IllegalArgumentException("Unsupported faction war policy");
        FactionWarPolicy result = new FactionWarPolicy(); NBTTagList rows = SavedLists.require(root, "Evidence", 10);
        if (rows.tagCount() > 16384) throw new IllegalArgumentException("War evidence capacity exceeded");
        for (int i = 0; i < rows.tagCount(); i++) {
            NBTTagCompound row = rows.getCompoundTagAt(i);
            if (!row.hasUniqueId("Id") || !row.hasKey("Tick", 4)) throw new IllegalArgumentException("Incomplete war evidence");
            if (result.evidence.containsKey(row.getUniqueId("Id"))) throw new IllegalArgumentException("Duplicate war evidence");
            if ("ACTION".equals(row.getString("Type"))) Action.valueOf(row.getString("Kind"));
            else if ("FORCE".equals(row.getString("Type"))) Force.valueOf(row.getString("Kind"));
            else throw new IllegalArgumentException("Unknown war evidence type");
            if (!result.record(row.getString("Faction"), row.getUniqueId("Id"), row.getString("Type"), row.getString("Kind"), row.getLong("Tick"))) throw new IllegalArgumentException("Duplicate war evidence");
        }
        return result;
    }
}
