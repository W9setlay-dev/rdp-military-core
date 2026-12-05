package com.rdp.militarycore.mixin;

import com.hbm.tileentity.turret.TileEntityTurretBaseNT;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.rdp.militarycore.integration.HbmStructureTurrets;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.hbm.tileentity.turret.TileEntityTurretBaseNT", remap = false)
public abstract class MixinHbmStructureTurret {
    @Shadow public Entity target;
    @Shadow public boolean aligned;

    @Inject(method = "func_73660_a()V", at = @At("HEAD"))
    private void rdp$clearFriendlyTarget(CallbackInfo callback) {
        if (HbmStructureTurrets.friendly((TileEntityTurretBaseNT) (Object) this, target)) {
            target = null;
            aligned = false;
        }
    }

    @WrapOperation(method = "seekNewTarget()V", at = @At(value = "INVOKE", target =
            "Lcom/hbm/tileentity/turret/TileEntityTurretBaseNT;entityAcceptableTarget(Lnet/minecraft/entity/Entity;)Z"))
    private boolean rdp$filterCandidate(TileEntityTurretBaseNT turret, Entity candidate, Operation<Boolean> original) {
        return !HbmStructureTurrets.friendly(turret, candidate) && original.call(turret, candidate);
    }

    @WrapOperation(method = "func_73660_a()V", at = @At(value = "INVOKE", target =
            "Lcom/hbm/tileentity/turret/TileEntityTurretBaseNT;updateFiringTick()V"))
    private void rdp$guardFire(TileEntityTurretBaseNT turret, Operation<Void> original) {
        if (HbmStructureTurrets.friendly(turret, target)) {
            target = null;
        } else {
            original.call(turret);
        }
    }
}
