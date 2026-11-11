package com.rdp.militarycore.recon;

import net.darkhax.gamestages.GameStageHelper;
import net.minecraft.entity.player.EntityPlayer;

public final class SatelliteResearchHandler {
    private SatelliteResearchHandler() {
    }

    public static boolean hasResearch(EntityPlayer player, Feature feature) {
        return player != null && GameStageHelper.hasStage(player, feature.requiredStage);
    }

    public enum Feature {
        SPY_INTERFACE("sat_basic"),
        RECON_REPORT("sat_recon"),
        DEEP_RECON("sat_deep"),
        TARGETING("sat_targeting");

        private final String requiredStage;

        Feature(String requiredStage) {
            this.requiredStage = requiredStage;
        }

        public String getRequiredStage() {
            return requiredStage;
        }
    }
}
