package com.rdp.militarycore.mixin;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.claims.SiteAction;
import com.wartec.wartecmod.port.gameplay.TileEntityPlanningTerminal;
import com.wartec.wartecmod.port.gui.ContainerPlanningTerminal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.WorldServer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The native planning packet handler calls this check before reading or changing terminal state. */
@Mixin(ContainerPlanningTerminal.class)
public abstract class MixinWarTechPlanningTerminal {
    @Shadow(remap = false) @Final public TileEntityPlanningTerminal tile;

    @Inject(method = "func_75145_c(Lnet/minecraft/entity/player/EntityPlayer;)Z",
            at = @At("RETURN"), cancellable = true, remap = false)
    private void militaryCheckTerminal(EntityPlayer player, CallbackInfoReturnable<Boolean> result) {
        if (!result.getReturnValueZ() || tile == null || !(player.world instanceof WorldServer)
                || tile.getWorld() != player.world || FactionCore.INSTANCE == null) return;
        WorldServer world = (WorldServer) player.world;
        if (!world.getMinecraftServer().isCallingFromMinecraftThread()) {
            result.setReturnValue(false);
            return;
        }
        String reason = FactionCore.INSTANCE.getSiteAuthorization().denial(player, world, tile.getPos(),
                SiteAction.USE_NETWORK);
        if (reason != null) {
            result.setReturnValue(false);
            FactionCore.INSTANCE.getSiteAuthorization().report(player, world, tile.getPos(),
                    SiteAction.USE_NETWORK, reason);
        }
    }
}
