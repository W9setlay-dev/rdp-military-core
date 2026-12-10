package com.rdp.militarycore.mixin;

import com.rdp.militarycore.integration.CustomNpcMissionGateway;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import noppes.npcs.controllers.data.Dialog;
import noppes.npcs.controllers.data.DialogOption;
import noppes.npcs.entity.EntityNPCInterface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = noppes.npcs.EventHooks.class, remap = false)
public abstract class MixinCustomNpcMissionDialogue {
    @Inject(method = "onNPCDialog", at = @At("HEAD"), cancellable = true)
    private static void rdpRefuseUnsafeDialogue(EntityNPCInterface npc, EntityPlayer player, Dialog dialog,
                                                CallbackInfoReturnable<Boolean> result) {
        if (CustomNpcMissionGateway.refusesNativeDialogue(dialog)) result.setReturnValue(true);
    }

    @Inject(method = "onNPCDialog", at = @At("RETURN"))
    private static void rdpAdmitDialogue(EntityNPCInterface npc, EntityPlayer player, Dialog dialog,
                                         CallbackInfoReturnable<Boolean> result) {
        if (!result.getReturnValue()) CustomNpcMissionGateway.open(npc, player, dialog);
    }

    @Inject(method = "onNPCDialogOption", at = @At("HEAD"), cancellable = true)
    private static void rdpSelectMission(EntityNPCInterface npc, EntityPlayerMP player, Dialog dialog,
                                         DialogOption option, CallbackInfoReturnable<Boolean> result) {
        if (CustomNpcMissionGateway.select(npc, player, dialog, option)) result.setReturnValue(true);
    }
}
