package com.rdp.militarycore.handler;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.faction.FactionIds;
import com.rdp.militarycore.claims.ClaimRegistry;
import com.rdp.militarycore.claims.SiteAction;
import com.rdp.militarycore.config.V3Profile;
import com.rdp.militarycore.player.FactionPlayerCapability;
import com.rdp.militarycore.events.PlayerSiteIncidentEvent;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.annotation.Nonnull;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.nio.charset.StandardCharsets;

/** Server enforcement for Forge block actions. Native packets require their own checks. */
public final class SiteAuthorization {
    private static final Logger LOGGER = LogManager.getLogger("rdp_military_access");
    private static final int MAX_TRACKED_PLAYERS = 4096;
    private static final int MAX_PENDING_ENTRIES = 4096;
    private final FactionCore core;
    private final Map<UUID, Long> nextNotice = new LinkedHashMap<>();
    private final Map<UUID, UUID> occupiedSites = new LinkedHashMap<>();
    private final Map<UUID, EntryObservation> pendingEntries = new LinkedHashMap<>();
    private final Map<UUID, ExtractionObservation> pendingExtractions = new LinkedHashMap<>();
    private boolean entryCapacityWarningLogged;

    public SiteAuthorization(FactionCore core) {
        this.core = core;
    }

    public String denial(EntityPlayer player, WorldServer world, BlockPos pos, SiteAction action) {
        if (!ClaimAccessPolicy.requiresExplicitPermission(action)) return null;
        SimulationRuntime runtime = core.getSimulation();
        int dimension = world.provider.getDimension();
        String pointOwner = ClaimRegistry.get(world).getBlockOwner(dimension, pos);
        if (runtime == null || runtime.data().getReadError() != null) {
            if (isTileAction(action)) return null;
            if (pointOwner == null) return null;
            if (player instanceof FakePlayer) return "Automation requires an explicit service account";
            return "Protected point claim owned by " + pointOwner;
        }

        SimulationData data = runtime.data();
        SimulationData.Site site = data.findSite(dimension, pos);
        if (FactionIds.RDUC.equals(pointOwner) && data.rducConflict(player.getUniqueID()).isActive()) {
            return "RDUC_HOSTILITY";
        }
        if (site != null && data.playerConflict(player.getUniqueID(), site.owner).status.isActive()) {
            return FactionIds.RDUC.equals(site.owner) ? "RDUC_HOSTILITY" : "FACTION_HOSTILITY";
        }
        if (action == SiteAction.USE_NETWORK
                && site != null && (!data.serviceAvailable(site.id)
                || !runtime.checkpointServiceReady(world, site.id))) {
            return "Site service is unavailable";
        }
        if (isTileAction(action)) {
            if (site == null || !data.canUseSite(site.id) || !runtime.hasActiveActorsAtSite(site.id)) return null;
            if (player instanceof FakePlayer) return "Automation requires an explicit service account";
            SimulationData.Zone zone = data.findZone(site.id, pos);
            String faction = FactionPlayerCapability.get(player).getFactionId();
            boolean factionAuthorized = faction != null && !faction.trim().isEmpty()
                    && ClaimAccessPolicy.isAuthorized(faction, site.owner, data.getRelation(faction, site.owner));
            boolean lowReputation = hasLowReputation(player, data, site.owner);
            boolean explicitGrant = data.hasSiteGrant(site.id, player.getUniqueID(), action,
                    zone == null ? null : zone.id);
            if (ClaimAccessPolicy.permitsProtectedTileUse(true, true, factionAuthorized,
                    explicitGrant, lowReputation)) return null;
            return lowReputation ? reputationDenial(player, data, site, action)
                    : permitDenial(site, zone, action);
        }
        if (site == null && pointOwner == null) return null;
        if (player instanceof FakePlayer) return "Automation requires an explicit service account";
        if (pointOwner != null && (site == null || !pointOwner.equals(site.owner))) {
            return "Protected point claim owned by " + pointOwner;
        }
        if (site == null) return null;
        SimulationData.Zone zone = data.findZone(site.id, pos);
        if (data.getFactionStatus(site.owner) == SimulationData.FactionStatus.EXTINCT) {
            return "Site authority is inactive";
        }
        return data.hasSiteGrant(site.id, player.getUniqueID(), action, zone == null ? null : zone.id)
                ? null : permitDenial(site, zone, action);
    }

