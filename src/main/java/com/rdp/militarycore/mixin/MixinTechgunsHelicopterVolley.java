package com.rdp.militarycore.mixin;

import com.rdp.militarycore.integration.TechgunsBridge;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import techguns.entities.npcs.AttackHelicopter;

@Mixin(targets = "techguns.entities.npcs.AttackHelicopter$AIHelicopterAttack", remap = false)
public abstract class MixinTechgunsHelicopterVolley {
    @Shadow @Final private AttackHelicopter parentEntity;

    @Inject(method = "func_75250_a()Z", at = @At("HEAD"), cancellable = true)
    private void rdp$useGuidedProjectilesForFactionHelicopters(CallbackInfoReturnable<Boolean> result) {
        if (TechgunsBridge.helicopterFaction(parentEntity) != null) {
            result.setReturnValue(false);
        }
    }
}
