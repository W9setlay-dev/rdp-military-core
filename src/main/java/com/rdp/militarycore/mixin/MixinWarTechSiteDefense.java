package com.rdp.militarycore.mixin;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.integration.ParkedVehicleAccess;
import com.rdp.militarycore.integration.RegisteredSites;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.wartec.wartecmod.port.entity.EntityModernVehicle", remap = false)
public abstract class MixinWarTechSiteDefense implements ParkedVehicleAccess.DefenseGuarded {
    @Inject(method = "eligible", at = @At("RETURN"), cancellable = true)
    private void rdp$checkSiteEngagement(Entity target, CallbackInfoReturnable<Boolean> result) {
        Entity launcher = (Entity) (Object) this;
        if (launcher.world.isRemote || !result.getReturnValue() || !ParkedVehicleAccess.managed(launcher)) return;
        RegisteredSites sites = FactionCore.INSTANCE == null || FactionCore.INSTANCE.getSimulation() == null
                ? null : RegisteredSites.current();
        if (sites == null || !sites.permitsInterception(launcher, target)) result.setReturnValue(false);
    }
}
