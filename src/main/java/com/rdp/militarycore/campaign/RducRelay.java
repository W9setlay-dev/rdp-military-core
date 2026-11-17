package com.rdp.militarycore.campaign;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.faction.FactionIds;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.lang.reflect.InvocationTargetException;
import java.util.UUID;

/** Provisions the Core blueprint through Rewriter and exposes its powered console. */
public final class RducRelay extends CommandBase {
    private static final Logger LOG = LogManager.getLogger("rdp_military_rduc_relay");
    private AuthoredSites api;
    private boolean journalUnavailable;

    static BlockPos console(BlockPos origin) { return origin.add(1, 1, 4); }

    @Override
    public String getName() { return "rdprducrelay"; }

    @Override
    public String getUsage(ICommandSender sender) { return "/rdprducrelay place <x> <y> <z> | status"; }

    @Override
    public int getRequiredPermissionLevel() { return 4; }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (!(sender.getEntityWorld() instanceof WorldServer)) throw new CommandException("Server world required");
        WorldServer world = (WorldServer) sender.getEntityWorld();
        RducRelayData data = RducRelayData.get(world);
        if (!data.readable()) throw new CommandException("RDUC relay save requires recovery");
        try {
            if (args.length == 4 && "place".equals(args[0])) {
                place(world, data, parseBlockPos(sender, args, 1, false));
            } else if (args.length != 1 || !"status".equals(args[0])) {
                throw new WrongUsageException(getUsage(sender));
            }
            sender.sendMessage(new TextComponentString(data.provisioned()
                    ? "RDUC relay " + data.facility() + " dimension " + data.dimension()
                      + " console " + CampaignTemplate.anchor(world, RducRelayData.SITE, data.facility(), "console", console(data.origin())) + (data.complete() ? " committed" : " pending")
                    : "RDUC relay is unplaced."));
        } catch (InvocationTargetException ex) {
            throw new CommandException("Relay placement: %s", ex.getCause().getMessage());
        } catch (ReflectiveOperationException | LinkageError | IllegalArgumentException | IllegalStateException ex) {
            throw new CommandException("Relay placement: %s", ex.getMessage());
        }
    }

    private AuthoredSites journal() throws ReflectiveOperationException {
        if (api == null) api = new AuthoredSites();
        return api;
    }

    private void place(WorldServer world, RducRelayData data, BlockPos origin) throws ReflectiveOperationException {
        int dimension = world.provider.getDimension();
        UUID facility = RducRelayData.facilityId(world.getSeed(), dimension, origin);
        if (data.provisioned() && !facility.equals(data.facility())) {
            throw new IllegalStateException("This save already has a district relay");
        }
        if (data.complete()) return;
        OldFactoryData factory = OldFactoryData.get(world);
        if (!factory.provisioned() || factory.dimension() != dimension
                || factory.origin().distanceSq(origin) > 256 * 256) {
            throw new IllegalStateException("Place the relay within 256 blocks of the Old Factory");
        }
        UUID job = OldFactoryData.job(facility, 1);
        NBTTagCompound status = data.provisioned() ? placementStatus(world, facility) :
                CampaignTemplate.place(world, RducRelayData.SITE, origin, facility, job);
        if (!data.accept(dimension, origin, facility, status)) {
            throw new IllegalStateException(status.getString("status") + " " + status.getString("reason"));
        }
    }

    private NBTTagCompound placementStatus(WorldServer world, UUID facility) throws ReflectiveOperationException {
        UUID job = OldFactoryData.job(facility, 1);
        NBTTagCompound receipt = CampaignTemplate.receipt(world, RducRelayData.SITE, facility, job);
        return receipt == null ? journal().status(world, job) : receipt;
    }

    @SubscribeEvent
    public void tick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || journalUnavailable || !(event.world instanceof WorldServer)
                || event.world.getTotalWorldTime() % 20 != 0) return;
        WorldServer world = (WorldServer) event.world;
        if (world.getMinecraftServer().getWorld(0) == null) return;
        RducRelayData data = RducRelayData.get(world);
        if (!data.provisioned() || data.complete() || data.dimension() != world.provider.getDimension()
                || !world.isBlockLoaded(data.origin())) return;
        try {
            NBTTagCompound status = placementStatus(world, data.facility());
            data.accept(data.dimension(), data.origin(), data.facility(), status);
        } catch (ReflectiveOperationException | LinkageError ex) {
            journalUnavailable = true;
            LOG.warn("Could not read the RDUC relay placement journal", ex);
        }
    }

    @SubscribeEvent
    public void readConsole(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != EnumHand.MAIN_HAND || !event.getItemStack().isEmpty()
                || !(event.getEntityPlayer() instanceof EntityPlayerMP) || !(event.getWorld() instanceof WorldServer)) return;
        EntityPlayerMP player = (EntityPlayerMP) event.getEntityPlayer();
        WorldServer world = (WorldServer) event.getWorld();
        BlockPos pos = event.getPos();
        if (player instanceof FakePlayer || player.isSpectator() || player.getDistanceSqToCenter(pos) > 36
                || !world.isBlockLoaded(pos)) return;
        SimulationRuntime runtime = FactionCore.INSTANCE.getSimulation();
        String briefing = runtime == null ? null : runtime.checkpointBriefing(player, pos);
        if (briefing != null) {
            event.setCancellationResult(EnumActionResult.SUCCESS);
            event.setCanceled(true);
            player.sendMessage(new TextComponentString(briefing));
            return;
        }
        if (world.getBlockState(pos).getBlock() != Blocks.IRON_BLOCK) return;
        RducRelayData data = RducRelayData.get(world);
        if (!data.complete() || data.dimension() != world.provider.getDimension() || !CampaignTemplate.anchor(world, RducRelayData.SITE, data.facility(), "console", console(data.origin())).equals(pos)) return;
        SimulationData.Site site = runtime == null || !runtime.isLoaded() ? null : runtime.data().getSite(data.facility());
        if (site != null && !FactionIds.campaignOwnerForMilitary(RducRelayData.OWNER).equals(site.owner)) return;
        event.setCancellationResult(EnumActionResult.SUCCESS);
        event.setCanceled(true);
        if (!world.isBlockPowered(pos)) {
            player.sendMessage(new TextComponentString("RDUC relay | Offline. Supply redstone power to the centre console."));
        } else if (!data.capture(OldFactoryData.get(world), world.getTotalWorldTime())) {
            player.sendMessage(new TextComponentString("RDUC relay | Carrier detected. Awaiting the factory sensor check."));
        } else {
            player.sendMessage(new TextComponentString("Foundation field | Archived survey, shift 17. "
                    + "Both machines were present when the line closed."));
            player.sendMessage(new TextComponentString("RDUC operations | Independent survey, shift 17. "
                    + "The second machine was already missing when the line closed."));
        }
    }
}
