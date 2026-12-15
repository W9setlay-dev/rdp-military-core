package com.rdp.militarycore.integration;

import com.google.gson.JsonParser;
import com.norwood.mcheli.aircraft.MCH_EntityAircraft;
import com.norwood.mcheli.weapon.MCH_EntityAAMissile;
import com.norwood.mcheli.wingman.McHeliWingman;
import com.norwood.mcheli.wingman.block.MarkerType;
import com.norwood.mcheli.wingman.block.WingmanMarkerTileEntity;
import com.norwood.mcheli.wingman.mission.MissionType;
import com.norwood.mcheli.wingman.wingman.WingmanEntry;
import com.norwood.mcheli.wingman.wingman.WingmanRegistry;
import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.ai.actor.SpawnProvenance;
import com.rdp.militarycore.simulation.*;
import com.wartec.wartecmod.port.garrison.EntityGarrisonNpc;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import java.util.UUID;

/** Opt-in native fixture. Install only in a disposable full-pack copy. */
@Mod(modid="rdpairdefensefixture", version="1.0", dependencies="required-after:rdp-military-core")
public final class AirDefenseFixture {
    private static final String OWNER="rdp:rduc";
    private final UUID siteId=UUID.nameUUIDFromBytes("rdp-cap-fixture-site".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    private volatile boolean started, complete;
    private net.minecraftforge.common.ForgeChunkManager.Ticket tickingTicket;
    private int menuTicks, ticks, stage;
    private WorldServer world;
    private BlockPos origin, pad, post;
    private EntityGarrisonNpc crew;
    private MCH_EntityAircraft aircraft, target;
    private boolean nativeMissileSeen;
    private final LegacyAirDefenseFixture legacy = new LegacyAirDefenseFixture();
    private final NativeCasFixture cas = new NativeCasFixture();
    private final NativeConvoyFixture convoy = new NativeConvoyFixture();
    private final NativeScheduledStrikeFixture scheduledStrike = new NativeScheduledStrikeFixture();
    private final NativeCounterstrikeFixture counterstrike = new NativeCounterstrikeFixture();
    private final NativeMobileRadarFixture mobileRadar = new NativeMobileRadarFixture();
    private final NativeUidFixture uid = new NativeUidFixture();
    @SubscribeEvent public void crewDamage(net.minecraftforge.event.entity.living.LivingHurtEvent event) { cas.observeCrewDamage(event); convoy.observeCrewDamage(event); }

    @Mod.EventHandler public void init(FMLInitializationEvent event) {
        if (Boolean.getBoolean("rdp.airDefense.fixture")) {
            started=net.minecraftforge.fml.common.FMLCommonHandler.instance().getSide().isServer();
            net.minecraftforge.common.ForgeChunkManager.setForcedChunkLoadingCallback(this,
                    (tickets, loadedWorld) -> tickets.forEach(net.minecraftforge.common.ForgeChunkManager::releaseTicket));
            MinecraftForge.EVENT_BUS.register(this);
        }
    }
    @net.minecraftforge.fml.relauncher.SideOnly(net.minecraftforge.fml.relauncher.Side.CLIENT)
    @SubscribeEvent public void clientTick(TickEvent.ClientTickEvent event) {
        if (event.phase!=TickEvent.Phase.END) return;
        Minecraft mc=Minecraft.getMinecraft();
        if (complete) { mc.shutdown(); return; }
        if (!started && mc.currentScreen instanceof GuiMainMenu && ++menuTicks>=100) {
            started=true;
            WorldSettings settings=new WorldSettings(824901L, GameType.CREATIVE, false, false, WorldType.FLAT);
            settings.enableCommands();
            String save=System.getProperty("rdp.airDefense.fixtureSave", "RDP-Air-Defense-CAP-Fixture");
            System.out.println("[air-defense-fixture] Opening disposable save "+save);
            mc.launchIntegratedServer(save,save,settings);
        }
    }
    @SubscribeEvent public void tick(TickEvent.ServerTickEvent event) {
        if (event.phase!=TickEvent.Phase.END) return;
        if (complete) {
            if (tickingTicket != null) {
                net.minecraftforge.common.ForgeChunkManager.releaseTicket(tickingTicket); tickingTicket=null;
            }
            if (net.minecraftforge.fml.common.FMLCommonHandler.instance().getSide().isServer())
                net.minecraftforge.fml.common.FMLCommonHandler.instance().getMinecraftServerInstance().initiateShutdown();
            return;
        }
        if (!started) return;
        try {
            MinecraftServer server=net.minecraftforge.fml.common.FMLCommonHandler.instance().getMinecraftServerInstance();
            if(server==null || !server.isDedicatedServer() && server.getCurrentPlayerCount()==0) return;
            SimulationRuntime runtime=FactionCore.INSTANCE.getSimulation();
            if(runtime==null || !runtime.isLoaded() || FixtureTransactionStatus.pending(runtime.data())) return;
            world=server.getWorld(0);
            if(++ticks>2200) throw new AssertionError("Native CAP timed out; phase="
                    +(aircraft==null?"missing":aircraft.getEntityData().getCompoundTag(ParkedVehicleAccess.MCHELI_ASSIGNMENT)));
            step(runtime);
        } catch(Throwable failure) {
            System.err.println("[air-defense-fixture] FAIL stage="+stage+" tick="+ticks);
            failure.printStackTrace(); complete=true;
        }
    }
    private void step(SimulationRuntime runtime) throws Exception {
        if (Boolean.getBoolean("rdp.airDefense.fixtureTracking")) {
            for (int x = 32; x <= 352; x += 32) for (int z = 32; z <= 128; z += 32)
                keepTicking(new BlockPos(world.getSpawnPoint().getX() + x, 65, world.getSpawnPoint().getZ() + z));
            complete = counterstrike.step(runtime, world, ticks); return;
        }
        if (Boolean.getBoolean("rdp.airDefense.fixtureUid")) {
            keepTicking(new BlockPos(world.getSpawnPoint().getX()+34, 64, world.getSpawnPoint().getZ()+34));
            keepTicking(new BlockPos(world.getSpawnPoint().getX()+48, 50, world.getSpawnPoint().getZ()+36));
            complete = uid.step(runtime, world, ticks); return;
        }
        if (Boolean.getBoolean("rdp.airDefense.fixtureRadar")) {
            keepTicking(new BlockPos(world.getSpawnPoint().getX()+40, 65, world.getSpawnPoint().getZ()+40));
            complete = mobileRadar.step(runtime, world, ticks); return;
        }
        if (Boolean.getBoolean("rdp.airDefense.fixtureStrike")) {
            keepTicking(new BlockPos(world.getSpawnPoint().getX()+64, 65, world.getSpawnPoint().getZ()+16));
            complete = scheduledStrike.step(runtime, world, ticks); return;
        }
        if (Boolean.getBoolean("rdp.airDefense.fixtureConvoy")) {
            keepTicking(new BlockPos(world.getSpawnPoint().getX()+52, 65, world.getSpawnPoint().getZ()+28));
            complete = convoy.step(runtime, world, ticks);
            if (Boolean.getBoolean("rdp.airDefense.fixtureHighway")) for (BlockPos point : convoy.tickingPositions()) keepTicking(point);
            return;
        }
        if (Boolean.getBoolean("rdp.airDefense.fixtureCas")) {
            keepTicking(new BlockPos(world.getSpawnPoint().getX()+52, 65, world.getSpawnPoint().getZ()+52));
            complete = cas.step(runtime, world, ticks); return;
        }
        if (Boolean.getBoolean("rdp.airDefense.fixtureLegacy")) {
            keepTicking(new BlockPos(world.getSpawnPoint().getX()+44,65,world.getSpawnPoint().getZ()+48));
            complete = legacy.step(runtime, world, ticks);
            return;
        }
        if (Boolean.getBoolean("rdp.airDefense.fixtureResume")) { resume(runtime); return; }
        SimulationData data=runtime.data();
        if(stage==0) {
            if(ticks<40) return;
            world.getGameRules().setOrCreateGameRule("doMobSpawning","false");
            world.getGameRules().setOrCreateGameRule("randomTickSpeed","0");
            origin=world.getSpawnPoint().add(32,0,32);
            origin=new BlockPos(origin.getX(),64,origin.getZ());
            pad=origin.add(20,1,20); post=origin.add(20,17,28);
            keepTicking(pad);
            for(int x=0;x<=96;x+=16) for(int z=0;z<=96;z+=16) world.getChunkProvider().provideChunk((origin.getX()+x)>>4,(origin.getZ()+z)>>4);
            for(int x=4;x<=26;x++) for(int z=4;z<=26;z++) world.setBlockState(origin.add(x,0,z),Blocks.STONE.getDefaultState());
            world.setBlockState(pad.down(),McHeliWingman.MARKER_BLOCK.getDefaultState());
            ((WingmanMarkerTileEntity)world.getTileEntity(pad.down())).setMarkerType(MarkerType.HELIPAD);
            data.registerSite(new SimulationData.Site(siteId,new SiteBounds(0,origin,origin.add(96,36,96)),
                    "rpuc_forward_base",OWNER,32));
            assertThat(data.setSiteDefenseArmed(siteId,OWNER,true),"site armed");
            data.setRelation(OWNER,"rdp:chaos_insurgency",com.rdp.militarycore.faction.FactionRelation.HOSTILE);
            assertThat(FactionCore.INSTANCE.areHostile(OWNER,"rdp:chaos_insurgency"),"explicit fixture hostility");
            stage++; return;
        }
        SimulationData.Site site=data.getSite(siteId);
        if(stage==1) {
            RcSiteConfig.Slot crewSlot=new RcSiteConfig.Slot(new JsonParser().parse("{\"id\":\"crew\",\"type\":\"wartecmod:garrison_npc\",\"role\":\"air_defense_crew\",\"garrisonRole\":\"RIFLEMAN\",\"offset\":[8,1,8],\"facing\":\"north\"}").getAsJsonObject(),false,false);
            crew=(EntityGarrisonNpc)NativeSiteNpc.createGarrison(world,crewSlot,origin.add(8,1,8),OWNER,siteId);
            assertThat(crew!=null,"native garrison created");
            crew.setPosition(origin.getX()+8,65,origin.getZ()+8);
            data.enrollActor(crew.getUniqueID(),siteId,0,"wartecmod:garrison_npc",OWNER,StationedDefenseCrew.ROLE,
                    new SpawnProvenance(UUID.randomUUID(),siteId,crew.getClass().getName(),WarTechProvider.activeHash()));
            StationedDefenseCrew.bind(crew,siteId,OWNER,StationedDefenseCrew.ROLE);
            assertThat(world.spawnEntity(crew),"garrison spawned");
            stage++; return;
        }
        if(stage==2) {
            RcSiteConfig.Slot slot=new RcSiteConfig.Slot(new JsonParser().parse("{\"id\":\"cap\",\"type\":\"mcheli:ah-6x\",\"offset\":[20,1,20],\"frontline\":[20,17,28],\"facing\":\"south\",\"duty\":\"INTERCEPTOR\",\"rounds\":6,\"fuel\":600}").getAsJsonObject(),false,false,true);
            assertThat(McHeliInterceptorCombat.diagnose(slot)==null,"native interceptor definition available");
            aircraft=(MCH_EntityAircraft)McHeliGround.create(world,slot,pad,post,EnumFacing.SOUTH);
            assertThat(aircraft!=null,"native interceptor created");
            data.bindAsset(aircraft.getUniqueID(),siteId,0,String.valueOf(EntityList.getKey(aircraft)),"mcheli_interceptor",siteId);
            aircraft.getEntityData().setUniqueId(SiteDeployment.VEHICLE_SITE,siteId);
            assertThat(world.spawnEntity(aircraft),"interceptor spawned");
            stage++; return;
        }
        if(stage==3) {
            if(runtime.activeAsset(aircraft)==null || runtime.activeAsset(crew)==null) return;
            assertThat(StationedDefenseCrew.authorizes(world,site,aircraft),"live crew authorizes");
            // The existing native aircraft item supplies the target's actual model and weapons.
            com.norwood.mcheli.helicopter.MCH_ItemHeli item=(com.norwood.mcheli.helicopter.MCH_ItemHeli)
                    net.minecraftforge.fml.common.registry.ForgeRegistries.ITEMS.getValue(new ResourceLocation("mcheli:ah-6x"));
            target=item.createAircraft(world,origin.getX()+20,81,origin.getZ()+72,new net.minecraft.item.ItemStack(item));
            assertThat(target!=null,"native target created");
            target.changeType(target.getTypeName()); target.setFuel(600);
            assertThat(world.spawnEntity(target),"target spawned");
            FactionCore.INSTANCE.registerEntityClaim(world,target,new ResourceLocation("rdp:chaos_insurgency"));
            stage++; return;
        }
        crew.setPosition(origin.getX()+8,65,origin.getZ()+8);
        if(!target.isDead) { target.setPosition(origin.getX()+20,81,origin.getZ()+72); target.motionX=target.motionY=target.motionZ=0; target.onGround=false; }
        McHeliAir.tick(aircraft,aircraft.getEntityData().getCompoundTag(ParkedVehicleAccess.MCHELI_ASSIGNMENT),site);
        WingmanEntry entry=WingmanRegistry.get(aircraft.getUniqueID());
        if(stage==4) {
            assertThat(entry!=null && entry.order!=null && entry.order.hasType(MissionType.CAP),"native CAP registered");
            assertThat(AirSortieData.get(world).find(aircraft.getUniqueID())!=null,"sortie persisted");
            stage++; return;
        }
        for(Entity entity:world.loadedEntityList) if(entity instanceof MCH_EntityAAMissile
                && ((MCH_EntityAAMissile)entity).shootingAircraft==aircraft) nativeMissileSeen=true;
        NBTTagCompound assignment=aircraft.getEntityData().getCompoundTag(ParkedVehicleAccess.MCHELI_ASSIGNMENT);
        if(ticks%100==0) System.out.println("[air-defense-fixture] tick="+ticks+" phase="+(entry==null?"none":entry.autoState)
                +" pos="+aircraft.getPosition()+" releases="+assignment.getInteger("InterceptorReleases")
                +" nativeTicks="+aircraft.ticksExisted+" node="+(entry==null?-1:entry.missionNodeTimer)+" throttle="+aircraft.getCurrentThrottle()
                +" targetY="+(entry==null?0:entry.autoTargetY)+" hover="+aircraft.isHovering()
                +" admission="+McHeliInterceptorCombat.diagnoseTarget(aircraft,target));
        if(assignment.getInteger("InterceptorReleases")==0) return;
        assertThat(nativeMissileSeen,"native AA missile observed");
        assertThat(McHeliInterceptorCombat.weapon(aircraft).getAmmo()==6-assignment.getInteger("InterceptorReleases"),"finite ammunition debit");
        assertThat(McHeliInterceptorCombat.reserved(target),"target reserved by native drone missile");
        crew.setNoAI(true);
        assertThat(McHeliInterceptorCombat.resolveTarget(world,aircraft)==null,"crew loss holds acquisition");
        for(Entity entity:world.loadedEntityList) if(entity instanceof MCH_EntityAAMissile
                && ((MCH_EntityAAMissile)entity).shootingAircraft==aircraft)
            assertThat(!McHeliInterceptorCombat.permitsGuidance((MCH_EntityAAMissile)entity),"crew loss revokes retained guidance");
        crew.setNoAI(false);
        McHeliAir.persist(aircraft);
        world.getMinecraftServer().getCommandManager().executeCommand(world.getMinecraftServer(),"save-all flush");
        System.out.println("[air-defense-fixture] PASS native CAP launch, AA missile release, finite debit, reservation, crew HOLD; aircraft="+aircraft.getUniqueID()+" site="+siteId);
        complete=true;
    }
    private void resume(SimulationRuntime runtime) throws Exception {
        if(ticks<60) return;
        SimulationData.Site site=runtime.data().getSite(siteId);
        assertThat(site!=null,"site survived process restart");
        keepTicking(site.bounds.min.add(20,1,20));
        for(int x=site.bounds.min.getX()>>4;x<=site.bounds.max.getX()>>4;x++)
            for(int z=site.bounds.min.getZ()>>4;z<=site.bounds.max.getZ()>>4;z++) world.getChunkProvider().provideChunk(x,z);
        net.minecraft.nbt.NBTTagList records=((net.minecraft.world.storage.WorldSavedData)AirSortieData.get(world)).writeToNBT(new NBTTagCompound()).getTagList("Sorties",10);
        NBTTagCompound saved=null;
        for(int i=0;i<records.tagCount();i++) if(siteId.equals(records.getCompoundTagAt(i).getUniqueId("Site"))) {
            assertThat(saved==null,"one persisted site sortie"); saved=records.getCompoundTagAt(i);
        }
        assertThat(saved!=null,"active sortie survived process restart");
        Entity entity=world.getEntityFromUuid(saved.getUniqueId("Aircraft"));
        if(entity==null || runtime.activeAsset(entity)==null) return;
        aircraft=(MCH_EntityAircraft)entity;
        NBTTagCompound assignment=aircraft.getEntityData().getCompoundTag(ParkedVehicleAccess.MCHELI_ASSIGNMENT);
        int spent=Math.max(assignment.getInteger("InterceptorReleases"),saved.getCompoundTag("Assignment").getInteger("InterceptorReleases"));
        int ammunition=McHeliInterceptorCombat.weapon(aircraft).getAmmo();
        Entity priorTarget=assignment.hasUniqueId("InterceptorTarget")?world.getEntityFromUuid(assignment.getUniqueId("InterceptorTarget")):null;
        if(priorTarget!=null) priorTarget.setDead();
        McHeliAir.tick(aircraft,assignment,site);
        WingmanEntry restored=WingmanRegistry.get(aircraft.getUniqueID());
        assertThat(restored!=null && restored.order!=null && restored.order.hasType(MissionType.CAP),"native CAP registry restored");
        assertThat(saved.getUniqueId("Sortie").equals(assignment.getUniqueId("AirSortie")),"stable sortie identity restored");
        assertThat(assignment.getInteger("InterceptorReleases")==spent,"accepted release counter not replayed");
        assertThat(McHeliInterceptorCombat.weapon(aircraft).getAmmo()<=ammunition
                && McHeliInterceptorCombat.weapon(aircraft).getAmmo()<=6-spent,"no ammunition gain after restart");
        McHeliAir.tick(aircraft,assignment,site);
        assertThat(WingmanRegistry.get(aircraft.getUniqueID())==restored,"repeated reconciliation keeps one registry entry");
        assertThat(McHeliInterceptorCombat.resolveTarget(world,aircraft)==null,"removed target denied after restart");
        world.getMinecraftServer().getCommandManager().executeCommand(world.getMinecraftServer(),"save-all flush");
        System.out.println("[air-defense-fixture] PASS process-restart CAP reconciliation aircraft="+aircraft.getUniqueID()
                +" spent="+spent+" ammunition="+McHeliInterceptorCombat.weapon(aircraft).getAmmo());
        complete=true;
    }
    private void keepTicking(BlockPos position) {
        if(tickingTicket==null) {
            tickingTicket=net.minecraftforge.common.ForgeChunkManager.requestTicket(this,world,
                    net.minecraftforge.common.ForgeChunkManager.Type.NORMAL);
            assertThat(tickingTicket!=null,"fixture chunk ticket available");
        }
        net.minecraftforge.common.ForgeChunkManager.forceChunk(tickingTicket,new net.minecraft.util.math.ChunkPos(position));
    }
    private static void assertThat(boolean condition,String detail) {
        if(!condition) throw new AssertionError(detail);
        System.out.println("[air-defense-fixture] PASS "+detail);
    }
}
