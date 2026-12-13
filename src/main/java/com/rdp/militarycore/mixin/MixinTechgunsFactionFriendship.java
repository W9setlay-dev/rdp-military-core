package com.rdp.militarycore.mixin;

import com.rdp.militarycore.integration.TechgunsBridge;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Respect enrolled ownership before the native hard-coded team damage filter. */
@Mixin(targets={"techguns.entities.npcs.ArmySoldier", "techguns.entities.npcs.Commando",
        "techguns.entities.npcs.Bandit"}, remap=false)
public abstract class MixinTechgunsFactionFriendship {
    @Inject(method="isFriendlyEntity", at=@At("HEAD"), cancellable=true, remap=false)
    private void rdp$enrolledFriendship(Entity source, CallbackInfoReturnable<Boolean> callback) {
        Boolean friendly = TechgunsBridge.managedFriendship((EntityLivingBase)(Object)this, source);
        if (friendly != null) callback.setReturnValue(friendly);
    }
}
