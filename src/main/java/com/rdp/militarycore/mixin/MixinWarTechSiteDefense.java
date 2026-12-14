package com.rdp.militarycore.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.integration.ParkedVehicleAccess;
import com.rdp.militarycore.integration.RegisteredSites;
import com.rdp.militarycore.integration.WarTechDefenseFlight;
import com.wartec.wartecmod.port.entity.EntityWarTechMissile;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.wartec.wartecmod.port.entity.EntityModernVehicle", remap = false)
public abstract class MixinWarTechSiteDefense implements ParkedVehicleAccess.DefenseGuarded {
    @WrapOperation(method = "launchInterceptor", at = @At(value = "INVOKE", target =
            "Lcom/wartec/wartecmod/port/integration/VlsInterceptorGuidance;configureMobileLaunch("
                    + "Lcom/wartec/wartecmod/port/entity/EntityWarTechMissile;Lnet/minecraft/entity/Entity;IZ)Z"))
    private boolean rdp$bindMobileInterception(EntityWarTechMissile missile, Entity target, int tier,
                                                boolean vertical, Operation<Boolean> original) {
        WarTechDefenseFlight.bindVehicle((Entity) (Object) this, missile, target);
        boolean accepted = original.call(missile, target, tier, vertical);
        if (accepted && FactionCore.INSTANCE != null && FactionCore.INSTANCE.warfare() != null) {
            FactionCore.INSTANCE.warfare().trackDefenseFlight(missile);
        }
        return accepted;
    }

    @WrapOperation(method = "eligible", at = @At(value = "INVOKE", target =
            "Lcom/wartec/wartecmod/port/network/MissileTrackingService;hasDefenseContact(Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/Vec3d;Ljava/lang/String;Z)Z"))
    private boolean rdp$authorizeStealthContact(net.minecraft.world.World world, Entity target,
            net.minecraft.util.math.Vec3d origin, String team, boolean local, Operation<Boolean> original) {
        if (!com.rdp.militarycore.integration.McHeliVehicleProvider.radarInvisible(target)) {
            boolean contact = original.call(world, target, origin, team, local);
            if (contact && world instanceof net.minecraft.world.WorldServer && FactionCore.INSTANCE != null
                    && FactionCore.INSTANCE.warfare() != null && FactionCore.INSTANCE.getSimulation() != null) {
                com.rdp.militarycore.simulation.SimulationRuntime runtime = FactionCore.INSTANCE.getSimulation();
                Entity launcher = (Entity)(Object)this;
                com.rdp.militarycore.simulation.SimulationData.Asset asset = runtime.activeAsset(launcher);
                if (asset != null) FactionCore.INSTANCE.warfare().nativeContact((net.minecraft.world.WorldServer)world,
                        runtime.data().getSite(asset.siteId), launcher, target, com.rdp.militarycore.warfare.ThreatBoard.Sensor.RADAR);
            }
            return contact;
        }
        com.wartec.wartecmod.port.entity.EntityModernVehicle launcher =
                (com.wartec.wartecmod.port.entity.EntityModernVehicle) (Object) this;
        if (!(world instanceof net.minecraft.world.WorldServer) || launcher.modernProfile().tier != 1
                || FactionCore.INSTANCE == null || FactionCore.INSTANCE.getSimulation() == null) return false;
        com.rdp.militarycore.simulation.SimulationRuntime runtime = FactionCore.INSTANCE.getSimulation();
        com.rdp.militarycore.simulation.SimulationData.Asset asset = runtime.activeAsset(launcher);
        return asset != null && team.equals(asset.owner)
                && com.rdp.militarycore.integration.StationedDefenseCrew.visualAuthorizes(
                        (net.minecraft.world.WorldServer) world, runtime.data().getSite(asset.siteId), target, launcher);
    }
    @Inject(method = "eligible", at = @At("RETURN"), cancellable = true)
    private void rdp$checkSiteEngagement(Entity target, CallbackInfoReturnable<Boolean> result) {
        Entity launcher = (Entity) (Object) this;
        if (launcher.world.isRemote || !result.getReturnValue() || !ParkedVehicleAccess.managed(launcher)) return;
        RegisteredSites sites = FactionCore.INSTANCE == null || FactionCore.INSTANCE.getSimulation() == null
                ? null : RegisteredSites.current();
        if (sites == null || !sites.permitsInterception(launcher, target)) { result.setReturnValue(false); return; }
        com.rdp.militarycore.simulation.SimulationData.Asset asset = FactionCore.INSTANCE.getSimulation().activeAsset(launcher);
        com.rdp.militarycore.integration.WarTechProvider.MobileDefenseReadiness readiness = asset == null ? null
                : com.rdp.militarycore.integration.WarTechProvider.mobileDefenseReadiness(launcher, asset.owner, 0, false);
        if (readiness == null
                || !com.rdp.militarycore.warfare.AirDefenseNode.canFire(launcher.getEntityData().getCompoundTag(
                        com.rdp.militarycore.warfare.AirDefenseNode.TAG), target.getUniqueID(), readiness.loadedRounds)) result.setReturnValue(false);
    }
}
