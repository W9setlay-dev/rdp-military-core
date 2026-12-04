package com.rdp.militarycore.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.event.JsonEventScheduler;
import com.rdp.militarycore.integration.WarTechProvider;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

@Pseudo
@Mixin(targets = "com.wartec.wartecmod.port.entity.EntityModernVehicle", remap = false)
public abstract class MixinWarTechLinkedMlrs implements WarTechProvider.LinkedMlrs {
    private static final String RDP_ORDER = "RdpLinkedMlrsOrder";
    private static final String RDP_TARGET = "RdpLinkedMlrsTarget";
    private static final String RDP_QUEUED = "RdpLinkedMlrsQueued";

    @Invoker("writeTarget")
    protected abstract void rdpWriteTarget(int slot, int x, int y, int z, int revision);

    @Invoker("beginSalvo")
    protected abstract boolean rdpBeginSalvo(EntityPlayer operator, int count);

    @Invoker("cancelQueue")
    protected abstract void rdpCancelQueue();

    @Shadow public abstract float getDeployment();
    @Shadow public abstract int getQueuedShots();
    @Shadow public abstract int targetCount();

    @Override
    public boolean rdpQueueLinkedShot(BlockPos target, UUID event) {
        Entity launcher = (Entity) (Object) this;
        if (launcher.getEntityData().hasUniqueId(RDP_ORDER) || getQueuedShots() != 0) return false;
        ((com.wartec.wartecmod.port.entity.EntityWarTechGroundVehicle) launcher).setDeployed(true);
        launcher.getEntityData().setLong(RDP_TARGET, target.toLong());
        launcher.getEntityData().setUniqueId(RDP_ORDER, event);
        return true;
    }

    @Inject(method = "tickQueue", at = @At("HEAD"), cancellable = true)
    private void rdpCheckOrder(CallbackInfo ci) {
        Entity launcher = (Entity) (Object) this;
        if (!launcher.getEntityData().hasUniqueId(RDP_ORDER)) return;
        JsonEventScheduler scheduler = FactionCore.INSTANCE == null ? null : FactionCore.INSTANCE.getEventScheduler();
        BlockPos target = BlockPos.fromLong(launcher.getEntityData().getLong(RDP_TARGET));
        if (scheduler != null && scheduler.permitsAssignedLaunch(launcher,
                launcher.getEntityData().getUniqueId(RDP_ORDER), target)) {
            if (getDeployment() >= 1F && getQueuedShots() == 0 && !launcher.getEntityData().getBoolean(RDP_QUEUED)) {
                for (int slot = 0; slot < targetCount(); slot++) {
                    rdpWriteTarget(slot, target.getX(), target.getY(), target.getZ(), 0);
                }
                if (rdpBeginSalvo(null, 1)) launcher.getEntityData().setBoolean(RDP_QUEUED, true);
            }
            return;
        }
        rdpCancelQueue();
        rdpClearOrder(launcher);
        ci.cancel();
    }

    @WrapOperation(method = "tickQueue", at = @At(value = "INVOKE", target =
            "Lcom/wartec/wartecmod/port/integration/MissileChunkLoader;spawnFlight(Lnet/minecraft/entity/Entity;)Z"))
    private boolean rdpTrackShot(Entity shot, Operation<Boolean> original) {
        Entity launcher = (Entity) (Object) this;
        if (!launcher.getEntityData().hasUniqueId(RDP_ORDER)) return original.call(shot);
        if (!WarTechProvider.isScopedImpact(shot)) {
            rdpCancelQueue();
            rdpClearOrder(launcher);
            return false;
        }
        JsonEventScheduler scheduler = FactionCore.INSTANCE.getEventScheduler();
        if (!scheduler.identifyAssignedShot(shot, launcher, launcher.getEntityData().getUniqueId(RDP_ORDER),
                BlockPos.fromLong(launcher.getEntityData().getLong(RDP_TARGET)))
                || !original.call(shot)) return false;
        rdpClearOrder(launcher);
        return true;
    }

    @Unique
    private static void rdpClearOrder(Entity launcher) {
        launcher.getEntityData().removeTag(RDP_ORDER + "Most");
        launcher.getEntityData().removeTag(RDP_ORDER + "Least");
        launcher.getEntityData().removeTag(RDP_TARGET);
        launcher.getEntityData().removeTag(RDP_QUEUED);
    }
}
