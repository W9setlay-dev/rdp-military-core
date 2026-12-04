package com.rdp.militarycore.mixin;

import com.hbm.explosion.vanillant.ExplosionVNT;
import com.rdp.militarycore.integration.StructureCombat;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.HashSet;

@Pseudo
@Mixin(targets = "com.hbm.explosion.vanillant.standard.BlockProcessorStandard", remap = false)
public abstract class MixinHbmFactionImpactBlocks {
    @Inject(method = "process", at = @At("HEAD"))
    private void rdp$protectBeforeBlockCallbacks(ExplosionVNT explosion, World world, double x, double y, double z,
                                                 HashSet<BlockPos> blocks, CallbackInfo callback) {
        StructureCombat.filterImpactBlocks(world, blocks);
    }
}
