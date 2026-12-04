package com.rdp.militarycore.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.integration.RegisteredSites;
import com.rdp.militarycore.integration.StructureCombat;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.wartec.wartecmod.port.entity.EntityWarTechMissile", remap = false)
public abstract class MixinWarTechSiteStrikeImpact {
    @WrapOperation(method = "detonatePayload", at = @At(value = "INVOKE", target =
            "Lcom/wartec/wartecmod/port/entity/EntityWarTechMissile;detonatePayloadScoped()V"), require = 0)
    private void rdp$scopeImpact(com.wartec.wartecmod.port.entity.EntityWarTechMissile missile,
                                 Operation<Void> original) {
        if (StructureCombat.isLinkedImpact(missile)) {
            StructureCombat.duringEffect(missile, () -> original.call(missile));
        } else {
            original.call(missile);
        }
    }

    @Inject(method = "detonatePayload()V", at = @At("HEAD"), remap = false, cancellable = true, require = 0)
    private void rdp$checkTemplateImpact(CallbackInfo result) {
        Entity missile = (Entity) (Object) this;
        if (StructureCombat.isLinkedImpact(missile)
                && (FactionCore.INSTANCE == null || FactionCore.INSTANCE.getEventScheduler() == null
                || !FactionCore.INSTANCE.getEventScheduler().permitsNativeImpact(missile)
                || !com.rdp.militarycore.integration.WarTechProvider.isScopedImpact(missile))) {
            missile.setDead();
            result.cancel();
        }
    }

    @Inject(method = "detonatePayload()V", at = @At("RETURN"), remap = false, require = 0)
    private void rdp$recordTemplateImpact(CallbackInfo callback) {
        Entity missile = (Entity) (Object) this;
        if (!missile.world.isRemote && FactionCore.INSTANCE != null && FactionCore.INSTANCE.getEventScheduler() != null) {
            FactionCore.INSTANCE.getEventScheduler().observeNativeImpact(missile);
        }
    }

    @Inject(method = "moveToWithImpact(DDD)Z", at = @At("RETURN"), remap = false)
    private void rdp$recordNativeImpact(double x, double y, double z,
                                        CallbackInfoReturnable<Boolean> result) {
        Entity missile = (Entity) (Object) this;
        if (!Boolean.TRUE.equals(result.getReturnValue()) || missile.world.isRemote
                || FactionCore.INSTANCE == null || FactionCore.INSTANCE.getSimulation() == null) return;
        RegisteredSites sites = RegisteredSites.current();
        if (sites != null) sites.observeWarTechStrikeImpact(missile);
    }
}