    private static boolean isTileAction(SiteAction action) {
        return action == SiteAction.USE_TILE || action == SiteAction.OPEN_CONTAINER
                || action == SiteAction.TRANSFER_ITEMS || action == SiteAction.USE_NETWORK;
    }

    private boolean hasLowReputation(EntityPlayer player, SimulationData data, String owner) {
        V3Profile profile = core.getV3Profile();
        return profile != null && profile.sites.escalationFor(
                data.getStanding(player.getUniqueID(), owner).reputation) != V3Profile.PlayerEscalation.NONE;
    }

    private static String permitDenial(SimulationData.Site site, SimulationData.Zone zone, SiteAction action) {
        return "Site " + site.owner + (zone == null ? "" : " " + zone.kind)
                + " requires " + action + " permission";
    }

    private static String reputationDenial(EntityPlayer player, SimulationData data,
                                           SimulationData.Site site, SiteAction action) {
        SimulationData.Standing standing = data.getStanding(player.getUniqueID(), site.owner);
        return "Site " + site.owner + " denied " + action + " due to faction standing " + standing.reputation;
    }

    public void report(EntityPlayer player, WorldServer world, BlockPos pos, SiteAction action, String reason) {
        if (player instanceof FakePlayer) return;
        UUID actor = player.getUniqueID();
        long now = world.getMinecraftServer().getWorld(0).getTotalWorldTime();
        if (beginNotice(player, now)) {
            player.sendStatusMessage(new TextComponentString(reason), true);
            LOGGER.warn("Denied {} for {} in dimension {} at {} ({})",
                    action, actor, world.provider.getDimension(), pos, reason);
        }
        V3Profile profile = core.getV3Profile();
        SimulationRuntime runtime = core.getSimulation();
        if (profile == null || runtime == null) return;
        SimulationData.Site site = runtime.data().findSite(world.provider.getDimension(), pos);
        if (site != null) {
            SimulationData.Zone zone = runtime.data().findZone(site.id, pos);
            boolean permitCanResolve = permitDenial(site, zone, action).equals(reason)
                    || reputationDenial(player, runtime.data(), site, action).equals(reason);
            if (runtime.isWritePending()) {
                if (permitCanResolve && profile.sites.playerAccessIncidents) {
                    LOGGER.warn("Could not persist restricted-access incident for player {} at site {}: "
                            + "simulation snapshot write is pending", actor, site.id);
                }
                return;
            }
            runtime.submit(() -> runtime.data().recordAccessNotice(site.id, actor, action,
                    zone == null ? null : zone.id, permitCanResolve, profile, now))
                    .whenComplete((notice, failure) -> {
                        if (failure != null) {
                            LOGGER.error("Failed to persist denied-access incident for player {} at site {}",
                                    actor, site.id, failure);
                            return;
                        }
                        if (notice == null) return;
                        SimulationData updated = runtime.data();
                        SimulationData.Standing standing = updated.getStanding(actor, site.owner);
                        V3Profile.PlayerEscalation escalation = profile.sites.escalationFor(standing.reputation);
                        LOGGER.info("Settled local access notice {} for {} at {} (reputation {}, escalation {})",
                                notice.id, actor, site.id, standing.reputation, escalation);
                    });
        }
    }

