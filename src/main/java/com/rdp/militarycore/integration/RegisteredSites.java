package com.rdp.militarycore.integration;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.claims.ClaimRegistry;
import com.rdp.militarycore.claims.SiteAction;
import com.rdp.militarycore.config.ConfigSnapshot;
import com.rdp.militarycore.config.V3Profile.SiteSettings;
import com.rdp.militarycore.event.MinecraftEventSpawner;
import com.rdp.militarycore.faction.FactionIds;
import com.rdp.militarycore.ai.config.AiDirectorConfig;
import com.rdp.militarycore.ai.adapters.NativeActorProviders;
import com.rdp.militarycore.integration.RecurrentComplexProvider.Placement;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.MilitaryResourceData;
import com.rdp.militarycore.simulation.PlayerIncident;
import com.rdp.militarycore.simulation.SimulationRuntime;
import com.rdp.militarycore.simulation.SiteBounds;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.event.terraingen.PopulateChunkEvent;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/** Connects RC-owned placement records to Military ownership and campaign bindings. */
public final class RegisteredSites {
    private static final Logger LOG = LogManager.getLogger("rdp_military_registered_sites");
    private static final long CIVILIAN_SELF_DEFENSE_TICKS = 200;
    private static final int MAX_CIVILIAN_AGGRESSORS = 4096;
    private final SimulationRuntime runtime;
    private final Path path;
    private final SiteDeployment deployment;
    private final SiteOperations operations;
    private final NuclearEscalation nuclear;
    private final Map<WorldServer, LinkedHashSet<ChunkPos>> discovery = new HashMap<>();
    private final Map<WorldServer, Iterator<net.minecraft.world.chunk.Chunk>> scans = new HashMap<>();
    private final Map<WorldServer, LinkedHashMap<UUID, Placement>> naturalSites = new HashMap<>();
    private final LinkedHashMap<UUID, TechgunsPlacement> pendingTechguns = new LinkedHashMap<>();
    private final LinkedHashMap<UUID, AggressorReceipt> civilianAggressors = new LinkedHashMap<>();
    private final Map<WorldServer, LinkedHashMap<UUID, EntityLiving>> localDefenders = new HashMap<>();
    private final Map<WorldServer, Map<UUID, Long>> localThreats = new HashMap<>();
    private final Set<UUID> techgunsInFlight = new HashSet<>();
    private final Set<String> resourceConfigurationFailures = new HashSet<>();
    private final Set<String> registeredResourceAccounts = new HashSet<>();
    private final Map<UUID, Long> techgunsRetryAfter = new HashMap<>();
    private final Map<String, int[]> sizes = new HashMap<>();
    private Map<String, ConfigSnapshot.StructureBinding> structureBindings = java.util.Collections.emptyMap();
    private SiteSettings settings = SiteSettings.DEFAULTS;
    private RcSiteConfig config = new RcSiteConfig();
    private Map<String, RcSiteConfig.Site> nativeOilSites = java.util.Collections.emptyMap();
    private RecurrentComplexProvider provider;
    private String status = "No Recurrent Complex mappings";
    private final Map<Integer, Integer> techgunsReplayOffsets = new HashMap<>();

    public RegisteredSites(SimulationRuntime runtime, Path directory) {
        this.runtime = runtime;
        this.path = directory.resolve(RcSiteConfig.FILE);
        this.deployment = new SiteDeployment(runtime, () -> settings);
        this.operations = new SiteOperations(runtime, deployment, () -> settings);
        this.nuclear = new NuclearEscalation(runtime);
    }

    public String status() {
        return deployment.status().isEmpty() ? status : status + "; " + deployment.status();
    }

    public List<com.rdp.militarycore.warfare.uid.UidAnchor> uidAnchors(SimulationData.Site site) {
        // RC template mappings apply only to their exact placement. Facility rosters explicitly opt in all matching sites.
        for (Map.Entry<WorldServer, LinkedHashMap<UUID, Placement>> world : naturalSites.entrySet()) {
            if (world.getKey().provider.getDimension() != site.bounds.dimension) continue;
            Placement placement = world.getValue().get(site.id);
            RcSiteConfig.Site exact = placement == null ? null : config.sites.get(placement.template);
            if (exact != null && !exact.uid.isEmpty() && exact.faction.equals(site.owner) && exact.dimensions.contains(site.bounds.dimension)) return exact.uid;
        }
        for (RcSiteConfig.Site mapping : config.registeredRosters.values()) {
            if (mapping.archetype.equals(site.archetype) && mapping.faction.equals(site.owner)
                    && mapping.dimensions.contains(site.bounds.dimension) && !mapping.uid.isEmpty()) return mapping.uid;
        }
        return java.util.Collections.emptyList();
    }

    public boolean canRelayContact(WorldServer world, String faction, BlockPos source, BlockPos recipient) {
        return runtime.isLoaded() && runtime.belongsToServer(world) && world.getMinecraftServer().isCallingFromMinecraftThread()
                && deployment.canRelayContact(world, faction, source, recipient);
    }

    public boolean shouldPauseNativeHbmOil(WorldServer world, BlockPos pumpPosition) {
        if (world == null || world.isRemote || pumpPosition == null || nativeOilSites.isEmpty()
                || !runtime.isLoaded() || runtime.data().getReadError() != null
                || runtime.data().requiresMigration()) {
            return false;
        }
        int dimension = world.provider.getDimension();
        SimulationData.Site site = runtime.data().findSite(dimension, pumpPosition);
        if (site == null) return false;
        RcSiteConfig.Site mapping = nativeOilSites.get(site.archetype);
        if (mapping == null || !mapping.dimensions.contains(dimension)) return false;
        for (RcSiteConfig.Slot slot : mapping.slots) {
            SimulationData.Asset asset = runtime.data().getAsset(uuid("rc-slot:" + site.id + ":" + slot.id));
            if (asset != null && site.id.equals(asset.siteId) && mapping.faction.equals(asset.owner)
                    && HbmOilGarrisonControl.isPersistentlyDeployed(asset.status)) {
                return true;
            }
        }
        return false;
    }

    public List<String> nativeIndustrialReadiness(WorldServer world, SimulationData.Site site) {
        if (!nativeOilSites.containsKey(site.archetype)) return java.util.Collections.emptyList();
        if (world == null) return java.util.Collections.singletonList("HBM oil UNKNOWN dimension unloaded");
        return HbmOilGarrisonControl.inspect(world, site, runtime.data().serviceAvailable(site.id));
    }

    public String defenseHold(SimulationData.Site site, WorldServer world) {
        return operations.defenseHold(site, world);
    }

    public int airDefenseCoverage(SimulationData.Site site) {
        return defenseMappings().filter(mapping -> mapping.defense != null
                && mapping.archetype.equals(site.archetype) && mapping.dimensions.contains(site.bounds.dimension))
                .mapToInt(mapping -> mapping.defense.territoryRadius).max().orElse(0);
    }

    public String ballisticDefenseHold(SimulationData.Site site, WorldServer world) {
        if (!settings.nativeDefense) return "disabled by profile";
        if (!runtime.data().serviceAvailable(site.id)) return "site service unavailable";
        return HbmMissileDefense.hold(world, site);
    }

    public SimulationData.Site nativeMissileSite(WorldServer world, BlockPos position) {
        if (!runtime.belongsToServer(world) || !runtime.isLoaded()) return null;
        return runtime.data().findSite(world.provider.getDimension(), position);
    }

    public boolean permitsNativeMissileDefense(WorldServer world, SimulationData.Site site) {
        return runtime.belongsToServer(world) && runtime.isLoaded() && settings.nativeDefense
                && runtime.data().getReadError() == null && !runtime.data().requiresMigration()
                && site != null && site.defenseArmed && runtime.data().serviceAvailable(site.id)
                && (FactionCore.INSTANCE.warfare() == null || FactionCore.INSTANCE.warfare().weaponsFree(world, site));
    }

    public boolean permitsBlockInterception(WorldServer world, BlockPos launcher, String team, Entity target) {
        if (!runtime.belongsToServer(world)) return false;
        SimulationData.Site site = runtime.data().findSite(world.provider.getDimension(), launcher);
        if (!configuredDefenseSite(site)) {
            return true;
        }
        return SiteDeployment.Vehicle.verified() && operations.permitsBlock(site, world, team, target);
    }

    boolean configuredDefenseSite(SimulationData.Site site) {
        return site != null && defenseMappings().anyMatch(mapping -> mapping.defense != null
                && mapping.archetype.equals(site.archetype) && mapping.dimensions.contains(site.bounds.dimension));
    }

    private Stream<RcSiteConfig.Site> defenseMappings() {
        return Stream.concat(config.sites.values().stream(), config.registeredRosters.values().stream());
    }

    SimulationData.Site defenseVehicleSite(WorldServer world, Entity launcher) {
        if (!runtime.belongsToServer(world) || !runtime.isLoaded() || !ParkedVehicleAccess.managed(launcher)) return null;
        SimulationData.Asset asset = runtime.activeAsset(launcher);
        return asset == null ? null : runtime.data().getSite(asset.siteId);
    }

    boolean permitsDefenseFlight(WorldServer world, UUID siteId, String faction, Entity target) {
        if (!runtime.belongsToServer(world) || !runtime.isLoaded()) return false;
        SimulationData.Site site = runtime.data().getSite(siteId);
        return configuredDefenseSite(site) && operations.permitsFlight(site, world, faction, target);
    }

    public Vec3d resolveAirDefenseNetworkOrigin(WorldServer world, Vec3d target, String faction) {
        if (world == null || world.isRemote || target == null || faction == null
                || !FactionIds.RDUC.equals(faction) || !runtime.isLoaded()
                || runtime.data().getReadError() != null || runtime.data().requiresMigration()) {
            return null;
        }
        int dimension = world.provider.getDimension();
        Set<String> archetypes = new HashSet<>();
        for (RcSiteConfig.Site mapping : (Iterable<RcSiteConfig.Site>) defenseMappings()::iterator) {
            if (mapping.defense != null && faction.equals(mapping.faction)
                    && mapping.dimensions.contains(dimension)) {
                archetypes.add(mapping.archetype);
            }
        }
        if (archetypes.isEmpty()) return null;

        List<SimulationData.Site> candidates = new ArrayList<>();
        for (SimulationData.Site site : runtime.data().getSites()) {
            if (!faction.equals(site.owner) || site.bounds.dimension != dimension
                    || !archetypes.contains(site.archetype) || !site.defenseArmed || defenseHold(site, world) != null
                    || site.bounds.min.getY() >= site.bounds.max.getY()) {
                continue;
            }
            BlockPos origin = airDefenseSiteOrigin(site.bounds);
            if (world.isBlockLoaded(origin) && world.getWorldBorder().contains(origin)) {
                candidates.add(site);
            }
        }
        SimulationData.Site site = nearestConfiguredDefenseSite(candidates, archetypes, faction,
                dimension, target);
        if (site == null) return null;
        BlockPos origin = airDefenseSiteOrigin(site.bounds);
        return new Vec3d(origin.getX() + 0.5D, origin.getY(), origin.getZ() + 0.5D);
    }

