package com.rdp.militarycore.mixin;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.norwood.mcheli.aircraft.MCH_EntityAircraft;
import com.rdp.militarycore.integration.TechgunsDecoyPolicy;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import techguns.entities.npcs.AttackHelicopter;

@Pseudo
@Mixin(targets = "com.norwood.mcheli.weapon.MCH_EntityAAMissile", remap = false)
public abstract class MixinMCHAAMissileDecoys {
    @Definition(id = "MCH_EntityAircraft", type = MCH_EntityAircraft.class)
    @Expression("? instanceof MCH_EntityAircraft")
    @ModifyExpressionValue(
            method = "findSeekerDecoy",
            at = @At(value = "MIXINEXTRAS:EXPRESSION"),
            require = 1,
            remap = false)
    private boolean rdpMilitaryCore$allowTechgunsHelicopterDecoys(boolean isMCHAircraft, Entity target) {
        return TechgunsDecoyPolicy.isEligible(
                isMCHAircraft,
                target instanceof AttackHelicopter);
    }
}
