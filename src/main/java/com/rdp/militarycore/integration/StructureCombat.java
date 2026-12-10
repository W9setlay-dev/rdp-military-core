package com.rdp.militarycore.integration;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.claims.ClaimRegistry;
import com.rdp.militarycore.config.StructureCombatConfig;
import com.rdp.militarycore.config.StructureCombatConfig.Area;
import com.rdp.militarycore.config.StructureCombatConfig.Policy;
import com.rdp.militarycore.config.V3Profile;
import com.rdp.militarycore.faction.MissionEligibility.Conflict;
import com.rdp.militarycore.simulation.EventExecution;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.Loader;

import java.lang.reflect.Method;
import java.util.Objects;
import java.util.UUID;

/** Resolves block authority for a managed native operation at the position being changed. */
public final class StructureCombat {
    private static final ThreadLocal<Entity> EFFECT = new ThreadLocal<>();

    private StructureCombat() {}

    public static boolean isLinkedImpact(Entity source) {
        return !source.world.isRemote && source.getEntityData().hasUniqueId(EventExecution.NATIVE_TAG);
    }

    public static void duringEffect(Entity source, Runnable action) {
        Entity previous = EFFECT.get();
        EFFECT.set(source);
        try {
            action.run();
        } finally {
            if (previous == null) EFFECT.remove();
            else EFFECT.set(previous);
        }
    }

    public static boolean permitsWrite(World world, BlockPos position) {
        Entity source = EFFECT.get();
        if (source == null || world.isRemote) return true;
        FactionCore core = FactionCore.INSTANCE;
        if (source.world != world || !(world instanceof WorldServer) || core == null
                || core.getEventScheduler() == null) return false;
        UUID operation = core.getEventScheduler().nativeImpactOperation(source);
        return operation != null && decision(core, (WorldServer) world, position, operation).allowed;
    }

    public static void filterImpactBlocks(World world, java.util.Collection<BlockPos> blocks) {
        if (EFFECT.get() != null) blocks.removeIf(position -> !permitsWrite(world, position));
    }

    public static Decision decision(FactionCore core, WorldServer world, BlockPos position, UUID operation) {
        SimulationRuntime runtime = core.getSimulation();
        if (runtime == null || !runtime.belongsToServer(world)) return deny("simulation unavailable");
        SimulationData data = runtime.data();
        EventExecution event = data.getEventExecution(operation);
        int dimension = world.provider.getDimension();
        if (event == null || event.dimension != dimension
                || (event.phase != EventExecution.Phase.DISPATCHING && event.phase != EventExecution.Phase.OBSERVING)
                || Objects.requireNonNull(world.getMinecraftServer()).getWorld(0).getTotalWorldTime() >= event.deadline) {
            return deny("no active operation in this dimension");
        }
        SimulationData.Site supply = data.getSite(event.supplySite);
        if (supply == null || !event.faction.equals(supply.owner) || !data.canUseSite(supply.id)) {
            return deny("operation has no current supply site authority");
        }
        V3Profile profile = core.getV3Profile();
        StructureCombatConfig config = profile == null ? StructureCombatConfig.DEFAULTS : profile.structureCombat;
        StructureCombatConfig.Assignment assignment = config.assignments.get(event.faction + "/" + event.template);
        if (assignment == null) return deny("operation defaults to capture-only");
        Area area = config.areas.get(assignment.area);
        if (!world.getWorldBorder().contains(position) || !world.isBlockLoaded(position, false)
                || insideSpawn(world, position)) {
            return deny("outside loaded terrain or protected by spawn");
        }
        if (ClaimRegistry.get(world).getBlockOwner(dimension, position) != null || protectedByRewriter(world, position)) {
            return deny("protected claim");
        }
        SimulationData.Site site = data.findSite(dimension, position);
        Policy objective = site == null ? null : config.objectives.getOrDefault(site.id, Policy.CAPTURE_ONLY);
        if (site == null && runtime.territoryOwner(world, position) != null) return deny("protected territorial claim");
        String defender = site == null ? area.defender : site.owner;
        boolean factionConflict = defender != null && core.areHostile(event.faction, defender)
                && !runtime.war().blocksLocalEngagement(event.faction, defender);
        boolean playerConflict = area.player != null && area.player.equals(event.player)
                && permitsPlayerClaim(data.playerConflict(area.player, event.faction), event.conflictRevision);
        return resolve(config, area, dimension, position, site == null ? null : site.id, objective,
                defender, factionConflict, playerConflict);
    }

