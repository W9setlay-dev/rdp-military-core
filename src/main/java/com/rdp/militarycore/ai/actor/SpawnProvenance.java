package com.rdp.militarycore.ai.actor;

import net.minecraft.nbt.NBTTagCompound;

import java.util.Objects;
import java.util.UUID;

/** An operator decision about one already existing native entity. */
public final class SpawnProvenance {
    public final UUID receipt;
    public final UUID operator;
    public final String providerClass;
    public final String providerSha256;

    public SpawnProvenance(UUID receipt, UUID operator, String providerClass, String providerSha256) {
        this.receipt = Objects.requireNonNull(receipt);
        this.operator = Objects.requireNonNull(operator);
        this.providerClass = Objects.requireNonNull(providerClass);
        this.providerSha256 = Objects.requireNonNull(providerSha256);
        if (!providerClass.matches("[A-Za-z0-9_.$]{1,256}") || !providerSha256.matches("[a-f0-9]{64}")) {
            throw new IllegalArgumentException("Invalid native provider identity");
        }
    }

    public NBTTagCompound write() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setUniqueId("Receipt", receipt);
        tag.setUniqueId("Operator", operator);
        tag.setString("Class", providerClass);
        tag.setString("Sha256", providerSha256);
        return tag;
    }

    public static SpawnProvenance read(NBTTagCompound tag) {
        if (!tag.hasUniqueId("Receipt") || !tag.hasUniqueId("Operator")) {
            throw new IllegalArgumentException("Missing actor audit identity");
        }
        return new SpawnProvenance(tag.getUniqueId("Receipt"), tag.getUniqueId("Operator"),
                tag.getString("Class"), tag.getString("Sha256"));
    }
}
