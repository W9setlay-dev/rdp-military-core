package com.rdp.militarycore.simulation;

import com.rdp.militarycore.faction.FactionIds;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;

import java.util.UUID;

final class WarSupplyRun {
    enum Phase {
        IN_TRANSIT, RETURNING, RETURNING_EMPTY, DELIVERED, DELIVERED_RECOVERY_FAILED, RETURNED, LOST;

        boolean active() {
            return this == IN_TRANSIT || returning();
        }

        boolean returning() {
            return this == RETURNING || this == RETURNING_EMPTY;
        }
    }

    final String link;
    final String owner;
    final String opponent;
    final UUID depot;
    final UUID destination;
    final UUID courier;
    final UUID contact;
    final UUID escort;
    final BlockPos escortHome;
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
        this(link, owner, opponent, depot, destination, courier, null, null, pickup, drop, units, warSince, now,
                deadline);
    }

    WarSupplyRun(String link, String owner, String opponent, UUID depot, UUID destination, UUID courier,
                 UUID escort, BlockPos escortHome, BlockPos pickup, BlockPos drop, int units,
                 long warSince, long now, long deadline) {
        this(link, owner, opponent, depot, destination, courier, escort, escortHome, pickup, drop, units,
                warSince, now, deadline, null);
    }

    WarSupplyRun(String link, String owner, String opponent, UUID depot, UUID destination, UUID courier,
                 UUID escort, BlockPos escortHome, BlockPos pickup, BlockPos drop, int units,
                 long warSince, long now, long deadline, UUID contact) {
        this(link, owner, opponent, depot, destination, courier, pickup, drop, units, warSince, now, deadline,
                now, Phase.IN_TRANSIT, escort, escortHome, contact);
    }

    private WarSupplyRun(String link, String owner, String opponent, UUID depot, UUID destination, UUID courier,
                         BlockPos pickup, BlockPos drop, int units, long warSince, long started, long deadline,
                         long changed, Phase phase, UUID escort, BlockPos escortHome, UUID contact) {
        if (!link.matches("[a-z0-9_:-][a-z0-9_.:/-]{0,63}") || owner.equals(opponent) || depot.equals(destination)
                || units < 1 || units > 64 || warSince < 0 || started < warSince || changed < started
                || deadline <= started || phase.active() && changed >= deadline || pickup.equals(drop)
                || (escort == null) != (escortHome == null) || courier.equals(escort)
                || phase == Phase.RETURNING_EMPTY && escort == null) {
            throw new IllegalArgumentException("Invalid war supply run");
        }
        this.link = link;
        this.owner = FactionIds.requireValid(owner);
        this.opponent = FactionIds.requireValid(opponent);
        this.depot = depot;
        this.destination = destination;
        this.courier = courier;
        this.contact = contact;
        this.escort = escort;
        this.escortHome = escortHome == null ? null : escortHome.toImmutable();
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
                warSince, started, deadline, now, next, escort, escortHome, contact);
    }

    boolean involves(UUID actor) {
        return courier.equals(actor) || actor.equals(escort);
    }

    NBTTagCompound write() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("Link", link);
        tag.setString("Owner", owner);
        tag.setString("Opponent", opponent);
        tag.setUniqueId("Depot", depot);
        tag.setUniqueId("Destination", destination);
        tag.setUniqueId("Courier", courier);
        if (contact != null) tag.setUniqueId("Contact", contact);
        if (escort != null) {
            tag.setUniqueId("Escort", escort);
            tag.setLong("EscortHome", escortHome.toLong());
        }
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
        UUID escort = tag.hasKey("EscortMost") || tag.hasKey("EscortLeast")
                ? SimulationData.requireUuid(tag, "Escort") : null;
        if (escort == null ? tag.hasKey("EscortHome") : !tag.hasKey("EscortHome", 4)) {
            throw new IllegalArgumentException("Invalid wartime escort home");
        }
        return new WarSupplyRun(tag.getString("Link"), tag.getString("Owner"), tag.getString("Opponent"),
                SimulationData.requireUuid(tag, "Depot"), SimulationData.requireUuid(tag, "Destination"),
                SimulationData.requireUuid(tag, "Courier"), BlockPos.fromLong(tag.getLong("Pickup")),
                BlockPos.fromLong(tag.getLong("Drop")), SimulationData.requireInt(tag, "Units"),
                tag.getLong("WarSince"), tag.getLong("Started"), tag.getLong("Deadline"), tag.getLong("Changed"),
                Phase.valueOf(tag.getString("Phase")), escort,
                escort == null ? null : BlockPos.fromLong(tag.getLong("EscortHome")),
                tag.hasKey("ContactMost") || tag.hasKey("ContactLeast") ? SimulationData.requireUuid(tag, "Contact") : null);
    }
}
