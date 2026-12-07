package com.rdp.militarycore.simulation;

import com.rdp.militarycore.faction.FactionIds;
import net.minecraft.nbt.NBTTagCompound;

import java.util.Objects;
import java.util.UUID;

/** Durable faction-to-faction authority. Player conflicts retain their existing authority records. */
public final class WarCampaign {
    public static final long DAY = 24000;

    public enum Phase { INCIDENT_REVIEW, WAR, CEASEFIRE, TRUCE }

    public final String first;
    public final String second;
    public final Phase phase;
    public final long changedAt;
    public final UUID incident;
    public final String commandLossFaction;
    public final long commandLossSince;

    private WarCampaign(String first, String second, Phase phase, long changedAt, UUID incident) {
        this(first, second, phase, changedAt, incident, null, -1);
    }

    private WarCampaign(String first, String second, Phase phase, long changedAt, UUID incident,
                        String commandLossFaction, long commandLossSince) {
        this.first = FactionIds.requireValid(first);
        this.second = FactionIds.requireValid(second);
        this.phase = Objects.requireNonNull(phase);
        this.changedAt = changedAt;
        this.incident = incident;
        this.commandLossFaction = commandLossFaction;
        this.commandLossSince = commandLossSince;
        if (commandLossFaction == null ? commandLossSince != -1
                : (!first.equals(commandLossFaction) && !second.equals(commandLossFaction)) || commandLossSince < 0
                || phase != Phase.WAR && phase != Phase.CEASEFIRE) {
            throw new IllegalArgumentException("Invalid command site loss");
        }
        if (first.compareTo(second) >= 0 || changedAt < 0
                || (phase == Phase.INCIDENT_REVIEW) != (incident != null)) {
            throw new IllegalArgumentException("Invalid war campaign");
        }
    }

    public static String key(String first, String second) {
        return first.compareTo(second) < 0 ? first + "/" + second : second + "/" + first;
    }

    static WarCampaign contact(WarCampaign current, String attacker, String defender, UUID incident, long now) {
        Objects.requireNonNull(incident);
        if (current != null && (now < current.changedAt || current.phase == Phase.WAR
                || current.phase == Phase.CEASEFIRE
                || current.phase == Phase.TRUCE && now - current.changedAt < DAY)) return current;
        String first = attacker.compareTo(defender) < 0 ? attacker : defender;
        String second = first.equals(attacker) ? defender : attacker;
        if (current == null || current.phase != Phase.INCIDENT_REVIEW || now - current.changedAt >= DAY) {
            return new WarCampaign(first, second, Phase.INCIDENT_REVIEW, now, incident);
        }
        if (incident.equals(current.incident)) return current;
        return new WarCampaign(first, second, Phase.WAR, now, null);
    }

    boolean suspendsHostilities(long now) {
        return phase == Phase.CEASEFIRE || phase == Phase.TRUCE && now - changedAt < DAY;
    }

    WarCampaign transition(Phase next, long now) {
        if (phase == next) return this;
        if (now < changedAt || next == Phase.CEASEFIRE && phase != Phase.WAR
                || next == Phase.TRUCE && phase != Phase.CEASEFIRE
                || next != Phase.CEASEFIRE && next != Phase.TRUCE) {
            throw new IllegalArgumentException("War must enter ceasefire before truce");
        }
        return new WarCampaign(first, second, next, now, null);
    }

    WarCampaign observeCommandLoss(String side, long now) {
        if (phase == Phase.CEASEFIRE && commandLossFaction != null && now > changedAt) {
            return transition(Phase.TRUCE, now);
        }
        if (phase != Phase.WAR) return this;
        if (!Objects.equals(side, commandLossFaction)) {
            return new WarCampaign(first, second, phase, changedAt, null, side, side == null ? -1 : now);
        }
        if (side != null && now - commandLossSince >= DAY) {
            return new WarCampaign(first, second, Phase.CEASEFIRE, now, null, side, commandLossSince);
        }
        return this;
    }

    NBTTagCompound write() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("First", first);
        tag.setString("Second", second);
        tag.setString("Phase", phase.name());
        tag.setLong("ChangedAt", changedAt);
        if (incident != null) tag.setUniqueId("Incident", incident);
        if (commandLossFaction != null) {
            tag.setString("CommandLossFaction", commandLossFaction);
            tag.setLong("CommandLossSince", commandLossSince);
        }
        return tag;
    }

    static WarCampaign read(NBTTagCompound tag) {
        if (!tag.hasKey("ChangedAt", 4)) throw new IllegalArgumentException("Missing war timestamp");
        return new WarCampaign(tag.getString("First"), tag.getString("Second"),
                Phase.valueOf(tag.getString("Phase")), tag.getLong("ChangedAt"),
                tag.hasUniqueId("Incident") ? tag.getUniqueId("Incident") : null,
                tag.hasKey("CommandLossFaction", 8) ? tag.getString("CommandLossFaction") : null,
                tag.hasKey("CommandLossSince", 4) ? tag.getLong("CommandLossSince") : -1);
    }
}
