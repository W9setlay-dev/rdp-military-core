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
    private Entity target;
    private final List<EntityGarrisonNpc> operators = new ArrayList<>();
    private int phase, start;
    private final Set<UUID> seen = new HashSet<>();
    private final HbmAirDefenseFixture hbm = new HbmAirDefenseFixture();
    private ItemStack storedBelt;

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
            checkControlIdentity(world);
            data.setRelation(OWNER,"rdp:chaos_insurgency",com.rdp.militarycore.faction.FactionRelation.HOSTILE);
            tor = vehicle(world,"TOR_M1","Fixture Tor",12,8);
            pantsir = vehicle(world,"PANTSIR_S2","Fixture Pantsir",28,12);
            radar = vehicle(world,"RADAR_TRUCK","Fixture Radar",44,0);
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
        if(phase==5) {
            tor.setLegacyFireMode(0); pantsir.setLegacyFireMode(0);
            if(!hbm.step(world,site,origin,tor,crew,tick)) return false;
            pantsir.setInventorySlotContents(13,storedBelt);
            crew.setNoAI(true);
            return finish(world);
        }
        if (target != null && !target.isDead) {
            target.setPosition(origin.getX()+28,85,origin.getZ()+90-Math.min(240,tick-start)*0.25);
            target.motionX=target.motionY=0;
            target.motionZ=-0.25;
        }
        if(target!=null && target.isDead) throw new AssertionError("Fixture target lost before release phase="+phase);
        if (phase==0) {
            if(tick-start<100 || runtime.activeAsset(tor)==null || runtime.activeAsset(pantsir)==null) return false;
            check("TOR_M1".equals(WarTechProvider.legacyDefenseType(tor)),"Tor variant retained");
            check("PANTSIR_S2".equals(WarTechProvider.legacyDefenseType(pantsir)),"Pantsir variant retained");
            check(tor instanceof ParkedVehicleAccess.DefenseGuarded,"legacy site mixin applied");
            check(WarTechProvider.mobileDefenseRole(tor,OWNER)!=null,"Tor mobile enrollment supported");
            check(WarTechProvider.mobileDefenseRole(pantsir,OWNER)!=null,"Pantsir mobile enrollment supported");
            check(rounds(tor)==8 && rounds(pantsir)==12,"native launch magazines supplied once");
            target=target(world,false);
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
                +" nativeCrew="+com.wartec.wartecmod.port.garrison.CrewRequirement.available(launcher)
                +" rounds="+rounds(launcher)+" power="+launcher.getLegacyPower()
                +" nativeTicks="+launcher.ticksExisted
                +" threatTier="+MissileTrackingService.getThreatTier(target)
                +" nativeEnvelope="+com.wartec.wartecmod.port.integration.AirDefenseFireControl.canLaunch(target,
                        new net.minecraft.util.math.Vec3d(launcher.posX,launcher.posY+3,launcher.posZ),launcher.getDefenseEngagementRange(),launcher.isTor()?2:1,36)
                +" patriot="+patriot.commandDefenseTelemetry());
        if(phase<=2) {
            for(Entity entity:new ArrayList<>(world.loadedEntityList)) {
                if(!(entity instanceof EntityWarTechMissile) || !seen.add(entity.getUniqueID())) continue;
                net.minecraft.nbt.NBTTagCompound binding=entity.getEntityData().getCompoundTag("RdpWarTechDefense");
                if(!binding.hasUniqueId("Launcher") || !launcher.getUniqueID().equals(binding.getUniqueId("Launcher"))) continue;
                check(binding.getUniqueId("Site").equals(siteId),"native missile bound to correct site phase="+phase);
                check(binding.getInteger("Tier")== (phase==1?2:1),"native interceptor tier phase="+phase);
                check(rounds(launcher)==(phase==1?7:11),"finite native ammunition debit phase="+phase);
                boolean guidance = WarTechDefenseFlight.permitsGuidance((EntityWarTechMissile)entity);
                if (!guidance) System.out.println("[legacy-defense] guidance hold=" + binding + " targetAlive=" + target.isEntityAlive()
                        + " targetPosition=" + target.getPosition() + " crewUntil=" + crew.suppressedUntil + " now=" + world.getTotalWorldTime());
                check(guidance,"authorized retained guidance phase="+phase);
                launcher.setOwnerTeam("rdp:chaos_insurgency");
                check(!WarTechDefenseFlight.permitsGuidance((EntityWarTechMissile)entity),"launcher ownership change denies retained guidance phase="+phase);
                launcher.setOwnerTeam(OWNER);
                crew.setNoAI(true);
                check(!RegisteredSites.current().permitsInterception(launcher,target),"crew loss denies acquisition phase="+phase);
                check(!WarTechDefenseFlight.permitsGuidance((EntityWarTechMissile)entity),"crew loss denies guidance phase="+phase);
                if(phase==2) {
                    pantsir.setInventorySlotContents(13,new ItemStack(com.wartec.wartecmod.port.content.WarTechContent.PANTSIR_30MM_BELT));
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
                target.setDead(); target=target(world,phase==1);
                launcher.setLegacyFireMode(0);
                if(phase==2) for(int i=0;i<12;i++) pantsir.setInventorySlotContents(i,ItemStack.EMPTY);
                phase++; start=tick;
                return false;
            }
        } else if(phase==3) {
            if(beltRounds()==com.wartec.wartecmod.port.content.PantsirAmmoBeltItem.CAPACITY) return false;
            check(beltRounds()<com.wartec.wartecmod.port.content.PantsirAmmoBeltItem.CAPACITY,"native Pantsir gun burst consumes finite rounds");
            target.setDead(); target=target(world,false);
            pantsir.setLegacyFireMode(0);
            net.minecraft.tileentity.TileEntity tile=patriot;
            net.minecraft.nbt.NBTTagCompound settings=tile.writeToNBT(new net.minecraft.nbt.NBTTagCompound());
            settings.setBoolean("SamAutoFire",true);
            tile.readFromNBT(settings);
            phase++; start=tick;
            return false;
        } else {
            java.lang.reflect.Method engage=TileEntityWarTechMachine.class.getDeclaredMethod("engageTarget",Entity.class);
            engage.setAccessible(true);
            EntityWarTechMissile shot=null;
            for(Entity entity:world.loadedEntityList) if(entity instanceof EntityWarTechMissile
                    && entity.getEntityData().getCompoundTag("RdpWarTechDefense").getUniqueId("Site").equals(siteId)
                    && !entity.getEntityData().getCompoundTag("RdpWarTechDefense").hasUniqueId("Launcher")) shot=(EntityWarTechMissile)entity;
            if(shot==null) return false;
            check(shot.getTrackedEntityId()==target.getEntityId(),"Patriot autonomous native missile released with site binding");
            check(WarTechDefenseFlight.permitsGuidance(shot),"Patriot retained guidance authorized");
            UUID identity=patriot.getTileData().getUniqueId("RdpWarTechDefenseIdentity");
            patriot.getTileData().setUniqueId("RdpWarTechDefenseIdentity",UUID.randomUUID());
            check(!WarTechDefenseFlight.permitsGuidance(shot),"replacement Patriot identity denies old guidance");
            patriot.getTileData().setUniqueId("RdpWarTechDefenseIdentity",identity);
            crew.setNoAI(true);
            check(!(Boolean)engage.invoke(patriot,target),"Patriot crew loss denies native release");
            check(!WarTechDefenseFlight.permitsGuidance(shot),"Patriot crew loss denies guidance");
            crew.setNoAI(false);
            target.setDead(); target=null;
            storedBelt=pantsir.getStackInSlot(13);
            pantsir.setInventorySlotContents(13,ItemStack.EMPTY);
            net.minecraft.tileentity.TileEntity tile=patriot;
            net.minecraft.nbt.NBTTagCompound settings=tile.writeToNBT(new net.minecraft.nbt.NBTTagCompound());
            settings.setBoolean("SamAutoFire",false); tile.readFromNBT(settings);
            phase=5;
            return false;
        }
        if(tick-start>1000) throw new AssertionError("native legacy release timeout phase="+phase);
        return false;
    }

    private boolean finish(WorldServer world) {
        net.minecraft.nbt.NBTTagCompound receipt=RegisteredSites.Journal.get(world).operation(siteId,"legacy-fixture",true);
        receipt.setUniqueId("Tor",tor.getUniqueID()); receipt.setUniqueId("Pantsir",pantsir.getUniqueID());
        receipt.setInteger("TorRounds",rounds(tor)); receipt.setInteger("PantsirRounds",rounds(pantsir));
        receipt.setInteger("GunRounds",beltRounds()); receipt.setInteger("PatriotRounds",patriot.getSamAmmoCount());
        receipt.setLong("Patriot",patriot.getPos().toLong());
        receipt.setUniqueId("PatriotIdentity",patriot.getTileData().getUniqueId("RdpWarTechDefenseIdentity"));
        hbm.receipt(receipt);
        ((net.minecraft.world.storage.WorldSavedData)RegisteredSites.Journal.get(world)).markDirty();
        RegisteredSites.Journal.get(world).flush(world);
        world.getMinecraftServer().getCommandManager().executeCommand(world.getMinecraftServer(),"save-all flush");
        System.out.println("[legacy-defense] PASS Tor/Pantsir/Patriot native release and crew HOLD");
        return true;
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
        check(receipt.getUniqueId("PatriotIdentity").equals(patriot.getTileData().getUniqueId("RdpWarTechDefenseIdentity")),"Patriot launcher identity survives restart");
        check(patriot.getSamAmmoCount()<=receipt.getInteger("PatriotRounds"),"no Patriot ammunition refill after restart");
        hbm.verifyResume(world,receipt);
        // Native load restores model display names. Count actual variants in the saved fixture footprint.
        long torCount = world.loadedEntityList.stream().filter(e -> e.isEntityAlive() && site.bounds.contains(e.getPosition())
                && "TOR_M1".equals(WarTechProvider.legacyDefenseType(e))).count();
        long pantsirCount = world.loadedEntityList.stream().filter(e -> e.isEntityAlive() && site.bounds.contains(e.getPosition())
                && "PANTSIR_S2".equals(WarTechProvider.legacyDefenseType(e))).count();
        check(torCount == 1 && pantsirCount == 1,"no duplicate legacy vehicles after restart; Tor=" + torCount + " Pantsir=" + pantsirCount);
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
        FactionCore.INSTANCE.getSimulation().data().bindAsset(vehicle.getUniqueID(),siteId,world.provider.getDimension(),
                String.valueOf(net.minecraft.entity.EntityList.getKey(vehicle)),"fixture_defense",siteId);
        vehicle.getEntityData().setUniqueId(SiteDeployment.VEHICLE_SITE,siteId);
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
    private Entity target(WorldServer world,boolean cruise) {
        if(cruise) {
            EntityWarTechMissile missile=LegacyEntityFactory.missile(world,com.wartec.wartecmod.port.content.MissileProfile.CRUISE_HE);
            missile.setPosition(origin.getX()+28,85,origin.getZ()+90);
            missile.setOwnerIdentity(null,"rdp:chaos_insurgency");
            missile.configureLegacyGroundLaunch(origin.getX()+28,65,origin.getZ()+16);
            check(world.spawnEntity(missile),"native hostile cruise threat spawned");
            FactionCore.INSTANCE.registerEntityClaim(world,missile,new ResourceLocation("rdp:chaos_insurgency"));
            return missile;
        }
        com.norwood.mcheli.helicopter.MCH_ItemHeli item=(com.norwood.mcheli.helicopter.MCH_ItemHeli)
                ForgeRegistries.ITEMS.getValue(new ResourceLocation("mcheli:ah-6x"));
        MCH_EntityAircraft aircraft=item.createAircraft(world,origin.getX()+28,85,origin.getZ()+90,new ItemStack(item));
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
    private void checkControlIdentity(WorldServer world) {
        net.minecraft.tileentity.TileEntity turret=new net.minecraft.tileentity.TileEntity() {};
        turret.setWorld(world); turret.setPos(origin.add(8,1,8));
        turret.getTileData().setUniqueId("RdpHbmTurretSite",siteId);
        net.minecraft.entity.player.EntityPlayerMP[] players={
                new net.minecraftforge.common.util.FakePlayer(world,new com.mojang.authlib.GameProfile(UUID.randomUUID(),"DefenseFake")),
                new net.minecraft.entity.player.EntityPlayerMP(world.getMinecraftServer(),world,
                        new com.mojang.authlib.GameProfile(UUID.randomUUID(),"DefenseOffline"),new net.minecraft.server.management.PlayerInteractionManager(world))};
        for(net.minecraft.entity.player.EntityPlayerMP player:players) {
            com.rdp.militarycore.player.IFactionData member=player.getCapability(com.rdp.militarycore.player.FactionPlayerCapability.CAPABILITY,null);
            check(member!=null,"server control fixture has faction capability");
            member.setFactionId(OWNER);
            check(!HbmStructureTurrets.permitsControl(turret,player),"managed HBM control rejects unconnected operator "+player.getName());
        }
    }
    private static void check(boolean condition,String detail) {
        if(!condition) throw new AssertionError(detail);
        System.out.println("[legacy-defense] PASS "+detail);
    }
}
