package com.rdp.militarycore.campaign;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.lang.reflect.Method;
import java.util.UUID;

/** Provisioning and authoritative block interactions for One Floor Too Many. */
public final class OldFactory extends CommandBase {
    private static final Logger LOG = LogManager.getLogger("rdp_military_old_factory");
    private AuthoredSites rewriter;
    private boolean rewriterFailed;
    private Method reportRevision;
    private boolean incidentResolved;

    @Override
    public String getName() { return "rdpoldfactory"; }

    @Override
    public String getUsage(ICommandSender sender) { return "/rdpoldfactory place <x> <y> <z> | revise | status"; }

    @Override
    public int getRequiredPermissionLevel() { return 4; }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (!(sender.getEntityWorld() instanceof WorldServer)) throw new CommandException("Server world required");
        WorldServer world = (WorldServer) sender.getEntityWorld();
        OldFactoryData data = OldFactoryData.get(world);
        if (!data.readable()) throw new CommandException("Factory save requires recovery");
        int dimension = world.provider.getDimension();
        try {
            if (args.length == 4 && "place".equals(args[0])) {
                BlockPos origin = parseBlockPos(sender, args, 1, false);
                submit(world, data, origin, 1);
            } else if (args.length == 1 && "revise".equals(args[0])) {
                if (!data.complete(1) || data.dimension() != dimension) {
                    throw new CommandException("A completed factory in this dimension is required");
                }
                if (!data.complete(3)) submit(world, data, data.origin(), data.complete(2) ? 3 : 2);
            } else if (args.length != 1 || !"status".equals(args[0])) {
                throw new WrongUsageException(getUsage(sender));
            }
            if (!data.provisioned()) {
                sender.sendMessage(new TextComponentString("Old Factory is unplaced."));
                return;
            }
            sender.sendMessage(new TextComponentString("Old Factory " + data.facility()
                    + " dimension " + data.dimension() + " at " + data.origin() + ", committed revision "
                    + (data.complete(3) ? 3 : data.complete(2) ? 2 : data.complete(1) ? 1 : 0)));
        } catch (ReflectiveOperationException | LinkageError | IllegalArgumentException | IllegalStateException ex) {
            throw new CommandException("Old Factory: %s", ex.getMessage());
        }
    }

    private AuthoredSites rewriter() throws ReflectiveOperationException {
        if (rewriter == null) rewriter = new AuthoredSites();
        return rewriter;
    }

    private void submit(WorldServer world, OldFactoryData data, BlockPos origin, int revision)
            throws ReflectiveOperationException {
        int dimension = world.provider.getDimension();
        UUID facility = OldFactoryData.facilityId(world.getSeed(), dimension, origin);
        if (data.provisioned() && !facility.equals(data.facility())) {
            throw new IllegalStateException("This save already has an Old Factory");
        }
        if (data.complete(revision)) return;
        AuthoredSites api = rewriter();
        UUID job = OldFactoryData.job(facility, revision);
        NBTTagCompound status = api.status(world, job);
        if ("UNKNOWN_JOB".equals(status.getString("reason"))) {
            if (revision == 1) OldFactoryLayout.checkTerrain(world, origin);
            status = api.submit(world, origin, OldFactoryLayout.end(origin), facility,
                    OldFactoryData.SITE, revision, OldFactoryLayout.cells(origin, revision));
        }
        if (!data.accept(dimension, origin, facility, revision, status)) {
            throw new IllegalStateException("Rewriter job unavailable: " + status.getString("status")
                    + " " + status.getString("reason"));
        }
    }

    @SubscribeEvent
    public void tick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || rewriterFailed || !(event.world instanceof WorldServer)
                || event.world.getTotalWorldTime() % 20 != 0) return;
        WorldServer world = (WorldServer) event.world;
        if (world.getMinecraftServer().getWorld(0) == null) return;
        OldFactoryData data = OldFactoryData.get(world);
        if (!data.provisioned() || data.dimension() != world.provider.getDimension()
                || !world.isBlockLoaded(data.origin())) return;
        for (int revision = 1; revision <= 3; revision++) {
            if (!data.submitted(revision) || data.complete(revision)) continue;
            try {
                NBTTagCompound status = rewriter().status(world, OldFactoryData.job(data.facility(), revision));
                data.accept(data.dimension(), data.origin(), data.facility(), revision, status);
            } catch (ReflectiveOperationException | LinkageError ex) {
                rewriterFailed = true;
                LOG.warn("Could not read the Old Factory Rewriter journal", ex);
            }
            break;
        }
        if (data.complete(2) && !incidentResolved) reportIncident(world, data);
    }

    private void reportIncident(WorldServer world, OldFactoryData data) {
        try {
            if (reportRevision == null) {
                reportRevision = Class.forName("net.vas.rdpcore.api.PhenomenonAPI")
                        .getMethod("recordFactoryRevision", World.class, BlockPos.class, String.class);
            }
            String outcome = ((Enum<?>) reportRevision.invoke(null, world, data.origin(), data.receipt(2))).name();
            if ("ACCEPTED".equals(outcome) || "DUPLICATE".equals(outcome) || "ID_CONFLICT".equals(outcome)) {
                incidentResolved = true;
                LOG.info("Old Factory incident {} {}", OldFactoryData.job(data.facility(), 2), outcome);
            }
        } catch (ClassNotFoundException | NoSuchMethodException unavailable) {
            incidentResolved = true;
            LOG.info("Core factory incident integration is unavailable");
        } catch (ReflectiveOperationException | LinkageError failure) {
            incidentResolved = true;
            LOG.warn("Could not submit the Old Factory incident to Core", failure);
        }
    }

    @SubscribeEvent
    public void survey(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != EnumHand.MAIN_HAND || !(event.getEntityPlayer() instanceof EntityPlayerMP)
                || event.getEntityPlayer() instanceof FakePlayer || !(event.getWorld() instanceof WorldServer)) return;
        WorldServer world = (WorldServer) event.getWorld();
        BlockPos pos = event.getPos();
        if (world.getBlockState(pos).getBlock() != Blocks.OBSIDIAN) return;
        EntityPlayerMP player = (EntityPlayerMP) event.getEntityPlayer();
        OldFactoryData data = OldFactoryData.get(world);
        if (!data.complete(2) || data.dimension() != world.provider.getDimension()
                || !OldFactoryLayout.survey(data.origin()).equals(pos) || player.getDistanceSqToCenter(pos) > 36) return;
        if (data.completedQuest(player.getUniqueID())) {
            tell(player, "One Floor Too Many | Proof already filed.");
        } else {
            try {
                NBTTagCompound status = rewriter().status(world, OldFactoryData.job(data.facility(), 2));
                if (data.accept(data.dimension(), data.origin(), data.facility(), 2, status)
                        && data.survey(player.getUniqueID(), world.provider.getDimension(), pos,
                        status.getString("receipt"))) {
                    ArchitecturalProbe.unlock(player, data);
                    tell(player, "One Floor Too Many | Survey filed. A section of the line is now obsidian.");
                }
            } catch (ReflectiveOperationException | LinkageError ex) {
                tell(player, "Survey journal unavailable. Consult the Foundation duty archive.");
            }
        }
        event.setCancellationResult(EnumActionResult.SUCCESS);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public void repairSensor(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != EnumHand.MAIN_HAND || !(event.getEntityPlayer() instanceof EntityPlayerMP)
                || event.getEntityPlayer() instanceof FakePlayer || !(event.getWorld() instanceof WorldServer)
                || !event.getEntityPlayer().isSneaking() || event.getItemStack().getItem() != Items.REDSTONE) return;
        WorldServer world = (WorldServer) event.getWorld();
        EntityPlayerMP player = (EntityPlayerMP) event.getEntityPlayer();
        BlockPos pos = event.getPos();
        if (player.isSpectator() || player.getDistanceSqToCenter(pos) > 36 || !world.isBlockLoaded(pos)
                || world.getBlockState(pos).getBlock() != Blocks.CRAFTING_TABLE) return;
        OldFactoryData data = OldFactoryData.get(world);
        if (!data.complete(1) || data.dimension() != world.provider.getDimension()
                || !OldFactoryLayout.sensor(data.origin()).equals(pos)) return;
        event.setCancellationResult(EnumActionResult.SUCCESS);
        event.setCanceled(true);
        if (!data.complete(2) || !data.completedQuest(player.getUniqueID())) {
            tell(player, "Factory sensor | File a survey or the Foundation manifest before reconnecting the line.");
            return;
        }
        if (data.complete(3)) {
            tell(player, "Factory sensor | Continuity restored. The obsidian scar remains.");
            return;
        }
        try {
            submit(world, data, data.origin(), 3);
            tell(player, "Factory sensor | Test bridge connected. Rewriter is checking the repair.");
        } catch (ReflectiveOperationException | LinkageError | IllegalStateException failure) {
            tell(player, "Factory sensor | The repair could not be scheduled. " + failure.getMessage());
        }
    }

    // Called only by the verified, server-side Foundation archive block interaction.
    static void readManifest(WorldServer world, EntityPlayerMP player, FieldStationData station) {
        if (player instanceof FakePlayer) return;
        OldFactoryData data = OldFactoryData.get(world);
        if (data.archive(player.getUniqueID(), station)) {
            ArchitecturalProbe.unlock(player, data);
            tell(player, "One Floor Too Many | Manifest filed. The architect's drawing shows two machines "
                    + "where the revised plan records one. The independent copy remains in the Foundation archive.");
        } else if (data.completedQuest(player.getUniqueID())) {
            tell(player, "One Floor Too Many | Proof already filed.");
        }
    }

    private static void tell(EntityPlayerMP player, String message) {
        player.sendMessage(new TextComponentString(message));
    }
}
