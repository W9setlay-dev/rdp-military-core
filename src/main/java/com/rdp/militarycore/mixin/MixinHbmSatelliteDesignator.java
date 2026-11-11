package com.rdp.militarycore.mixin;

import com.rdp.militarycore.recon.SatelliteResearchHandler;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.hbm.items.tool.ItemSatDesignator", remap = false)
public abstract class MixinHbmSatelliteDesignator {
    @Inject(method = "func_77659_a", at = @At("HEAD"), cancellable = true, remap = false)
    private void rdp$requireTargetingResearch(World world, EntityPlayer player, EnumHand hand,
                                               CallbackInfoReturnable<ActionResult<ItemStack>> callback) {
        if (world.isRemote || SatelliteResearchHandler.hasResearch(player,
                SatelliteResearchHandler.Feature.TARGETING)) {
            return;
        }
        player.sendStatusMessage(new TextComponentString("Satellite designation requires sat_targeting."), true);
        callback.setReturnValue(new ActionResult<ItemStack>(EnumActionResult.FAIL, player.getHeldItem(hand)));
    }
}
