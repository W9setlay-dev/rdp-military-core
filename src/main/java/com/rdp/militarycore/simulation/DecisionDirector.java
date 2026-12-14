package com.rdp.militarycore.simulation;

import com.rdp.militarycore.ai.squad.SquadRecord;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.rdp.militarycore.simulation.CheckpointRecord.Phase.*;
import static com.rdp.militarycore.simulation.CheckpointReport.Channel.*;

/** Evaluates only authored checkpoint operations using live observations from the owning server thread. */
final class DecisionDirector {
    private static final Logger LOG = LogManager.getLogger("rdp_military_decisions");
    private static final int REVIEW_TICKS = 20;
    private static final double OCCUPATION_DISTANCE_SQUARED = 25;
    private static final double CONTACT_DISTANCE_SQUARED = 196;
    private final SimulationRuntime runtime;
    private final Map<UUID, Long> occupationStarts = new HashMap<>();
    private final Map<UUID, CheckpointReport> observations = new HashMap<>();
    private final Map<UUID, String> holds = new HashMap<>();
    private final Map<UUID, EntityLiving> targets = new HashMap<>();
    private final Map<UUID, TerritoryRegistry.CaptureResult> territoryFailures = new HashMap<>();

    DecisionDirector(SimulationRuntime runtime) {
        this.runtime = runtime;
    }

    boolean isAuthorizedTarget(UUID actor, Entity target) {
        return targets.get(actor) == target;
    }

    Map<UUID, BlockPos> tick(long now) {
        Map<UUID, BlockPos> assignments = new HashMap<>();
        Map<UUID, EntityLiving> nextTargets = new HashMap<>();
        SimulationData data = runtime.data();
        for (CheckpointRecord row : data.checkpoints()) {
            CheckpointRecord settlement = data.checkpointForService(row.site);
            if (settlement != null && settlement.handover != null) reconcileTerritory(data, settlement);
            if (row.phase.terminal()) {
                holds.remove(row.site);
                occupationStarts.remove(row.site);
                observations.remove(row.site);
                if (data.canPrepareCheckpoint(row)) prepareNextEncounter(row, now, assignments);
                continue;
            }
            SquadRecord defense = data.getSquad(row.defender);
            SquadRecord challenge = data.getSquad(row.challenger);
            WorldServer world = runtime.checkpointWorld(row.dimension);
            if (world == null) {
                waitFor(row, "dimension_unloaded");
                continue;
            }
            if (!authority(row, defense, challenge) || now >= row.deadline()) {
                waitFor(row, "authority_lost_or_expired");
                if (!data.isWritePending()) {
                    advance(row, INTERRUPTED, now, "authority_lost_or_expired", "continue_order");
                }
                continue;
            }
            if (!loaded(world, row.objective.down()) || !loaded(world, row.relay)) {
                waitFor(row, "checkpoint_unloaded");
                continue;
            }
            if (!row.marker.equals(blockId(world, row.objective.down()))) {
                waitFor(row, "control_marker_missing");
                continue;
            }
            holds.remove(row.site, "dimension_unloaded");
            holds.remove(row.site, "authority_lost_or_expired");
            holds.remove(row.site, "checkpoint_unloaded");
            holds.remove(row.site, "control_marker_missing");
            if (row.phase == PLANNING) {
                rallyAtHome(row, defense, row.defensePost, assignments);
                rallyAtHome(row, challenge, row.challengePost, assignments);
            } else if (row.phase == ENGAGING || row.phase == WITHDRAWING) {
                assign(row, defense, row.defenseOrder, assignments);
                assign(row, challenge, row.challengeOrder, assignments);
            } else {
                assign(row, challenge, row.challengeOrder, assignments);
            }
            if (engagementAuthorized(row, world)) {
                selectTargets(row, defense, challenge, nextTargets);
                selectTargets(row, challenge, defense, nextTargets);
            }
            if (row.phase == WITHDRAWING) {
                boolean qualifies = withdrawn(row, defense) && atObjective(row, challenge);
                if (!qualifies) occupationStarts.remove(row.site);
                else occupationStarts.putIfAbsent(row.site, now);
            }
            if (!data.isWritePending() && now >= row.reviewAt && now % REVIEW_TICKS == 0) {
                review(world, row, defense, challenge, now);
            }
        }
        targets.forEach((id, target) -> {
            EntityLiving actor = runtime.loadedActor(id);
            if (actor != null && actor.getAttackTarget() == target && nextTargets.get(id) != target) {
                actor.setAttackTarget(null);
            }
        });
        targets.clear();
        targets.putAll(nextTargets);
        targets.forEach((id, target) -> {
            EntityLiving actor = runtime.loadedActor(id);
            if (actor != null && actor.getAttackTarget() != target) actor.setAttackTarget(target);
        });
        return assignments;
    }

