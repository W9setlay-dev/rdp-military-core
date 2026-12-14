package com.rdp.militarycore.warfare;

import com.rdp.militarycore.event.EventSpawnType;
import com.rdp.militarycore.faction.FactionIds;
import java.util.*;
import net.minecraft.util.math.BlockPos;

/** One server-tick admission view across existing owners; it does not replace their durable receipts. */
public final class MissionBudget {
    public enum Category { OTHER, CAS, STRATEGIC, SEAD, INTERDICTION }
    private static final class Reservation {
        final String faction; final int dimension; final Category category;
        Reservation(String faction, int dimension, Category category) { this.faction = faction; this.dimension = dimension; this.category = category; }
        boolean matches(String faction, int dimension, Category category) { return Objects.equals(this.faction, faction) && this.dimension == dimension && this.category == category; }
    }
    private final Map<String, Reservation> rows = new LinkedHashMap<>();
    private final Set<String> granted = new HashSet<>();
    private static final class Target {
        final int dimension; final BlockPos position; final boolean active; final long changed;
        Target(int dimension, BlockPos position, boolean active, long changed) { this.dimension = dimension; this.position = position == null ? null : position.toImmutable(); this.active = active; this.changed = changed; }
    }
    private final Map<String, Target> targets = new LinkedHashMap<>();
    public void occupy(String id, int dimension, BlockPos target, boolean active, long changed) {
        if (changed < 0 || targets.size() >= 65536 && !targets.containsKey(id)) throw new IllegalArgumentException("Invalid target reservation");
        Target prior = targets.get(id);
        if (prior != null && (prior.dimension != dimension || !Objects.equals(prior.position, target))) throw new IllegalArgumentException("Target reservation identity conflict");
        targets.put(id, new Target(dimension, target, active, changed));
    }
    public boolean reserve(String id, String faction, int dimension, Category category, BlockPos target, boolean attack, long now, WarfareConfig policy) {
        if (attack) {
            if (target == null || now < 0) return false;
            Target previous = targets.get(id);
            if (previous != null && (previous.dimension != dimension || !target.equals(previous.position))) return false;
            for (Map.Entry<String, Target> entry : targets.entrySet()) {
                Target row = entry.getValue(); if (entry.getKey().equals(id) || row.dimension != dimension) continue;
                if (!row.active && now >= row.changed && now - row.changed >= policy.deconflictionTicks) continue;
                if (row.position == null || Math.floorDiv(row.position.getX(), policy.gridSize) == Math.floorDiv(target.getX(), policy.gridSize)
                        && Math.floorDiv(row.position.getZ(), policy.gridSize) == Math.floorDiv(target.getZ(), policy.gridSize)) return false;
            }
        }
        boolean accepted = reserve(id, faction, dimension, category, policy);
        if (accepted && attack) occupy(id, dimension, target, true, now);
        return accepted;
    }
    public void add(String id, String faction, int dimension, Category category) {
        Objects.requireNonNull(id); if (faction != null) faction = FactionIds.requireValid(faction);
        Reservation previous = rows.get(id);
        if (previous != null && !previous.matches(faction, dimension, category)) throw new IllegalArgumentException("Mission reservation identity conflict");
        if (rows.size() >= 65536 && previous == null) throw new IllegalStateException("Mission admission capacity reached");
        rows.put(id, new Reservation(faction, dimension, category));
    }
    public boolean reserve(String id, String faction, int dimension, Category category, WarfareConfig policy) {
        faction = FactionIds.requireValid(faction); Objects.requireNonNull(category);
        Reservation prior = rows.get(id);
        if (prior != null) return granted.contains(id) && prior.matches(faction, dimension, category);
        int sameFaction = 0, sameDimension = 0, sameCategory = 0;
        for (Reservation row : rows.values()) {
            if (row.faction == null || faction.equals(row.faction)) {
                sameFaction++;
                if (row.category == null || row.category == category) sameCategory++;
            }
            if (row.dimension == dimension) sameDimension++;
        }
        int limit = category == Category.STRATEGIC ? policy.strategicLimit : category == Category.SEAD ? policy.seadLimit
                : category == Category.INTERDICTION ? policy.interdictionLimit : category == Category.CAS ? policy.casLimit : 128;
        if (rows.size() >= 65536 || sameFaction >= policy.factionLimit || sameDimension >= policy.dimensionLimit || category != Category.OTHER && sameCategory >= limit) return false;
        add(id, faction, dimension, category); granted.add(id); return true;
    }
    public static Category profile(StrikeLedgerSavedData.Profile profile) {
        switch (profile) {
            case CAS: case BAI: return Category.CAS;
            case STRATEGIC: return Category.STRATEGIC;
            case SEAD: return Category.SEAD;
            case INTERDICTION: return Category.INTERDICTION;
            default: return Category.OTHER;
        }
    }
    public static Category event(EventSpawnType type) {
        switch (type) {
            case WARTECH_CRUISE_MISSILE: case WARTECH_ISKANDER_MISSILE: case HBM_MISSILE: return Category.STRATEGIC;
            case WARTECH_LOITERING_MUNITION: case WARTECH_MULTI_DRONE_STRIKE: return Category.INTERDICTION;
            default: return Category.OTHER;
        }
    }
    public static boolean attack(EventSpawnType type) { return type != EventSpawnType.WARTECH_UAV && type != EventSpawnType.WARTECH_AIR_DEFENSE_NETWORK && type != EventSpawnType.SITE_PATROL && type != EventSpawnType.SITE_TRANSPORT; }
    public static boolean attack(StrikeLedgerSavedData.Profile profile) { return profile != StrikeLedgerSavedData.Profile.RECON && profile != StrikeLedgerSavedData.Profile.CAP && profile != StrikeLedgerSavedData.Profile.TRANSPORT && profile != StrikeLedgerSavedData.Profile.MEDEVAC; }
}
