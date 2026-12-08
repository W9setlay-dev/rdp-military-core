package com.rdp.militarycore.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.rdp.militarycore.integration.HbmMissileDefense;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Pseudo
@Mixin(targets = HbmMissileDefense.BALLISTIC, remap = false)
public abstract class MixinHbmBallisticDestruction {
    @WrapOperation(method = "killMissile", at = @At(value = "INVOKE", target =
            "Lcom/hbm/explosion/ExplosionLarge;explode(Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;DDDFZZZ)V"))
    private void rdp$scopeExplosion(World world, Entity thrower, double x, double y, double z,
                                    float strength, boolean cloud, boolean rubble, boolean shrapnel,
                                    Operation<Void> original) {
        if (!HbmMissileDefense.suppressLinkedTargetEffects((Entity) (Object) this)) {
            original.call(world, thrower, x, y, z, strength, cloud, rubble, shrapnel);
        }
    }

    @WrapOperation(method = "killMissile", at = @At(value = "INVOKE", target =
            "Lcom/hbm/explosion/ExplosionLarge;spawnShrapnelShower(Lnet/minecraft/world/World;DDDDDDID)V"))
    private void rdp$scopeShrapnel(World world, double x, double y, double z, double velocityX, double velocityY,
                                   double velocityZ, int count, double spread, Operation<Void> original) {
        if (!HbmMissileDefense.suppressLinkedTargetEffects((Entity) (Object) this)) {
            original.call(world, x, y, z, velocityX, velocityY, velocityZ, count, spread);
        }
    }

    @WrapOperation(method = "killMissile", at = @At(value = "INVOKE", target =
            "Lcom/hbm/explosion/ExplosionLarge;spawnMissileDebris(Lnet/minecraft/world/World;DDDDDDDLjava/util/List;"
                    + "Lnet/minecraft/item/ItemStack;)V"))
    private void rdp$scopeDebris(World world, double x, double y, double z, double velocityX, double velocityY,
                                 double velocityZ, double spread, List<ItemStack> debris, ItemStack rareDrop,
                                 Operation<Void> original) {
        if (!HbmMissileDefense.suppressLinkedTargetEffects((Entity) (Object) this)) {
            original.call(world, x, y, z, velocityX, velocityY, velocityZ, spread, debris, rareDrop);
        }
    }

    @Inject(method = "killMissile", at = @At("RETURN"))
    private void rdp$observeDestruction(CallbackInfo callback) {
        HbmMissileDefense.observeDestruction((Entity) (Object) this);
    }
}
