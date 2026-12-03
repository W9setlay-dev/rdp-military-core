package com.rdp.militarycore.simulation;

import com.rdp.militarycore.claims.SiteAction;
import com.rdp.militarycore.faction.FactionIds;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;

import java.util.Objects;
import java.util.UUID;

/** Durable, deduplicated evidence of a verified player action at a faction site. */
public final class PlayerIncident {
    public enum Kind { RESTRICTED_ACCESS, UNAUTHORIZED_ENTRY, UNAUTHORIZED_EXTRACTION, HOSTILE_DAMAGE }

    public final UUID id;
    public final UUID player;
    public final UUID site;
    public final String faction;
    public final String policyRevision;
    public final Kind kind;
    public final SiteAction action;
    public final long observedAt;
    public final int reputationDelta;
    public final BlockPos position;

    PlayerIncident(UUID id, UUID player, UUID site, String faction, String policyRevision, Kind kind,
                   SiteAction action, long observedAt, int reputationDelta, BlockPos position) {
        this.id = Objects.requireNonNull(id, "id");
        this.player = Objects.requireNonNull(player, "player");
        this.site = Objects.requireNonNull(site, "site");
        this.faction = FactionIds.requireValid(faction);
        if (policyRevision == null || !policyRevision.matches("[a-f0-9]{64}")) {
            throw new IllegalArgumentException("Invalid incident policy revision");
        }
        this.policyRevision = policyRevision;
        this.kind = Objects.requireNonNull(kind, "kind");
        this.action = Objects.requireNonNull(action, "action");
        if (observedAt < 0 || reputationDelta >= 0 || reputationDelta < -100) {
            throw new IllegalArgumentException("Invalid player incident");
        }
        this.observedAt = observedAt;
        this.reputationDelta = reputationDelta;
        this.position = position == null ? null : position.toImmutable();
    }

    NBTTagCompound write() {
        NBTTagCompound row = new NBTTagCompound();
        row.setUniqueId("Id", id);
        row.setUniqueId("Player", player);
        row.setUniqueId("Site", site);
        row.setString("Faction", faction);
        row.setString("PolicyRevision", policyRevision);
        row.setString("Kind", kind.name());
        row.setString("Action", action.name());
        row.setLong("ObservedAt", observedAt);
        row.setInteger("ReputationDelta", reputationDelta);
        if (position != null) {
            row.setIntArray("Position", new int[]{position.getX(), position.getY(), position.getZ()});
        }
        return row;
    }

    static PlayerIncident read(NBTTagCompound row) {
        BlockPos position = null;
        if (row.hasKey("Position", 11)) {
            int[] coordinates = row.getIntArray("Position");
            if (coordinates.length != 3) throw new IllegalArgumentException("Invalid incident position");
            position = new BlockPos(coordinates[0], coordinates[1], coordinates[2]);
        } else if (row.hasKey("Position")) {
            throw new IllegalArgumentException("Invalid incident position type");
        }
        return new PlayerIncident(SimulationData.requireUuid(row, "Id"),
                SimulationData.requireUuid(row, "Player"), SimulationData.requireUuid(row, "Site"),
                row.getString("Faction"), row.getString("PolicyRevision"), Kind.valueOf(row.getString("Kind")),
                SiteAction.valueOf(row.getString("Action")),
                SimulationData.requireLong(row, "ObservedAt"),
                SimulationData.requireInt(row, "ReputationDelta"), position);
    }
}
