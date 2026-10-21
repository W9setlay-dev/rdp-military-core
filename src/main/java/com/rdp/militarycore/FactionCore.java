package com.rdp.militarycore;

import com.rdp.militarycore.faction.FactionRelation;
import com.rdp.militarycore.faction.FactionRelationMatrix;
import com.rdp.militarycore.player.FactionPlayerCapability;
import com.rdp.militarycore.claims.ClaimRegistry;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import java.util.Objects;

@Mod(
        modid = FactionCore.MOD_ID,
        name = FactionCore.MOD_NAME,
        version = FactionCore.VERSION,
        acceptedMinecraftVersions = "[1.12.2]",
        dependencies = "required-after:techguns"
)
public final class FactionCore {
    public static final String MOD_ID = "rdp-military-core";
    public static final String MOD_NAME = "RDP Military Core";
    public static final String VERSION = "1.0.0";

    @Mod.Instance(MOD_ID)
    public static FactionCore INSTANCE;

    private final FactionEventBus eventBus = new FactionEventBus();
    private final FactionRelationMatrix relations = new FactionRelationMatrix();

    @Mod.EventHandler
    public void preInitialize(FMLPreInitializationEvent event) {
        FactionPlayerCapability.register();
    }

    public FactionEventBus getEventBus() {
        return eventBus;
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
}
