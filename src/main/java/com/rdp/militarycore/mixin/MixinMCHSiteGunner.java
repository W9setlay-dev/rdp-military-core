package com.rdp.militarycore.mixin;

import com.norwood.mcheli.aircraft.MCH_EntityAircraft;
import com.norwood.mcheli.mob.MCH_EntityGunner;
import com.norwood.mcheli.weapon.MCH_WeaponParam;
import com.norwood.mcheli.weapon.MCH_WeaponSet;
import com.rdp.militarycore.integration.McHeliGround;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = MCH_EntityGunner.class, remap = false)
public abstract class MixinMCHSiteGunner implements McHeliGround.GunnerGuarded {
    @Shadow private boolean checkPitch(EntityLivingBase entity, MCH_EntityAircraft aircraft, Vec3d origin) {
        throw new AssertionError();
    }

    @Shadow private boolean isInAttackable(EntityLivingBase entity, MCH_EntityAircraft aircraft,
                                          MCH_WeaponSet weapon, Vec3d origin) {
        throw new AssertionError();
    }

    @Inject(method = "shotTarget", at = @At("HEAD"), cancellable = true)
    private void rdpSelectSiteTarget(MCH_EntityAircraft aircraft, CallbackInfo callback) {
        MCH_EntityGunner gunner = (MCH_EntityGunner) (Object) this;
        if (!McHeliGround.crew(gunner)) return;
        EntityLivingBase target = McHeliGround.target(gunner, aircraft);
        if (target == null) {
            gunner.targetEntity = null;
            callback.cancel();
            return;
        }
        if (target != gunner.targetEntity) {
            gunner.targetPrevPosX = target.posX;
            gunner.targetPrevPosY = target.posY;
            gunner.targetPrevPosZ = target.posZ;
        }
        gunner.targetEntity = target;
        gunner.switchTargetCount = 2;
    }

    @Redirect(method = "shotTarget", at = @At(value = "INVOKE", target =
            "Lcom/norwood/mcheli/aircraft/MCH_EntityAircraft;useCurrentWeapon(Lcom/norwood/mcheli/weapon/MCH_WeaponParam;)Z"))
    private boolean rdpAuthorizeSiteShot(MCH_EntityAircraft aircraft, MCH_WeaponParam shot) {
        MCH_EntityGunner gunner = (MCH_EntityGunner) (Object) this;
        if (McHeliGround.crew(gunner)) {
            if (!(gunner.targetEntity instanceof EntityLivingBase)
                    || !McHeliGround.canEngage(gunner, aircraft, gunner.targetEntity)
                    || aircraft.isInfinityAmmo(gunner)) return false;
            EntityLivingBase target = (EntityLivingBase) gunner.targetEntity;
            MCH_WeaponSet weapon = aircraft.getCurrentWeapon(gunner);
            Vec3d origin = gunner.getGunnerWeaponPos(aircraft, weapon);
            if (!checkPitch(target, aircraft, origin) || !isInAttackable(target, aircraft, weapon, origin)) return false;
        }
        return aircraft.useCurrentWeapon(shot);
    }

    @Inject(method = "autoUseCountermeasures", at = @At("HEAD"), cancellable = true)
    private void rdpNoUnassignedCountermeasures(MCH_EntityAircraft aircraft, CallbackInfo callback) {
        if (McHeliGround.crew((MCH_EntityGunner) (Object) this)) callback.cancel();
    }
}
