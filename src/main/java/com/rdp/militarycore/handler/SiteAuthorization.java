package com.rdp.militarycore.handler;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.claims.ClaimRegistry;
import com.rdp.militarycore.claims.SiteAction;
import com.rdp.militarycore.config.V3Profile;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Server enforcement for Forge block actions. Native packets require their own checks. */
public final class SiteAuthorization {
    private static final Logger LOGGER = LogManager.getLogger("rdp_military_access");
    private final FactionCore core;
    private final Map<UUID, Long> nextNotice = new LinkedHashMap<>();

    public SiteAuthorization(FactionCore core) {
        this.core = core;
    }

    public String denial(EntityPlayer player, WorldServer world, BlockPos pos, SiteAction action) {
        SimulationRuntime runtime = core.getSimulation();
        if (runtime == null) return "Military ownership is unavailable";
        SimulationData data = runtime.data();
        if (data.getReadError() != null) return "Military ownership data could not be read";
        int dimension = world.provider.getDimension();
        SimulationData.Site site = data.findSite(dimension, pos);
        String pointOwner = ClaimRegistry.get(world).getBlockOwner(dimension, pos);
        if (site == null && pointOwner == null) return null;
        if (player instanceof FakePlayer) return "Automation requires an explicit service account";
        if (pointOwner != null && (site == null || !pointOwner.equals(site.owner))) {
            return "Protected point claim owned by " + pointOwner;
        }
        SimulationData.Zone zone = data.findZone(site.id, pos);
        if (data.getFactionStatus(site.owner) == SimulationData.FactionStatus.EXTINCT) {
            return "Site authority is inactive";
        }
        if ((action == SiteAction.USE_TILE || action == SiteAction.USE_NETWORK)
                && (!data.serviceAvailable(site.id) || !runtime.checkpointServiceReady(world, site.id))) {
            return "Site service is unavailable";
        }
        return data.hasSiteGrant(site.id, player.getUniqueID(), action, zone == null ? null : zone.id)
                ? null : permitDenial(site, zone, action);
    }

    private static String permitDenial(SimulationData.Site site, SimulationData.Zone zone, SiteAction action) {
        return "Site " + site.owner + (zone == null ? "" : " " + zone.kind)
                + " requires " + action + " permission";
    }

    public void report(EntityPlayer player, WorldServer world, BlockPos pos, SiteAction action, String reason) {
        if (player instanceof FakePlayer) return;
        long now = world.getMinecraftServer().getWorld(0).getTotalWorldTime();
        UUID actor = player.getUniqueID();
        if (now < nextNotice.getOrDefault(actor, 0L)) return;
        if (nextNotice.size() >= 4096) nextNotice.remove(nextNotice.keySet().iterator().next());
        nextNotice.put(actor, now + 150L);
        player.sendStatusMessage(new TextComponentString(reason), true);
        LOGGER.info("Denied {} for {} in dimension {} at {} ({})",
                action, actor, world.provider.getDimension(), pos, reason);
        V3Profile profile = core.getV3Profile();
        SimulationRuntime runtime = core.getSimulation();
        if (profile == null || runtime == null || runtime.isWritePending()) return;
        SimulationData.Site site = runtime.data().findSite(world.provider.getDimension(), pos);
        if (site != null) {
            SimulationData.Zone zone = runtime.data().findZone(site.id, pos);
            boolean permitCanResolve = permitDenial(site, zone, action).equals(reason);
            runtime.submit(() -> runtime.data().recordAccessNotice(site.id, actor, action,
                    zone == null ? null : zone.id, permitCanResolve, profile, now))
                    .thenAccept(notice -> {
                        if (notice != null) LOGGER.info("Settled local notice {} for {} at {}", notice.id, actor, site.id);
                    });
        }
    }

    public void clear() {
        nextNotice.clear();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onBreak(BlockEvent.BreakEvent event) {
        if (denied(event.getPlayer(), event.getPos(), SiteAction.BREAK_BLOCK)) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onPlace(BlockEvent.PlaceEvent event) {
        if (event instanceof BlockEvent.MultiPlaceEvent || event.getPlayer() == null) return;
        if (denied(event.getPlayer(), event.getPos(), SiteAction.PLACE_BLOCK)) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onMultiPlace(BlockEvent.MultiPlaceEvent event) {
        if (event.getPlayer() == null) return;
        for (BlockSnapshot snapshot : event.getReplacedBlockSnapshots()) {
            if (denied(event.getPlayer(), snapshot.getPos(), SiteAction.PLACE_BLOCK)) {
                event.setCanceled(true);
                return;
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getWorld() instanceof WorldServer)) return;
        WorldServer world = (WorldServer) event.getWorld();
        BlockPos position = event.getPos();
        SimulationRuntime runtime = core.getSimulation();
        SiteAction action;
        if (event.getItemStack().isEmpty() && runtime != null && runtime.isCheckpointRelay(world, position)) {
            action = SiteAction.USE_NETWORK;
        } else {
            action = world.isBlockLoaded(position) && world.getTileEntity(position) != null
                    ? SiteAction.USE_TILE : SiteAction.USE_BLOCK;
        }
        if (denied(event.getEntityPlayer(), event.getPos(), action)) event.setCanceled(true);
    }

    private boolean denied(EntityPlayer player, BlockPos pos, SiteAction action) {
        if (!(player.world instanceof WorldServer)) return false;
        WorldServer world = (WorldServer) player.world;
        String reason = denial(player, world, pos, action);
        if (reason == null) return false;
        report(player, world, pos, action, reason);
        return true;
    }
}
