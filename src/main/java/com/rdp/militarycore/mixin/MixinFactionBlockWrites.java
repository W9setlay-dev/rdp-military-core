package com.rdp.militarycore.mixin;

import com.rdp.militarycore.integration.StructureCombat;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(World.class)
public abstract class MixinFactionBlockWrites {
    @Inject(method = {"func_180501_a", "setBlockState"}, at = @At("HEAD"),
            remap = false, cancellable = true)
    private void rdp$checkManagedWrite(BlockPos position, IBlockState state, int flags,
                                       CallbackInfoReturnable<Boolean> callback) {
        if (!StructureCombat.permitsWrite((World) (Object) this, position)) callback.setReturnValue(false);
    }
}