    static SimulationData.Site nearestConfiguredDefenseSite(List<SimulationData.Site> sites,
                                                             Set<String> archetypes,
                                                             String faction, int dimension,
                                                             Vec3d target) {
        SimulationData.Site nearest = null;
        double nearestDistance = Double.POSITIVE_INFINITY;
        for (SimulationData.Site site : sites) {
            if (!faction.equals(site.owner) || site.bounds.dimension != dimension
                    || !archetypes.contains(site.archetype)) {
                continue;
            }
            BlockPos origin = airDefenseSiteOrigin(site.bounds);
            double distance = target.squareDistanceTo(origin.getX() + 0.5D, origin.getY(),
                    origin.getZ() + 0.5D);
            if (distance < nearestDistance || distance == nearestDistance
                    && (nearest == null || site.id.toString().compareTo(nearest.id.toString()) < 0)) {
                nearest = site;
                nearestDistance = distance;
            }
        }
        return nearest;
    }

    private static BlockPos airDefenseSiteOrigin(SiteBounds bounds) {
        return new BlockPos(
                bounds.min.getX() + (bounds.max.getX() - bounds.min.getX()) / 2,
                bounds.min.getY() + 1,
                bounds.min.getZ() + (bounds.max.getZ() - bounds.min.getZ()) / 2);
    }

    public boolean fireAssignedArtillery(WorldServer world, String faction, String variant,
                                         net.minecraft.util.math.Vec3d target)
            throws ReflectiveOperationException {
        return fireAssignedArtillery(world, faction, variant, target, null);
    }

    public boolean fireAssignedArtillery(WorldServer world, String faction, String variant,
                                         net.minecraft.util.math.Vec3d target, UUID requiredSite)
            throws ReflectiveOperationException {
        return deployment.fireAssignedArtillery(world, faction, variant, target, requiredSite);
    }

    public Entity findGroundVehicle(WorldServer world, SimulationData.Site site, String definition, boolean transport) {
        if (!net.minecraftforge.fml.common.Loader.isModLoaded("mcheli")) return null;
        return runtime.data().getAssets().stream()
                .filter(asset -> site.id.equals(asset.siteId) && site.owner.equals(asset.owner)
                        && asset.status == SimulationData.AssetState.ACTIVE)
                .map(asset -> world.getEntityFromUuid(asset.id))
                .filter(entity -> entity != null && (transport ? McHeliGround.canStartTransport(entity, definition, site)
                        : McHeliGround.canStartPatrol(entity, definition, site)))
                .min(java.util.Comparator.comparing((Entity entity) ->
                        runtime.data().eventLauncherReserved("entity/" + entity.getUniqueID()))
                        .thenComparing(Entity::getUniqueID)).orElse(null);
    }

    public static UUID siteSquadId(UUID site, String squad) {
        return uuid("rc-squad:" + site + ":" + squad);
    }

    public Entity findAssignedMlrs(WorldServer world, SimulationData.Site site, String variant, BlockPos target)
            throws ReflectiveOperationException {
        return deployment.findAssignedMlrs(world, site, variant, target);
    }

    public SimulationData.Site nearestEventSite(WorldServer world, String faction, Vec3d target) {
        BlockPos contact = new BlockPos(target);
        return runtime.data().getSites().stream().filter(site -> site.owner.equals(faction)
                        && site.bounds.dimension == world.provider.getDimension() && runtime.data().canUseSite(site.id)
                        && world.isBlockLoaded(airDefenseSiteOrigin(site.bounds), false))
                .filter(site -> airDefenseSiteOrigin(site.bounds).distanceSq(contact) <= 128D * 128D)
                .min(java.util.Comparator.comparingDouble((SimulationData.Site site) ->
                        airDefenseSiteOrigin(site.bounds).distanceSq(contact)).thenComparing(site -> site.id))
                .orElse(null);
    }

    public BlockPos eventReconOrigin(WorldServer world, SimulationData.Site site) {
        BlockPos center = airDefenseSiteOrigin(site.bounds);
        if (!world.isBlockLoaded(center, false)) return null;
        BlockPos air = world.getHeight(center);
        return air.getY() < world.getHeight() && world.getWorldBorder().contains(air) ? air : null;
    }

    public boolean permitsPlayerIncidentResponse(WorldServer world, PlayerIncident incident) {
        if (!runtime.belongsToServer(world) || !runtime.isLoaded() || runtime.data().requiresMigration()
                || runtime.data().getReadError() != null || incident == null || incident.position == null
                || (incident.kind != PlayerIncident.Kind.HOSTILE_DAMAGE
                    && incident.kind != PlayerIncident.Kind.UNAUTHORIZED_EXTRACTION)) return false;
        SimulationData.Site site = runtime.data().getSite(incident.site);
        EntityPlayer player = world.getPlayerEntityByUUID(incident.player);
        com.rdp.militarycore.config.V3Profile profile = FactionCore.INSTANCE.getV3Profile();
        long now = world.getMinecraftServer().getWorld(0).getTotalWorldTime();
        if (profile == null || !profile.revision.equals(incident.policyRevision)
                || now - incident.observedAt < profile.sites.warWarningTicks
                || runtime.data().getStanding(incident.player, incident.faction).reputation
                    > profile.sites.escalationHostileReputation) return false;
        return site != null && incident.faction.equals(site.owner) && site.bounds.dimension == world.provider.getDimension()
                && runtime.data().canUseSite(site.id) && site.bounds.contains(incident.position)
                && world.isBlockLoaded(incident.position, false)
                && player != null && SiteCombat.permitsPlayerEngagement(FactionCore.INSTANCE, world, site, player);
    }

    public String launch(WorldServer world, String site, String event,
                         net.minecraft.entity.player.EntityPlayer player, boolean admin) {
        return operations.command(world, site, event, player, admin);
    }

    public String strike(WorldServer world, UUID source, String strike, UUID target,
                         EntityPlayer player, boolean admin) {
        return operations.strike(world, source, strike, target, player, admin);
    }

    public List<String> manualTemplates(int dimension) {
        List<String> ids = new ArrayList<>();
        for (RcSiteConfig.Site mapping : config.sites.values()) {
            if (mapping.manual && !mapping.natural && mapping.dimensions.contains(dimension)) ids.add(mapping.id);
        }
        return ids;
    }

    public List<String> completeSiteOperation(WorldServer world, EntityPlayer player, boolean admin,
                                               String command, String source, int argumentIndex) {
        return operations.complete(world, player, admin, "strike".equals(command), source, argumentIndex);
    }

    public String strikeStatus(WorldServer world, UUID site) {
        return operations.strikeStatus(world, site);
    }

    public boolean isManagedWarTechDefense(Entity entity) {
        if (entity == null || !entity.getClass().getName()
                .startsWith("com.wartec.wartecmod.port.entity.")) return false;
        SimulationData.Asset asset = runtime.activeAsset(entity);
        return asset != null && asset.registryId != null && asset.registryId.startsWith("wartecmod:");
    }

    public boolean authorizeWarTechRepair(Entity vehicle, EntityPlayer player) {
        if (!isManagedWarTechDefense(vehicle) || !WarTechProvider.verified()) return false;
        SimulationData.Asset asset = runtime.activeAsset(vehicle);
        SimulationData.Site site = asset == null ? null : runtime.data().getSite(asset.siteId);
        if (site == null || !site.owner.equals(asset.owner) || asset.dimension != site.bounds.dimension
                || !site.bounds.contains(vehicle.getPosition()) || !runtime.data().canUseSite(site.id)
                || !site.owner.equals(SiteDeployment.Vehicle.team(vehicle))
                || player == null || !player.isEntityAlive() || player.isSpectator()) return false;
        return player.canUseCommand(2, "faction")
                || runtime.data().hasSiteGrant(site.id, player.getUniqueID(), SiteAction.REPAIR);
    }

    public void recordWarTechRepair(Entity vehicle, EntityPlayer player, float healthBefore,
                                    float healthAfter, int materialConsumed) {
        if (!isManagedWarTechDefense(vehicle) || !WarTechProvider.verified()
                || healthAfter <= healthBefore || materialConsumed < 0) return;
        SimulationData.Asset asset = runtime.activeAsset(vehicle);
        SimulationData.Site site = asset == null ? null : runtime.data().getSite(asset.siteId);
        if (site == null || !site.owner.equals(asset.owner) || !site.bounds.contains(vehicle.getPosition())) return;
        WorldServer world = (WorldServer) vehicle.world;
        UUID receiptId = UUID.randomUUID();
        Journal journal = Journal.get(world);
        NBTTagCompound receipt = journal.operation(site.id,
                "wartech-repair:" + asset.id + ":" + receiptId, true);
        receipt.setString("Phase", "NATIVE_REPAIR_OBSERVED");
        receipt.setUniqueId("Asset", asset.id);
        if (player != null) receipt.setUniqueId("Operator", player.getUniqueID());
        receipt.setString("ProviderSHA256", WarTechProvider.activeHash());
        receipt.setLong("Tick", world.getTotalWorldTime());
        receipt.setFloat("HealthBefore", healthBefore);
        receipt.setFloat("HealthAfter", healthAfter);
        receipt.setString("Material", "minecraft:iron_ingot");
        receipt.setInteger("MaterialConsumed", materialConsumed);
        journal.markDirty();
        try {
            journal.flush(world);
        } catch (IllegalStateException failure) {
            LOG.error("Could not persist WarTech site-repair receipt {} for asset {}", receiptId, asset.id, failure);
        }
    }

    public List<String> warTechRepairStatus(WorldServer world, UUID siteId) {
        if (world == null || world.isRemote || runtime.data().getSite(siteId) == null) {
            return java.util.Collections.emptyList();
        }
        List<NBTTagCompound> receipts = Journal.get(world).operations(siteId, "wartech-repair:");
        receipts.sort(Comparator.comparingLong((NBTTagCompound row) -> row.getLong("Tick")).reversed());
        List<String> result = new ArrayList<>();
        for (NBTTagCompound row : receipts.subList(0, Math.min(8, receipts.size()))) {
            result.add("WarTech repair " + row.getString("Phase") + " asset " + row.getUniqueId("Asset")
                    + " health " + row.getFloat("HealthBefore") + "->" + row.getFloat("HealthAfter")
                    + " iron " + row.getInteger("MaterialConsumed") + " tick " + row.getLong("Tick"));
        }
        return result;
    }

    public void observeWarTechStrikeImpact(Entity missile) {
        if (!(missile.world instanceof WorldServer) || !WarTechProvider.verified()
                || !missile.getClass().getName()
                .startsWith("com.wartec.wartecmod.port.entity.LegacyEntityTypes$IskanderMissile")) return;
        NBTTagCompound data = missile.getEntityData();
        if (!data.hasUniqueId(MinecraftEventSpawner.SITE_STRIKE_OPERATION_TAG)
                || !data.hasUniqueId(MinecraftEventSpawner.SITE_STRIKE_SITE_TAG)) return;
        WorldServer world = (WorldServer) missile.world;
        UUID siteId = data.getUniqueId(MinecraftEventSpawner.SITE_STRIKE_SITE_TAG);
        UUID operationId = data.getUniqueId(MinecraftEventSpawner.SITE_STRIKE_OPERATION_TAG);
        Journal journal = Journal.get(world);
        NBTTagCompound operation = journal.operation(siteId, "site-strike:" + operationId, false);
        if (!operation.hasUniqueId("Entity") || !missile.getUniqueID().equals(operation.getUniqueId("Entity"))
                || !operation.hasUniqueId("Operation") || !operationId.equals(operation.getUniqueId("Operation"))
                || !operation.hasUniqueId("OriginSite") || !siteId.equals(operation.getUniqueId("OriginSite"))
                || !("NATIVE_ENTITY_PRESENT".equals(operation.getString("Phase"))
                || "RESERVED".equals(operation.getString("Phase")))) return;
        operation.setString("Phase", "NATIVE_IMPACT_OBSERVED");
        operation.setLong("ImpactTick", world.getTotalWorldTime());
        operation.setDouble("ImpactX", missile.posX);
        operation.setDouble("ImpactY", missile.posY);
        operation.setDouble("ImpactZ", missile.posZ);
        NBTTagCompound ledger = journal.operation(siteId,
                "site-strike-ledger:" + operation.getString("Strike"), false);
        ledger.setString("LastPhase", "NATIVE_IMPACT_OBSERVED");
        journal.markDirty();
        try {
            journal.flush(world);
        } catch (IllegalStateException failure) {
            LOG.error("Could not persist native WarTech impact observation for operation {}", operationId, failure);
        }
    }

