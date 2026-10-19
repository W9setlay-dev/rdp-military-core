package com.rdp.militarycore.player;

import com.rdp.militarycore.FactionCore;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Mod.EventBusSubscriber(modid = FactionCore.MOD_ID)
public final class FactionCapabilityEvents {
    private static final ResourceLocation KEY =
            new ResourceLocation(FactionCore.MOD_ID, "player_faction");

    private FactionCapabilityEvents() {
    }

    @SubscribeEvent
    public static void attachPlayerCapability(AttachCapabilitiesEvent<Entity> event) {
        if (event.getObject() instanceof EntityPlayer) {
            event.addCapability(KEY, new PlayerFactionProvider((EntityPlayer) event.getObject()));
        }
    }

    @SubscribeEvent
    public static void copyPlayerCapability(PlayerEvent.Clone event) {
        IFactionData original = FactionPlayerCapability.get(event.getOriginal());
        IFactionData replacement = FactionPlayerCapability.get(event.getEntityPlayer());
        replacement.deserializeNBT(original.serializeNBT());
    }
}
