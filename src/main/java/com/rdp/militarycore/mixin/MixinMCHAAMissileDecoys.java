package com.rdp.militarycore.mixin;

import com.norwood.mcheli.aircraft.MCH_EntityAircraft;
import com.rdp.militarycore.integration.TechgunsDecoyPolicy;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import techguns.entities.npcs.AttackHelicopter;

@Mixin(targets = "com.norwood.mcheli.weapon.MCH_EntityAAMissile", remap = false)
public abstract class MixinMCHAAMissileDecoys {
    @Redirect(
            method = "findSeekerDecoy",
            at = @At(
                    value = "INSTANCEOF",
                    target = "Lcom/norwood/mcheli/aircraft/MCH_EntityAircraft;"),
            remap = false)
    private boolean rdpMilitaryCore$allowTechgunsHelicopterDecoys(Entity target) {
        return TechgunsDecoyPolicy.isEligible(
                target instanceof MCH_EntityAircraft,
                target instanceof AttackHelicopter);
    }
}
