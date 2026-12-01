package com.rdp.militarycore.mixin;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.integration.RegisteredSites;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.hbm.tileentity.machine.oil.TileEntityOilDrillBase", remap = false)
public abstract class MixinHbmOilGarrison {
    @Inject(method = "canPump()Z", at = @At("HEAD"), cancellable = true)
    private void rdp$pauseAtStationedGarrison(CallbackInfoReturnable<Boolean> result) {
        TileEntity machine = (TileEntity) (Object) this;
        if (!(machine.getWorld() instanceof WorldServer)) return;
        FactionCore core = FactionCore.INSTANCE;
        if (core == null || core.getSimulation() == null) return;
        RegisteredSites sites = core.getSimulation().registeredSites();
        if (sites.shouldPauseNativeHbmOil((WorldServer) machine.getWorld(), machine.getPos())) {
            result.setReturnValue(false);
        }
    }
}
