package com.rdp.militarycore.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.rdp.militarycore.integration.RegisteredSites;
import com.rdp.militarycore.integration.WarTechProvider;
import com.wartec.wartecmod.port.garrison.EntityGarrisonNpc;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.wartec.wartecmod.port.garrison.EntityGarrisonNpc", remap = false)
public abstract class MixinWarTechGarrisonTarget {
    @WrapOperation(method = {"scan()V", "dutyTick()V"}, at = @At(value = "INVOKE", target =
            "Lcom/wartec/wartecmod/port/garrison/GarrisonAccess;friendly(Lcom/wartec/wartecmod/port/garrison/EntityGarrisonNpc;Lnet/minecraft/entity/Entity;)Z"))
    private boolean rdp$respectSiteTargeting(EntityGarrisonNpc npc, Entity target, Operation<Boolean> original) {
        if (original.call(npc, target)) return true;
        RegisteredSites sites = WarTechProvider.garrisonVerified() && !npc.world.isRemote ? RegisteredSites.current() : null;
        return sites != null && !sites.permitsTroopTarget(npc, target);
    }
}
