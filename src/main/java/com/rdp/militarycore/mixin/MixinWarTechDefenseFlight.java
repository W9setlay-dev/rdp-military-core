package com.rdp.militarycore.mixin;

import com.rdp.militarycore.integration.WarTechDefenseFlight;
import com.wartec.wartecmod.port.entity.EntityWarTechMissile;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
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

    @Inject(method = "successfulIntercept(Lnet/minecraft/world/World;Lcom/wartec/wartecmod/port/entity/EntityWarTechMissile;Lnet/minecraft/entity/Entity;)V",
            at = @At("RETURN"), require = 0)
    private static void rdp$recordCoreInterception(World world, EntityWarTechMissile missile, Entity target,
                                                   CallbackInfo callback) {
        WarTechDefenseFlight.recordCoreDestruction(missile, target);
    }
}
