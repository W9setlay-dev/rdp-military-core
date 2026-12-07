package com.rdp.militarycore.integration;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.player.FactionPlayerCapability;
import com.rdp.militarycore.simulation.SimulationData;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingSetAttackTargetEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import techguns.capabilities.TGSpawnerNPCData;
import techguns.entities.npcs.AttackHelicopter;

/** Resolves site affiliation and filters managed helicopter attacks. */
public final class TechgunsBridge {
    private final FactionCore core;

    public TechgunsBridge(FactionCore core) {
        this.core = core;
    }

    public static String helicopterFaction(AttackHelicopter helicopter) {
        FactionCore core = FactionCore.INSTANCE;
        if (core == null || !(helicopter.world instanceof WorldServer)) return null;
        WorldServer world = (WorldServer) helicopter.world;
        if (!world.getMinecraftServer().isCallingFromMinecraftThread()) return null;
        ResourceLocation claim = core.getEntityFaction(helicopter);
        if (claim != null) return claim.toString();
        TGSpawnerNPCData spawner = TGSpawnerNPCData.get(helicopter);
        SimulationData.Site site = spawner == null ? null : TechgunsSiteSpawns.at(world, spawner.getSpawnerPos());
        return site == null ? null : site.owner;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void targetChanged(LivingSetAttackTargetEvent event) {
        EntityLivingBase source = event.getEntityLiving();
        EntityLivingBase target = event.getTarget();
        if (source instanceof AttackHelicopter && target != null
                && target == ((EntityLiving) source).getAttackTarget() && deny(source, target)) {
            ((EntityLiving) source).setAttackTarget(null);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void attack(LivingAttackEvent event) {
        Entity source = event.getSource().getTrueSource();
        if (deny(source, event.getEntityLiving())) {
            event.setCanceled(true);
        }
    }

    private boolean deny(Entity source, EntityLivingBase target) {
        if (!(source instanceof AttackHelicopter) || !(source.world instanceof WorldServer)
                || source.world != target.world) {
            return false;
        }
        WorldServer world = (WorldServer) source.world;
        if (!world.getMinecraftServer().isCallingFromMinecraftThread()) {
            return true;
        }
        String owner = helicopterFaction((AttackHelicopter) source);
        if (owner == null) {
            return false;
        }
        String targetFaction;
        if (target instanceof EntityPlayer) {
            targetFaction = FactionPlayerCapability.get((EntityPlayer) target).getFactionId();
        } else {
            targetFaction = TechgunsAirCombat.faction(target);
        }
        return targetFaction == null || !core.areHostile(owner, targetFaction);
    }
}