    public String nuclear(WorldServer world, UUID origin, UUID target, net.minecraft.command.ICommandSender sender) {
        if (target == null) return nuclear.status(world, origin);
        if (!settings.nuclearEscalation) return "Nuclear escalation is disabled by the active profile.";
        return nuclear.launch(world, origin, target, sender);
    }

    @SubscribeEvent
    public void onDefenseExplosion(net.minecraftforge.event.world.ExplosionEvent.Detonate event) {
        HbmMissileDefense.filterExplosion(event);
    }

    public void offerNuclearRecon(WorldServer world, UUID id, String faction, String enemy,
                                  UUID actor, BlockPos position, long seen) {
        if (!settings.nuclearEscalation || !runtime.belongsToServer(world) || !runtime.isLoaded()
                || runtime.data().requiresMigration() || runtime.data().getReadError() != null) return;
        if (!world.getMinecraftServer().isCallingFromMinecraftThread()) {
            world.getMinecraftServer().addScheduledTask(
                    () -> offerNuclearRecon(world, id, faction, enemy, actor, position, seen));
            return;
        }
        nuclear.offerRecon(world, id, faction, enemy, actor, position, seen);
    }

    public static boolean isManagedStrategicPad(TileEntity tile) {
        return tile.getWorld() instanceof WorldServer && tile.getTileData().getBoolean(NuclearEscalation.MANAGED_PAD);
    }

    public static boolean permitsStrategicDesignator(TileEntity tile) {
        NuclearEscalation authority = strategicAuthority(tile);
        return authority != null && authority.permitsDesignatorLaunch(tile);
    }

    public static boolean permitsStrategicCoordinates(TileEntity tile, int x, int z) {
        NuclearEscalation authority = strategicAuthority(tile);
        return authority != null && authority.permitsCoordinateLaunch(tile, x, z);
    }

    private static NuclearEscalation strategicAuthority(TileEntity tile) {
        FactionCore core = FactionCore.INSTANCE;
        SimulationRuntime simulation = core == null ? null : core.getSimulation();
        WorldServer world = (WorldServer) tile.getWorld();
        return simulation != null && simulation.belongsToServer(world) && world.getMinecraftServer() != null
                && world.getMinecraftServer().isCallingFromMinecraftThread()
                ? simulation.registeredSites().nuclear : null;
    }

    @SubscribeEvent
    public void onNuclearMissileJoin(net.minecraftforge.event.entity.EntityJoinWorldEvent event) {
        nuclear.observe(event.getEntity());
    }

    public boolean permitsTroopTarget(net.minecraft.entity.Entity troop, net.minecraft.entity.Entity target) {
        boolean siteBound = troop.getEntityData().hasUniqueId(SiteDeployment.SLOT_SITE);
        if (!runtime.belongsToServer(troop.world)) return !siteBound && !isCustomNpc(troop);
        SimulationData.Asset actor = runtime.activeAsset(troop);
        boolean enrolledCustomNpc = actor != null && "customnpcs:customnpc".equals(actor.registryId)
                && runtime.isVerifiedCustomNpc(troop);
        boolean enrolledGuard = actor != null && localCombatRole(actor) && runtime.data().getActor(actor.id) != null;
        if (!siteBound && !enrolledCustomNpc && !enrolledGuard) return true;
        if (target == null || !target.isEntityAlive() || target.world != troop.world
                || NativeActorProviders.hasCallOfTheHive(troop)) return false;
        SimulationData.Site site = actor == null ? null : runtime.data().getSite(actor.siteId);
        boolean operating = actor != null && site != null && runtime.data().canUseSite(site.id)
                && actor.owner.equals(site.owner);
        boolean actorAtHome = operating && troop.dimension == site.bounds.dimension
                && site.bounds.contains(troop.getPosition());
        boolean civilianActor = enrolledCustomNpc && isCivilian(actor);
        SimulationData.Asset targetAsset = runtime.activeAsset(target);
        boolean civilianTarget = "rdp:civilian_settlements".equals(SiteOperations.faction(FactionCore.INSTANCE, target))
                || targetAsset != null && "customnpcs:customnpc".equals(targetAsset.registryId)
                && isCivilian(targetAsset);
        boolean checkpointAuthorized = enrolledCustomNpc && runtime.hasAuthorizedCombatTarget(actor.id, target);
        String targetFaction = SiteOperations.faction(FactionCore.INSTANCE, target);
        boolean hostile = actor != null && targetFaction != null
                && FactionCore.INSTANCE.areHostile(actor.owner, targetFaction);
        if (hostile && runtime.war().blocksLocalEngagement(actor.owner, targetFaction)) return false;
        boolean playerTarget = target instanceof EntityPlayer;
        boolean localHostile = actorAtHome && !civilianActor && hostile && targetFaction != null
                && target != troop && target.world == troop.world
                && site.bounds.dimension == target.dimension && site.bounds.contains(target.getPosition());
        boolean selfDefense = civilianActor && actorAtHome && isRecentCivilianAggressor(actor.id, troop, target);
        if (civilianTarget && !civilianActor) return false;
        if (!civilianActor && operating && hostile
                && runtime.war().permitsFieldEngagement(troop, actor, target, targetAsset)) return true;
        if (!playerTarget && targetFaction == null && !civilianActor) {
            return actorAtHome && site.bounds.contains(target.getPosition())
                    && SiteCombat.isEnvironmentalThreat(target);
        }
        if (playerTarget && !civilianActor) {
            return operating && troop instanceof EntityLivingBase && troop.world instanceof WorldServer
                    && SiteCombat.permitsPlayerPursuit(FactionCore.INSTANCE, (WorldServer) troop.world, site,
                        (EntityLivingBase) troop, target);
        }
        if (enrolledCustomNpc) {
            return permitsCustomNpcTarget(checkpointAuthorized, operating, actorAtHome,
                    localHostile, playerTarget, targetFaction != null, hostile, civilianTarget,
                    civilianActor, selfDefense);
        }
        return localHostile;
    }

    static boolean permitsCustomNpcTarget(boolean authorizedCheckpoint, boolean operating, boolean actorAtHome,
                                          boolean localHostile, boolean playerTarget, boolean factionKnown, boolean hostile,
                                          boolean civilianTarget, boolean civilianActor, boolean selfDefense) {
        if (civilianTarget && !civilianActor) return false;
        if (civilianActor) return operating && actorAtHome && selfDefense && !civilianTarget;
        if (!factionKnown || !hostile) return false;
        return authorizedCheckpoint || localHostile;
    }

    private static boolean isCivilian(SimulationData.Asset asset) {
        return "civilian".equals(asset.role) || "rdp:civilian_settlements".equals(asset.owner);
    }

    private static boolean localCombatRole(SimulationData.Asset asset) {
        return "guard".equals(asset.role) || "infantry".equals(asset.role);
    }

    private boolean isRecentCivilianAggressor(UUID actor, Entity defender, Entity target) {
        AggressorReceipt receipt = civilianAggressors.get(actor);
        if (receipt == null) return false;
        long now = target.world.getTotalWorldTime();
        if (now >= receipt.expiresAt || target.isDead || target.world != defender.world
                || !receipt.aggressor.equals(target.getUniqueID()) || receipt.dimension != target.dimension) {
            civilianAggressors.remove(actor);
            return false;
        }
        return true;
    }

    @SubscribeEvent(priority = net.minecraftforge.fml.common.eventhandler.EventPriority.LOWEST)
    public void observeCivilianAggression(net.minecraftforge.event.entity.living.LivingAttackEvent event) {
        EntityLivingBase victim = event.getEntityLiving();
        Entity source = event.getSource().getTrueSource();
        DamageSource damage = event.getSource();
        if (event.isCanceled() || source == null || source == victim || source.isDead
                || !(source instanceof EntityLivingBase) || !(damage.getClass() == EntityDamageSource.class)
                || damage.getImmediateSource() != source || victim.world.isRemote
                || !runtime.belongsToServer(victim.world)) return;

        SimulationData.Asset asset = runtime.activeAsset(victim);
        if (asset == null || !"customnpcs:customnpc".equals(asset.registryId) || !isCivilian(asset)
                || !runtime.isVerifiedCustomNpc(victim)) return;
        SimulationData.Site site = runtime.data().getSite(asset.siteId);
        if (site == null || !runtime.data().canUseSite(site.id) || !asset.owner.equals(site.owner)
                || site.bounds.dimension != victim.dimension || !site.bounds.contains(victim.getPosition())) return;

        long expiresAt = victim.world.getTotalWorldTime() + CIVILIAN_SELF_DEFENSE_TICKS;
        civilianAggressors.put(asset.id, new AggressorReceipt(source.getUniqueID(), source.dimension, expiresAt));
        if (victim instanceof EntityLiving) {
            ((EntityLiving) victim).setAttackTarget((EntityLivingBase) source);
        }
        if (civilianAggressors.size() > MAX_CIVILIAN_AGGRESSORS) {
            Iterator<UUID> entries = civilianAggressors.keySet().iterator();
            if (entries.hasNext()) {
                entries.next();
                entries.remove();
            }
        }
    }

    private static final class AggressorReceipt {
        final UUID aggressor;
        final int dimension;
        final long expiresAt;

        AggressorReceipt(UUID aggressor, int dimension, long expiresAt) {
            this.aggressor = aggressor;
            this.dimension = dimension;
            this.expiresAt = expiresAt;
        }
    }

    static boolean permitsManagedCombatTarget(boolean operating, boolean playerTarget,
                                              boolean factionKnown, boolean hostile) {
        return operating && (factionKnown ? hostile : !playerTarget);
    }

    public boolean permitsInterception(net.minecraft.entity.Entity launcher, net.minecraft.entity.Entity target) {
        return operations.permits(launcher, target);
    }

    @SubscribeEvent
    public void onTechgunsStructurePlaced(TechgunsStructurePlacedEvent event) {
        if (!runtime.ownsWorld(event.world) || event.bounds.dimension != 0) return;
        net.minecraft.server.MinecraftServer server = event.world.getMinecraftServer();
        if (server == null) return;
        if (!server.isCallingFromMinecraftThread()) {
            server.addScheduledTask(() -> onTechgunsStructurePlaced(event));
            return;
        }
        if (!structureBindings.containsKey(event.structure)) return;
        UUID id = uuid("techguns:" + event.structure + ":" + event.bounds.dimension + ":"
                + event.bounds.min + ":" + event.bounds.max);
        if (runtime.data().getSite(id) != null || pendingTechguns.containsKey(id)) return;
        if (pendingTechguns.size() >= 512) {
            status = "Techguns native structure claim queue full; placement was not auto-claimed";
            LOG.error("{} at {} in dimension {}", status, event.bounds.min, event.bounds.dimension);
            return;
        }
        pendingTechguns.put(id, new TechgunsPlacement(id, event.structure, event.bounds));
    }

