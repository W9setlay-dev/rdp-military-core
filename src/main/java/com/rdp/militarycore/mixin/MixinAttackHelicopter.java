package com.rdp.militarycore.mixin;

import com.rdp.militarycore.ai.AIAirToAirAttack;
import com.rdp.militarycore.ai.AICountermeasureRelease;
import net.minecraftforge.fml.common.Loader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import techguns.entities.npcs.AttackHelicopter;

@Mixin(value = AttackHelicopter.class, remap = false)
public abstract class MixinAttackHelicopter {
    @org.spongepowered.asm.mixin.Unique private static boolean rdp$missingVolleyWarned;
    @Inject(method = "func_184651_r()V", at = @At("RETURN"))
    private void rdp$installAirCombatTasks(CallbackInfo info) {
        AttackHelicopter helicopter = (AttackHelicopter) (Object) this;
        boolean nativeVolley = helicopter.tasks.taskEntries.stream().anyMatch(task ->
                "techguns.entities.npcs.AttackHelicopter$AIHelicopterAttack".equals(task.action.getClass().getName()));
        if (!nativeVolley) {
            if (!rdp$missingVolleyWarned) {
                rdp$missingVolleyWarned = true;
                org.apache.logging.log4j.LogManager.getLogger("rdp_military_adapters").warn("Techguns native volley task absent; core helicopter AI injection skipped");
            }
            return;
        }
        helicopter.tasks.addTask(4, new AIAirToAirAttack(helicopter));
        if (Loader.isModLoaded("mcheli")) {
            helicopter.tasks.addTask(1, new AICountermeasureRelease(helicopter));
        }
    }
}
