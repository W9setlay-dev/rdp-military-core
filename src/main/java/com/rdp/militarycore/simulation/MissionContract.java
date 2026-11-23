package com.rdp.militarycore.simulation;

import com.rdp.militarycore.config.ConfigSnapshot;
import com.rdp.militarycore.faction.FactionIds;
import net.minecraft.nbt.NBTTagCompound;

import java.util.Arrays;
import java.util.UUID;

/** A mission pins its issuer, revision and rewards at acceptance. */
public final class MissionContract {
    public enum Phase { ACCEPTED, INSPECTED, COMPLETED, ABANDONED, EXPIRED, FAILED }

    public final UUID id;
    public final UUID player;
    public final UUID site;
    public final String definition;
    public final String faction;
    public final String revision;
    public final int reputation;
    public final int trust;
    public final int credits;
    public final int cooldown;
    public final long deadline;
    public final long changedAt;
    public final Phase phase;

    static boolean supports(ConfigSnapshot.Mission definition) {
        return ("site_inspection".equals(definition.type)
                && definition.objectives.equals(Arrays.asList("accept_contract", "inspect_site", "report_result"))
                || "work_order".equals(definition.type)
                && definition.objectives.equals(Arrays.asList("accept_contract", "visit_facility",
                "complete_repair_checks", "report_result")));
    }

    MissionContract(UUID player, SimulationData.Site site, String definition, String revision,
                    ConfigSnapshot.Mission rules, long now) {
        this(UUID.randomUUID(), player, site.id, definition, site.owner, revision, rules.reputationReward,
                rules.trustReward, rules.creditReward, rules.cooldownTicks, Math.addExact(now, rules.deadlineTicks),
                now, Phase.ACCEPTED);
    }

    private MissionContract(UUID id, UUID player, UUID site, String definition, String faction, String revision,
                            int reputation, int trust, int credits, int cooldown, long deadline, long changedAt,
                            Phase phase) {
        if (!definition.matches("[a-z][a-z0-9_]{0,63}") || !revision.matches("[0-9a-f]{64}")
                || reputation < -100 || reputation > 100 || trust < -100 || trust > 100
                || credits < 0 || cooldown < 0 || deadline <= 0 || changedAt < 0
                || (phase == Phase.EXPIRED ? changedAt < deadline : changedAt >= deadline)) {
            throw new IllegalArgumentException("Invalid saved mission contract");
        }
        this.id = id;
        this.player = player;
        this.site = site;
        this.definition = definition;
        this.faction = FactionIds.requireValid(faction);
        this.revision = revision;
        this.reputation = reputation;
        this.trust = trust;
        this.credits = credits;
        this.cooldown = cooldown;
        this.deadline = deadline;
        this.changedAt = changedAt;
        this.phase = phase;
    }

    public boolean isOpen() {
        return phase == Phase.ACCEPTED || phase == Phase.INSPECTED;
    }

    MissionContract advance(Phase next, long now) {
        if (!isOpen() || now < changedAt) {
            throw new IllegalArgumentException("Invalid mission transition");
        }
        return new MissionContract(id, player, site, definition, faction, revision, reputation, trust, credits,
                cooldown, deadline, now, next);
    }

    NBTTagCompound write() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setUniqueId("Id", id);
        tag.setUniqueId("Player", player);
        tag.setUniqueId("Site", site);
        tag.setString("Definition", definition);
        tag.setString("Faction", faction);
        tag.setString("Revision", revision);
        tag.setInteger("Reputation", reputation);
        tag.setInteger("Trust", trust);
        tag.setInteger("Credits", credits);
        tag.setInteger("Cooldown", cooldown);
        tag.setLong("Deadline", deadline);
        tag.setLong("ChangedAt", changedAt);
        tag.setString("Phase", phase.name());
        return tag;
    }

    static MissionContract read(NBTTagCompound tag) {
        if (!tag.hasKey("Deadline", 4) || !tag.hasKey("ChangedAt", 4)) {
            throw new IllegalArgumentException("Missing mission clocks");
        }
        return new MissionContract(SimulationData.requireUuid(tag, "Id"), SimulationData.requireUuid(tag, "Player"),
                SimulationData.requireUuid(tag, "Site"), tag.getString("Definition"), tag.getString("Faction"),
                tag.getString("Revision"), SimulationData.requireInt(tag, "Reputation"),
                SimulationData.requireInt(tag, "Trust"), SimulationData.requireInt(tag, "Credits"),
                SimulationData.requireInt(tag, "Cooldown"), tag.getLong("Deadline"), tag.getLong("ChangedAt"),
                Phase.valueOf(tag.getString("Phase")));
    }
}
