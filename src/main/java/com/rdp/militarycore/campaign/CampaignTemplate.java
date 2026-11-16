package com.rdp.militarycore.campaign;

import com.rdp.militarycore.integration.RegisteredSites;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

import java.util.UUID;

final class CampaignTemplate {
    private CampaignTemplate() {}

    static NBTTagCompound place(WorldServer world, String stage, BlockPos origin, UUID id, UUID job)
            throws ReflectiveOperationException {
        RegisteredSites sites = RegisteredSites.current();
        sites.place(world, stage, origin, id);
        return sites.receipt(world, stage, id, job);
    }

    static NBTTagCompound receipt(WorldServer world, String stage, UUID id, UUID job) {
        if (RegisteredSites.binding(world, stage, id).isEmpty()) return null;
        return RegisteredSites.current().receipt(world, stage, id, job);
    }

    static BlockPos anchor(WorldServer world, String stage, UUID id, String key, BlockPos legacy) {
        return RegisteredSites.anchor(world, stage, id, key, legacy);
    }
}

