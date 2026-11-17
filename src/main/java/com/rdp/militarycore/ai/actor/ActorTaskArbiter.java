package com.rdp.militarycore.ai.actor;

import com.rdp.militarycore.ai.config.AiDirectorConfig;
import com.rdp.militarycore.ai.learning.FactionExperienceLedger;
import com.rdp.militarycore.ai.squad.SquadRecord;
import com.rdp.militarycore.simulation.SimulationData;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.pathfinding.Path;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/** Rotates only confirmed actors. An owned path is identified by its native object identity. */
public final class ActorTaskArbiter {
    private final Map<UUID, Candidate> rotation = new LinkedHashMap<>();
    private final Map<Integer, Integer> activePaths = new HashMap<>();

    public void track(EntityLiving entity, BooleanSupplier nativeBusy) {
        UUID id = entity.getUniqueID();
        Candidate prior = rotation.get(id);
        if (prior != null && prior.entity == entity) return;
        if (prior != null) release(prior);
        rotation.put(id, new Candidate(entity, nativeBusy));
    }

    public void remove(Entity entity) {
        Candidate prior = rotation.get(entity.getUniqueID());
        if (prior != null && prior.entity == entity) {
            rotation.remove(entity.getUniqueID());
            release(prior);
        }
    }

    public String status(UUID id) {
        Candidate actor = rotation.get(id);
        return actor == null ? "SUSPENDED_UNLOADED" : actor.reason;
    }

    public void report(UUID recipient, UUID subject, BlockPos position, long expires) {
        Candidate actor = rotation.get(recipient);
        if (actor == null || (subject.equals(actor.reportSubject) && actor.reportUntil > actor.entity.world.getTotalWorldTime())) {
            return;
        }
        actor.reportSubject = subject;
        actor.reportPosition = position.toImmutable();
        actor.reportUntil = expires;
        actor.nextEvaluation = 0;
    }

    public void tick(SimulationData data, AiDirectorConfig config, long tick) {
        int count = Math.min(rotation.size(), config == null ? 8 : config.evaluationsPerTick);
        long budget = (config == null ? 1_500 : config.budgetMicros) * 1_000L;
        long started = System.nanoTime();
        boolean attemptedPath = false;
        for (int i = 0; i < count && System.nanoTime() - started < budget; i++) {
            Iterator<Map.Entry<UUID, Candidate>> entries = rotation.entrySet().iterator();
            Map.Entry<UUID, Candidate> entry = entries.next();
            UUID id = entry.getKey();
            Candidate actor = entry.getValue();
            entries.remove();
            if (!present(actor.entity)) {
                release(actor);
                continue;
            }
            rotation.put(id, actor);
            if (actor.path == null && tick < actor.nextEvaluation) continue;
            attemptedPath |= evaluate(data, config, actor, id, tick, !attemptedPath);
        }
    }

