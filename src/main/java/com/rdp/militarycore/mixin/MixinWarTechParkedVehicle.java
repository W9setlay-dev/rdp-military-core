package com.rdp.militarycore.mixin;

import com.rdp.militarycore.integration.ParkedVehicleAccess;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.wartec.wartecmod.port.entity.EntityWarTechBase", remap = false)
public abstract class MixinWarTechParkedVehicle implements ParkedVehicleAccess.Guarded {
    @Inject(method = "canManage", at = @At("HEAD"), cancellable = true)
    private void rdp$checkParkedAccess(EntityPlayer player, CallbackInfoReturnable<Boolean> callback) {
        Entity vehicle = (Entity) (Object) this;
        if (!vehicle.world.isRemote && ParkedVehicleAccess.managed(vehicle)) {
            callback.setReturnValue(ParkedVehicleAccess.permitted(vehicle, player));
        }
    }
}

