package com.rdp.militarycore.mixin;

import com.rdp.militarycore.integration.CustomNpcMissionGateway;
import net.minecraft.entity.player.EntityPlayer;
import noppes.npcs.controllers.data.Quest;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = noppes.npcs.controllers.PlayerQuestController.class, remap = false)
public abstract class MixinCustomNpcNativeQuest {
    @Inject(method = "addActiveQuest", at = @At("HEAD"), cancellable = true)
    private static void rdpBlockNativeAdmission(Quest quest, EntityPlayer player, boolean notify, CallbackInfo ci) {
        if (!player.world.isRemote && CustomNpcMissionGateway.nativeQuestDisabled(quest)) ci.cancel();
    }

    @Inject(method = "setQuestFinished", at = @At("HEAD"), cancellable = true)
    private static void rdpBlockNativeFinish(Quest quest, EntityPlayer player, CallbackInfo ci) {
        if (!player.world.isRemote && CustomNpcMissionGateway.nativeQuestDisabled(quest)) ci.cancel();
    }
}
