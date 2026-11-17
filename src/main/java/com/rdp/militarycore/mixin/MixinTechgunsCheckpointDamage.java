package com.rdp.militarycore.mixin;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.simulation.SimulationRuntime;
import net.minecraft.entity.Entity;
import net.minecraft.util.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = {"techguns.entities.npcs.ArmySoldier", "techguns.entities.npcs.Bandit",
        "techguns.entities.npcs.Commando"}, remap = false)
public abstract class MixinTechgunsCheckpointDamage {
    @Inject(method = "isFriendlyDamage", at = @At("RETURN"), cancellable = true)
    private void rdp$applyCheckpointAllegiance(DamageSource damage, CallbackInfoReturnable<Boolean> result) {
        if (!result.getReturnValue() || FactionCore.INSTANCE == null) return;
        Entity victim = (Entity) (Object) this;
        SimulationRuntime simulation = FactionCore.INSTANCE.getSimulation();
        if (simulation != null && simulation.permitsCheckpointGunfire(victim, damage)) result.setReturnValue(false);
    }
}
