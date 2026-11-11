package com.rdp.militarycore.projectile;

import com.rdp.militarycore.FactionCore;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.ResourceLocation;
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

    public static boolean launch(AttackHelicopter helicopter, EntityLivingBase target) {
        if (helicopter == null || target == null) {
            return false;
        }
        World world = helicopter.world;
        if (!(world instanceof WorldServer) || world.isRemote) {
            return false;
        }
        if (target.world != world || !(target instanceof EntityLivingBase)) {
            return false;
        }

        FactionCore core = FactionCore.INSTANCE;
        if (core == null) {
            return false;
        }
        ResourceLocation sourceFaction = core.getEntityFaction(helicopter);
        ResourceLocation targetFaction = core.getEntityFaction(target);
        boolean hostile = sourceFaction != null && targetFaction != null
                && core.isHostile(sourceFaction, targetFaction);
        double distanceSquared = helicopter.getDistanceSq(target);
        if (!ProjectileGuidancePolicy.isLaunchAllowed(true, target.world == world,
                helicopter.isEntityAlive(), target.isEntityAlive(), target instanceof EntityPlayer,
                hostile, distanceSquared)) {
            return false;
        }

        CoreGuidedProjectile projectile = new CoreGuidedProjectile(
                world, helicopter, target, sourceFaction.toString());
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