    public void configure(ConfigSnapshot factions, AiDirectorConfig ai, SiteSettings settings,
                          boolean publish) throws IOException {
        RcSiteConfig candidate;
        try {
            candidate = RcSiteConfig.load(path);
        } catch (RuntimeException failure) {
            throw new IOException("Invalid Recurrent Complex site configuration", failure);
        }
        Map<String, int[]> accepted = new HashMap<>();
        List<String> unavailableTemplates = new java.util.ArrayList<>();
        List<String> unavailableSlots = new java.util.ArrayList<>();
        RecurrentComplexProvider rc = null;
        Map<String, RcSiteConfig.Site> enabled = new HashMap<>();
        Map<String, RcSiteConfig.Site> nativeOilMappings = new HashMap<>();
        if (!candidate.sites.isEmpty()) {
            try {
                rc = new RecurrentComplexProvider();
            } catch (ReflectiveOperationException | LinkageError unavailable) {
                candidate.errors.add("Recurrent Complex placement API unavailable: " + unavailable);
            }
        }
        for (RcSiteConfig.Site site : candidate.sites.values()) {
            if (rc == null) break;
            try {
                if (!factions.factions.containsKey(site.faction.substring(4))
                        || !factions.facilities.containsKey(site.archetype)) {
                    throw new IllegalArgumentException("Unknown faction or facility");
                }
                if (site.optionalTemplate && !rc.contains(site.id)) {
                    unavailableTemplates.add(site.id);
                    continue;
                }
                if (site.nativeHbmOil) {
                    String providerProblem = HbmOilGarrisonControl.providerProblem();
                    if (providerProblem != null) throw new IllegalArgumentException(providerProblem);
                    if (nativeOilMappings.putIfAbsent(site.archetype, site) != null) {
                        throw new IllegalArgumentException("Native HBM oil facility archetypes must be unique");
                    }
                }
                if (site.nuclear != null) {
                    RcSiteConfig.Site target = candidate.sites.get(site.nuclear.targetTemplate);
                    if (target == null || target.faction.equals(site.faction) || !target.anchors.containsKey("nuclear_target")
                            || java.util.Collections.disjoint(site.dimensions, target.dimensions)) {
                        throw new IllegalArgumentException("Nuclear target needs a different faction, a nuclear_target "
                                + "anchor and a shared dimension");
                    }
                    if (settings.nuclearEscalation && !NuclearEscalation.providerAvailable()) {
                        throw new IllegalArgumentException("Verified HBM nuclear launch provider unavailable");
                    }
                }
                int[] size = rc.size(site.id);
                if (size.length != 3 || size[0] < 1 || size[1] < 1 || size[2] < 1
                        || size[0] > 512 || size[1] > 256 || size[2] > 512
                        || ((size[0] + 30) >> 4) * ((size[2] + 30) >> 4) > 1024) {
                    throw new IllegalArgumentException("Unsupported template dimensions");
                }
                for (BlockPos offset : site.offsets()) {
                    if (offset.getX() < 0 || offset.getY() < 0 || offset.getZ() < 0
                            || offset.getX() >= size[0] || offset.getY() >= size[1] || offset.getZ() >= size[2]) {
                        throw new IllegalArgumentException("Offset outside template: " + offset);
                    }
                }
                BlockPos repair = site.anchors.get("repair");
                if (RcSiteConfig.STATION.equals(site.campaign) && repair != null
                        && !rc.hasGlassWindow(site.id, repair)) {
                    throw new IllegalArgumentException("Station repair anchor must contain vanilla glass in the template");
                }
                for (RcSiteConfig.Slot slot : site.slots) {
                    String problem = diagnose(slot, ai);
                    if (problem == null) continue;
                    String field = site.id + "/" + slot.id + " type=" + slot.type + ": " + problem;
                    if (missingWarTech(slot)) unavailableSlots.add(field);
                    else if (slot.duty == null) candidate.errors.add(field);
                }
                site.launches.values().forEach(event -> event.slots.forEach(slot -> {
                    String problem = diagnose(slot, ai);
                    if (problem == null) return;
                    String field = site.id + "/" + event.id + "/" + slot.id + " type=" + slot.type + ": " + problem;
                    if (missingWarTech(slot)) unavailableSlots.add(field);
                    else candidate.errors.add(field);
                }));
                accepted.put(site.id, size);
                enabled.put(site.id, site);
            } catch (ReflectiveOperationException | IllegalArgumentException | LinkageError failure) {
                candidate.errors.add(site.id + ": " + (failure.getCause() == null ? failure : failure.getCause()));
            }
        }
        for (RcSiteConfig.Site roster : candidate.registeredRosters.values()) {
            if (!factions.factions.containsKey(roster.faction.substring(4))
                    || !factions.facilities.containsKey(roster.archetype)) {
                candidate.errors.add(roster.id + ": Unknown faction or facility");
            }
            for (RcSiteConfig.Slot slot : roster.slots) {
                String problem = diagnose(slot, ai);
                if (problem == null) continue;
                String field = roster.id + "/" + slot.id + ": " + problem;
                if (missingWarTech(slot)) unavailableSlots.add(field);
                else candidate.errors.add(field);
            }
        }
        if (!candidate.errors.isEmpty()) {
            throw new IOException("Recurrent Complex mappings rejected in " + path + ": " + String.join("; ", candidate.errors));
        }
        if (publish) {
            candidate.sites.keySet().retainAll(enabled.keySet());
            candidate.campaign.values().retainAll(enabled.values());
            this.settings = settings;
            config = candidate;
            nativeOilSites = java.util.Collections.unmodifiableMap(nativeOilMappings);
            Map<String, ConfigSnapshot.StructureBinding> nativeStructures = new HashMap<>();
            for (ConfigSnapshot.StructureBinding binding : factions.structures.values()) {
                nativeStructures.put(binding.templateId, binding);
            }
            structureBindings = java.util.Collections.unmodifiableMap(nativeStructures);
            discovery.clear();
            provider = rc;
            sizes.clear();
            sizes.putAll(accepted);
            scans.clear();
            naturalSites.clear();
            operations.clear();
            nuclear.clear();
            deployment.clear();
            resourceConfigurationFailures.clear();
            registeredResourceAccounts.clear();
            status = "RC site mappings " + accepted.size() + " (campaign " + candidate.campaign.size()
                    + "), Techguns ownership mappings "
                    + structureBindings.size() + ", optional templates unavailable " + unavailableTemplates.size()
                    + ", optional provider slots unavailable " + unavailableSlots.size()
                    + ", disabled unassigned naval mappings " + candidate.disabledNavalMappings.size();
            for (String slot : unavailableSlots) LOG.warn("{} optional WarTech slot unavailable {}", path, slot);
            for (String id : unavailableTemplates) {
                LOG.warn("Optional Recurrent Complex template {} is unavailable; its site mapping is disabled", id);
            }
            for (RcSiteConfig.DisabledNavalMapping mapping : candidate.disabledNavalMappings) {
                LOG.info("Optional naval mapping {} remains disabled and unassigned: {}",
                        mapping.id, mapping.templates);
            }
        }
    }

    private static boolean missingWarTech(RcSiteConfig.Slot slot) {
        return "wartecmod:garrison_npc".equals(slot.type) ? !WarTechProvider.garrisonVerified()
                : slot.vehicle && slot.duty == null && !net.minecraftforge.fml.common.Loader.isModLoaded("wartecmod");
    }

    private String diagnose(RcSiteConfig.Slot slot, AiDirectorConfig ai) {
        if (slot.routine != null && !ai.roles.containsKey(slot.role)) {
            return "Unknown AI routine role " + slot.role;
        }
        return deployment.diagnose(slot);
    }

    /** First placement of a campaign site. The controller retains its existing action and proof logic. */
    public void place(WorldServer world, String stage, BlockPos origin, UUID facility)
            throws ReflectiveOperationException {
        Journal journal = Journal.get(world);
        long seed = facility.getMostSignificantBits() ^ facility.getLeastSignificantBits();
        NBTTagCompound saved = journal.binding(stage);
        if (!saved.isEmpty()) {
            if (saved.getInteger("Dimension") != world.provider.getDimension()
                    || saved.getLong("Origin") != origin.toLong()
                    || !facility.equals(saved.getUniqueId("Facility"))) {
                throw new IllegalStateException("Campaign stage already has a different placement");
            }
            if (provider == null) throw new IllegalStateException("Recurrent Complex placement provider unavailable");
            Placement placement;
            if (saved.hasUniqueId("Placement")) {
                placement = provider.lookup(world, saved.getUniqueId("Placement"));
            } else {
                SiteBounds footprint = new SiteBounds(saved.getInteger("Dimension"), origin,
                        BlockPos.fromLong(saved.getLong("Max")));
                placement = provider.findPrepared(world, saved.getString("Template"), footprint, seed);
                if (placement == null) {
                    throw new IllegalStateException("RECONCILE_NEEDED: no committed RC receipt for " + facility);
                }
                saved.setUniqueId("Placement", placement.id);
                journal.markDirty();
                journal.flush(world);
            }
            if (placement == null || !placement.template.equals(saved.getString("Template"))) {
                throw new IllegalStateException("Campaign placement missing from the Recurrent Complex journal");
            }
            admit(world, placement, saved.getString("Faction"), saved.getString("Archetype"), facility);
            return;
        }
        RcSiteConfig.Site mapping = config.campaign.get(stage);
        if (mapping == null || !mapping.dimensions.contains(world.provider.getDimension())) {
            throw new IllegalStateException("Configure an exact Recurrent Complex template for " + stage + " in this dimension");
        }
        if (!runtime.isLoaded() || runtime.isWritePending() || runtime.data().requiresMigration()
                || runtime.data().getReadError() != null) {
            throw new IllegalStateException("Military simulation is busy or requires recovery");
        }
        int[] size = sizes.get(mapping.id);
        SiteBounds bounds = new SiteBounds(world.provider.getDimension(), origin,
                origin.add(size[0] - 1, size[1] - 1, size[2] - 1));
        if (!loaded(world, bounds) || !world.getWorldBorder().contains(bounds.min)
                || !world.getWorldBorder().contains(bounds.max) || bounds.min.getY() < 0
                || bounds.max.getY() >= world.getHeight() || conflict(world, bounds) || protectedFootprint(world, bounds)) {
            throw new IllegalStateException("RC footprint must be loaded, inside the world and clear of claims");
        }
        if (provider.hasPlacementIn(world, bounds)) {
            throw new IllegalStateException("RC footprint overlaps a saved placement");
        }
        NBTTagCompound binding = new NBTTagCompound();
        binding.setInteger("Dimension", world.provider.getDimension());
        binding.setLong("Origin", origin.toLong());
        binding.setUniqueId("Facility", facility);
        binding.setString("Template", mapping.id);
        binding.setString("Faction", mapping.faction);
        binding.setString("Archetype", mapping.archetype);
        binding.setLong("Max", bounds.max.toLong());
        NBTTagCompound anchors = new NBTTagCompound();
        for (Map.Entry<String, BlockPos> anchor : mapping.anchors.entrySet()) {
            // Manual RC generation uses the ORIGINAL transform and the requested lower corner.
            anchors.setLong(anchor.getKey(), origin.add(anchor.getValue()).toLong());
        }
        binding.setTag("Anchors", anchors);
        if (RcSiteConfig.STATION.equals(stage) && anchors.hasKey("repair", 4)) {
            binding.setBoolean("StationWindow", true);
        }
        journal.put(stage, binding);
        journal.flush(world);
        Placement placement = provider.generate(world, mapping.id, origin, seed);
        binding.setUniqueId("Placement", placement.id);
        journal.markDirty();
        journal.flush(world);
        admit(world, placement, mapping.faction, mapping.archetype, facility);
    }

