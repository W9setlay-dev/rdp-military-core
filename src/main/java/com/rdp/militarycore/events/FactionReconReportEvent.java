package com.rdp.militarycore.events;

import com.rdp.militarycore.FactionEvent;
import com.rdp.militarycore.faction.FactionIds;
import com.rdp.militarycore.player.FactionReconReport;

import java.util.Objects;
import java.util.UUID;

public final class FactionReconReportEvent implements FactionEvent {
    private final String factionId;
    private final UUID reporterId;
    private final String reporterName;
    private final long createdAt;
    private final FactionReconReport report;

    public FactionReconReportEvent(String factionId, UUID reporterId, String reporterName,
                                   long createdAt, FactionReconReport report) {
        this.factionId = FactionIds.requireValid(factionId);
        this.reporterId = Objects.requireNonNull(reporterId, "reporterId");
        if (reporterName == null || reporterName.trim().isEmpty() || reporterName.length() > 64) {
            throw new IllegalArgumentException("Reporter name must contain 1 to 64 characters.");
        }
        if (createdAt < 0L) {
            throw new IllegalArgumentException("Report creation time must not be negative.");
        }
        this.reporterName = reporterName;
        this.createdAt = createdAt;
        this.report = Objects.requireNonNull(report, "report");
    }

    public String getFactionId() {
        return factionId;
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
