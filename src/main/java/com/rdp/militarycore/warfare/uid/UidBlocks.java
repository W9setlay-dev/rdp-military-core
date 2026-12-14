package com.rdp.militarycore.warfare.uid;

import com.rdp.militarycore.FactionCore;
import net.minecraft.block.*;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.*;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;
import javax.annotation.Nullable;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = FactionCore.MOD_ID)
public final class UidBlocks {
    public static final SensorBlock SENSOR = new SensorBlock();
    public static final Item CARTRIDGE = new Item().setRegistryName(FactionCore.MOD_ID, "uid_cartridge")
            .setTranslationKey("rdp.uid_cartridge").setCreativeTab(CreativeTabs.REDSTONE);
    private UidBlocks() {}
    @SubscribeEvent public static void blocks(RegistryEvent.Register<Block> event) {
        event.getRegistry().register(SENSOR);
        GameRegistry.registerTileEntity(SensorTile.class, new ResourceLocation(FactionCore.MOD_ID, "uid_sensor"));
    }
    @SubscribeEvent public static void items(RegistryEvent.Register<Item> event) {
        event.getRegistry().register(new ItemBlock(SENSOR).setRegistryName(SENSOR.getRegistryName()));
        event.getRegistry().register(CARTRIDGE);
    }
    public static final class SensorBlock extends Block {
        SensorBlock() {
            super(Material.IRON); setRegistryName(FactionCore.MOD_ID, "uid_sensor"); setTranslationKey("rdp.uid_sensor");
            setHardness(3); setResistance(10); setCreativeTab(CreativeTabs.REDSTONE);
        }
        @Override public boolean hasTileEntity(IBlockState state) { return true; }
        @Override public TileEntity createTileEntity(World world, IBlockState state) { return new SensorTile(); }
        @Override public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player,
                EnumHand hand, EnumFacing side, float x, float y, float z) {
            if (!world.isRemote && world instanceof WorldServer && FactionCore.INSTANCE.uid() != null) {
                TileEntity tile = world.getTileEntity(pos);
                if (tile instanceof SensorTile) player.sendMessage(new TextComponentString(
                        FactionCore.INSTANCE.uid().describe((WorldServer)world, ((SensorTile)tile).sensor, player)));
            }
            return true;
        }
    }
    public static final class SensorTile extends TileEntity {
        @Nullable public UUID sensor;
        private boolean invalidBinding;
        public boolean bind(UUID id) {
            if (invalidBinding || sensor != null && !sensor.equals(id)) return false;
            sensor = id; markDirty(); return true;
        }
        @Override public void readFromNBT(NBTTagCompound tag) {
            super.readFromNBT(tag);
            invalidBinding = tag.getBoolean("InvalidBinding") || (tag.hasKey("SensorMost") || tag.hasKey("SensorLeast")) && !tag.hasUniqueId("Sensor");
            sensor = tag.hasUniqueId("Sensor") ? tag.getUniqueId("Sensor") : null;
        }
        @Override public NBTTagCompound writeToNBT(NBTTagCompound tag) {
            super.writeToNBT(tag);
            if (sensor != null) tag.setUniqueId("Sensor", sensor);
            if (invalidBinding) tag.setBoolean("InvalidBinding", true);
            return tag;
        }
    }
}