    private void reconcileTerritory(SimulationData data, CheckpointRecord row) {
        WorldServer world = runtime.checkpointWorld(row.dimension);
        if (world == null) return;
        SimulationData.Site site = data.getSite(row.site);
        if (site == null) return;
        TerritoryRegistry registry = TerritoryRegistry.get(world);
        SquadRecord challenger = data.getSquad(row.challenger);
        if (challenger != null && site.owner.equals(challenger.faction)) {
            TerritoryRegistry.CaptureResult result = registry.recordCapture(world, data, row);
            if (result == TerritoryRegistry.CaptureResult.FULL
                    || result == TerritoryRegistry.CaptureResult.INVALID) {
                if (territoryFailures.put(row.site, result) != result) {
                    LOG.error("Could not reconcile territory for captured site {}: {}", row.site, result);
                }
                return;
            }
            try { com.rdp.militarycore.world.EscalationTracker.get(world).recordFactionAction(challenger.faction, row.handover,
                    com.rdp.militarycore.warfare.FactionWarPolicy.Action.CAPTURE, runtime.checkpointTime()); }
            catch (com.rdp.militarycore.persistence.ValidatedSavedData.Unavailable unreadable) { /* Keep territory receipt; hold escalation. */ }
        }
        territoryFailures.remove(row.site);
    }

    private void prepareNextEncounter(CheckpointRecord previous, long now, Map<UUID, BlockPos> assignments) {
        WorldServer world = runtime.checkpointWorld(previous.dimension);
        String revision = runtime.checkpointRevision();
        if (world == null || revision == null || !loaded(world, previous.objective.down())
                || !loaded(world, previous.relay) || !loaded(world, previous.defensePost)
                || !loaded(world, previous.challengePost)
                || !previous.marker.equals(blockId(world, previous.objective.down()))) return;
        SimulationData data = runtime.data();
        SquadRecord defense = data.getSquad(previous.defender);
        SquadRecord challenge = data.getSquad(previous.challenger);
        rallyAtHome(previous, defense, previous.defensePost, assignments);
        rallyAtHome(previous, challenge, previous.challengePost, assignments);
        if (now % REVIEW_TICKS == 0 && !data.isWritePending() && data.canRearmCheckpoint(previous, now)
                && ready(defense, previous.defensePost, previous.dimension)
                && ready(challenge, previous.challengePost, previous.dimension)) {
            submit(previous, () -> data.rearmCheckpoint(previous, now, revision));
        }
    }

    private boolean authority(CheckpointRecord row, SquadRecord defense, SquadRecord challenge) {
        SimulationData data = runtime.data();
        SimulationData.Site site = data.getSite(row.site);
        boolean captured = row.handover != null;
        return site != null && defense != null && challenge != null && data.canUseSite(site.id)
                && site.owner.equals(captured ? challenge.faction : defense.faction)
                && data.squadCanOperate(challenge)
                && (captured || (data.squadCanOperate(defense)
                && data.checkpointHostile(defense.faction, challenge.faction)))
                && challenge.order != SquadRecord.Order.STAND_DOWN
                && (captured || defense.order != SquadRecord.Order.STAND_DOWN) && !challenge.members.isEmpty();
    }

