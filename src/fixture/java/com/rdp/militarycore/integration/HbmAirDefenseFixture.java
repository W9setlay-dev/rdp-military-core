package com.rdp.militarycore.integration;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.simulation.SimulationData;
import com.wartec.wartecmod.port.entity.EntityWarTechBase;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.items.IItemHandlerModifiable;
import java.util.UUID;

/** Native HBM release, layer contention and terminal attribution in the disposable scene. */
final class HbmAirDefenseFixture {
    private TileEntity pad;
    private Entity target, shot;
    private int started;
    private IItemHandlerModifiable magazine;
    private UUID destroyedBy;
    private com.rdp.militarycore.FactionEventBus.Subscription destructionReceipt;

    boolean step(WorldServer world, SimulationData.Site site, BlockPos origin, EntityWarTechBase tor,
                 com.wartec.wartecmod.port.garrison.EntityGarrisonNpc crew, int tick) throws Exception {
        if(pad==null) {
            destructionReceipt = FactionCore.INSTANCE.getEventBus().subscribe(com.rdp.militarycore.events.ProjectileInterceptionEvent.class, receipt -> {
                if (receipt.outcome == com.rdp.militarycore.events.ProjectileInterceptionEvent.Outcome.DESTROYED
                        && "hbm".equals(receipt.provider) && target != null && target.getUniqueID().equals(receipt.target)) destroyedBy = receipt.interceptor;
            });
            for(int x=72;x<=90;x++) for(int z=0;z<=30;z++) world.setBlockState(origin.add(x,0,z),Blocks.STONE.getDefaultState());
            pad=place(world,origin.add(80,1,8),"launch_pad");
            TileEntity radar=place(world,origin.add(80,1,24),"machine_radar");
            pad.getClass().getMethod("setPower",long.class).invoke(pad,pad.getClass().getMethod("getMaxPower").invoke(pad));
            magazine=(IItemHandlerModifiable)pad.getClass().getField("inventory").get(pad);
            magazine.setStackInSlot(0,new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation("hbm:missile_anti_ballistic"))));
            radar.getClass().getField("scanMissiles").setBoolean(radar,true);
            radar.getClass().getField("power").setLong(radar,1_000_000L);
            started=tick;
            return false;
        }
        if(tick-started>500) throw new AssertionError("HBM native acceptance timed out; hold="+HbmMissileDefense.hold(world,site));
        if(shot==null) {
            if(HbmMissileDefense.hold(world,site)!=null) return false;
            target=(Entity)Class.forName(HbmMissileDefense.missileClassName("GENERIC"))
                    .getConstructor(World.class,float.class,float.class,float.class,int.class,int.class)
                    .newInstance(world,(float)(origin.getX()+80),110F,(float)(origin.getZ()+90),pad.getPos().getX(),pad.getPos().getZ());
            HbmMissileDefense.recordOrigin(target,"rdp:chaos_insurgency");
            check(world.spawnEntity(target),"native HBM ballistic threat spawned");
            FactionCore.INSTANCE.registerEntityClaim(world,target,new ResourceLocation("rdp:chaos_insurgency"));
            check(HbmMissileDefense.permitsLaunch(pad,target),"HBM admits authorized threat before reservation");
            check(RegisteredSites.current().permitsInterception(tor,target),"WarTech admits same unreserved threat");
            Object result=pad.getClass().getMethod("launchToEntity",Entity.class).invoke(pad,target);
            for(Entity entity:world.loadedEntityList) if(entity.getClass().getName().equals(HbmMissileDefense.INTERCEPTOR)
                    && entity.getEntityData().getCompoundTag("RdpHbmDefense").getUniqueId("Target").equals(target.getUniqueID())) shot=entity;
            check(shot!=null,"native HBM ABM released: "+result);
            check(magazine.getStackInSlot(0).isEmpty(),"native HBM launch debits its single round");
            check(HbmMissileDefense.authorizedTarget(shot)==target,"empty pad retains authorized in-flight guidance");
            check(HbmMissileDefense.hasActiveInterceptor(world,target,site.owner),"HBM reservation points to native ABM");
            check(!RegisteredSites.current().permitsInterception(tor,target),"HBM reservation blocks competing WarTech release in same tick");
            crew.setNoAI(true);
            check(HbmMissileDefense.authorizedTarget(shot)==null,"HBM crew loss revokes retained guidance");
            crew.setNoAI(false);
            UUID identity=pad.getTileData().getUniqueId("RdpHbmDefenseIdentity");
            pad.getTileData().setUniqueId("RdpHbmDefenseIdentity",UUID.randomUUID());
            check(HbmMissileDefense.authorizedTarget(shot)==null,"replacement HBM pad cannot authorize old flight");
            pad.getTileData().setUniqueId("RdpHbmDefenseIdentity",identity);
            started=tick;
            return false;
        }
        if(!target.isDead) return false;
        check(shot.getUniqueID().equals(destroyedBy),"native HBM terminal destruction attributed to this ABM by production receipt");
        check(target.getClass().getField("health").getInt(target)<=0,"native HBM target health reached zero");
        destructionReceipt.close();
        System.out.println("[legacy-defense] PASS HBM native release, finite debit, same-tick layer exclusion and terminal destruction");
        return true;
    }

    private TileEntity place(WorldServer world,BlockPos pos,String field) throws Exception {
        Block block=(Block)Class.forName("com.hbm.blocks.ModBlocks").getField(field).get(null);
        if ("launch_pad".equals(field)) {
            // BlockDummyable.onBlockPlacedBy returns immediately for a non-player.
            // Match its real controller metadata and invoke LaunchPad's native footprint builder.
            com.hbm.lib.ForgeDirection direction = com.hbm.lib.ForgeDirection.NORTH;
            world.setBlockState(pos, block.getStateFromMeta(direction.ordinal() + 10), 3);
            block.getClass().getMethod("fillSpace", World.class, int.class, int.class, int.class,
                    com.hbm.lib.ForgeDirection.class, int.class).invoke(block, world,
                    pos.getX() - direction.offsetX, pos.getY(), pos.getZ() - direction.offsetZ, direction, 1);
        } else world.setBlockState(pos,block.getDefaultState());
        TileEntity tile=world.getTileEntity(pos);
        check(tile!=null,"native HBM multiblock placed "+field);
        return tile;
    }
    void receipt(NBTTagCompound receipt) {
        receipt.setLong("HbmPad",pad.getPos().toLong());
        receipt.setUniqueId("HbmPadIdentity",pad.getTileData().getUniqueId("RdpHbmDefenseIdentity"));
        receipt.setInteger("HbmRounds",magazine.getStackInSlot(0).getCount());
    }
    void verifyResume(WorldServer world,NBTTagCompound receipt) throws Exception {
        TileEntity restored=world.getTileEntity(BlockPos.fromLong(receipt.getLong("HbmPad")));
        check(restored!=null && receipt.getUniqueId("HbmPadIdentity").equals(restored.getTileData().getUniqueId("RdpHbmDefenseIdentity")),"HBM pad identity survives restart");
        IItemHandlerModifiable inventory=(IItemHandlerModifiable)restored.getClass().getField("inventory").get(restored);
        check(inventory.getStackInSlot(0).getCount()==receipt.getInteger("HbmRounds"),"HBM round is not restored or replayed after restart");
    }
    private static void check(boolean condition,String message) {
        if(!condition) throw new AssertionError(message);
        System.out.println("[legacy-defense] PASS "+message);
    }
}
