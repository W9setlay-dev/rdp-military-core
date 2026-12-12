package com.rdp.militarycore.client;

import com.rdp.militarycore.CommonProxy;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public final class ClientProxy extends CommonProxy {
    @Override
    public void registerRenderers() {
        // No startup-time entity renderer is required. Keeping this method empty
        // avoids direct Cleanroom remapping assumptions in vanilla item fields.
    }
}
