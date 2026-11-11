package com.rdp.militarycore.command;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.event.JsonEventScheduler;
import com.rdp.militarycore.player.FactionPlayerCapability;
import com.rdp.militarycore.player.IFactionData;
import com.rdp.militarycore.world.EscalationTracker;
import net.darkhax.gamestages.GameStageHelper;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.WorldServer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class FactionCommand extends CommandBase {
    private final FactionCore core;

    public FactionCommand(FactionCore core) {
        this.core = core;
    }

    @Override
    public String getName() {
        return "faction";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/faction <status|events>";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 0;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args)
            throws WrongUsageException {
        if (args.length != 1) {
            throw new WrongUsageException(getUsage(sender));
        }
        if ("status".equalsIgnoreCase(args[0])) {
            showStatus(server, sender);
        } else if ("events".equalsIgnoreCase(args[0])) {
            showEvents(sender);
        } else {
            throw new WrongUsageException(getUsage(sender));
        }
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender,
                                          String[] args, BlockPos targetPosition) {
        return args.length == 1
                ? getListOfStringsMatchingLastWord(args, "status", "events")
                : Collections.<String>emptyList();
    }

    private void showStatus(MinecraftServer server, ICommandSender sender) {
        Entity commandEntity = sender.getCommandSenderEntity();
        if (!(commandEntity instanceof EntityPlayer)) {
            sender.sendMessage(new TextComponentString("Faction status is available to players only."));
            return;
        }
        EntityPlayer player = (EntityPlayer) commandEntity;
        if (!(player.world instanceof WorldServer) || player.world.isRemote) {
            throw new IllegalStateException("Faction status requires a server-side player.");
        }
        IFactionData data = FactionPlayerCapability.get(player);
        String factionId = data.getFactionId();
        List<String> playerStages = sortedStages(GameStageHelper.getPlayerData(player).getStages());
        List<String> factionStages = Collections.emptyList();
        int playerReputation = 0;
        int factionReputation = 0;
        int blockClaims = 0;
        int entityClaims = 0;
        if (factionId != null) {
            ResourceLocation faction = new ResourceLocation(factionId);
            EscalationTracker tracker = core.getEscalationTracker(server.getWorld(0));
            playerReputation = data.getReputation(factionId);
            factionReputation = tracker.getReputation(factionId);
            factionStages = tracker.getUnlockedStages(factionId);
            blockClaims = core.countBlockClaims(player.world, faction);
            entityClaims = core.countEntityClaims(player.world, faction);
        }
        for (String line : FactionCommandText.status(factionId,
                player.world.provider.getDimension(), playerReputation,
                factionReputation, blockClaims, entityClaims, playerStages, factionStages)) {
            sender.sendMessage(new TextComponentString(line));
        }
    }

    private void showEvents(ICommandSender sender) {
        JsonEventScheduler scheduler = core.getEventScheduler();
        if (scheduler == null) {
            throw new IllegalStateException("The event scheduler has not been initialized.");
        }
        List<String> definitions = scheduler.getDefinitionIds();
        if (definitions.isEmpty()) {
            sender.sendMessage(new TextComponentString("No JSON event definitions are loaded."));
            return;
        }
        List<String> scheduled = scheduler.getScheduledEventIds();
        List<String> active = scheduler.getActiveEventIds();
        for (String id : definitions) {
            sender.sendMessage(new TextComponentString(FactionCommandText.eventStatus(
                    id, count(scheduled, id), count(active, id))));
        }
    }

    private static int count(List<String> values, String target) {
        int count = 0;
        for (String value : values) {
            if (target.equals(value)) {
                count++;
            }
        }
        return count;
    }

    private static List<String> sortedStages(Iterable<String> stages) {
        List<String> sorted = new ArrayList<String>();
        for (String stage : stages) {
            sorted.add(stage);
        }
        Collections.sort(sorted);
        return sorted;
    }
}
