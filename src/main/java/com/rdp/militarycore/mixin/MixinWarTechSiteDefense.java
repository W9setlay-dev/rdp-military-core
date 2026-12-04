package com.rdp.militarycore.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.integration.ParkedVehicleAccess;
import com.rdp.militarycore.integration.RegisteredSites;
import com.rdp.militarycore.integration.WarTechDefenseFlight;
import com.wartec.wartecmod.port.entity.EntityWarTechMissile;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.wartec.wartecmod.port.entity.EntityModernVehicle", remap = false)
public abstract class MixinWarTechSiteDefense implements ParkedVehicleAccess.DefenseGuarded {
    @WrapOperation(method = "launchInterceptor", at = @At(value = "INVOKE", target =
            "Lcom/wartec/wartecmod/port/integration/VlsInterceptorGuidance;configureMobileLaunch("
                    + "Lcom/wartec/wartecmod/port/entity/EntityWarTechMissile;Lnet/minecraft/entity/Entity;IZ)Z"))
    private boolean rdp$bindMobileInterception(EntityWarTechMissile missile, Entity target, int tier,
                                                boolean vertical, Operation<Boolean> original) {
        WarTechDefenseFlight.bindVehicle((Entity) (Object) this, missile, target);
        return original.call(missile, target, tier, vertical);
    }

    @Inject(method = "eligible", at = @At("RETURN"), cancellable = true)
    private void rdp$checkSiteEngagement(Entity target, CallbackInfoReturnable<Boolean> result) {
        Entity launcher = (Entity) (Object) this;
        if (launcher.world.isRemote || !result.getReturnValue() || !ParkedVehicleAccess.managed(launcher)) return;
        RegisteredSites sites = FactionCore.INSTANCE == null || FactionCore.INSTANCE.getSimulation() == null
                ? null : RegisteredSites.current();
        if (sites == null || !sites.permitsInterception(launcher, target)) result.setReturnValue(false);
    }
}
