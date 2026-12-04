package com.rdp.militarycore.mixin;

import com.rdp.militarycore.integration.StructureCombat;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Explosion;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Set;

@Pseudo
@Mixin(targets = "com.wartec.wartecmod.port.integration.LegacyVntExplosion", remap = false)
public abstract class MixinWarTechFactionImpactBlocks {
    @Inject(method = "processBlocks", at = @At("HEAD"))
    private static void rdp$protectBeforeBlockCallbacks(World world, Explosion explosion, Set<BlockPos> blocks,
                                                        IBlockState fill, CallbackInfo callback) {
        StructureCombat.filterImpactBlocks(world, blocks);
    }
}
