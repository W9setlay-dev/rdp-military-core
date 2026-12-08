package com.rdp.militarycore.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.hbm.entity.missile.EntityMissileBaseNT;
import com.rdp.militarycore.integration.HbmMissileDefense;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collections;
import java.util.List;

@Pseudo
@Mixin(targets = HbmMissileDefense.INTERCEPTOR, remap = false)
public abstract class MixinHbmDefenseInterception {
    @Shadow public Entity tracking;

    @Inject(method = "func_70071_h_", at = @At("HEAD"), cancellable = true)
    private void rdp$restoreAuthorizedTarget(CallbackInfo callback) {
        Entity interceptor = (Entity) (Object) this;
        if (interceptor.world.isRemote || !HbmMissileDefense.managed(interceptor)) return;
        tracking = HbmMissileDefense.authorizedTarget(interceptor);
        if (tracking == null) {
            interceptor.setDead();
            callback.cancel();
        } else {
            HbmMissileDefense.observeEngagement(interceptor, tracking);
        }
    }

    @ModifyExpressionValue(method = "func_70071_h_", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/World;func_72872_a(Ljava/lang/Class;Lnet/minecraft/util/math/AxisAlignedBB;)Ljava/util/List;"))
    private List<Entity> rdp$limitNativeMissileDamage(List<Entity> candidates) {
        if (!HbmMissileDefense.managed((Entity) (Object) this)) return candidates;
        return candidates.contains(tracking) ? Collections.singletonList(tracking) : Collections.emptyList();
    }

    @WrapOperation(method = "func_70071_h_", at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD,
            target = "Lcom/hbm/entity/missile/EntityMissileBaseNT;health:I"))
    private void rdp$recordLethalDamage(EntityMissileBaseNT target, int health, Operation<Void> original) {
        int previous = target.health;
        original.call(target, health);
        HbmMissileDefense.recordLethalDamage((Entity) (Object) this, target, previous, target.health);
    }

    @WrapOperation(method = "aimAtTarget", at = @At(value = "INVOKE", target =
            "Lcom/hbm/explosion/ExplosionLarge;explode(Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;DDDFZZZ)V"))
    private void rdp$scopeGuidanceExplosion(World world, Entity thrower, double x, double y, double z,
                                            float strength, boolean cloud, boolean rubble, boolean shrapnel,
                                            Operation<Void> original) {
        if (!HbmMissileDefense.suppressLinkedInterceptorEffects((Entity) (Object) this, tracking)) {
            original.call(world, thrower, x, y, z, strength, cloud, rubble, shrapnel);
        }
    }

    @WrapOperation(method = {"func_70071_h_", "onImpact"}, at = @At(value = "INVOKE", target =
            "Lcom/hbm/explosion/ExplosionLarge;explode(Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;DDDFZZZ)V"))
    private void rdp$identifyInterceptExplosion(World world, Entity thrower, double x, double y, double z,
                                                float strength, boolean cloud, boolean rubble, boolean shrapnel,
                                                Operation<Void> original) {
        Entity interceptor = (Entity) (Object) this;
        if (HbmMissileDefense.suppressLinkedInterceptorEffects(interceptor, tracking)) {
            HbmMissileDefense.observeInterception(interceptor, tracking);
            return;
        }
        Entity previous = HbmMissileDefense.beginExplosion(interceptor);
        try {
            HbmMissileDefense.observeInterception(interceptor, tracking);
            original.call(world, thrower, x, y, z, strength, cloud, rubble, shrapnel);
        } finally {
            HbmMissileDefense.endExplosion(previous);
        }
    }
}