    boolean engagementAuthorized(CheckpointRecord row, WorldServer world) {
        return row != null && row.phase == ENGAGING && row.dimension == world.provider.getDimension()
                && runtime.checkpointTime() < row.deadline()
                && loaded(world, row.objective.down()) && loaded(world, row.relay)
                && row.marker.equals(blockId(world, row.objective.down()))
                && delegationActive(row.defenseOrder) && delegationActive(row.challengeOrder)
                && authority(row, runtime.data().getSquad(row.defender), runtime.data().getSquad(row.challenger));
    }

    boolean isChallengerAtCheckpoint(CheckpointRecord row, Entity target) {
        SimulationData.Asset asset = runtime.activeAsset(target);
        SquadRecord squad = runtime.data().getActorSquad(target.getUniqueID());
        return asset != null && squad != null && row.challenger.equals(squad.id)
                && infantry(target.getUniqueID())
                && row.objective.distanceSq(target.getPosition()) <= CONTACT_DISTANCE_SQUARED;
    }

    private void review(WorldServer world, CheckpointRecord row, SquadRecord defense, SquadRecord challenge, long now) {
        boolean preCapture = row.handover == null;
        if (preCapture && advanceOrder(world, row, defense, row.defenseOrder, now)) return;
        if (advanceOrder(world, row, challenge, row.challengeOrder, now)) return;
        if (row.contact != null && row.contact.commandChannel == null && row.contact.freshAt(now)) {
            CheckpointReport.Channel channel = commandDelivery(world, row, defense);
            if (channel != null) {
                submit(row, () -> runtime.data().relayCheckpointReport(row, row.contact.atCommand(now, channel), now));
                return;
            }
        }
        SimulationData data = runtime.data();
        switch (row.phase) {
            case PLANNING:
                if (ready(defense, row.defensePost, row.dimension) && ready(challenge, row.challengePost, row.dimension)
                        && data.getSite(defense.site).stock >= CheckpointRecord.ORDER_STOCK
                        && data.getSite(challenge.site).stock >= CheckpointRecord.ORDER_STOCK) {
                    advance(row, ENGAGING, now, "mixed_groups_ready_and_funded", "hold_at_home");
                } else if (now - row.createdAt >= CheckpointRecord.PREPARATION_TICKS) {
                    advance(row, INTERRUPTED, now, "insufficient_readiness", "hold_at_home");
                } else holds.put(row.site, "awaiting_funded_mixed_groups_at_home");
                break;
            case ENGAGING: {
                CheckpointReport contact = row.contact;
                if (contact != null && contact.freshAt(now)
                        && data.getSite(defense.site).stock == 0) {
                    advance(row, WITHDRAWING, now, "verified_contact_defense_reserve_empty", "reinforce_no_stock");
                } else {
                    CheckpointReport observed = observations.get(row.site);
                    if (observed != null && observed.freshAt(now)
                            && (contact == null || observed.observedAt > contact.observedAt)) {
                        submit(row, () -> data.recordCheckpointContact(row, observed, now));
                    } else holds.put(row.site, "awaiting_verified_contact_or_local_drawdown");
                }
                break;
            }
            case WITHDRAWING: {
                Long start = occupationStarts.get(row.site);
                if (start != null && now - start + 1 >= CheckpointRecord.OCCUPATION_TICKS) {
                    advance(row, CAPTURED, now, "observed_handover", "hold_defender_absence_unconfirmed");
                } else holds.put(row.site, "awaiting_confirmed_withdrawal_and_occupation");
                break;
            }
            case CAPTURED:
                if (row.challengeOrder.started() && power(world, row) && engineerAt(challenge, row.relay.up(), row.dimension)) {
                    advance(row, COMMISSIONED, now, "engineer_confirmed_powered_relay", "keep_service_closed");
                } else holds.put(row.site, "awaiting_engineer_and_powered_relay");
                break;
            case COMMISSIONED:
                if (!power(world, row)) holds.put(row.site, "repair_relay_before_resupply");
                else if (!data.serviceAvailable(challenge.site)) holds.put(row.site, "hold_depot_service_unavailable");
                else if (data.getSite(challenge.site).stock == 0) holds.put(row.site, "hold_no_depot_stock");
                else if (engineer(challenge) != null) {
                    advance(row, COLLECTING, now, "service_ready_reserve_one_supply", "hold_crossing");
                }
                break;
            case COLLECTING:
                if (!data.serviceAvailable(challenge.site)) {
                    advance(row, INTERRUPTED, now, "depot_service_lost_release_reservation", "continue_unavailable_collection");
                } else if (row.challengeOrder.started() && engineerAt(challenge, row.challengePost, row.dimension)) {
                    advance(row, DELIVERING, now, "engineer_observed_at_depot", "keep_supply_reserved");
                }
                break;
            case DELIVERING:
                if (power(world, row) && engineerAt(challenge, row.relay.up(), row.dimension)) {
                    advance(row, COMPLETE, now, "observed_supply_handover", "hold_supply_in_transit");
                } else holds.put(row.site, "awaiting_power_and_observed_supply_handover");
                break;
            default:
                break;
        }
    }

