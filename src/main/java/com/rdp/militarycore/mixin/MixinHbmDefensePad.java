package com.rdp.militarycore.mixin;

import com.hbm.interfaces.IBomb.BombReturnCode;
import com.rdp.militarycore.integration.HbmMissileDefense;
import com.rdp.militarycore.integration.RegisteredSites;
import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = HbmMissileDefense.LAUNCH_PAD, remap = false)
public abstract class MixinHbmDefensePad {
    @Inject(method = "launchToEntity", at = @At("HEAD"), cancellable = true)
    private void rdp$checkEntity(Entity target, CallbackInfoReturnable<BombReturnCode> result) {
        TileEntity tile = (TileEntity) (Object) this;
        if (RegisteredSites.isManagedStrategicPad(tile) || !HbmMissileDefense.permitsLaunch(tile, target)) {
            result.setReturnValue(BombReturnCode.ERROR_INCOMPATIBLE);
        }
    }

    @Inject(method = "launchToCoordinate", at = @At("HEAD"), cancellable = true)
    private void rdp$checkCoordinate(int x, int z, CallbackInfoReturnable<BombReturnCode> result) {
        TileEntity tile = (TileEntity) (Object) this;
        if (!HbmMissileDefense.permitsLaunch(tile, null)
                || RegisteredSites.isManagedStrategicPad(tile) && !RegisteredSites.permitsStrategicCoordinates(tile, x, z)) {
            result.setReturnValue(BombReturnCode.ERROR_INCOMPATIBLE);
        }
    }

    @Inject(method = "launchFromDesignator", at = @At("HEAD"), cancellable = true)
    private void rdp$checkStrategicDesignator(CallbackInfoReturnable<BombReturnCode> result) {
        TileEntity tile = (TileEntity) (Object) this;
        if (RegisteredSites.isManagedStrategicPad(tile) && !RegisteredSites.permitsStrategicDesignator(tile)) {
            result.setReturnValue(BombReturnCode.ERROR_INCOMPATIBLE);
        }
    }

    @Inject(method = "finalizeLaunch", at = @At("HEAD"))
    private void rdp$recordNativeLaunch(Entity missile, CallbackInfo callback) {
        HbmMissileDefense.recordLaunch((TileEntity) (Object) this, missile);
    }
}
