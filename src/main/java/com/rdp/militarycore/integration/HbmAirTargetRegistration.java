package com.rdp.militarycore.integration;

import com.hbm.tileentity.turret.TileEntityTurretBaseNT;
import com.hbm.util.CompatExternal;
import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntity;
import java.util.function.BiFunction;

/** Loaded only in Forge after the pinned providers and optional API stripping are ready. */
final class HbmAirTargetRegistration {
    private static boolean registered;
    private HbmAirTargetRegistration() {}

    static void register() {
        if (registered || !HbmMissileDefense.verified() || !WarTechProvider.verified()
                || !McHeliVehicleProvider.isFpvVerified()) return;
        register(com.norwood.mcheli.aircraft.MCH_EntityAircraft.class);
        register(com.wartec.wartecmod.port.entity.EntityCustomUav.class);
        registered = true;
    }

    private static void register(Class<? extends Entity> type) {
        final BiFunction<Entity, Object, Integer> prior = CompatExternal.turretTargetCondition.get(type);
        CompatExternal.registerTurretTargetingCondition(type, (target, source) -> {
            Integer nativeDecision = prior == null ? 0 : prior.apply(target, source);
            if (!(source instanceof TileEntityTurretBaseNT)) return nativeDecision;
            TileEntityTurretBaseNT turret = (TileEntityTurretBaseNT) source;
            if (!((TileEntity) turret).getTileData().hasUniqueId("RdpHbmTurretSite")) return nativeDecision;
            return nativeDecision != null && nativeDecision == -1 || !turret.targetMachines
                    || !HbmStructureTurrets.permitsTarget(turret, target) ? -1 : 1;
        });
    }
}
