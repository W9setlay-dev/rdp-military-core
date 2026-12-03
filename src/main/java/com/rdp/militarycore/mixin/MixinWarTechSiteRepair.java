bpackage com.rdp.militarycore.mixin;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.integration.RegisteredSites;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.wartec.wartecmod.port.entity.EntityWarTechBase", remap = false)
public abstract class MixinWarTechSiteRepair {
    @Unique private static final Logger RDP_LOG = LogManager.getLogger("rdp_military_site_repair");
    @Unique private RegisteredSites rdp$sites;
    @Unique private EntityPlayer rdp$operator;
    @Unique private float rdp$healthBefore;
    @Unique private int rdp$materialBefore;
    @Unique private boolean rdp$tracked;

    @Inject(method = "tryRepairDefense(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/item/ItemStack;)Z",
            at = @At("HEAD"), cancellable = true, remap = false)
    private void rdp$authorizeSiteRepair(EntityPlayer player, ItemStack material,
                                         CallbackInfoReturnable<Boolean> result) {
        rdp$tracked = false;
        rdp$sites = null;
        rdp$operator = null;
        Entity vehicle = (Entity) (Object) this;
        if (vehicle.world.isRemote || FactionCore.INSTANCE == null
                || FactionCore.INSTANCE.getSimulation() == null) return;
        RegisteredSites sites = RegisteredSites.current();
        if (!sites.isManagedWarTechDefense(vehicle)) return;
        rdp$tracked = true;
        rdp$sites = sites;
        rdp$operator = player;
        if (!sites.authorizeWarTechRepair(vehicle, player)) {
            result.setReturnValue(false);
            return;
        }
        try {
            rdp$healthBefore = ((Number) vehicle.getClass().getMethod("getHealthValue").invoke(vehicle)).floatValue();
            rdp$materialBefore = material == null ? 0 : material.getCount();
        } catch (ReflectiveOperationException | LinkageError unavailable) {
            RDP_LOG.error("Could not capture the pinned WarTech repair state; managed repair denied.", unavailable);
            result.setReturnValue(false);
        }
    }

    @Inject(method = "tryRepairDefense(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/item/ItemStack;)Z",
            at = @At("RETURN"), remap = false)
    private void rdp$recordSiteRepair(EntityPlayer player, ItemStack material,
                                      CallbackInfoReturnable<Boolean> result) {
        if (!rdp$tracked || !Boolean.TRUE.equals(result.getReturnValue()) || rdp$sites == null) return;
        Entity vehicle = (Entity) (Object) this;
        try {
            float healthAfter = ((Number) vehicle.getClass().getMethod("getHealthValue").invoke(vehicle)).floatValue();
            int materialAfter = material == null ? 0 : material.getCount();
            rdp$sites.recordWarTechRepair(vehicle, rdp$operator, rdp$healthBefore, healthAfter,
                    Math.max(0, rdp$materialBefore - materialAfter));
        } catch (ReflectiveOperationException | LinkageError unavailable) {
            RDP_LOG.error("Could not record the pinned WarTech repair result.", unavailable);
        }
    }
}
