package com.rdp.militarycore;

import com.rdp.militarycore.faction.FactionRelation;
import com.rdp.militarycore.faction.FactionIds;
import com.rdp.militarycore.player.FactionPlayerCapability;
import com.rdp.militarycore.claims.ClaimRegistry;
import com.rdp.militarycore.command.CampaignRegistryCommand;
import com.rdp.militarycore.command.FactionCommand;
import com.rdp.militarycore.campaign.ArchitecturalProbe;
import com.rdp.militarycore.campaign.FieldStation;
import com.rdp.militarycore.campaign.LivingPerimeter;
import com.rdp.militarycore.campaign.OldFactory;
import com.rdp.militarycore.campaign.RducRelay;
import com.rdp.militarycore.config.V2ConfigLoader;
import com.rdp.militarycore.config.ConfigSnapshot;
import com.rdp.militarycore.ai.config.AiDirectorConfig;
import com.rdp.militarycore.config.V3Profile;
import com.rdp.militarycore.event.JsonEventScheduler;
import com.rdp.militarycore.handler.SiteAuthorization;
import com.rdp.militarycore.handler.VehicleAccessHandler;
import com.rdp.militarycore.integration.TechgunsBridge;
import com.rdp.militarycore.network.FactionNetworkRegistry;
import com.rdp.militarycore.projectile.CoreGuidedProjectile;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import com.rdp.militarycore.testing.FactionTestMenu;
import com.rdp.militarycore.testing.FactionTests;
import com.rdp.militarycore.world.EscalationEventHandler;
import com.rdp.militarycore.world.EscalationTracker;
import com.rdp.militarycore.world.FactionReconEventHandler;
import com.rdp.militarycore.world.FactionReconSavedData;
import com.rdp.militarycore.world.GameStagesGrantSink;
import com.rdp.militarycore.world.CoreIncidentReactions;
import net.minecraft.entity.Entity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerAboutToStartEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.event.FMLServerStartedEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppedEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppingEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.registry.EntityRegistry;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import java.util.Objects;
import java.io.File;
import java.io.IOException;

@Mod(
        modid = FactionCore.MOD_ID,
        name = FactionCore.MOD_NAME,
        version = FactionCore.VERSION,
        acceptedMinecraftVersions = "[1.12.2]",
        dependencies = "required-after:techguns;after:mcheli;after:modularui;required-after:gamestages;required-after:mixinbooter;after:rdpcore;after:ftbquests"
)
public final class FactionCore {
    private static final Logger LOGGER = LogManager.getLogger("rdp_military_core");
    public static final String MOD_ID = "rdp-military-core";
    public static final String MOD_NAME = "RDP Military Core";
    public static final String VERSION = "1.0.0";

    @Mod.Instance(MOD_ID)
    public static FactionCore INSTANCE;

    @SidedProxy(clientSide = "com.rdp.militarycore.client.ClientProxy",
            serverSide = "com.rdp.militarycore.CommonProxy")
    public static CommonProxy PROXY;

    private final FactionEventBus eventBus = new FactionEventBus();
    private final SiteAuthorization siteAuthorization = new SiteAuthorization(this);
    private final VehicleAccessHandler vehicleAccessHandler;
    private final TechgunsBridge techgunsBridge = new TechgunsBridge(this);
    private JsonEventScheduler eventScheduler;
    private EscalationEventHandler escalationEventHandler;
    private FactionReconEventHandler factionReconEventHandler;
    private boolean factionReconLoginHandlerRegistered;
    private CoreIncidentReactions incidentReactions;
    private FieldStation fieldStation;
    private OldFactory oldFactory;
    private ArchitecturalProbe architecturalProbe;
    private RducRelay rducRelay;
    private LivingPerimeter livingPerimeter;
    private SimulationRuntime simulation;
    private com.rdp.militarycore.warfare.WarfareRuntime warfare;

    public com.rdp.militarycore.warfare.WarfareRuntime warfare() { return warfare; }
    private com.rdp.militarycore.warfare.uid.UidRuntime uid;
    public com.rdp.militarycore.warfare.uid.UidRuntime uid() { return uid; }
    private FactionTests factionTests;
    private V2ConfigLoader v2Config;
    private java.nio.file.Path v3ProfilePath;
    private V3Profile v3Profile;