    private CheckpointReport.Channel commandDelivery(WorldServer world, CheckpointRecord row, SquadRecord defense) {
        EntityLiving courier = runtime.loadedActor(row.contact.witness);
        if (courier == null || !defense.members.contains(courier.getUniqueID())) return null;
        if (near(courier, row.relay, CONTACT_DISTANCE_SQUARED, row.dimension) && radio(courier) && power(world, row)) {
            return RELAY_RADIO;
        }
        EntityLiving officer = officer(defense);
        if (near(courier, row.defensePost, 25, row.dimension) && near(officer, row.defensePost, 25, row.dimension)
                && officer.getDistanceSq(courier) <= 36 && officer.getEntitySenses().canSee(courier)) {
            return COURIER;
        }
        return null;
    }

    private boolean advanceOrder(WorldServer world, CheckpointRecord row, SquadRecord squad, CheckpointOrder order,
                                 long now) {
        if (order == null || order.phase.ordinal() > CheckpointOrder.Phase.STARTED.ordinal()) return false;
        SimulationData.Asset priorOfficer = order.officer == null ? null : runtime.data().getAsset(order.officer);
        if (priorOfficer != null && priorOfficer.status == SimulationData.AssetState.RETIRED) {
            EntityLiving successor = officer(squad);
            if (successor != null) {
                submit(row, () -> runtime.data().reviseCheckpointOrderAfterLoss(row, order, now));
                return true;
            }
            holds.put(row.site, "verified_command_loss_awaiting_successor");
            return false;
        }
        if (order.started()) return false;
        EntityLiving officer = order.officer == null ? officer(squad) : runtime.loadedActor(order.officer);
        if (officer == null || officer.world != world || now >= order.expires
                || !squad.members.contains(officer.getUniqueID())) return false;
        BlockPos post = row.defender.equals(squad.id) ? row.defensePost : row.challengePost;
        CheckpointReport.Channel channel = order.channel;
        if (channel == null) {
            if (near(officer, post, 64, row.dimension)
                    || (row.handover != null
                    && near(officer, row.objective, OCCUPATION_DISTANCE_SQUARED, row.dimension))) channel = FACE_TO_FACE;
            else if (order.task == CheckpointOrder.Task.WITHDRAW && row.contact != null) channel = row.contact.localChannel;
            else if (radio(officer) && power(world, row) && near(officer, row.relay, 64, row.dimension)) channel = RELAY_RADIO;
            else return false;
        }
        CheckpointReport.Channel deliveredBy = channel;
        submit(row, () -> runtime.data().acknowledgeCheckpointOrder(row, order, officer.getUniqueID(), deliveredBy, now));
        return true;
    }

