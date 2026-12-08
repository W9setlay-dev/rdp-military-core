package com.rdp.militarycore.mixin;

import com.rdp.militarycore.projectile.CoreGuidedProjectile;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.wartec.wartecmod.port.network.MissileTrackingService", remap = false)
public abstract class MixinWarTechCoreProjectile {
    @Inject(method = "getTargetTier(Lnet/minecraft/entity/Entity;)I", at = @At("HEAD"), cancellable = true)
    private static void rdp$trackCoreGuidedProjectile(Entity entity, CallbackInfoReturnable<Integer> result) {
        if (entity instanceof CoreGuidedProjectile) {
            CoreGuidedProjectile projectile = (CoreGuidedProjectile) entity;
            result.setReturnValue(!projectile.isDead && projectile.getOwnerFactionId() != null
                    && projectile.getLaunchOwner() != null ? 1 : 0);
        }
    }
}
