package com.rdp.militarycore.mixin;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.integration.RegisteredSites;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.wartec.wartecmod.port.entity.EntityWarTechMissile", remap = false)
public abstract class MixinWarTechSiteStrikeImpact {
    @Inject(method = "moveToWithImpact(DDD)Z", at = @At("RETURN"), remap = false)
    private void rdp$recordNativeImpact(double x, double y, double z,
                                        CallbackInfoReturnable<Boolean> result) {
        Entity missile = (Entity) (Object) this;
        if (!Boolean.TRUE.equals(result.getReturnValue()) || missile.world.isRemote
                || FactionCore.INSTANCE == null || FactionCore.INSTANCE.getSimulation() == null) return;
        RegisteredSites.current().observeWarTechStrikeImpact(missile);
    }
}
