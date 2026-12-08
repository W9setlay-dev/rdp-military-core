package com.rdp.militarycore.mixin;

import com.rdp.militarycore.integration.HbmMissileDefense;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = HbmMissileDefense.BALLISTIC, remap = false)
public abstract class MixinHbmBallisticDestruction {
    @Inject(method = "killMissile", at = @At("RETURN"))
    private void rdp$observeDestruction(CallbackInfo callback) {
        HbmMissileDefense.observeDestruction((Entity) (Object) this);
    }
}
