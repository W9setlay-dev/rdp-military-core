package com.rdp.militarycore.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.rdp.militarycore.integration.WarTechTracking;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.wartec.wartecmod.port.network.MissileTrackingService", remap = false)
public abstract class MixinWarTechTracking {
    @Inject(method = "updateRadarSweep(Lnet/minecraft/world/World;IDDDDDILjava/lang/String;I)I", at = @At("RETURN"))
    private static void rdp$completedRadar(World world, int radar, double x, double y, double z, double range,
                                           double ceiling, int tier, String owner, int mode, CallbackInfoReturnable<Integer> result) {
        WarTechTracking.radar(world, radar, owner, range);
    }
    @Inject(method = "hasDefenseContact", at = @At("RETURN"), cancellable = true)
    private static void rdp$satelliteContact(World world, Entity target, Vec3d origin, String owner, boolean local,
                                             CallbackInfoReturnable<Boolean> result) {
        result.setReturnValue(WarTechTracking.satelliteContact(world, target, origin, owner, result.getReturnValue()));
    }
    @WrapOperation(method = "selectDefenseThreat", at = @At(value = "INVOKE", target =
            "Lcom/wartec/wartecmod/port/planning/DefenseDoctrine;priority(Lnet/minecraft/world/World;JLnet/minecraft/util/math/Vec3d;Ljava/lang/String;Lnet/minecraft/entity/Entity;)D"))
    private static double rdp$incomingPriority(World world, long key, Vec3d origin, String owner, Entity target, Operation<Double> original) {
        return WarTechTracking.priority(world, owner, target, original.call(world, key, origin, owner, target));
    }
}
