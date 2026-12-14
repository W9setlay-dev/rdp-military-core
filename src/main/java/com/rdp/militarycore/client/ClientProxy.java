package com.rdp.militarycore.client;

import com.rdp.militarycore.CommonProxy;
import com.rdp.militarycore.projectile.CoreGuidedProjectile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.RenderSnowball;
import net.minecraft.init.Items;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public final class ClientProxy extends CommonProxy {
    @Override public void alert(String category, int bearing, int confidence) {
        Minecraft client = Minecraft.getMinecraft();
        client.addScheduledTask(() -> {
            if (client.player != null) client.player.sendStatusMessage(new net.minecraft.util.text.TextComponentString(
                    "Faction alert: " + category + " bearing " + bearing + "°, confidence " + confidence + "%"), true);
        });
    }
    @Override
    public void registerRenderers() {
        RenderingRegistry.registerEntityRenderingHandler(com.rdp.militarycore.warfare.uid.EntityUidDrill.class,
                RenderUidDrill::new);
        RenderingRegistry.registerEntityRenderingHandler(CoreGuidedProjectile.class,
                manager -> new RenderSnowball<>(manager, Items.ARROW,
                        Minecraft.getMinecraft().getRenderItem()));
    }
}
