package com.rdp.militarycore.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.integration.RegisteredSites;
import com.rdp.militarycore.integration.WarTechDefenseFlight;
import com.wartec.wartecmod.port.entity.EntityWarTechMissile;
import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.wartec.wartecmod.port.gameplay.TileEntityWarTechMachine", remap = false)
public abstract class MixinWarTechBlockDefense {
    @WrapOperation(method = "engageTarget", at = @At(value = "INVOKE", target =
            "Lcom/wartec/wartecmod/port/integration/VlsInterceptorGuidance;configureStationaryLaunch("
                    + "Lcom/wartec/wartecmod/port/entity/EntityWarTechMissile;Lnet/minecraft/entity/Entity;I)Z"))
    private boolean rdp$bindBlockInterception(EntityWarTechMissile missile, Entity target, int tier,
                                               Operation<Boolean> original) {
        WarTechDefenseFlight.bindBlock((TileEntity) (Object) this, missile, target);
        return original.call(missile, target, tier);
    }

    @Inject(method = "engageTarget", at = @At("HEAD"), cancellable = true)
    private void rdp$checkSiteEngagement(Entity target, CallbackInfoReturnable<Boolean> result) {
        TileEntity launcher = (TileEntity) (Object) this;
        if (!(launcher.getWorld() instanceof WorldServer)) return;
        RegisteredSites sites = FactionCore.INSTANCE == null || FactionCore.INSTANCE.getSimulation() == null
                ? null : RegisteredSites.current();
        if (sites == null) return;
        String team;
        try {
            team = (String) launcher.getClass().getMethod("getOwnerTeam").invoke(launcher);
        } catch (ReflectiveOperationException unavailable) {
            team = "";
        }
        if (!sites.permitsBlockInterception((WorldServer) launcher.getWorld(), launcher.getPos(), team, target)) {
            result.setReturnValue(false);
        }
    }
}
