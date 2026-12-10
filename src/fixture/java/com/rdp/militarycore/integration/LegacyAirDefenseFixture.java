package com.rdp.militarycore.integration;

import com.google.gson.JsonParser;
import com.norwood.mcheli.aircraft.MCH_EntityAircraft;
import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.ai.actor.SpawnProvenance;
import com.rdp.militarycore.simulation.*;
import com.wartec.wartecmod.port.entity.*;
import com.wartec.wartecmod.port.garrison.EntityGarrisonNpc;
import com.wartec.wartecmod.port.gameplay.TileEntityWarTechMachine;
import com.wartec.wartecmod.port.network.MissileTrackingService;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import java.util.*;

/** Opt-in disposable server checks; never packaged in the production mod. */
final class LegacyAirDefenseFixture {
    private static final String OWNER = "rdp:rduc";
    private final UUID siteId = UUID.nameUUIDFromBytes("legacy-air-defense-fixture".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    private BlockPos origin;
    private EntityWarTechBase tor, pantsir, radar;
    private TileEntityWarTechMachine patriot;
    private EntityGarrisonNpc crew;
    private MCH_EntityAircraft target;
    private final List<EntityGarrisonNpc> operators = new ArrayList<>();
    private int phase, start;
    private final Set<UUID> seen = new HashSet<>();

    boolean step(SimulationRuntime runtime, WorldServer world, int tick) throws Exception {
        if(Boolean.getBoolean("rdp.airDefense.fixtureLegacyResume")) return resume(runtime,world,tick);
        SimulationData data = runtime.data();
        if (origin == null) {
            if (tick < 40) return false;
            origin = new BlockPos(world.getSpawnPoint().getX()+32, 64, world.getSpawnPoint().getZ()+32);
            world.getGameRules().setOrCreateGameRule("doMobSpawning", "false");
            for (int x=0; x<=96; x+=16) for (int z=0; z<=96; z+=16)
                world.getChunkProvider().provideChunk((origin.getX()+x)>>4, (origin.getZ()+z)>>4);
            for (int x=4; x<60; x++) for (int z=4; z<25; z++)
                world.setBlockState(origin.add(x,0,z), Blocks.STONE.getDefaultState());
            BlockPos pos=origin.add(56,1,16);
            net.minecraft.block.Block block=ForgeRegistries.BLOCKS.getValue(new ResourceLocation("wartecmod:patriotlauncher"));
            world.setBlockState(pos,block.getDefaultState());
            block.onBlockPlacedBy(world,pos,world.getBlockState(pos),new net.minecraft.entity.item.EntityArmorStand(world),new ItemStack(block));
            patriot=(TileEntityWarTechMachine)world.getTileEntity(pos);
            check(patriot!=null,"Patriot native tile exists");
            data.registerSite(new SimulationData.Site(siteId, new SiteBounds(0,origin,origin.add(96,36,96)),
                    "rpuc_forward_base", OWNER, 32));
            data.setSiteDefenseArmed(siteId, OWNER, true);
            data.setRelation(OWNER,"rdp:chaos_insurgency",com.rdp.militarycore.faction.FactionRelation.HOSTILE);
            tor = vehicle(world,"TOR_M1","Fixture Tor",12,8);
            pantsir = vehicle(world,"PANTSIR_S2","Fixture Pantsir",28,12);
            radar = vehicle(world,"RADAR_TRUCK","Fixture Radar",44,0);
            pantsir.setInventorySlotContents(13,new ItemStack(com.wartec.wartecmod.port.content.WarTechContent.PANTSIR_30MM_BELT));
            crew = operator(runtime,world,"RIFLEMAN",8,8,true);
            operators.add(operator(runtime,world,"ROCKET_TROOPER",12,10,false));
            operators.add(operator(runtime,world,"ROCKET_TROOPER",28,10,false));
            operators.add(operator(runtime,world,"SIGNALMAN",44,10,false));
            patriot.setOwnerTeam(OWNER); patriot.setPower(patriot.getMaxPower());
            net.minecraft.inventory.IInventory magazine=(net.minecraft.inventory.IInventory)patriot;
            for(int slot=0;slot<magazine.getSizeInventory();slot++) {
                ItemStack ammo=new ItemStack(com.wartec.wartecmod.port.content.WarTechContent.ITEM_MISSILE_ANTI_AIR_TIER_2);
                if(magazine.isItemValidForSlot(slot,ammo)) magazine.setInventorySlotContents(slot,ammo);
            }
            net.minecraft.tileentity.TileEntity tile=patriot;
            net.minecraft.nbt.NBTTagCompound settings=tile.writeToNBT(new net.minecraft.nbt.NBTTagCompound());
            settings.setBoolean("SamEnabled",true);
            settings.setBoolean("SamAutoFire",false);
            tile.readFromNBT(settings);
            operators.add(operator(runtime,world,"ROCKET_TROOPER",56,18,false));
            start=tick;
            return false;
        }
        SimulationData.Site site=data.getSite(siteId);
        crew.setPosition(origin.getX()+8,65,origin.getZ()+8);
        tor.setPosition(origin.getX()+12.5,65,origin.getZ()+16.5);
        pantsir.setPosition(origin.getX()+28.5,65,origin.getZ()+16.5);
        radar.setPosition(origin.getX()+44.5,65,origin.getZ()+16.5);
        if (target != null && !target.isDead) {
            target.setPosition(origin.getX()+28,85,origin.getZ()+78);
            target.motionX=target.motionY=target.motionZ=0;
        }
        if (phase==0) {
            if(tick-start<100 || runtime.activeAsset(tor)==null || runtime.activeAsset(pantsir)==null) return false;
            check("TOR_M1".equals(WarTechProvider.legacyDefenseType(tor)),"Tor variant retained");
            check("PANTSIR_S2".equals(WarTechProvider.legacyDefenseType(pantsir)),"Pantsir variant retained");
            check(tor instanceof ParkedVehicleAccess.DefenseGuarded,"legacy site mixin applied");
            check(WarTechProvider.mobileDefenseRole(tor,OWNER)!=null,"Tor mobile enrollment supported");
            check(WarTechProvider.mobileDefenseRole(pantsir,OWNER)!=null,"Pantsir mobile enrollment supported");
            target=target(world);
            phase=1; start=tick;
            return false;
        }
        EntityWarTechBase launcher=phase==1?tor:pantsir;
        tor.setLegacyFireMode(phase==1?1:0);
        pantsir.setLegacyFireMode(phase==2 || phase==3?1:0);
        if(tick%100==0) System.out.println("[legacy-defense] tick="+tick+" phase="+phase
                +" tor="+tor.commandDefenseTelemetry()+" pantsir="+pantsir.commandDefenseTelemetry()
                +" contact="+MissileTrackingService.hasDefenseContact(world,target,launcher.getPositionVector(),OWNER,false)
                +" allowed="+RegisteredSites.current().permitsInterception(launcher,target)
                +" patriot="+patriot.commandDefenseTelemetry());
        if(phase<=2) {
            for(Entity entity:new ArrayList<>(world.loadedEntityList)) {
                if(!(entity instanceof EntityWarTechMissile) || !seen.add(entity.getUniqueID())) continue;
                net.minecraft.nbt.NBTTagCompound binding=entity.getEntityData().getCompoundTag("RdpWarTechDefense");
                if(!binding.hasUniqueId("Launcher") || !launcher.getUniqueID().equals(binding.getUniqueId("Launcher"))) continue;
                check(binding.getUniqueId("Site").equals(siteId),"native missile bound to correct site phase="+phase);
                check(binding.getInteger("Tier")== (phase==1?2:1),"native interceptor tier phase="+phase);
                check(rounds(launcher)==(phase==1?7:11),"finite native ammunition debit phase="+phase);
                check(WarTechDefenseFlight.permitsGuidance((EntityWarTechMissile)entity),"authorized retained guidance phase="+phase);
                crew.setNoAI(true);
                check(!RegisteredSites.current().permitsInterception(launcher,target),"crew loss denies acquisition phase="+phase);
                check(!WarTechDefenseFlight.permitsGuidance((EntityWarTechMissile)entity),"crew loss denies guidance phase="+phase);
                if(phase==2) {
                    java.lang.reflect.Method fire=EntityWarTechGroundVehicle.class.getDeclaredMethod("fireGunBurst",Entity.class,
                            double.class,double.class,double.class,double.class);
                    fire.setAccessible(true);
                    int ammunition=beltRounds(); int power=pantsir.getLegacyPower();
                    fire.invoke(pantsir,target,target.posX,target.posY,target.posZ,pantsir.getDistanceSq(target));
                    check(beltRounds()==ammunition && pantsir.getLegacyPower()==power,"crew loss blocks Pantsir gun debit");
                }
                crew.setNoAI(false);
                data.setSiteDefenseArmed(siteId,OWNER,false);
                check(!RegisteredSites.current().permitsInterception(launcher,target),"disarmed site denies fire phase="+phase);
                data.setSiteDefenseArmed(siteId,OWNER,true);
                ((EntityWarTechMissile)entity).setDead();
                MissileTrackingService.releaseReservation(world,target.getEntityId(),entity.getEntityId());
                target.setDead(); target=target(world);
                launcher.setLegacyFireMode(0);
                if(phase==2) for(int i=0;i<12;i++) pantsir.setInventorySlotContents(i,ItemStack.EMPTY);
                phase++; start=tick;
                return false;
            }
        } else if(phase==3) {
            if(beltRounds()==com.wartec.wartecmod.port.content.PantsirAmmoBeltItem.CAPACITY) return false;
            check(beltRounds()<com.wartec.wartecmod.port.content.PantsirAmmoBeltItem.CAPACITY,"native Pantsir gun burst consumes finite rounds");
            target.setDead(); target=target(world);
            pantsir.setLegacyFireMode(0);
            phase++; start=tick;
            return false;
        } else {
            java.lang.reflect.Method engage=TileEntityWarTechMachine.class.getDeclaredMethod("engageTarget",Entity.class);
            engage.setAccessible(true);
            if(!(Boolean)engage.invoke(patriot,target)) return false;
            EntityWarTechMissile shot=null;
            for(Entity entity:world.loadedEntityList) if(entity instanceof EntityWarTechMissile
                    && entity.getEntityData().getCompoundTag("RdpWarTechDefense").getUniqueId("Site").equals(siteId)
                    && !entity.getEntityData().getCompoundTag("RdpWarTechDefense").hasUniqueId("Launcher")) shot=(EntityWarTechMissile)entity;
            check(shot!=null,"Patriot native missile released with site binding");
            check(WarTechDefenseFlight.permitsGuidance(shot),"Patriot retained guidance authorized");
            crew.setNoAI(true);
            check(!(Boolean)engage.invoke(patriot,target),"Patriot crew loss denies native release");
            check(!WarTechDefenseFlight.permitsGuidance(shot),"Patriot crew loss denies guidance");
            net.minecraft.nbt.NBTTagCompound receipt=RegisteredSites.Journal.get(world).operation(siteId,"legacy-fixture",true);
            receipt.setUniqueId("Tor",tor.getUniqueID()); receipt.setUniqueId("Pantsir",pantsir.getUniqueID());
            receipt.setInteger("TorRounds",rounds(tor)); receipt.setInteger("PantsirRounds",rounds(pantsir));
            receipt.setInteger("GunRounds",beltRounds());
            receipt.setInteger("PatriotRounds",patriot.getSamAmmoCount());
            receipt.setLong("Patriot",patriot.getPos().toLong());
            RegisteredSites.Journal.get(world).markDirty(); RegisteredSites.Journal.get(world).flush(world);
            world.getMinecraftServer().getCommandManager().executeCommand(world.getMinecraftServer(),"save-all flush");
            System.out.println("[legacy-defense] PASS Tor/Pantsir/Patriot native release and crew HOLD");
            return true;
        }
        if(tick-start>1000) throw new AssertionError("native legacy release timeout phase="+phase);
        return false;
    }

    private boolean resume(SimulationRuntime runtime,WorldServer world,int tick) throws Exception {
        if(tick<60) return false;
        SimulationData.Site site=runtime.data().getSite(siteId);
        check(site!=null,"legacy site persists after process restart");
        for(int x=site.bounds.min.getX()>>4;x<=site.bounds.max.getX()>>4;x++)
            for(int z=site.bounds.min.getZ()>>4;z<=site.bounds.max.getZ()>>4;z++) world.getChunkProvider().provideChunk(x,z);
        net.minecraft.nbt.NBTTagCompound receipt=RegisteredSites.Journal.get(world).operation(siteId,"legacy-fixture",false);
        Entity torEntity=world.getEntityFromUuid(receipt.getUniqueId("Tor"));
        Entity pantsirEntity=world.getEntityFromUuid(receipt.getUniqueId("Pantsir"));
        if(torEntity==null || pantsirEntity==null || runtime.activeAsset(torEntity)==null || runtime.activeAsset(pantsirEntity)==null) return false;
        tor=(EntityWarTechBase)torEntity; pantsir=(EntityWarTechBase)pantsirEntity;
        check("TOR_M1".equals(WarTechProvider.legacyDefenseType(tor)),"Tor variant and UUID survive restart");
        check("PANTSIR_S2".equals(WarTechProvider.legacyDefenseType(pantsir)),"Pantsir variant and UUID survive restart");
        check(rounds(tor)==receipt.getInteger("TorRounds") && rounds(pantsir)==receipt.getInteger("PantsirRounds"),"no interceptor refill after restart");
        check(beltRounds()<=receipt.getInteger("GunRounds"),"no Pantsir gun refill after restart");
        patriot=(TileEntityWarTechMachine)world.getTileEntity(BlockPos.fromLong(receipt.getLong("Patriot")));
        check(patriot!=null && OWNER.equals(patriot.getOwnerTeam()),"Patriot owner and tile survive restart");
        check(patriot.getSamAmmoCount()<=receipt.getInteger("PatriotRounds"),"no Patriot ammunition refill after restart");
        check(world.loadedEntityList.stream().filter(e->"Fixture Tor".equals(e.getCustomNameTag())).count()==1
                && world.loadedEntityList.stream().filter(e->"Fixture Pantsir".equals(e.getCustomNameTag())).count()==1,"no duplicate legacy vehicles after restart");
        System.out.println("[legacy-defense] PASS process-restart legacy identity, finite ammunition and no duplication");
        return true;
    }

    private EntityWarTechBase vehicle(WorldServer world,String type,String name,int x,int rounds) throws Exception {
        RcSiteConfig.Slot slot=new RcSiteConfig.Slot(new JsonParser().parse("{\"id\":\"fixture\",\"type\":\""+type
                +"\",\"offset\":["+x+",1,16],\"facing\":\"south\",\"initialPower\":1000000,\"interceptors\":"+rounds+"}").getAsJsonObject(),true,false);
        check(SiteDeployment.Vehicle.available(slot),"native platform available "+type);
        EntityWarTechBase vehicle=(EntityWarTechBase)SiteDeployment.Vehicle.create(world,slot,OWNER);
        SiteDeployment.Vehicle.supply(vehicle,slot);
        vehicle.setCustomNameTag(name); vehicle.setPosition(origin.getX()+x+.5,65,origin.getZ()+16.5);
        vehicle.setDeployed(true); vehicle.setLegacyFireMode(0);
        check(world.spawnEntity(vehicle),"native platform spawned "+type);
        return vehicle;
    }
    private EntityGarrisonNpc operator(SimulationRuntime runtime,WorldServer world,String role,int x,int z,boolean enroll) throws Exception {
        RcSiteConfig.Slot slot=new RcSiteConfig.Slot(new JsonParser().parse("{\"id\":\"crew\",\"type\":\"wartecmod:garrison_npc\","
                +"\"role\":\"air_defense_crew\",\"garrisonRole\":\""+role+"\",\"offset\":["+x+",1,"+z+"],\"facing\":\"north\"}").getAsJsonObject(),false,false);
        EntityGarrisonNpc actor=(EntityGarrisonNpc)NativeSiteNpc.createGarrison(world,slot,origin.add(x,1,z),OWNER,siteId);
        actor.setPosition(origin.getX()+x,65,origin.getZ()+z);
        if(enroll) {
            runtime.data().enrollActor(actor.getUniqueID(),siteId,0,"wartecmod:garrison_npc",OWNER,StationedDefenseCrew.ROLE,
                    new SpawnProvenance(UUID.randomUUID(),siteId,actor.getClass().getName(),WarTechProvider.activeHash()));
            StationedDefenseCrew.bind(actor,siteId,OWNER,StationedDefenseCrew.ROLE);
        }
        check(world.spawnEntity(actor),"native crew spawned "+role);
        return actor;
    }
    private MCH_EntityAircraft target(WorldServer world) {
        com.norwood.mcheli.helicopter.MCH_ItemHeli item=(com.norwood.mcheli.helicopter.MCH_ItemHeli)
                ForgeRegistries.ITEMS.getValue(new ResourceLocation("mcheli:ah-6x"));
        MCH_EntityAircraft aircraft=item.createAircraft(world,origin.getX()+28,85,origin.getZ()+78,new ItemStack(item));
        aircraft.changeType(aircraft.getTypeName()); aircraft.setFuel(600);
        check(world.spawnEntity(aircraft),"native hostile target spawned");
        FactionCore.INSTANCE.registerEntityClaim(world,aircraft,new ResourceLocation("rdp:chaos_insurgency"));
        return aircraft;
    }
    private int rounds(EntityWarTechBase vehicle) {
        int count=0;
        for(int i=0;i<(vehicle.isTor()?8:12);i++) if(vehicle.isRequiredInterceptor(vehicle.getStackInSlot(i))) count++;
        return count;
    }
    private int beltRounds() {
        return com.wartec.wartecmod.port.content.PantsirAmmoBeltItem.getRounds(pantsir.getStackInSlot(13));
    }
    private static void check(boolean condition,String detail) {
        if(!condition) throw new AssertionError(detail);
        System.out.println("[legacy-defense] PASS "+detail);
    }
}
