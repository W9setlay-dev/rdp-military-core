package com.rdp.militarycore.mixin;

import com.rdp.militarycore.player.FactionPlayerCapability;
import com.rdp.militarycore.player.IFactionData;
import com.rdp.militarycore.recon.SatelliteResearchHandler;
import com.wartec.wartecmod.port.entity.EntityCustomUav;
import com.wartec.wartecmod.port.uav.UavBuild;
import com.wartec.wartecmod.port.uav.UavMission;
import com.wartec.wartecmod.port.uav.UavReconReport;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.wartec.wartecmod.port.entity.EntityCustomUav", remap = false)
public abstract class MixinCustomUavFactionCapture {
    private static final String FACTION_KEY = "RdpReconFaction";

    @Inject(method = "configure(Lcom/wartec/wartecmod/port/uav/UavBuild;"
            + "Lcom/wartec/wartecmod/port/uav/UavMission;"
            + "Lcom/wartec/wartecmod/port/uav/UavReconReport;"
            + "Lnet/minecraft/entity/player/EntityPlayer;)V",
            at = @At("RETURN"), remap = false)
    private void rdp$captureFactionContext(UavBuild build, UavMission mission, UavReconReport report,
                                           EntityPlayer owner, CallbackInfo callbackInfo) {
        EntityCustomUav uav = (EntityCustomUav) (Object) this;
        if (uav.world.isRemote || !(owner instanceof EntityPlayerMP) || owner.world != uav.world) {
            return;
        }
        IFactionData factionData = FactionPlayerCapability.get(owner);
        String factionId = factionData.getFactionId();
        NBTTagCompound entityData = uav.getEntityData();
        if (factionId == null || !SatelliteResearchHandler.hasResearch(owner,
                SatelliteResearchHandler.Feature.SPY_INTERFACE)) {
            entityData.removeTag(FACTION_KEY);
            entityData.removeTag("RdpReconReporter");
            entityData.removeTag("RdpReconReporterName");
            entityData.removeTag("RdpReconSatRecon");
            entityData.removeTag("RdpReconDeep");
            entityData.removeTag("RdpReconTargeting");
            entityData.removeTag("RdpReconPublished");
            return;
        }
        entityData.setString(FACTION_KEY, factionId);
        entityData.setString("RdpReconReporter", owner.getUniqueID().toString());
        entityData.setString("RdpReconReporterName", owner.getName());
        entityData.setBoolean("RdpReconSatRecon", SatelliteResearchHandler.hasResearch(owner,
                SatelliteResearchHandler.Feature.RECON_REPORT));
        entityData.setBoolean("RdpReconDeep", SatelliteResearchHandler.hasResearch(owner,
                SatelliteResearchHandler.Feature.DEEP_RECON));
        entityData.setBoolean("RdpReconTargeting", SatelliteResearchHandler.hasResearch(owner,
                SatelliteResearchHandler.Feature.TARGETING));
        entityData.removeTag("RdpReconPublished");
    }
}
