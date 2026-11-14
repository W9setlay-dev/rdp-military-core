package com.rdp.militarycore.integration;

import net.darkhax.gamestages.GameStageHelper;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.Loader;

/** Server-side stage lookup and verified native grants. */
public final class GameStagesBridge {
    private GameStagesBridge() { }

    public static boolean hasStage(EntityPlayer player, String stage) {
        return Loader.isModLoaded("gamestages") && serverThread(player)
                && GameStageHelper.hasStage(player, stage);
    }

    public static boolean grant(EntityPlayer player, String stage) {
        if (!Loader.isModLoaded("gamestages") || !serverThread(player)) {
            return false;
        }
        if (!GameStageHelper.hasStage(player, stage)) {
            GameStageHelper.addStage(player, stage);
        }
        return GameStageHelper.hasStage(player, stage);
    }

    private static boolean serverThread(EntityPlayer player) {
        return player.world instanceof WorldServer
                && ((WorldServer) player.world).getMinecraftServer().isCallingFromMinecraftThread();
    }
}