    public void clear() {
        nextNotice.clear();
        occupiedSites.clear();
        pendingEntries.clear();
        pendingExtractions.clear();
        entryCapacityWarningLogged = false;
    }

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP)) return;
        EntityPlayer player = event.player;
        UUID playerId = player.getUniqueID();
        SimulationRuntime runtime = core.getSimulation();
        if (runtime == null || !(player.world instanceof WorldServer)) {
            occupiedSites.remove(playerId);
            return;
        }
        WorldServer world = (WorldServer) player.world;
        SimulationData data = runtime.data();
        BlockPos position = new BlockPos(player.posX, player.posY, player.posZ);
        SimulationData.Site site = data.findSite(world.provider.getDimension(), position);
        if (site == null) {
            occupiedSites.remove(playerId);
        } else {
            UUID previousSite = occupiedSites.get(playerId);
            if (!site.id.equals(previousSite)) {
                if (!occupiedSites.containsKey(playerId) && occupiedSites.size() >= MAX_TRACKED_PLAYERS) {
                    if (!entryCapacityWarningLogged) {
                        LOGGER.warn("Restricted-entry tracker reached its {} player limit", MAX_TRACKED_PLAYERS);
                        entryCapacityWarningLogged = true;
                    }
                } else {
                    occupiedSites.put(playerId, site.id);
                    if (!(player instanceof FakePlayer)
                            && !authorizedToEnter(player, data, site, position)) {
                        queueEntry(player, world, site, position, runtime);
                    }
                }
            }
        }
        drainEntryQueue(runtime);
        drainExtractionQueue(runtime);
    }

    @SubscribeEvent
    public void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        forgetPlayerContact(event.player);
    }

    @SubscribeEvent
    public void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        forgetPlayerContact(event.player);
    }

    private void forgetPlayerContact(EntityPlayer player) {
        if (player.world.isRemote) return;
        UUID id = player.getUniqueID();
        occupiedSites.remove(id);
        SimulationRuntime runtime = core.getSimulation();
        if (runtime != null) runtime.war().clearPlayerPursuit(id);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onHarvestDrops(BlockEvent.HarvestDropsEvent event) {
        if (event.getWorld().isRemote || !(event.getWorld() instanceof WorldServer)
                || event.getDrops().isEmpty()) return;
        EntityPlayer player = event.getHarvester();
        if (player == null || player instanceof FakePlayer) return;
        SimulationRuntime runtime = core.getSimulation();
        V3Profile profile = core.getV3Profile();
        if (runtime == null || runtime.data().getReadError() != null || profile == null
                || !profile.sites.playerAccessIncidents) return;
        WorldServer world = (WorldServer) event.getWorld();
        BlockPos position = event.getPos();
        SimulationData data = runtime.data();
        SimulationData.Site site = data.findSite(world.provider.getDimension(), position);
        if (site == null || authorizedToExtract(player, data, site, position)) return;

        long now = world.getMinecraftServer().getWorld(0).getTotalWorldTime();
        if (beginNotice(player, now)) {
            player.sendStatusMessage(new TextComponentString(
                    "Resource extraction observed in " + site.owner + " territory; faction review may follow."), true);
            LOGGER.warn("Observed player resource extraction by {} at site {} in dimension {} at {}",
                    player.getUniqueID(), site.id, world.provider.getDimension(), position);
        }
        long window = now / profile.noticeCooldown;
        UUID observationId = UUID.nameUUIDFromBytes((site.id + "/" + player.getUniqueID() + "/"
                + world.provider.getDimension() + "/" + window)
                .getBytes(StandardCharsets.UTF_8));
        if (pendingExtractions.containsKey(observationId)) return;
        if (pendingExtractions.size() >= MAX_PENDING_ENTRIES) {
            LOGGER.warn("Could not queue unauthorized extraction for player {} at site {}: queue is full",
                    player.getUniqueID(), site.id);
            return;
        }
        pendingExtractions.put(observationId, new ExtractionObservation(observationId,
                player.getUniqueID(), site.id, world.provider.getDimension(), position, now, profile));
        drainExtractionQueue(runtime);
    }

    private void drainExtractionQueue(SimulationRuntime runtime) {
        if (runtime.isWritePending() || pendingExtractions.isEmpty()) return;
        ExtractionObservation observation = pendingExtractions.values().iterator().next();
        runtime.submit(() -> runtime.data().recordUnauthorizedExtraction(observation.player,
                observation.site, observation.dimension, observation.position, observation.profile,
                observation.observedAt))
                .whenComplete((incident, failure) -> {
                    pendingExtractions.remove(observation.id);
                    if (failure != null) {
                        LOGGER.error("Failed to persist unauthorized extraction by player {} at site {}",
                                observation.player, observation.site, failure);
                    } else if (incident != null) {
                        LOGGER.info("Recorded unauthorized extraction {} for player {} at site {}",
                                incident.id, observation.player, observation.site);
                        runtime.notifyConflictWarning(incident);
                        core.getEventBus().post(new PlayerSiteIncidentEvent(incident,
                                runtime.data().getStanding(incident.player, incident.faction).reputation));
                    }
                });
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
        if (net.minecraftforge.fml.common.Loader.isModLoaded("hbm")
                && com.rdp.militarycore.integration.HbmStructureTurrets.deniesInteraction(
                        (WorldServer) event.getWorld(), event.getPos(), event.getEntityPlayer())) {
            event.setUseBlock(net.minecraftforge.fml.common.eventhandler.Event.Result.DENY);
            event.setUseItem(net.minecraftforge.fml.common.eventhandler.Event.Result.DENY);
            event.setCanceled(true);
            return;
        }
        SiteAction action = getAction(event);
        if (denied(event.getEntityPlayer(), event.getPos(), action)) event.setCanceled(true);
    }

    @Nonnull
    private SiteAction getAction(PlayerInteractEvent.RightClickBlock event) {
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
        return action;
    }

    private boolean denied(EntityPlayer player, BlockPos pos, SiteAction action) {
        if (!(player.world instanceof WorldServer)) return false;
        WorldServer world = (WorldServer) player.world;
        String reason = denial(player, world, pos, action);
        if (reason == null) return false;
        report(player, world, pos, action, reason);
        return true;
    }

    private boolean authorizedToEnter(EntityPlayer player, SimulationData data,
                                      SimulationData.Site site, BlockPos position) {
        if (player.canUseCommand(4, "faction")) return true;
        if (hasLowReputation(player, data, site.owner)) return false;
        String faction = FactionPlayerCapability.get(player).getFactionId();
        if (faction != null && !faction.trim().isEmpty()
                && ClaimAccessPolicy.isAuthorized(faction, site.owner, data.getRelation(faction, site.owner))) {
            return true;
        }
        SimulationData.Zone zone = data.findZone(site.id, position);
        return data.hasSiteGrant(site.id, player.getUniqueID(), SiteAction.ENTER_SITE,
                zone == null ? null : zone.id);
    }

    private boolean authorizedToExtract(EntityPlayer player, SimulationData data,
                                        SimulationData.Site site, BlockPos position) {
        if (player.canUseCommand(4, "faction")) return true;
        boolean lowReputation = hasLowReputation(player, data, site.owner);
        String faction = FactionPlayerCapability.get(player).getFactionId();
        boolean factionAuthorized = faction != null && !faction.trim().isEmpty()
                && ClaimAccessPolicy.isAuthorized(faction, site.owner, data.getRelation(faction, site.owner));
        SimulationData.Zone zone = data.findZone(site.id, position);
        boolean explicitGrant = data.hasSiteGrant(site.id, player.getUniqueID(), SiteAction.EXTRACT_RESOURCE,
                zone == null ? null : zone.id);
        return ClaimAccessPolicy.permitsResourceExtraction(factionAuthorized, explicitGrant, lowReputation);
    }

    private void queueEntry(EntityPlayer player, WorldServer world, SimulationData.Site site,
                            BlockPos position, SimulationRuntime runtime) {
        V3Profile profile = core.getV3Profile();
        if (profile == null || !profile.sites.playerAccessIncidents) return;
        long now = world.getMinecraftServer().getWorld(0).getTotalWorldTime();
        UUID id = UUID.nameUUIDFromBytes((site.id + "/" + player.getUniqueID() + "/"
                + world.provider.getDimension() + "/" + now)
                .getBytes(StandardCharsets.UTF_8));
        if (pendingEntries.containsKey(id)) return;
        if (pendingEntries.size() >= MAX_PENDING_ENTRIES) {
            LOGGER.warn("Could not queue restricted-entry incident for player {} at site {}: queue is full",
                    player.getUniqueID(), site.id);
            return;
        }
        pendingEntries.put(id, new EntryObservation(id, player.getUniqueID(), site.id,
                world.provider.getDimension(), site.owner, position, now, profile));
        if (beginNotice(player, now)) {
            String reason = "Unauthorized entry detected in " + site.owner + " territory; faction response may follow.";
            player.sendStatusMessage(new TextComponentString(reason), true);
            LOGGER.warn("Observed unauthorized entry for player {} at site {} in dimension {} at {}",
                    player.getUniqueID(), site.id, world.provider.getDimension(), position);
        }
        drainEntryQueue(runtime);
    }

    private boolean beginNotice(EntityPlayer player, long now) {
        UUID actor = player.getUniqueID();
        if (now < nextNotice.getOrDefault(actor, 0L)) return false;
        if (nextNotice.size() >= MAX_TRACKED_PLAYERS) nextNotice.remove(nextNotice.keySet().iterator().next());
        nextNotice.put(actor, now + 150L);
        return true;
    }

    private void drainEntryQueue(SimulationRuntime runtime) {
        if (runtime.isWritePending() || pendingEntries.isEmpty()) return;
        EntryObservation observation = pendingEntries.values().iterator().next();
        runtime.submit(() -> runtime.data().recordUnauthorizedEntry(observation.player, observation.site,
                observation.dimension, observation.owner, observation.position, observation.profile,
                observation.observedAt))
                .whenComplete((incident, failure) -> {
                    pendingEntries.remove(observation.id);
                    if (failure != null) {
                        LOGGER.error("Failed to persist restricted-entry incident for player {} at site {}",
                                observation.player, observation.site, failure);
                    } else if (incident != null) {
                        LOGGER.info("Recorded unauthorized entry {} for player {} at site {}",
                                incident.id, incident.player, incident.site);
                        core.getEventBus().post(new PlayerSiteIncidentEvent(incident,
                                runtime.data().getStanding(incident.player, incident.faction).reputation));
                    }
                });
    }

    private static final class EntryObservation {
        final UUID id;
        final UUID player;
        final UUID site;
        final int dimension;
        final String owner;
        final BlockPos position;
        final long observedAt;
        final V3Profile profile;

        EntryObservation(UUID id, UUID player, UUID site, int dimension, String owner,
                         BlockPos position, long observedAt, V3Profile profile) {
            this.id = id;
            this.player = player;
            this.site = site;
            this.dimension = dimension;
            this.owner = owner;
            this.position = position.toImmutable();
            this.observedAt = observedAt;
            this.profile = profile;
        }
    }

    private static final class ExtractionObservation {
        final UUID id;
        final UUID player;
        final UUID site;
        final int dimension;
        final BlockPos position;
        final long observedAt;
        final V3Profile profile;

        ExtractionObservation(UUID id, UUID player, UUID site, int dimension,
                              BlockPos position, long observedAt, V3Profile profile) {
            this.id = id;
            this.player = player;
            this.site = site;
            this.dimension = dimension;
            this.position = position.toImmutable();
            this.observedAt = observedAt;
            this.profile = profile;
        }
    }

}
