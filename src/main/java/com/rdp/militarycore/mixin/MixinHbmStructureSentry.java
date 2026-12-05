package com.rdp.militarycore.mixin;

import com.rdp.militarycore.integration.HbmStructureTurrets;
import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = {
        "com.hbm.tileentity.turret.TileEntityTurretSentryDamaged",
        "com.hbm.tileentity.turret.TileEntityTurretHowardDamaged"
}, remap = false)
public abstract class MixinHbmStructureSentry {
    @Inject(method = "entityAcceptableTarget(Lnet/minecraft/entity/Entity;)Z", at = @At("HEAD"), cancellable = true)
    private void rdp$filterDamagedTurret(Entity candidate, CallbackInfoReturnable<Boolean> result) {
        if (HbmStructureTurrets.friendly((TileEntity) (Object) this, candidate)) result.setReturnValue(false);
    }
}
