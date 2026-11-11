package com.rdp.militarycore;

import com.rdp.militarycore.faction.FactionRelation;
import com.rdp.militarycore.faction.FactionRelationMatrix;
import com.rdp.militarycore.player.FactionPlayerCapability;
import com.rdp.militarycore.claims.ClaimRegistry;
import com.rdp.militarycore.command.FactionCommand;
import com.rdp.militarycore.event.JsonEventScheduler;
import com.rdp.militarycore.handler.TamperDetectionHandler;
import com.rdp.militarycore.handler.VehicleAccessHandler;
import com.rdp.militarycore.network.FactionNetworkRegistry;
import com.rdp.militarycore.projectile.CoreGuidedProjectile;
import com.rdp.militarycore.world.EscalationEventHandler;
import com.rdp.militarycore.world.EscalationTracker;
import com.rdp.militarycore.world.FactionReconEventHandler;
import com.rdp.militarycore.world.FactionReconSavedData;
import com.rdp.militarycore.world.GameStagesGrantSink;
import net.minecraft.entity.Entity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppingEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.registry.EntityRegistry;
import java.util.Objects;
import java.io.File;
import java.io.IOException;

@Mod(
        modid = FactionCore.MOD_ID,
        name = FactionCore.MOD_NAME,
        version = FactionCore.VERSION,
        acceptedMinecraftVersions = "[1.12.2]",
        dependencies = "required-after:techguns;required-after:mcheli;required-after:gamestages;required-after:mixinbooter"
)
public final class FactionCore {
    public static final String MOD_ID = "rdp-military-core";
    public static final String MOD_NAME = "RDP Military Core";
    public static final String VERSION = "1.0.0";

    @Mod.Instance(MOD_ID)
    public static FactionCore INSTANCE;

    @SidedProxy(clientSide = "com.rdp.militarycore.client.ClientProxy",
            serverSide = "com.rdp.militarycore.CommonProxy")
    public static CommonProxy PROXY;

    private final FactionEventBus eventBus = new FactionEventBus();
    private final FactionRelationMatrix relations = new FactionRelationMatrix();
    private final TamperDetectionHandler tamperDetectionHandler;
    private final VehicleAccessHandler vehicleAccessHandler;
    private JsonEventScheduler eventScheduler;
    private EscalationEventHandler escalationEventHandler;
    private FactionReconEventHandler factionReconEventHandler;

    public FactionCore() {
        tamperDetectionHandler = new TamperDetectionHandler(this);
        vehicleAccessHandler = new VehicleAccessHandler(this, tamperDetectionHandler);
    }

    @Mod.EventHandler
    public void preInitialize(FMLPreInitializationEvent event) {
        FactionPlayerCapability.register();
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "core_guided_projectile"),
                CoreGuidedProjectile.class, "core_guided_projectile", 1, this, 192, 3, true);
        PROXY.registerRenderers();
        File eventDirectory = JsonEventScheduler.getEventsDirectory(
                event.getModConfigurationDirectory());
        try {
            JsonEventScheduler.installDefaultFiles(eventDirectory);
            eventScheduler = new JsonEventScheduler(eventDirectory);
            eventScheduler.load();
            eventScheduler.start(eventBus);
            escalationEventHandler = new EscalationEventHandler(
                    this::getGlobalEscalationTracker, new GameStagesGrantSink());
            escalationEventHandler.start(eventBus);
            FMLCommonHandler.instance().bus().register(escalationEventHandler);
            factionReconEventHandler = new FactionReconEventHandler(this::getGlobalFactionReconData);
            factionReconEventHandler.start(eventBus);
            FMLCommonHandler.instance().bus().register(factionReconEventHandler);
            MinecraftForge.EVENT_BUS.register(tamperDetectionHandler);
            MinecraftForge.EVENT_BUS.register(vehicleAccessHandler);
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Could not load RDP Military Core event definitions from " + eventDirectory,
                    exception);
        }
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        event.registerServerCommand(new FactionCommand(this));
    }

    @Mod.EventHandler
    public void serverStopping(FMLServerStoppingEvent event) {
        if (eventScheduler != null) {
            eventScheduler.stop();
        }
        if (escalationEventHandler != null) {
            escalationEventHandler.stop();
            FMLCommonHandler.instance().bus().unregister(escalationEventHandler);
        }
        if (factionReconEventHandler != null) {
            factionReconEventHandler.stop();
            FMLCommonHandler.instance().bus().unregister(factionReconEventHandler);
        }
        MinecraftForge.EVENT_BUS.unregister(vehicleAccessHandler);
        MinecraftForge.EVENT_BUS.unregister(tamperDetectionHandler);
        tamperDetectionHandler.clearCooldowns();
    }

    public FactionEventBus getEventBus() {
        return eventBus;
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
        return relations.getRelation(firstFactionId, secondFactionId);
    }

    public boolean areHostile(String firstFactionId, String secondFactionId) {
        return relations.areHostile(firstFactionId, secondFactionId);
    }

    public boolean isHostile(ResourceLocation firstFactionId, ResourceLocation secondFactionId) {
        return relations.areHostile(
                Objects.requireNonNull(firstFactionId, "firstFactionId").toString(),
                Objects.requireNonNull(secondFactionId, "secondFactionId").toString());
    }

    public ResourceLocation getFactionAt(World world, BlockPos position) {
        WorldServer serverWorld = requireServerWorld(world);
        String factionId = ClaimRegistry.get(serverWorld).getBlockOwner(
                serverWorld.provider.getDimension(), Objects.requireNonNull(position, "position"));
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
        if (world == null || world.isRemote) {
            throw new IllegalStateException("Faction relationships may only be changed on the server.");
        }
        relations.setRelation(firstFactionId, secondFactionId, relation);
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
