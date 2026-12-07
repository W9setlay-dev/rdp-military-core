package com.rdp.militarycore.ai;

import com.rdp.militarycore.integration.TechgunsAirCombat;
import com.rdp.militarycore.projectile.TechgunsGuidedProjectileLauncher;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ai.EntityAIBase;
import techguns.entities.npcs.AttackHelicopter;

public final class AIAirToAirAttack extends EntityAIBase {
    private static final double SEARCH_RADIUS = 192.0D;
    private static final int SEARCH_INTERVAL_TICKS = 20;
    private static final int FIRE_INTERVAL_TICKS = 60;

    private final AttackHelicopter aircraft;
    private long nextSearch;
    private long nextLaunch;
    private Entity selectedTarget;
    private int attackAnimationTicks;

    public AIAirToAirAttack(AttackHelicopter aircraft) {
        this.aircraft = aircraft;
    }

    @Override
    public boolean shouldExecute() {
        if (aircraft.world.isRemote || !aircraft.isEntityAlive()) return false;
        long now = aircraft.world.getTotalWorldTime();
        if (now < nextSearch) return false;
        nextSearch = now + SEARCH_INTERVAL_TICKS;
        String owner = TechgunsAirCombat.faction(aircraft);
        if (owner == null) return false;
        double nearestDistance = SEARCH_RADIUS * SEARCH_RADIUS;
        for (Entity candidate : aircraft.world.getEntitiesInAABBexcluding(aircraft,
                aircraft.getEntityBoundingBox().grow(SEARCH_RADIUS), TechgunsAirCombat::isAirborneAircraft)) {
            double distance = aircraft.getDistanceSq(candidate);
            if (withinRange(distance, nearestDistance) && TechgunsAirCombat.hostile(owner, candidate)) {
                selectedTarget = candidate;
                nearestDistance = distance;
            }
        }
        return selectedTarget != null;
    }

    @Override
    public boolean shouldContinueExecuting() {
        return selectedTarget != null && aircraft.isEntityAlive()
                && withinRange(aircraft.getDistanceSq(selectedTarget), SEARCH_RADIUS * SEARCH_RADIUS)
                && TechgunsAirCombat.isAirborneAircraft(selectedTarget)
                && TechgunsAirCombat.hostile(TechgunsAirCombat.faction(aircraft), selectedTarget);
    }

    @Override
    public void updateTask() {
        if (attackAnimationTicks > 0 && --attackAnimationTicks == 0) aircraft.setAttacking(false);
        long now = aircraft.world.getTotalWorldTime();
        if (now < nextLaunch) return;
        nextLaunch = now + FIRE_INTERVAL_TICKS;
        if (TechgunsGuidedProjectileLauncher.launch(aircraft, selectedTarget)) {
            aircraft.setAttacking(true);
            attackAnimationTicks = 8;
        }
    }

    @Override
    public void resetTask() {
        aircraft.setAttacking(false);
        selectedTarget = null;
        attackAnimationTicks = 0;
    }

    static boolean withinRange(double distanceSquared, double rangeSquared) {
        return distanceSquared >= 0.0D && distanceSquared <= rangeSquared;
    }
}
