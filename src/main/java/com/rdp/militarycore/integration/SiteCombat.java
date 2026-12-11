package com.rdp.militarycore.integration;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.config.V3Profile;
import com.rdp.militarycore.faction.FactionIds;
import com.rdp.militarycore.faction.FactionRelation;
import com.rdp.militarycore.faction.MissionEligibility.Conflict;
import com.rdp.militarycore.projectile.CoreGuidedProjectile;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.WorldServer;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.common.util.FakePlayer;

import java.util.Objects;

final class SiteCombat {
    private SiteCombat() {}

    static boolean frontlineAlert(FactionCore core, WorldServer world, SimulationData.Site site) {
        return core.getSimulation().checkpointEngaging(world, site.id)
                || playerIncursion(core, world, site)
                || core.getSimulation().registeredSites().hasLocalThreat(world, site);
    }

    static boolean frontlineTarget(FactionCore core, WorldServer world, SimulationData.Site site, Entity target) {
        if (target instanceof EntityPlayer) return permitsPlayerEngagement(core, world, site, target);
        SimulationRuntime runtime = core.getSimulation();
        return runtime.checkpointChallenger(world, site.id, target)
                || target.world == world && site.bounds.contains(target.getPosition())
                && hostile(core, runtime.data(), site.owner, target);
    }

    private static boolean playerIncursion(FactionCore core, WorldServer world, SimulationData.Site site) {
        return world.playerEntities.stream().anyMatch(player -> permitsPlayerEngagement(core, world, site, player));
    }

    static boolean permitsPlayerEngagement(FactionCore core, WorldServer world, SimulationData.Site site, Entity player) {
        SimulationData data = core.getSimulation().data();
        if (!(player instanceof EntityPlayerMP) || player.world != world || player.dimension != site.bounds.dimension
                || Objects.requireNonNull(world.getMinecraftServer()).getPlayerList().getPlayerByUUID(player.getUniqueID()) != player
                || !player.isEntityAlive() || !data.canUseSite(site.id)
                || !hostile(core, data, site.owner, player)) return false;
        return withinOperatingArea(core, data, site, player.getUniqueID(), player.getPosition());
    }

    static boolean permitsPlayerPursuit(FactionCore core, WorldServer world, SimulationData.Site site,
                                        EntityLivingBase observer, Entity target) {
        SimulationRuntime runtime = core.getSimulation();
        return permitsPlayerEngagement(core, world, site, target)
                && withinOperatingArea(core, runtime.data(), site, target.getUniqueID(), observer.getPosition())
                && runtime.war().permitsPlayerPursuit(site, observer, (EntityPlayerMP) target,
                    world.getMinecraftServer().getWorld(0).getTotalWorldTime());
    }

    static boolean withinOperatingArea(FactionCore core, SimulationData data, SimulationData.Site site,
                                       java.util.UUID player, BlockPos position) {
        if (site.bounds.contains(position)) return true;
        V3Profile profile = core.getV3Profile();
        if (profile == null || data.playerConflict(player, site.owner).status != Conflict.WAR) return false;
        SimulationData.Site territorialOwner = data.findSite(site.bounds.dimension, position);
        if (territorialOwner != null && !territorialOwner.owner.equals(site.owner)) return false;
        int radius = profile.sites.warOperatingRadiusBlocks;
        return radius > 0 && position.getX() >= site.bounds.min.getX() - radius
                && position.getX() <= site.bounds.max.getX() + radius
                && position.getZ() >= site.bounds.min.getZ() - radius
                && position.getZ() <= site.bounds.max.getZ() + radius
                && position.getY() >= site.bounds.min.getY() - radius
                && position.getY() <= site.bounds.max.getY() + radius;
    }

    /** Applies live site hostility to the loaded owner of a core projectile. */
    static boolean hostileProjectile(String defender, CoreGuidedProjectile projectile) {
        FactionCore core = FactionCore.INSTANCE;
        Entity source = projectile.getLaunchOwner();
        if (core == null || source == null || defender == null || !defender.matches("rdp:[a-z][a-z0-9_]{0,47}")) return false;
        if (source instanceof EntityPlayer) {
            SimulationRuntime runtime = core.getSimulation();
            return runtime != null && runtime.isLoaded() && runtime.belongsToServer(source.world)
                    && hostile(core, runtime.data(), defender, source);
        }
        String faction = projectile.getOwnerFactionId();
        return faction != null && core.areHostile(defender, faction);
    }

    static boolean hostile(FactionCore core, SimulationData data, String owner, Entity target) {
        if (target instanceof EntityPlayer) {
            EntityPlayer player = (EntityPlayer) target;
            if (player instanceof FakePlayer || player.isSpectator() || player.capabilities.isCreativeMode) {
                return false;
            }
            String affiliation = SiteOperations.faction(core, player);
            FactionRelation relation = affiliation == null ? FactionRelation.NEUTRAL
                    : core.getRelation(owner, affiliation);
            V3Profile profile = core.getV3Profile();
            boolean standingHostile = profile != null && profile.sites.escalationFor(
                    data.getStanding(player.getUniqueID(), owner).reputation).ordinal()
                    >= V3Profile.PlayerEscalation.HOSTILE.ordinal();
            SimulationData.ConflictRecord conflict = data.playerConflict(player.getUniqueID(), owner);
            return conflict.warningEnds == 0
                    && permitsPlayerConflict(FactionIds.RDUC.equals(owner), conflict.status, relation, standingHostile);
        }
        if (isProviderAircraft(target)) {
            String affiliation = SiteOperations.faction(core, target);
            return permitsFactionTarget(affiliation,
                    affiliation != null && core.areHostile(owner, affiliation));
        }
        String affiliation = SiteOperations.faction(core, target);
        if (affiliation != null) {
            return permitsFactionTarget(affiliation, core.areHostile(owner, affiliation));
        }
        return isEnvironmentalThreat(target);
    }

    static boolean permitsFactionTarget(String affiliation, boolean hostile) {
        return affiliation != null && !"rdp:civilian_settlements".equals(affiliation) && hostile;
    }

    private static boolean isProviderAircraft(Entity target) {
        String type = target.getClass().getName();
        return "techguns.entities.npcs.AttackHelicopter".equals(type)
                || "com.wartec.wartecmod.port.entity.EntityCustomUav".equals(type)
                || "com.wartec.wartecmod.port.entity.EntityWarTechAircraft".equals(type);
    }

    static boolean isEnvironmentalThreat(Entity target) {
        if (target == null || (target instanceof EntityTameable && ((EntityTameable) target).isTamed())) return false;
        ResourceLocation id = EntityList.getKey(target);
        return target instanceof IMob || (id != null && "srparasites".equals(id.getNamespace()));
    }

    static boolean permitsPlayerConflict(boolean rduc, Conflict conflict, FactionRelation relation,
                                         boolean standingWar) {
        if (conflict == Conflict.CEASEFIRE_PENDING || conflict == Conflict.TRUCE) return false;
        if (conflict == Conflict.WAR || conflict == Conflict.OPEN_CONFLICT) return rduc || relation != FactionRelation.ALLIED;
        return relation != FactionRelation.ALLIED && (relation == FactionRelation.HOSTILE
                || (conflict != Conflict.LOCAL_RESTRICTIONS && standingWar));
    }
}
