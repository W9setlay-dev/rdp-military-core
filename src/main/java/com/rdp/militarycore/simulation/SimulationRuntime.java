package com.rdp.militarycore.simulation;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.faction.FactionIds;
import com.rdp.militarycore.ai.squad.SquadRecord;
import com.rdp.militarycore.ai.actor.ActorLoss;
import com.rdp.militarycore.claims.SiteAction;
import com.rdp.militarycore.claims.ClaimRegistry;
import com.rdp.militarycore.ai.actor.ActorTaskArbiter;
import com.rdp.militarycore.ai.actor.FactionActorRecord;
import com.rdp.militarycore.ai.actor.RoutineSchedule;
import com.rdp.militarycore.ai.config.AiDirectorConfig;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingSetAttackTargetEvent;
import com.rdp.militarycore.ai.actor.SpawnProvenance;
import com.rdp.militarycore.ai.adapters.NativeActorProviders;
import com.rdp.militarycore.ai.adapters.ProviderArchive;
import com.rdp.militarycore.config.V2ConfigLoader;
import com.rdp.militarycore.integration.AviationExecution;
import com.rdp.militarycore.integration.StructurePlacementBridge;
import com.rdp.militarycore.integration.McHeliVehicleProvider;
import com.rdp.militarycore.integration.McHeliRelocation;
import com.rdp.militarycore.integration.RegisteredSites;
import com.rdp.militarycore.integration.CivilizationPhaseBridge;
import com.rdp.militarycore.events.CivilizationPhaseAdvanceEvent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.EntityDamageSourceIndirect;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.Queue;
import java.util.stream.Collectors;
import net.minecraft.entity.EntityList;
import net.minecraft.util.ResourceLocation;

