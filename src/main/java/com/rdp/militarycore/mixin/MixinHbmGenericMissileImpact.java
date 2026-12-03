package com.rdp.militarycore.mixin;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.event.JsonEventScheduler;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.RayTraceResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.hbm.entity.missile.EntityMissileTier1$EntityMissileGeneric", remap = false)
public abstract class MixinHbmGenericMissileImpact {
    @Inject(method = "onMissileImpact(Lnet/minecraft/util/math/RayTraceResult;)V",
            at = @At("HEAD"), remap = false, cancellable = true)
    private void rdp$checkTemplateImpact(RayTraceResult hit, CallbackInfo callback) {
        Entity missile = (Entity) (Object) this;
        JsonEventScheduler scheduler = FactionCore.INSTANCE == null ? null : FactionCore.INSTANCE.getEventScheduler();
        if (!missile.world.isRemote && scheduler != null && !scheduler.permitsNativeImpact(missile)) {
            missile.setDead();
            callback.cancel();
        }
    }

    @Inject(method = "onMissileImpact(Lnet/minecraft/util/math/RayTraceResult;)V",
            at = @At("RETURN"), remap = false)
    private void rdp$recordNativeImpact(RayTraceResult hit, CallbackInfo callback) {
        Entity missile = (Entity) (Object) this;
        JsonEventScheduler scheduler = FactionCore.INSTANCE == null ? null : FactionCore.INSTANCE.getEventScheduler();
        if (!missile.world.isRemote && scheduler != null) scheduler.observeNativeImpact(missile);
    }
}
