package com.rdp.militarycore.mixin;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.simulation.SimulationRuntime;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "noppes.npcs.entity.EntityNPCInterface", remap = false)
public abstract class MixinCustomNpcCheckpointTarget {
    @Inject(method = {"func_70624_b", "setAttackTarget"}, at = @At("HEAD"), cancellable = true)
    private void rdp$guardTargetBeforeNativeCombat(EntityLivingBase target, CallbackInfo result) {
        FactionCore core = FactionCore.INSTANCE;
        SimulationRuntime runtime = core == null ? null : core.getSimulation();
        if (target != null && runtime != null
                && runtime.deniesCheckpointTarget((EntityLivingBase) (Object) this, target)) {
            result.cancel();
        }
    }
}