    public FactionCore() {
        vehicleAccessHandler = new VehicleAccessHandler(this);
    }

    @Mod.EventHandler
    public void preInitialize(FMLPreInitializationEvent event) {
        com.rdp.militarycore.warfare.AlertPacket.register();
        JsonEventScheduler.registerChunkLoading(this);
        if (Loader.isModLoaded("modularui")) FactionTestMenu.register();
        FactionPlayerCapability.register();
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "core_guided_projectile"),
                CoreGuidedProjectile.class, "core_guided_projectile", 1, this, 192, 3, true);
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "underground_interception_drill"),
                com.rdp.militarycore.warfare.uid.EntityUidDrill.class, "underground_interception_drill", 2, this, 96, 1, true);
        PROXY.registerRenderers();
        File eventDirectory = JsonEventScheduler.getEventsDirectory(
                event.getModConfigurationDirectory());
        v3ProfilePath = eventDirectory.getParentFile().toPath().resolve("v3").resolve("profile.json");
        try {
            JsonEventScheduler.installDefaultFiles(eventDirectory);
            eventScheduler = new JsonEventScheduler(eventDirectory);
            eventScheduler.load();
            escalationEventHandler = new EscalationEventHandler(
                    this::getGlobalEscalationTracker, new GameStagesGrantSink());
            factionReconEventHandler = new FactionReconEventHandler(this::getGlobalFactionReconData);
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Could not load RDP Military Core event definitions from " + eventDirectory,
                    exception);
        }
    }

    @Mod.EventHandler
    public void serverAboutToStart(FMLServerAboutToStartEvent event) {
        v2Config = new V2ConfigLoader(v3ProfilePath.getParent().resolveSibling("v2"));
        simulation = new SimulationRuntime(event.getServer(), v2Config,
                v3ProfilePath.getParent().resolve("ai"));
        MinecraftForge.EVENT_BUS.register(simulation);
        MinecraftForge.EVENT_BUS.register(simulation.registeredSites());
        try {
            warfare = new com.rdp.militarycore.warfare.WarfareRuntime(this, simulation,
                    v3ProfilePath.getParent().resolve("war-policy.json"));
            MinecraftForge.EVENT_BUS.register(warfare);
            uid = new com.rdp.militarycore.warfare.uid.UidRuntime(this, simulation);
            MinecraftForge.EVENT_BUS.register(uid);
        } catch (IOException | IllegalArgumentException failure) {
            LOGGER.error("Warfare policy rejected; fusion and terrain services disabled", failure);
        }
        factionTests = new FactionTests(this, event.getServer());
        MinecraftForge.EVENT_BUS.register(factionTests);
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        com.rdp.militarycore.integration.HbmStructureTurrets.registerAirTargets();
        v3Profile = null;
        try {
            V3Profile profile = readV3Profile();
            ConfigSnapshot snapshot = v2Config.validate();
            AiDirectorConfig ai = readAiConfiguration();
            applyConfiguration(snapshot, profile, ai, true);
            LOGGER.info("Loaded military configuration {}, AI {}, {}", snapshot.revision, ai.revision,
                    simulation.registeredSites().status());
        } catch (IOException error) {
            LOGGER.error("Military site or faction configuration rejected. Review config/rdp-military-core.", error);
        }
        escalationEventHandler.start(eventBus);
        eventScheduler.start(eventBus);
        FMLCommonHandler.instance().bus().register(escalationEventHandler);
        factionReconEventHandler.start(eventBus);
        if (!factionReconLoginHandlerRegistered) {
            FMLCommonHandler.instance().bus().register(factionReconEventHandler);
            factionReconLoginHandlerRegistered = true;
        }
        MinecraftForge.EVENT_BUS.register(siteAuthorization);
        FMLCommonHandler.instance().bus().register(siteAuthorization);
        vehicleAccessHandler.resolveOptionalVehicles();
        MinecraftForge.EVENT_BUS.register(vehicleAccessHandler);
        MinecraftForge.EVENT_BUS.register(techgunsBridge);
        if (Loader.isModLoaded("rdpcore") && CoreIncidentReactions.isAvailable()) {
            incidentReactions = new CoreIncidentReactions();
            MinecraftForge.EVENT_BUS.register(incidentReactions);
        }
        event.registerServerCommand(new com.rdp.militarycore.command.CheckpointCommand(this));
        event.registerServerCommand(new com.rdp.militarycore.command.WarfareCommand(this));
        CampaignRegistryCommand campaignRegistry = new CampaignRegistryCommand();
        event.registerServerCommand(campaignRegistry);
        fieldStation = new FieldStation();
        MinecraftForge.EVENT_BUS.register(fieldStation);
        event.registerServerCommand(fieldStation);
        oldFactory = new OldFactory();
        MinecraftForge.EVENT_BUS.register(oldFactory);
        event.registerServerCommand(oldFactory);
        architecturalProbe = new ArchitecturalProbe();
        FMLCommonHandler.instance().bus().register(architecturalProbe);
        event.registerServerCommand(architecturalProbe);
        rducRelay = new RducRelay();
        MinecraftForge.EVENT_BUS.register(rducRelay);
        event.registerServerCommand(rducRelay);
        livingPerimeter = new LivingPerimeter();
        MinecraftForge.EVENT_BUS.register(livingPerimeter);
        event.registerServerCommand(livingPerimeter);
        java.util.Map<String, net.minecraft.command.ICommand> campaignTools = new java.util.LinkedHashMap<>();
        campaignTools.put("field-station", fieldStation);
        campaignTools.put("old-factory", oldFactory);
        campaignTools.put("relay", rducRelay);
        campaignTools.put("perimeter", livingPerimeter);
        campaignTools.put("probe", architecturalProbe);
        campaignTools.put("registry", campaignRegistry);
        event.registerServerCommand(new FactionCommand(this, campaignTools));
    }

    @Mod.EventHandler
    public void serverStarted(FMLServerStartedEvent event) {
        MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();
        if (incidentReactions != null) {
            incidentReactions.reconcile(server.getWorld(0));
        }
    }

    @Mod.EventHandler
    public void serverStopped(FMLServerStoppedEvent event) {
        // An aborted integrated server can skip the normal stopping event.
        stopSimulation();
    }

    private void stopSimulation() {
        if (uid != null) { MinecraftForge.EVENT_BUS.unregister(uid); uid = null; }
        if (warfare != null) { MinecraftForge.EVENT_BUS.unregister(warfare); warfare = null; }
        if (simulation != null) {
            MinecraftForge.EVENT_BUS.unregister(simulation.registeredSites());
            MinecraftForge.EVENT_BUS.unregister(simulation);
            simulation.stop();
            simulation = null;
        }
    }

    @Mod.EventHandler
    public void serverStopping(FMLServerStoppingEvent event) {
        if (factionTests != null) {
            factionTests.close();
            MinecraftForge.EVENT_BUS.unregister(factionTests);
            factionTests = null;
        }
        stopSimulation();
        if (livingPerimeter != null) {
            MinecraftForge.EVENT_BUS.unregister(livingPerimeter);
            livingPerimeter = null;
        }
        if (rducRelay != null) {
            MinecraftForge.EVENT_BUS.unregister(rducRelay);
            rducRelay = null;
        }
        if (architecturalProbe != null) {
            FMLCommonHandler.instance().bus().unregister(architecturalProbe);
            architecturalProbe = null;
        }
        if (oldFactory != null) {
            MinecraftForge.EVENT_BUS.unregister(oldFactory);
            oldFactory = null;
        }
        if (fieldStation != null) {
            MinecraftForge.EVENT_BUS.unregister(fieldStation);
            fieldStation = null;
        }
        if (incidentReactions != null) {
            MinecraftForge.EVENT_BUS.unregister(incidentReactions);
            incidentReactions = null;
        }
        if (eventScheduler != null) {
            eventScheduler.stop();
        }
        if (escalationEventHandler != null) {
            escalationEventHandler.stop();
            FMLCommonHandler.instance().bus().unregister(escalationEventHandler);
        }
        if (factionReconEventHandler != null) {
            factionReconEventHandler.stop();
            if (factionReconLoginHandlerRegistered) {
                FMLCommonHandler.instance().bus().unregister(factionReconEventHandler);
                factionReconLoginHandlerRegistered = false;
            }
        }
        MinecraftForge.EVENT_BUS.unregister(vehicleAccessHandler);
        MinecraftForge.EVENT_BUS.unregister(techgunsBridge);
        MinecraftForge.EVENT_BUS.unregister(siteAuthorization);
        FMLCommonHandler.instance().bus().unregister(siteAuthorization);
        siteAuthorization.clear();
    }

    public FactionEventBus getEventBus() {
        return eventBus;
    }

    public SimulationRuntime getSimulation() {
        return simulation != null && simulation.isLoaded() ? simulation : null;
    }

    public FactionTests getFactionTests() {
        return factionTests;
    }

    public SiteAuthorization getSiteAuthorization() {
        return siteAuthorization;
    }

    public V3Profile getV3Profile() {
        return v3Profile;
    }

    public V3Profile readV3Profile() throws IOException {
        return V3Profile.load(v3ProfilePath);
    }

    public AiDirectorConfig readAiConfiguration() throws IOException {
        return AiDirectorConfig.load(v3ProfilePath.getParent().resolve("ai"));
    }

    public void applyConfiguration(ConfigSnapshot snapshot, V3Profile profile, AiDirectorConfig ai,
                                   boolean publish) throws IOException {
        JsonEventScheduler.Configuration events = eventScheduler == null ? null : eventScheduler.readConfiguration(true);
        com.rdp.militarycore.simulation.WarConfig war = simulation.war().readConfiguration(snapshot, events);
        simulation.registeredSites().configure(snapshot, ai,
                profile == null ? V3Profile.SiteSettings.DEFAULTS : profile.sites, publish);
        if (publish) {
            v2Config.publish(snapshot);
            publishV3Profile(profile);
            simulation.publishAiConfig(ai);
            if (events != null) eventScheduler.publish(events);
            simulation.war().publish(war);
        }
    }

    private void publishV3Profile(V3Profile profile) {
        v3Profile = profile;
        if (profile != null) LOGGER.info("Loaded Military V3 profile {} revision {}", profile.name, profile.revision);
    }

    public V2ConfigLoader getV2Config() {
        return v2Config;
    }

    public String getMcHeliAdapterHealth() {
        return vehicleAccessHandler.mcheliHealth();
    }

    public JsonEventScheduler getEventScheduler() {
        return eventScheduler;
    }

    public FactionNetworkRegistry getNetworkRegistry(World world) {
        return FactionNetworkRegistry.get(requireServerWorld(world));
    }

    public EscalationTracker getEscalationTracker(World world) {
        WorldServer serverWorld = requireServerWorld(world);
        if (serverWorld.provider.getDimension() != 0) {
            throw new IllegalArgumentException("The global escalation tracker is stored in the overworld.");
        }
        return EscalationTracker.get(serverWorld);
    }

    public FactionRelation getRelation(String firstFactionId, String secondFactionId) {
        if (getSimulation() != null) {
            ConfigSnapshot config = v2Config.current();
            FactionRelation fallback = config == null ? FactionRelation.NEUTRAL
                    : config.initialRelation(firstFactionId, secondFactionId);
            return simulation.data().getRelation(firstFactionId, secondFactionId, fallback);
        }
        return FactionIds.requireValid(firstFactionId).equals(FactionIds.requireValid(secondFactionId))
                ? FactionRelation.ALLIED : FactionRelation.NEUTRAL;
    }

    public boolean areHostile(String firstFactionId, String secondFactionId) {
        return getRelation(firstFactionId, secondFactionId) == FactionRelation.HOSTILE;
    }

    public boolean isHostile(ResourceLocation firstFactionId, ResourceLocation secondFactionId) {
        return areHostile(
                Objects.requireNonNull(firstFactionId, "firstFactionId").toString(),
                Objects.requireNonNull(secondFactionId, "secondFactionId").toString());
    }

    public ResourceLocation getFactionAt(World world, BlockPos position) {
        WorldServer serverWorld = requireServerWorld(world);
        int dimension = serverWorld.provider.getDimension();
        String factionId = ClaimRegistry.get(serverWorld).getBlockOwner(
                dimension, Objects.requireNonNull(position, "position"));
        if (factionId == null && getSimulation() != null) {
            SimulationData.Site site = simulation.data().findSite(dimension, position);
            factionId = site == null ? null : site.owner;
            if (factionId == null) factionId = simulation.territoryOwner(serverWorld, position);
        }
        return factionId == null ? null : new ResourceLocation(factionId);
    }

    public void registerClaim(World world, BlockPos position, ResourceLocation factionId) {
        WorldServer serverWorld = requireServerWorld(world);
        ClaimRegistry.get(serverWorld).claimBlock(serverWorld, position,
                Objects.requireNonNull(factionId, "factionId").toString());
    }

    public boolean clearClaim(World world, BlockPos position) {
        WorldServer serverWorld = requireServerWorld(world);
        return ClaimRegistry.get(serverWorld).releaseBlock(serverWorld, position);
    }

    public int countBlockClaims(World world, ResourceLocation factionId) {
        WorldServer serverWorld = requireServerWorld(world);
        return ClaimRegistry.get(serverWorld).countBlockClaims(
                serverWorld.provider.getDimension(),
                Objects.requireNonNull(factionId, "factionId").toString());
    }

    public int countEntityClaims(World world, ResourceLocation factionId) {
        WorldServer serverWorld = requireServerWorld(world);
        return ClaimRegistry.get(serverWorld).countEntityClaims(
                serverWorld.provider.getDimension(),
                Objects.requireNonNull(factionId, "factionId").toString());
    }

    public ResourceLocation getEntityFaction(Entity entity) {
        Objects.requireNonNull(entity, "entity");
        WorldServer serverWorld = requireServerWorld(entity.world);
        if (simulation != null && simulation.isLoaded() && serverWorld.getMinecraftServer().isCallingFromMinecraftThread()) {
            SimulationData.Asset asset = simulation.activeAsset(entity);
            if (asset != null && asset.owner != null) return new ResourceLocation(asset.owner);
        }
        String factionId = ClaimRegistry.get(serverWorld).getEntityOwner(
                serverWorld.provider.getDimension(), entity.getUniqueID());
        return factionId == null ? null : new ResourceLocation(factionId);
    }

    public void registerEntityClaim(World world, Entity entity, ResourceLocation factionId) {
        WorldServer serverWorld = requireServerWorld(world);
        ClaimRegistry.get(serverWorld).claimEntity(serverWorld, entity,
                Objects.requireNonNull(factionId, "factionId").toString());
    }

    public boolean clearEntityClaim(World world, Entity entity) {
        WorldServer serverWorld = requireServerWorld(world);
        Objects.requireNonNull(entity, "entity");
        if (entity.world != serverWorld) {
            throw new IllegalArgumentException("Entity must belong to the supplied server world.");
        }
        return ClaimRegistry.get(serverWorld).releaseEntity(serverWorld, entity.getUniqueID());
    }

    public void setRelation(World world, String firstFactionId, String secondFactionId,
                            FactionRelation relation) {
        requireServerWorld(world);
        SimulationRuntime runtime = Objects.requireNonNull(getSimulation(), "Military simulation is unavailable");
        try {
            runtime.data().setRelation(firstFactionId, secondFactionId, relation);
        } catch (IOException error) {
            throw new IllegalStateException("Could not persist faction relationship", error);
        }
    }

    private static WorldServer requireServerWorld(World world) {
        if (!(world instanceof WorldServer) || world.isRemote) {
            throw new IllegalStateException("Faction claim access requires a server WorldServer.");
        }
        return (WorldServer) world;
    }

    private EscalationTracker getGlobalEscalationTracker() {
        MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();
        if (server == null) {
            throw new IllegalStateException("Escalation events require an active Minecraft server.");
        }
        return getEscalationTracker(server.getWorld(0));
    }

    private FactionReconSavedData getGlobalFactionReconData() {
        MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();
        if (server == null) {
            throw new IllegalStateException("Faction recon reports require an active Minecraft server.");
        }
        return FactionReconSavedData.get(server.getWorld(0));
    }
}
