package com.rdp.militarycore.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.rdp.militarycore.integration.ParkedVehicleAccess;
import com.rdp.militarycore.integration.RegisteredSites;
import com.rdp.militarycore.integration.WarTechDefenseFlight;
import com.wartec.wartecmod.port.entity.EntityWarTechMissile;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.function.Predicate;

/** Applies site authority without replacing the provider's SHORAD fire control. */
@Pseudo
@Mixin(targets = "com.wartec.wartecmod.port.entity.EntityWarTechGroundVehicle", remap = false)
public abstract class MixinWarTechLegacySiteDefense implements ParkedVehicleAccess.DefenseGuarded {
    private boolean rdp$permits(Entity target) {
        Entity launcher = (Entity) (Object) this;
        if (!ParkedVehicleAccess.managed(launcher)) return true;
        RegisteredSites sites = RegisteredSites.current();
        return sites != null && sites.permitsInterception(launcher, target);
    }

    @WrapOperation(method = "tickShorad", at = @At(value = "INVOKE", target =
            "Lcom/wartec/wartecmod/port/network/MissileTrackingService;findLaunchThreat(Lnet/minecraft/world/World;Lnet/minecraft/util/math/Vec3d;IDJLjava/lang/String;ZILjava/util/function/Predicate;)Lnet/minecraft/entity/Entity;"))
    private Entity rdp$selectAuthorized(World world, Vec3d origin, int tier, double range, long key,
            String team, boolean local, int delay, Predicate<Entity> filter, Operation<Entity> original) {
        return original.call(world, origin, tier, range, key, team, local, delay,
                (Predicate<Entity>) target -> (filter == null || filter.test(target)) && rdp$permits(target));
    }

    @WrapOperation(method = "tickShorad", at = @At(value = "INVOKE", target =
            "Lcom/wartec/wartecmod/port/network/MissileTrackingService;findTrackingThreat(Lnet/minecraft/world/World;Lnet/minecraft/util/math/Vec3d;IDJLjava/lang/String;IZ)Lnet/minecraft/entity/Entity;"))
    private Entity rdp$trackAuthorized(World world, Vec3d origin, int tier, double range, long key,
            String team, int retained, boolean local, Operation<Entity> original) {
        Entity target = original.call(world, origin, tier, range, key, team, retained, local);
        return target != null && rdp$permits(target) ? target : null;
    }

    @WrapOperation(method = "tickShorad", at = @At(value = "INVOKE", target =
            "Lcom/wartec/wartecmod/port/network/MissileTrackingService;hasDefenseContact(Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/Vec3d;Ljava/lang/String;Z)Z"))
    private boolean rdp$retainedContact(World world, Entity target, Vec3d origin, String team,
            boolean local, Operation<Boolean> original) {
        return rdp$permits(target) && original.call(world, target, origin, team, local);
    }

    @Inject(method = "releaseShorad", at = @At("HEAD"), cancellable = true)
    private void rdp$checkRelease(Entity target, CallbackInfo callback) {
        if (!rdp$permits(target)) callback.cancel();
    }

    @Inject(method = "isGunTargetValid", at = @At("RETURN"), cancellable = true)
    private void rdp$checkGunTarget(Entity target, CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValue() && !rdp$permits(target)) result.setReturnValue(false);
    }

    @Inject(method = "fireGunBurst", at = @At("HEAD"), cancellable = true)
    private void rdp$checkGunRelease(Entity target, double x, double y, double z, double distance, CallbackInfo callback) {
        if (!rdp$permits(target)) callback.cancel();
    }

    @WrapOperation(method = "releaseShorad", at = @At(value = "INVOKE", target =
            "Lcom/wartec/wartecmod/port/integration/VlsInterceptorGuidance;configureMobileLaunch(Lcom/wartec/wartecmod/port/entity/EntityWarTechMissile;Lnet/minecraft/entity/Entity;IZ)Z"))
    private boolean rdp$bindInterception(EntityWarTechMissile missile, Entity target, int tier,
            boolean vertical, Operation<Boolean> original) {
        WarTechDefenseFlight.bindVehicle((Entity) (Object) this, missile, target);
        return original.call(missile, target, tier, vertical);
    }
}
