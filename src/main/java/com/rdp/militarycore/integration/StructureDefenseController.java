package com.rdp.militarycore.integration;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.network.FactionComms;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;

import java.util.UUID;

/** Issues an order after the registered site's existing threat and authority checks. */
public final class StructureDefenseController {
    private StructureDefenseController() {}

    /** Returns whether the defender accepted the target through its native targeting API. */
    static boolean engage(EntityLiving defender, EntityLivingBase target, SimulationData.Asset asset) {
        FactionCore core = FactionCore.INSTANCE;
        UUID contact = UUID.randomUUID();
        if (core != null) publish(core, FactionComms.Type.CONTACT_REPORT, contact, defender, target, asset);
        defender.setAttackTarget(target);
        if (defender.getAttackTarget() != target) return false;
        if (core != null && core.warfare() != null && defender.world instanceof net.minecraft.world.WorldServer) {
            core.warfare().nativeContact((net.minecraft.world.WorldServer) defender.world,
                    core.getSimulation().data().getSite(asset.siteId), defender, target,
                    com.rdp.militarycore.warfare.ThreatBoard.Sensor.VISUAL);
        }
        if (core != null) {
            publish(core, FactionComms.Type.ENGAGEMENT_ORDER, contact, defender, target, asset);
            SimulationRuntime runtime = core.getSimulation();
            if (runtime != null) runtime.war().observeDefenceEngagement(contact, asset, target);
        }
        return true;
    }

    private static void publish(FactionCore core, FactionComms.Type type, UUID contact, EntityLiving defender,
                                EntityLivingBase target, SimulationData.Asset asset) {
        FactionComms.publish(core.getEventBus(), type, contact, defender.dimension, asset.owner, asset.siteId,
                defender.getUniqueID(), target.getUniqueID());
    }
}
