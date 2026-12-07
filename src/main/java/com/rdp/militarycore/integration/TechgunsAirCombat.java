package com.rdp.militarycore.integration;

import com.norwood.mcheli.aircraft.MCH_EntityAircraft;
import com.norwood.mcheli.helicopter.MCH_EntityHeli;
import com.norwood.mcheli.plane.MCH_EntityPlane;
import com.norwood.mcheli.weapon.MCH_WeaponGuidanceSystem;
import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.faction.FactionIds;
import com.wartec.wartecmod.port.entity.EntityCustomUav;
import com.wartec.wartecmod.port.entity.EntityWarTechAircraft;
import com.wartec.wartecmod.port.entity.EntityWarTechBase;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.Loader;
import techguns.entities.npcs.AttackHelicopter;

public final class TechgunsAirCombat {
    private TechgunsAirCombat() {}

    public static boolean isAirborneAircraft(Entity target) {
        if (target == null || !target.isEntityAlive() || target.onGround) return false;
        if (Loader.isModLoaded("mcheli") && isMcHeliAircraft(target)) {
            return !((MCH_EntityAircraft) target).isDestroyed()
                    && !MCH_WeaponGuidanceSystem.isEntityOnGround(target, 4);
        }
        if (Loader.isModLoaded("wartecmod")) {
            if (target instanceof EntityWarTechAircraft) {
                EntityWarTechAircraft aircraft = (EntityWarTechAircraft) target;
                return aircraft.getHealthPercent() > 0 && aircraft.isFlying();
            }
            if (target instanceof EntityCustomUav) {
                EntityCustomUav uav = (EntityCustomUav) target;
                return uav.getHealthPercent() > 0 && uav.isRemoteAirborne();
            }
        }
        return target instanceof AttackHelicopter;
    }

    private static boolean isMcHeliAircraft(Entity entity) {
        return entity instanceof MCH_EntityHeli || entity instanceof MCH_EntityPlane;
    }

    public static String faction(Entity entity) {
        FactionCore core = FactionCore.INSTANCE;
        if (core == null || entity == null || !(entity.world instanceof WorldServer)) return null;
        if (entity instanceof AttackHelicopter) return TechgunsBridge.helicopterFaction((AttackHelicopter) entity);
        String faction = SiteOperations.faction(core, entity);
        if (faction != null) return faction;
        Entity controller = entity.getControllingPassenger();
        if (controller == null && Loader.isModLoaded("mcheli")) {
            controller = McHeliVehicleProvider.combatController(entity);
        }
        if (controller != null && controller.world == entity.world) {
            faction = SiteOperations.faction(core, controller);
            if (faction != null) return faction;
        }
        if (Loader.isModLoaded("wartecmod") && entity instanceof EntityWarTechBase) {
            String team = ((EntityWarTechBase) entity).getOwnerTeam();
            if (team != null && (FactionIds.CAMPAIGN_RDUC.equals(team) || team.matches("rdp:[a-z][a-z0-9_]{0,47}"))) {
                return FactionIds.campaignOwnerForMilitary(team);
            }
        }
        return null;
    }

    public static boolean hostile(String owner, Entity target) {
        if (owner == null) return false;
        String targetFaction = faction(target);
        return targetFaction != null && FactionCore.INSTANCE.areHostile(owner, targetFaction);
    }
}