    private boolean ready(SquadRecord squad, BlockPos post, int dimension) {
        return near(officer(squad), post, 25, dimension) && near(engineer(squad), post, 25, dimension)
                && squad.members.stream().filter(this::infantry)
                .filter(id -> near(runtime.loadedActor(id), post, 25, dimension)).count() >= 2;
    }

    private boolean withdrawn(CheckpointRecord row, SquadRecord squad) {
        if (squad.members.isEmpty()) return true;
        if (row.defenseOrder == null || !row.defenseOrder.started()) return false;
        for (UUID id : squad.members) {
            SimulationData.Asset asset = runtime.data().getAsset(id);
            if (asset != null && asset.status == SimulationData.AssetState.RETIRED) continue;
            if (!near(runtime.loadedActor(id), row.defensePost, 25, row.dimension)) return false;
        }
        return true;
    }

    private boolean atObjective(CheckpointRecord row, SquadRecord squad) {
        EntityLiving leader = runtime.loadedActor(row.challengeOrder.officer);
        return row.challengeOrder.started() && near(leader, row.objective, OCCUPATION_DISTANCE_SQUARED, row.dimension)
                && squad.members.stream().filter(this::infantry)
                .anyMatch(id -> near(runtime.loadedActor(id), row.objective, OCCUPATION_DISTANCE_SQUARED, row.dimension));
    }

    private void rallyAtHome(CheckpointRecord row, SquadRecord squad, BlockPos post,
                             Map<UUID, BlockPos> assignments) {
        int slot = 0;
        for (UUID id : squad.members) {
            EntityLiving actor = runtime.loadedActor(id);
            int offset = slot++ % 5 - 2;
            if (actor != null && actor.dimension == row.dimension && !assignments.containsKey(id)) {
                assignments.put(id, near(actor, post, 25, row.dimension) ? null : post.add(0, 0, offset));
            }
        }
    }

    private void assign(CheckpointRecord row, SquadRecord squad, CheckpointOrder order, Map<UUID, BlockPos> assignments) {
        if (order == null || order.phase.ordinal() > CheckpointOrder.Phase.STARTED.ordinal()) return;
        BlockPos post = row.defender.equals(squad.id) ? row.defensePost : row.challengePost;
        int direction = Integer.compare(post.getX(), row.objective.getX());
        if (direction == 0) direction = row.defender.equals(squad.id) ? -1 : 1;
        int slot = 0;
        for (UUID id : squad.members) {
            EntityLiving actor = runtime.loadedActor(id);
            int z = slot++ % 5 - 2;
            if (actor == null || actor.dimension != row.dimension) continue;
            BlockPos target = null;
            if (delegationActive(order)) {
                switch (order.task) {
                    case WITHDRAW:
                        target = post.add(0, 0, z);
                        break;
                    case COMMISSION_RELAY:
                        target = role(id, "engineer") ? row.relay.up() : row.objective.add(direction * 2, 0, z);
                        break;
                    case RESUPPLY:
                        target = role(id, "engineer") ? row.phase == COLLECTING ? row.challengePost : row.relay.up()
                                : row.objective.add(direction * 2, 0, z);
                        break;
                    default:
                        target = row.objective.add(direction * 2, 0, z);
                        break;
                }
            }
            assignments.put(id, target);
        }
    }

    private void selectTargets(CheckpointRecord row, SquadRecord from, SquadRecord to, Map<UUID, EntityLiving> output) {
        for (UUID id : from.members) {
            if (!infantry(id)) continue;
            EntityLiving actor = runtime.loadedActor(id);
            if (!near(actor, row.objective, CONTACT_DISTANCE_SQUARED, row.dimension) || actor.isRiding()) continue;
            EntityLiving choice = null;
            double nearest = CONTACT_DISTANCE_SQUARED;
            for (UUID target : to.members) {
                if (!infantry(target)) continue;
                EntityLiving other = runtime.loadedActor(target);
                if (!near(other, row.objective, CONTACT_DISTANCE_SQUARED, row.dimension) || other.world != actor.world) continue;
                double distance = actor.getDistanceSq(other);
                if (distance < nearest && actor.getEntitySenses().canSee(other)) {
                    choice = other;
                    nearest = distance;
                }
            }
            if (choice != null) output.put(id, choice);
        }
    }

