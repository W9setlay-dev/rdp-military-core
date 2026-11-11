package com.rdp.militarycore.ai;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.projectile.TechgunsGuidedProjectileLauncher;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.World;
import techguns.entities.npcs.AttackHelicopter;

import java.util.List;

public final class AIAirToAirAttack extends EntityAIBase {
    private static final double SEARCH_RADIUS = 192.0D;
    private static final double SEARCH_RADIUS_SQUARED = SEARCH_RADIUS * SEARCH_RADIUS;
    private static final double MINIMUM_FLIGHT_HEIGHT = 80.0D;
    private static final int FIRE_INTERVAL_TICKS = 60;

    private final EntityLiving aircraft;
    private EntityLivingBase selectedTarget;
    private int searchCooldown;
    private int targetRefreshCooldown;
    private int projectileCooldown;
    private int attackAnimationTicks;

    public AIAirToAirAttack(EntityLiving aircraft) {
        this.aircraft = aircraft;
    }

    @Override
    public boolean shouldExecute() {
        World world = aircraft.world;
        if (world.isRemote) {
            return false;
        }
        if (searchCooldown > 0) {
            searchCooldown--;
            return false;
        }

        searchCooldown = FIRE_INTERVAL_TICKS;
        selectedTarget = findHostileTarget(world);
        return selectedTarget != null;
    }

    @Override
    public boolean shouldContinueExecuting() {
        if (aircraft.world.isRemote || !isValidHostileTarget(selectedTarget)) {
            return false;
        }
        if (targetRefreshCooldown > 0) {
            targetRefreshCooldown--;
            return true;
        }

        targetRefreshCooldown = FIRE_INTERVAL_TICKS;
        EntityLivingBase nearestHostile = findHostileTarget(aircraft.world);
        if (nearestHostile == null) {
            searchCooldown = FIRE_INTERVAL_TICKS;
            return false;
        }

        selectedTarget = nearestHostile;
        aircraft.setAttackTarget(nearestHostile);
        return true;
    }

    @Override
    public void startExecuting() {
        if (isValidHostileTarget(selectedTarget)) {
            aircraft.setAttackTarget(selectedTarget);
            targetRefreshCooldown = FIRE_INTERVAL_TICKS;
            attackAnimationTicks = 0;
        }
    }

    @Override
    public void updateTask() {
        if (aircraft.world.isRemote) {
            return;
        }
        if (attackAnimationTicks > 0 && --attackAnimationTicks == 0) {
            ((AttackHelicopter) aircraft).setAttacking(false);
        }
        if (projectileCooldown > 0) {
            projectileCooldown--;
        }
        if (projectileCooldown > 0 || !isValidHostileTarget(selectedTarget)) {
            return;
        }

        projectileCooldown = FIRE_INTERVAL_TICKS;
        AttackHelicopter helicopter = (AttackHelicopter) aircraft;
        if (TechgunsGuidedProjectileLauncher.launch(helicopter, selectedTarget)) {
            helicopter.setAttacking(true);
            attackAnimationTicks = 8;
        }
    }

    @Override
    public void resetTask() {
        if (aircraft.getAttackTarget() == selectedTarget) {
            aircraft.setAttackTarget(null);
        }
        ((AttackHelicopter) aircraft).setAttacking(false);
        selectedTarget = null;
        attackAnimationTicks = 0;
    }

    private EntityLivingBase findHostileTarget(World world) {
        if (FactionCore.INSTANCE == null) {
            return null;
        }
        ResourceLocation aircraftFaction = FactionCore.INSTANCE.getEntityFaction(aircraft);
        if (aircraftFaction == null) {
            return null;
        }

        AxisAlignedBB searchArea = aircraft.getEntityBoundingBox().grow(SEARCH_RADIUS);
        List<EntityLivingBase> candidates = world.getEntitiesWithinAABB(EntityLivingBase.class, searchArea);
        EntityLivingBase nearest = null;
        double nearestDistance = SEARCH_RADIUS_SQUARED;

        for (EntityLivingBase candidate : candidates) {
            double distance = aircraft.getDistanceSq(candidate);
            if (!passesFlightFilters(candidate instanceof EntityPlayer, candidate.isEntityAlive(),
                    candidate.posY, distance)) {
                continue;
            }
            if (!isHostile(aircraftFaction, candidate)) {
                continue;
            }
            if (distance < nearestDistance) {
                nearest = candidate;
                nearestDistance = distance;
            }
        }
        return nearest;
    }

    private boolean isValidHostileTarget(EntityLivingBase target) {
        return isValidTarget(target) && isHostile(target);
    }

    private boolean isValidTarget(EntityLivingBase target) {
        return target != null && target.world == aircraft.world
                && passesFlightFilters(target instanceof EntityPlayer, target.isEntityAlive(),
                target.posY, aircraft.getDistanceSq(target));
    }

    private boolean isHostile(EntityLivingBase target) {
        if (FactionCore.INSTANCE == null) {
            return false;
        }
        ResourceLocation aircraftFaction = FactionCore.INSTANCE.getEntityFaction(aircraft);
        return aircraftFaction != null && isHostile(aircraftFaction, target);
    }

    private boolean isHostile(ResourceLocation aircraftFaction, EntityLivingBase target) {
        ResourceLocation targetFaction = FactionCore.INSTANCE.getEntityFaction(target);
        return aircraftFaction != null && targetFaction != null
                && FactionCore.INSTANCE.isHostile(aircraftFaction, targetFaction);
    }

    static boolean passesFlightFilters(boolean isPlayer, boolean isAlive, double targetY,
                                       double distanceSquared) {
        return !isPlayer && isAlive && targetY > MINIMUM_FLIGHT_HEIGHT
                && distanceSquared <= SEARCH_RADIUS_SQUARED;
    }
}
