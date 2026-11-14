package com.rdp.militarycore.client;

import com.rdp.militarycore.CommonProxy;
import com.rdp.militarycore.campaign.FieldStationSmoke;
import com.rdp.militarycore.campaign.LivingPerimeterSmoke;
import com.rdp.militarycore.campaign.OldFactorySmoke;
import com.rdp.militarycore.projectile.CoreGuidedProjectile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.RenderSnowball;
import net.minecraft.init.Items;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public final class ClientProxy extends CommonProxy {
    @Override
    public void registerRenderers() {
        RenderingRegistry.registerEntityRenderingHandler(CoreGuidedProjectile.class,
                manager -> new RenderSnowball<CoreGuidedProjectile>(manager, Items.ARROW,
                        Minecraft.getMinecraft().getRenderItem()));
        FieldStationSmoke.registerIfRequested();
        OldFactorySmoke.registerIfRequested();
        LivingPerimeterSmoke.registerIfRequested();
    }
}