    boolean deniesTarget(Entity source, Entity target) {
        return target != null && isUnderCheckpointOrders(source)
                && (targets.get(source.getUniqueID()) != target || !permitsCombat(source, target));
    }

    boolean deniesImpact(Entity source, Entity target) {
        return target != null && isUnderCheckpointOrders(source) && !permitsCombat(source, target);
    }

    private boolean isUnderCheckpointOrders(Entity source) {
        if (source == null) return false;
        SquadRecord squad = runtime.data().getActorSquad(source.getUniqueID());
        if (squad == null || runtime.activeAsset(source) == null) return false;
        for (CheckpointRecord row : runtime.data().checkpoints()) {
            if (row.phase != PLANNING && !row.phase.terminal() && row.involves(squad.id)) {
                return true;
            }
        }
        return false;
    }

    boolean permitsCombat(Entity source, Entity target) {
        if (source == null || target == null || runtime.activeAsset(source) == null || runtime.activeAsset(target) == null
                || !infantry(source.getUniqueID()) || !infantry(target.getUniqueID())) return false;
        SquadRecord sourceSquad = runtime.data().getActorSquad(source.getUniqueID());
        SquadRecord targetSquad = runtime.data().getActorSquad(target.getUniqueID());
        if (targetSquad == null || sourceSquad == null || sourceSquad.id.equals(targetSquad.id)) return false;
        for (CheckpointRecord row : runtime.data().checkpoints()) {
            if (row.involves(sourceSquad.id) && row.involves(targetSquad.id)
                    && source.world == target.world
                    && source.world instanceof WorldServer && source.dimension == row.dimension
                    && row.objective.distanceSq(source.getPosition())
                    <= CONTACT_DISTANCE_SQUARED && row.objective.distanceSq(target.getPosition())
                    <= CONTACT_DISTANCE_SQUARED && engagementAuthorized(row, (WorldServer) source.world)) {
                return true;
            }
        }
        return false;
    }

    void observeDamage(Entity source, Entity injured, long now) {
        if (!permitsCombat(source, injured)) return;
        SquadRecord attack = runtime.data().getActorSquad(source.getUniqueID());
        SquadRecord defense = runtime.data().getActorSquad(injured.getUniqueID());
        if (attack == null || defense == null) return;
        for (CheckpointRecord row : runtime.data().checkpoints()) {
            if (row.phase != ENGAGING || !row.defender.equals(defense.id) || !row.challenger.equals(attack.id)) continue;
            CheckpointReport prior = observations.get(row.site);
            if (prior != null && prior.freshAt(now)) return;
            EntityLiving officer = officer(defense);
            if (officer == null || officer.world != injured.world || officer.getDistanceSq(injured) > 144
                    || !near(officer, row.objective, CONTACT_DISTANCE_SQUARED, row.dimension)) return;
            UUID id = UUID.nameUUIDFromBytes((row.site + "/contact/" + now).getBytes(StandardCharsets.UTF_8));
            CheckpointReport.Channel channel = officer.getDistanceSq(injured) <= 36
                    && officer.getEntitySenses().canSee(injured) ? FACE_TO_FACE
                    : radio(officer) && radio((EntityLiving) injured) ? DIRECT_RADIO : null;
            if (channel == null) return;
            CheckpointReport contact = new CheckpointReport(id, source.getUniqueID(), injured.getUniqueID(),
                    injured.getPosition(), now, now, channel, -1, null);
            observations.put(row.site, contact);
            LOG.info("Checkpoint {} witnessed {}", row.site, contact);
            return;
        }
    }

