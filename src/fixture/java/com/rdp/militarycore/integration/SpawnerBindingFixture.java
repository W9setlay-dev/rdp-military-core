package com.rdp.militarycore.integration;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.claims.ClaimRegistry;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import com.rdp.militarycore.simulation.SiteBounds;
import net.minecraft.entity.EntityLiving;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import techguns.tileentities.TGSpawnerTileEnt;
import java.util.UUID;

/** Real native tick/spawn callbacks, delayed admission and persistence; fixture artifact only. */
@Mod(modid="rdpspawnerfixture", version="1.0", dependencies="required-after:rdp-military-core")
public final class SpawnerBindingFixture {
    private int ticks, stage;
    private boolean done;
    private BlockPos origin;
    private final UUID rduc = RegisteredSites.uuid("spawner-fixture:rduc");
    private final UUID chaos = RegisteredSites.uuid("spawner-fixture:chaos");
    private final EntityLiving[] mobs = new EntityLiving[3];

    @Mod.EventHandler public void init(FMLInitializationEvent event) {
        if (Boolean.getBoolean("rdp.spawner.fixture"))
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent public void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || done) return;
        MinecraftServer server = net.minecraftforge.fml.common.FMLCommonHandler.instance().getMinecraftServerInstance();
        try {
            SimulationRuntime runtime = FactionCore.INSTANCE.getSimulation();
            if (runtime == null || !runtime.isLoaded() || runtime.isWritePending()) return;
            if (++ticks > 1000) throw new AssertionError("timeout at stage " + stage);
            WorldServer world = server.getWorld(0);
            origin = new BlockPos(world.getSpawnPoint().getX() + 32, 90, world.getSpawnPoint().getZ() + 32);
            if (Boolean.getBoolean("rdp.spawner.fixtureResume")) {
                if (ticks < 40) return;
                for (int i = 0; i < 3; i++) {
                    world.getChunkProvider().provideChunk(at(i).getX() >> 4, at(i).getZ() >> 4);
                    TileEntity tile = world.getTileEntity(at(i));
                    require(tile instanceof TGSpawnerTileEnt, "native spawner restored");
                    UUID mob = tile.getTileData().getUniqueId("FixtureActor");
                    require(owner(i).equals(tile.getTileData().getCompoundTag(RducSpawnerBinding.BINDING).getString("Owner")), "saved spawner owner");
                    require(owner(i).equals(ClaimRegistry.get(world).getEntityOwner(0, mob)), "saved entity owner");
                    if (i < 2) require(runtime.data().getActor(mob) != null, "saved native actor enrollment");
                }
                require(runtime.data().getAssets().stream().filter(asset -> rduc.equals(asset.siteId) || chaos.equals(asset.siteId)).count() == 2,
                        "restart does not duplicate actor enrollment");
                System.out.println("[spawner-fixture] PASS restart preserves native spawners, entity ownership and actor identities");
                finish(server); return;
            }
            if (stage == 0) {
                if (ticks < 60) return;
                for (int i = 0; i < 3; i++) {
                    BlockPos pos = at(i);
                    for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
                        world.setBlockState(pos.add(x, -1, z), Blocks.STONE.getDefaultState());
                        for (int y = 0; y < 5; y++) world.setBlockToAir(pos.add(x, y, z));
                    }
                    world.setBlockState(pos, techguns.TGBlocks.MONSTER_SPAWNER.getDefaultState());
                    TGSpawnerTileEnt tile = (TGSpawnerTileEnt) world.getTileEntity(pos);
                    tile.setParams(1, 1, 1, 0); tile.setSpawnHeightOffset(1);
                    if (i == 0) tile.addMobType(techguns.entities.npcs.ArmySoldier.class, 1);
                    if (i == 1) tile.addMobType(techguns.entities.npcs.Commando.class, 1);
                    if (i == 2) tile.addMobType(techguns.entities.npcs.ZombieSoldier.class, 1);
                }
                stage++; return;
            }
            if (stage == 1) {
                for (int i = 0; i < 3; i++) if (mobs[i] == null) {
                    for (EntityLiving mob : world.getEntitiesWithinAABB(EntityLiving.class,
                            new net.minecraft.util.math.AxisAlignedBB(at(i)).grow(2))) {
                        if (mob instanceof techguns.entities.npcs.ITGSpawnerNPC) {
                            mobs[i] = mob; mob.setNoAI(true); mob.enablePersistence(); break;
                        }
                    }
                    if (mobs[i] == null) return;
                    require(FactionCore.INSTANCE.getEntityFaction(mobs[i]) == null, "unowned structure leaves native mob unassigned");
                }
                runtime.submit(() -> runtime.data().registerSite(new SimulationData.Site(rduc,
                        new SiteBounds(0, origin.add(-4,-1,-4), origin.add(60,10,4)), "rpuc_forward_base", "rdp:rduc", 0)));
                stage++; return;
            }
            if (stage == 2) {
                if (runtime.data().getSite(chaos) == null) {
                    runtime.submit(() -> runtime.data().registerSite(new SimulationData.Site(chaos,
                            new SiteBounds(0, at(1).add(-4,-1,-4), at(1).add(4,10,4)), "chaos_insurgency_factory", "rdp:chaos_insurgency", 0)));
                    return;
                }
                for (int i = 0; i < 3; i++) {
                    if (!owner(i).equals(ClaimRegistry.get(world).getEntityOwner(0, mobs[i].getUniqueID()))) return;
                    if (i < 2 && runtime.data().getActor(mobs[i].getUniqueID()) == null) return;
                    TileEntity tile = world.getTileEntity(at(i));
                    require(owner(i).equals(tile.getTileData().getCompoundTag(RducSpawnerBinding.BINDING).getString("Owner")), "native tick binds current owner");
                    tile.getTileData().setUniqueId("FixtureActor", mobs[i].getUniqueID()); tile.markDirty();
                    RducSpawnerBinding.onSpawn(world, mobs[i], tile);
                }
                require(runtime.data().getAssets().stream().filter(asset -> rduc.equals(asset.siteId) || chaos.equals(asset.siteId)).count() == 2,
                        "native linked replay enrolls each supported actor once");
                require(runtime.data().getActor(mobs[2].getUniqueID()) == null, "unsupported actor type receives ownership without managed AI");
                EntityLiving foreign = new techguns.entities.npcs.Bandit(world);
                foreign.setPosition(at(0).getX()+1.5, 91, at(0).getZ()+.5); foreign.setNoAI(true);
                require(world.spawnEntity(foreign), "foreign actor inserted");
                ClaimRegistry.get(world).claimEntity(world, foreign, "rdp:chaos_insurgency");
                RducSpawnerBinding.onSpawn(world, foreign, world.getTileEntity(at(0)));
                require("rdp:chaos_insurgency".equals(FactionCore.INSTANCE.getEntityFaction(foreign).toString()), "existing foreign ownership preserved");
                EntityLiving rejected = new techguns.entities.npcs.ArmySoldier(world);
                rejected.setPosition(at(0).getX()+.5, 91, at(0).getZ()+.5);
                RducSpawnerBinding.onSpawn(world, rejected, world.getTileEntity(at(0)));
                require(ClaimRegistry.get(world).getEntityOwner(0, rejected.getUniqueID()) == null, "uninserted spawn not claimed");
                foreign.setDead();
                System.out.println("[spawner-fixture] PASS native RDUC and Chaos spawners bind delayed linked troops and all Techguns types without stealing ownership");
                finish(server);
            }
        } catch (Throwable failure) {
            System.err.println("[spawner-fixture] FAIL stage=" + stage);
            failure.printStackTrace(); finish(server);
        }
    }
    private BlockPos at(int index) { return index == 1 ? origin.add(0, 0, 24) : origin.add(index * 24, 0, 0); }
    private String owner(int index) { return index == 1 ? "rdp:chaos_insurgency" : "rdp:rduc"; }
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    private void finish(MinecraftServer server) { done = true; server.initiateShutdown(); }
}
