package com.rdp.militarycore.ai.actor;

import com.rdp.militarycore.ai.config.AiDirectorConfig;
import com.rdp.militarycore.ai.learning.FactionExperienceLedger;
import com.rdp.militarycore.ai.squad.SquadRecord;
import com.rdp.militarycore.simulation.SimulationData;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.pathfinding.Path;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/** Rotates only confirmed actors. An owned path is identified by its native object identity. */
public final class ActorTaskArbiter {
    private static final BlockPos[] CHECKPOINT_OFFSETS = {
            BlockPos.ORIGIN, new BlockPos(1, 0, 0), new BlockPos(0, 0, 1),
            new BlockPos(-1, 0, 0), new BlockPos(0, 0, -1)
    };

    private final Map<UUID, Candidate> rotation = new LinkedHashMap<>();
    private final Map<Integer, Integer> activePaths = new HashMap<>();

    private final Set<UUID> assignedActors = new HashSet<>();

    public void assignments(Map<UUID, BlockPos> assignments) {
        assignedActors.removeIf(id -> {
            if (assignments.containsKey(id)) return false;
            setAssignment(rotation.get(id), false, null);
            return true;
        });
        assignments.forEach((id, destination) -> {
            setAssignment(rotation.get(id), true, destination);
            assignedActors.add(id);
        });
    }

    private void setAssignment(Candidate actor, boolean leased, BlockPos destination) {
        if (actor == null || (actor.leased == leased && Objects.equals(actor.destination, destination))) return;
        release(actor);
        actor.nextEvaluation = 0;
        if (!leased) restoreIdleTasks(actor);
        actor.leased = leased;
        actor.destination = destination;
        actor.checkpointOffset = 0;
    }

    private static void suspendIdleTasks(Candidate actor) {
        List<EntityAITasks.EntityAITaskEntry> conflicts = null;
        for (EntityAITasks.EntityAITaskEntry task : actor.entity.tasks.taskEntries) {
            Class<?> type = task.action.getClass();
            if (type != EntityAIWander.class && !type.getName().equals("noppes.npcs.ai.EntityAIWander")
                    && !type.getName().equals("noppes.npcs.ai.movement.EntityAIReturn")) continue;
            if (conflicts == null) conflicts = new ArrayList<>();
            conflicts.add(task);
        }
        if (conflicts == null) return;
        for (EntityAITasks.EntityAITaskEntry task : conflicts) {
            actor.suspendedIdle.removeIf(prior -> prior.action.getClass() == task.action.getClass());
            actor.suspendedIdle.add(task);
            actor.entity.tasks.removeTask(task.action);
        }
    }

    private static void restoreIdleTasks(Candidate actor) {
        for (EntityAITasks.EntityAITaskEntry task : actor.suspendedIdle) {
            boolean providerRestored = actor.entity.tasks.taskEntries.stream()
                    .anyMatch(current -> current.action.getClass() == task.action.getClass());
            if (!providerRestored) actor.entity.tasks.addTask(task.priority, task.action);
        }
        actor.suspendedIdle.clear();
    }

    public void track(EntityLiving entity, BooleanSupplier nativeBusy) {
        UUID id = entity.getUniqueID();
        Candidate prior = rotation.get(id);
        if (prior != null && prior.entity == entity) return;
        if (prior != null) {
            release(prior);
            restoreIdleTasks(prior);
        }
        rotation.put(id, new Candidate(entity, nativeBusy));
    }

    public void remove(Entity entity) {
        Candidate prior = rotation.get(entity.getUniqueID());
        if (prior != null && prior.entity == entity) {
            rotation.remove(entity.getUniqueID());
            release(prior);
            restoreIdleTasks(prior);
        }
    }