    static Decision resolve(StructureCombatConfig config, Area area, int dimension, BlockPos position,
                            UUID site, Policy objective, String defender, boolean hostile, boolean playerWar) {
        if (!area.contains(dimension, position)) return deny("outside the assigned damage area");
        if (objective == Policy.CAPTURE_ONLY) return deny("capture-only objective");
        if (site != null && (area.player != null || !hostile)) return deny("current objective owner is protected");
        if (area.player != null ? !playerWar : !hostile) return deny("current conflict does not authorize damage");
        if (area.policy == Policy.BOUNDED && area.site != null && !area.site.equals(site)) {
            return deny("outside the assigned objective");
        }
        if (area.policy == Policy.WAR_ZONE && site != null && !java.util.Objects.equals(defender, area.defender)) {
            return deny("current objective owner is outside this war declaration");
        }
        if (area.policy == Policy.WAR_ZONE) {
            if (objective == Policy.BOUNDED) return deny("objective requires its bounded operation");
            for (Area other : config.areas.values()) {
                if (other.policy == Policy.BOUNDED && other.contains(dimension, position)) {
                    return deny("overlapping bounded area requires its bounded operation");
                }
            }
        }
        for (Area other : config.areas.values()) {
            if (other != area && other.player != null && other.contains(dimension, position)
                    && !other.player.equals(area.player)) return deny("overlapping protected player claim");
        }
        return new Decision(area.policy, true, defender == null ? "authorized player claim " + area.player
                : "authorized against " + defender);
    }

    static boolean permitsPlayerClaim(SimulationData.ConflictRecord conflict, long revision) {
        return conflict.status == Conflict.WAR && conflict.warningEnds == 0 && conflict.revision == revision;
    }

    private static boolean insideSpawn(WorldServer world, BlockPos position) {
        int radius = world.getMinecraftServer().getSpawnProtectionSize();
        BlockPos spawn = world.getSpawnPoint();
        return world.provider.getDimension() == 0 && radius > 0
                && Math.abs(position.getX() - spawn.getX()) <= radius
                && Math.abs(position.getZ() - spawn.getZ()) <= radius;
    }

    private static boolean protectedByRewriter(WorldServer world, BlockPos position) {
        if (!Loader.isModLoaded("rdpchunkrewriter")) return false;
        Method method = RewriterProtection.METHOD;
        if (method == null) return true;
        try {
            return (Boolean) method.invoke(null, world, position);
        } catch (ReflectiveOperationException | LinkageError failure) {
            return true;
        }
    }

    private static final class RewriterProtection {
        private static final Method METHOD = lookup();

        private static Method lookup() {
            try {
                return Class.forName("com.rdp.chunkrewriter.api.ProtectionAPI")
                        .getMethod("isProtected", World.class, BlockPos.class);
            } catch (ReflectiveOperationException | LinkageError failure) {
                return null;
            }
        }
    }

    private static Decision deny(String reason) {
        return new Decision(Policy.CAPTURE_ONLY, false, reason);
    }

    public static final class Decision {
        public final Policy policy;
        public final boolean allowed;
        public final String reason;

        private Decision(Policy policy, boolean allowed, String reason) {
            this.policy = policy;
            this.allowed = allowed;
            this.reason = reason;
        }
    }
}
