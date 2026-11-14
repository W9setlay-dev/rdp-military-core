package com.rdp.militarycore.mixin;

import com.norwood.mcheli.weapon.MCH_EntityBaseBullet;
import com.norwood.mcheli.weapon.MCH_WeaponGuidanceSystem;
import com.norwood.mcheli.weapon.MCH_WeaponInfo;
import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.integration.TechgunsTargetingPolicy;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import techguns.entities.npcs.AttackHelicopter;

@Pseudo
@Mixin(targets = "com.norwood.mcheli.weapon.MCH_EntityBaseBullet", remap = false)
public abstract class MixinMCHAirTargeting {
    @Shadow(remap = false)
    private double calculateAngle(Entity target, Vec3d guidanceVector) {
        throw new AssertionError();
    }

    @Inject(method = "isValidAATarget", at = @At("HEAD"), cancellable = true, remap = false)
    private void rdpMilitaryCore$allowHostileTechgunsHelicopters(
            Entity target, Vec3d guidanceVector, double maximumAngle,
            CallbackInfoReturnable<Boolean> callbackInfo) {
        if (!(target instanceof AttackHelicopter)) {
            return;
        }

        MCH_EntityBaseBullet projectile = (MCH_EntityBaseBullet) (Object) this;
        MCH_WeaponInfo weaponInfo = projectile.getInfo();
        if (!(projectile.world instanceof WorldServer)
                || projectile.world.isRemote
                || target.world != projectile.world
                || !target.isEntityAlive()
                || weaponInfo == null
                || MCH_WeaponGuidanceSystem.isEntityOnGround(
                target, weaponInfo.lockMinHeight)) {
            callbackInfo.setReturnValue(false);
            return;
        }

        Entity shooter = projectile.shootingAircraft;
        if (shooter == null || FactionCore.INSTANCE == null) {
            callbackInfo.setReturnValue(false);
            return;
        }

        ResourceLocation shooterFaction = FactionCore.INSTANCE.getEntityFaction(shooter);
        ResourceLocation targetFaction = FactionCore.INSTANCE.getEntityFaction(target);
        boolean hostile = shooterFaction != null && targetFaction != null
                && FactionCore.INSTANCE.isHostile(shooterFaction, targetFaction);
        double angle = calculateAngle(target, guidanceVector);
        callbackInfo.setReturnValue(TechgunsTargetingPolicy.isValid(
                hostile, angle, maximumAngle));
    }
}
