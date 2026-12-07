package com.rdp.militarycore.projectile;

import com.rdp.militarycore.integration.TechgunsAirCombat;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.SoundCategory;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import techguns.entities.npcs.AttackHelicopter;

public final class TechgunsGuidedProjectileLauncher {
    private static final Logger LOGGER = LogManager.getLogger("rdp-military-core");

    private TechgunsGuidedProjectileLauncher() {
    }

    public static boolean launch(AttackHelicopter helicopter, Entity target) {
        if (helicopter == null || target == null) {
            return false;
        }
        World world = helicopter.world;
        if (!(world instanceof WorldServer) || world.isRemote) {
            return false;
        }
        if (target.world != world || !TechgunsAirCombat.isAirborneAircraft(target)) return false;

        String sourceFaction = TechgunsAirCombat.faction(helicopter);
        boolean hostile = TechgunsAirCombat.hostile(sourceFaction, target);
        double distanceSquared = helicopter.getDistanceSq(target);
        if (!ProjectileGuidancePolicy.isLaunchAllowed(true, target.world == world,
                helicopter.isEntityAlive(), target.isEntityAlive(), target instanceof EntityPlayer,
                hostile, distanceSquared)) {
            return false;
        }

        CoreGuidedProjectile projectile = new CoreGuidedProjectile(
                world, helicopter, target, sourceFaction);
        if (!((WorldServer) world).spawnEntity(projectile)) {
            LOGGER.error("Server rejected a core guided projectile from Techguns AttackHelicopter {}.",
                    helicopter.getUniqueID());
            return false;
        }
        world.playSound(null, helicopter.posX, helicopter.posY, helicopter.posZ,
                SoundEvents.ENTITY_ARROW_SHOOT, SoundCategory.HOSTILE, 1.0F,
                0.9F + world.rand.nextFloat() * 0.2F);
        return true;
    }
}
