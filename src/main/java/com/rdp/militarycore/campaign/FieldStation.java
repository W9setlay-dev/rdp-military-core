package com.rdp.militarycore.campaign;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import com.rdp.militarycore.simulation.SiteRepair;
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
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.UUID;

/** Server entry points for the first campaign site. */
public final class FieldStation extends CommandBase {
    private static final Logger LOG = LogManager.getLogger("rdp_military_field_station");
    private final FundedSiteRepair fundedRepair = new FundedSiteRepair("Field station", LOG);
    private FieldStationLayout rewriter;
    private boolean rewriterFailed;
    private boolean npcFailed;
    private final boolean npcLoaded;

    public FieldStation() {
        npcLoaded = Loader.isModLoaded("customnpcs");
    }

    @Override
    public String getName() { return "rdpfieldstation"; }

    @Override
    public String getUsage(ICommandSender sender) { return "/rdpfieldstation place <x> <y> <z> | repair | status"; }

    @Override
    public int getRequiredPermissionLevel() { return 4; }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (!(sender.getEntityWorld() instanceof WorldServer)) throw new CommandException("Server world required");
        WorldServer world = (WorldServer) sender.getEntityWorld();
        FieldStationData site = FieldStationData.get(world);
        if (!site.isReadable()) throw new CommandException("Field station save requires recovery");
        try {
            if (args.length == 4 && "place".equals(args[0])) {
                sender.sendMessage(new TextComponentString(place(world, parseBlockPos(sender, args, 1, false))));
            } else if (args.length == 1 && "repair".equals(args[0])) {
                reserveRepair(world, site, sender);
            } else if (args.length == 1 && "status".equals(args[0])) {
                sender.sendMessage(new TextComponentString(status(world, site)));
            } else {
                throw new WrongUsageException(getUsage(sender));
            }
        } catch (ReflectiveOperationException | IllegalArgumentException | IllegalStateException ex) {
            throw new CommandException("Field station: %s", ex.getMessage());
        }
    }

    private void reserveRepair(WorldServer world, FieldStationData station, ICommandSender sender)
            throws CommandException {
        SimulationRuntime runtime = FactionCore.INSTANCE.getSimulation();
        if (!fundedRepair.available(runtime)) throw new CommandException("Verified Rewriter repair unavailable");
        SimulationData.Site site = station.isComplete() ? runtime.data().getSite(station.facility()) : null;
        if (site == null || site.repairCell == null || site.bounds.dimension != world.provider.getDimension()) {
            throw new CommandException("A committed field station with an authored repair window is required");
        }
        SiteRepair prior = runtime.data().getSiteRepair(site.id);
        if (prior != null && !prior.isPending() && prior.status != SiteRepair.Status.RELEASED) {
            sender.sendMessage(new TextComponentString("Field station repair " + prior.status));
            return;
        }
        UUID operator = sender == sender.getServer() ? new UUID(0, 0) : getCommandSenderAsPlayer(sender).getUniqueID();
        runtime.submit(() -> runtime.data().reserveStationRepair(site.id, operator, FundedSiteRepair.tick(world)))
                .whenComplete((status, failure) -> sender.sendMessage(new TextComponentString(failure == null
                        ? "Field station repair " + status : "Field station repair rejected. " + failure.getMessage())));
    }

    private void reconcileRepair(WorldServer world, FieldStationData station) {
        SimulationRuntime runtime = FactionCore.INSTANCE.getSimulation();
        if (!fundedRepair.available(runtime) || runtime.isWritePending() || !station.isComplete()) return;
        SimulationData.Site site = runtime.data().getSite(station.facility());
        if (site == null || site.repairCell == null || site.bounds.dimension != world.provider.getDimension()) return;
        SiteRepair repair = runtime.data().getSiteRepair(site.id);
        if (repair == null) return;
        BlockPos cell = site.repairCell;
        // This Rewriter footprint is independent of the RC campaign placement.
        FundedSiteRepair.Plan plan = new FundedSiteRepair.Plan(site.id, repair.operation,
                "rdp.site.field_station_window", 1, cell, cell, cell, Blocks.GLASS);
        fundedRepair.reconcile(runtime, world, repair, plan,
                status -> AuthoredSites.matchesSingleCell(status, plan, site.bounds.dimension));
    }

    String place(WorldServer world, BlockPos origin) throws ReflectiveOperationException {
        FieldStationData site = FieldStationData.get(world);
        if (!site.isReadable()) throw new IllegalStateException("Save requires recovery");
        int dimension = world.provider.getDimension();
        UUID facility = FieldStationData.facilityId(world.getSeed(), dimension, origin);
        if (site.isProvisioned()) {
            if (!facility.equals(site.facility())) throw new IllegalStateException("This world already has a field station");
            if (!site.isComplete()) site.confirm(placementStatus(world, site));
            return status(world, site);
        }
        NBTTagCompound outcome = CampaignTemplate.place(world, FieldStationData.SITE, origin, facility,
                FieldStationData.jobId(facility));
        if (!site.isProvisioned()) site.provision(dimension, origin, facility, outcome);
        site.confirm(outcome);
        return status(world, site);
    }

    private FieldStationLayout rewriter() throws ReflectiveOperationException {
        if (rewriter == null) rewriter = new FieldStationLayout();
        return rewriter;
    }

    private NBTTagCompound placementStatus(WorldServer world, FieldStationData site) throws ReflectiveOperationException {
        NBTTagCompound nativeReceipt = CampaignTemplate.receipt(world, FieldStationData.SITE, site.facility(), site.job());
        return nativeReceipt == null ? rewriter().status(world, site.job()) : nativeReceipt;
    }

    String status(WorldServer world, FieldStationData site) throws ReflectiveOperationException {
        if (!site.isProvisioned()) return "Field station is unplaced";
        if (world.provider.getDimension() != site.dimension()) return "Field station dimension " + site.dimension();
        String state = site.isComplete() ? "COMPLETE" : placementStatus(world, site).getString("status");
        return "Field station " + site.facility() + " " + state + " sector "
                + Math.floorDiv(site.origin().getX(), 256) + "," + Math.floorDiv(site.origin().getZ(), 256)
                + " actor " + site.actor() + (site.actorEstablished() ? " established" : " pending")
                + " archive " + CampaignTemplate.anchor(world, FieldStationData.SITE, site.facility(), "archive", FieldStationLayout.archive(site.origin())).toString();
    }

    @SubscribeEvent
    public void tick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.world instanceof WorldServer)
                || event.world.getTotalWorldTime() % 20 != 0) return;
        WorldServer world = (WorldServer) event.world;
        if (world.getMinecraftServer().getWorld(0) == null) return;
        update(world);
    }

    void update(WorldServer world) {
        FieldStationData site = FieldStationData.get(world);
        if (!site.isProvisioned() || world.provider.getDimension() != site.dimension()) return;
        reconcileRepair(world, site);
        if (!world.isBlockLoaded(CampaignTemplate.anchor(world, FieldStationData.SITE, site.facility(), "actor", FieldStationLayout.actor(site.origin())))) return;
        if (!site.isComplete() && !rewriterFailed) {
            try {
                site.confirm(placementStatus(world, site));
            } catch (ReflectiveOperationException | LinkageError ex) {
                rewriterFailed = true;
                LOG.warn("Could not read the field station's Rewriter receipt", ex);
            }
        }
        if (site.isComplete() && npcLoaded && !npcFailed) {
            try {
                FieldStationNpc.reconcile(world, site);
            } catch (RuntimeException | LinkageError ex) {
                npcFailed = true;
                LOG.warn("Could not reconcile the field station actor. The archive is available.", ex);
            }
        }
    }

    @SubscribeEvent
    public void readArchive(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != EnumHand.MAIN_HAND || !(event.getWorld() instanceof WorldServer)
                || event.getWorld().getBlockState(event.getPos()).getBlock() != Blocks.BOOKSHELF) return;
        WorldServer world = (WorldServer) event.getWorld();
        FieldStationData site = FieldStationData.get(world);
        BlockPos pos = event.getPos();
        if (!site.isComplete() || world.provider.getDimension() != site.dimension()
                || !CampaignTemplate.anchor(world, FieldStationData.SITE, site.facility(), "archive", FieldStationLayout.archive(site.origin())).equals(pos)
                || event.getEntityPlayer().getDistanceSqToCenter(pos) > 36) return;
        if (event.getEntityPlayer().isSneaking() && event.getEntityPlayer() instanceof EntityPlayerMP) {
            OldFactory.readManifest(world, (EntityPlayerMP) event.getEntityPlayer(), site);
        } else {
            event.getEntityPlayer().sendMessage(new TextComponentString(
                    "Sneak and read this shelf to consult the independent Old Factory manifest."));
        }
        event.getEntityPlayer().sendMessage(new TextComponentString(
                "Foundation field station | Duty archive | Dr. Mireya Havel"));
        event.getEntityPlayer().sendMessage(new TextComponentString(
                "Cross-calibrate the instruments. The anomaly did not affect the reference sample. "
                        + "Check the duty ledger and compare the result with an independent witness."));
        event.setCancellationResult(EnumActionResult.SUCCESS);
        event.setCanceled(true);
    }
}
