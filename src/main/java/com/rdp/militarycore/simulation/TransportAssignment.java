package com.rdp.militarycore.simulation;

import com.rdp.militarycore.ai.squad.SquadRecord;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** The durable manifest for one ground transport, including members left at pickup. */
public final class TransportAssignment {
    public final UUID squad;
    public final UUID pilot;
    public final Map<Integer, UUID> seats;
    public final Set<UUID> waiting;

    public TransportAssignment(UUID squad, UUID pilot, Map<Integer, UUID> seats, Set<UUID> waiting) {
        this.squad = Objects.requireNonNull(squad);
        this.pilot = Objects.requireNonNull(pilot);
        Set<UUID> members = new LinkedHashSet<>(seats.values());
        if (seats.isEmpty() || members.size() != seats.size() || members.contains(null) || members.contains(pilot)
                || waiting.contains(null) || waiting.contains(pilot) || !Collections.disjoint(members, waiting)
                || seats.size() + waiting.size() > SquadRecord.MAX_MEMBERS
                || seats.keySet().stream().anyMatch(seat -> seat == null || seat < 1 || seat >= SquadRecord.MAX_MEMBERS)) {
            throw new IllegalArgumentException("Invalid ground transport manifest");
        }
        this.seats = Collections.unmodifiableMap(new LinkedHashMap<>(seats));
        this.waiting = Collections.unmodifiableSet(new LinkedHashSet<>(waiting));
    }

    NBTTagCompound write() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setUniqueId("Squad", squad);
        tag.setUniqueId("Pilot", pilot);
        NBTTagList members = new NBTTagList();
        seats.forEach((seat, id) -> members.appendTag(member(id, seat)));
        waiting.forEach(id -> members.appendTag(member(id, 0)));
        tag.setTag("Members", members);
        return tag;
    }

    private static NBTTagCompound member(UUID id, int seat) {
        NBTTagCompound row = new NBTTagCompound();
        row.setUniqueId("Entity", id);
        row.setInteger("Seat", seat);
        return row;
    }

    static TransportAssignment read(NBTTagCompound tag) {
        NBTTagList members = tag.getTagList("Members", 10);
        if (!tag.hasUniqueId("Squad") || !tag.hasUniqueId("Pilot") || !tag.hasKey("Members", 9)
                || members.tagCount() != ((NBTTagList) tag.getTag("Members")).tagCount()
                || members.tagCount() > SquadRecord.MAX_MEMBERS) {
            throw new IllegalArgumentException("Invalid ground transport manifest");
        }
        Map<Integer, UUID> seats = new LinkedHashMap<>();
        Set<UUID> waiting = new LinkedHashSet<>();
        for (int index = 0; index < members.tagCount(); index++) {
            NBTTagCompound row = members.getCompoundTagAt(index);
            int seat = row.getInteger("Seat");
            UUID id = row.getUniqueId("Entity");
            if (!row.hasUniqueId("Entity") || !row.hasKey("Seat", 3)
                    || (seat == 0 ? !waiting.add(id) : seats.put(seat, id) != null)) {
                throw new IllegalArgumentException("Invalid ground transport seat");
            }
        }
        return new TransportAssignment(tag.getUniqueId("Squad"), tag.getUniqueId("Pilot"), seats, waiting);
    }
}
