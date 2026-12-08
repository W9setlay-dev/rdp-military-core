package com.rdp.militarycore.network;

import com.rdp.militarycore.integration.HbmMissileDefense;
import com.rdp.militarycore.integration.WarTechProvider;
import com.rdp.militarycore.simulation.SimulationData;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

/** Read-only readiness from persisted faction nodes and their loaded native actors. */
public final class FactionAirDefenseNetwork {
    public enum State { READY, HOLDING, DESTROYED, UNAVAILABLE }

    public static final class Node {
        public final UUID network;
        public final UUID entity;
        public final String faction;
        public final FactionNetworkRole role;
        public final State state;
        public final BlockPos position;
        public final int configuredCoverage;
        public final int activeCoverage;
        public final Integer loadedRounds;
        public final boolean uncertain;

        private Node(UUID network, FactionNetworkRegistry.NodeSnapshot node, String faction, Entity actor,
                     WarTechProvider.MobileDefenseReadiness nativeState) {
            this.network = network;
            this.entity = node.getEntityId();
            this.faction = faction;
            this.role = node.getRole();
            this.position = actor == null ? null : actor.getPosition();
            this.configuredCoverage = node.getCoverageBlocks();
            this.activeCoverage = nativeState == null ? 0 : nativeState.coverage;
            this.loadedRounds = nativeState == null ? null : nativeState.loadedRounds;
            this.uncertain = actor == null || activeCoverage <= 0 && (role == FactionNetworkRole.S400_RADAR
                    || !actor.getClass().getName().endsWith(".EntityModernVehicle"));
            this.state = actor == null ? State.UNAVAILABLE : !actor.isEntityAlive() ? State.DESTROYED
                    : activeCoverage > 0 ? State.READY : State.HOLDING;
        }

        public boolean isRadar() {
            return role == FactionNetworkRole.RADAR_TRUCK || role == FactionNetworkRole.S400_RADAR;
        }
    }

    private FactionAirDefenseNetwork() {}

    /** Resolves static ABM readiness from the same loaded site and pad data used by interception. */
    public static List<HbmMissileDefense.PadReadiness> readStaticPads(WorldServer world, SimulationData.Site site) {
        return HbmMissileDefense.readPads(world, site);
    }

    /** Resolves native telemetry from the loaded entity table without requesting chunks. */
    public static List<Node> read(WorldServer world, FactionNetworkRegistry registry, Predicate<String> includeFaction) {
        List<Node> rows = new ArrayList<>();
        for (FactionNetworkRegistry.NetworkSnapshot network : registry.getNetworks()) {
            String faction = network.getFactionId();
            if (!includeFaction.test(faction)) continue;
            for (FactionNetworkRegistry.NodeSnapshot node : network.getNodes()) {
                FactionNetworkRole role = node.getRole();
                if (role == FactionNetworkRole.COMMAND_TRUCK) continue;
                Entity actor = world.getEntityFromUuid(node.getEntityId());
                WarTechProvider.MobileDefenseReadiness readiness = actor == null ? null
                        : WarTechProvider.mobileDefenseReadiness(actor, faction, node.getCoverageBlocks(),
                                role == FactionNetworkRole.RADAR_TRUCK || role == FactionNetworkRole.S400_RADAR);
                rows.add(new Node(network.getId(), node, faction, actor, readiness));
            }
        }
        return Collections.unmodifiableList(rows);
    }
}
