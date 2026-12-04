package com.rdp.militarycore.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.event.JsonEventScheduler;
import com.rdp.militarycore.integration.StructureCombat;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.RayTraceResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.hbm.entity.missile.EntityMissileTier1$EntityMissileGeneric", remap = false)
public abstract class MixinHbmGenericMissileImpact {
    @WrapOperation(method = "onMissileImpact", at = @At(value = "INVOKE", target =
            "Lcom/hbm/entity/missile/EntityMissileTier1$EntityMissileGeneric;explodeStandard(FIZ)V"))
    private void rdp$scopeImpact(com.hbm.entity.missile.EntityMissileTier1.EntityMissileGeneric missile,
                                 float strength, int rays, boolean fire, Operation<Void> original) {
        if (StructureCombat.isLinkedImpact(missile)) {
            StructureCombat.duringEffect(missile, () -> original.call(missile, strength, rays, false));
        } else {
            original.call(missile, strength, rays, fire);
        }
    }

    @Inject(method = "onMissileImpact(Lnet/minecraft/util/math/RayTraceResult;)V",
            at = @At("HEAD"), remap = false, cancellable = true)
    private void rdp$checkTemplateImpact(RayTraceResult hit, CallbackInfo callback) {
        Entity missile = (Entity) (Object) this;
        JsonEventScheduler scheduler = FactionCore.INSTANCE == null ? null : FactionCore.INSTANCE.getEventScheduler();
        if (StructureCombat.isLinkedImpact(missile) && (scheduler == null || !scheduler.permitsNativeImpact(missile))) {
            missile.setDead();
            callback.cancel();
        }
    }

    @Inject(method = "onMissileImpact(Lnet/minecraft/util/math/RayTraceResult;)V",
            at = @At("RETURN"), remap = false)
    private void rdp$recordNativeImpact(RayTraceResult hit, CallbackInfo callback) {
        Entity missile = (Entity) (Object) this;
        JsonEventScheduler scheduler = FactionCore.INSTANCE == null ? null : FactionCore.INSTANCE.getEventScheduler();
        if (!missile.world.isRemote && scheduler != null) scheduler.observeNativeImpact(missile);
    }
}
