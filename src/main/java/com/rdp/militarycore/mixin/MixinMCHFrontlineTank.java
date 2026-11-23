package com.rdp.militarycore.mixin;

import com.norwood.mcheli.tank.MCH_EntityTank;
import com.rdp.militarycore.integration.McHeliGround;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = MCH_EntityTank.class, remap = false)
public abstract class MixinMCHFrontlineTank implements McHeliGround.TankControl {
    @Inject(method = "onUpdate_Control", at = @At("HEAD"))
    private void rdpApplySiteControls(CallbackInfo callback) {
        McHeliGround.control((MCH_EntityTank) (Object) this);
    }
}