    public String buildManual(WorldServer world, String template, BlockPos origin)
            throws ReflectiveOperationException {
        if (world == null || world.isRemote || !runtime.belongsToServer(world)) {
            throw new IllegalArgumentException("Manual RC building requires this server's world");
        }
        RcSiteConfig.Site mapping = config.sites.get(template);
        if (mapping == null || !mapping.manual || mapping.natural) {
            throw new IllegalArgumentException("Template is not configured as manual-only");
        }
        if (!mapping.dimensions.contains(world.provider.getDimension())) {
            throw new IllegalArgumentException("Manual template is not enabled in this dimension");
        }
        if (provider == null || !sizes.containsKey(template)) {
            throw new IllegalStateException("Recurrent Complex manual builder is unavailable");
        }
        if (!runtime.isLoaded() || runtime.isWritePending() || runtime.data().requiresMigration()
                || runtime.data().getReadError() != null) {
            throw new IllegalStateException("Military simulation is busy or requires recovery");
        }

        int[] size = sizes.get(template);
        SiteBounds bounds = new SiteBounds(world.provider.getDimension(), origin,
                origin.add(size[0] - 1, size[1] - 1, size[2] - 1));
        if (bounds.min.getY() < 0 || bounds.max.getY() >= world.getHeight()
                || !world.getWorldBorder().contains(bounds.min) || !world.getWorldBorder().contains(bounds.max)) {
            throw new IllegalArgumentException("Manual RC footprint is outside the world border or build height");
        }

        Journal journal = Journal.get(world);
        String key = "manual/" + template + "/" + world.provider.getDimension() + "/" + origin.toLong();
        NBTTagCompound saved = journal.binding(key);
        if (!saved.isEmpty()) {
            if (!saved.getBoolean("Manual") || saved.getInteger("Dimension") != world.provider.getDimension()
                    || saved.getLong("Origin") != origin.toLong() || !template.equals(saved.getString("Template"))) {
                throw new IllegalStateException("Manual RC binding conflicts with the requested placement");
            }
            Placement existing = provider.lookup(world, saved.getUniqueId("Placement"));
            if (existing == null || !existing.complete || !template.equals(existing.template)
                    || existing.bounds.dimension != bounds.dimension
                    || !bounds.min.equals(existing.bounds.min) || !bounds.max.equals(existing.bounds.max)
                    || !provider.matchesManual(world, existing.id, template)) {
                throw new IllegalStateException("RECONCILE_NEEDED: saved manual RC receipt is missing or invalid");
            }
            admit(world, existing, mapping.faction, mapping.archetype, saved.getUniqueId("Facility"));
            return "Existing manual RC placement " + existing.id + " at " + bounds.min
                    + "; faction admission is being reconciled.";
        }

        if (!loaded(world, bounds) || conflict(world, bounds) || protectedFootprint(world, bounds)) {
            throw new IllegalArgumentException(
                    "Manual RC footprint must be loaded and clear of claims and protected regions");
        }

        long seed = uuid("manual-rc/" + template + "/" + world.provider.getDimension() + "/" + origin.toLong())
                .getMostSignificantBits();
        Placement placement = provider.generate(world, template, origin, seed);
        if (!placement.complete || !template.equals(placement.template)
                || placement.bounds.dimension != bounds.dimension
                || !bounds.min.equals(placement.bounds.min) || !bounds.max.equals(placement.bounds.max)
                || !provider.matchesManual(world, placement.id, template)) {
            throw new IllegalStateException("RC did not produce the expected completed manual-only receipt");
        }

        UUID facility = uuid("rc:" + world.provider.getDimension() + ":" + placement.id);
        NBTTagCompound binding = new NBTTagCompound();
        binding.setBoolean("Manual", true);
        binding.setInteger("Dimension", world.provider.getDimension());
        binding.setLong("Origin", origin.toLong());
        binding.setUniqueId("Facility", facility);
        binding.setString("Template", template);
        binding.setString("Faction", mapping.faction);
        binding.setString("Archetype", mapping.archetype);
        binding.setLong("Max", bounds.max.toLong());
        binding.setUniqueId("Placement", placement.id);
        journal.put(key, binding);
        journal.flush(world);
        admit(world, placement, mapping.faction, mapping.archetype, facility);
        return "Committed manual RC placement " + placement.id + " at " + bounds.min
                + "; faction admission is being reconciled.";
    }

    public static NBTTagCompound binding(WorldServer world, String stage, UUID facility) {
        NBTTagCompound binding = Journal.get(world).binding(stage);
        return binding.getInteger("Dimension") == world.provider.getDimension()
                && facility.equals(binding.getUniqueId("Facility"))
                && binding.hasUniqueId("Placement") ? binding : new NBTTagCompound();
    }

    public static BlockPos anchor(WorldServer world, String stage, UUID facility, String key, BlockPos legacy) {
        NBTTagCompound anchors = binding(world, stage, facility).getCompoundTag("Anchors");
        return anchors.hasKey(key, 4) ? BlockPos.fromLong(anchors.getLong(key)) : legacy;
    }

    public NBTTagCompound receipt(WorldServer world, String stage, UUID facility, UUID job) {
        NBTTagCompound binding = binding(world, stage, facility);
        if (binding.isEmpty()) return null;
        SimulationData.Site site = runtime.isLoaded() ? runtime.data().getSite(facility) : null;
        boolean ready = site != null;
        String hash = digest(binding.getString("Template") + "|" + binding.getUniqueId("Placement") + "|" + facility);
        NBTTagCompound outcome = new NBTTagCompound();
        outcome.setString("id", job.toString());
        outcome.setString("facility", facility.toString());
        outcome.setInteger("revision", 1);
        outcome.setString("hash", hash);
        outcome.setString("status", ready ? "COMPLETE" : "CHECKING");
        if (ready) outcome.setString("receipt", hash);
        return outcome;
    }

    @SubscribeEvent
    public void chunkLoaded(ChunkEvent.Load event) {
        enqueue(event.getWorld(), event.getChunk().getPos());
    }

    @SubscribeEvent
    public void chunkPopulated(PopulateChunkEvent.Post event) {
        enqueue(event.getWorld(), new ChunkPos(event.getChunkX(), event.getChunkZ()));
    }

    private static boolean isCustomNpc(net.minecraft.entity.Entity entity) {
        net.minecraft.util.ResourceLocation registryId = net.minecraft.entity.EntityList.getKey(entity);
        return registryId != null && "customnpcs:customnpc".equals(registryId.toString());
    }

    @SubscribeEvent(priority = net.minecraftforge.fml.common.eventhandler.EventPriority.LOWEST)
    public void troopTarget(net.minecraftforge.event.entity.living.LivingSetAttackTargetEvent event) {
        net.minecraft.entity.EntityLivingBase actor = event.getEntityLiving();
        if (!runtime.ownsWorld(actor.world) || event.getTarget() == null
                || !(actor instanceof EntityLiving)) return;
        net.minecraft.entity.EntityLiving troop = (net.minecraft.entity.EntityLiving) actor;
        net.minecraft.entity.EntityLivingBase target = event.getTarget();
        if (runtime.belongsToServer(troop.world)) {
            if (!permitsTroopTarget(troop, target)) troop.setAttackTarget(null);
            else observeEscalationContact(null, troop, target);
        } else if (troop.getEntityData().hasUniqueId(SiteDeployment.SLOT_SITE) || isCustomNpc(troop)) {
            ((WorldServer) troop.world).getMinecraftServer().addScheduledTask(() -> {
                if (runtime.belongsToServer(troop.world) && !troop.isDead && troop.getAttackTarget() == target
                        && !permitsTroopTarget(troop, target)) troop.setAttackTarget(null);
            });
        }
    }

