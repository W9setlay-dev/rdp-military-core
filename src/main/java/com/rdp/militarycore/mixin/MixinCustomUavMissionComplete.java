package com.rdp.militarycore.mixin;

import com.rdp.militarycore.recon.UavReconAdapter;
import com.rdp.militarycore.FactionCore;
import com.wartec.wartecmod.port.entity.EntityCustomUav;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.wartec.wartecmod.port.entity.EntityCustomUav", remap = false)
public abstract class MixinCustomUavMissionComplete {
    @Inject(method = "finishMission()V", at = @At("RETURN"), remap = false)
    private void rdp$publishMissionRecon(CallbackInfo callbackInfo) {
        EntityCustomUav uav = (EntityCustomUav) (Object) this;
        if (FactionCore.INSTANCE != null && FactionCore.INSTANCE.getEventScheduler() != null
                && uav.getReconReport() != null && (uav.getReconReport().getCellCount() > 0
                    || uav.getReconReport().getContactCount() > 0)) {
            FactionCore.INSTANCE.getEventScheduler().observeNativeRecon(uav);
        }
        UavReconAdapter.onMissionCompleted(uav);
    }
}
