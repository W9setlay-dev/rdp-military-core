package com.rdp.militarycore.ai.learning;

import com.rdp.militarycore.faction.FactionIds;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Policy version 1. Only confirmed damage in this faction's own site can influence the policy. */
public final class FactionExperienceLedger {
    public static final int BASELINE = 400;
    private static final int MAXIMUM = 900;
    private static final int STEP = 50;
    private static final long DAY = 24_000;
    private static final long CONFIDENCE_WINDOW = 3 * DAY;
    private static final long DECAY_WINDOW = 10 * DAY;
    private static final int EVIDENCE_LIMIT = 8;
    private static final int EVIDENCE_THRESHOLD = 3;

    public final String faction;
    public final long adjustedAt;
    private final int weight;
    private final List<Damage> observations;

    public FactionExperienceLedger(String faction) {
        this(faction, -1, BASELINE, Collections.emptyList());
    }

    private FactionExperienceLedger(String faction, long adjustedAt, int weight, List<Damage> observations) {
        this.faction = FactionIds.requireValid(faction);
        this.adjustedAt = adjustedAt;
        this.weight = weight;
        this.observations = Collections.unmodifiableList(observations);
    }

    public FactionExperienceLedger observeDamage(UUID receipt, long now) {
        return observeVerified(receipt, now);
    }

    public FactionExperienceLedger observeVerified(UUID receipt, long now) {
        if (now < 0 || !observations.isEmpty() && now < observations.get(observations.size() - 1).tick
                || observations.stream().anyMatch(row -> row.receipt.equals(receipt))) return this;
        List<Damage> next = new ArrayList<>(observations);
        if (next.size() == EVIDENCE_LIMIT) next.remove(0);
        next.add(new Damage(receipt, now));
        long eligible = next.stream().filter(row -> row.tick > adjustedAt && now - row.tick < CONFIDENCE_WINDOW).count();
        if (eligible >= EVIDENCE_THRESHOLD && (adjustedAt < 0 || now - adjustedAt >= DAY)) {
            return new FactionExperienceLedger(faction, now, Math.min(MAXIMUM, weightAt(now) + STEP), next);
        }
        return new FactionExperienceLedger(faction, adjustedAt, weight, next);
    }

    public int weightAt(long now) {
        if (adjustedAt < 0 || now < adjustedAt) return BASELINE;
        long remaining = Math.max(0, DECAY_WINDOW - (now - adjustedAt));
        return BASELINE + (int) ((weight - BASELINE) * remaining / DECAY_WINDOW);
    }

    public int extraDutyTicks(long now) {
        return 2 * (weightAt(now) - BASELINE);
    }

    public String describe(long now) {
        long eligible = observations.stream().filter(row -> row.tick > adjustedAt && row.tick <= now
                && now - row.tick < CONFIDENCE_WINDOW).count();
        return "Maintenance policy v1 for " + faction + " weight " + weightAt(now) + "/1000"
                + ", extra engineer duty " + extraDutyTicks(now) + " ticks"
                + ", last adjustment " + adjustedAt + ", fresh evidence " + eligible + "/" + EVIDENCE_THRESHOLD;
    }

    public List<String> describeEvidence() {
        List<String> lines = new ArrayList<>();
        observations.forEach(row -> lines.add("Confirmed facility damage " + row.receipt + " at tick " + row.tick));
        return Collections.unmodifiableList(lines);
    }

    public boolean receiptsMatch(java.util.function.Predicate<UUID> valid) {
        return observations.stream().allMatch(row -> valid.test(row.receipt));
    }

    public NBTTagCompound write() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("Version", 1);
        tag.setString("Faction", faction);
        tag.setLong("AdjustedAt", adjustedAt);
        tag.setInteger("Weight", weight);
        NBTTagList evidence = new NBTTagList();
        for (Damage row : observations) {
            NBTTagCompound item = new NBTTagCompound();
            item.setUniqueId("Receipt", row.receipt);
            item.setLong("Tick", row.tick);
            evidence.appendTag(item);
        }
        tag.setTag("Evidence", evidence);
        return tag;
    }

    public static FactionExperienceLedger read(NBTTagCompound tag) {
        if (tag.getInteger("Version") != 1 || !tag.hasKey("Weight", 3) || !tag.hasKey("AdjustedAt", 4)
                || !tag.hasKey("Evidence", 9)) {
            throw new IllegalArgumentException("Invalid maintenance policy record");
        }
        int weight = tag.getInteger("Weight");
        long adjustedAt = tag.getLong("AdjustedAt");
        NBTTagList evidence = tag.getTagList("Evidence", 10);
        if (weight < BASELINE || weight > MAXIMUM || adjustedAt < -1 || (adjustedAt == -1 && weight != BASELINE)
                || evidence.tagCount() != ((NBTTagList) tag.getTag("Evidence")).tagCount()
                || evidence.tagCount() == 0 || evidence.tagCount() > EVIDENCE_LIMIT) {
            throw new IllegalArgumentException("Out of bounds maintenance policy");
        }
        List<Damage> observations = new ArrayList<>();
        Set<UUID> seen = new HashSet<>();
        long prior = -1;
        for (int i = 0; i < evidence.tagCount(); i++) {
            NBTTagCompound item = evidence.getCompoundTagAt(i);
            long tick = item.getLong("Tick");
            if (!item.hasKey("Tick", 4) || tick < 0 || tick < prior || !item.hasUniqueId("Receipt")
                    || !seen.add(item.getUniqueId("Receipt"))) {
                throw new IllegalArgumentException("Invalid maintenance evidence");
            }
            observations.add(new Damage(item.getUniqueId("Receipt"), tick));
            prior = tick;
        }
        if (adjustedAt > prior) throw new IllegalArgumentException("Maintenance policy predates its evidence");
        return new FactionExperienceLedger(tag.getString("Faction"), adjustedAt, weight, observations);
    }

    private static final class Damage {
        final UUID receipt;
        final long tick;

        Damage(UUID receipt, long tick) {
            this.receipt = receipt;
            this.tick = tick;
        }
    }
}
