package com.rdp.militarycore.integration;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.config.V3Profile;
import com.rdp.militarycore.faction.FactionIds;
import com.rdp.militarycore.faction.FactionRelation;
import com.rdp.militarycore.faction.MissionEligibility.Conflict;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;

final class SiteCombat {
    private SiteCombat() {}

    static boolean frontlineAlert(FactionCore core, WorldServer world, SimulationData.Site site) {
        return core.getSimulation().checkpointEngaging(world, site.id)
                || playerIncursion(core, world, site);
    }

    static boolean frontlineTarget(FactionCore core, WorldServer world, SimulationData.Site site, Entity target) {
        if (target instanceof EntityPlayer) return true; // The caller has already verified player hostility.
        SimulationRuntime runtime = core.getSimulation();
        return runtime.checkpointChallenger(world, site.id, target) || playerIncursion(core, world, site);
    }

    private static boolean playerIncursion(FactionCore core, WorldServer world, SimulationData.Site site) {
        return world.playerEntities.stream().anyMatch(player -> player.isEntityAlive()
                && site.bounds.contains(player.getPosition()) && hostile(core, core.getSimulation().data(), site.owner, player));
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
            return permitsPlayerConflict(FactionIds.RDUC.equals(owner),
                    data.playerConflict(player.getUniqueID(), owner).status, relation, standingHostile);
        }
        String affiliation = SiteOperations.faction(core, target);
        return affiliation != null && !"rdp:civilian_settlements".equals(affiliation)
                && core.areHostile(owner, affiliation);
    }

    static boolean permitsPlayerConflict(boolean rduc, Conflict conflict, FactionRelation relation,
                                         boolean standingWar) {
        if (conflict == Conflict.CEASEFIRE_PENDING || conflict == Conflict.TRUCE) return false;
        if (conflict == Conflict.WAR || conflict == Conflict.OPEN_CONFLICT) return rduc || relation != FactionRelation.ALLIED;
        return relation != FactionRelation.ALLIED && (relation == FactionRelation.HOSTILE
                || (conflict != Conflict.LOCAL_RESTRICTIONS && standingWar));
    }
}
