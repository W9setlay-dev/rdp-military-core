package com.rdp.militarycore.mixin;

import com.norwood.mcheli.weapon.MCH_WeaponParam;
import com.norwood.mcheli.weapon.MCH_WeaponSet;
import com.norwood.mcheli.wingman.handler.WingmanTickHandler;
import com.norwood.mcheli.wingman.wingman.WingmanEntry;
import com.rdp.militarycore.integration.McHeliFpvCombat;
import net.minecraft.entity.Entity;
import net.minecraft.world.WorldServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = WingmanTickHandler.class, remap = false)
public abstract class MixinMCHWingmanFpv {
    @Inject(method = "resolveTarget", at = @At("RETURN"), cancellable = true)
    private void rdpResolveAuthorizedFpvTarget(WorldServer world, Entity wingman, WingmanEntry entry,
                                               CallbackInfoReturnable<Entity> callback) {
        if (com.rdp.militarycore.integration.McHeliInterceptorCombat.assigned(wingman)) {
            callback.setReturnValue(com.rdp.militarycore.integration.McHeliInterceptorCombat.resolveTarget(world, wingman));
        } else if (McHeliFpvCombat.isAssigned(wingman)) {
            callback.setReturnValue(McHeliFpvCombat.resolveTarget(world, wingman));
        }
    }

    @Redirect(method = "tryFire", at = @At(value = "INVOKE", target =
            "Lcom/norwood/mcheli/weapon/MCH_WeaponSet;use(Lcom/norwood/mcheli/weapon/MCH_WeaponParam;)Z"))
    private boolean rdpUseFiniteFpvPayload(MCH_WeaponSet weapon, MCH_WeaponParam shot) {
        return com.rdp.militarycore.integration.McHeliInterceptorCombat.assigned(shot.entity)
                ? com.rdp.militarycore.integration.McHeliInterceptorCombat.useFinite(weapon, shot)
                : McHeliFpvCombat.useFinite(weapon, shot);
    }
}
