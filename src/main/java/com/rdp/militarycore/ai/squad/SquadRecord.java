package com.rdp.militarycore.ai.squad;

import com.rdp.militarycore.faction.FactionIds;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import java.util.Collection;
import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

public final class SquadRecord {
    public static final int MAX_MEMBERS = 32;
    public enum Order { ROUTINE, RELIEF, EVACUATE, STAND_DOWN }

    public final UUID id;
    public final String faction;
    public final UUID site;
    public final Set<UUID> members;
    public final Order order;

    public SquadRecord(UUID id, String faction, UUID site) {
        this(id, faction, site, Collections.emptySet(), Order.ROUTINE);
    }

    private SquadRecord(UUID id, String faction, UUID site, Collection<UUID> members, Order order) {
        this.id = id;
        this.faction = FactionIds.requireValid(faction);
        this.site = site;
        this.members = Collections.unmodifiableSet(new TreeSet<>(members));
        this.order = order;
        if (this.members.size() != members.size() || this.members.size() > MAX_MEMBERS) {
            throw new IllegalArgumentException("Squad roster exceeds its limit or contains a duplicate");
        }
    }

    public SquadRecord withMember(UUID entity, boolean join) {
        Set<UUID> updated = new TreeSet<>(members);
        boolean changed = join ? updated.add(entity) : updated.remove(entity);
        return changed ? new SquadRecord(id, faction, site, updated, order) : this;
    }

    public SquadRecord withOrder(Order order) {
        return this.order == order ? this : new SquadRecord(id, faction, site, members, order);
    }

    public NBTTagCompound write() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setUniqueId("Id", id);
        tag.setUniqueId("Site", site);
        tag.setString("Faction", faction);
        tag.setString("Order", order.name());
        NBTTagList rows = new NBTTagList();
        for (UUID member : members) {
            NBTTagCompound row = new NBTTagCompound();
            row.setUniqueId("Entity", member);
            rows.appendTag(row);
        }
        tag.setTag("Members", rows);
        return tag;
    }

    public static SquadRecord read(NBTTagCompound tag) {
        if (!tag.hasUniqueId("Id") || !tag.hasUniqueId("Site") || !tag.hasKey("Members", 9)) {
            throw new IllegalArgumentException("Missing squad identity or roster");
        }
        NBTTagList rows = tag.getTagList("Members", 10);
        if (rows.tagCount() != ((NBTTagList) tag.getTag("Members")).tagCount()
                || rows.tagCount() > MAX_MEMBERS) {
            throw new IllegalArgumentException("Invalid squad roster");
        }
        Set<UUID> members = new TreeSet<>();
        for (int i = 0; i < rows.tagCount(); i++) {
            NBTTagCompound row = rows.getCompoundTagAt(i);
            if (!row.hasUniqueId("Entity") || !members.add(row.getUniqueId("Entity"))) {
                throw new IllegalArgumentException("Invalid or duplicate squad member");
            }
        }
        return new SquadRecord(tag.getUniqueId("Id"), tag.getString("Faction"),
                tag.getUniqueId("Site"), members, Order.valueOf(tag.getString("Order")));
    }
}
