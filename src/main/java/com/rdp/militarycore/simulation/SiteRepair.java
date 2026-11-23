package com.rdp.militarycore.simulation;

import net.minecraft.nbt.NBTTagCompound;

import java.util.UUID;

/** Stock reservation and native effect record for the Old Factory's fixed repair revision. */
public final class SiteRepair {
    public enum Status { RESERVED, INTERRUPTED, COMMITTED, RELEASED, REVIEW }
    public enum Phase { PREPARED, SUBMITTED, OBSERVED, SETTLED, RECONCILE_NEEDED }

    static final int COST = 1;
    public final UUID operator;
    public final UUID mission;
    public final String faction;
    public final Status status;
    public final Phase phase;
    public final String receipt;
    public final String reason;

    SiteRepair(UUID operator, UUID mission, String faction) {
        this(operator, mission, faction, Status.RESERVED, Phase.PREPARED, "", "");
    }

    private SiteRepair(UUID operator, UUID mission, String faction, Status status, Phase phase, String receipt,
                       String reason) {
        this.operator = operator;
        this.mission = mission;
        this.faction = faction;
        this.status = status;
        this.phase = phase;
        this.receipt = receipt;
        this.reason = reason;
        boolean validPhase = isPending() ? phase == Phase.PREPARED || phase == Phase.SUBMITTED || phase == Phase.OBSERVED
                : phase == (status == Status.REVIEW ? Phase.RECONCILE_NEEDED : Phase.SETTLED);
        boolean needsReceipt = status == Status.COMMITTED || phase == Phase.OBSERVED;
        boolean validReceipt = receipt.isEmpty() ? !needsReceipt
                : (needsReceipt || status == Status.REVIEW) && receipt.matches("[0-9a-f]{64}");
        if (!validPhase || !validReceipt
                || (status == Status.REVIEW ? !reason.matches("[A-Z_]{1,64}") : !reason.isEmpty())) {
            throw new IllegalArgumentException("Invalid repair effect record");
        }
    }

    public boolean isPending() {
        return status == Status.RESERVED || status == Status.INTERRUPTED;
    }

    SiteRepair interrupt() {
        return new SiteRepair(operator, mission, faction, Status.INTERRUPTED, phase, receipt, "");
    }

    SiteRepair submitted() {
        return new SiteRepair(operator, mission, faction, status, Phase.SUBMITTED, "", "");
    }

    SiteRepair observed(String receipt) {
        return new SiteRepair(operator, mission, faction, status, Phase.OBSERVED, receipt, "");
    }

    SiteRepair close(Status outcome, String reason) {
        return new SiteRepair(operator, mission, faction, outcome,
                outcome == Status.REVIEW ? Phase.RECONCILE_NEEDED : Phase.SETTLED,
                outcome == Status.RELEASED ? "" : receipt, reason);
    }

    NBTTagCompound write() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setUniqueId("Operator", operator);
        if (mission != null) tag.setUniqueId("Mission", mission);
        tag.setString("Faction", faction);
        tag.setString("Status", status.name());
        tag.setString("Phase", phase.name());
        tag.setString("Receipt", receipt);
        if (!reason.isEmpty()) tag.setString("Reason", reason);
        return tag;
    }

    static SiteRepair read(NBTTagCompound tag) {
        Status status = Status.valueOf(tag.getString("Status"));
        // Older pending rows had no durable dispatch fence. They may already have a Rewriter job.
        Phase phase = tag.hasKey("Phase") ? Phase.valueOf(tag.getString("Phase"))
                : legacyPhase(status);
        String reason = status == Status.REVIEW && !tag.hasKey("Phase") ? "LEGACY_REVIEW" : tag.getString("Reason");
        return new SiteRepair(SimulationData.requireUuid(tag, "Operator"),
                tag.hasKey("MissionMost") || tag.hasKey("MissionLeast") ? SimulationData.requireUuid(tag, "Mission") : null,
                com.rdp.militarycore.faction.FactionIds.requireValid(tag.getString("Faction")),
                status, phase, tag.getString("Receipt"), reason);
    }

    private static Phase legacyPhase(Status status) {
        switch (status) {
            case RESERVED:
            case INTERRUPTED:
                return Phase.SUBMITTED;
            case REVIEW:
                return Phase.RECONCILE_NEEDED;
            default:
                return Phase.SETTLED;
        }
    }
}
