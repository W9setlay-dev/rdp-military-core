package com.rdp.militarycore.simulation;

import net.minecraft.nbt.NBTTagCompound;

import java.util.UUID;

/** One reserved unit for the single authored Old Factory repair revision. */
public final class SiteRepair {
    public enum Status { RESERVED, INTERRUPTED, COMMITTED, RELEASED, REVIEW }

    static final int COST = 1;
    public final UUID operator;
    public final String faction;
    public final Status status;
    public final String receipt;

    SiteRepair(UUID operator, String faction) {
        this(operator, faction, Status.RESERVED, "");
    }

    private SiteRepair(UUID operator, String faction, Status status, String receipt) {
        if (status == Status.COMMITTED ? !receipt.matches("[0-9a-f]{64}") : !receipt.isEmpty()) {
            throw new IllegalArgumentException("Invalid repair receipt");
        }
        this.operator = operator;
        this.faction = faction;
        this.status = status;
        this.receipt = receipt;
    }

    public boolean isPending() {
        return status == Status.RESERVED || status == Status.INTERRUPTED;
    }

    SiteRepair withOutcome(Status next, String receipt) {
        return new SiteRepair(operator, faction, next, receipt);
    }

    NBTTagCompound write() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setUniqueId("Operator", operator);
        tag.setString("Faction", faction);
        tag.setString("Status", status.name());
        tag.setString("Receipt", receipt);
        return tag;
    }

    static SiteRepair read(NBTTagCompound tag) {
        return new SiteRepair(SimulationData.requireUuid(tag, "Operator"),
                com.rdp.militarycore.faction.FactionIds.requireValid(tag.getString("Faction")),
                Status.valueOf(tag.getString("Status")), tag.getString("Receipt"));
    }
}
