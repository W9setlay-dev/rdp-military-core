package com.rdp.militarycore.mixin;

import com.rdp.militarycore.ai.AIAirToAirAttack;
import com.rdp.militarycore.ai.AICountermeasureRelease;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAITasks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import techguns.entities.ai.TGEntityAIFindEntityNearestPlayer;
import techguns.entities.npcs.AttackHelicopter;

@Mixin(value = AttackHelicopter.class, remap = false)
public abstract class MixinAttackHelicopter {
    private static final String NATIVE_VOLLEY_TASK =
            "techguns.entities.npcs.AttackHelicopter$AIHelicopterAttack";

    // API Reference: Techguns 2.2.0.1 AttackHelicopter.func_184651_r,
    // AIHelicopterAttack, and TGEntityAIFindEntityNearestPlayer (verified with javap).
    @Inject(method = "func_184651_r", at = @At("RETURN"), remap = false)
    private void rdpMilitaryCore$addFactionAwareAirToAirTask(CallbackInfo callbackInfo) {
        EntityLiving helicopter = (EntityLiving) (Object) this;
        EntityAITasks tasks = helicopter.tasks;
        EntityAITasks targetTasks = helicopter.targetTasks;
        EntityAIBase playerTargetTask = null;
        EntityAIBase nativeVolleyTask = null;
        for (EntityAITasks.EntityAITaskEntry entry
                : targetTasks.taskEntries) {
            if (entry.action instanceof TGEntityAIFindEntityNearestPlayer) {
                playerTargetTask = entry.action;
            }
        }
        for (EntityAITasks.EntityAITaskEntry entry : tasks.taskEntries) {
            if (NATIVE_VOLLEY_TASK.equals(entry.action.getClass().getName())) {
                nativeVolleyTask = entry.action;
                break;
            }
        }
        if (playerTargetTask != null) {
            targetTasks.removeTask(playerTargetTask);
        }
        if (nativeVolleyTask == null) {
            throw new IllegalStateException("Techguns AttackHelicopter native volley task was not found; "
                    + "refusing to run a duplicate projectile attack.");
        }
        tasks.removeTask(nativeVolleyTask);
        tasks.addTask(4, new AIAirToAirAttack(helicopter));
        tasks.addTask(1, new AICountermeasureRelease(
                (AttackHelicopter) (Object) this));
    }
}
