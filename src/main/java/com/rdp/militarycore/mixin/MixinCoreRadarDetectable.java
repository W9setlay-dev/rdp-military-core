package com.rdp.militarycore.mixin;

import com.hbm.api.entity.IRadarDetectableNT;
import com.rdp.militarycore.projectile.CoreGuidedProjectile;
import org.spongepowered.asm.mixin.Mixin;

/** Optional native detectability; HBM retains its range, altitude and scan selection. */
@Mixin(CoreGuidedProjectile.class)
public abstract class MixinCoreRadarDetectable implements IRadarDetectableNT {
    @Override public String getTranslationKey() { return "entity.rdp-military-core.core_guided_projectile.name"; }
    @Override public int getBlipLevel() { return TIER0; }
    @Override public boolean canBeSeenBy(Object radar) { return !((CoreGuidedProjectile)(Object)this).isDead; }
    @Override public boolean paramsApplicable(RadarScanParams parameters) { return parameters.scanMissiles; }
    @Override public boolean suppliesRedstone(RadarScanParams parameters) { return parameters.scanMissiles; }
}
