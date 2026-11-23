package com.rdp.militarycore.mixin;

import com.norwood.mcheli.aircraft.MCH_EntityAircraft;
import com.rdp.militarycore.integration.McHeliGround;
import com.rdp.militarycore.integration.ParkedVehicleAccess;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = MCH_EntityAircraft.class, remap = false)
public abstract class MixinMCHSiteAccess implements McHeliGround.AccessGuarded {
    @Inject(method = {"interactFirstSeat", "func_70300_a"}, at = @At("HEAD"), cancellable = true)
    private void rdpGuardAssignedAircraft(EntityPlayer player, CallbackInfoReturnable<Boolean> callback) {
        MCH_EntityAircraft aircraft = (MCH_EntityAircraft) (Object) this;
        if (!aircraft.world.isRemote && ParkedVehicleAccess.mcheliAssigned(aircraft) && !McHeliGround.mayUse(aircraft, player)) {
            callback.setReturnValue(false);
        }
    }

    @Inject(method = "func_184230_a", at = @At("HEAD"), cancellable = true)
    private void rdpGuardAssignedInteraction(EntityPlayer player, EnumHand hand,
                                             CallbackInfoReturnable<Boolean> callback) {
        rdpGuardAssignedAircraft(player, callback);
    }
}
