package com.rdp.militarycore.world;

import com.rdp.militarycore.player.FactionPlayerCapability;
import com.rdp.militarycore.integration.GameStagesBridge;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.fml.common.FMLCommonHandler;

public final class GameStagesGrantSink implements EscalationEventHandler.StageGrantSink {
    @Override
    public void grantToFaction(String factionId, String stage) {
        MinecraftServer server = requireServer();
        for (EntityPlayerMP player : server.getPlayerList().getPlayers()) {
            if (factionId.equals(FactionPlayerCapability.get(player).getFactionId())) {
                grantToPlayer(player, stage);
            }
        }
    }

    @Override
    public void grantToPlayer(EntityPlayer player, String stage) {
        if (player.world.isRemote) {
            throw new IllegalStateException("GameStages may only be granted by the server.");
        }
        if (!GameStagesBridge.grant(player, stage)) {
            throw new IllegalStateException("GameStages rejected grant of stage " + stage
                    + " to " + player.getName() + ".");
        }
    }

    private static MinecraftServer requireServer() {
        MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();
        if (server == null) {
            throw new IllegalStateException("GameStages grants require an active Minecraft server.");
        }
        return server;
    }
}
