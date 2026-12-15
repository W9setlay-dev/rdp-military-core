package com.rdp.militarycore.mixin;

import com.rdp.militarycore.warfare.ProjectileSpawnState;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Entity.class, remap = false)
public abstract class MixinProjectileSpawnState implements ProjectileSpawnState {
    @Unique private boolean rdp$restored;
    @Unique private long rdp$projectileSpawnTick = -1;
    @Inject(method = "func_70020_e", at = @At("HEAD"), remap = false)
    private void rdp$restoredBody(NBTTagCompound data, CallbackInfo callback) {
        rdp$restored = true; rdp$projectileSpawnTick = -1;
    }
    public void rdpRecordProjectileSpawn(long tick) {
        if (!rdp$restored && rdp$projectileSpawnTick < 0) rdp$projectileSpawnTick = tick;
    }
    public long rdpProjectileSpawnTick() { return rdp$restored ? -1 : rdp$projectileSpawnTick; }
}
