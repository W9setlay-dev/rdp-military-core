package com.rdp.militarycore.warfare;

import net.minecraft.nbt.*;
import java.util.UUID;

/** Attached to a native node's NBT. Missing flight bodies stay reserved across unloading/restart. */
public final class AirDefenseNode {
    public static final String TAG = "RdpDefenseNode";
    private AirDefenseNode() {}
    public static boolean canFire(NBTTagCompound node, UUID target, Integer rounds) {
        if (rounds == null || rounds < 1 || !valid(node)) return false;
        NBTTagList rows = node.getTagList("Flights", 10);
        if (rows.tagCount() >= 512) return false;
        int flying = 0, shots = 0; boolean missed = false;
        for (int i = 0; i < rows.tagCount(); i++) {
            NBTTagCompound row = rows.getCompoundTagAt(i);
            boolean active = "IN_FLIGHT".equals(row.getString("State"));
            if (active) flying++;
            if (target.equals(row.getUniqueId("Target"))) {
                shots++; if (active || "HIT".equals(row.getString("State"))) return false;
                missed |= "MISS".equals(row.getString("State"));
            }
        }
        return flying < 2 && shots < 2 && (shots == 0 || missed && rounds >= 2);
    }
    public static void launched(NBTTagCompound node, UUID missile, UUID target, long tick) {
        if (!valid(node)) throw new IllegalArgumentException("Unknown or corrupt defense node schema");
        NBTTagList rows = node.getTagList("Flights", 10);
        for (int i = 0; i < rows.tagCount(); i++) if (missile.equals(rows.getCompoundTagAt(i).getUniqueId("Missile"))) return;
        if (rows.tagCount() >= 512) throw new IllegalStateException("Defense flight history capacity reached");
        NBTTagCompound row = new NBTTagCompound(); row.setUniqueId("Missile", missile); row.setUniqueId("Target", target);
        row.setString("State", "IN_FLIGHT"); row.setLong("Launched", tick); rows.appendTag(row);
        node.setInteger("Version", 1); node.setTag("Flights", rows);
    }
    private static boolean valid(NBTTagCompound node) {
        if (node.isEmpty()) return true;
        if (node.getInteger("Version") != 1 || !node.hasKey("Flights", 9)) return false;
        NBTTagList rows = node.getTagList("Flights", 10);
        if (rows.tagCount() != ((NBTTagList)node.getTag("Flights")).tagCount() || rows.tagCount() > 512) return false;
        java.util.Set<UUID> ids = new java.util.HashSet<>();
        for (int i = 0; i < rows.tagCount(); i++) {
            NBTTagCompound row = rows.getCompoundTagAt(i);
            if (!row.hasUniqueId("Missile") || !row.hasUniqueId("Target") || !row.hasKey("Launched", 4)
                    || row.getLong("Launched") < 0 || !java.util.Arrays.asList("IN_FLIGHT", "HIT", "MISS").contains(row.getString("State"))
                    || !ids.add(row.getUniqueId("Missile"))) return false;
        }
        return true;
    }
    public static void assessed(NBTTagCompound node, UUID missile, boolean intercepted, long tick) {
        NBTTagList rows = node.getTagList("Flights", 10);
        for (int i = 0; i < rows.tagCount(); i++) {
            NBTTagCompound row = rows.getCompoundTagAt(i);
            if (missile.equals(row.getUniqueId("Missile")) && "IN_FLIGHT".equals(row.getString("State"))) {
                row.setString("State", intercepted ? "HIT" : "MISS"); row.setLong("Assessed", tick); return;
            }
        }
    }
}