/** Owns one simulation store for a server session, including all dimensions. */
public final class SimulationRuntime {
    public static final String DEPLOYMENT_REVISION_TAG = "RdpDeploymentRevision";
    private static final Logger LOGGER = LogManager.getLogger("rdp_military_simulation");
    private final MinecraftServer server;
    private SimulationData data;
    private MilitaryResourceData legacyResources;
    private boolean resourceImportPending;
    private final V2ConfigLoader config;
    private final ActorTaskArbiter actorTasks = new ActorTaskArbiter();
    private final DecisionDirector decisions = new DecisionDirector(this);
    private final WarDirector war;
    private AiDirectorConfig aiConfig;
    private final StructurePlacementBridge placement;
    private final RegisteredSites registeredSites;
    private final CivilizationPhaseBridge civilization = new CivilizationPhaseBridge();
    private final Map<UUID, Entity> loadedAssets = new HashMap<>();
    private final Map<UUID, Entity> loadedAircraft = new LinkedHashMap<>();
    private final Map<UUID, Entity> pendingJoins = new LinkedHashMap<>();
    private final Map<UUID, Integer> absences = new LinkedHashMap<>();
    private final Map<UUID, Integer> deaths = new LinkedHashMap<>();
    private final Map<UUID, PendingDeath> pendingDeaths = new LinkedHashMap<>();
    private final Map<UUID, ActorLoss> actorLosses = new HashMap<>();
    private final Map<UUID, AviationExecution> relocationOrders = new HashMap<>();
    private boolean aviationStopping;
    private final ExecutorService writer = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "Military snapshot writer");
        thread.setDaemon(true);
        return thread;
    });
    private final NativeActorProviders actorProviders = new NativeActorProviders(writer);
    private final CompletableFuture<Boolean> repairProvider;
    private final Queue<Runnable> acknowledgments = new ConcurrentLinkedQueue<>();

    public SimulationRuntime(MinecraftServer server, V2ConfigLoader config, java.nio.file.Path aiConfigPath) {
        this.server = server;
        this.config = config;
        placement = new StructurePlacementBridge();
        registeredSites = new RegisteredSites(this, aiConfigPath.getParent());
        war = new WarDirector(this, aiConfigPath.getParent().resolve("warfare.json"));
        java.nio.file.Path rewriter = ProviderArchive.sourceOf("rdpchunkrewriter");
        // Repairs reconcile known job IDs. Placement discovery verifies its separate receipt API.
        repairProvider = CompletableFuture.supplyAsync(() -> ProviderArchive.matchesAny(rewriter,
                "0012990e0a9f27059012259718005cf3328af68cf4599a3f1f728421a5a2317d",
                "433dfb684563b633b99d935b53e7c6758e491610e351804fa04bc1ed4e362b91"), writer);
    }

    public WarDirector war() {
        return war;
    }

    public void publishAiConfig(AiDirectorConfig candidate) {
        requireServerThread();
        aiConfig = candidate;
    }

    public boolean isRepairProviderVerified() {
        return repairProvider.getNow(false);
    }

    public boolean hasRoutineRole(String role) {
        return aiConfig != null && aiConfig.roles.containsKey(role);
    }

    public String aiConfigStatus() {
        return aiConfig == null ? "AI config unavailable" : "AI config revision " + aiConfig.revision;
    }

    public String actorTaskStatus(UUID id) {
        return actorTasks.status(id);
    }

    public boolean isVerifiedCustomNpc(Entity entity) {
        requireServerThread();
        return actorProviders.isVerifiedCustomNpc(entity);
    }

    public boolean hasAuthorizedCombatTarget(UUID actor, Entity target) {
        requireServerThread();
        return decisions.isAuthorizedTarget(actor, target);
    }

    public String customNpcMobilityStatus(UUID id) {
        requireServerThread();
        requireCustomNpcAsset(id);
        EntityLiving entity = loadedActor(id);
        if (entity == null) return "CustomNPC is unloaded; mobility is saved with its NPC data";
        if (!actorProviders.isVerifiedCustomNpc(entity)) {
            throw new IllegalStateException("CustomNPC provider fingerprint is not verified");
        }
        return actorProviders.mobilityStatus(entity);
    }

    public String setCustomNpcJetpackFlight(UUID id, boolean enabled) {
        requireServerThread();
        SimulationData.Asset asset = requireCustomNpcAsset(id);
        EntityLiving entity = loadedActor(id);
        if (entity == null) throw new IllegalArgumentException("CustomNPC actor must be loaded");
        if (!actorProviders.isVerifiedCustomNpc(entity)) {
            throw new IllegalStateException("CustomNPC provider fingerprint is not verified");
        }
        if (enabled) {
            SimulationData.Site site = data.getSite(asset.siteId);
            if (site == null || !data.canUseSite(site.id) || !asset.owner.equals(site.owner)
                    || entity.dimension != asset.dimension || !site.bounds.contains(entity.getPosition())) {
                throw new IllegalArgumentException("Jetpack flight requires the actor inside its operating home site");
            }
        }
        actorTasks.navigationChanged(entity);
        return actorProviders.setJetpackFlight(entity, enabled);
    }

    private SimulationData.Asset requireCustomNpcAsset(UUID id) {
        SimulationData.Asset asset = data.getAsset(id);
        if (asset == null || data.getActor(id) == null || asset.status == SimulationData.AssetState.RETIRED
                || !"customnpcs:customnpc".equals(asset.registryId)) {
            throw new IllegalArgumentException("Mobility requires an enrolled CustomNPC actor");
        }
        return asset;
    }

    public java.util.List<String> factionCapacity(String faction) {
        requireServerThread();
        String id = FactionIds.campaignOwnerForMilitary(faction);
        if (!id.startsWith("rdp:") || config.current() == null || !config.current().factions.containsKey(id.substring(4))) {
            throw new IllegalArgumentException("Unknown configured faction " + faction);
        }
        return FactionCapacity.inspect(data, id, server.getWorld(0).getTotalWorldTime(),
                actor -> loadedActor(actor) != null, this::checkpointServiceReady);
    }

    public List<String> siteReadiness(UUID siteId) {
        requireServerThread();
        SimulationData.Site site = data.getSite(siteId);
        if (site == null) throw new IllegalArgumentException("Unknown registered site");
        com.rdp.militarycore.config.ConfigSnapshot profile = config.current();
        List<String> rows = SiteReadiness.inspect(data, site, profile == null ? null : profile.facilities.get(site.archetype),
                server.getWorld(0).getTotalWorldTime(), id -> loadedActor(id) != null,
                id -> NativeActorProviders.hasCallOfTheHive(loadedAssets.get(id)), this::equipmentReadiness,
                resource -> {
                    if (data.hasResourceSnapshot()) return data.resourceAccount(siteId, resource);
                    return legacyResources != null && legacyResources.isReadable()
                            ? legacyResources.getAccount(siteId, resource) : null;
                });
        if (data.getCheckpoint(siteId) != null) {
            rows.add("Checkpoint relay " + (checkpointServiceReady(siteId) ? "OPERATIONAL"
                    : "SUSPENDED or unconfirmed in the loaded world"));
        }
        WorldServer world = checkpointWorld(site.bounds.dimension);
        rows.addAll(registeredSites.nativeIndustrialReadiness(world, site));
        String defenseHold = registeredSites.defenseHold(site, world);
        rows.add("WarTech defense " + (site.defenseArmed && defenseHold == null ? "ARMED" : "WARNINGS ONLY")
                + (defenseHold == null ? ": operational launcher and linked radar" : ": " + defenseHold));
        String ballisticHold = registeredSites.ballisticDefenseHold(site, world);
        rows.add("HBMCE defense " + (site.defenseArmed && ballisticHold == null ? "ARMED" : "WARNINGS ONLY")
                + (ballisticHold == null ? ": operational radar and loaded ABM pad" : ": " + ballisticHold));
        return rows;
    }

    private String equipmentReadiness(UUID id) {
        SimulationData.VehicleOrderRecord order = data.getVehicleOrder(id);
        if (order != null && order.state == SimulationData.VehicleOrderState.RECONCILE_NEEDED) {
            return "SUSPENDED vehicle order requires reconciliation";
        }
        if (order != null && (order.state == SimulationData.VehicleOrderState.RESERVED
                || order.state == SimulationData.VehicleOrderState.DISPATCHED
                || order.state == SimulationData.VehicleOrderState.RETURNING)) return "RESTRICTED committed";
        Entity entity = loadedAssets.get(id);
        if (!isPresent(entity) || entity.isDead) return "UNKNOWN native entity unconfirmed";
        if (!net.minecraftforge.fml.common.Loader.isModLoaded("mcheli")) return "UNKNOWN native provider unverified";
        return McHeliVehicleProvider.readiness(entity);
    }

    public static java.util.List<String> serviceTypeNames() {
        return java.util.Arrays.stream(ServiceRequest.Type.values()).map(Enum::name)
                .collect(java.util.stream.Collectors.toList());
    }

    public CompletableFuture<OperationRecord> requestService(UUID request, UUID site, String type, String objective) {
        requireServerThread();
        if (config.current() == null) throw new IllegalArgumentException("Load a valid faction configuration first");
        long now = server.getWorld(0).getTotalWorldTime();
        ServiceRequest.Type category = ServiceRequest.Type.valueOf(type.toUpperCase(java.util.Locale.ROOT));
        return submit(() -> data.requestService(request, site, category, objective, config.current().revision, now));
    }

    public CompletableFuture<Boolean> linkService(UUID operation, UUID provider) {
        requireServerThread();
        long now = server.getWorld(0).getTotalWorldTime();
        return submit(() -> data.linkService(operation, provider, now));
    }

    public CompletableFuture<Boolean> cancelService(UUID operation) {
        requireServerThread();
        long now = server.getWorld(0).getTotalWorldTime();
        return submit(() -> data.cancelService(operation, now));
    }

    public String describeService(UUID operation) {
        requireServerThread();
        OperationRecord row = data.requireService(operation);
        ServiceRequest request = row.service;
        return "Service " + row.id + " request " + row.sourceId + " " + request.type + " " + row.phase
                + " " + row.reason + " site " + row.site + " owner " + request.faction + " objective "
                + request.objective + " deadline " + row.deadline
                + (request.providerOperation == null ? "" : " provider operation " + request.providerOperation);
    }

    public SimulationData data() {
        requireServerThread();
        return data;
    }

    public boolean resourceWritePending() {
        requireServerThread();
        return resourceImportPending || data.hasResourceSnapshot() && data.isWritePending();
    }

    private MilitaryResourceData legacyResources() {
        if (legacyResources == null || !legacyResources.isReadable()) {
            throw new IllegalStateException("Military resource data is unavailable or requires recovery");
        }
        return legacyResources;
    }

    public CompletableFuture<MilitaryResourceData.RegistrationResult> registerResourceAccount(UUID site,
            String resource, long reserve, long capacity, long perInterval, long interval, long now) {
        requireServerThread();
        if (resourceWritePending()) {
            throw new IllegalStateException("Military resource write is pending");
        }
        if (data.hasResourceSnapshot()) {
            return submit(() -> data.registerResourceAccount(site, resource, reserve, capacity,
                    perInterval, interval, now));
        }
        return CompletableFuture.completedFuture(legacyResources().registerAccount(site, resource, reserve,
                capacity, perInterval, interval, now, data));
    }

    public String resourceMigrationStatus() {
        requireServerThread();
        if (data.hasResourceSnapshot()) return "The resource ledger is already in the Military snapshot.";
        MilitaryResourceData legacy = legacyResources();
        return "Migration will import " + legacy.accountCount() + " strategic resource accounts and "
                + legacy.transactionCount() + " receipts. The original world resource file is retained.";
    }

    public CompletableFuture<Boolean> migrateResourceLedger() {
        requireServerThread();
        if (data.hasResourceSnapshot()) return CompletableFuture.completedFuture(false);
        if (resourceImportPending) throw new IllegalStateException("Resource ledger import already pending");
        MilitaryResourceData legacy = legacyResources();
        resourceImportPending = true;
        return submit(() -> data.importResourceLedger(legacy)).whenComplete((applied, failure) ->
                resourceImportPending = false);
    }

    /** Every overlapping territorial claimant must permit the defending faction. */
    public boolean permitsDefenseTerritory(WorldServer world, BlockPos position, String defender) {
        requireServerThread();
        if (!belongsToServer(world) || !isLoaded() || data.requiresMigration() || data.getReadError() != null) return false;
        return TerritoryRegistry.get(world).allowsAirspace(world.provider.getDimension(), position,
                owner -> owner.equals(defender) || FactionCore.INSTANCE != null
                        && FactionCore.INSTANCE.getRelation(defender, owner)
                        == com.rdp.militarycore.faction.FactionRelation.ALLIED);
    }
    public String territoryOwner(WorldServer world, BlockPos position) {
        requireServerThread();
        return TerritoryRegistry.get(world).ownerAt(world, position);
    }

    /** Checks registered sites and both claim registries against a single allowed faction in loaded data. */
    public boolean permitsClaimFootprint(WorldServer world, SiteBounds bounds, String allowedOwner) {
        requireServerThread();
        if (!belongsToServer(world) || data == null || data.getReadError() != null || data.requiresMigration()
                || bounds.dimension != world.provider.getDimension()) return false;
        return !ClaimRegistry.get(world).intersectsForeignClaim(bounds, allowedOwner)
                && !TerritoryRegistry.get(world).intersectsForeignClaim(bounds, allowedOwner)
                && data.getSites().stream().noneMatch(site -> site.bounds.overlaps(bounds)
                        && !Objects.equals(allowedOwner, site.owner));
    }

    public boolean isLoaded() {
        return data != null;
    }

    public boolean isWritePending() {
        return data != null && data.isWritePending();
    }

    public <T> CompletableFuture<T> submit(SimulationData.Mutation<T> mutation) {
        requireServerThread();
        return data.submit(mutation, writer, acknowledgments::add);
    }

    public void publishCivilizationPhaseAdvance(CivilizationPhaseAdvanceEvent event) {
        requireServerThread();
        FactionCore.INSTANCE.getEventBus().post(event);
    }

    public CompletableFuture<Boolean> applyMigration() {
        requireServerThread();
        return data.submitMigration(writer, acknowledgments::add);
    }

    public void stop() {
        aviationStopping = true;
        relocationOrders.values().forEach(AviationExecution::release);
        relocationOrders.clear();
        writer.shutdown();
        try {
            if (!writer.awaitTermination(15, java.util.concurrent.TimeUnit.SECONDS)) {
                LOGGER.error("Military snapshot writer did not finish within shutdown budget");
                return;
            }
            publishAcknowledgments();
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
        }
    }

    private void publishAcknowledgments() {
        Runnable command;
        while ((command = acknowledgments.poll()) != null) command.run();
    }

    public CompletableFuture<Boolean> bindLoadedAsset(Entity entity, UUID site, String role, UUID operator) {
        requireServerThread();
        ResourceLocation type = EntityList.getKey(entity);
        if (!belongsToServer(entity.world) || !isPresent(entity) || entity.isDead || type == null) {
            throw new IllegalArgumentException("Entity must be a live registered instance in the server UUID map");
        }
        UUID id = entity.getUniqueID();
        int dimension = entity.dimension;
        verifyDeployment(entity);
        CompletableFuture<Boolean> receipt = submit(
                () -> data.bindAsset(id, site, dimension, type.toString(), role, operator));
        receipt.thenAccept(bound -> {
            if (!bound) return;
            if (entity.isDead) {
                deaths.put(id, dimension);
            } else if (isPresent(entity)) {
                pendingJoins.putIfAbsent(id, entity);
            } else {
                absences.put(id, dimension);
            }
        });
        return receipt;
    }

    public CompletableFuture<Boolean> enrollLoadedAircraft(Entity entity, UUID siteId, String role, UUID operator) {
        requireServerThread();
        SimulationData.Site site = data.getSite(siteId);
        ResourceLocation type = EntityList.getKey(entity);
        if (!belongsToServer(entity.world) || !isPresent(entity) || entity.isDead || type == null
                || site == null || !site.bounds.contains(entity.getPosition())) {
            throw new IllegalArgumentException("Choose a live registered McHeli vehicle inside an operating site");
        }
        String hash = McHeliVehicleProvider.verifiedHash(entity);
        if (hash == null) {
            throw new IllegalArgumentException("McHeli vehicle class or provider archive is not verified");
        }
        UUID id = entity.getUniqueID();
        int dimension = entity.dimension;
        verifyDeployment(entity);
        AircraftProfile profile = McHeliVehicleProvider.aircraftProfile(entity);
        CompletableFuture<Boolean> receipt = submit(() -> data.bindVehicleAsset(id, siteId, dimension,
                type.toString(), role, operator, McHeliVehicleProvider.PROVIDER_CLASS, hash, profile));
        receipt.thenAccept(bound -> {
            if (!bound) return;
            if (entity.isDead) {
                deaths.put(id, dimension);
            } else if (isPresent(entity)) {
                pendingJoins.putIfAbsent(id, entity);
            } else {
                absences.put(id, dimension);
            }
        });
        return receipt;
    }

    public CompletableFuture<OperationRecord> requestAviationRelocation(
            UUID request, UUID aircraft, UUID pilot, UUID destination, String originBase, String originParking,
            String originTaxi, String destinationBase, String destinationParking, String destinationTaxi, int cruiseY,
            Map<Integer, UUID> passengers) {
        requireServerThread();
        OperationRecord prior = data.aviationRelocationForRequest(request);
        if (prior != null) {
            AviationRelocation flight = prior.aviation;
            if (!flight.aircraft.equals(aircraft) || !flight.pilot.equals(pilot)
                    || !flight.destination.equals(destination) || flight.cruiseY != cruiseY
                    || !flight.passengers.equals(passengers) || !flight.takeoff.base.equals(originBase) || !flight.takeoff.marker.equals(originParking)
                    || !flight.takeoff.route.equals(originTaxi) || !flight.landing.base.equals(destinationBase)
                    || !flight.landing.marker.equals(destinationParking) || !flight.landing.route.equals(destinationTaxi)) {
                throw new IllegalArgumentException("Aviation request UUID belongs to a different route or crew");
            }
            return CompletableFuture.completedFuture(prior);
        }
        AviationRelocation flight = previewAviationRelocation(aircraft, pilot, destination, originBase,
                originParking, originTaxi, destinationBase, destinationParking, destinationTaxi, cruiseY, passengers);
        long now = server.getWorld(0).getTotalWorldTime();
        return submit(() -> data.reserveAviationRelocation(request, flight, now, now + 4800));
    }

    public AviationRelocation previewAviationRelocation(
            UUID aircraft, UUID pilot, UUID destination, String originBase, String originParking,
            String originTaxi, String destinationBase, String destinationParking, String destinationTaxi, int cruiseY,
            Map<Integer, UUID> passengers) {
        requireServerThread();
        SimulationData.Asset asset = data.getAsset(aircraft);
        SimulationData.VehicleOrderRecord vehicle = data.getVehicleOrder(aircraft);
        Entity entity = loadedAssets.get(aircraft);
        Entity crew = loadedAssets.get(pilot);
        if (vehicle != null && vehicle.aircraft != null
                && vehicle.aircraft.category == AircraftProfile.Category.NAVAL) {
            throw new IllegalArgumentException("Naval assets cannot use aviation relocation");
        }
        if (asset == null || vehicle == null || vehicle.aircraft == null || entity == null
                || !isPresent(entity) || crew == null || !isPresent(crew)
                || !aviationProviderMatches(entity, vehicle)) {
            throw new IllegalArgumentException("Choose a loaded, verified enrolled aircraft and pilot");
        }
        WorldServer world = (WorldServer) entity.world;
        SimulationData.Site home = data.getSite(asset.siteId);
        SimulationData.Site arrival = data.getSite(destination);
        AviationRelocation flight = new AviationRelocation(aircraft, pilot, destination, cruiseY,
                McHeliRelocation.facility(world, home, vehicle.aircraft.category, originBase, originParking, originTaxi),
                McHeliRelocation.facility(world, arrival, vehicle.aircraft.category,
                        destinationBase, destinationParking, destinationTaxi), passengers);
        McHeliRelocation.checkDeparture(entity, flight, home, arrival);
        return flight;
    }

    public String registerAviationMarker(UUID siteId, BlockPos pos) {
        requireServerThread();
        SimulationData.Site site = data.getSite(siteId);
        if (site == null || data.aviationAvailability(siteId, site.owner) != SimulationData.AviationAvailability.AVAILABLE
                || !net.minecraftforge.fml.common.Loader.isModLoaded("mcheli") || !McHeliVehicleProvider.isVerified()) {
            throw new IllegalArgumentException("Choose a registered operating site with a verified McHeli provider");
        }
        WorldServer world = checkpointWorld(site.bounds.dimension);
        if (world == null) throw new IllegalArgumentException("Aviation facility dimension is unloaded");
        return McHeliRelocation.registerFacilityMarker(world, site, pos);
    }

    public String aviationStatus(UUID operationId) {
        requireServerThread();
        OperationRecord operation = data.getOperation(operationId);
        if (operation == null || operation.aviation == null) return "Unknown aviation operation " + operationId;
        AviationRelocation flight = operation.aviation;
        return operationId + " " + operation.phase + " " + flight.leg + " " + operation.reason
                + " aircraft=" + flight.aircraft + " pilot=" + flight.pilot
                + (flight.passengers.isEmpty() ? "" : " passengers=" + flight.passengers)
                + " origin=" + operation.site
                + " destination=" + flight.destination + " movementOwner="
                + (relocationOrders.containsKey(operationId)
                ? "CORE_WINGMAN native=" + relocationOrders.get(operationId).flightState() : "UNASSIGNED");
    }

    public CompletableFuture<Boolean> cancelAviationRelocation(UUID id) {
        requireServerThread();
        long now = server.getWorld(0).getTotalWorldTime();
        return submit(() -> data.finishAviationRelocation(id, false, now, "flight_cancelled"));
    }

    public CompletableFuture<Boolean> reconcileAviationAtOrigin(UUID operationId) {
        requireServerThread();
        OperationRecord operation = data.getOperation(operationId);
        if (operation == null || operation.aviation == null || !operation.phase.isTerminal()) {
            throw new IllegalArgumentException("Select a closed aviation operation");
        }
        UUID id = operation.aviation.aircraft;
        SimulationData.VehicleOrderRecord vehicle = data.getVehicleOrder(id);
        Entity entity = loadedAssets.get(id);
        if (vehicle == null || !isPresent(entity) || !aviationProviderMatches(entity, vehicle)
                || !data.serviceAvailable(operation.site)) {
            throw new IllegalArgumentException("Select the same live aircraft at an operating origin");
        }
        McHeliRelocation.verifyOriginRecovery(entity, operation.aviation, data.getSite(operation.site));
        return submit(() -> data.reconcileAviationAtOrigin(operationId));
    }

    private static boolean aviationProviderMatches(Entity entity, SimulationData.VehicleOrderRecord vehicle) {
        if (!net.minecraftforge.fml.common.Loader.isModLoaded("mcheli")
                || !vehicle.providerClass.equals(McHeliVehicleProvider.PROVIDER_CLASS)
                || !vehicle.providerSha256.equals(McHeliVehicleProvider.verifiedHash(entity))) return false;
        AircraftProfile profile = McHeliVehicleProvider.aircraftProfile(entity);
        return profile != null && vehicle.aircraft.sameDefinition(profile);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onAircraftPilotMount(net.minecraftforge.event.entity.EntityMountEvent event) {
        if (!event.isMounting() || event.isCanceled() || !(event.getEntityMounting() instanceof EntityPlayer)
                || !belongsToServer(event.getWorldObj()) || !net.minecraftforge.fml.common.Loader.isModLoaded("mcheli")) {
            return;
        }
        Entity mount = event.getEntityBeingMounted();
        if (mount == null) return;
        com.rdp.militarycore.integration.McHeliAir.relinquishToPlayer(mount);
        relocationOrders.values().forEach(order -> order.relinquishToPlayer(mount));
    }

    private void tickAviation(long now) {
        relocationOrders.entrySet().removeIf(row -> {
            OperationRecord operation = data.getOperation(row.getKey());
            if (operation != null && !operation.phase.isTerminal()) return false;
            row.getValue().release();
            return true;
        });
        if (aviationStopping) return;
        boolean providerLoaded = net.minecraftforge.fml.common.Loader.isModLoaded("mcheli");
        for (OperationRecord operation : data.activeAviationRelocations()) {
            if (providerLoaded) {
                tickAviationOperation(operation, now);
            } else {
                concludeAviation(operation, null, now, "flight_provider_unavailable");
            }
        }
    }

    private void tickAviationOperation(OperationRecord operation, long now) {
        AviationRelocation flight = operation.aviation;
        Entity aircraft = loadedAssets.get(flight.aircraft);
        AviationExecution active = relocationOrders.get(operation.id);
        if (now >= operation.deadline) {
            concludeAviation(operation, active, now, "flight_deadline");
            return;
        }
        if (!data.flightFacilitiesAvailable(operation)) {
            concludeAviation(operation, active, now, "facility_unavailable");
            return;
        }
        if (operation.phase == OperationRecord.Phase.RESERVED) {
            if (data.isWritePending() || !isPresent(aircraft) || !isPresent(loadedAssets.get(flight.pilot))) return;
            try {
                validateAviationDeparture(operation, aircraft);
            } catch (IllegalArgumentException failure) {
                concludeAviation(operation, active, now, "departure_unavailable");
                return;
            }
            submit(() -> data.prepareAviationDispatch(operation.id, now)).thenAccept(prepared -> {
                if (!prepared || aviationStopping) return;
                long observedAt = server.getWorld(0).getTotalWorldTime();
                if (observedAt >= operation.deadline) {
                    submit(() -> data.abortUndispatchedAviation(operation.id, observedAt, "flight_deadline"));
                    return;
                }
                try {
                    validateAviationDeparture(operation, aircraft);
                    AviationExecution nativeOrder = McHeliRelocation.start(aircraft, flight, observedAt);
                    if (nativeOrder != null) {
                        relocationOrders.put(operation.id, nativeOrder);
                        return;
                    }
                } catch (IllegalArgumentException changed) {
                    LOGGER.debug("Departure for aviation operation {} changed during admission", operation.id, changed);
                }
                submit(() -> data.abortUndispatchedAviation(operation.id, observedAt,
                        "departure_changed_before_dispatch"));
            });
            return;
        }
        if (active == null) {
            if (operation.phase == OperationRecord.Phase.ACTIVE && flight.leg == AviationRelocation.Leg.PARKED) {
                reconcileParkedAviation(operation, aircraft, now);
                return;
            }
            concludeAviation(operation, null, now, "native_execution_unverified");
            return;
        }
        String failure = active.observe(isPresent(aircraft) ? aircraft : null, now, data.getSite(flight.destination));
        if (failure != null) {
            concludeAviation(operation, active, now, failure);
            return;
        }
        if (data.isWritePending()) return;
        if (operation.phase == OperationRecord.Phase.MATERIALIZING) {
            submit(() -> data.confirmAviationDispatch(operation.id, now));
            return;
        }
        if (flight.leg.ordinal() < active.observed().ordinal()) {
            AviationRelocation.Leg next = AviationRelocation.Leg.values()[flight.leg.ordinal() + 1];
            submit(() -> data.observeAviationLeg(operation.id, flight.leg, next, now));
        } else if (flight.leg == AviationRelocation.Leg.PARKED) {
            submit(() -> data.finishAviationRelocation(operation.id, true, now, "flight_parked"));
        }
    }

    private void reconcileParkedAviation(OperationRecord operation, Entity aircraft, long now) {
        if (data.isWritePending() || !isPresent(aircraft)) return;
        AviationRelocation flight = operation.aviation;
        List<Entity> passengers = flight.passengers.values().stream().map(loadedAssets::get)
                .collect(Collectors.toList());
        if (!isPresent(loadedAssets.get(flight.pilot))
                || passengers.stream().anyMatch(passenger -> !isPresent(passenger))) return;
        SimulationData.VehicleOrderRecord vehicle = data.getVehicleOrder(flight.aircraft);
        if (vehicle != null && aviationProviderMatches(aircraft, vehicle)
                && McHeliRelocation.parkedArrivalAfterRestart(aircraft, flight, data.getSite(flight.destination), passengers)) {
            submit(() -> data.finishAviationRelocation(operation.id, true, now, "flight_parked"));
        } else {
            concludeAviation(operation, null, now, "parked_arrival_reconciliation_failed");
        }
    }

    private void validateAviationDeparture(OperationRecord operation, Entity aircraft) {
        AviationRelocation flight = operation.aviation;
        SimulationData.VehicleOrderRecord vehicle = data.getVehicleOrder(flight.aircraft);
        if (vehicle == null || !isPresent(aircraft) || !aviationProviderMatches(aircraft, vehicle)
                || !isPresent(loadedAssets.get(flight.pilot))
                || flight.passengers.values().stream().anyMatch(id -> !isPresent(loadedAssets.get(id)))
                || !data.flightFacilitiesAvailable(operation)) {
            throw new IllegalArgumentException("Aircraft, crew or facility unavailable");
        }
        McHeliRelocation.checkDeparture(aircraft, flight, data.getSite(operation.site),
                data.getSite(flight.destination));
    }

    private void concludeAviation(OperationRecord operation, AviationExecution active, long now, String reason) {
        if (active != null && !data.isWritePending()) {
            LOGGER.info("Aviation operation {} stopped with {}. {}", operation.id, reason, active.flightState());
        }
        if (active != null) active.stop(reason);
        if (!data.isWritePending()) {
            submit(() -> data.finishAviationRelocation(operation.id, false, now, reason));
        }
    }

    public String vehicleStatus(UUID id) {
        requireServerThread();
        SimulationData.Asset asset = data.getAsset(id);
        SimulationData.VehicleOrderRecord order = data.getVehicleOrder(id);
        if (asset == null || order == null) {
            return asset == null ? "No Military vehicle record for " + id
                    : "Entity is not enrolled as a McHeli vehicle";
        }
        Entity entity = loadedAssets.get(id);
        boolean loaded = entity != null && isPresent(entity) && !entity.isDead;
        boolean providerMatches = loaded && order.providerClass.equals(McHeliVehicleProvider.PROVIDER_CLASS)
                && order.providerSha256.equals(McHeliVehicleProvider.verifiedHash(entity));
        return id + " " + asset.registryId + " " + asset.owner + " " + asset.role + " "
                + asset.status + " order=" + order.state + " dimension=" + asset.dimension
                + " loaded=" + loaded + " provider=" + order.providerClass + " sha256=" + order.providerSha256
                + " current=" + (!loaded ? "unloaded" : providerMatches ? "verified" : "mismatch")
                + (order.aircraft == null ? "" : " nativeProfile=" + order.aircraft.describe())
                + (providerMatches ? com.rdp.militarycore.integration.McHeliGround.status(entity) : "");
    }

    public String actorProviderStatus() {
        return actorProviders.describe();
    }

    public CompletableFuture<UUID> enrollLoadedActor(Entity entity, UUID siteId, String faction,
                                                    String role, UUID operator) {
        requireServerThread();
        SimulationData.Site site = data.getSite(siteId);
        ResourceLocation type = EntityList.getKey(entity);
        if (!belongsToServer(entity.world) || !isPresent(entity) || entity.isDead || type == null
                || site == null || !site.bounds.contains(entity.getPosition())) {
            throw new IllegalArgumentException("Choose a live registered native actor inside the site");
        }
        String hash = actorProviders.verifiedHash(entity);
        if (hash == null) throw new IllegalArgumentException("Native actor provider is unavailable or unverified");
        actorProviders.checkGarrisonEnrollment(entity, faction, operator);
        return enrollActor(entity, siteId, faction, role, UUID.randomUUID(), operator, hash, null);
    }

    public CompletableFuture<UUID> enrollRosterActor(Entity entity, UUID siteId, String faction,
                                                    String role, UUID receiptId, UUID operator, RoutineSchedule schedule) {
        String hash = actorProviders.verifiedHash(entity);
        if (hash == null || !isPresent(entity) || entity.isDead || !belongsToServer(entity.world)) {
            throw new IllegalArgumentException("Native roster actor is not verified in the world");
        }
        return enrollActor(entity, siteId, faction, role, receiptId, operator, hash, schedule);
    }

    private CompletableFuture<UUID> enrollActor(Entity entity, UUID siteId, String faction,
                                               String role, UUID receiptId, UUID operator, String hash,
                                               RoutineSchedule schedule) {
        UUID id = entity.getUniqueID();
        int dimension = entity.dimension;
        ResourceLocation type = EntityList.getKey(entity);
        if (type == null) throw new IllegalArgumentException("Unregistered roster entity");
        verifyDeployment(entity);
        com.rdp.militarycore.integration.StationedDefenseCrew.bind(entity, siteId, faction, role);
        SpawnProvenance provenance = new SpawnProvenance(receiptId, operator, entity.getClass().getName(), hash);
        CompletableFuture<UUID> receipt = submit(
                () -> data.enrollActor(id, siteId, dimension, type.toString(), faction, role, provenance, schedule));
        receipt.thenAccept(ignored -> {
            com.rdp.militarycore.integration.GroundTurretDeployment.bindActor(entity, faction);
            if (entity.isDead) deaths.put(id, dimension);
            else if (isPresent(entity)) pendingJoins.putIfAbsent(id, entity);
            else absences.put(id, dimension);
        });
        return receipt;
    }

    private void verifyDeployment(Entity entity) {
        SimulationData.Asset existing = data.getAsset(entity.getUniqueID());
        if (existing != null && existing.deploymentRevision != null && !existing.deploymentRevision.equals(
                entity.getEntityData().getUniqueId(DEPLOYMENT_REVISION_TAG))) {
            throw new IllegalArgumentException("Loaded entity does not match the pending deployment receipt");
        }
    }

    public boolean isActorLoaded(UUID id) {
        Entity entity = loadedAssets.get(id);
        return entity != null && isPresent(entity) && !entity.isDead;
    }

    public boolean hasActiveActorsAtSite(UUID siteId) {
        requireServerThread();
        SimulationData.Site site = data == null ? null : data.getSite(Objects.requireNonNull(siteId, "siteId"));
        if (site == null || !data.canUseSite(site.id)) return false;
        for (UUID assetId : loadedAssets.keySet()) {
            SimulationData.Asset asset = data.getAsset(assetId);
            if (asset == null) continue;
            if (!site.id.equals(asset.siteId) || !site.owner.equals(asset.owner)
                    || asset.dimension != site.bounds.dimension || asset.status != SimulationData.AssetState.ACTIVE
                    || data.getActor(asset.id) == null) {
                continue;
            }
            EntityLiving actor = loadedActor(asset.id);
            if (actor != null && actor.dimension == site.bounds.dimension
                    && site.bounds.contains(actor.getPosition())) return true;
        }
        return false;
    }

    public SimulationData.Asset activeAsset(Entity entity) {
        requireServerThread();
        if (data == null || !isPresent(entity) || loadedAssets.get(entity.getUniqueID()) != entity) return null;
        SimulationData.Asset asset = data.getAsset(entity.getUniqueID());
        return asset != null && asset.status == SimulationData.AssetState.ACTIVE ? asset : null;
    }

    public boolean observedAssetDestruction(WorldServer world, UUID id) {
        requireServerThread();
        Entity entity = loadedAssets.get(id);
        return entity != null && entity.world == world && entity.isDead;
    }

    EntityLiving loadedActor(UUID id) {
        Entity entity = loadedAssets.get(id);
        return entity instanceof EntityLiving && !entity.isDead && activeAsset(entity) != null
                && data.getActor(id) != null
                && data.getActor(id).provenance.providerSha256.equals(actorProviders.verifiedHash(entity))
                ? (EntityLiving) entity : null;
    }

    WorldServer checkpointWorld(int dimension) {
        WorldServer world = net.minecraftforge.common.DimensionManager.getWorld(dimension);
        return world != null && belongsToServer(world) ? world : null;
    }

    public CompletableFuture<Boolean> stageCheckpoint(UUID site, UUID defender, UUID challenger,
                                                       BlockPos objective, BlockPos relay,
                                                       BlockPos defensePost, BlockPos challengePost) {
        return stageCheckpoint(site, defender, challenger, objective, relay, defensePost, challengePost, false);
    }

    public CompletableFuture<Boolean> stageCheckpoint(UUID site, UUID defender, UUID challenger,
                                                       BlockPos objective, BlockPos relay,
                                                       BlockPos defensePost, BlockPos challengePost,
                                                       boolean recurring) {
        CheckpointRecord record = previewCheckpoint(site, defender, challenger, objective, relay,
                defensePost, challengePost, recurring);
        return submit(() -> data.stageCheckpoint(record));
    }

    public CheckpointRecord previewCheckpoint(UUID site, UUID defender, UUID challenger, BlockPos objective,
                                               BlockPos relay, BlockPos defensePost, BlockPos challengePost,
                                               boolean recurring) {
        requireServerThread();
        SimulationData.Site location = data.getSite(site);
        if (location == null || aiConfig == null) throw new IllegalArgumentException("Unknown site or unavailable AI profile");
        WorldServer world = checkpointWorld(location.bounds.dimension);
        if (world == null || !location.bounds.contains(objective.down()) || !location.bounds.contains(relay)
                || !world.isBlockLoaded(objective.down(), false) || !world.isBlockLoaded(relay, false)
                || world.isAirBlock(objective.down()) || world.isAirBlock(relay)) {
            throw new IllegalArgumentException("Checkpoint requires loaded control and relay blocks inside the site");
        }
        return new CheckpointRecord(site, defender, challenger, location.bounds.dimension,
                objective, relay, defensePost, challengePost, DecisionDirector.blockId(world, objective.down()),
                DecisionDirector.blockId(world, relay), aiConfig.revision, checkpointTime(), recurring);
    }

    public CompletableFuture<Boolean> interruptTestCheckpoint(CheckpointRecord checkpoint) {
        requireServerThread();
        long now = checkpointTime();
        return submit(() -> data.advanceCheckpoint(checkpoint, CheckpointRecord.Phase.INTERRUPTED,
                now, "operator_stopped_test", "hold_at_home"));
    }

    public String checkpointStatus(CheckpointRecord checkpoint) {
        WorldServer world = checkpointWorld(checkpoint.dimension);
        return decisions.status(checkpoint) + " checkpoint-support="
                + (world != null && checkpointEngaging(world, checkpoint.site) ? "AUTHORIZED" : "HOLD");
    }

    long checkpointTime() {
        return server.getWorld(0).getTotalWorldTime();
    }

    String checkpointRevision() {
        return aiConfig == null ? null : aiConfig.revision;
    }

    public boolean checkpointEngaging(WorldServer world, UUID site) {
        return data != null && data.getReadError() == null && !data.requiresMigration()
                && belongsToServer(world) && server.isCallingFromMinecraftThread()
                && decisions.engagementAuthorized(data.getCheckpoint(site), world);
    }

    public boolean checkpointChallenger(WorldServer world, UUID site, Entity target) {
        return target.world == world && checkpointEngaging(world, site)
                && decisions.isChallengerAtCheckpoint(data.getCheckpoint(site), target);
    }

    public String checkpointBriefing(EntityPlayerMP player, BlockPos console) {
        if (data == null || player instanceof FakePlayer || player.isSpectator()) return null;
        WorldServer world = player.getServerWorld();
        SimulationData.Site site = data.findSite(world.provider.getDimension(), console);
        CheckpointRecord row = site == null ? null : data.getCheckpoint(site.id);
        if (row == null || !row.relay.equals(console) || player.getDistanceSqToCenter(console) > 36) return null;
        String denial = FactionCore.INSTANCE.getSiteAuthorization().denial(player, world, console, SiteAction.USE_NETWORK);
        if (denial != null) return denial;
        String owner = FactionIds.RDUC.equals(site.owner) ? "RDUC" : "rdp:chaos_insurgency".equals(site.owner)
                ? "Chaos Insurgency" : site.owner;
        return owner + " checkpoint relay online. " + (row.phase == CheckpointRecord.Phase.COMPLETE
                ? "Supply handover confirmed." : "Crossing services available.");
    }

    public boolean checkpointServiceReady(UUID site) {
        CheckpointRecord row = data.checkpointForService(site);
        if (row == null) return true;
        WorldServer world = checkpointWorld(row.dimension);
        return world != null && checkpointServiceReady(world, site);
    }

    public boolean checkpointServiceReady(WorldServer world, UUID site) {
        CheckpointRecord row = data.checkpointForService(site);
        if (row == null) return true;
        SquadRecord owner = data.getSquad(row.challenger);
        return owner != null && owner.faction.equals(data.getSite(site).owner) && DecisionDirector.serviceReady(world, row);
    }

    public boolean isCheckpointRelay(WorldServer world, BlockPos pos) {
        if (data == null || data.getReadError() != null) return false;
        SimulationData.Site site = data.findSite(world.provider.getDimension(), pos);
        CheckpointRecord row = site == null ? null : data.getCheckpoint(site.id);
        return row != null && row.relay.equals(pos);
    }

    public boolean deniesCheckpointTarget(EntityLivingBase actor, EntityLivingBase target) {
        return data != null && actor instanceof EntityLiving && belongsToServer(actor.world)
                && server.isCallingFromMinecraftThread() && decisions.deniesTarget(actor, target);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onCheckpointTarget(LivingSetAttackTargetEvent event) {
        EntityLivingBase actor = event.getEntityLiving();
        if (deniesCheckpointTarget(actor, event.getTarget())) {
            ((EntityLiving) actor).setAttackTarget(null);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onCheckpointAttack(LivingAttackEvent event) {
        if (data != null && belongsToServer(event.getEntityLiving().world) && server.isCallingFromMinecraftThread()
                && decisions.deniesImpact(event.getSource().getTrueSource(), event.getEntityLiving())) {
            event.setCanceled(true);
        }
    }

    public boolean permitsCheckpointGunfire(Entity victim, DamageSource shot) {
        return data != null && belongsToServer(victim.world) && server.isCallingFromMinecraftThread()
                && "techguns.damagesystem.TGDamageSource".equals(shot.getClass().getName())
                && verifiedActorHash(victim) != null
                && shot.getTrueSource() != null && verifiedActorHash(shot.getTrueSource()) != null
                && decisions.permitsCombat(shot.getTrueSource(), victim);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onCheckpointDamage(LivingDamageEvent event) {
        if (data != null && !event.isCanceled() && event.getAmount() > 0
                && "techguns.damagesystem.TGDamageSource".equals(event.getSource().getClass().getName())
                && belongsToServer(event.getEntityLiving().world)
                && server.isCallingFromMinecraftThread()) {
            decisions.observeDamage(event.getSource().getTrueSource(), event.getEntityLiving(),
                    server.getWorld(0).getTotalWorldTime());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onFactionAssetDamage(LivingDamageEvent event) {
        Entity source = event.getSource().getTrueSource();
        Entity victim = event.getEntityLiving();
        if (data == null || event.isCanceled() || event.getAmount() <= 0
                || !(source instanceof EntityPlayerMP) || source instanceof FakePlayer
                || source.world != victim.world || !belongsToServer(victim.world)
                || !server.isCallingFromMinecraftThread()) return;
        EntityPlayerMP player = (EntityPlayerMP) source;
        if (player.isSpectator() || player.capabilities.isCreativeMode) return;
        SimulationData.Asset asset = activeAsset(victim);
        FactionCore core = FactionCore.INSTANCE;
        if (asset == null || asset.owner == null || asset.siteId == null || core.getV3Profile() == null
                || !core.getV3Profile().sites.playerAccessIncidents) return;
        com.rdp.militarycore.config.V3Profile profile = core.getV3Profile();
        BlockPos position = victim.getPosition();
        long now = server.getWorld(0).getTotalWorldTime();
        submit(() -> data.recordHostileDamage(player.getUniqueID(), asset.siteId, asset.dimension,
                asset.owner, position, profile, now)).thenAccept(incident -> {
            if (incident != null) {
                notifyConflictWarning(incident);
                core.getEventBus().post(new com.rdp.militarycore.events.PlayerSiteIncidentEvent(
                        incident, data.getStanding(incident.player, incident.faction).reputation));
            }
        });
    }

    @SubscribeEvent
    public void replayConflictNotices(net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerLoggedInEvent event) {
        if (data == null || !belongsToServer(event.player.world)) return;
        for (SimulationData.ConflictRecord warning : data.playerConflictNotices(event.player.getUniqueID())) {
            sendConflictNotice(event.player, warning);
        }
    }

    public void notifyConflictWarning(PlayerIncident incident) {
        SimulationData.ConflictRecord warning = data.playerConflict(incident.player, incident.faction);
        EntityPlayerMP player = server.getPlayerList().getPlayerByUUID(incident.player);
        if (player != null && warning.warningEnds > 0 && incident.id.equals(warning.evidence)) {
            sendConflictNotice(player, warning);
        }
    }

    private void sendConflictNotice(EntityPlayer player, SimulationData.ConflictRecord warning) {
        PlayerIncident evidence = data.getPlayerIncident(warning.evidence);
        if (evidence != null) player.sendMessage(new net.minecraft.util.text.TextComponentString(
                evidence.faction + " conflict state: " + warning.status + ", incident " + evidence.id
                        + (warning.warningEnds == 0 ? "." : ", warning ends at tick " + warning.warningEnds + ".")));
    }

    public RegisteredSites registeredSites() { return registeredSites; }

    public String verifiedActorHash(Entity entity) { return actorProviders.verifiedHash(entity); }

    public boolean actorProvidersReady() { return actorProviders.isReady(); }

    public void receiveActorReport(UUID recipient, UUID subject, net.minecraft.util.math.BlockPos position, long expires) {
        actorTasks.report(recipient, subject, position, expires);
    }

    public String placementHealth() {
        return placement.health() + "; " + registeredSites.status();
    }

    public String civilizationHealth() {
        return civilization.health();
    }

    @SubscribeEvent
    public void onWorldLoad(WorldEvent.Load event) {
        if (data == null && belongsToServer(event.getWorld())
                && event.getWorld().provider.getDimension() == 0) {
            data = new SimulationData(new DurableSimulationFile(
                    event.getWorld().getSaveHandler().getWorldDirectory().toPath()), config::current);
            if (!data.hasResourceSnapshot()) {
                legacyResources = MilitaryResourceData.get((WorldServer) event.getWorld());
            }
            if (data.getReadError() == null) {
                LOGGER.info("Opened military simulation before overworld chunk loading");
            }
        }
    }

    @SubscribeEvent
    public void onWorldTick(TickEvent.WorldTickEvent event) {
        if (data != null && !data.isWritePending()
                && event.phase == TickEvent.Phase.END && belongsToServer(event.world)) {
            placement.tick((WorldServer) event.world, this, config.current());
            if (!data.isWritePending()) registeredSites.tick((WorldServer) event.world);
            if (!data.isWritePending()) civilization.tick((WorldServer) event.world, this);
        }
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (data == null || event.phase != TickEvent.Phase.END || !server.isCallingFromMinecraftThread()) {
            return;
        }
        publishAcknowledgments();
        if (data.requiresMigration() || data.getReadError() != null) return;
        confirmNativeDeaths();
        observeAircraftRemovals();
        long tick = server.getWorld(0).getTotalWorldTime();
        if (!data.hasResourceSnapshot() && !resourceImportPending
                && legacyResources != null && legacyResources.isReadable()) {
            long produced = legacyResources.advance(tick, data);
            if (produced > 0) LOGGER.debug("Advanced {} abstract strategic resource units", produced);
        }
        war.tick(tick);
        if (aiConfig != null) {
            Map<UUID, BlockPos> assignments = decisions.tick(tick);
            war.addMovementOrders(assignments);
            actorTasks.assignments(assignments);
        }
        actorTasks.tick(data, aiConfig, tick);
        if (!data.isWritePending() && tick % 20 == 0 && data.hasExpiredPlayerResponses(tick)) {
            submit(() -> data.expirePlayerResponses(tick));
        }
        if (!data.isWritePending() && tick % 20 == 0) {
            SimulationData.ConflictRecord warning = data.dueWarWarning(tick);
            if (warning != null) {
                PlayerIncident evidence = data.getPlayerIncident(warning.evidence);
                EntityPlayerMP player = server.getPlayerList().getPlayerByUUID(evidence.player);
                boolean eligible = player == null || (!player.isSpectator() && !player.capabilities.isCreativeMode);
                submit(() -> data.resolveWarWarning(warning, FactionCore.INSTANCE.getV3Profile(), eligible, tick))
                        .thenAccept(declared -> {
                            if (player != null) player.sendMessage(new net.minecraft.util.text.TextComponentString(
                                    evidence.faction + (declared ? " has declared war." : " ended the war review.")));
                        });
            }
        }
        tickAviation(tick);
        if (!data.isWritePending() && tick % 10 == 0 && data.hasActiveServices()) {
            submit(() -> data.reconcileServices(tick));
        }
        if (!data.isWritePending() && data.hasResourceSnapshot() && tick % 5 == 0) {
            submit(() -> data.advanceResourceSnapshot(tick)).thenAccept(produced -> {
                if (produced > 0) LOGGER.debug("Advanced {} abstract strategic resource units", produced);
            });
        }
        if (data.isWritePending() || !actorProviders.isReady()) return;
        Map<UUID, Entity> joins = new LinkedHashMap<>();
        Map<UUID, Integer> active = new LinkedHashMap<>();
        pendingJoins.entrySet().stream().limit(32).forEach(row -> {
            joins.put(row.getKey(), row.getValue());
            if (isPresent(row.getValue()) && !row.getValue().isDead) {
                active.put(row.getKey(), row.getValue().dimension);
            }
        });
        Map<UUID, Integer> unloaded = takeObservations(absences);
        Map<UUID, Integer> retired = takeObservations(deaths);
        if (joins.isEmpty() && unloaded.isEmpty() && retired.isEmpty()) return;
        Map<UUID, AircraftProfile> aircraft = new HashMap<>();
        for (UUID id : active.keySet()) {
            SimulationData.VehicleOrderRecord order = data.getVehicleOrder(id);
            Entity entity = joins.get(id);
            if (order != null && order.aircraft == null
                    && order.providerClass.equals(McHeliVehicleProvider.PROVIDER_CLASS)
                    && order.providerSha256.equals(McHeliVehicleProvider.verifiedHash(entity))) {
                AircraftProfile profile = McHeliVehicleProvider.aircraftProfile(entity);
                if (profile != null) aircraft.put(id, profile);
            }
        }
        Map<UUID, ActorLoss> verifiedLosses = new HashMap<>();
        retired.keySet().forEach(id -> {
            ActorLoss loss = actorLosses.get(id);
            if (loss != null) verifiedLosses.put(id, loss);
        });
        submit(() -> data.reconcileAssets(active, unloaded, retired, verifiedLosses, aircraft)).thenAccept(changes -> {
            joins.forEach((id, entity) -> {
                pendingJoins.remove(id, entity);
                if (active.containsKey(id) && !retired.containsKey(id) && isPresent(entity) && !entity.isDead) {
                    loadedAssets.put(id, entity);
                    SimulationData.VehicleOrderRecord vehicle = data.getVehicleOrder(id);
                    if (vehicle != null && vehicle.aircraft != null) loadedAircraft.put(id, entity);
                    FactionActorRecord actor = data.getActor(id);
                    if (actor != null && entity instanceof EntityLiving
                            && actor.provenance.providerSha256.equals(actorProviders.verifiedHash(entity))) {
                        try {
                            actorProviders.reconcileJetpackFlight(entity);
                        } catch (RuntimeException failure) {
                            LOGGER.error("Could not restore CustomNPC flight mode for actor {}", id, failure);
                        }
                        actorTasks.track((EntityLiving) entity, actorProviders.nativeBusy(entity));
                        registeredSites.trackLocalDefender((EntityLiving) entity, data.getAsset(id));
                    }
                } else if (active.containsKey(id) && !retired.containsKey(id)) {
                    absences.put(id, active.get(id));
                }
            });
            unloaded.forEach(absences::remove);
            retired.forEach(deaths::remove);
            verifiedLosses.forEach(actorLosses::remove);
        });
    }

    private void observeAircraftRemovals() {
        if (loadedAircraft.isEmpty()) return;
        Map<UUID, Entity> remaining = new LinkedHashMap<>();
        Iterator<Map.Entry<UUID, Entity>> entries = loadedAircraft.entrySet().iterator();
        for (int checked = 0; checked < 32 && entries.hasNext(); checked++) {
            Map.Entry<UUID, Entity> row = entries.next();
            UUID id = row.getKey();
            Entity aircraft = row.getValue();
            entries.remove();
            if (!aircraft.isDead) {
                remaining.put(id, aircraft);
            } else if (loadedAssets.remove(id, aircraft)) {
                int sourceDimension = aircraft.world.provider.getDimension();
                if (aircraft.dimension == sourceDimension) {
                    queueAircraftRetirement(id, sourceDimension);
                } else {
                    absences.put(id, sourceDimension);
                }
            }
        }
        loadedAircraft.putAll(remaining);
    }

    private void queueAircraftRetirement(UUID id, int dimension) {
        absences.remove(id);
        deaths.put(id, dimension);
    }

    private static Map<UUID, Integer> takeObservations(Map<UUID, Integer> source) {
        Map<UUID, Integer> batch = new LinkedHashMap<>();
        source.entrySet().stream().limit(32).forEach(row -> batch.put(row.getKey(), row.getValue()));
        return batch;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onEntityJoin(EntityJoinWorldEvent event) {
        if (data != null && belongsToServer(event.getWorld())) {
            Entity entity = event.getEntity();
            SimulationData.Asset asset = data.getAsset(entity.getUniqueID());
            if (asset == null) {
                return;
            }
            Entity prior = loadedAssets.get(asset.id);
            Entity pending = pendingJoins.get(asset.id);
            ResourceLocation type = EntityList.getKey(entity);
            if (asset.status == SimulationData.AssetState.RETIRED
                    || (asset.registryId != null && !asset.registryId.equals(String.valueOf(type)))
                    || (asset.deploymentRevision != null && (asset.status == SimulationData.AssetState.PREPARED
                    || !asset.deploymentRevision.equals(entity.getEntityData().getUniqueId(DEPLOYMENT_REVISION_TAG))))
                    || actorClassMismatch(asset.id, entity)
                    || conflictsWithLoadedEntity(entity, prior)
                    || conflictsWithLoadedEntity(entity, pending)) {
                event.setCanceled(true);
                LOGGER.warn("Rejected duplicate or retired military asset {} in dimension {}", asset.id,
                        entity.dimension);
                return;
            }
            if (asset.deploymentRevision != null && asset.owner == null) return;
            if (asset.status == SimulationData.AssetState.RESERVED
                    && entity.getEntityData().hasUniqueId("RdpRcSite")) return;
            pendingJoins.put(asset.id, entity);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onLivingDeath(LivingDeathEvent event) {
        EntityLivingBase entity = event.getEntityLiving();
        if (data != null && server.isCallingFromMinecraftThread() && belongsToServer(entity.world) && isPresent(entity)
                && data.getAsset(entity.getUniqueID()) != null
                && !actorClassMismatch(entity.getUniqueID(), entity)
                && !conflictsWithLoadedEntity(entity, loadedAssets.get(entity.getUniqueID()))) {
            ActorLoss evidence = data.getActor(entity.getUniqueID()) == null ? null
                    : loss(entity, event.getSource(), server.getWorld(0).getTotalWorldTime());
            pendingDeaths.put(entity.getUniqueID(), new PendingDeath(event, entity.dimension, evidence));
        }
    }

    private void confirmNativeDeaths() {
        java.util.Iterator<Map.Entry<UUID, PendingDeath>> entries = pendingDeaths.entrySet().iterator();
        for (int remaining = 32; remaining > 0 && entries.hasNext(); remaining--) {
            Map.Entry<UUID, PendingDeath> entry = entries.next();
            UUID id = entry.getKey();
            PendingDeath death = entry.getValue();
            entries.remove();
            EntityLivingBase entity = death.event.getEntityLiving();
            if (death.event.isCanceled() || entity.getHealth() > 0 || entity.isEntityAlive()
                    || conflictsWithLoadedEntity(entity, loadedAssets.get(id))) continue;
            deaths.put(id, death.dimension);
            if (death.evidence != null) actorLosses.put(id, death.evidence);
            loadedAssets.remove(id, entity);
            pendingJoins.remove(id, entity);
            actorTasks.remove(entity);
        }
    }

    private static ActorLoss loss(EntityLivingBase actor, DamageSource damage, long tick) {
        Entity immediate = damage.getImmediateSource();
        Entity source = damage.getTrueSource();
        String cause = damage.getDamageType();
        UUID author = null;
        ActorLoss.Attribution attribution = ActorLoss.Attribution.UNKNOWN;
        if (source instanceof EntityLivingBase && !(source instanceof FakePlayer) && !damage.isExplosion()
                && !damage.isMagicDamage()) {
            if (damage.getClass() == EntityDamageSource.class && source == immediate
                    && ("mob".equals(cause) || "player".equals(cause))) {
                attribution = ActorLoss.Attribution.DIRECT;
                author = source.getUniqueID();
            } else if ("arrow".equals(cause) && damage.getClass() == EntityDamageSourceIndirect.class
                    && immediate instanceof EntityArrow
                    && ((EntityArrow) immediate).shootingEntity == source) {
                attribution = ActorLoss.Attribution.ARROW;
                author = source.getUniqueID();
            }
        }
        if (cause == null || cause.isEmpty() || cause.length() > 128) cause = "unclassified";
        return new ActorLoss(tick, actor.getPosition(), cause, immediate == null ? null : immediate.getUniqueID(),
                author, attribution);
    }

    private static final class PendingDeath {
        final LivingDeathEvent event;
        final int dimension;
        final ActorLoss evidence;

        PendingDeath(LivingDeathEvent event, int dimension, ActorLoss evidence) {
            this.event = event;
            this.dimension = dimension;
            this.evidence = evidence;
        }
    }

    @SubscribeEvent
    public void onChunkUnload(net.minecraftforge.event.world.ChunkEvent.Unload event) {
        if (data != null && belongsToServer(event.getWorld())) {
            int dimension = event.getWorld().provider.getDimension();
            war.chunkUnloaded(dimension, event.getChunk().getPos());
            for (net.minecraft.util.ClassInheritanceMultiMap<Entity> section : event.getChunk().getEntityLists()) {
                for (Entity entity : section) {
                    boolean wasLoaded = loadedAssets.remove(entity.getUniqueID(), entity);
                    boolean wasPending = pendingJoins.remove(entity.getUniqueID(), entity);
                    boolean wasAircraft = loadedAircraft.remove(entity.getUniqueID(), entity);
                    if (wasLoaded || wasPending) {
                        actorTasks.remove(entity);
                        if (wasAircraft && entity.isDead && entity.dimension == dimension) {
                            queueAircraftRetirement(entity.getUniqueID(), dimension);
                        } else {
                            absences.put(entity.getUniqueID(), dimension);
                        }
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        if (data != null && belongsToServer(event.getWorld())) {
            loadedAircraft.values().removeIf(entity -> entity.world == event.getWorld());
            pendingJoins.values().removeIf(entity -> entity.world == event.getWorld());
            loadedAssets.values().removeIf(entity -> {
                if (entity.world != event.getWorld()) return false;
                actorTasks.remove(entity);
                absences.put(entity.getUniqueID(), event.getWorld().provider.getDimension());
                return true;
            });
        }
    }

    private boolean actorClassMismatch(UUID id, Entity entity) {
        FactionActorRecord actor = data.getActor(id);
        return actor != null && !actor.provenance.providerClass.equals(entity.getClass().getName());
    }

    private static boolean isPresent(Entity entity) {
        return entity != null && entity.world instanceof WorldServer && entity.isAddedToWorld()
                && ((WorldServer) entity.world).getEntityFromUuid(entity.getUniqueID()) == entity;
    }

    private static boolean conflictsWithLoadedEntity(Entity candidate, Entity prior) {
        // Vanilla dimension transfer can leave the source entity in the UUID map until
        // world cleanup. The transfer updates its dimension before spawning the copy.
        return candidate != prior && isPresent(prior)
                && prior.dimension == prior.world.provider.getDimension();
    }

    public boolean ownsWorld(net.minecraft.world.World world) {
        return world instanceof WorldServer && ((WorldServer) world).getMinecraftServer() == server;
    }

    public boolean belongsToServer(net.minecraft.world.World world) {
        return ownsWorld(world) && server.isCallingFromMinecraftThread();
    }

    private void requireServerThread() {
        if (!server.isCallingFromMinecraftThread()) {
            throw new IllegalStateException("Military simulation requires its owning server thread");
        }
    }

}
