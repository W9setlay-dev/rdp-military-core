package com.rdp.militarycore.player;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import java.util.Objects;

public final class PlayerFactionProvider implements ICapabilitySerializable<NBTTagCompound> {
    private final IFactionData instance;

    public PlayerFactionProvider(EntityPlayer player) {
        this.instance = new FactionData(Objects.requireNonNull(player, "player"));
    }

    @Override
    public boolean hasCapability(Capability<?> capability, EnumFacing facing) {
        return capability == FactionPlayerCapability.CAPABILITY;
    }

    @Override
    public <T> T getCapability(Capability<T> capability, EnumFacing facing) {
        if (hasCapability(capability, facing)) {
            return FactionPlayerCapability.CAPABILITY.cast(instance);
        }
        return null;
    }

    @Override
    public NBTTagCompound serializeNBT() {
        return instance.serializeNBT();
    }

    @Override
    public void deserializeNBT(NBTTagCompound compound) {
        instance.deserializeNBT(compound);
    }
}
