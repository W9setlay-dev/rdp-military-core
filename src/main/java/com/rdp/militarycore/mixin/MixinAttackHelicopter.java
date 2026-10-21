package com.rdp.militarycore.mixin;

import com.rdp.militarycore.ai.AIAirToAirAttack;
import com.rdp.militarycore.ai.AICountermeasureRelease;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAITasks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import techguns.entities.ai.TGEntityAIFindEntityNearestPlayer;

@Mixin(targets = "techguns.entities.npcs.AttackHelicopter", remap = false)
public abstract class MixinAttackHelicopter {
    @Shadow(remap = false)
    protected EntityAITasks field_70714_bg;

    @Shadow(remap = false)
    protected EntityAITasks field_70715_bh;

    // API Reference: Techguns AttackHelicopter.func_184651_r and
    // TGEntityAIFindEntityNearestPlayer (verified via javap, 2026-10-21).
    @Inject(method = "func_184651_r", at = @At("RETURN"), remap = false)
    private void rdpMilitaryCore$addFactionAwareAirToAirTask(CallbackInfo callbackInfo) {
        EntityAIBase playerTargetTask = null;
        for (EntityAITasks.EntityAITaskEntry entry : field_70715_bh.taskEntries) {
            if (entry.action instanceof TGEntityAIFindEntityNearestPlayer) {
                playerTargetTask = entry.action;
                break;
            }
        }
        if (playerTargetTask != null) {
            field_70715_bh.removeTask(playerTargetTask);
        }
        field_70714_bg.addTask(4, new AIAirToAirAttack((net.minecraft.entity.EntityLiving) (Object) this));
        field_70714_bg.addTask(1, new AICountermeasureRelease(
                (techguns.entities.npcs.AttackHelicopter) (Object) this));
    }
}
