package com.rdp.militarycore.campaign;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.simulation.SimulationRuntime;
import com.rdp.militarycore.simulation.SiteRepair;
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
    public String getUsage(ICommandSender sender) {
        return "/rdpoldfactory place <x> <y> <z> | revise | repair | status";
    }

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
            } else if (args.length == 1 && "repair".equals(args[0])) {
                reserveRepair(world, data, sender);
                return;
            } else if (args.length == 1 && "revise".equals(args[0])) {
                if (!data.complete(1) || data.dimension() != dimension) {
                    throw new CommandException("A completed factory in this dimension is required");
                }
                SimulationRuntime runtime = FactionCore.INSTANCE.getSimulation();
                if (data.complete(2) && !data.complete(3) && runtime != null && runtime.isLoaded()) {
                    SiteRepair repair = runtime.data().getSiteRepair(data.facility());
                    if (runtime.isWritePending() || repair != null && repair.status != SiteRepair.Status.RELEASED) {
                        throw new CommandException("A stock-backed repair is already authorized or requires review");
                    }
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

    private void reserveRepair(WorldServer world, OldFactoryData data, ICommandSender sender)
            throws ReflectiveOperationException, CommandException {
        SimulationRuntime runtime = FactionCore.INSTANCE.getSimulation();
        if (runtime == null || !runtime.isLoaded() || !runtime.isRepairProviderVerified()) {
            throw new CommandException("The pinned Rewriter repair capability is unavailable");
        }
        if (!data.complete(2) || data.dimension() != world.provider.getDimension()) {
            throw new CommandException("A committed factory revision 2 in this dimension is required");
        }
        SiteRepair repair = runtime.data().getSiteRepair(data.facility());
        if (repair != null && repair.status != SiteRepair.Status.RELEASED) {
            tellRepair(sender, "Factory repair " + repair.status);
            return;
        }
        if (data.submitted(3) || !"UNKNOWN_JOB".equals(rewriter().status(world,
                OldFactoryData.job(data.facility(), 3)).getString("reason"))) {
            throw new CommandException("Factory revision 3 already exists or its journal is unavailable");
        }
        UUID facility = data.facility();
        UUID operator = sender == sender.getServer() ? new UUID(0, 0) : getCommandSenderAsPlayer(sender).getUniqueID();
        runtime.submit(() -> runtime.data().reserveFactoryRepair(facility, operator)).whenComplete((status, failure) ->
                tellRepair(sender, failure == null ? "Factory repair " + status
                        : "Factory repair rejected. " + failure.getMessage()));
    }

    private static void tellRepair(ICommandSender sender, String message) {
        sender.sendMessage(new TextComponentString(message));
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
        if (data.complete(2)) reconcileRepair(world, data);
    }

    private void reconcileRepair(WorldServer world, OldFactoryData data) {
        SimulationRuntime runtime = FactionCore.INSTANCE.getSimulation();
        if (runtime == null || !runtime.isLoaded() || runtime.isWritePending() || !runtime.isRepairProviderVerified()
                || runtime.data().getReadError() != null || runtime.data().requiresMigration()) return;
        UUID facility = data.facility();
        SiteRepair repair = runtime.data().getSiteRepair(facility);
        if (repair == null || !repair.isPending()) return;
        BlockPos origin = data.origin();
        BlockPos cell = OldFactoryLayout.repairCell(origin);
        if (!world.isBlockLoaded(cell)) return;

        try {
            AuthoredSites api = rewriter();
            NBTTagCompound status = api.status(world, OldFactoryData.job(facility, 3));
            if ("UNKNOWN_JOB".equals(status.getString("reason"))
                    && (repair.status == SiteRepair.Status.INTERRUPTED || !world.isAirBlock(cell))) {
                settleRepair(runtime, facility, SiteRepair.Status.RELEASED, "", false);
                return;
            }
            // Re-submit the same plan to have the owner check its hash against any existing job.
            status = api.submit(world, origin, OldFactoryLayout.end(origin), facility,
                    OldFactoryData.SITE, 3, OldFactoryLayout.cells(origin, 3));
            String outcome = status.getString("status");
            String reason = status.getString("reason");
            if ("COMPLETE".equals(outcome)) {
                if (data.accept(data.dimension(), origin, facility, 3, status)) {
                    boolean repaired = world.getBlockState(cell).equals(Blocks.IRON_BLOCK.getDefaultState());
                    settleRepair(runtime, facility, SiteRepair.Status.COMMITTED, status.getString("receipt"), repaired);
                } else {
                    settleRepair(runtime, facility, SiteRepair.Status.REVIEW, "", false);
                }
            } else if ("CONFLICT".equals(outcome) || "CANCELLED".equals(outcome) || "ID_CONFLICT".equals(reason)
                    || "OUTSIDE_WORLD".equals(reason) || "INVALID_REVISION".equals(reason)) {
                // The generic owner API has no undo proof. Keep the reservation for review.
                settleRepair(runtime, facility, SiteRepair.Status.REVIEW, "", false);
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            rewriterFailed = true;
            LOG.warn("Could not reconcile stock-backed factory repair {}", facility, failure);
        }
    }

    private void settleRepair(SimulationRuntime runtime, UUID facility, SiteRepair.Status outcome, String receipt,
                              boolean repaired) {
        runtime.submit(() -> runtime.data().settleFactoryRepair(facility, outcome, receipt, repaired))
                .thenAccept(applied -> {
                    if (applied) LOG.info("Factory repair {} {} receipt {} block verified {}",
                            facility, outcome, receipt, repaired);
                });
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
