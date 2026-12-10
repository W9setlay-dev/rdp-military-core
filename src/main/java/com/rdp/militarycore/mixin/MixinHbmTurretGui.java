package com.rdp.militarycore.mixin;

import com.rdp.militarycore.integration.HbmStructureTurrets;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = {
        "com.hbm.tileentity.turret.TileEntityTurretArty",
        "com.hbm.tileentity.turret.TileEntityTurretChekhov",
        "com.hbm.tileentity.turret.TileEntityTurretFriendly",
        "com.hbm.tileentity.turret.TileEntityTurretFritz",
        "com.hbm.tileentity.turret.TileEntityTurretHIMARS",
        "com.hbm.tileentity.turret.TileEntityTurretHoward",
        "com.hbm.tileentity.turret.TileEntityTurretJeremy",
        "com.hbm.tileentity.turret.TileEntityTurretMaxwell",
        "com.hbm.tileentity.turret.TileEntityTurretRichard",
        "com.hbm.tileentity.turret.TileEntityTurretSentry",
        "com.hbm.tileentity.turret.TileEntityTurretTauon"
}, remap = false)
public abstract class MixinHbmTurretGui {
    @Inject(method = "provideContainer(ILnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;III)Lnet/minecraft/inventory/Container;",
            at = @At("HEAD"), cancellable = true)
    private void rdp$authorizeGui(int id, EntityPlayer player, World world, int x, int y, int z,
                                  CallbackInfoReturnable<Container> result) {
        if (!HbmStructureTurrets.permitsControl((TileEntity) (Object) this, player)) result.setReturnValue(null);
    }
}
