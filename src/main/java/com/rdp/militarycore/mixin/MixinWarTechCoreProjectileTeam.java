package com.rdp.militarycore.mixin;

import com.rdp.militarycore.projectile.CoreGuidedProjectile;
import com.rdp.militarycore.integration.WarTechDefenseFlight;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.wartec.wartecmod.port.integration.NetworkTeamHelper", remap = false)
public abstract class MixinWarTechCoreProjectileTeam {
    @Inject(method = "isFriendly(Ljava/lang/String;Lnet/minecraft/entity/Entity;)Z", at = @At("HEAD"), cancellable = true)
    private static void rdp$coreGuidedProjectileHostility(String defender, Entity entity, CallbackInfoReturnable<Boolean> result) {
        if (entity instanceof CoreGuidedProjectile) {
            result.setReturnValue(!WarTechDefenseFlight.hostileProjectile(defender, (CoreGuidedProjectile) entity));
        }
    }

    @Inject(method = "getEntityTeam(Lnet/minecraft/entity/Entity;)Ljava/lang/String;", at = @At("HEAD"), cancellable = true)
    private static void rdp$coreGuidedProjectileTeam(Entity entity, CallbackInfoReturnable<String> result) {
        if (entity instanceof CoreGuidedProjectile && ((CoreGuidedProjectile) entity).getOwnerFactionId() != null) {
            result.setReturnValue(((CoreGuidedProjectile) entity).getOwnerFactionId());
        }
    }
}