    @SubscribeEvent(priority = net.minecraftforge.fml.common.eventhandler.EventPriority.HIGHEST)
    public void troopAttack(net.minecraftforge.event.entity.living.LivingAttackEvent event) {
        net.minecraft.entity.Entity source = event.getSource().getTrueSource();
        if (source == null || !runtime.ownsWorld(source.world)
                || !runtime.ownsWorld(event.getEntityLiving().world)) return;
        if (source.getEntityData().hasUniqueId("RdpMcHeliCrewVehicle")) {
            if (!McHeliGround.permitsCrewDamage(source, event.getEntityLiving())) event.setCanceled(true);
        } else if (!permitsTroopTarget(source, event.getEntityLiving())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = net.minecraftforge.fml.common.eventhandler.EventPriority.LOWEST)
    public void terrainDamage(net.minecraftforge.event.entity.living.LivingHurtEvent event) {
        if (provider == null || !runtime.isLoaded() || event.isCanceled()
                || !(event.getEntityLiving() instanceof net.minecraft.entity.EntityLiving)
                || !runtime.belongsToServer(event.getEntity().world)) return;
        Entity attacker = event.getSource().getTrueSource();
        deployment.report((WorldServer) event.getEntity().world,
                (net.minecraft.entity.EntityLiving) event.getEntityLiving(), attacker);
        observeEscalationContact(null, event.getEntityLiving(), attacker);
    }

    public UUID observeEscalationContact(String template, Entity defender, Entity subject) {
        FactionCore core = FactionCore.INSTANCE;
        if (core == null || core.getEventScheduler() == null || defender == null || subject == null || !(defender.world instanceof WorldServer)
                || defender.world != subject.world || !runtime.belongsToServer(defender.world)
                || !runtime.isLoaded() || !defender.isEntityAlive() || !subject.isEntityAlive()) return null;
        SimulationData.Asset asset = runtime.activeAsset(defender);
        if (asset == null || !localCombatRole(asset) || runtime.data().getActor(asset.id) == null) return null;
        SimulationData.Site site = runtime.data().getSite(asset.siteId);
        if (site == null || !site.owner.equals(asset.owner) || !runtime.data().canUseSite(site.id)
                || !site.bounds.contains(defender.getPosition()) || !matchesEscalationContact(site, subject)) return null;
        SimulationData.Asset opponent = runtime.activeAsset(subject);
        boolean factionContact = opponent != null;
        if (factionContact && template == null) {
            long now = ((WorldServer) defender.world).getMinecraftServer().getWorld(0).getTotalWorldTime();
            runtime.war().observeFactionContact(site, opponent, now);
        }
        if (!core.getEventScheduler().usesCombatContacts()) return null;
        String value = escalationContactType(subject);
        return core.getEventScheduler().offerCombatContact(template, (WorldServer) defender.world,
                site, subject, factionContact, value);
    }

    public String escalationContactType(Entity subject) {
        SimulationData.Asset opponent = runtime.activeAsset(subject);
        net.minecraft.util.ResourceLocation registryId = net.minecraft.entity.EntityList.getKey(subject);
        if (opponent != null) return opponent.owner;
        return registryId == null ? null : registryId.getNamespace();
    }

    public boolean matchesEscalationContact(SimulationData.Site site, Entity subject) {
        if (subject instanceof EntityPlayer || !subject.isEntityAlive() || !site.bounds.contains(subject.getPosition())) {
            return false;
        }
        SimulationData.Asset opponent = runtime.activeAsset(subject);
        if (opponent != null) return runtime.data().getActor(opponent.id) != null
                && FactionCore.INSTANCE.areHostile(site.owner, opponent.owner)
                && !runtime.war().blocksLocalEngagement(site.owner, opponent.owner);
        return net.minecraft.entity.EntityList.getKey(subject) != null && SiteOperations.faction(FactionCore.INSTANCE, subject) == null
                && SiteCombat.isEnvironmentalThreat(subject);
    }

    @SubscribeEvent
    public void mount(net.minecraftforge.event.entity.EntityMountEvent event) {
        if (!event.isMounting() || event.getWorldObj().isRemote || event.getEntityBeingMounted() == null) return;
        Entity rider = event.getEntityMounting();
        Entity mount = event.getEntityBeingMounted();
        if (net.minecraftforge.fml.common.Loader.isModLoaded("mcheli")) {
            Entity ground = McHeliGround.mountedVehicle(mount);
            if (ground != null && ParkedVehicleAccess.mcheliAssigned(ground)) {
                if (!(rider instanceof EntityPlayer ? McHeliGround.mayUse(ground, (EntityPlayer) rider)
                        : McHeliGround.permittedCrewMount(rider, mount)
                        || McHeliGround.permittedPassengerMount(rider, mount))) event.setCanceled(true);
                return;
            }
        }
        if (ParkedVehicleAccess.managed(mount)
                && (!(rider instanceof EntityPlayer)
                || !ParkedVehicleAccess.permitted(mount, (EntityPlayer) rider))) event.setCanceled(true);
    }

    @SubscribeEvent
    public void worldUnloaded(net.minecraftforge.event.world.WorldEvent.Unload event) {
        discovery.remove(event.getWorld());
        scans.remove(event.getWorld());
        naturalSites.remove(event.getWorld());
        if (event.getWorld() instanceof WorldServer) {
            localDefenders.remove(event.getWorld());
            localThreats.remove(event.getWorld());
            operations.unload((WorldServer) event.getWorld());
            nuclear.unload((WorldServer) event.getWorld());
            deployment.unload((WorldServer) event.getWorld());
        }
    }

    private void enqueue(World world, ChunkPos pos) {
        if (world instanceof WorldServer) {
            LinkedHashSet<ChunkPos> queue = discovery.computeIfAbsent((WorldServer) world, ignored -> new LinkedHashSet<>());
            if (queue.size() < settings.discoveryQueueLimit) queue.add(pos);
        }
    }

    private void updateLocalPlayerDefense(WorldServer world) {
        FactionCore core = FactionCore.INSTANCE;
        if (core == null || world.playerEntities.isEmpty()) return;
        for (EntityPlayer player : world.playerEntities) {
            if (!player.isEntityAlive()) continue;
            net.minecraft.util.math.AxisAlignedBB area = player.getEntityBoundingBox().grow(16D, 8D, 16D);
            for (net.minecraft.entity.EntityLiving defender : world.getEntitiesWithinAABB(
                    net.minecraft.entity.EntityLiving.class, area, entity -> entity != null
                            && entity.isEntityAlive() && entity.getAttackTarget() == null)) {
                SimulationData.Asset asset = runtime.activeAsset(defender);
                if (asset == null || !localCombatRole(asset) || runtime.data().getActor(asset.id) == null
                        || isCustomNpc(defender) && !runtime.isVerifiedCustomNpc(defender)
                        || !defender.canEntityBeSeen(player)) continue;
                if (permitsTroopTarget(defender, player)) StructureDefenseController.engage(defender, player, asset);
            }
        }
    }

    public void trackLocalDefender(EntityLiving entity, SimulationData.Asset asset) {
        if (!localCombatRole(asset) || !(entity.world instanceof WorldServer) || entity.isDead) return;
        WorldServer world = (WorldServer) entity.world;
        if (!runtime.belongsToServer(world)) return;
        LinkedHashMap<UUID, EntityLiving> queue = localDefenders.computeIfAbsent(world, ignored -> new LinkedHashMap<>());
        if (queue.size() < 4096) queue.put(entity.getUniqueID(), entity);
    }

    boolean hasLocalThreat(WorldServer world, SimulationData.Site site) {
        Map<UUID, Long> threats = localThreats.get(world);
        return threats != null && threats.getOrDefault(site.id, 0L) > world.getTotalWorldTime();
    }

    private void updateLocalMobDefense(WorldServer world) {
        long now = world.getTotalWorldTime();
        Map<UUID, Long> threats = localThreats.computeIfAbsent(world, ignored -> new HashMap<>());
        if (now % 20 == 0) threats.values().removeIf(expires -> expires <= now);
        LinkedHashMap<UUID, EntityLiving> queue = localDefenders.get(world);
        if (queue == null) return;
        FactionCore core = FactionCore.INSTANCE;
        boolean scanFactionContacts = core != null && core.getEventScheduler() != null
                && core.getEventScheduler().usesCombatContacts();
        int budget = Math.min(16, queue.size());
        for (int i = 0; i < budget; i++) {
            Iterator<EntityLiving> rows = queue.values().iterator();
            EntityLiving defender = rows.next();
            rows.remove();
            if (defender.isDead || !defender.isAddedToWorld() || defender.world != world) continue;
            queue.put(defender.getUniqueID(), defender);
            SimulationData.Asset asset = runtime.activeAsset(defender);
            if (asset == null || !localCombatRole(asset)) continue;
            if (now % 20 == 0 && runtime.war().awaitsLocalContacts(asset.owner, now)) {
                observeNearbyWarContacts(world, defender, asset, now);
            }
            EntityLivingBase target = defender.getAttackTarget();
            if (target != null) {
                if (permitsTroopTarget(defender, target)) {
                    if (SiteCombat.isEnvironmentalThreat(target)) threats.put(asset.siteId, now + 100);
                    continue;
                }
                defender.setAttackTarget(null);
            }
            if (NativeActorProviders.hasCallOfTheHive(defender)) continue;
            EntityLivingBase threat = world.getEntitiesWithinAABB(EntityLivingBase.class,
                    defender.getEntityBoundingBox().grow(16D, 8D, 16D),
                    candidate -> candidate != defender && !(candidate instanceof EntityPlayer)
                            && (SiteCombat.isEnvironmentalThreat(candidate)
                            || scanFactionContacts && runtime.activeAsset(candidate) != null)
                            && permitsTroopTarget(defender, candidate) && defender.canEntityBeSeen(candidate))
                    .stream().min(Comparator.<EntityLivingBase>comparingDouble(defender::getDistanceSq)
                            .thenComparing(EntityLivingBase::getUniqueID)).orElse(null);
            if (threat != null) {
                EntityLiving nearest = nearestLocalDefender(world, queue, asset.siteId, threat);
                if (nearest != null && StructureDefenseController.engage(nearest, threat, runtime.activeAsset(nearest))) {
                    threats.put(asset.siteId, now + 100);
                }
            }
        }
    }

    private EntityLiving nearestLocalDefender(WorldServer world, Map<UUID, EntityLiving> tracked,
                                              UUID site, EntityLivingBase threat) {
        return world.getEntitiesWithinAABB(EntityLiving.class, threat.getEntityBoundingBox().grow(16D, 8D, 16D),
                defender -> defender != threat && tracked.containsKey(defender.getUniqueID())
                        && defender.isEntityAlive() && defender.getAttackTarget() == null
                        && !NativeActorProviders.hasCallOfTheHive(defender)
                        && defender.getEntityBoundingBox().grow(16D, 8D, 16D).intersects(threat.getEntityBoundingBox())
                        && isLocalDefenderAt(defender, site) && permitsTroopTarget(defender, threat)
                        && defender.canEntityBeSeen(threat))
                .stream().min(Comparator.<EntityLiving>comparingDouble(threat::getDistanceSq)
                        .thenComparing(EntityLiving::getUniqueID)).orElse(null);
    }

    private boolean isLocalDefenderAt(EntityLiving defender, UUID site) {
        SimulationData.Asset asset = runtime.activeAsset(defender);
        return asset != null && site.equals(asset.siteId) && localCombatRole(asset);
    }

    private void observeNearbyWarContacts(WorldServer world, EntityLiving defender, SimulationData.Asset asset, long now) {
        SimulationData.Site site = runtime.data().getSite(asset.siteId);
        if (site == null || !site.owner.equals(asset.owner) || !runtime.data().canUseSite(site.id)
                || !site.bounds.contains(defender.getPosition()) || runtime.data().getActor(asset.id) == null
                || NativeActorProviders.hasCallOfTheHive(defender)) return;
        for (EntityLiving opponent : world.getEntitiesWithinAABB(EntityLiving.class,
                defender.getEntityBoundingBox().grow(16D, 8D, 16D),
                candidate -> candidate != defender && candidate.isEntityAlive() && site.bounds.contains(candidate.getPosition()))) {
            SimulationData.Asset participant = runtime.activeAsset(opponent);
            if (participant != null && runtime.data().getActor(participant.id) != null
                    && permitsTroopTarget(defender, opponent) && defender.canEntityBeSeen(opponent)) {
                runtime.war().observeFactionContact(site, participant, now);
            }
        }
    }

    public void tick(WorldServer world) {
        if (runtime.data().requiresMigration() || runtime.data().getReadError() != null) return;
        if (world.getTotalWorldTime() % 20 == 0) replayTechguns(world);
        processPendingTechguns(world);
        if (world.getTotalWorldTime() % 20 == 0) {
            HbmStructureTurrets.enrollLoadedFactionTurrets(world);
            if (nuclear != null) nuclear.reconcileLoadedSiloPads(world);
        }
        updateLocalMobDefense(world);
        if (world.getTotalWorldTime() % 20 == 0) updateLocalPlayerDefense(world);
        try {
            operations.prune(world);
            nuclear.prune(world);
            deployment.reconcile(world);
            if (runtime.isWritePending()) return;
            if (!config.registeredRosters.isEmpty() && world.getTotalWorldTime() % 20 == 0) {
                deployRegisteredRosters(world);
            }
            if (provider == null || runtime.isWritePending()) return;
            if (settings.nuclearEscalation && world.getTotalWorldTime() % 20 == 0) nuclear.tickRecon(world);
            Journal journal = Journal.get(world);
            for (NBTTagCompound binding : journal.in(world)) {
                UUID id = binding.getUniqueId("Facility");
                Placement placement = provider.lookup(world, binding.getUniqueId("Placement"));
                if (placement == null || !placement.template.equals(binding.getString("Template"))) continue;
                if (runtime.data().getSite(id) == null && loaded(world, placement.bounds)) {
                    admit(world, placement, binding.getString("Faction"), binding.getString("Archetype"), id);
                }
                if (runtime.isWritePending()) return;
                process(world, placement, config.sites.get(placement.template), id);
                if (runtime.isWritePending()) return;
            }
            if (config.sites.values().stream().noneMatch(site -> site.natural || site.manual)) return;
            LinkedHashMap<UUID, Placement> known = naturalSites.computeIfAbsent(world,
                    ignored -> new LinkedHashMap<>());
            int budget = Math.min(settings.naturalSitesPerTick, known.size());
            for (int i = 0; i < budget; i++) {
                Iterator<Map.Entry<UUID, Placement>> next = known.entrySet().iterator();
                Map.Entry<UUID, Placement> row = next.next();
                UUID id = row.getKey();
                Placement placement = row.getValue();
                next.remove();
                if (loaded(world, placement.bounds)) {
                    known.put(id, placement);
                    process(world, placement, config.sites.get(placement.template), id);
                    if (runtime.isWritePending()) return;
                }
            }

            LinkedHashSet<ChunkPos> queue = discovery.computeIfAbsent(world, ignored -> new LinkedHashSet<>());
            if (queue.isEmpty() && world.getTotalWorldTime() % 20 == 0) {
                Iterator<net.minecraft.world.chunk.Chunk> scan = scans.get(world);
                if (scan == null || !scan.hasNext()) {
                    scan = new ArrayList<>(world.getChunkProvider().getLoadedChunks()).iterator();
                    scans.put(world, scan);
                }
                for (int i = 0; i < 4 && scan.hasNext(); i++) queue.add(scan.next().getPos());
            }
            Iterator<ChunkPos> iterator = queue.iterator();
            if (!iterator.hasNext()) return;
            ChunkPos chunk = iterator.next();
            iterator.remove();
            if (world.getChunkProvider().getLoadedChunk(chunk.x, chunk.z) == null) return;
            try (Stream<Object> entries = provider.entries(world, chunk)) {
                Iterator<Object> rows = entries.iterator();
                while (rows.hasNext()) {
                    Object row = rows.next();
                    for (RcSiteConfig.Site mapping : config.sites.values()) {
                        if (!mapping.dimensions.contains(world.provider.getDimension())
                                || !(mapping.natural && provider.matchesNatural(row, mapping.id)
                                || (mapping.natural || mapping.manual || mapping.anchors.containsKey("nuclear_target")
                                    || mapping.nuclear != null && mapping.nuclear.doomsday)
                                    && provider.matchesManual(row, mapping.id))) continue;
                        Placement placement = provider.read(world, row);
                        if (!placement.complete || journal.uses(placement.id)) break;
                        UUID id = uuid("rc:" + placement.bounds.dimension + ":" + placement.id);
                        if (runtime.data().getSite(id) == null && loaded(world, placement.bounds)) {
                            admit(world, placement, mapping.faction, mapping.archetype, id);
                        }
                        if (runtime.data().getSite(id) != null && known.size() < 512
                                && loaded(world, placement.bounds)) known.putIfAbsent(id, placement);
                        if (!runtime.isWritePending() && !known.containsKey(id)) process(world, placement, mapping, id);
                        if (runtime.isWritePending()) return;
                        break;
                    }
                }
            }
        } catch (ReflectiveOperationException | LinkageError failure) {
            status = "RC placement API failed: " + failure;
            LOG.error(status, failure);
            provider = null;
        }
    }

    private void deployRegisteredRosters(WorldServer world) throws ReflectiveOperationException {
        int dimension = world.provider.getDimension();
        for (SimulationData.Site site : runtime.data().getSites()) {
            if (site.bounds.dimension != dimension || !runtime.data().canUseSite(site.id)) continue;
            if (com.rdp.militarycore.testing.QuickCombatTest.TEMPLATE.equals(site.authoredTemplate)) continue;
            for (RcSiteConfig.Site roster : config.registeredRosters.values()) {
                if (!roster.dimensions.contains(dimension) || !roster.faction.equals(site.owner)
                        || !roster.archetype.equals(site.archetype) || !loaded(world, site.bounds)) continue;
                Placement placement = new Placement(site.id, roster.id, site.bounds, null, true);
                deployment.tick(world, null, placement, roster, null, site);
                if (runtime.isWritePending()) return;
                if (roster.defense != null) operations.tick(world, null, placement, roster, null, site);
            }
        }
    }

    private void replayTechguns(WorldServer world) {
        List<TechgunsPlacementJournal.Receipt> rows = TechgunsPlacementJournal.get(world).receipts();
        int dimension = world.provider.getDimension();
        int start = techgunsReplayOffsets.getOrDefault(dimension, 0);
        if (start >= rows.size()) start = 0;
        int end = Math.min(rows.size(), start + 16);
        for (int i = start; i < end && pendingTechguns.size() < 512; i++) {
            TechgunsPlacementJournal.Receipt row = rows.get(i);
            if (row.bounds.dimension == dimension && loaded(world, row.bounds)) {
                onTechgunsStructurePlaced(new TechgunsStructurePlacedEvent(world, row.structure, row.bounds));
            }
        }
        techgunsReplayOffsets.put(dimension, end >= rows.size() ? 0 : end);
    }

    /** Read the owning journals directly so a missing assignment has an actionable reason. */
    public List<String> inspectAssignments(WorldServer world, BlockPos at) {
        List<String> rows = new java.util.ArrayList<>();
        rows.add("Assignment configuration " + path + "\n" + status());
        rows.add("HBM native worldgen UNAVAILABLE\nNo verified placement callback is implemented. "
                + "The disabled hbm_facility_example binding cannot assign native HBM structures. "
                + "HBM oil and silo templates placed through RC use the RC mappings below.");
        for (TechgunsPlacementJournal.Receipt receipt : TechgunsPlacementJournal.get(world).receipts()) {
            if (receipt.bounds.dimension != world.provider.getDimension()
                    || receipt.bounds.min.distanceSq(at) > 262144 || rows.size() >= 40) continue;
            ConfigSnapshot.StructureBinding mapping = structureBindings.get(receipt.structure);
            SimulationData.Site site = runtime.data().getSite(receipt.id);
            rows.add("Techguns " + receipt.structure + " at " + receipt.bounds.min + "\n"
                    + (site != null ? "ASSIGNED " + site.owner + " / " + site.id
                    : mapping == null ? "UNMAPPED in v2/structures.json"
                    : conflict(world, expand(receipt.bounds, mapping.claimPaddingBlocks)) ? "BLOCKED by an overlapping site or player claim"
                    : "PENDING for rdp:" + mapping.ownerFaction + " / loaded=" + loaded(world, receipt.bounds)));
        }
        if (provider == null) {
            rows.add("RC journal UNAVAILABLE. Check mapping configuration and provider errors above.");
            return rows;
        }
        Set<UUID> seen = new HashSet<>();
        try {
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                ChunkPos chunk = new ChunkPos((at.getX() >> 4) + x, (at.getZ() >> 4) + z);
                if (world.getChunkProvider().getLoadedChunk(chunk.x, chunk.z) == null) continue;
                try (Stream<Object> entries = provider.entries(world, chunk)) {
                    for (Object entry : entries.limit(64).toArray()) {
                        Placement placement = provider.read(world, entry);
                        if (!seen.add(placement.id) || rows.size() >= 64) continue;
                        UUID id = uuid("rc:" + placement.bounds.dimension + ":" + placement.id);
                        SimulationData.Site site = runtime.data().getSite(id);
                        // Campaign bindings may use their own facility identity.
                        if (site == null) {
                            for (NBTTagCompound binding : Journal.get(world).in(world)) {
                                if (placement.id.equals(binding.getUniqueId("Placement"))) {
                                    site = runtime.data().getSite(binding.getUniqueId("Facility"));
                                    break;
                                }
                            }
                        }
                        RcSiteConfig.Site mapping = config.sites.get(placement.template);
                        rows.add("RC " + placement.template + " at " + placement.bounds.min + "\n"
                                + (site != null ? "ASSIGNED " + site.owner + " / " + site.id
                                : mapping == null ? "UNMAPPED in v3/recurrent-complex-sites.json"
                                : !mapping.dimensions.contains(world.provider.getDimension()) ? "BLOCKED in this dimension"
                                : !placement.complete ? "PENDING incomplete RC placement"
                                : conflict(world, placement.bounds) ? "BLOCKED by an overlapping site or player claim"
                                : "PENDING for " + mapping.faction + " / loaded=" + loaded(world, placement.bounds)));
                    }
                }
            }
        } catch (ReflectiveOperationException | RuntimeException failure) {
            rows.add("RC journal read failed " + failure);
        }
        if (seen.isEmpty()) rows.add("No RC placement receipts in the loaded chunks around you.");
        rows.add("Techguns buildings generated before receipt tracking was installed have no replay receipt. "
                + "Their ownership cannot be inferred from nearby blocks.");
        return rows;
    }

