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
        if (npc.world instanceof net.minecraft.world.WorldServer && com.rdp.militarycore.FactionCore.INSTANCE != null) {
            com.rdp.militarycore.simulation.SimulationRuntime runtime =
                    com.rdp.militarycore.FactionCore.INSTANCE.getSimulation();
            com.rdp.militarycore.simulation.SimulationData.Asset asset = runtime == null ? null : runtime.activeAsset(npc);
            if (asset != null && !com.rdp.militarycore.integration.StationedDefenseCrew.authorizes(
                    (net.minecraft.world.WorldServer) npc.world, runtime.data().getSite(asset.siteId), npc)) return true;
        }
        RegisteredSites sites = WarTechProvider.garrisonVerified() && !npc.world.isRemote ? RegisteredSites.current() : null;
        return sites != null && !sites.permitsTroopTarget(npc, target);
    }
}
