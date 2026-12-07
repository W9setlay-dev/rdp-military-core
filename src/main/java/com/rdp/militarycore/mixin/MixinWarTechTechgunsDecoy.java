package com.rdp.militarycore.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.rdp.militarycore.integration.TechgunsAirCombat;
import com.rdp.militarycore.projectile.TechgunsCountermeasureProjectile;
import net.minecraft.entity.Entity;
import net.minecraftforge.fml.common.Loader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import techguns.entities.npcs.AttackHelicopter;

@Pseudo
@Mixin(targets = "com.wartec.wartecmod.port.entity.EntityWarTechOrdnance", remap = false)
public abstract class MixinWarTechTechgunsDecoy {
    @WrapOperation(method = "tickAirToAir()V", at = @At(value = "INVOKE", target =
            "Lcom/wartec/wartecmod/port/network/MissileTrackingService;getThreatTier(Lnet/minecraft/entity/Entity;)I"))
    private int rdp$validateAssignedTechgunsTarget(Entity target, Operation<Integer> original) {
        if (!(target instanceof AttackHelicopter)) return original.call(target);
        String owner = TechgunsAirCombat.faction((Entity) (Object) this);
        return TechgunsAirCombat.isAirborneAircraft(target) && TechgunsAirCombat.hostile(owner, target) ? 1 : 0;
    }

    @WrapOperation(method = "tickAirToAir()V", at = @At(value = "INVOKE", target =
            "Lcom/wartec/wartecmod/port/integration/AircraftCountermeasureCompat;tryDecoy(Lnet/minecraft/entity/Entity;I)Z"))
    private boolean rdp$tryTechgunsFlare(Entity target, int cost, Operation<Boolean> original) {
        if (target instanceof AttackHelicopter && Loader.isModLoaded("mcheli")) {
            return TechgunsCountermeasureProjectile.tryRelease((AttackHelicopter) target);
        }
        return original.call(target, cost);
    }
}
