package com.rdp.militarycore.simulation;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.ai.squad.SquadRecord;
import com.rdp.militarycore.claims.ClaimRegistry;
import com.rdp.militarycore.config.ConfigSnapshot;
import com.rdp.militarycore.event.JsonEventScheduler;
import com.rdp.militarycore.faction.FactionIds;
import com.rdp.militarycore.faction.MissionEligibility.Conflict;
import com.rdp.militarycore.integration.WarTechProvider;
import com.rdp.militarycore.network.FactionNetworkRegistry;
import com.rdp.militarycore.network.FactionNetworkRole;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class WarDirector {
    private static final Logger LOGGER = LogManager.getLogger("rdp_military_war");
    private static final int SAMPLE_TICKS = 20;
    private static final int REOPEN_TICKS = 200;
    private static final int MAX_CONTACTS = 64;
    private static final int PLAYER_CONTACT_TICKS = 100;

    public enum Airspace { PERMISSIVE, CONTESTED, DENIED }

    private final SimulationRuntime runtime;
    private final Map<UUID, Contact> contacts = new LinkedHashMap<>();
    private final Map<UUID, PlayerContact> playerContacts = new HashMap<>();
    private final Map<String, Observation> observations = new HashMap<>();
    private final Map<String, String> status = new LinkedHashMap<>();
    private final Map<String, String> supplyStatus = new LinkedHashMap<>();
    private final Path path;
    private WarConfig config = WarConfig.DISABLED;

    WarDirector(SimulationRuntime runtime, Path path) {
        this.runtime = runtime;
        this.path = path;
    }

    public WarConfig readConfiguration(ConfigSnapshot snapshot, JsonEventScheduler.Configuration events) throws IOException {
        try {
            WarConfig candidate = WarConfig.load(path);
            if (!candidate.enabled) return candidate;
            for (WarConfig.Front front : candidate.fronts) {
                if (!snapshot.factions.containsKey(front.attacker.substring(front.attacker.indexOf(':') + 1))
                        || !snapshot.factions.containsKey(front.defender.substring(front.defender.indexOf(':') + 1))
                        || !snapshot.facilities.containsKey(front.origin) || !snapshot.facilities.containsKey(front.objective)
                        || events == null || !events.hasWarFront(front.template, front.attacker, front.defender, front.dimension)) {
                    throw new IllegalArgumentException("Unknown faction, facility, or matching event for front " + front.id);
                }
            }
            for (WarConfig.SupplyLink link : candidate.supplyLinks) {
                if (!snapshot.facilities.containsKey(link.depot)) {
                    throw new IllegalArgumentException("Unknown depot facility for supply link " + link.id);
                }
            }
            return candidate;
        } catch (IllegalArgumentException failure) {
            throw new IOException("Invalid war configuration " + path + ": " + failure.getMessage(), failure);
        }
    }

    public void publish(WarConfig candidate) {
        config = candidate;
        contacts.clear();
        playerContacts.clear();
        observations.clear();
        status.clear();
        supplyStatus.clear();
    }

    public void observeFactionContact(SimulationData.Site site, SimulationData.Asset opponent, long now) {
        if (!config.includes(site.owner, opponent.owner)) return;
        WarCampaign campaign = runtime.data().factionWar(site.owner, opponent.owner);
        if (campaign != null && (campaign.phase == WarCampaign.Phase.WAR
                || campaign.phase == WarCampaign.Phase.CEASEFIRE)) return;
        UUID incident = UUID.nameUUIDFromBytes((site.id + "/" + opponent.id).getBytes(StandardCharsets.UTF_8));
        if (contacts.size() < MAX_CONTACTS) contacts.putIfAbsent(incident, new Contact(site, opponent, now));
    }

    public boolean permitsPlayerPursuit(SimulationData.Site home, Entity observer, Entity player, long now) {
        if (!config.enabled || home.bounds.contains(player.getPosition())
                || runtime.data().playerConflict(player.getUniqueID(), home.owner).status != Conflict.WAR) return true;
        if (!(observer instanceof EntityLiving) || !observer.isEntityAlive() || observer.world != player.world) return false;
        if (((EntityLiving) observer).canEntityBeSeen(player)) {
            playerContacts.put(observer.getUniqueID(), new PlayerContact(player.getUniqueID(), now + PLAYER_CONTACT_TICKS));
            return true;
        }
        PlayerContact contact = playerContacts.get(observer.getUniqueID());
        return contact != null && contact.player.equals(player.getUniqueID()) && now < contact.expiresAt;
    }

    void tick(long now) {
        if (now % SAMPLE_TICKS != 0 || runtime.data().isWritePending()) return;
        List<WarSupplyRun> activeSupply = runtime.data().activeWarSupplyRuns();
        for (WarSupplyRun run : activeSupply) {
            observeSupply(run, now);
            if (runtime.data().isWritePending()) return;
        }
        if (!config.enabled) return;
        playerContacts.values().removeIf(contact -> now >= contact.expiresAt);
        if (!contacts.isEmpty()) {
            UUID incident = contacts.keySet().iterator().next();
            Contact observed = contacts.remove(incident);
            if (now - observed.tick < WarCampaign.DAY) {
                runtime.submit(() -> runtime.data().recordWarContact(observed.first, observed.second, incident,
                        observed.tick)).whenComplete((changed, error) -> {
                    report(error);
                    if (Boolean.TRUE.equals(changed)) {
                        WarCampaign war = runtime.data().factionWar(observed.first, observed.second);
                        LOGGER.info("Faction war {} and {} is {}", war.first, war.second, war.phase);
                    }
                });
                if (runtime.data().isWritePending()) return;
            }
        }
        List<SimulationData.Site> sites = runtime.data().getSites();
        if (now % 200 == 0) {
            updateSettlements(sites, now);
            if (runtime.data().isWritePending()) return;
        }
        for (WarConfig.SupplyLink link : config.supplyLinks) {
            planSupply(link, sites, now);
            if (runtime.data().isWritePending()) return;
        }
        for (WarConfig.Front front : config.fronts) {
            updateFront(front, sites, now);
            if (runtime.data().isWritePending()) return;
        }
    }

    private void planSupply(WarConfig.SupplyLink link, List<SimulationData.Site> sites, long now) {
        SimulationData data = runtime.data();
        WarSupplyRun previous = data.warSupplyRun(link.id);
        if (previous != null && previous.phase.active()) return;
        WarConfig.Front front = link.front;
        WarCampaign war = data.factionWar(front.attacker, front.defender);
        WarFrontRecord order = data.warFront(front.id);
        if (war == null || war.phase != WarCampaign.Phase.WAR || order == null || order.warSince != war.changedAt
                || !data.checkpointHostile(front.attacker, front.defender)) {
            supplyStatus.put(link.id, "waiting_for_active_front");
            return;
        }
        if (previous != null && now - previous.changed < link.cooldownTicks) {
            supplyStatus.put(link.id, "cooldown");
            return;
        }
        SimulationData.Site destination = data.getSite(order.origin);
        if (!matches(destination, front.attacker, front.origin, front.dimension) || !data.canUseSite(destination.id)) {
            supplyStatus.put(link.id, "receiving_site_unavailable");
            return;
        }
        if (destination.stock >= link.refillBelow) {
            supplyStatus.put(link.id, "stock_sufficient");
            return;
        }
        BlockPos drop = destination.bounds.min.add(link.dropOffset);
        WorldServer world = runtime.checkpointWorld(front.dimension);
        if (!eligibleSupplyPoint(world, destination, drop)) {
            supplyStatus.put(link.id, "waiting_for_eligible_loaded_drop");
            return;
        }
        Map<UUID, SimulationData.Site> depots = new HashMap<>();
        for (SimulationData.Site site : sites) {
            if (!site.id.equals(destination.id) && matches(site, front.attacker, link.depot, front.dimension)
                    && data.canUseSite(site.id) && site.stock >= link.units) depots.put(site.id, site);
        }
        if (depots.isEmpty()) {
            supplyStatus.put(link.id, "depot_stock_unavailable");
            return;
        }
        for (SimulationData.Asset asset : data.getAssets()) {
            SimulationData.Site depot = depots.get(asset.siteId);
            if (depot == null || !link.courierRole.equals(asset.role)
                    || data.isActorCommitted(asset.id) || !data.warCourierEligible(asset.id, depot.id, front.attacker)) continue;
            EntityLiving courier = runtime.loadedActor(asset.id);
            if (!readyCourier(courier, world)) continue;
            BlockPos pickup = courier.getPosition();
            double range = Math.min(link.range, courier.getNavigator().getPathSearchRange());
            if (!Double.isFinite(range) || range <= 0 || !eligibleSupplyPoint(world, depot, pickup)
                    || pickup.distanceSq(drop) > range * range) continue;
            WarSupplyRun run = new WarSupplyRun(link.id, front.attacker, front.defender, depot.id, destination.id,
                    asset.id, pickup, drop, link.units, war.changedAt, now, now + link.timeoutTicks);
            supplyStatus.put(link.id, "waiting_for_reservation");
            runtime.submit(() -> data.reserveWarSupply(run, front.dimension)).whenComplete((changed, error) -> {
                report(error);
                if (Boolean.TRUE.equals(changed)) {
                    LOGGER.info("War supply {} departed from {} to {} with {} units and courier {}",
                            run.link, run.depot, run.destination, run.units, run.courier);
                }
            });
            return;
        }
        supplyStatus.put(link.id, "waiting_for_loaded_courier_in_range");
    }

    private void observeSupply(WarSupplyRun run, long now) {
        SimulationData data = runtime.data();
        SimulationData.Site depot = data.getSite(run.depot);
        SimulationData.Asset asset = data.getAsset(run.courier);
        if (now >= run.deadline || depot == null || !run.owner.equals(depot.owner) || !data.canUseSite(depot.id)
                || asset == null || asset.status == SimulationData.AssetState.RETIRED) {
            runtime.submit(() -> data.loseWarSupply(run, now)).whenComplete((changed, error) -> report(error));
            return;
        }
        if (run.phase == WarSupplyRun.Phase.IN_TRANSIT && !canDeliver(run)) {
            runtime.submit(() -> data.recallWarSupply(run, now)).whenComplete((changed, error) -> report(error));
            return;
        }
        boolean returning = run.phase == WarSupplyRun.Phase.RETURNING;
        SimulationData.Site site = returning ? depot : data.getSite(run.destination);
        BlockPos anchor = returning ? run.pickup : run.drop;
        WorldServer world = runtime.checkpointWorld(site.bounds.dimension);
        EntityLiving courier = runtime.loadedActor(run.courier);
        if (!eligibleSupplyPoint(world, site, anchor) || !readyCourier(courier, world)) {
            supplyStatus.put(run.link, "waiting_for_loaded_courier_and_endpoint");
            return;
        }
        BlockPos observed = courier.getPosition();
        if (!site.bounds.contains(observed) || anchor.distanceSq(observed) > 4) {
            supplyStatus.put(run.link, runtime.actorTaskStatus(run.courier));
            return;
        }
        supplyStatus.put(run.link, "awaiting_stock_credit");
        runtime.submit(() -> data.finishWarSupply(run, courier.getUniqueID(), courier.dimension, observed, now))
                .whenComplete((changed, error) -> {
                    report(error);
                    if (Boolean.TRUE.equals(changed)) {
                        LOGGER.info("War supply {} {} {} units at {} with courier {}", run.link,
                                returning ? "returned" : "delivered", run.units, site.id, run.courier);
                    }
                });
    }

    private boolean canDeliver(WarSupplyRun run) {
        if (!config.enabled || !runtime.data().warSupplyAuthorized(run)) return false;
        SimulationData.Site depot = runtime.data().getSite(run.depot);
        SimulationData.Site destination = runtime.data().getSite(run.destination);
        if (depot == null || destination == null || !runtime.data().canUseSite(destination.id)) return false;
        return config.supplyLinks.stream().anyMatch(link -> link.id.equals(run.link)
                && link.front.defender.equals(run.opponent)
                && matches(depot, link.front.attacker, link.depot, link.front.dimension)
                && matches(destination, run.owner, link.front.origin, link.front.dimension)
                && run.drop.equals(destination.bounds.min.add(link.dropOffset)));
    }

    private static boolean eligibleSupplyPoint(WorldServer world, SimulationData.Site site, BlockPos anchor) {
        return world != null && site.bounds.contains(anchor) && world.getWorldBorder().contains(anchor)
                && anchor.getY() >= 0 && anchor.getY() < world.getHeight()
                && world.isBlockLoaded(anchor, false) && !ClaimRegistry.get(world).intersects(site.bounds);
    }

    private static boolean readyCourier(EntityLiving actor, WorldServer world) {
        return actor != null && actor.world == world && actor.onGround && !actor.isRiding() && !actor.isAIDisabled()
                && actor.getAttackTarget() == null;
    }

    private void updateSettlements(List<SimulationData.Site> sites, long now) {
        SimulationData data = runtime.data();
        for (WarCampaign war : data.factionWars()) {
            if (!config.includes(war.first, war.second) || war.phase != WarCampaign.Phase.WAR
                    && !(war.phase == WarCampaign.Phase.CEASEFIRE && war.commandLossFaction != null)) continue;
            boolean firstLost = lostCommandSites(war, war.first, sites);
            boolean secondLost = lostCommandSites(war, war.second, sites);
            String side = firstLost == secondLost ? null : firstLost ? war.first : war.second;
            runtime.submit(() -> data.updateWarCommandLoss(war, side, now)).whenComplete((changed, error) -> report(error));
            if (data.isWritePending()) return;
        }
    }

    private boolean lostCommandSites(WarCampaign war, String faction, List<SimulationData.Site> sites) {
        boolean knownCommand = false;
        String pair = WarCampaign.key(war.first, war.second);
        for (WarConfig.Front front : config.fronts) {
            if (!front.pair.equals(pair) || !front.attacker.equals(faction)) continue;
            WarFrontRecord order = runtime.data().warFront(front.id);
            knownCommand |= order != null && order.warSince == war.changedAt;
            if (sites.stream().anyMatch(site -> matches(site, faction, front.origin, front.dimension)
                    && site.condition != SimulationData.SiteCondition.DESTROYED)) return false;
        }
        return knownCommand;
    }

    private void updateFront(WarConfig.Front front, List<SimulationData.Site> sites, long now) {
        SimulationData data = runtime.data();
        WarCampaign war = data.factionWar(front.attacker, front.defender);
        if (war == null || war.phase != WarCampaign.Phase.WAR || !data.checkpointHostile(front.attacker, front.defender)) {
            observations.remove(front.id);
            status.put(front.id, war == null ? "waiting_for_hostile_incidents" : war.phase.name());
            return;
        }
        WarFrontRecord order = data.warFront(front.id);
        if (order != null && order.warSince == war.changedAt) {
            EventExecution execution = data.getEventExecution(EventExecution.identity(front.template, order.source()));
            if (execution != null && !execution.phase.terminal()) {
                observeOrderedFront(front, order, sites, now, execution.phase + " " + execution.detail);
                return;
            }
            if (execution == null && now - order.orderedAt < front.cooldownTicks) {
                observeOrderedFront(front, order, sites, now, "awaiting_mission");
                dispatch(front, order);
                return;
            }
            if (now - order.orderedAt < front.cooldownTicks) {
                observeOrderedFront(front, order, sites, now, execution.phase + " " + execution.detail);
                return;
            }
        }
        SimulationData.Site home = sites.stream().filter(site -> matches(site, front.attacker, front.origin, front.dimension)
                && data.canUseSite(site.id)).min(Comparator.comparing(site -> site.id)).orElse(null);
        SimulationData.Site objective = home == null ? null : sites.stream()
                .filter(site -> matches(site, front.defender, front.objective, front.dimension)
                        && site.condition != SimulationData.SiteCondition.DESTROYED
                        && center(home).distanceSq(center(site)) <= (double) front.radius * front.radius)
                .min(Comparator.comparingDouble((SimulationData.Site site) -> center(home).distanceSq(center(site)))
                        .thenComparing(site -> site.id)).orElse(null);
        if (objective == null) {
            observations.remove(front.id);
            status.put(front.id, home == null ? "origin_unavailable" : "objective_unavailable");
            return;
        }
        UUID squad = data.getSquads().stream()
                .filter(unit -> unit.site.equals(home.id) && unit.faction.equals(home.owner)
                        && unit.order == SquadRecord.Order.ROUTINE && !unit.members.isEmpty())
                .filter(unit -> unit.members.stream().anyMatch(member -> combatActor(data.getAsset(member))))
                .filter(unit -> !data.squadOnOtherFront(unit.id, front.id, now))
                .map(unit -> unit.id).findFirst().orElse(null);
        WarFrontRecord planned = new WarFrontRecord(front.id, home.id, objective.id, squad, war.changedAt, now);
        runtime.submit(() -> data.orderWarFront(order, planned)).whenComplete((recorded, error) -> report(error));
    }

    private void dispatch(WarConfig.Front front, WarFrontRecord order) {
        WorldServer world = runtime.checkpointWorld(front.dimension);
        if (world == null || !authorizes(front.template, order.source(), order.origin, order.objective, world)) return;
        SimulationData.Site origin = runtime.data().getSite(order.origin);
        SimulationData.Site objective = runtime.data().getSite(order.objective);
        if (!world.isBlockLoaded(center(origin), false) || !world.isBlockLoaded(center(objective), false)) return;
        FactionCore.INSTANCE.getEventScheduler().offerWarFront(front.template, order.source(),
                world, origin, objective, center(objective), order.orderedAt);
    }

    private void observeOrderedFront(WarConfig.Front front, WarFrontRecord order, List<SimulationData.Site> sites,
                                     long now, String mission) {
        WorldServer world = runtime.checkpointWorld(front.dimension);
        SimulationData.Site origin = runtime.data().getSite(order.origin);
        SimulationData.Site objective = runtime.data().getSite(order.objective);
        if (world == null || origin == null || objective == null
                || !authorizes(front.template, order.source(), order.origin, order.objective, world)
                || !world.isAreaLoaded(objective.bounds.min, objective.bounds.max, false)
                || !world.isBlockLoaded(center(origin), false)) {
            observations.remove(front.id);
            status.put(front.id, "waiting_for_loaded_objective_or_authority");
            return;
        }
        Observation observation = observations.computeIfAbsent(front.id, key -> new Observation());
        Airspace sampled = sampleAirspace(front, world, origin, objective, sites);
        if (sampled == Airspace.PERMISSIVE) {
            if (observation.clearSince < 0) observation.clearSince = now;
            if (now - observation.clearSince >= REOPEN_TICKS) observation.airspace = Airspace.PERMISSIVE;
        } else {
            observation.airspace = sampled;
            observation.clearSince = -1;
        }
        observation.source = order.source();
        status.put(front.id, "objective=" + objective.id + " stock=" + origin.stock
                + " airspace=" + observation.airspace + " mission=" + mission);
        observeOccupation(front, order, world, origin, objective, observation, now);
    }

    private Airspace sampleAirspace(WarConfig.Front front, WorldServer world, SimulationData.Site origin,
                                    SimulationData.Site objective, List<SimulationData.Site> sites) {
        if (!WarTechProvider.verified()) return Airspace.CONTESTED;
        boolean uncertain = false;
        for (SimulationData.Site site : sites) {
            if (site.bounds.dimension != front.dimension || !runtime.data().checkpointHostile(front.attacker, site.owner)
                    || !site.defenseArmed) continue;
            int coverage = runtime.registeredSites().airDefenseCoverage(site);
            if (coverage <= 0 || routeDistanceSq(center(origin), center(objective), center(site))
                    > (double) coverage * coverage) continue;
            String hold = runtime.registeredSites().defenseHold(site, world);
            if (hold == null) return Airspace.DENIED;
            if ("site unavailable in loaded world".equals(hold)) uncertain = true;
        }
        Airspace mobile = sampleMobileDefense(front, world, center(origin), center(objective));
        return mobile == Airspace.DENIED ? mobile
                : uncertain || mobile == Airspace.CONTESTED ? Airspace.CONTESTED : Airspace.PERMISSIVE;
    }

    private Airspace sampleMobileDefense(WarConfig.Front front, WorldServer world, BlockPos origin, BlockPos target) {
        List<MobileDefense> launchers = new ArrayList<>();
        List<MobileDefense> radars = new ArrayList<>();
        boolean uncertain = false;
        for (FactionNetworkRegistry.NetworkSnapshot network : FactionCore.INSTANCE.getNetworkRegistry(world).getNetworks()) {
            String owner = network.getFactionId();
            if (!runtime.data().checkpointHostile(front.attacker, owner)
                    || blocksLocalEngagement(front.attacker, owner)) continue;
            for (FactionNetworkRegistry.NodeSnapshot node : network.getNodes()) {
                boolean radar = node.getRole() == FactionNetworkRole.RADAR_TRUCK
                        || node.getRole() == FactionNetworkRole.S400_RADAR;
                if (!radar && node.getRole() != FactionNetworkRole.MOBILE_AIR_DEFENSE) continue;
                Entity asset = world.getEntityFromUuid(node.getEntityId());
                if (asset == null) {
                    uncertain = true;
                    continue;
                }
                int range = WarTechProvider.mobileDefenseCoverage(asset, owner, node.getCoverageBlocks(), radar);
                if (range <= 0) {
                    if (node.getRole() == FactionNetworkRole.S400_RADAR
                            || !asset.getClass().getName().endsWith(".EntityModernVehicle")) uncertain = true;
                    continue;
                }
                MobileDefense assessment = new MobileDefense(owner, asset.getPosition(), range);
                if (radar) radars.add(assessment);
                else if (routeDistanceSq(origin, target, assessment.position) <= (double) range * range) {
                    launchers.add(assessment);
                }
            }
        }
        for (MobileDefense launcher : launchers) {
            if (radars.stream().anyMatch(radar -> radar.owner.equals(launcher.owner)
                    && routeDistanceSq(radar.position, radar.position, launcher.position) <= (double) radar.range * radar.range)) {
                return Airspace.DENIED;
            }
        }
        return uncertain ? Airspace.CONTESTED : Airspace.PERMISSIVE;
    }

    private void observeOccupation(WarConfig.Front front, WarFrontRecord order, WorldServer world, SimulationData.Site origin,
                                   SimulationData.Site target, Observation observation, long now) {
        SimulationData data = runtime.data();
        if (ClaimRegistry.get(world).intersects(target.bounds) || data.getCheckpoint(target.id) != null
                || !world.getWorldBorder().contains(target.bounds.min) || !world.getWorldBorder().contains(target.bounds.max)
                || runtime.hasActiveActorsAtSite(target.id) || !hasOccupyingSquad(order, origin, target)) {
            observation.heldSince = -1;
            observation.holding = null;
            return;
        }
        if (!target.id.equals(observation.holding) || now - observation.lastSample != SAMPLE_TICKS) {
            observation.heldSince = now;
            observation.holding = target.id;
        }
        observation.lastSample = now;
        if (now - observation.heldSince >= front.captureTicks) {
            runtime.submit(() -> data.transferSite(target.id, front.defender, front.attacker, now))
                    .whenComplete((captured, error) -> {
                        report(error);
                        if (Boolean.TRUE.equals(captured)) LOGGER.info("Front {} captured {}", front.id, target.id);
                    });
        }
    }

    private boolean hasOccupyingSquad(WarFrontRecord order, SimulationData.Site origin, SimulationData.Site objective) {
        SquadRecord squad = assignedSquad(order, origin);
        if (squad == null) return false;
        for (UUID member : squad.members) {
            EntityLiving actor = runtime.loadedActor(member);
            if (actor != null && actor.onGround && !actor.isRiding() && actor.getAttackTarget() == null
                    && actor.dimension == objective.bounds.dimension && objective.bounds.contains(actor.getPosition())
                    && combatActor(runtime.data().getAsset(member)) && !runtime.data().isActorCommitted(member)) return true;
        }
        return false;
    }

    private SquadRecord assignedSquad(WarFrontRecord order, SimulationData.Site home) {
        SquadRecord squad = order.squad == null ? null : runtime.data().getSquad(order.squad);
        return squad != null && squad.site.equals(home.id) && squad.faction.equals(home.owner)
                && squad.order == SquadRecord.Order.ROUTINE ? squad : null;
    }

    void addMovementOrders(Map<UUID, BlockPos> assignments) {
        long now = runtime.checkpointTime();
        for (WarSupplyRun run : runtime.data().activeWarSupplyRuns()) {
            boolean returning = run.phase == WarSupplyRun.Phase.RETURNING;
            if (now >= run.deadline || !returning && !canDeliver(run)) continue;
            SimulationData.Site site = runtime.data().getSite(returning ? run.depot : run.destination);
            if (site == null || !site.owner.equals(run.owner) || !runtime.data().canUseSite(site.id)) continue;
            WorldServer world = runtime.checkpointWorld(site.bounds.dimension);
            EntityLiving courier = runtime.loadedActor(run.courier);
            BlockPos anchor = returning ? run.pickup : run.drop;
            if (courier != null && courier.world == world && eligibleSupplyPoint(world, site, anchor)
                    && runtime.data().warCourierEligible(run.courier, run.depot, run.owner)) {
                assignments.putIfAbsent(run.courier, anchor);
            }
        }
        if (!config.enabled) return;
        for (WarConfig.Front front : config.fronts) {
            WarFrontRecord order = runtime.data().warFront(front.id);
            WorldServer world = runtime.checkpointWorld(front.dimension);
            if (order == null || world == null) continue;
            SimulationData.Site home = runtime.data().getSite(order.origin);
            SimulationData.Site target = runtime.data().getSite(order.objective);
            if (home == null || !home.owner.equals(front.attacker) || !runtime.data().canUseSite(home.id)) continue;
            SquadRecord squad = assignedSquad(order, home);
            if (squad == null) continue;
            boolean advancing = authorizes(front.template, order.source(), order.origin, order.objective, world);
            BlockPos destination = advancing ? center(target) : center(home);
            if (!world.isBlockLoaded(destination, false)) continue;
            for (UUID id : squad.members) {
                EntityLiving actor = runtime.loadedActor(id);
                if (actor == null || actor.world != world || !combatActor(runtime.data().getAsset(id))
                        || runtime.data().isActorCommitted(id) || !advancing && home.bounds.contains(actor.getPosition())) continue;
                if (destination.distanceSq(actor.getPosition()) <= (double) front.radius * front.radius) {
                    assignments.putIfAbsent(id, destination);
                }
            }
        }
    }

    private static boolean combatActor(SimulationData.Asset asset) {
        return asset != null && ("infantry".equals(asset.role) || "guard".equals(asset.role));
    }

    public boolean blocksLocalEngagement(String first, String second) {
        if (!config.includes(first, second)) return false;
        WarCampaign war = runtime.data().factionWar(first, second);
        return war != null && war.suspendsHostilities(runtime.checkpointTime());
    }

    public boolean permitsFieldEngagement(Entity troop, SimulationData.Asset actor, Entity target,
                                          SimulationData.Asset opponent) {
        if (!config.enabled || !combatActor(actor) || !combatActor(opponent)
                || !(troop.world instanceof WorldServer) || troop.world != target.world
                || troop.getDistanceSq(target) > 48D * 48D
                || runtime.loadedActor(actor.id) != troop || runtime.loadedActor(opponent.id) != target) return false;
        SquadRecord unit = runtime.data().getActorSquad(actor.id);
        SquadRecord opposingUnit = runtime.data().getActorSquad(opponent.id);
        for (WarConfig.Front front : config.fronts) {
            if (!front.pair.equals(WarCampaign.key(actor.owner, opponent.owner))) continue;
            WarFrontRecord order = runtime.data().warFront(front.id);
            if (order == null || order.squad == null || !authorizes(front.template, order.source(), order.origin,
                    order.objective, (WorldServer) troop.world)) continue;
            SimulationData.Site objective = runtime.data().getSite(order.objective);
            boolean attacking = actor.owner.equals(front.attacker) && unit != null && order.squad.equals(unit.id)
                    && order.objective.equals(opponent.siteId);
            boolean defending = opponent.owner.equals(front.attacker) && opposingUnit != null
                    && order.squad.equals(opposingUnit.id) && order.objective.equals(actor.siteId);
            if ((attacking || defending) && (objective.bounds.contains(troop.getPosition())
                    || objective.bounds.contains(target.getPosition()))) return true;
        }
        return false;
    }

    public boolean authorizes(String template, UUID source, UUID origin, UUID objective, WorldServer world) {
        if (!config.enabled) return false;
        SimulationData data = runtime.data();
        for (WarConfig.Front front : config.fronts) {
            if (!front.template.equals(template) || front.dimension != world.provider.getDimension()) continue;
            WarFrontRecord order = data.warFront(front.id);
            WarCampaign war = data.factionWar(front.attacker, front.defender);
            if (order == null || war == null || war.phase != WarCampaign.Phase.WAR || war.changedAt != order.warSince
                    || !order.origin.equals(origin) || !order.objective.equals(objective) || !order.source().equals(source)
                    || !data.checkpointHostile(front.attacker, front.defender)) continue;
            SimulationData.Site home = data.getSite(origin);
            SimulationData.Site target = data.getSite(objective);
            return matches(home, front.attacker, front.origin, front.dimension) && data.canUseSite(origin)
                    && matches(target, front.defender, front.objective, front.dimension)
                    && target.condition != SimulationData.SiteCondition.DESTROYED
                    && center(home).distanceSq(center(target)) <= (double) front.radius * front.radius;
        }
        return false;
    }

    public boolean allowsAirspace(UUID source, String policy) {
        if (policy == null) return true;
        Airspace current = observations.values().stream().filter(row -> source.equals(row.source))
                .map(row -> row.airspace).findFirst().orElse(Airspace.CONTESTED);
        if ("NOT_DENIED".equals(policy)) return current != Airspace.DENIED;
        return current.name().equals(policy);
    }

    public CompletableFuture<Boolean> transition(String first, String second, WarCampaign.Phase phase, long now) {
        first = FactionIds.requireValid(first);
        second = FactionIds.requireValid(second);
        if (!config.includes(first, second)) throw new IllegalArgumentException("Faction war is not configured for that pair");
        String attacker = first;
        String defender = second;
        return runtime.submit(() -> runtime.data().changeWarPhase(attacker, defender, phase, now));
    }

    public List<String> describe() {
        List<String> lines = new ArrayList<>();
        lines.add(config.enabled ? "Faction war enabled" : "Faction war disabled");
        runtime.data().factionWars().forEach(war ->
                lines.add(war.first + " / " + war.second + " " + war.phase + " since=" + war.changedAt));
        for (WarConfig.Front front : config.fronts) {
            lines.add(front.id + " " + status.getOrDefault(front.id, "waiting_for_evaluation"));
        }
        for (WarConfig.SupplyLink link : config.supplyLinks) {
            WarSupplyRun run = runtime.data().warSupplyRun(link.id);
            lines.add("supply " + link.id + (run == null ? "" : " " + run.phase + " courier=" + run.courier
                    + " units=" + run.units) + " " + supplyStatus.getOrDefault(link.id, "waiting_for_evaluation"));
        }
        for (WarSupplyRun run : runtime.data().activeWarSupplyRuns()) {
            if (config.supplyLinks.stream().noneMatch(link -> link.id.equals(run.link))) {
                lines.add("supply " + run.link + " " + run.phase + " courier=" + run.courier);
            }
        }
        return lines;
    }

    private static boolean matches(SimulationData.Site site, String faction, String archetype, int dimension) {
        return site != null && site.bounds.dimension == dimension && site.archetype.equals(archetype)
                && site.owner.equals(faction);
    }

    private static BlockPos center(SimulationData.Site site) {
        return new BlockPos((site.bounds.min.getX() + site.bounds.max.getX()) / 2,
                site.bounds.min.getY(), (site.bounds.min.getZ() + site.bounds.max.getZ()) / 2);
    }

    static double routeDistanceSq(BlockPos start, BlockPos end, BlockPos point) {
        double dx = (double) end.getX() - start.getX();
        double dz = (double) end.getZ() - start.getZ();
        double px = (double) point.getX() - start.getX();
        double pz = (double) point.getZ() - start.getZ();
        double length = dx * dx + dz * dz;
        double t = length == 0 ? 0 : Math.max(0, Math.min(1, (px * dx + pz * dz) / length));
        return (px - t * dx) * (px - t * dx) + (pz - t * dz) * (pz - t * dz);
    }

    private static void report(Throwable error) {
        if (error != null) LOGGER.error("Could not save the faction war update", error);
    }

    private static final class Observation {
        Airspace airspace = Airspace.CONTESTED;
        UUID source;
        UUID holding;
        long heldSince = -1;
        long clearSince = -1;
        long lastSample = -1;
    }

    private static final class PlayerContact {
        final UUID player;
        final long expiresAt;

        PlayerContact(UUID player, long expiresAt) {
            this.player = player;
            this.expiresAt = expiresAt;
        }
    }

    private static final class MobileDefense {
        final String owner;
        final BlockPos position;
        final int range;

        MobileDefense(String owner, BlockPos position, int range) {
            this.owner = owner;
            this.position = position;
            this.range = range;
        }
    }

    private static final class Contact {
        final String first;
        final String second;
        final long tick;

        Contact(SimulationData.Site site, SimulationData.Asset opponent, long tick) {
            this.first = site.owner;
            this.second = opponent.owner;
            this.tick = tick;
        }
    }
}
