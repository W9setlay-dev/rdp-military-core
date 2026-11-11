package com.rdp.militarycore.world;

import com.rdp.militarycore.faction.FactionIds;
import com.rdp.militarycore.player.FactionReconReport;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public final class FactionReconSavedData extends WorldSavedData {
    public static final String DATA_NAME = "rdp_military_core_recon";
    public static final long REPORT_LIFETIME_TICKS = 3L * 24000L;
    public static final int MAX_REPORTS_PER_FACTION = 50;
    public static final int MAX_LOGIN_DELIVERY_BATCH = 5;

    private static final int SCHEMA_VERSION = 1;
    private static final String VERSION_KEY = "SchemaVersion";
    private static final String FACTIONS_KEY = "Factions";
    private final Map<String, FactionReports> reportsByFaction = new HashMap<String, FactionReports>();

    public FactionReconSavedData(String name) {
        super(name);
    }

    public static FactionReconSavedData get(WorldServer world) {
        Objects.requireNonNull(world, "world");
        WorldServer overworld = world.getMinecraftServer().getWorld(0);
        MapStorage storage = overworld.getPerWorldStorage();
        FactionReconSavedData data = (FactionReconSavedData) storage.getOrLoadData(
                FactionReconSavedData.class, DATA_NAME);
        if (data == null) {
            data = new FactionReconSavedData(DATA_NAME);
            storage.setData(DATA_NAME, data);
        }
        return data;
    }

    public synchronized ReportEntry appendReport(String factionId, UUID reporterId, String reporterName,
                                                  long createdAt, FactionReconReport report) {
        String validFactionId = FactionIds.requireValid(factionId);
        Objects.requireNonNull(reporterId, "reporterId");
        Objects.requireNonNull(report, "report");
        if (reporterName == null || reporterName.trim().isEmpty() || reporterName.length() > 64) {
            throw new IllegalArgumentException("Reporter name must contain 1 to 64 characters.");
        }
        if (createdAt < 0L) {
            throw new IllegalArgumentException("Report creation time must not be negative.");
        }

        FactionReports factionReports = getOrCreateFaction(validFactionId);
        pruneExpired(factionReports, createdAt);
        long sequence = Math.addExact(factionReports.lastSequence, 1L);
        factionReports.lastSequence = sequence;
        ReportEntry entry = new ReportEntry(sequence, reporterId, reporterName, createdAt, report);
        factionReports.entries.add(entry);
        while (factionReports.entries.size() > MAX_REPORTS_PER_FACTION) {
            factionReports.entries.remove(0);
        }
        markDirty();
        return entry;
    }

    public synchronized List<ReportEntry> getReportsAfter(String factionId, long sequence, long now,
                                                          int limit) {
        String validFactionId = FactionIds.requireValid(factionId);
        if (sequence < 0L || limit < 1 || limit > MAX_LOGIN_DELIVERY_BATCH) {
            throw new IllegalArgumentException("Invalid recon report cursor or delivery batch size.");
        }
        FactionReports factionReports = reportsByFaction.get(validFactionId);
        if (factionReports == null) {
            return Collections.emptyList();
        }
        pruneExpired(factionReports, now);
        List<ReportEntry> result = new ArrayList<ReportEntry>();
        for (ReportEntry entry : factionReports.entries) {
            if (entry.sequence > sequence) {
                result.add(entry);
                if (result.size() == limit) {
                    break;
                }
            }
        }
        return Collections.unmodifiableList(result);
    }

    public synchronized long getLatestSequence(String factionId) {
        FactionReports factionReports = reportsByFaction.get(FactionIds.requireValid(factionId));
        return factionReports == null ? 0L : factionReports.lastSequence;
    }

    @Override
    public synchronized void readFromNBT(NBTTagCompound compound) {
        Objects.requireNonNull(compound, "compound");
        if (compound.hasKey(VERSION_KEY)
                && compound.getInteger(VERSION_KEY) != SCHEMA_VERSION) {
            throw new IllegalArgumentException("Unsupported faction recon schema version: "
                    + compound.getInteger(VERSION_KEY));
        }
        if (compound.hasKey(FACTIONS_KEY) && !compound.hasKey(FACTIONS_KEY, 9)) {
            throw new IllegalArgumentException(FACTIONS_KEY + " must be an NBT list.");
        }

        Map<String, FactionReports> loaded = new HashMap<String, FactionReports>();
        NBTTagList factions = compound.getTagList(FACTIONS_KEY, 10);
        for (int index = 0; index < factions.tagCount(); index++) {
            NBTTagCompound factionTag = factions.getCompoundTagAt(index);
            String factionId = requireString(factionTag, "FactionId");
            FactionIds.requireValid(factionId);
            requireLong(factionTag, "LastSequence");
            if (factionTag.hasKey("Reports") && !factionTag.hasKey("Reports", 9)) {
                throw new IllegalArgumentException("Reports must be an NBT list.");
            }

            FactionReports factionReports = new FactionReports();
            factionReports.lastSequence = factionTag.getLong("LastSequence");
            if (factionReports.lastSequence < 0L) {
                throw new IllegalArgumentException("LastSequence must not be negative.");
            }
            NBTTagList reportTags = factionTag.getTagList("Reports", 10);
            if (reportTags.tagCount() > MAX_REPORTS_PER_FACTION) {
                throw new IllegalArgumentException("Faction recon reports exceed the bounded limit.");
            }
            for (int reportIndex = 0; reportIndex < reportTags.tagCount(); reportIndex++) {
                ReportEntry entry = readEntry(reportTags.getCompoundTagAt(reportIndex));
                if (!factionReports.entries.isEmpty()
                        && factionReports.entries.get(factionReports.entries.size() - 1).sequence
                        >= entry.sequence) {
                    throw new IllegalArgumentException("Faction recon report sequences must be increasing.");
                }
                factionReports.entries.add(entry);
            }
            if (!factionReports.entries.isEmpty()
                    && factionReports.entries.get(factionReports.entries.size() - 1).sequence
                    > factionReports.lastSequence) {
                throw new IllegalArgumentException("LastSequence precedes a stored report.");
            }
            if (loaded.put(factionId, factionReports) != null) {
                throw new IllegalArgumentException("Duplicate faction recon data for " + factionId + ".");
            }
        }
        reportsByFaction.clear();
        reportsByFaction.putAll(loaded);
    }

    @Override
    public synchronized NBTTagCompound writeToNBT(NBTTagCompound compound) {
        Objects.requireNonNull(compound, "compound");
        compound.setInteger(VERSION_KEY, SCHEMA_VERSION);
        NBTTagList factions = new NBTTagList();
        List<String> factionIds = new ArrayList<String>(reportsByFaction.keySet());
        Collections.sort(factionIds);
        for (String factionId : factionIds) {
            FactionReports factionReports = reportsByFaction.get(factionId);
            NBTTagCompound factionTag = new NBTTagCompound();
            factionTag.setString("FactionId", factionId);
            factionTag.setLong("LastSequence", factionReports.lastSequence);
            NBTTagList reportTags = new NBTTagList();
            for (ReportEntry entry : factionReports.entries) {
                reportTags.appendTag(writeEntry(entry));
            }
            factionTag.setTag("Reports", reportTags);
            factions.appendTag(factionTag);
        }
        compound.setTag(FACTIONS_KEY, factions);
        return compound;
    }

    private FactionReports getOrCreateFaction(String factionId) {
        FactionReports reports = reportsByFaction.get(factionId);
        if (reports == null) {
            reports = new FactionReports();
            reportsByFaction.put(factionId, reports);
        }
        return reports;
    }

    private void pruneExpired(FactionReports factionReports, long now) {
        boolean removed = false;
        for (int index = factionReports.entries.size() - 1; index >= 0; index--) {
            long createdAt = factionReports.entries.get(index).createdAt;
            if (now >= createdAt && now - createdAt >= REPORT_LIFETIME_TICKS) {
                factionReports.entries.remove(index);
                removed = true;
            }
        }
        if (removed) {
            markDirty();
        }
    }

    private static NBTTagCompound writeEntry(ReportEntry entry) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setLong("Sequence", entry.sequence);
        tag.setString("ReporterUUID", entry.reporterId.toString());
        tag.setString("ReporterName", entry.reporterName);
        tag.setLong("CreatedAt", entry.createdAt);
        tag.setTag("Report", entry.report.writeToNbt());
        return tag;
    }

    private static ReportEntry readEntry(NBTTagCompound tag) {
        requireLong(tag, "Sequence");
        requireString(tag, "ReporterUUID");
        requireString(tag, "ReporterName");
        requireLong(tag, "CreatedAt");
        if (!tag.hasKey("Report", 10)) {
            throw new IllegalArgumentException("Missing recon report payload.");
        }
        long sequence = tag.getLong("Sequence");
        long createdAt = tag.getLong("CreatedAt");
        if (sequence < 1L || createdAt < 0L) {
            throw new IllegalArgumentException("Invalid recon report sequence or creation time.");
        }
        UUID reporterId;
        try {
            reporterId = UUID.fromString(tag.getString("ReporterUUID"));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Invalid recon report owner UUID.", exception);
        }
        String reporterName = tag.getString("ReporterName");
        if (reporterName.trim().isEmpty() || reporterName.length() > 64) {
            throw new IllegalArgumentException("Invalid recon report owner name.");
        }
        return new ReportEntry(sequence, reporterId, reporterName, createdAt,
                FactionReconReport.readFromNbt(tag.getCompoundTag("Report")));
    }

    private static String requireString(NBTTagCompound tag, String key) {
        if (!tag.hasKey(key, 8)) {
            throw new IllegalArgumentException("Missing string tag " + key + ".");
        }
        return tag.getString(key);
    }

    private static void requireLong(NBTTagCompound tag, String key) {
        if (!tag.hasKey(key, 4)) {
            throw new IllegalArgumentException("Missing long tag " + key + ".");
        }
    }

    private static final class FactionReports {
        private long lastSequence;
        private final List<ReportEntry> entries = new ArrayList<ReportEntry>();
    }

    public static final class ReportEntry {
        private final long sequence;
        private final UUID reporterId;
        private final String reporterName;
        private final long createdAt;
        private final FactionReconReport report;

        private ReportEntry(long sequence, UUID reporterId, String reporterName, long createdAt,
                            FactionReconReport report) {
            this.sequence = sequence;
            this.reporterId = reporterId;
            this.reporterName = reporterName;
            this.createdAt = createdAt;
            this.report = report;
        }

        public long getSequence() {
            return sequence;
        }

        public UUID getReporterId() {
            return reporterId;
        }

        public String getReporterName() {
            return reporterName;
        }

        public long getCreatedAt() {
            return createdAt;
        }

        public FactionReconReport getReport() {
            return report;
        }
    }
}
