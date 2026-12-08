package com.rdp.militarycore.mixin;

import com.rdp.militarycore.event.ContainedArtillery;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.wartec.wartecmod.port.entity.EntityWarTechGroundVehicle", remap = false)
public abstract class MixinWarTechContainedArtillery implements ContainedArtillery.Guarded {
    @Inject(method = "func_70071_h_()V", at = @At("HEAD"), cancellable = true)
    private void rdp$holdContainedDeployment(CallbackInfo callback) {
        if (ContainedArtillery.stationary((Entity) (Object) this)) callback.cancel();
    }

    @Inject(method = "func_184230_a(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/EnumHand;)Z",
            at = @At("HEAD"), cancellable = true)
    private void rdp$preventContainedInteraction(EntityPlayer player, EnumHand hand,
                                                   CallbackInfoReturnable<Boolean> callback) {
        if (ContainedArtillery.stationary((Entity) (Object) this)) callback.setReturnValue(false);
    }

    @Inject(method = "func_70097_a(Lnet/minecraft/util/DamageSource;F)Z", at = @At("HEAD"), cancellable = true)
    private void rdp$preventContainedDestruction(DamageSource source, float amount,
                                                   CallbackInfoReturnable<Boolean> callback) {
        if (ContainedArtillery.stationary((Entity) (Object) this)) callback.setReturnValue(false);
    }
}
