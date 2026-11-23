package com.rdp.militarycore.integration;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.config.V3Profile;
import com.rdp.militarycore.faction.FactionIds;
import com.rdp.militarycore.faction.FactionRelation;
import com.rdp.militarycore.faction.MissionEligibility.Conflict;
import com.rdp.militarycore.simulation.SimulationData;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.common.util.FakePlayer;

final class SiteCombat {
    private SiteCombat() {}

    static boolean hostile(FactionCore core, SimulationData data, String owner, Entity target) {
        if (target instanceof EntityPlayer) {
            EntityPlayer player = (EntityPlayer) target;
            if (player instanceof FakePlayer || player.isSpectator() || player.capabilities.isCreativeMode) {
                return false;
            }
            String affiliation = SiteOperations.faction(core, player);
            FactionRelation relation = affiliation == null ? FactionRelation.NEUTRAL
                    : core.getRelation(owner, affiliation);
            boolean standingWar = core.getV3Profile() != null && core.getV3Profile().sites.escalationFor(
                    data.getStanding(player.getUniqueID(), owner).reputation)
                    == V3Profile.PlayerEscalation.WAR;
            return permitsPlayerConflict(FactionIds.RDUC.equals(owner), data.rducConflict(player.getUniqueID()),
                    relation, standingWar);
        }
        String affiliation = SiteOperations.faction(core, target);
        return affiliation != null && !"rdp:civilian_settlements".equals(affiliation)
                && core.areHostile(owner, affiliation);
    }

    static boolean permitsPlayerConflict(boolean rduc, Conflict conflict, FactionRelation relation,
                                         boolean standingWar) {
        if (rduc) {
            if (conflict == Conflict.WAR || conflict == Conflict.OPEN_CONFLICT) return true;
            return conflict == Conflict.PEACE && relation == FactionRelation.HOSTILE;
        }
        return relation != FactionRelation.ALLIED && (standingWar || relation == FactionRelation.HOSTILE);
    }
}
