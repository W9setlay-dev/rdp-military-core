package com.rdp.militarycore.simulation;

import com.rdp.militarycore.faction.FactionIds;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;

import java.util.UUID;

final class WarSupplyRun {
    enum Phase {
        IN_TRANSIT, RETURNING, DELIVERED, RETURNED, LOST;

        boolean active() {
            return this == IN_TRANSIT || this == RETURNING;
        }
    }

    final String link;
    final String owner;
    final String opponent;
    final UUID depot;
    final UUID destination;
    final UUID courier;
    final BlockPos pickup;
    final BlockPos drop;
    final int units;
    final long warSince;
    final long started;
    final long deadline;
    final long changed;
    final Phase phase;

    WarSupplyRun(String link, String owner, String opponent, UUID depot, UUID destination, UUID courier,
                 BlockPos pickup, BlockPos drop, int units, long warSince, long now, long deadline) {
        this(link, owner, opponent, depot, destination, courier, pickup, drop, units, warSince, now, deadline,
                now, Phase.IN_TRANSIT);
    }

    private WarSupplyRun(String link, String owner, String opponent, UUID depot, UUID destination, UUID courier,
                         BlockPos pickup, BlockPos drop, int units, long warSince, long started, long deadline,
                         long changed, Phase phase) {
        if (!link.matches("[a-z0-9_:-][a-z0-9_.:/-]{0,63}") || owner.equals(opponent) || depot.equals(destination)
                || units < 1 || units > 64 || warSince < 0 || started < warSince || changed < started
                || deadline <= started || phase.active() && changed >= deadline || pickup.equals(drop)) {
            throw new IllegalArgumentException("Invalid war supply run");
        }
        this.link = link;
        this.owner = FactionIds.requireValid(owner);
        this.opponent = FactionIds.requireValid(opponent);
        this.depot = depot;
        this.destination = destination;
        this.courier = courier;
        this.pickup = pickup.toImmutable();
        this.drop = drop.toImmutable();
        this.units = units;
        this.warSince = warSince;
        this.started = started;
        this.deadline = deadline;
        this.changed = changed;
        this.phase = phase;
    }

    WarSupplyRun advance(Phase next, long now) {
        if (!phase.active() || now < changed || next == Phase.IN_TRANSIT) {
            throw new IllegalArgumentException("Invalid war supply transition");
        }
        return new WarSupplyRun(link, owner, opponent, depot, destination, courier, pickup, drop, units,
                warSince, started, deadline, now, next);
    }

    NBTTagCompound write() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("Link", link);
        tag.setString("Owner", owner);
        tag.setString("Opponent", opponent);
        tag.setUniqueId("Depot", depot);
        tag.setUniqueId("Destination", destination);
        tag.setUniqueId("Courier", courier);
        tag.setLong("Pickup", pickup.toLong());
        tag.setLong("Drop", drop.toLong());
        tag.setInteger("Units", units);
        tag.setLong("WarSince", warSince);
        tag.setLong("Started", started);
        tag.setLong("Deadline", deadline);
        tag.setLong("Changed", changed);
        tag.setString("Phase", phase.name());
        return tag;
    }

    static WarSupplyRun read(NBTTagCompound tag) {
        for (String field : new String[]{"Pickup", "Drop", "WarSince", "Started", "Deadline", "Changed"}) {
            if (!tag.hasKey(field, 4)) throw new IllegalArgumentException("Missing war supply field " + field);
        }
        return new WarSupplyRun(tag.getString("Link"), tag.getString("Owner"), tag.getString("Opponent"),
                SimulationData.requireUuid(tag, "Depot"), SimulationData.requireUuid(tag, "Destination"),
                SimulationData.requireUuid(tag, "Courier"), BlockPos.fromLong(tag.getLong("Pickup")),
                BlockPos.fromLong(tag.getLong("Drop")), SimulationData.requireInt(tag, "Units"),
                tag.getLong("WarSince"), tag.getLong("Started"), tag.getLong("Deadline"), tag.getLong("Changed"),
                Phase.valueOf(tag.getString("Phase")));
    }
}
