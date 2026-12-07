package com.rdp.militarycore.simulation;

import net.minecraft.nbt.NBTTagCompound;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

final class WarFrontRecord {
    final String id;
    final UUID origin;
    final UUID objective;
    final UUID squad;
    final long warSince;
    final long orderedAt;

    WarFrontRecord(String id, UUID origin, UUID objective, UUID squad, long warSince, long orderedAt) {
        if (!id.matches("[a-z0-9_:-][a-z0-9_.:/-]{0,63}") || origin.equals(objective)
                || warSince < 0 || orderedAt < warSince) {
            throw new IllegalArgumentException("Invalid war front record");
        }
        this.id = id;
        this.origin = origin;
        this.objective = objective;
        this.squad = squad;
        this.warSince = warSince;
        this.orderedAt = orderedAt;
    }

    UUID source() {
        return UUID.nameUUIDFromBytes(("war/" + id + "/" + origin + "/" + objective + "/"
                + warSince + "/" + orderedAt).getBytes(StandardCharsets.UTF_8));
    }

    NBTTagCompound write() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("Id", id);
        tag.setUniqueId("Origin", origin);
        tag.setUniqueId("Objective", objective);
        if (squad != null) tag.setUniqueId("Squad", squad);
        tag.setLong("WarSince", warSince);
        tag.setLong("OrderedAt", orderedAt);
        return tag;
    }

    static WarFrontRecord read(NBTTagCompound tag) {
        if (!tag.hasUniqueId("Origin") || !tag.hasUniqueId("Objective")
                || !tag.hasKey("WarSince", 4) || !tag.hasKey("OrderedAt", 4)) {
            throw new IllegalArgumentException("Missing war front evidence");
        }
        return new WarFrontRecord(tag.getString("Id"), tag.getUniqueId("Origin"), tag.getUniqueId("Objective"),
                tag.hasUniqueId("Squad") ? tag.getUniqueId("Squad") : null,
                tag.getLong("WarSince"), tag.getLong("OrderedAt"));
    }
}
