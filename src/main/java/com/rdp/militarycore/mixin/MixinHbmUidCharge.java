package com.rdp.militarycore.mixin;

import com.rdp.militarycore.warfare.uid.HbmUidCharge;
import net.minecraft.world.Explosion;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.hbm.explosion.ExplosionNT", remap = false)
public abstract class MixinHbmUidCharge extends Explosion {
    private MixinHbmUidCharge(World world) { super(world, null, 0, 0, 0, 0, false, false); }
    @Inject(method = {"func_77279_a", "doExplosionB"}, at = @At("HEAD"), remap = false)
    private void rdp$filterUidMiningCharge(boolean particles, CallbackInfo callback) {
        HbmUidCharge.filter(getAffectedBlockPositions());
    }
}
