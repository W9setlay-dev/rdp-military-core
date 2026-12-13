package com.rdp.militarycore.integration;

import com.mojang.authlib.GameProfile;
import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.simulation.SimulationRuntime;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.testing.FactionTests;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.PlayerInteractionManager;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.ForgeChunkManager;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import java.util.UUID;

/** Opt-in disposable server acceptance. Never included in the release JAR. */
@Mod(modid="rdpquicktestsfixture", version="1.0", dependencies="required-after:rdp-military-core")
public final class QuickTestsFixture {
    private int ticks, stage;
    private String run;
    private boolean complete;
    private UUID techgunsSite, rcSite;
    private EntityPlayerMP player;
    private BlockPos origin;
    private ForgeChunkManager.Ticket ticket;

    @Mod.EventHandler public void init(FMLInitializationEvent event) {
        if (!Boolean.getBoolean("rdp.quickTests.fixture")) return;
        ForgeChunkManager.setForcedChunkLoadingCallback(this, (tickets, world) ->
                tickets.forEach(ForgeChunkManager::releaseTicket));
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent public void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = net.minecraftforge.fml.common.FMLCommonHandler.instance().getMinecraftServerInstance();
        if (complete) { server.initiateShutdown(); return; }
        try {
            SimulationRuntime runtime = FactionCore.INSTANCE.getSimulation();
            if (runtime == null || !runtime.isLoaded() || runtime.isWritePending()) return;
            if (++ticks > 2000) throw new AssertionError("Timed out at stage " + stage);
            WorldServer world = server.getWorld(0);
            FactionTests tests = FactionCore.INSTANCE.getFactionTests();
            if (Boolean.getBoolean("rdp.quickTests.fixtureResume")) {
                if (ticks < 40) return;
                require(TechgunsPlacementJournal.get(world).receipts().size()>0,"persisted Techguns receipts");
                require(tests.results(server,null,false).stream().anyMatch(row->row.startsWith("PASS ")&&row.contains("quick-native-combat")),"persisted quick PASS");
                require(runtime.data().getSites().stream().anyMatch(site->site.id.equals(techgunsReplayIdentity(world))),"persisted assigned native site");
                System.out.println("[quick-tests] PASS process restart retains receipt journal, native assignment and quick test outcome");
                complete=true; return;
            }
            if (stage == 0) {
                if (ticks < 60) return;
                origin = new BlockPos(world.getSpawnPoint().getX()+32, 76, world.getSpawnPoint().getZ()+32);
                ticket = ForgeChunkManager.requestTicket(this, world, ForgeChunkManager.Type.NORMAL);
                require(ticket != null, "chunk ticket");
                for (int x=-2;x<=8;x++) for(int z=-2;z<=2;z++) {
                    net.minecraft.util.math.ChunkPos chunk = new net.minecraft.util.math.ChunkPos((origin.getX()>>4)+x,(origin.getZ()>>4)+z);
                    world.getChunkProvider().provideChunk(chunk.x,chunk.z);
                    if (Math.abs(x)<=1 && Math.abs(z)<=1) ForgeChunkManager.forceChunk(ticket,chunk);
                }
                for(int x=-16;x<=16;x++) for(int z=-8;z<=8;z++) {
                    world.setBlockState(origin.add(x,-1,z), Blocks.STONE.getDefaultState());
                    for(int y=0;y<5;y++) world.setBlockToAir(origin.add(x,y,z));
                }
                player = new EntityPlayerMP(server,world,new GameProfile(UUID.randomUUID(),"QuickTestOp"),new PlayerInteractionManager(world)) {
                    @Override public boolean canUseCommand(int level,String command) { return true; }
                };
                player.interactionManager.setGameType(GameType.CREATIVE);
                player.setPosition(origin.getX()+.5,origin.getY(),origin.getZ()+.5);
                System.out.println("[quick-tests] " + tests.quick(player,"quick-native-combat"));
                require(tests.runIds(true).size()==1,"one quick run admitted");
                run=tests.runIds(true).get(0);
                stage++; return;
            }
            if(stage==1) {
                String report=tests.results(player,run,false).get(0);
                if(ticks%100==0) {
                    System.out.println("[quick-tests] progress " + report);
                    world.loadedEntityList.stream().filter(entity->entity.getEntityData().getBoolean("RdpQuickTestActor"))
                            .forEach(entity->System.out.println("[quick-tests] actor " + entity.getUniqueID()+" ticks="+entity.ticksExisted
                                    +" at="+entity.getPosition()+" target="+((net.minecraft.entity.EntityLiving)entity).getAttackTarget()));
                }
                require(!report.startsWith("FAIL ") && !report.startsWith("BLOCKED "),report);
                if(!report.startsWith("PASS ")) return;
                System.out.println("[quick-tests] PASS one-action native combat with attributed damage");
                stage++; return;
            }
            if(stage==2) {
                BlockPos at=origin.add(48,0,0);
                // Drop the transient event deliberately. The completed placement must replay from saved data.
                MinecraftForge.EVENT_BUS.unregister(runtime.registeredSites());
                TechgunsStructurePlacement.completed(world,"PoliceStation",at.getX(),at.getY(),at.getZ(),5,4,5,0);
                MinecraftForge.EVENT_BUS.register(runtime.registeredSites());
                techgunsSite=TechgunsPlacementJournal.identity("PoliceStation",TechgunsStructurePlacement.bounds(0,
                        at.getX(),at.getY(),at.getZ(),5,4,5,0));
                stage++; return;
            }
            if(stage==3) {
                SimulationData.Site assigned=runtime.data().getSite(techgunsSite);
                if(assigned==null) return;
                require("rdp:rduc".equals(assigned.owner),"Techguns owner");
                System.out.println("[quick-tests] PASS lost Techguns callback recovered from placement journal");
                RecurrentComplexProvider rc=new RecurrentComplexProvider();
                RecurrentComplexProvider.Placement placement=rc.generate(world,"rduc_balistic_interceptor_01",origin.add(96,0,0),1234567L);
                BlockPos guard=placement.bounds.min.add(1,1,1);
                world.setBlockState(guard.down(),Blocks.STONE.getDefaultState());
                world.setBlockToAir(guard); world.setBlockToAir(guard.up());
                rcSite=RegisteredSites.uuid("rc:0:"+placement.id);
                runtime.registeredSites().rescanAssignments(world,placement.bounds.min);
                stage++; return;
            }
            if(stage==4) {
                SimulationData.Site assigned=runtime.data().getSite(rcSite);
                if(assigned==null) return;
                require("rdp:rduc".equals(assigned.owner),"RC manual placement owner");
                if(runtime.data().getAssets().stream().noneMatch(asset->rcSite.equals(asset.siteId)
                        &&asset.status==SimulationData.AssetState.ACTIVE)) return;
                System.out.println("[quick-tests] PASS native manual RC generation assigned through natural mapping");
                System.out.println("[quick-tests] PASS manually placed RC site deploys and enrolls its configured roster");
                require(tests.check(player).stream().anyMatch(row->row.contains("HBM native worldgen UNAVAILABLE")),"HBM native blocker visible");
                require(world.loadedEntityList.stream().noneMatch(entity->entity.getEntityData().getBoolean("RdpQuickTestActor")&&!entity.isDead),"quick actors cleaned up");
                System.out.println("[quick-tests] PASS cleanup and actionable assignment checks");
                ForgeChunkManager.releaseTicket(ticket);
                complete=true;
            }
        } catch(Throwable failure) {
            System.err.println("[quick-tests] FAIL stage="+stage+" tick="+ticks);
            failure.printStackTrace();
            if(ticket!=null) ForgeChunkManager.releaseTicket(ticket);
            complete=true;
        }
    }
    private static void require(boolean ok,String message) { if(!ok) throw new AssertionError(message); }
    private static UUID techgunsReplayIdentity(WorldServer world) {
        BlockPos at=new BlockPos(world.getSpawnPoint().getX()+80,76,world.getSpawnPoint().getZ()+32);
        return TechgunsPlacementJournal.identity("PoliceStation",TechgunsStructurePlacement.bounds(0,
                at.getX(),at.getY(),at.getZ(),5,4,5,0));
    }
}
