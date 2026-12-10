package com.rdp.militarycore.integration;

import net.minecraft.entity.Entity;
import net.minecraft.world.WorldServer;

import java.util.UUID;
import java.util.function.Predicate;

/** Resolves a managed interception's saved target and applies the provider's current faction policy. */
public final class InterceptionAuthority {
    public enum Decision { INTERCEPT, TARGET_UNAVAILABLE, AUTHORITY_DENIED }

    public static final class Resolution {
        public final Decision decision;
        public final Entity target;

        private Resolution(Decision decision, Entity target) {
            this.decision = decision;
            this.target = target;
        }
    }

    private static final Resolution NO_TARGET = new Resolution(Decision.TARGET_UNAVAILABLE, null);
    private static final Resolution DENIED = new Resolution(Decision.AUTHORITY_DENIED, null);

    private InterceptionAuthority() {}

    /** The policy is evaluated only for the requested live entity in the same server world. */
    public static Resolution resolve(WorldServer world, UUID targetId, Entity tracked, Predicate<Entity> policy) {
        if (world == null || targetId == null) return NO_TARGET;
        Entity target = matches(world, targetId, tracked) ? tracked : world.getEntityFromUuid(targetId);
        if (!matches(world, targetId, target)) return NO_TARGET;
        return policy.test(target) ? new Resolution(Decision.INTERCEPT, target) : DENIED;
    }

    public static boolean protects(com.rdp.militarycore.simulation.SimulationRuntime runtime, WorldServer world,
            com.rdp.militarycore.simulation.SimulationData.Site site, net.minecraft.util.math.BlockPos position) {
        if (runtime == null || world == null || site == null || position == null
                || site.bounds.dimension != world.provider.getDimension()
                || !runtime.permitsDefenseTerritory(world, position, site.owner)) return false;
        return SiteOperations.covers(site, position.getX() + .5, position.getZ() + .5, 0)
                || site.owner.equals(runtime.territoryOwner(world, position));
    }

    /** Remote observations require both enrolled, live endpoints and a current registry link. */
    public static boolean linked(WorldServer world, String owner, Entity sensor, Entity shooter) {
        if (sensor == null || shooter == null || sensor.world != world || shooter.world != world
                || sensor.isDead || shooter.isDead || !sensor.isAddedToWorld() || !shooter.isAddedToWorld()) return false;
        com.rdp.militarycore.network.FactionNetworkRegistry registry =
                com.rdp.militarycore.network.FactionNetworkRegistry.get(world);
        for (com.rdp.militarycore.network.FactionNetworkRegistry.NetworkSnapshot network : registry.getNetworks()) {
            if (!owner.equals(network.getFactionId()) || network.getDimension() != world.provider.getDimension()) continue;
            String from = null;
            String to = null;
            for (com.rdp.militarycore.network.FactionNetworkRegistry.NodeSnapshot node : network.getNodes()) {
                if (sensor.getUniqueID().equals(node.getEntityId())) from = node.getId();
                if (shooter.getUniqueID().equals(node.getEntityId())) to = node.getId();
            }
            if (from != null && to != null && registry.areNodesLinked(network.getId(), from, to)) return true;
        }
        return false;
    }
    private static boolean matches(WorldServer world, UUID targetId, Entity candidate) {
        return candidate != null && candidate.world == world && candidate.isAddedToWorld() && !candidate.isDead
                && targetId.equals(candidate.getUniqueID());
    }
}
