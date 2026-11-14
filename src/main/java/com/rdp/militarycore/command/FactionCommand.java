package com.rdp.militarycore.command;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.config.ConfigSnapshot;
import com.rdp.militarycore.claims.ClaimRegistry;
import com.rdp.militarycore.event.JsonEventScheduler;
import com.rdp.militarycore.player.FactionPlayerCapability;
import com.rdp.militarycore.player.IFactionData;
import com.rdp.militarycore.world.EscalationTracker;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.MissionContract;
import com.rdp.militarycore.simulation.SimulationRuntime;
import com.rdp.militarycore.simulation.SiteBounds;
import net.darkhax.gamestages.GameStageHelper;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.WorldServer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.nio.charset.StandardCharsets;

public final class FactionCommand extends CommandBase {
    private static final Logger LOGGER = LogManager.getLogger("rdp_military_commands");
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
        return "/faction <status|events|mission|config|site|lifecycle|diagnostics|adapter status>";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 0;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args)
            throws CommandException {
        if (args.length == 2 && "config".equalsIgnoreCase(args[0])) {
            config(sender, args[1]);
            return;
        }
        if (args.length == 3 && "config".equals(args[0]) && "migrate-save".equals(args[1])) {
            requirePermission(sender, 4);
            SimulationData data = simulation().data();
            if (data.getReadError() != null) {
                throw new CommandException(data.getReadError());
            }
            if ("dry-run".equals(args[2])) {
                send(sender, data.requiresMigration()
                        ? "V2 snapshot is readable. Apply will write a separate V3 snapshot and retain V2."
                        : "No V2 save migration is pending.");
                return;
            }
            if ("apply".equals(args[2])) {
                try {
                    boolean applied = data.applyMigration();
                    LOGGER.info("Military save migration requested by {}, applied={}", sender.getName(), applied);
                    send(sender, applied ? "V3 snapshot written. V2 backup retained." : "No migration is pending.");
                } catch (IOException error) {
                    throw new CommandException("Military save migration failed. " + error.getMessage());
                }
                return;
            }
            throw new WrongUsageException("/faction config migrate-save <dry-run|apply>");
        }
        if (args.length >= 2 && "lifecycle".equals(args[0])) {
            lifecycle(sender, args);
            return;
        }
        if (args.length == 3 && "config".equalsIgnoreCase(args[0]) && "stage-legacy".equals(args[1])) {
            requirePermission(sender, 4);
            try {
                send(sender, "Staged legacy event and SHA-256 receipt at "
                        + core.getEventScheduler().stageLegacyMigration(args[2]));
            } catch (IOException | IllegalArgumentException error) {
                throw new CommandException("Legacy event staging rejected. " + error.getMessage());
            }
            return;
        }
        if (args.length >= 2 && "site".equalsIgnoreCase(args[0])) {
            site(server, sender, args);
            return;
        }
        if (args.length == 2 && "mission".equalsIgnoreCase(args[0])) {
            if ("status".equals(args[1]) || "survey".equals(args[1])) {
                mission(sender, args[1]);
            } else {
                missionBoard(sender, args);
            }
            return;
        }
        if (args.length == 3 && "mission".equalsIgnoreCase(args[0])) {
            missionBoard(sender, args);
            return;
        }
        if (args.length == 2 && "adapter".equalsIgnoreCase(args[0]) && "status".equalsIgnoreCase(args[1])) {
            requirePermission(sender, 2);
            send(sender, "Structure placement " + simulation().placementHealth());
            send(sender, "Core civilization " + simulation().civilizationHealth());
            send(sender, "McHeliCE vehicle access " + core.getMcHeliAdapterHealth());
            return;
        }
        if (args.length != 1) {
            throw new WrongUsageException(getUsage(sender));
        }
        if ("status".equalsIgnoreCase(args[0])) {
            showStatus(server, sender);
        } else if ("events".equalsIgnoreCase(args[0])) {
            showEvents(sender);
        } else if ("diagnostics".equals(args[0])) {
            requirePermission(sender, 2);
            SimulationRuntime runtime = simulation();
            SimulationData data = runtime.data();
            send(sender, data.getReadError() == null
                    ? "Military store readable. Migration pending " + data.requiresMigration()
                    : data.getReadError());
            send(sender, "Structure placement " + runtime.placementHealth());
            send(sender, "Core civilization " + runtime.civilizationHealth());
            send(sender, "Harvest " + data.civilizationPhase("harvest") + ", Flood "
                    + data.civilizationPhase("flood") + ", terminal survivor status UNDETERMINED");
        } else {
            throw new WrongUsageException(getUsage(sender));
        }
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender,
                                          String[] args, BlockPos targetPosition) {
        if (args.length == 1) {
            return sender.canUseCommand(2, getName())
                    ? getListOfStringsMatchingLastWord(args, "status", "events", "mission", "config",
                    "site", "lifecycle", "diagnostics", "adapter")
                    : getListOfStringsMatchingLastWord(args, "status", "events", "mission");
        }
        if (args.length == 2 && "config".equalsIgnoreCase(args[0]) && sender.canUseCommand(2, getName())) {
            return sender.canUseCommand(4, getName())
                    ? getListOfStringsMatchingLastWord(args, "validate", "reload", "stage-legacy", "migrate-save")
                    : getListOfStringsMatchingLastWord(args, "validate");
        }
        if (args.length == 2 && "mission".equalsIgnoreCase(args[0])) {
            return getListOfStringsMatchingLastWord(args, "status", "survey", "list", "accept",
                    "inspect", "report", "abandon");
        }
        return Collections.emptyList();
    }

    private void missionBoard(ICommandSender sender, String[] args) throws CommandException {
        EntityPlayerMP player = getCommandSenderAsPlayer(sender);
        WorldServer world = player.getServerWorld();
        if (player.isSpectator() || !player.isEntityAlive() || !world.isBlockLoaded(player.getPosition())) {
            throw new CommandException("Mission actions require a living, present player");
        }
        SimulationData data = simulation().data();
        if (data.getReadError() != null) {
            throw new CommandException(data.getReadError());
        }
        SimulationData.Site site = data.findSite(world.provider.getDimension(), player.getPosition());
        long now = world.getMinecraftServer().getWorld(0).getTotalWorldTime();
        UUID id = player.getUniqueID();
        ConfigSnapshot config = core.getV2Config().current();
        try {
            if (args.length == 2 && "list".equals(args[1])) {
                MissionContract active = data.currentMission(id);
                if (active != null && now < active.deadline) {
                    send(sender, active.definition + " " + active.phase + " at " + active.site
                            + " (" + (active.deadline - now) + " ticks remaining)");
                    return;
                }
                MissionContract previous = data.lastClosedMission(id);
                if (active != null) {
                    send(sender, "Previous mission " + active.definition + " EXPIRED.");
                } else if (previous != null) {
                    send(sender, "Previous mission " + previous.definition + " " + previous.phase + ".");
                }
                if (site != null && config != null) {
                    List<String> offers = new ArrayList<>();
                    for (String definition : config.missions.keySet()) {
                        if (data.offersMission(id, site, config, definition, now)) {
                            offers.add(definition);
                        }
                    }
                    send(sender, offers.isEmpty() ? "No available missions at this site." : String.join(", ", offers));
                } else {
                    send(sender, "Visit a registered site to find local contracts.");
                }
                return;
            }
            if (args.length == 3 && "accept".equals(args[1])) {
                if (site == null || config == null) {
                    throw new CommandException("Visit a registered site with a valid configuration");
                }
                MissionContract mission = data.acceptMission(id, site.id, config, args[2], now);
                send(sender, "Accepted " + mission.definition + ". Use /faction mission inspect at the site.");
                return;
            }
            if (args.length == 2) {
                MissionContract.Phase action;
                switch (args[1]) {
                    case "inspect":
                        action = MissionContract.Phase.INSPECTED;
                        break;
                    case "report":
                        action = MissionContract.Phase.COMPLETED;
                        break;
                    case "abandon":
                        action = MissionContract.Phase.ABANDONED;
                        break;
                    default:
                        throw new WrongUsageException("/faction mission <list|accept|inspect|report|abandon>");
                }
                MissionContract mission = data.progressMission(id, site == null ? null : site.id, now, action);
                send(sender, mission.definition + " " + mission.phase
                        + (mission.phase == MissionContract.Phase.INSPECTED ? ". Use /faction mission report." : "."));
                return;
            }
        } catch (IOException | IllegalArgumentException error) {
            throw new CommandException("Mission action rejected. " + error.getMessage());
        }
        throw new WrongUsageException("/faction mission accept <definition>");
    }

    private void lifecycle(ICommandSender sender, String[] args) throws CommandException {
        requirePermission(sender, "status".equals(args[1]) ? 2 : 4);
        ConfigSnapshot config = core.getV2Config().current();
        if (config == null) {
            throw new CommandException("Load a valid faction configuration first");
        }
        SimulationData data = simulation().data();
        if (data.getReadError() != null) {
            throw new CommandException(data.getReadError());
        }
        if ("status".equals(args[1]) && args.length == 2) {
            config.factions.keySet().forEach(id -> send(sender, id + " " + data.getFactionStatus("rdp:" + id)));
            return;
        }
        if ("set".equals(args[1]) && args.length == 5) {
            String id = config.normalizeFactionId(args[2]);
            if (!config.factions.containsKey(id)) {
                throw new CommandException("Unknown faction");
            }
            try {
                SimulationData.FactionStatus expected = SimulationData.FactionStatus.valueOf(args[3]);
                SimulationData.FactionStatus next = SimulationData.FactionStatus.valueOf(args[4]);
                boolean changed = data.changeFactionStatus("rdp:" + id, expected, next, simulationTick(sender));
                LOGGER.info("Faction lifecycle request by {}, faction {}, expected {}, requested {}, applied={}",
                        sender.getName(), id, expected, next, changed);
                send(sender, id + " " + data.getFactionStatus("rdp:" + id));
                return;
            } catch (IOException | IllegalArgumentException error) {
                throw new CommandException("Faction lifecycle change rejected. " + error.getMessage());
            }
        }
        throw new WrongUsageException("/faction lifecycle status | set <faction> <expected-status> <new-status>");
    }

    private void config(ICommandSender sender, String action) throws CommandException {
        boolean reload = "reload".equalsIgnoreCase(action);
        if (!reload && !"validate".equalsIgnoreCase(action)) {
            throw new WrongUsageException(getUsage(sender));
        }
        requirePermission(sender, reload ? 4 : 2);
        try {
            ConfigSnapshot snapshot = reload ? core.getV2Config().reload() : core.getV2Config().validate();
            sender.sendMessage(new TextComponentString((reload ? "Loaded" : "Validated")
                    + " v2 configuration " + snapshot.revision + " with " + snapshot.factions.size() + " factions."));
        } catch (IOException error) {
            throw new CommandException("V2 configuration rejected. " + error.getMessage());
        }
    }

    private void mission(ICommandSender sender, String action) throws CommandException {
        if (!(sender.getCommandSenderEntity() instanceof EntityPlayerMP)) {
            throw new CommandException("Missions require a server player");
        }
        if (!"survey".equals(action) && !"status".equals(action)) {
            throw new WrongUsageException("/faction mission <status|survey>");
        }
        EntityPlayerMP player = (EntityPlayerMP) sender.getCommandSenderEntity();
        WorldServer world = player.getServerWorld();
        SimulationData data = simulation().data();
        SimulationData.Site site = data.findSite(world.provider.getDimension(), player.getPosition());
        if (site == null) {
            throw new CommandException("Visit a registered faction site to perform a survey");
        }
        if ("status".equals(action)) {
            SimulationData.Standing standing = data.getStanding(player.getUniqueID(), site.owner);
            send(sender, "Site survey available at " + site.id + ". Standing with " + site.owner
                    + " is reputation " + standing.reputation + " and trust " + standing.trust + ".");
            return;
        }
        if (player.isSpectator() || !player.isEntityAlive() || !world.isBlockLoaded(player.getPosition())) {
            throw new CommandException("Survey requires a living, present player");
        }
        UUID receipt = UUID.nameUUIDFromBytes(("public-survey/" + player.getUniqueID() + "/" + site.id
                + "/" + site.owner).getBytes(StandardCharsets.UTF_8));
        try {
            SimulationData.Completion result = data.completeContract(receipt, player.getUniqueID(), site.id,
                    site.owner, 0, 15, 4, 0);
            send(sender, result == SimulationData.Completion.APPLIED
                    ? "Survey recorded. Reputation +15 and trust +4."
                    : "This site survey has already been credited.");
        } catch (IOException | IllegalArgumentException error) {
            throw new CommandException("Could not record site survey. " + error.getMessage());
        }
    }

    private void site(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        String action = args[1];
        requirePermission(sender, "inspect".equals(action) || "list".equals(action) ? 2 : 4);
        SimulationData data = simulation().data();
        try {
            if ("list".equals(action) && args.length == 2) {
                List<SimulationData.Site> sites = data.getSites();
                send(sender, sites.size() + " registered sites (showing up to 50)");
                for (SimulationData.Site site : sites.subList(0, Math.min(50, sites.size()))) {
                    send(sender, site.id + " " + site.archetype + " " + site.owner + " dimension "
                            + site.bounds.dimension);
                }
                return;
            }
            if ("inspect".equals(action) && args.length == 3) {
                SimulationData.Site site = data.getSite(UUID.fromString(args[2]));
                if (site == null) throw new CommandException("Unknown site");
                send(sender, "Site " + site.id + " owner " + site.owner + " archetype " + site.archetype
                        + " condition " + site.condition + " stock " + site.stock
                        + " can operate " + data.canUseSite(site.id)
                        + " dimension " + site.bounds.dimension + " bounds " + site.bounds.min + " to " + site.bounds.max);
                return;
            }
            if ("record-condition".equals(action) && args.length == 6) {
                UUID site = UUID.fromString(args[2]);
                UUID receipt = UUID.fromString(args[3]);
                SimulationData.SiteCondition condition = SimulationData.SiteCondition.valueOf(args[4]);
                int stockLoss = Integer.parseInt(args[5]);
                if (data.getSite(site) == null) {
                    throw new CommandException("Unknown site");
                }
                boolean applied = data.applySiteIncident(receipt, site, condition, stockLoss, simulationTick(sender));
                LOGGER.info("Operator {} recorded condition {} for site {} with receipt {}, applied={}",
                        sender.getName(), condition, site, receipt, applied);
                send(sender, applied ? "Site condition recorded." : "Receipt already applied.");
                return;
            }
            ConfigSnapshot config = core.getV2Config().current();
            if (config == null) throw new CommandException("Load a valid v2 configuration first");
            if ("register".equals(action) && args.length == 10) {
                ConfigSnapshot.Facility facility = config.facilities.get(args[2]);
                if (facility == null) throw new CommandException("Unknown site archetype");
                int dimension = Integer.parseInt(args[3]);
                WorldServer world = net.minecraftforge.common.DimensionManager.getWorld(dimension);
                if (world == null || world.getMinecraftServer() != server) {
                    throw new CommandException("Site dimension must be loaded");
                }
                SiteBounds bounds = new SiteBounds(dimension, coordinates(args, 4), coordinates(args, 7));
                if (bounds.min.getY() < 0 || bounds.max.getY() >= world.provider.getActualHeight()
                        || !world.getWorldBorder().contains(bounds.min) || !world.getWorldBorder().contains(bounds.max)
                        || ClaimRegistry.get(world).intersects(bounds)) {
                    throw new CommandException("Site intersects a legacy claim or extends outside the world border");
                }
                UUID id = UUID.nameUUIDFromBytes(("admin/" + dimension + "/" + bounds.min + "/" + bounds.max)
                        .getBytes(StandardCharsets.UTF_8));
                SimulationData.Registration result = data.registerSite(new SimulationData.Site(id, bounds,
                        args[2], "rdp:" + facility.owner, 0));
                LOGGER.info("Site registration by {} for {} in dimension {} returned {}", sender.getName(),
                        id, dimension, result);
                send(sender, "Site " + id + " " + result);
                return;
            }
            if ("transfer".equals(action) && args.length == 5) {
                UUID id = UUID.fromString(args[2]);
                String owner = config.normalizeFactionId(args[4]);
                if (data.getSite(id) == null || !config.factions.containsKey(owner)) {
                    throw new CommandException("Unknown site or new owner");
                }
                boolean transferred = data.transferSite(id, args[3], "rdp:" + owner, simulationTick(sender));
                LOGGER.info("Site transfer by {} for {} from {} to {} accepted={}", sender.getName(),
                        id, args[3], owner, transferred);
                send(sender, transferred ? "Transferred site " + id : "Site owner changed before transfer");
                return;
            }
        } catch (IOException | IllegalArgumentException error) {
            throw new CommandException("Site action rejected. " + error.getMessage());
        }
        throw new WrongUsageException("/faction site list | inspect <uuid> | register <archetype> <dimension> "
                + "<minX> <minY> <minZ> <maxX> <maxY> <maxZ> | transfer <uuid> <expected-owner> <new-faction>"
                + " | record-condition <site> <operator-receipt> <condition> <stock-loss>");
    }

    private SimulationRuntime simulation() throws CommandException {
        SimulationRuntime runtime = core.getSimulation();
        if (runtime == null) throw new CommandException("Military simulation is unavailable");
        return runtime;
    }

    private static long simulationTick(ICommandSender sender) {
        return sender.getServer().getWorld(0).getTotalWorldTime();
    }

    private void requirePermission(ICommandSender sender, int level) throws CommandException {
        if (!sender.canUseCommand(level, getName())) {
            throw new CommandException("commands.generic.permission");
        }
    }

    private static BlockPos coordinates(String[] args, int offset) {
        return new BlockPos(Integer.parseInt(args[offset]), Integer.parseInt(args[offset + 1]),
                Integer.parseInt(args[offset + 2]));
    }

    private static void send(ICommandSender sender, String message) {
        sender.sendMessage(new TextComponentString(message));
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
