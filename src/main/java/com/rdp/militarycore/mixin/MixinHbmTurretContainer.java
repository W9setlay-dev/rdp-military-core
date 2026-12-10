package com.rdp.militarycore.mixin;

import com.hbm.tileentity.turret.TileEntityTurretBaseNT;
import com.rdp.militarycore.integration.HbmStructureTurrets;
import net.minecraft.entity.player.EntityPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.hbm.inventory.container.ContainerTurretBase", remap = false)
public abstract class MixinHbmTurretContainer {
    @Shadow @Final private TileEntityTurretBaseNT turret;

    @Inject(method = "func_75145_c(Lnet/minecraft/entity/player/EntityPlayer;)Z",
            at = @At("HEAD"), cancellable = true)
    private void rdp$authorizeContainer(EntityPlayer player, CallbackInfoReturnable<Boolean> result) {
        if (!HbmStructureTurrets.permitsControl(turret, player)) result.setReturnValue(false);
    }
}
