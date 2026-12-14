package com.rdp.militarycore.mixin;

import com.norwood.mcheli.weapon.MCH_EntityATMissile;
import com.rdp.militarycore.integration.McHeliStrikeCombat;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = MCH_EntityATMissile.class, remap = false)
public abstract class MixinMCHStrikeGuidance implements McHeliStrikeCombat.GuidanceGuarded {
    @Dynamic("Pinned McHeli production SRG and mapped development override")
    @Inject(method = {"onUpdate", "func_70071_h_"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void rdp$revalidateStrike(CallbackInfo callback) {
        MCH_EntityATMissile missile = (MCH_EntityATMissile)(Object)this;
        if (!missile.world.isRemote && !McHeliStrikeCombat.permitsGuidance(missile)) {
            // Policy abort, matching the existing native AA authority hook; no hit or kill is credited.
            missile.setDead(); callback.cancel();
        }
    }
}
