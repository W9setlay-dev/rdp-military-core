package com.rdp.militarycore.ai;

import com.norwood.mcheli.weapon.MCH_EntityAAMissile;
import com.rdp.militarycore.projectile.TechgunsCountermeasureProjectile;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import techguns.entities.npcs.AttackHelicopter;

import java.util.List;

public final class AICountermeasureRelease extends EntityAIBase {
    private static final double THREAT_RADIUS = 64.0D;
    private static final double THREAT_RADIUS_SQUARED = THREAT_RADIUS * THREAT_RADIUS;
    private static final int RELEASE_COOLDOWN_TICKS = 100;

    private final AttackHelicopter aircraft;
    private MCH_EntityAAMissile incomingMissile;
    private int cooldownTicks;

    public AICountermeasureRelease(AttackHelicopter aircraft) {
        this.aircraft = aircraft;
        setMutexBits(0);
    }

    @Override
    public boolean shouldExecute() {
        if (aircraft.world.isRemote || !aircraft.isEntityAlive()) {
            return false;
        }
        if (cooldownTicks > 0) {
            cooldownTicks--;
            return false;
        }

        incomingMissile = findIncomingMissile();
        return incomingMissile != null;
    }

    @Override
    public void startExecuting() {
        if (!isValidThreat(incomingMissile)) {
            incomingMissile = null;
            return;
        }

        Vec3d look = aircraft.getLookVec();
        Vec3d launchMotion = new Vec3d(
                aircraft.motionX * 0.5D - look.x * 0.2D,
                Math.max(0.25D, aircraft.motionY * 0.5D),
                aircraft.motionZ * 0.5D - look.z * 0.2D);
        TechgunsCountermeasureProjectile.spawnFromHelicopter(aircraft, launchMotion);
        cooldownTicks = RELEASE_COOLDOWN_TICKS;
        incomingMissile = null;
    }

    private MCH_EntityAAMissile findIncomingMissile() {
        AxisAlignedBB searchArea = aircraft.getEntityBoundingBox().grow(THREAT_RADIUS);
        List<MCH_EntityAAMissile> missiles = aircraft.world.getEntitiesWithinAABB(
                MCH_EntityAAMissile.class, searchArea);
        MCH_EntityAAMissile nearest = null;
        double nearestDistance = THREAT_RADIUS_SQUARED;

        for (MCH_EntityAAMissile missile : missiles) {
            double distance = aircraft.getDistanceSq(missile);
            if (!isValidThreat(missile) || distance > nearestDistance) {
                continue;
            }
            nearest = missile;
            nearestDistance = distance;
        }
        return nearest;
    }

    private boolean isValidThreat(MCH_EntityAAMissile missile) {
        return missile != null && CountermeasureThreatPolicy.isValid(
                missile.world == aircraft.world,
                missile.isEntityAlive(),
                missile.targetEntity == aircraft,
                aircraft.getDistanceSq(missile),
                THREAT_RADIUS_SQUARED);
    }
}