    private static boolean radio(EntityLiving actor) {
        ItemStack item = actor.getHeldItemOffhand();
        return item.getItem() == Items.COMPASS && item.hasTagCompound()
                && item.getTagCompound().getBoolean("RdpCheckpointRadio");
    }

    private boolean delegationActive(CheckpointOrder order) {
        if (order == null || !order.started()) return false;
        SimulationData.Asset officer = runtime.data().getAsset(order.officer);
        return officer != null && officer.status != SimulationData.AssetState.RETIRED;
    }

    String status(CheckpointRecord row) {
        return holds.getOrDefault(row.site, row.reason);
    }

    static boolean serviceReady(WorldServer world, CheckpointRecord row) {
        return row == null || (row.commissioned
                && row.dimension == world.provider.getDimension() && loaded(world, row.objective.down())
                && row.marker.equals(blockId(world, row.objective.down())) && power(world, row));
    }

    private static boolean power(WorldServer world, CheckpointRecord row) {
        return world.isAreaLoaded(row.relay.add(-1, -1, -1), row.relay.add(1, 1, 1), false)
                && row.endpoint.equals(blockId(world, row.relay)) && world.isBlockPowered(row.relay);
    }

    static String blockId(WorldServer world, BlockPos pos) {
        return String.valueOf(world.getBlockState(pos).getBlock().getRegistryName());
    }

    private static boolean loaded(WorldServer world, BlockPos position) {
        return world.isBlockLoaded(position, false);
    }

    private EntityLiving officer(SquadRecord squad) {
        EntityLiving leader = roleActor(squad, "officer");
        return leader == null ? roleActor(squad, "deputy") : leader;
    }

    private EntityLiving engineer(SquadRecord squad) {
        return roleActor(squad, "engineer");
    }

    private EntityLiving roleActor(SquadRecord squad, String role) {
        for (UUID id : squad.members) {
            EntityLiving actor = runtime.loadedActor(id);
            if (actor != null && role(id, role)
                    && actor.getClass().getName().equals("noppes.npcs.entity.EntityCustomNpc")) return actor;
        }
        return null;
    }

    private boolean role(UUID id, String role) {
        SimulationData.Asset asset = runtime.data().getAsset(id);
        return asset != null && role.equals(asset.role);
    }

    private boolean infantry(UUID id) {
        SimulationData.Asset asset = runtime.data().getAsset(id);
        return asset != null && asset.registryId != null && asset.registryId.startsWith("techguns:")
                && ("guard".equals(asset.role) || "infantry".equals(asset.role));
    }

    private boolean engineerAt(SquadRecord squad, BlockPos endpoint, int dimension) {
        return near(engineer(squad), endpoint, 4, dimension);
    }

    private static boolean near(EntityLiving actor, BlockPos pos, double distanceSquared, int dimension) {
        return actor != null && actor.dimension == dimension && !actor.isRiding() && pos.distanceSqToCenter(actor.posX, actor.posY, actor.posZ)
                <= distanceSquared;
    }

    private void waitFor(CheckpointRecord row, String reason) {
        occupationStarts.remove(row.site);
        holds.put(row.site, reason);
    }

    private void advance(CheckpointRecord row, CheckpointRecord.Phase phase,
                         long now, String reason, String alternative) {
        submit(row, () -> runtime.data().advanceCheckpoint(row, phase, now, reason, alternative));
    }

    private void submit(CheckpointRecord row, SimulationData.Mutation<Boolean> mutation) {
        runtime.submit(mutation).whenComplete((changed, failure) -> {
            if (failure != null) {
                LOG.error("Checkpoint {} write failed", row.site, failure);
            } else if (changed) {
                CheckpointRecord current = runtime.data().getCheckpoint(row.site);
                holds.remove(row.site);
                if (current.phase != row.phase) LOG.info("Checkpoint decision {}", current.describe());
            }
        });
    }
}
