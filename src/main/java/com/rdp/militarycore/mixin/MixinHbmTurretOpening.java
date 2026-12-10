package com.rdp.militarycore.mixin;

import com.hbm.blocks.BlockDummyable;
import com.rdp.militarycore.integration.HbmStructureTurrets;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.hbm.blocks.BlockDummyable", remap = false)
public abstract class MixinHbmTurretOpening {
    @Inject(method = "standardOpenBehavior(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/entity/player/EntityPlayer;I)Z",
            at = @At("HEAD"), cancellable = true)
    private void rdp$authorizePositionOpening(World world, net.minecraft.util.math.BlockPos position,
            EntityPlayer player, int gui, CallbackInfoReturnable<Boolean> result) {
        if (world.isRemote) return;
        TileEntity core = ((BlockDummyable) (Object) this).findCoreTE(world, position);
        if (core instanceof com.hbm.tileentity.turret.TileEntityTurretBaseNT
                && !HbmStructureTurrets.permitsControl(core, player)) result.setReturnValue(false);
    }

    @Inject(method = "standardOpenBehavior(Lnet/minecraft/world/World;IIILnet/minecraft/entity/player/EntityPlayer;I)Z",
            at = @At("HEAD"), cancellable = true)
    private void rdp$authorizeOpening(World world, int x, int y, int z, EntityPlayer player, int gui,
                                     CallbackInfoReturnable<Boolean> result) {
        if (world.isRemote) return;
        TileEntity core = ((BlockDummyable) (Object) this).findCoreTE(world, x, y, z);
        if (core instanceof com.hbm.tileentity.turret.TileEntityTurretBaseNT
                && !HbmStructureTurrets.permitsControl(core, player)) result.setReturnValue(false);
    }
}