    public void rescanAssignments(WorldServer world, BlockPos at) {
        if (!runtime.belongsToServer(world)) throw new IllegalStateException("Use the owning server thread");
        LinkedHashSet<ChunkPos> queue = discovery.computeIfAbsent(world, ignored -> new LinkedHashSet<>());
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            ChunkPos chunk = new ChunkPos((at.getX() >> 4) + x, (at.getZ() >> 4) + z);
            if (world.getChunkProvider().getLoadedChunk(chunk.x, chunk.z) != null
                    && queue.size() < settings.discoveryQueueLimit) queue.add(chunk);
        }
        techgunsReplayOffsets.put(world.provider.getDimension(), 0);
        replayTechguns(world);
    }

    private void processPendingTechguns(WorldServer world) {
        if (runtime.isWritePending()) return;
        Iterator<Map.Entry<UUID, TechgunsPlacement>> iterator = pendingTechguns.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, TechgunsPlacement> entry = iterator.next();
            TechgunsPlacement placement = entry.getValue();
            if (placement.bounds.dimension != world.provider.getDimension()) continue;
            ConfigSnapshot.StructureBinding mapping = structureBindings.get(placement.structure);
            if (mapping == null || runtime.data().getSite(placement.id) != null) {
                iterator.remove();
                techgunsRetryAfter.remove(placement.id);
                return;
            }
            if (techgunsInFlight.contains(placement.id)
                    || techgunsRetryAfter.getOrDefault(placement.id, 0L) > world.getTotalWorldTime()) continue;
            SiteBounds bounds;
            try {
                bounds = expand(placement.bounds, mapping.claimPaddingBlocks);
            } catch (IllegalArgumentException invalidBounds) {
                iterator.remove();
                status = "Techguns ownership bounds invalid for " + placement.structure + ": "
                        + invalidBounds.getMessage();
                LOG.warn(status, invalidBounds);
                return;
            }
            // Placement callbacks can arrive before admission, or remain queued across chunk unloads.
            // Check the complete claim, including configured padding, without loading missing chunks.
            if (!loaded(world, bounds)) continue;
            if (conflict(world, bounds)) {
                iterator.remove();
                techgunsRetryAfter.remove(placement.id);
                status = "Techguns ownership conflict for " + placement.structure + " at " + bounds.min;
                LOG.warn(status);
                return;
            }
            SimulationData.Site site = new SimulationData.Site(placement.id, bounds, mapping.siteArchetype,
                    "rdp:" + mapping.ownerFaction, 0);
            BlockPos center = new BlockPos(bounds.min.getX() + (bounds.max.getX() - bounds.min.getX()) / 2,
                    bounds.min.getY() + (bounds.max.getY() - bounds.min.getY()) / 2,
                    bounds.min.getZ() + (bounds.max.getZ() - bounds.min.getZ()) / 2);
            techgunsInFlight.add(placement.id);
            runtime.submit(() -> runtime.data().registerAuthoredSite(site,
                    "rdp.site.techguns_" + placement.structure.toLowerCase(java.util.Locale.ROOT),
                    SimulationData.ZoneKind.PERIMETER, center)).whenComplete((result, failure) -> {
                techgunsInFlight.remove(placement.id);
                if (failure != null) {
                    techgunsRetryAfter.put(placement.id, world.getTotalWorldTime() + 200);
                    status = "Techguns ownership failed for " + placement.structure + ": " + failure.getMessage();
                    LOG.error(status, failure);
                } else {
                    pendingTechguns.remove(placement.id);
                    techgunsRetryAfter.remove(placement.id);
                    status = "Techguns " + placement.structure + " claimed by " + site.owner + " " + result;
                    LOG.info(status);
                }
            });
            return;
        }
    }

    private static SiteBounds expand(SiteBounds bounds, int padding) {
        if (padding == 0) return bounds;
        return new SiteBounds(bounds.dimension,
                bounds.min.add(-padding, -padding, -padding),
                bounds.max.add(padding, padding, padding));
    }

    private void process(WorldServer world, Placement placement, RcSiteConfig.Site mapping, UUID id)
            throws ReflectiveOperationException {
        SimulationData.Site site = runtime.data().getSite(id);
        if (site != null && placement.complete && mapping != null && site.owner.equals(mapping.faction)
                && runtime.data().canUseSite(id) && loaded(world, placement.bounds)) {
            ensureResourceAccounts(mapping, id, world.getTotalWorldTime());
            int[] size = sizes.get(mapping.id);
            if (settings.nuclearEscalation) nuclear.track(world, provider, placement, mapping, size, site);
            enrollHbmTurrets(world, placement, mapping, size, site);
            operations.tick(world, provider, placement, mapping, size, site);
            deployment.tick(world, provider, placement, mapping, size, site);
        }
    }

    private void enrollHbmTurrets(WorldServer world, Placement placement, RcSiteConfig.Site mapping, int[] size,
                                  SimulationData.Site site) throws ReflectiveOperationException {
        for (Map.Entry<String, BlockPos> anchor : mapping.anchors.entrySet()) {
            if (!anchor.getKey().startsWith("hbm_turret_")) continue;
            BlockPos pos = provider.position(placement, anchor.getValue(), size);
            if (site.bounds.contains(pos)) HbmStructureTurrets.enroll(world, pos, site.id);
        }
    }

    private void ensureResourceAccounts(RcSiteConfig.Site mapping, UUID site, long now) {
        if (mapping.abstractResources.isEmpty()) return;
        for (RcSiteConfig.ResourceField field : mapping.abstractResources) {
            String failureKey = site + "/" + field.resource;
            if (runtime.resourceWritePending()) return;
            if (resourceConfigurationFailures.contains(failureKey) || registeredResourceAccounts.contains(failureKey)) {
                continue;
            }
            try {
                runtime.registerResourceAccount(site, field.resource, field.initialReserve, field.capacity,
                        field.unitsPerInterval, field.intervalTicks, now).whenComplete((result, failure) -> {
                    if (failure != null || result == MilitaryResourceData.RegistrationResult.CAPACITY) {
                        resourceConfigurationFailures.add(failureKey);
                        LOG.error("Could not register abstract resource {} at site {}", field.resource, site,
                                failure == null ? new IllegalStateException("Military resource account capacity reached")
                                        : failure);
                        return;
                    }
                    registeredResourceAccounts.add(failureKey);
                    if (result == MilitaryResourceData.RegistrationResult.CREATED) {
                        LOG.info("Registered finite abstract resource {} at site {}", field.resource, site);
                    }
                });
            } catch (IllegalArgumentException | IllegalStateException failure) {
                resourceConfigurationFailures.add(failureKey);
                LOG.error("Could not register abstract resource {} at site {}", field.resource, site, failure);
            }
        }
    }

    private static BlockPos stationRepairMarker(WorldServer world, UUID id) {
        NBTTagCompound saved = binding(world, RcSiteConfig.STATION, id);
        NBTTagCompound anchors = saved.getCompoundTag("Anchors");
        return saved.getBoolean("StationWindow") && anchors.hasKey("repair", 4)
                ? BlockPos.fromLong(anchors.getLong("repair")) : null;
    }

    private void admit(WorldServer world, Placement placement, String faction, String archetype, UUID id) {
        if (runtime.data().getSite(id) != null || runtime.isWritePending()) return;
        if (conflict(world, placement.bounds)) {
            status = "RC ownership conflict for " + placement.template + " at " + placement.bounds.min;
            return;
        }
        if (!placement.complete) return;
        SimulationData.Site site = new SimulationData.Site(id, placement.bounds, archetype, faction, 0);
        NBTTagCompound factory = binding(world, RcSiteConfig.FACTORY, id);
        BlockPos stationRepair = stationRepairMarker(world, id);
        runtime.submit(() -> {
            if (stationRepair != null) return runtime.data().registerStationMaintenance(site, stationRepair);
            if (factory.isEmpty()) return runtime.data().registerSite(site);
            return runtime.data().registerAuthoredSite(site, RcSiteConfig.FACTORY, SimulationData.ZoneKind.STAFF,
                    BlockPos.fromLong(factory.getCompoundTag("Anchors").getLong("sensor")));
        })
                .whenComplete((result, failure) -> {
            status = failure == null ? "RC " + placement.template + " at " + placement.bounds.min + " " + result
                    : "RC faction assignment failed: " + failure.getMessage();
            LOG.info(status);
        });
    }

    private static boolean protectedFootprint(WorldServer world, SiteBounds bounds) throws ReflectiveOperationException {
        try {
            Class<?> protection = Class.forName("com.rdp.chunkrewriter.api.ProtectionAPI");
            return (Boolean) protection.getMethod("intersects", World.class, int.class, int.class, int.class,
                    int.class, int.class, int.class).invoke(null, world, bounds.min.getX(), bounds.min.getY(),
                    bounds.min.getZ(), bounds.max.getX(), bounds.max.getY(), bounds.max.getZ());
        } catch (ClassNotFoundException absent) {
            return false;
        }
    }

    private boolean conflict(WorldServer world, SiteBounds bounds) {
        if (ClaimRegistry.get(world).intersects(bounds)) return true;
        return runtime.data().getSites().stream().anyMatch(site -> overlaps(site.bounds, bounds));
    }

    private static boolean overlaps(SiteBounds first, SiteBounds second) {
        return first.dimension == second.dimension && first.min.getX() <= second.max.getX()
                && first.max.getX() >= second.min.getX() && first.min.getY() <= second.max.getY()
                && first.max.getY() >= second.min.getY() && first.min.getZ() <= second.max.getZ()
                && first.max.getZ() >= second.min.getZ();
    }

    static boolean loaded(WorldServer world, SiteBounds bounds) {
        for (int x = bounds.min.getX() >> 4; x <= bounds.max.getX() >> 4; x++) {
            for (int z = bounds.min.getZ() >> 4; z <= bounds.max.getZ() >> 4; z++) {
                if (world.getChunkProvider().getLoadedChunk(x, z) == null) return false;
            }
        }
        return true;
    }

    static UUID uuid(String text) {
        return UUID.nameUUIDFromBytes(text.getBytes(StandardCharsets.UTF_8));
    }

    private static String digest(String text) {
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(64);
            for (byte value : bytes) hex.append(Character.forDigit((value >>> 4) & 15, 16))
                    .append(Character.forDigit(value & 15, 16));
            return hex.toString();
        } catch (NoSuchAlgorithmException failure) {
            throw new IllegalStateException(failure);
        }
    }

    public static final class Journal extends WorldSavedData {
        private static final String ID = "rdp_military_rc_sites";
        private NBTTagCompound bindings = new NBTTagCompound();
        private NBTTagCompound operations = new NBTTagCompound();

        public Journal(String name) { super(name); }

        static Journal get(WorldServer world) {
            assert world.getMinecraftServer() != null;
            MapStorage storage = world.getMinecraftServer().getWorld(0).getPerWorldStorage();
            Journal journal = (Journal) storage.getOrLoadData(Journal.class, ID);
            if (journal == null) {
                journal = new Journal(ID);
                storage.setData(ID, journal);
            }
            return journal;
        }

        NBTTagCompound binding(String stage) { return bindings.getCompoundTag(stage); }

        void put(String stage, NBTTagCompound binding) {
            bindings.setTag(stage, binding);
            markDirty();
        }

        void flush(WorldServer world) {
            if (!isDirty()) return;
            WorldServer overworld = world.getMinecraftServer().getWorld(0);
            overworld.getPerWorldStorage().saveAllData();
            File saved = overworld.getSaveHandler().getMapFileFromName(ID);
            try {
                if (saved == null || !saved.isFile()) {
                    throw new IOException("Saved RC journal file is missing");
                }
                try (java.io.FileInputStream input = new java.io.FileInputStream(saved)) {
                    NBTTagCompound durable = CompressedStreamTools.readCompressed(input);
                    if (writeToNBT(new NBTTagCompound()).equals(durable.getCompoundTag("data"))) return;
                }
                throw new IOException("Saved data differs from the current journal");
            } catch (IOException failure) {
                throw new IllegalStateException("Could not confirm the persisted RC journal", failure);
            }

        }

        boolean uses(UUID id) {
            return bindings.getKeySet().stream().anyMatch(key -> id.equals(binding(key).getUniqueId("Placement")));
        }

        List<NBTTagCompound> in(WorldServer world) {
            List<NBTTagCompound> rows = new ArrayList<>();
            for (String key : bindings.getKeySet()) {
                NBTTagCompound row = binding(key);
                if (row.getInteger("Dimension") == world.provider.getDimension()
                        && row.hasUniqueId("Placement")) rows.add(row);
            }
            return rows;
        }

        NBTTagCompound operation(UUID site, String event, boolean create) {
            String key = site + "/" + event;
            if (create && !operations.hasKey(key, 10)) operations.setTag(key, new NBTTagCompound());
            return operations.getCompoundTag(key);
        }

        List<NBTTagCompound> operations(UUID site, String prefix) {
            String keyPrefix = site + "/" + prefix;
            List<NBTTagCompound> result = new ArrayList<>();
            for (String key : operations.getKeySet()) {
                if (key.startsWith(keyPrefix) && operations.hasKey(key, 10)) {
                    result.add(operations.getCompoundTag(key).copy());
                }
            }
            return result;
        }

        @Override public void readFromNBT(NBTTagCompound tag) {
            if ((tag.hasKey("Bindings") && !tag.hasKey("Bindings", 10))
                    || (tag.hasKey("Operations") && !tag.hasKey("Operations", 10))) {
                throw new IllegalArgumentException("RC journal fields must be compound tags");
            }
            boolean legacy = !tag.hasKey("Bindings") || !tag.hasKey("Operations");
            bindings = tag.getCompoundTag("Bindings");
            operations = tag.getCompoundTag("Operations");
            boolean normalizedFaction = false;
            for (String key : new HashSet<>(bindings.getKeySet())) {
                if (!bindings.hasKey(key, 10)) continue;
                NBTTagCompound binding = bindings.getCompoundTag(key);
                if (binding.hasKey("Faction")) {
                    if (!binding.hasKey("Faction", 8)) {
                        throw new IllegalArgumentException("RC binding faction must be a string");
                    }
                    String persisted = binding.getString("Faction");
                    String canonical = FactionIds.requireValid(persisted);
                    if (!persisted.equals(canonical)) {
                        binding.setString("Faction", canonical);
                        normalizedFaction = true;
                    }
                }
            }
            if (legacy || normalizedFaction) markDirty();
        }

        @Override public NBTTagCompound writeToNBT(NBTTagCompound tag) {
            tag.setTag("Bindings", bindings.copy());
            tag.setTag("Operations", operations.copy());
            return tag;
        }
    }

    public static RegisteredSites current() {
        assert FactionCore.INSTANCE.getSimulation() != null;
        return FactionCore.INSTANCE.getSimulation().registeredSites();
    }

    private static final class TechgunsPlacement {
        final UUID id;
        final String structure;
        final SiteBounds bounds;

        TechgunsPlacement(UUID id, String structure, SiteBounds bounds) {
            this.id = id;
            this.structure = structure;
            this.bounds = bounds;
        }
    }
}