    private boolean evaluate(SimulationData data, AiDirectorConfig config, Candidate actor, UUID id,
                             long tick, boolean canStart) {
        EntityLiving entity = actor.entity;
        PathNavigate nav = entity.getNavigator();
        WorldServer world = (WorldServer) entity.world;
        FactionActorRecord record = data.getActor(id);
        SimulationData.Asset asset = data.getAsset(id);
        boolean report = actor.reportUntil > world.getTotalWorldTime();
        if (config == null || record == null || asset == null || (!report && record.schedule == null)
                || asset.status != SimulationData.AssetState.ACTIVE) {
            pause(actor, "NO_ACTIVE_ROUTINE");
            return false;
        }
        AiDirectorConfig.Shift shift = config.roles.get(asset.role);
        SimulationData.Site site = data.getSite(asset.siteId);
        SquadRecord squad = data.getActorSquad(id);
        if ((!report && shift == null) || site == null || site.bounds.dimension != entity.dimension
                || !site.bounds.contains(entity.getPosition()) || !site.owner.equals(asset.owner)
                || !data.canUseSite(site.id) || (squad != null && squad.order != SquadRecord.Order.ROUTINE)) {
            pause(actor, "ROUTINE_PAUSED_BY_SITE_ROLE_OR_ORDER");
            return false;
        }
        if (entity.getAttackTarget() != null || entity.isRiding() || entity.isInWater()
                || entity.isBurning() || entity.isAIDisabled() || actor.nativeBusy.getAsBoolean()) {
            pause(actor, "NATIVE_ACTIVITY");
            return false;
        }
        long time = world.getWorldTime();
        FactionExperienceLedger experience = data.getSiteExperience(site.id);
        int extension = experience != null && "engineer".equals(asset.role) ? experience.extraDutyTicks(tick) : 0;
        boolean ordinaryDuty = !report && shift.onDuty(time);
        boolean duty = ordinaryDuty || (!report && extension > 0 && shift.onDuty(time, extension));
        BlockPos anchor = report ? actor.reportPosition : duty ? record.schedule.duty : record.schedule.rest;
        if (report && !site.bounds.contains(anchor)) {
            anchor = new BlockPos(Math.max(site.bounds.min.getX(), Math.min(site.bounds.max.getX(), anchor.getX())),
                    entity.getPosition().getY(), Math.max(site.bounds.min.getZ(), Math.min(site.bounds.max.getZ(), anchor.getZ())));
        }
        String phase = report ? "INVESTIGATING_REPORT" : ordinaryDuty ? "DUTY" : duty ? "MAINTENANCE_DUTY" : "REST";
        if (!report && !routineAnchorClear(world, entity, anchor)) {
            pause(actor, "WAITING_FOR_CLEAR_ANCHOR " + phase + " " + anchor);
            actor.nextEvaluation = tick + config.intervalTicks;
            return false;
        }
        boolean atAnchor = anchor.distanceSq(entity.posX - 0.5, entity.posY, entity.posZ - 0.5) <= 2.25;
        if (actor.path != null) {
            if (nav.getPath() == actor.path && !nav.noPath() && !atAnchor && anchor.equals(actor.target)
                    && tick < actor.deadline && pathAreaLoaded(world, entity, anchor)) {
                actor.reason = "TRAVELING " + phase + " " + anchor;
                return false;
            }
            release(actor);
        }
        if (atAnchor) {
            actor.reason = "ARRIVED " + phase + " " + anchor;
            actor.nextEvaluation = tick + config.intervalTicks;
            return false;
        }
        if (!canStart || activePaths.getOrDefault(entity.dimension, 0) >= config.actorsPerDimension) return false;
        actor.nextEvaluation = tick + config.intervalTicks;
        if (!nav.noPath()) {
            actor.reason = "WAITING_FOR_IDLE_NAVIGATION";
            return false;
        }
        if (!pathAreaLoaded(world, entity, anchor)) {
            actor.reason = "WAITING_FOR_LOADED_PATH_AREA";
            return false;
        }
        if (nav.tryMoveToXYZ(anchor.getX() + 0.5, anchor.getY(), anchor.getZ() + 0.5, 1.0)
                && nav.getPath() != null && !nav.noPath()) {
            actor.path = nav.getPath();
            actor.target = anchor;
            actor.deadline = tick + config.pathTimeoutTicks;
            actor.dimension = entity.dimension;
            activePaths.merge(actor.dimension, 1, Integer::sum);
            actor.reason = "TRAVELING " + phase + " " + anchor;
        } else {
            actor.reason = "NATIVE_NAVIGATION_REJECTED";
        }
        return true;
    }

    private void pause(Candidate actor, String reason) {
        release(actor);
        actor.reason = reason;
    }

    private void release(Candidate actor) {
        if (actor.path == null) return;
        PathNavigate nav = actor.entity.getNavigator();
        if (nav.getPath() == actor.path) nav.clearPath();
        activePaths.computeIfPresent(actor.dimension, (dimension, count) -> count == 1 ? null : count - 1);
        actor.path = null;
    }

    private static boolean pathAreaLoaded(WorldServer world, EntityLiving entity, BlockPos anchor) {
        float range = entity.getNavigator().getPathSearchRange();
        if (!Float.isFinite(range) || range <= 0 || range > 128) return false;
        BlockPos center = entity.getPosition();
        if (center.distanceSq(anchor) > range * range) return false;
        int margin = (int) Math.ceil(range) + 16;
        for (int x = (center.getX() - margin) >> 4; x <= (center.getX() + margin) >> 4; x++) {
            for (int z = (center.getZ() - margin) >> 4; z <= (center.getZ() + margin) >> 4; z++) {
                if (world.getChunkProvider().getLoadedChunk(x, z) == null) return false;
            }
        }
        return true;
    }

    private static boolean routineAnchorClear(WorldServer world, EntityLiving entity, BlockPos anchor) {
        AxisAlignedBB target = entity.getEntityBoundingBox().offset(anchor.getX() + 0.5 - entity.posX,
                anchor.getY() - entity.posY, anchor.getZ() + 0.5 - entity.posZ);
        BlockPos min = new BlockPos(target.minX, target.minY, target.minZ);
        BlockPos max = new BlockPos(target.maxX, target.maxY, target.maxZ);
        return world.isAreaLoaded(min, max, false) && world.getCollisionBoxes(entity, target).isEmpty();
    }

    private static boolean present(EntityLiving entity) {
        return entity.isEntityAlive() && entity.isAddedToWorld() && entity.world instanceof WorldServer
                && ((WorldServer) entity.world).getEntityFromUuid(entity.getUniqueID()) == entity;
    }

    private static final class Candidate {
        final EntityLiving entity;
        final BooleanSupplier nativeBusy;
        String reason = "AWAITING_EVALUATION";
        long nextEvaluation;
        long deadline;
        int dimension;
        Path path;
        BlockPos target;
        UUID reportSubject;
        BlockPos reportPosition;
        long reportUntil;

        Candidate(EntityLiving entity, BooleanSupplier nativeBusy) {
            this.entity = entity;
            this.nativeBusy = nativeBusy;
        }
    }
}
