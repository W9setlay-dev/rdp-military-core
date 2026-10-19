package com.rdp.militarycore.player;

import com.rdp.militarycore.FactionCore;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityInject;
import net.minecraftforge.common.capabilities.CapabilityManager;
import java.util.Objects;

public final class FactionPlayerCapability {
    @CapabilityInject(IFactionData.class)
    public static Capability<IFactionData> CAPABILITY = null;

    private FactionPlayerCapability() {
    }

    public static void register() {
        CapabilityManager.INSTANCE.register(IFactionData.class,
                new Capability.IStorage<IFactionData>() {
                    @Override
                    public NBTBase writeNBT(Capability<IFactionData> capability, IFactionData instance,
                                            EnumFacing side) {
                        return instance.serializeNBT();
                    }

                    @Override
                    public void readNBT(Capability<IFactionData> capability, IFactionData instance,
                                        EnumFacing side, NBTBase nbt) {
                        if (!(nbt instanceof NBTTagCompound)) {
                            throw new IllegalArgumentException("Faction capability data must be an NBT compound.");
                        }
                        instance.deserializeNBT((NBTTagCompound) nbt);
                    }
                }, FactionData::new);
    }

    public static IFactionData get(EntityPlayer player) {
        Objects.requireNonNull(player, "player");
        if (CAPABILITY == null) {
            throw new IllegalStateException("Faction capability has not been registered.");
        }
        IFactionData data = player.getCapability(CAPABILITY, null);
        if (data == null) {
            throw new IllegalStateException("Faction capability is missing from player " + player.getName() + ".");
        }
        return data;
    }
}
