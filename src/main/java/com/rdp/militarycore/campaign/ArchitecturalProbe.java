package com.rdp.militarycore.campaign;

import com.rdp.militarycore.world.GameStagesGrantSink;
import net.darkhax.gamestages.GameStageHelper;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** The architectural probe reward opens a personal revision journal. */
public final class ArchitecturalProbe extends CommandBase {
    static final String STAGE = "rdp_architectural_probe";
    private static final Logger LOG = LogManager.getLogger("rdp_military_old_factory");
    private static final GameStagesGrantSink STAGES = new GameStagesGrantSink();

    static boolean unlock(EntityPlayerMP player, OldFactoryData data) {
        if (player instanceof FakePlayer || !data.completedQuest(player.getUniqueID())) return false;
        if (GameStageHelper.hasStage(player, STAGE)) return true;
        try {
            STAGES.grantToPlayer(player, STAGE);
            GameStageHelper.syncPlayer(player);
            return true;
        } catch (IllegalStateException failure) {
            LOG.warn("Architectural probe grant will retry at login or journal access", failure);
            return false;
        }
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.player instanceof EntityPlayerMP && event.player.world instanceof WorldServer) {
            unlock((EntityPlayerMP) event.player, OldFactoryData.get((WorldServer) event.player.world));
        }
    }

    @Override
    public String getName() { return "rdparchitecturalprobe"; }

    @Override
    public String getUsage(ICommandSender sender) { return "/rdparchitecturalprobe"; }

    @Override
    public int getRequiredPermissionLevel() { return 0; }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length != 0) throw new WrongUsageException(getUsage(sender));
        EntityPlayerMP player = getCommandSenderAsPlayer(sender);
        OldFactoryData data = OldFactoryData.get(player.getServerWorld());
        if (!unlock(player, data)) {
            throw new CommandException("The architectural probe requires your own verified factory survey or manifest.");
        }
        sender.sendMessage(new TextComponentString("Architectural Probe | Old Factory revision journal"));
        if (!data.complete(1)) {
            sender.sendMessage(new TextComponentString("The Foundation manifest is on file. No field revisions are recorded."));
            return;
        }
        BlockPos origin = data.origin();
        sender.sendMessage(new TextComponentString("Dimension " + data.dimension() + ", sector "
                + Math.floorDiv(origin.getX(), 256) + "," + Math.floorDiv(origin.getZ(), 256)
                + ". Revision 1 | Assembly floor surveyed."));
        if (data.complete(2)) {
            sender.sendMessage(new TextComponentString("Revision 2 | One machine disappeared. The adjacent base became obsidian."));
        }
        if (data.complete(3)) {
            sender.sendMessage(new TextComponentString("Revision 3 | Machine restored. The obsidian scar was retained."));
        }
    }
}
