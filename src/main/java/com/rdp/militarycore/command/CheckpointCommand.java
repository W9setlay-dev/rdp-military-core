package com.rdp.militarycore.command;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.simulation.CheckpointRecord;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.common.util.FakePlayer;

/** A public player entry point. The local site still authorizes every briefing. */
public final class CheckpointCommand extends CommandBase {
    private final FactionCore core;

    public CheckpointCommand(FactionCore core) {
        this.core = core;
    }

    @Override public String getName() { return "rdpcheckpoint"; }
    @Override public String getUsage(ICommandSender sender) { return "/rdpcheckpoint"; }
    @Override public int getRequiredPermissionLevel() { return 0; }

    @Override
    public boolean checkPermission(MinecraftServer server, ICommandSender sender) {
        return sender instanceof EntityPlayerMP && !(sender instanceof FakePlayer);
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length != 0) throw new WrongUsageException(getUsage(sender));
        read(core.getSimulation(), getCommandSenderAsPlayer(sender));
    }

    static void read(SimulationRuntime runtime, EntityPlayerMP player) throws CommandException {
        if (runtime == null || !runtime.isLoaded()) throw new CommandException("Military ownership is unavailable.");
        SimulationData.Site local = runtime.data().findSite(player.dimension, player.getPosition());
        CheckpointRecord checkpoint = local == null ? null : runtime.data().getCheckpoint(local.id);
        String briefing = checkpoint == null ? null : runtime.checkpointBriefing(player, checkpoint.relay);
        if (briefing == null) throw new CommandException("Approach the registered checkpoint relay.");
        player.sendMessage(new TextComponentString(briefing));
    }
}
