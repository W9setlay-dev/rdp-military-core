package com.rdp.militarycore.mixin;

import com.rdp.militarycore.integration.HbmRadarContacts;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.hbm.tileentity.machine.TileEntityMachineRadarNT", remap = false)
public abstract class MixinHbmRadarContacts {
    @Inject(method = "allocateTargets", at = @At("RETURN"))
    private void rdp$observeCompletedContacts(CallbackInfo callback) {
        HbmRadarContacts.observed((net.minecraft.tileentity.TileEntity)(Object)this);
    }
}
