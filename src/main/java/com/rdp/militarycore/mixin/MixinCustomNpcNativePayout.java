package com.rdp.militarycore.mixin;

import com.rdp.militarycore.integration.CustomNpcMissionGateway;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import noppes.npcs.controllers.QuestController;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = noppes.npcs.NoppesUtilPlayer.class, remap = false)
public abstract class MixinCustomNpcNativePayout {
    @Inject(method = "questCompletion(Lnet/minecraft/entity/player/EntityPlayerMP;ILnet/minecraft/item/ItemStack;)V",
            at = @At("HEAD"), cancellable = true)
    private static void rdpBlockNativePayout(EntityPlayerMP player, int quest, ItemStack chosen, CallbackInfo ci) {
        QuestController controller = QuestController.instance;
        if (controller != null && CustomNpcMissionGateway.nativeQuestDisabled(controller.quests.get(quest))) {
            CustomNpcMissionGateway.auditNativePayout(player, quest);
            ci.cancel();
        }
    }
}
