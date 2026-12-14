package com.rdp.militarycore.client;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.warfare.uid.UidBlocks;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.item.Item;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

@Mod.EventBusSubscriber(modid = FactionCore.MOD_ID, value = Side.CLIENT)
public final class UidModels {
    @SubscribeEvent public static void register(ModelRegistryEvent event) {
        ModelLoader.setCustomModelResourceLocation(Item.getItemFromBlock(UidBlocks.SENSOR), 0,
                new ModelResourceLocation(UidBlocks.SENSOR.getRegistryName(), "inventory"));
        ModelLoader.setCustomModelResourceLocation(UidBlocks.CARTRIDGE, 0,
                new ModelResourceLocation(UidBlocks.CARTRIDGE.getRegistryName(), "inventory"));
    }
}
