package com.rdp.militarycore.mixin;

import com.rdp.militarycore.integration.WarTechDefenseFlight;
import com.wartec.wartecmod.port.entity.EntityWarTechMissile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.wartec.wartecmod.port.integration.VlsInterceptorGuidance", remap = false)
public abstract class MixinWarTechDefenseFlight {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private static void rdp$recheckFactionAuthority(EntityWarTechMissile missile, int tier, CallbackInfo callback) {
        if (WarTechDefenseFlight.permitsGuidance(missile)) return;
        WarTechDefenseFlight.abort(missile);
        callback.cancel();
    }
}