    public void navigationChanged(Entity entity) {
        Candidate actor = rotation.get(entity.getUniqueID());
        if (actor == null || actor.entity != entity) return;
        release(actor);
        actor.nextEvaluation = 0;
        actor.reason = "NATIVE_NAVIGATION_CHANGED";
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
                restoreIdleTasks(actor);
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
        WorldServer world = (WorldServer) entity.world;
        FactionActorRecord record = data.getActor(id);
        SimulationData.Asset asset = data.getAsset(id);
        boolean report = !actor.leased && actor.reportUntil > world.getTotalWorldTime();
        if (data.aviationCrewAssigned(id)) {
            pause(actor, "AVIATION_CREW_ASSIGNED");
            return false;
        }
        if (config == null || record == null || asset == null || (!actor.leased && !report && record.schedule == null)
                || asset.status != SimulationData.AssetState.ACTIVE) {
            pause(actor, "NO_ACTIVE_ROUTINE");
            return false;
        }
        AiDirectorConfig.Shift shift = config.roles.get(asset.role);
        SimulationData.Site site = data.getSite(asset.siteId);
        SquadRecord squad = data.getActorSquad(id);
        if (!actor.leased && ((!report && shift == null) || site == null || site.bounds.dimension != entity.dimension
                || !site.bounds.contains(entity.getPosition()) || !site.owner.equals(asset.owner)
                || !data.canUseSite(site.id) || (squad != null && squad.order != SquadRecord.Order.ROUTINE))) {
            pause(actor, "ROUTINE_PAUSED_BY_SITE_ROLE_OR_ORDER");
            return false;
        }
        Entity attackTarget = entity.getAttackTarget();
        if (attackTarget != null || entity.isRiding() || entity.isInWater()
                || entity.isBurning() || entity.isAIDisabled() || actor.nativeBusy.getAsBoolean()) {
            pause(actor, attackTarget == null ? "NATIVE_ACTIVITY" : "NATIVE_ATTACK_TARGET " + attackTarget.getUniqueID());
            restoreIdleTasks(actor);
            return false;
        }
        if (actor.leased) {
            suspendIdleTasks(actor);
            if (actor.destination == null) {
                pause(actor, "CHECKPOINT_HOLD");
                return false;
            }
            return moveCheckpoint(config, actor, tick, canStart);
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
        return move(config, actor, tick, canStart, anchor, phase, !report, 2.25);
    }

    private boolean moveCheckpoint(AiDirectorConfig config, Candidate actor, long tick, boolean canStart) {
        EntityLiving entity = actor.entity;
        BlockPos anchor = actor.destination.add(CHECKPOINT_OFFSETS[actor.checkpointOffset]);
        if (actor.path != null && !atAnchor(entity, anchor, checkpointArrivalDistance(actor)) && (tick >= actor.deadline
                || entity.getNavigator().noPath() || entity.getNavigator().getPath() != actor.path)) {
            release(actor);
            advanceCheckpointOffset(actor);
            anchor = actor.destination.add(CHECKPOINT_OFFSETS[actor.checkpointOffset]);
        }
        if (!routineAnchorClear((WorldServer) entity.world, entity, anchor)) {
            pause(actor, "WAITING_FOR_CLEAR_ANCHOR CHECKPOINT_ORDER " + anchor);
            actor.nextEvaluation = tick + config.intervalTicks;
            advanceCheckpointOffset(actor);
            return false;
        }
        boolean attempted = move(config, actor, tick, canStart, anchor, "CHECKPOINT_ORDER", false,
                checkpointArrivalDistance(actor));
        if (attempted && actor.path == null) {
            advanceCheckpointOffset(actor);
        }
        return attempted;
    }

    private static void advanceCheckpointOffset(Candidate actor) {
        actor.checkpointOffset = (actor.checkpointOffset + 1) % CHECKPOINT_OFFSETS.length;
    }

    private static double checkpointArrivalDistance(Candidate actor) {
        return actor.checkpointOffset == 0 ? 2.25 : 0.5625;
    }

    private static boolean atAnchor(EntityLiving entity, BlockPos anchor, double distanceSquared) {
        return anchor.distanceSq(entity.posX - 0.5, entity.posY, entity.posZ - 0.5) <= distanceSquared;
    }

    private boolean move(AiDirectorConfig config, Candidate actor, long tick, boolean canStart,
                         BlockPos anchor, String phase, boolean checkAnchor, double arrivalDistanceSquared) {
        EntityLiving entity = actor.entity;
        PathNavigate nav = entity.getNavigator();
        WorldServer world = (WorldServer) entity.world;
        if (checkAnchor && !routineAnchorClear(world, entity, anchor)) {
            pause(actor, "WAITING_FOR_CLEAR_ANCHOR " + phase + " " + anchor);
            actor.nextEvaluation = tick + config.intervalTicks;
            return false;
        }
        boolean atAnchor = atAnchor(entity, anchor, arrivalDistanceSquared);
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
        final List<EntityAITasks.EntityAITaskEntry> suspendedIdle = new ArrayList<>();
        boolean leased;
        BlockPos destination;
        int checkpointOffset;
        UUID reportSubject;
        BlockPos reportPosition;
        long reportUntil;

        Candidate(EntityLiving entity, BooleanSupplier nativeBusy) {
            this.entity = entity;
            this.nativeBusy = nativeBusy;
        }
    }
}
