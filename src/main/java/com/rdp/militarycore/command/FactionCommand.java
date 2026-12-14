package com.rdp.militarycore.command;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.faction.FactionIds;
import com.rdp.militarycore.campaign.OldFactory;
import com.rdp.militarycore.config.ConfigSnapshot;
import com.rdp.militarycore.ai.config.AiDirectorConfig;
import com.rdp.militarycore.config.V3Profile;
import com.rdp.militarycore.claims.ClaimRegistry;
import com.rdp.militarycore.claims.SiteAction;
import com.rdp.militarycore.event.JsonEventScheduler;
import com.rdp.militarycore.integration.GameStagesBridge;
import com.rdp.militarycore.integration.StructureCombat;
import com.rdp.militarycore.integration.WarTechProvider;
import com.rdp.militarycore.network.FactionNetworkNode;
import com.rdp.militarycore.network.FactionNetworkRegistry;
import com.rdp.militarycore.network.FactionNetworkRole;
import com.rdp.militarycore.player.FactionPlayerCapability;
import com.rdp.militarycore.faction.MissionEligibility.Conflict;
import com.rdp.militarycore.faction.MissionEligibility.Decision;
import com.rdp.militarycore.player.IFactionData;
import com.rdp.militarycore.world.EscalationTracker;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.EventExecution;
import com.rdp.militarycore.simulation.MissionContract;
import com.rdp.militarycore.simulation.OperationRecord;
import com.rdp.militarycore.simulation.SimulationRuntime;
import com.rdp.militarycore.simulation.SiteBounds;
import com.rdp.militarycore.testing.FactionTestMenu;
import com.rdp.militarycore.testing.FactionTests;
import net.darkhax.gamestages.GameStageHelper;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommand;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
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
import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.UUID;
import java.nio.charset.StandardCharsets;

public final class FactionCommand extends CommandBase {
    private static final Logger LOGGER = LogManager.getLogger("rdp_military_commands");
    private static final String MISSION_STAGE_PREFIX = "rdp.military.mission.";
    private final FactionCore core;
    private final Map<String, ICommand> campaignTools;

    public FactionCommand(FactionCore core, Map<String, ICommand> campaignTools) {
        this.campaignTools = campaignTools;
        this.core = core;
    }

    @Override
    public String getName() {
        return "faction";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/faction help [branch]";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 0;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] input)
            throws CommandException {
        String[] args = FactionCommandRoutes.canonicalCommand(input);
        if (args.length == 0 || "help".equalsIgnoreCase(args[0])) {
            showHelp(server, sender, args);
            return;
        }
        if ("operation".equalsIgnoreCase(args[0])) {
            boolean cancel = args.length > 1 && "cancel".equals(args[1]);
            requirePermission(sender, cancel ? 4 : 2);
            if (!(sender.getEntityWorld() instanceof WorldServer)
                    || !(args.length == 2 && "list".equals(args[1])
                    || args.length == 3 && ("status".equals(args[1]) || cancel))) {
                throw new WrongUsageException("/faction operation list | status <uuid> | cancel <uuid>");
            }
            WorldServer world = (WorldServer) sender.getEntityWorld();
            try {
                UUID id = args.length == 3 ? UUID.fromString(args[2]) : null;
                if (cancel) send(sender, core.getEventScheduler().cancelSavedOperation(world, id));
                else {
                    List<String> lines = core.getEventScheduler().savedOperations(world, id);
                    if (lines.isEmpty()) send(sender, "No saved legacy scheduler operations in this dimension");
                    else lines.forEach(line -> send(sender, line));
                }
            } catch (IllegalArgumentException invalid) {
                throw new CommandException(invalid.getMessage());
            }
            return;
        }
        if ("turret".equalsIgnoreCase(args[0])) {
            requirePermission(sender, 4);
            if (args.length != 7 || !"deploy".equalsIgnoreCase(args[1])) {
                throw new WrongUsageException("/faction turret deploy <unit> <x> <y> <z> <operation UUID>");
            }
            Entity unit = getEntity(server, sender, args[2]);
            if (!(unit instanceof net.minecraft.entity.EntityLivingBase) || !(unit.world instanceof WorldServer)) {
                throw new CommandException("Choose a loaded ground unit");
            }
            SimulationRuntime runtime = core.getSimulation();
            SimulationData.Asset asset = runtime == null ? null : runtime.activeAsset(unit);
            if (sender instanceof EntityPlayer && (asset == null || asset.owner == null || unit.world != sender.getEntityWorld()
                    || !asset.owner.equals(FactionPlayerCapability.get((EntityPlayer) sender).getFactionId()))) {
                throw new CommandException("Owning faction membership required");
            }
            try {
                String result = com.rdp.militarycore.integration.GroundTurretDeployment.deploy(
                        (WorldServer) unit.world, (net.minecraft.entity.EntityLivingBase) unit,
                        parseBlockPos(sender, args, 3, false), UUID.fromString(args[6]));
                sender.sendMessage(new TextComponentString(result));
            } catch (IllegalArgumentException | IllegalStateException error) {
                throw new CommandException(error.getMessage());
            }
            return;
        }
        if ("campaign".equalsIgnoreCase(args[0])) {
            ICommand tool = args.length > 1 ? campaignTools.get(args[1]) : null;
            if (tool == null) throw new WrongUsageException("/faction help campaign");
            if (!tool.checkPermission(server, sender)) throw new CommandException("commands.generic.permission");
            tool.execute(server, sender, Arrays.copyOfRange(args, 2, args.length));
            return;
        }
        if ("diagnostic".equalsIgnoreCase(args[0]) || "diagnostics".equalsIgnoreCase(args[0])
                || "doctor".equalsIgnoreCase(args[0])) args[0] = "check";
        if (!FactionCommandRoutes.hasRoot(args[0].toLowerCase(java.util.Locale.ROOT))) {
            throw new WrongUsageException(getUsage(sender));
        }
        if ("menu".equals(args[0]) || "check".equals(args[0]) || "capabilities".equals(args[0]) || "test".equals(args[0])) {
            FactionTests.requirePermission(sender);
            executeTests(sender, args);
            return;
        }
        if ("escalation".equals(args[0])) {
            requirePermission(sender, 4);
            escalation(sender, args);
            return;
        }
        if ("membership".equals(args[0])) {
            membership(server, sender, args);
            return;
        }
        if ("conflict".equals(args[0])) {
            playerConflict(sender, args);
            return;
        }
        if ("policy".equals(args[0])) {
            if (args.length == 3 && "close-suspended".equals(args[1])) {
                requirePermission(sender, 4);
                SimulationRuntime runtime = simulation();
                try {
                    UUID mission = UUID.fromString(args[2]);
                    long now = sender.getEntityWorld().getTotalWorldTime();
                    runtime.submit(() -> runtime.data().closeSuspendedMission(mission, now))
                            .whenComplete((result, failure) -> {
                                if (failure == null) {
                                    LOGGER.info("Suspended mission {} closed by {} as {}", mission, sender.getName(),
                                            result.phase);
                                }
                                send(sender, failure == null ? "Reviewed mission " + result.phase
                                        : "Review rejected. " + failure.getMessage());
                            });
                } catch (IllegalArgumentException failure) {
                    throw new CommandException(failure.getMessage());
                }
                return;
            }
            requirePermission(sender, 2);
            if (args.length != 4 || !"check".equals(args[1])) {
                throw new WrongUsageException("/faction policy check <player-uuid> <mission-uuid>");
            }
            SimulationData data = simulation().data();
            try {
                UUID player = UUID.fromString(args[2]);
                MissionContract mission = data.getMission(UUID.fromString(args[3]));
                if (mission == null) throw new IllegalArgumentException("Unknown mission");
                send(sender, data.missionEligibility(player, mission).name()
                        + " relationship revision " + data.rducConflictRevision(player));
            } catch (IllegalArgumentException failure) {
                throw new CommandException(failure.getMessage());
            }
            return;
        }
        if ("nuclear".equals(args[0])) {
            requirePermission(sender, 4);
            if (!(sender.getEntityWorld() instanceof WorldServer)
                    || !(args.length == 3 && "status".equals(args[1])
                    || args.length == 4 && "launch".equals(args[1]))) {
                throw new WrongUsageException("/faction nuclear status <silo-site-uuid> | launch <silo-site-uuid> <target-site-uuid>");
            }
            UUID origin;
            UUID target;
            try {
                origin = UUID.fromString(args[2]);
                target = args.length == 4 ? UUID.fromString(args[3]) : null;
            } catch (IllegalArgumentException invalid) {
                throw new CommandException("Expected site UUIDs.");
            }
            send(sender, simulation().registeredSites().nuclear((WorldServer) sender.getEntityWorld(), origin, target, sender));
            return;
        }
        if ("strike".equals(args[0])) {
            if (!(sender.getEntityWorld() instanceof WorldServer)) {
                throw new WrongUsageException("/faction strike <source-site-uuid> <strike-id> <target-site-uuid>");
            }
            if (args.length == 3 && "status".equals(args[1])) {
                requirePermission(sender, 2);
                try {
                    send(sender, simulation().registeredSites().strikeStatus((WorldServer) sender.getEntityWorld(),
                            UUID.fromString(args[2])));
                } catch (IllegalArgumentException invalid) {
                    throw new CommandException("Expected a site UUID.");
                }
                return;
            }
            if (args.length != 4) {
                throw new WrongUsageException("/faction strike <source-site-uuid> <strike-id> <target-site-uuid>");
            }
            try {
                Entity source = sender.getCommandSenderEntity();
                send(sender, simulation().registeredSites().strike((WorldServer) sender.getEntityWorld(),
                        UUID.fromString(args[1]), args[2], UUID.fromString(args[3]),
                        source instanceof EntityPlayer ? (EntityPlayer) source : null,
                        !(source instanceof EntityPlayer) && sender.canUseCommand(2, "faction")));
            } catch (IllegalArgumentException invalid) {
                throw new CommandException("Expected source and target site UUIDs.");
            }
            return;
        }
        if ("launch".equals(args[0])) {
            if (args.length < 2 || args.length > 3 || !(sender.getEntityWorld() instanceof WorldServer)) {
                throw new WrongUsageException("/faction launch <faction ID|site UUID> [event]");
            }
            Entity source = sender.getCommandSenderEntity();
            send(sender, simulation().registeredSites().launch((WorldServer) sender.getEntityWorld(), args[1],
                    args.length == 3 ? args[2] : null, source instanceof EntityPlayer ? (EntityPlayer) source : null,
                    !(source instanceof EntityPlayer) && sender.canUseCommand(2, "faction")));
            return;
        }
        if ("checkpoint".equals(args[0]) && args.length == 1) {
            CheckpointCommand.read(simulation(), getCommandSenderAsPlayer(sender));
            return;
        }
        if ("ai".equals(args[0])) {
            requirePermission(sender, 2);
            if (args.length >= 2 && "config".equals(args[1])) {
                if (args.length != 3) throw new WrongUsageException("/faction ai config <validate|reload>");
                config(sender, args[2]);
                return;
            }
            FactionAiCommand.execute(simulation(), sender, args);
            return;
        }
        if (args.length == 2 && "config".equalsIgnoreCase(args[0])) {
            config(sender, args[1]);
            return;
        }
        if (args.length == 3 && "config".equals(args[0]) && "migrate-resources".equals(args[1])) {
            requirePermission(sender, 4);
            SimulationRuntime runtime = simulation();
            if (runtime.data().getReadError() != null) throw new CommandException(runtime.data().getReadError());
            try {
                if ("dry-run".equals(args[2])) {
                    send(sender, runtime.resourceMigrationStatus());
                    return;
                }
                if ("apply".equals(args[2])) {
                    runtime.migrateResourceLedger().whenComplete((applied, failure) -> send(sender, failure != null
                            ? "Resource migration failed. " + failure.getMessage()
                            : applied ? "Resource ledger moved to the Military snapshot."
                            : "No resource ledger migration is pending."));
                    return;
                }
            } catch (IllegalArgumentException | IllegalStateException failure) {
                throw new CommandException(failure.getMessage());
            }
            throw new WrongUsageException("/faction config migrate-resources <dry-run|apply>");
        }
        if (args.length == 3 && "config".equals(args[0]) && "migrate-save".equals(args[1])) {
            requirePermission(sender, 4);
            SimulationData data = simulation().data();
            if (data.getReadError() != null) {
                throw new CommandException(data.getReadError());
            }
            if ("dry-run".equals(args[2])) {
                send(sender, data.requiresMigration()
                        ? "Prior Military snapshot is readable. Apply will write a separate V4 snapshot and retain the original."
                        : "No Military save migration is pending.");
                return;
            }
            if ("apply".equals(args[2])) {
                simulation().applyMigration().whenComplete((applied, failure) -> {
                    if (failure != null) {
                        send(sender, "Military save migration failed. " + failure.getMessage());
                        return;
                    }
                    LOGGER.info("Military save migration requested by {}, applied={}", sender.getName(), applied);
                    send(sender, applied ? "V4 snapshot written. Original snapshot retained." : "No migration is pending.");
                });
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
        if ("service".equalsIgnoreCase(args[0])) {
            service(sender, args);
            return;
        }
        if (args.length >= 2 && "entity".equals(args[0])) {
            entity(sender, args);
            return;
        }
        if (args.length >= 2 && "access".equals(args[0])) {
            access(sender, args);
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
        if (("operations".equals(args[0]) || "incidents".equals(args[0]) || "entities".equals(args[0]))
                && args.length == 1) {
            requirePermission(sender, 2);
            SimulationData data = simulation().data();
            if ("entities".equals(args[0])) {
                data.getAssets().stream().limit(50).forEach(asset ->
                        send(sender, asset.id + " " + asset.status + " " + asset.registryId));
            } else {
                data.getOperations().stream().filter(operation -> !"incidents".equals(args[0])
                                || "military_access".equals(operation.sourceOwner)).limit(50)
                        .forEach(operation -> send(sender, operation.id + " " + operation.template
                                + " " + operation.phase + " " + operation.reason + " at " + operation.site));
            }
            return;
        }
        if (args.length >= 2 && "native".equals(args[0]) && "vehicle".equals(args[1])) {
            nativeVehicle(sender, args);
            return;
        }
        if (args.length >= 2 && "native".equals(args[0]) && "vehicles".equals(args[1])) {
            nativeVehicles(sender, args);
            return;
        }
        if (args.length == 2 && (("adapter".equalsIgnoreCase(args[0]) && "status".equalsIgnoreCase(args[1]))
                || ("native".equals(args[0]) && "capabilities".equals(args[1])))) {
            requirePermission(sender, 2);
            send(sender, "Structure placement " + simulation().placementHealth());
            send(sender, "Core civilization " + simulation().civilizationHealth());
            send(sender, "McHeliCE vehicle access " + core.getMcHeliAdapterHealth());
            send(sender, "DISABLED pending native lifecycle proof: McHeliCE Wingman, WarTech artillery");
            send(sender, "PARTIAL: Forge interactions only; HBM machines and WarTech terminals require native checks");
            return;
        }
        if ("events".equalsIgnoreCase(args[0]) && args.length > 1) {
            requirePermission(sender, 2);
            if (args.length != 3 || !"status".equalsIgnoreCase(args[1])) {
                throw new WrongUsageException("/faction events status <instance-uuid>");
            }
            UUID instance;
            try {
                instance = UUID.fromString(args[2]);
            } catch (IllegalArgumentException invalid) {
                throw new CommandException("Invalid event instance UUID");
            }
            SimulationData data = simulation().data();
            EventExecution execution = data.getEventExecution(instance);
            if (execution == null) throw new CommandException("Unknown event instance");
            send(sender, describeEvent(execution));
            for (EventExecution.StepReceipt receipt : execution.previousSteps) {
                send(sender, receipt.step + " " + receipt.outcome + " (" + receipt.nativeReceipts.size() + " receipts)");
            }
            send(sender, "Faction experience weight " + data.eventExperienceWeight(execution.faction, execution.template,
                    server.getWorld(0).getTotalWorldTime()) + "/1000");
            return;
        }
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

    private void executeTests(ICommandSender sender, String[] args) throws CommandException {
        FactionTests tests = core.getFactionTests();
        if (tests == null) throw new CommandException("Faction testing is unavailable while the server is starting or stopping.");
        if ("check".equals(args[0])) {
            if (args.length != 1) throw new WrongUsageException("/faction check");
            tests.check(sender).forEach(row -> send(sender, row));
            return;
        }
        if ("menu".equals(args[0]) || "test".equals(args[0]) && args.length == 1) {
            if (args.length != 1) throw new WrongUsageException("/faction menu");
            if (!net.minecraftforge.fml.common.Loader.isModLoaded("modularui")) {
                throw new CommandException("The faction menu requires ModularUI. Use /faction help test for command access.");
            }
            FactionTestMenu.open(getCommandSenderAsPlayer(sender));
            return;
        }
        if ("capabilities".equals(args[0])) {
            if (args.length > 2) throw new WrongUsageException("/faction capabilities [faction]");
            tests.capabilities(sender, args.length == 2 ? args[1] : "").forEach(row -> send(sender, row));
            return;
        }
        if (args.length > 1) {
            switch (args[1]) {
                case "quick":
                    if (args.length != 3) break;
                    send(sender, tests.quick(getCommandSenderAsPlayer(sender), args[2]));
                    return;
                case "rescan":
                    if (args.length != 2) break;
                    send(sender, tests.rescan(getCommandSenderAsPlayer(sender)));
                    return;
                case "overview":
                    if (args.length != 2) break;
                    tests.overview(sender).forEach(row -> send(sender, row));
                    return;
                case "performance":
                    if (args.length != 2) break;
                    tests.performance(sender).forEach(row -> send(sender, row));
                    return;
                case "inspect":
                    if (args.length != 2) break;
                    tests.inspectHere(getCommandSenderAsPlayer(sender)).forEach(row -> send(sender, row));
                    return;
                case "bind":
                    if (args.length != 3 || !"confirm".equals(args[2])) break;
                    send(sender, tests.bindCampaign(getCommandSenderAsPlayer(sender)));
                    return;
                case "designate":
                    if (args.length != 3 || !"confirm".equals(args[2])) break;
                    send(sender, tests.designateHere(getCommandSenderAsPlayer(sender)));
                    return;
                case "export":
                    if (args.length != 3) break;
                    send(sender, tests.export(sender, args[2]));
                    return;
                case "list":
                    if (args.length != 2) break;
                    tests.list(sender).forEach(row -> send(sender, row));
                    return;
                case "preview":
                    if (args.length != 4) break;
                    tests.preview(sender, args[2], args[3]).forEach(row -> send(sender, row));
                    return;
                case "run":
                    if (args.length != 5 || !"confirm".equals(args[4])) {
                        throw new WrongUsageException("/faction test run <scenario> <preset> confirm");
                    }
                    send(sender, tests.run(sender, args[2], args[3]));
                    return;
                case "status":
                    if (args.length != 3) break;
                    tests.results(sender, args[2], false).forEach(row -> send(sender, row));
                    return;
                case "stop":
                    if (args.length != 3) break;
                    send(sender, tests.stop(sender, args[2]));
                    return;
                case "results":
                    if (args.length > 3) break;
                    tests.results(sender, args.length == 3 ? args[2] : null, false).forEach(row -> send(sender, row));
                    return;
                default:
                    break;
            }
        }
        throw new WrongUsageException("/faction help test");
    }

    private void nativeVehicle(ICommandSender sender, String[] args) throws CommandException {
        requirePermission(sender, 2);
        if (args.length < 4 || args.length > 5) {
            throw new WrongUsageException("/faction native vehicle <dimension> <entity-uuid> [page]");
        }
        if (!net.minecraftforge.fml.common.Loader.isModLoaded("mcheli")) {
            send(sender, "McHeliCE unavailable; no native vehicle state");
            return;
        }
        try {
            int dimension = Integer.parseInt(args[2]);
            UUID id = UUID.fromString(args[3]);
            int page = args.length == 5 ? Integer.parseInt(args[4]) : 1;
            WorldServer world = net.minecraftforge.common.DimensionManager.getWorld(dimension);
            if (world == null) {
                send(sender, "Dimension is not loaded; native vehicle state UNKNOWN");
                return;
            }
            com.rdp.militarycore.integration.McHeliVehicleObservation.describe(world.getEntityFromUuid(id), page)
                    .forEach(line -> send(sender, line));
        } catch (IllegalArgumentException invalid) {
            throw new CommandException("Vehicle observation rejected. " + invalid.getMessage());
        }
    }

    private void nativeVehicles(ICommandSender sender, String[] args) throws CommandException {
        requirePermission(sender, 2);
        if (args.length > 4) {
            throw new WrongUsageException("/faction native vehicles [helicopter|plane|ship|tank|vehicle [page|id:<registry-key>]]");
        }
        if (!net.minecraftforge.fml.common.Loader.isModLoaded("mcheli")) {
            send(sender, "McHeliCE unavailable; no native vehicle definitions");
            return;
        }
        try {
            com.rdp.militarycore.integration.McHeliVehicleCatalog.describe(
                    args.length > 2 ? args[2] : "", args.length > 3 ? args[3] : "1")
                    .forEach(line -> send(sender, line));
        } catch (IllegalArgumentException invalid) {
            throw new CommandException(invalid.getMessage());
        }
    }

    private void entity(ICommandSender sender, String[] args) throws CommandException {
        requirePermission(sender, 2);
        SimulationRuntime runtime = simulation();
        try {
            if ("explain".equals(args[1]) && args.length == 3) {
                SimulationData.Asset asset = runtime.data().getAsset(UUID.fromString(args[2]));
                send(sender, asset == null ? "Entity has no Military admission record"
                        : asset.id + " " + asset.status + " site " + asset.siteId + " dimension " + asset.dimension
                        + (asset.operator == null ? " legacy reservation" : " " + asset.registryId
                        + " owner " + asset.owner + " role " + asset.role + " bound by " + asset.operator));
                return;
            }
            if (("preview".equals(args[1]) || "bind".equals(args[1])) && args.length == 5) {
                requirePermission(sender, 4);
                EntityPlayerMP player = getCommandSenderAsPlayer(sender);
                UUID entityId = UUID.fromString(args[2]);
                UUID siteId = UUID.fromString(args[3]);
                SimulationData.Site site = runtime.data().getSite(siteId);
                WorldServer world = player.getServerWorld();
                Entity entity = world.getEntityFromUuid(entityId);
                ResourceLocation type = entity == null ? null : EntityList.getKey(entity);
                if (entity == null || entity.isDead || entity instanceof EntityPlayer || type == null
                        || site == null || !site.bounds.contains(entity.getPosition())
                        || site.bounds.dimension != world.provider.getDimension()
                        || !runtime.data().canUseSite(siteId) || runtime.data().getAsset(entityId) != null) {
                    throw new CommandException("Choose an unbound live entity inside an operating site.");
                }
                String role = args[4];
                if (!role.matches("[a-z][a-z0-9_]{0,31}")) throw new CommandException("Invalid entity role.");
                if ("preview".equals(args[1])) {
                    send(sender, "Bind " + type + " " + entityId + " to " + site.owner + " at " + siteId
                            + " as " + role + " using /faction entity bind " + entityId + " " + siteId + " " + role);
                } else {
                    runtime.bindLoadedAsset(entity, siteId, role, player.getUniqueID()).whenComplete((bound, failure) -> {
                        if (failure != null) {
                            send(sender, "Entity binding failed. " + failure.getMessage());
                            return;
                        }
                        LOGGER.info("Operator {} bound native entity {} to site {} as {}", sender.getName(),
                                entityId, siteId, role);
                        send(sender, "Registered " + entityId + " for " + site.owner);
                    });
                }
                return;
            }
        } catch (IllegalArgumentException failure) {
            throw new CommandException("Entity action rejected. " + failure.getMessage());
        }
        throw new WrongUsageException("/faction entity explain <uuid> | <preview|bind> <entity-uuid> <site-uuid> <role>");
    }

    private void access(ICommandSender sender, String[] args) throws CommandException {
        try {
            if ("explain".equals(args[1]) && args.length == 6) {
                EntityPlayerMP player = getCommandSenderAsPlayer(sender);
                String reason = core.getSiteAuthorization().denial(player, player.getServerWorld(),
                        coordinates(args, 3), SiteAction.valueOf(args[2]));
                send(sender, reason == null ? "Military access allowed" : reason);
                return;
            }
            if (("grant".equals(args[1]) || "revoke".equals(args[1])) && (args.length == 5 || args.length == 6)) {
                requirePermission(sender, 4);
                UUID site = UUID.fromString(args[2]);
                UUID player = UUID.fromString(args[3]);
                SiteAction action = SiteAction.valueOf(args[4]);
                UUID zone = args.length == 6 ? UUID.fromString(args[5]) : null;
                boolean grant = "grant".equals(args[1]);
                SimulationRuntime runtime = simulation();
                runtime.submit(() -> runtime.data().setSiteGrant(site, player, action, zone, grant))
                        .whenComplete((changed, failure) -> {
                            if (failure != null) {
                                send(sender, "Access change failed. " + failure.getMessage());
                                return;
                            }
                            LOGGER.info("Operator {} {} {} for {} at {}, changed={}", sender.getName(),
                                    args[1], action, player, zone == null ? site : zone, changed);
                            send(sender, changed ? "Site permission updated." : "Site permission already set.");
                        });
                return;
            }
        } catch (IllegalArgumentException failure) {
            throw new CommandException("Access action rejected. " + failure.getMessage());
        }
        throw new WrongUsageException("/faction access explain <action> <x> <y> <z>"
                + " | <grant|revoke> <site-uuid> <player-uuid> <action> [zone-uuid]");
    }

    private void showHelp(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length > 2) throw new WrongUsageException(getUsage(sender));
        if (args.length < 2) {
            send(sender, "Faction commands: " + String.join(", ",
                    getTabCompletions(server, sender, new String[]{""}, null)));
            send(sender, "Use /faction help <branch> for syntax.");
            return;
        }
        List<String> usage = FactionCommandRoutes.usage(args[1], route -> visible(server, sender, route));
        if (usage.isEmpty()) throw new WrongUsageException(getUsage(sender));
        usage.forEach(line -> send(sender, line));
        if ("test".equalsIgnoreCase(args[1])) {
            send(sender, "Use list to find a scenario and preset. Preview checks requirements without changing the world.");
            send(sender, "Run requires confirm. Use status to follow the run ID and results to read its outcome.");
        }
    }

    private boolean visible(MinecraftServer server, ICommandSender sender, FactionCommandRoutes.Route route) {
        if ("campaign".equals(route.root())) {
            ICommand tool = campaignTools.get(route.campaignTool());
            return tool != null && tool.checkPermission(server, sender)
                    && (route.permission == 0 || sender.canUseCommand(route.permission, tool.getName()));
        }
        boolean playerOnly = "menu".equals(route.root()) || "checkpoint".equals(route.root()) || "mission".equals(route.root())
                || route.syntax.startsWith("access explain") || "conflict status <faction>".equals(route.syntax)
                || "membership".equals(route.root()) && route.permission == 0;
        return (!playerOnly || sender.getCommandSenderEntity() instanceof EntityPlayerMP)
                && (route.permission == 0 || sender.canUseCommand(route.permission, getName()));
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender,
                                          String[] args, BlockPos targetPosition) {
        if (args.length == 0) return Collections.emptyList();
        List<String> matches = getListOfStringsMatchingLastWord(args, FactionCommandRoutes.complete(args,
                route -> visible(server, sender, route),
                (token, input) -> completionValues(server, sender, targetPosition, token, input)));
        return matches.size() <= 100 ? matches : matches.subList(0, 100);
    }

    private List<String> completionValues(MinecraftServer server, ICommandSender sender, BlockPos target,
                                          String token, String[] args) {
        SimulationRuntime runtime = core.getSimulation();
        SimulationData data = runtime != null && runtime.isLoaded() && runtime.data().getReadError() == null
                ? runtime.data() : null;
        ConfigSnapshot config = core.getV2Config() == null ? null : core.getV2Config().current();
        switch (token) {
            case "<quick-scenario>":
                return core.getFactionTests() == null ? Collections.emptyList() : core.getFactionTests().quickScenarioIds();
            case "<test-scenario>":
                return core.getFactionTests() == null ? Collections.emptyList() : core.getFactionTests().scenarioIds();
            case "<test-preset>":
                return core.getFactionTests() == null ? Collections.emptyList() : core.getFactionTests().presetIds(sender);
            case "<run-uuid>":
                return core.getFactionTests() == null ? Collections.emptyList()
                        : core.getFactionTests().runIds("stop".equalsIgnoreCase(args[1]));
            case "<branch>":
                return getTabCompletions(server, sender, new String[]{args[args.length - 1]}, target);
            case "<site-action>": return enumNames(SiteAction.values());
            case "<zone-kind>": return enumNames(SimulationData.ZoneKind.values());
            case "<site-condition>": return enumNames(SimulationData.SiteCondition.values());
            case "<faction-status>": return enumNames(SimulationData.FactionStatus.values());
            case "<conflict-state>": return enumNames(Conflict.values());
            case "<squad-order>": return enumNames(com.rdp.militarycore.ai.squad.SquadRecord.Order.values());
            case "<service-type>": return SimulationRuntime.serviceTypeNames();
            case "<origin-taxi-or-dash>":
            case "<destination-taxi-or-dash>": return Collections.singletonList("-");
            case "<page>": return Collections.singletonList("1");
            case "<page-or-definition>":
                if (!net.minecraftforge.fml.common.Loader.isModLoaded("mcheli")) break;
                return com.rdp.militarycore.integration.McHeliVehicleCatalog.completions(args[args.length - 2]);
            case "<dimension>":
                return Collections.singletonList(Integer.toString(sender.getEntityWorld().provider.getDimension()));
            case "<online-player>":
                return server.getPlayerList().getPlayers().stream()
                        .map(EntityPlayerMP::getName).collect(Collectors.toList());
            case "<player-uuid>":
                return server.getPlayerList().getPlayers().stream()
                        .map(player -> player.getUniqueID().toString()).collect(Collectors.toList());
            case "<faction>":
            case "<active-faction>":
                return config == null ? Collections.emptyList() : config.factions.keySet().stream().map(id -> "rdp:" + id)
                        .filter(id -> !"<active-faction>".equals(token) || data != null
                                && data.getFactionStatus(id) != SimulationData.FactionStatus.EXTINCT)
                        .collect(Collectors.toList());
            case "<facility>":
                return config == null ? Collections.emptyList() : new ArrayList<>(config.facilities.keySet());
            case "<combat-scenario>":
                return core.getEventScheduler() == null ? Collections.emptyList() : core.getEventScheduler().combatScenarioIds();
            case "<x>":
            case "<y>":
            case "<chunk-x>":
            case "<chunk-z>":
            case "<z>":
                if (target == null) return Collections.emptyList();
                int coordinate = "<x>".equals(token) ? target.getX() : "<y>".equals(token) ? target.getY() : target.getZ();
                if ("<chunk-x>".equals(token)) coordinate = target.getX() >> 4;
                if ("<chunk-z>".equals(token)) coordinate = target.getZ() >> 4;
                return Collections.singletonList(Integer.toString(coordinate));
            default: break;
        }
        if (data == null) return Collections.emptyList();
        switch (token) {
            case "<site>":
            case "<other-site>":
            case "<target-site>":
                return data.getSites().stream().map(site -> site.id.toString())
                        .filter(id -> "<site>".equals(token) || !id.equals(args[args.length - 2]))
                        .collect(Collectors.toList());
            case "<manual-template>":
                return runtime.registeredSites().manualTemplates(sender.getEntityWorld().provider.getDimension());
            case "<event-uuid>":
                return data.getEventExecutions().stream().map(event -> event.id.toString()).collect(Collectors.toList());
            case "<operation-uuid>":
                return data.getOperations().stream().map(operation -> operation.id.toString()).collect(Collectors.toList());
            case "<aviation-uuid>":
                return data.getOperations().stream().filter(operation -> operation.aviation != null)
                        .map(operation -> operation.id.toString()).collect(Collectors.toList());
            case "<vehicle-uuid>":
                return data.getAssets().stream().filter(asset -> data.getVehicleOrder(asset.id) != null)
                        .map(asset -> asset.id.toString()).collect(Collectors.toList());
            case "<zone>":
                try {
                    return data.getZones(UUID.fromString(args[2])).stream()
                            .map(zone -> zone.id.toString()).collect(Collectors.toList());
                } catch (IllegalArgumentException invalid) {
                    return Collections.emptyList();
                }
            case "<local-entity>":
            case "<entity-uuid>":
                int dimension = sender.getEntityWorld().provider.getDimension();
                if ("native".equalsIgnoreCase(args[0])) {
                    try {
                        dimension = Integer.parseInt(args[2]);
                    } catch (NumberFormatException invalid) {
                        return Collections.emptyList();
                    }
                }
                WorldServer world = net.minecraftforge.common.DimensionManager.getWorld(dimension);
                return world == null || world.getMinecraftServer() != server ? Collections.emptyList()
                        : world.loadedEntityList.stream()
                        .filter(entity -> entity.isEntityAlive() && !(entity instanceof EntityPlayer))
                        .map(entity -> entity.getUniqueID().toString()).collect(Collectors.toList());
            case "<service-uuid>":
                return data.getOperations().stream().filter(operation -> "military_service".equals(operation.sourceOwner))
                        .map(operation -> operation.id.toString()).collect(Collectors.toList());
            case "<asset>":
                return data.getAssets().stream().map(asset -> asset.id.toString()).collect(Collectors.toList());
            case "<actor>":
                return data.getAssets().stream().filter(asset -> data.getActor(asset.id) != null)
                        .map(asset -> asset.id.toString()).collect(Collectors.toList());
            case "<squad>":
                return data.getSquads().stream().map(squad -> squad.id.toString()).collect(Collectors.toList());
            case "<mission-definition>":
                if (config == null || !(sender.getCommandSenderEntity() instanceof EntityPlayerMP)) break;
                EntityPlayerMP player = (EntityPlayerMP) sender.getCommandSenderEntity();
                SimulationData.Site local = data.findSite(player.dimension, player.getPosition());
                if (local == null || !player.isEntityAlive() || player.isSpectator()) break;
                long now = server.getWorld(0).getTotalWorldTime();
                return config.missions.keySet().stream().filter(definition -> missionExecutorReady(runtime, definition)
                        && data.offersMission(player.getUniqueID(), local, config, definition, now))
                        .collect(Collectors.toList());
            case "<launch-site>":
            case "<source-site>":
            case "<site-event>":
            case "<strike-id>":
            case "<strike-target>":
                if (!(sender.getEntityWorld() instanceof WorldServer)) break;
                Entity entity = sender.getCommandSenderEntity();
                EntityPlayer operator = entity instanceof EntityPlayer ? (EntityPlayer) entity : null;
                return runtime.registeredSites().completeSiteOperation((WorldServer) sender.getEntityWorld(),
                        operator, operator == null && sender.canUseCommand(2, getName()),
                        args[0], args.length > 2 ? args[1] : "", args.length - 1);
            default: break;
        }
        return Collections.emptyList();
    }

    private static List<String> enumNames(Enum<?>[] values) {
        return Arrays.stream(values).map(Enum::name).collect(Collectors.toList());
    }

    private void missionBoard(ICommandSender sender, String[] args) throws CommandException {
        EntityPlayerMP player = getCommandSenderAsPlayer(sender);
        WorldServer world = player.getServerWorld();
        if (player.isSpectator() || !player.isEntityAlive() || !world.isBlockLoaded(player.getPosition())) {
            throw new CommandException("Mission actions require a living, present player");
        }
        SimulationRuntime runtime = simulation();
        SimulationData data = runtime.data();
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
                    OperationRecord operation = data.getOperation(active.operationId());
                    send(sender, active.definition + " " + active.phase + " at " + active.site
                            + " (" + (active.deadline - now) + " ticks remaining)"
                            + (operation == null ? "" : " operation " + operation.id + " " + operation.phase));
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
                        if (missionExecutorReady(runtime, definition)
                                && data.offersMission(id, site, config, definition, now)) {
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
                if (!missionExecutorReady(runtime, args[2])) {
                    throw new CommandException("The verified executor for this mission is unavailable");
                }
                runtime.submit(() -> data.acceptMission(id, site.id, config, args[2], now))
                        .whenComplete((mission, failure) -> send(sender, failure == null
                                ? "Accepted " + mission.definition + ". Use /faction mission inspect at the site."
                                : "Mission action rejected. " + failure.getMessage()));
                return;
            }
            if (args.length == 2) {
                if ("repair".equals(args[1])) {
                    if (site == null) throw new CommandException("Visit the assigned Old Factory site first");
                    try {
                        OldFactory.requestMissionRepair(player, site.id);
                    } catch (IllegalArgumentException | IllegalStateException failure) {
                        throw new CommandException("Mission repair rejected. " + failure.getMessage());
                    }
                    return;
                }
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
                runtime.submit(() -> data.progressMission(id, site == null ? null : site.id, now, action))
                        .whenComplete((mission, failure) -> {
                            if (failure != null) {
                                send(sender, "Mission action rejected. " + failure.getMessage());
                                return;
                            }
                            if (mission.phase == MissionContract.Phase.COMPLETED) {
                                if (core.getEventScheduler() != null) {
                                    core.getEventScheduler().onMissionCompleted(player.getServerWorld(), mission);
                                }
                                String stage = MISSION_STAGE_PREFIX + mission.definition;
                                if (runtime.isWritePending() || !player.getServerWorld().playerEntities.contains(player)
                                        || data.missionEligibility(id, mission) != Decision.ALLOWED) {
                                    send(sender, mission.definition + " COMPLETED. Mirror update withheld.");
                                    return;
                                }
                                if (!GameStagesBridge.grant(player, stage)) {
                                    LOGGER.error("Military mission {} committed for player {}, but mirror stage {} "
                                                    + "was not granted", mission.id, id, stage);
                                    send(sender, mission.definition + " COMPLETED. The FTB Quests mirror was not "
                                            + "updated; Military completion is saved.");
                                    return;
                                }
                            }
                            String response = mission.definition + " " + mission.phase;
                            if (mission.phase == MissionContract.Phase.INSPECTED) {
                                response += ". Use /faction mission report.";
                            } else if (mission.phase == MissionContract.Phase.COMPLETED) {
                                response += ". FTB Quests mirror updated.";
                            } else {
                                response += ".";
                            }
                            send(sender, response);
                        }).exceptionally(callbackFailure -> {
                            LOGGER.error("Military mission result callback failed for player {}", id, callbackFailure);
                            send(sender, "Military mission state is saved, but its result or FTB mirror could not "
                                    + "be reported. Check the server log.");
                            return null;
                        });
                return;
            }
        } catch (IllegalArgumentException error) {
            throw new CommandException("Mission action rejected. " + error.getMessage());
        }
        throw new WrongUsageException("/faction mission accept <definition>");
    }

    private void playerConflict(ICommandSender sender, String[] args) throws CommandException {
        boolean status = args.length >= 2 && "status".equals(args[1]);
        boolean set = args.length >= 2 && "set".equals(args[1]);
        if (!(sender.getEntityWorld() instanceof WorldServer)
                || !(status && (args.length == 3 || args.length == 4)
                || set && (args.length == 4 || args.length == 6))) {
            throw new WrongUsageException("/faction conflict status <faction|player-uuid> [faction]"
                    + " | set <player-uuid> <faction> <state> <revision>");
        }
        SimulationRuntime runtime = simulation();
        SimulationData data = runtime.data();
        try {
            if (status) {
                UUID subject;
                String faction;
                if (args.length == 3 && args[2].contains(":")) {
                    subject = getCommandSenderAsPlayer(sender).getUniqueID();
                    faction = FactionIds.requireValid(args[2]);
                } else {
                    requirePermission(sender, 4);
                    subject = UUID.fromString(args[2]);
                    faction = args.length == 4 ? FactionIds.requireValid(args[3]) : FactionIds.RDUC;
                }
                SimulationData.ConflictRecord row = data.playerConflict(subject, faction);
                send(sender, faction + " " + row.status + " revision " + row.revision
                        + ", reputation " + data.getStanding(subject, faction).reputation
                        + ", authority " + row.authority
                        + (row.warningEnds == 0 ? "" : ", warning ends at tick " + row.warningEnds));
                return;
            }
            requirePermission(sender, 4);
            UUID player = UUID.fromString(args[2]);
            String faction = args.length == 6 ? FactionIds.requireValid(args[3]) : FactionIds.RDUC;
            long expectedRevision = args.length == 6 ? Long.parseLong(args[5]) : data.playerConflict(player, faction).revision;
            if (sender != sender.getServer() && !(sender.getCommandSenderEntity() instanceof EntityPlayerMP)) {
                throw new IllegalArgumentException("An operator or the dedicated server console is required");
            }
            Conflict next = Conflict.valueOf(args[args.length == 6 ? 4 : 3].toUpperCase(java.util.Locale.ROOT));
            String authority = sender == sender.getServer() ? "server"
                    : sender.getCommandSenderEntity().getUniqueID().toString();
            long now = sender.getServer().getWorld(0).getTotalWorldTime();
            runtime.submit(() -> data.setPlayerConflict(player, faction, next, expectedRevision, authority, now))
                    .whenComplete((revision, failure) -> {
                        if (failure != null) {
                            send(sender, "Political decision rejected. " + failure.getMessage());
                        } else {
                            LOGGER.info("Conflict decision faction={} player={} authority={} state={} revision={}",
                                    faction, player, authority, next, revision);
                            send(sender, faction + " conflict " + next + " revision " + revision);
                            EntityPlayerMP subject = sender.getServer().getPlayerList().getPlayerByUUID(player);
                            if (subject != null && subject != sender) {
                                send(subject, faction + " conflict state changed to " + next);
                            }
                        }
                    });
        } catch (IllegalArgumentException failure) {
            throw new CommandException(failure.getMessage());
        }
    }

    private static boolean missionExecutorReady(SimulationRuntime runtime, String definition) {
        return !"rpuc_facility_repair".equals(definition) || runtime.isRepairProviderVerified();
    }

    private void lifecycle(ICommandSender sender, String[] args) throws CommandException {
        requirePermission(sender, "status".equals(args[1]) ? 2 : 4);
        ConfigSnapshot config = core.getV2Config().current();
        if (config == null) {
            throw new CommandException("Load a valid faction configuration first");
        }
        SimulationRuntime runtime = simulation();
        SimulationData data = runtime.data();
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
                long now = simulationTick(sender);
                runtime.submit(() -> data.changeFactionStatus("rdp:" + id, expected, next, now))
                        .whenComplete((changed, failure) -> {
                            if (failure != null) {
                                send(sender, "Faction lifecycle change rejected. " + failure.getMessage());
                                return;
                            }
                            LOGGER.info("Faction lifecycle request by {}, faction {}, expected {}, requested {}, applied={}",
                                    sender.getName(), id, expected, next, changed);
                            send(sender, id + " " + data.getFactionStatus("rdp:" + id));
                        });
                return;
            } catch (IllegalArgumentException error) {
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
            V3Profile profile = core.readV3Profile();
            ConfigSnapshot snapshot = core.getV2Config().validate();
            AiDirectorConfig ai = core.readAiConfiguration();
            core.applyConfiguration(snapshot, profile, ai, reload);
            SimulationRuntime runtime = core.getSimulation();
            if (runtime != null && reload) send(sender, runtime.registeredSites().status());
            send(sender, "AI revision " + ai.revision);
            sender.sendMessage(new TextComponentString((reload ? "Loaded" : "Validated")
                    + " v2 configuration " + snapshot.revision + " with " + snapshot.factions.size() + " factions."));
            send(sender, profile == null ? "V3 access-response profile is absent."
                    : "V3 profile " + profile.name + " revision " + profile.revision);
        } catch (IOException error) {
            throw new CommandException("Military configuration rejected. " + error.getMessage());
        }
    }

    private void membership(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        String usage = "/faction membership <status|apply <faction>|withdraw|approve <online-player> <faction>>";
        if (args.length < 2) throw new WrongUsageException(usage);
        if ("approve".equals(args[1])) {
            requirePermission(sender, 4);
            if (args.length != 4) throw new WrongUsageException(usage);
            EntityPlayerMP player = getPlayer(server, sender, args[2]);
            String faction = membershipFaction(args[3]);
            if (!FactionPlayerCapability.get(player).approveFactionApplication(faction)) {
                throw new CommandException("That player has no pending application for " + faction + ".");
            }
            LOGGER.info("Faction application for {} accepted for {} by {}", player.getUniqueID(), faction,
                    sender.getName());
            send(player, "Your faction application was accepted. You are now a member of " + faction + ".");
            if (sender != player) send(sender, "Approved the application of " + player.getName() + " to " + faction + ".");
            return;
        }

        EntityPlayerMP player = getCommandSenderAsPlayer(sender);
        IFactionData data = FactionPlayerCapability.get(player);
        if (args.length == 2 && "status".equals(args[1])) {
            send(sender, data.getFactionId() == null ? "Faction membership unassigned."
                    : "Faction membership " + data.getFactionId() + ".");
            String pending = data.getPendingFactionId();
            if (pending != null) send(sender, "Pending application for " + pending + ".");
            return;
        }
        if (args.length == 2 && "withdraw".equals(args[1])) {
            send(sender, data.withdrawFactionApplication() ? "Faction application withdrawn."
                    : "No pending faction application.");
            return;
        }
        if (args.length == 3 && "apply".equals(args[1])) {
            String faction = membershipFaction(args[2]);
            try {
                data.applyToFaction(faction);
            } catch (IllegalStateException failure) {
                throw new CommandException(failure.getMessage());
            }
            send(sender, "Application for " + faction + " is pending operator approval.");
            return;
        }
        throw new WrongUsageException(usage);
    }

    private String membershipFaction(String value) throws CommandException {
        SimulationRuntime runtime = simulation();
        ConfigSnapshot config = core.getV2Config().current();
        if (config == null || !runtime.isLoaded()) {
            throw new CommandException("Military faction state is unavailable.");
        }
        SimulationData data = runtime.data();
        if (data.getReadError() != null || data.requiresMigration()) {
            throw new CommandException("Military faction state requires recovery or migration.");
        }
        String normalized = config.normalizeFactionId(value);
        String key = normalized.startsWith("rdp:") ? normalized.substring(4) : normalized;
        if (!config.factions.containsKey(key)) throw new CommandException("Unknown faction " + value + ".");
        String faction = "rdp:" + key;
        if (data.getFactionStatus(faction) == SimulationData.FactionStatus.EXTINCT) {
            throw new CommandException("Faction " + faction + " is unavailable.");
        }
        return faction;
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
        SimulationRuntime runtime = simulation();
        SimulationData data = runtime.data();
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
        if (player instanceof net.minecraftforge.common.util.FakePlayer || player.isSpectator()
                || !player.isEntityAlive() || !world.isBlockLoaded(player.getPosition())) {
            throw new CommandException("Survey requires a living, present player");
        }
        UUID receipt = UUID.nameUUIDFromBytes(("public-survey/" + player.getUniqueID() + "/" + site.id
                + "/" + site.owner).getBytes(StandardCharsets.UTF_8));
        runtime.submit(() -> data.completeContract(receipt, player.getUniqueID(), site.id, site.owner, 0, 15, 4, 0))
                .whenComplete((result, failure) -> {
                    if (failure != null) {
                        send(sender, "Could not record site survey. " + failure.getMessage());
                    } else {
                        send(sender, result == SimulationData.Completion.APPLIED
                                ? "Survey recorded. Reputation +15 and trust +4."
                                : "This site survey has already been credited.");
                    }
                });
    }

    private void service(ICommandSender sender, String[] args) throws CommandException {
        if (args.length < 3) throw new WrongUsageException("/faction service <request|status|link|cancel>");
        String action = args[1];
        requirePermission(sender, "status".equals(action) ? 2 : 4);
        SimulationRuntime runtime = simulation();
        try {
            UUID id = UUID.fromString(args[2]);
            if ("status".equals(action) && args.length == 3) {
                send(sender, runtime.describeService(id));
                return;
            }
            if ("request".equals(action) && args.length == 6) {
                runtime.requestService(id, UUID.fromString(args[3]), args[4], args[5])
                        .whenComplete((operation, failure) -> serviceResult(sender, runtime,
                                operation == null ? null : operation.id, failure));
                return;
            }
            if ("link".equals(action) && args.length == 4) {
                runtime.linkService(id, UUID.fromString(args[3]))
                        .whenComplete((changed, failure) -> serviceResult(sender, runtime, id, failure));
                return;
            }
            if ("cancel".equals(action) && args.length == 3) {
                runtime.cancelService(id).whenComplete((changed, failure) -> serviceResult(sender, runtime, id, failure));
                return;
            }
        } catch (IllegalArgumentException failure) {
            throw new CommandException("Service request rejected. " + failure.getMessage());
        }
        throw new WrongUsageException("/faction service request <request-uuid> <site-uuid> <type> <objective>"
                + " | status <operation-uuid> | link <operation-uuid> <provider-operation-uuid> | cancel <operation-uuid>");
    }

    private static void serviceResult(ICommandSender sender, SimulationRuntime runtime, UUID id, Throwable failure) {
        send(sender, failure == null ? runtime.describeService(id) : "Service request rejected. " + failure.getMessage());
    }

    private void site(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        String action = args[1];
        requirePermission(sender, "inspect".equals(action) || "describe".equals(action) || "list".equals(action)
                || "city-status".equals(action) || "readiness".equals(action) || "damage-policy".equals(action) ? 2 : 4);
        SimulationRuntime runtime = simulation();
        SimulationData data = runtime.data();
        try {
            if ("damage-policy".equals(action)) {
                if (args.length != 6 || !(sender.getEntityWorld() instanceof WorldServer)) {
                    throw new WrongUsageException("/faction site damage-policy <event-uuid> <x> <y> <z>");
                }
                WorldServer world = (WorldServer) sender.getEntityWorld();
                UUID operation = UUID.fromString(args[2]);
                BlockPos position = coordinates(args, 3);
                StructureCombat.Decision decision = StructureCombat.decision(core, world, position, operation);
                EventExecution event = data.getEventExecution(operation);
                SimulationData.Site site = data.findSite(world.provider.getDimension(), position);
                send(sender, decision.policy + (decision.allowed ? " allows " : " denies ")
                        + (event == null ? "unknown operation" : event.faction + " operation " + event.template)
                        + " at " + position + (site == null ? "" : " owned by " + site.owner) + ". " + decision.reason);
                return;
            }
            if ("readiness".equals(action)) {
                if (args.length != 3) throw new WrongUsageException("/faction site readiness <site-uuid>");
                runtime.siteReadiness(UUID.fromString(args[2])).forEach(row -> send(sender, row));
                return;
            }
            if ("defense".equals(action)) {
                if (args.length != 4 || (!"arm".equals(args[3]) && !"warn".equals(args[3]))) {
                    throw new WrongUsageException("/faction site defense <site-uuid> <arm|warn>");
                }
                UUID id = UUID.fromString(args[2]);
                SimulationData.Site site = data.getSite(id);
                if (site == null) throw new CommandException("Unknown registered site");
                boolean arm = "arm".equals(args[3]);
                if (arm) {
                    WorldServer world = net.minecraftforge.common.DimensionManager.getWorld(site.bounds.dimension);
                    String hold = runtime.registeredSites().defenseHold(site, world);
                    String ballistic = runtime.registeredSites().ballisticDefenseHold(site, world);
                    String interceptor = com.rdp.militarycore.integration.McHeliInterceptorCombat.hold(world, site);
                    if (hold != null && ballistic != null && interceptor != null) {
                        throw new CommandException("Defense mode rejected. WarTech " + hold + ". HBMCE " + ballistic
                                + ". Interceptor " + interceptor);
                    }
                }
                runtime.submit(() -> data.setSiteDefenseArmed(id, site.owner, arm))
                        .whenComplete((changed, failure) -> {
                            if (failure != null) send(sender, "Defense mode rejected. " + failure.getMessage());
                            else if (!changed) send(sender, "Defense mode rejected because site authority or readiness changed.");
                            else send(sender, "Site defense " + (arm ? "ARMED" : "WARNINGS ONLY") + " at " + id);
                        });
                return;
            }
            if ("import-city".equals(action) && args.length == 5) {
                ConfigSnapshot config = core.getV2Config().current();
                ConfigSnapshot.Facility facility = config == null ? null : config.facilities.get(args[2]);
                if (facility == null) throw new CommandException("Unknown configured faction facility archetype");
                WorldServer world = (WorldServer) sender.getEntityWorld();
                SimulationData.Site proposed = com.rdp.militarycore.integration.CityLogistics.discover(world,
                        Integer.parseInt(args[3]), Integer.parseInt(args[4]), args[2], "rdp:" + facility.owner);
                if (ClaimRegistry.get(world).intersects(proposed.bounds)) {
                    throw new CommandException("City facility intersects a legacy claim");
                }
                runtime.submit(() -> data.registerSite(proposed)).whenComplete((result, failure) -> {
                    if (failure != null) send(sender, "City site registration rejected. " + failure.getMessage());
                    else send(sender, "City site " + proposed.id + " " + result);
                });
                return;
            }
            if (("city-status".equals(action) && args.length == 4) || ("city-send".equals(action) && args.length == 6)) {
                SimulationData.Site source = data.getSite(UUID.fromString(args[2]));
                SimulationData.Site destination = data.getSite(UUID.fromString(args[3]));
                if (source == null || destination == null) throw new CommandException("Unknown city site");
                String route = com.rdp.militarycore.integration.CityLogistics.route(
                        (WorldServer) sender.getEntityWorld(), source, destination);
                if ("city-status".equals(action)) {
                    send(sender, "City route " + route + " depot stock " + source.stock + " shelter stock " + destination.stock);
                    return;
                }
                if (!"OPEN".equals(route)) throw new CommandException("City supply route " + route);
                UUID receipt = UUID.fromString(args[4]);
                int units = Integer.parseInt(args[5]);
                UUID operator = sender == server ? new UUID(0, 0) : getCommandSenderAsPlayer(sender).getUniqueID();
                runtime.submit(() -> data.transferCitySupply(receipt, source.id, destination.id, operator, units))
                        .whenComplete((applied, failure) -> {
                            if (failure != null) send(sender, "City supply rejected. " + failure.getMessage());
                            else send(sender, applied ? "City supply delivered." : "City supply receipt already applied.");
                        });
                return;
            }
            if ("list".equals(action) && args.length == 2) {
                List<SimulationData.Site> sites = data.getSites();
                send(sender, sites.size() + " registered sites (showing up to 50)");
                for (SimulationData.Site site : sites.subList(0, Math.min(50, sites.size()))) {
                    send(sender, site.id + " " + site.archetype + " " + site.owner + " dimension "
                            + site.bounds.dimension);
                }
                return;
            }
            if ("build".equals(action)) {
                if (args.length != 7) {
                    throw new WrongUsageException(
                            "/faction site build <manual-template-id> <minX> <minY> <minZ> confirm");
                }
                if (!"confirm".equals(args[6])) {
                    throw new WrongUsageException("/faction site build <manual-template-id> <minX> <minY> <minZ> confirm");
                }
                if (!(sender.getEntityWorld() instanceof WorldServer)) {
                    throw new CommandException("Manual RC building requires a loaded server world");
                }
                BlockPos origin = coordinates(args, 3);
                String result = runtime.registeredSites().buildManual(
                        (WorldServer) sender.getEntityWorld(), args[2], origin);
                LOGGER.info("Operator {} requested manual RC build {} at {}", sender.getName(), args[2], origin);
                send(sender, result);
                return;
            }
            if (("inspect".equals(action) || "describe".equals(action)) && args.length == 3) {
                SimulationData.Site site = data.getSite(UUID.fromString(args[2]));
                if (site == null) throw new CommandException("Unknown site");
                send(sender, "Site " + site.id + " owner " + site.owner + " archetype " + site.archetype
                        + " condition " + site.condition + " stock " + site.stock
                        + " can operate " + data.canUseSite(site.id)
                        + " services available " + data.serviceAvailable(site.id)
                        + " dimension " + site.bounds.dimension + " bounds " + site.bounds.min + " to " + site.bounds.max);
                if (data.getCheckpoint(site.id) != null) {
                    send(sender, "Checkpoint relay " + (runtime.checkpointServiceReady(site.id) ? "available" : "unavailable"));
                }
                if (!site.authoredTemplate.isEmpty()) send(sender, "Rewriter committed template " + site.authoredTemplate);
                com.rdp.militarycore.simulation.SiteRepair repair = data.getSiteRepair(site.id);
                if (repair != null) {
                    String repairName = site.repairCell == null ? "Factory repair" : "Field station repair";
                    send(sender, repairName + " " + repair.status + " " + repair.phase + " authorized by " + repair.operator
                            + (repair.mission == null ? "" : " mission " + repair.mission)
                            + (repair.reason.isEmpty() ? "" : " reason " + repair.reason)
                            + (repair.receipt.isEmpty() ? "" : " Rewriter receipt " + repair.receipt));
                }
                if (sender.getEntityWorld() instanceof WorldServer) {
                    runtime.registeredSites().warTechRepairStatus((WorldServer) sender.getEntityWorld(), site.id)
                            .forEach(row -> send(sender, row));
                }
                data.getZones(site.id).forEach(zone -> send(sender,
                        zone.id + " " + zone.kind + " " + zone.bounds.min + " to " + zone.bounds.max));
                return;
            }
            if ("zone".equals(action) && args.length == 10) {
                UUID siteId = UUID.fromString(args[2]);
                SimulationData.Site site = data.getSite(siteId);
                if (site == null) throw new CommandException("Unknown site");
                SimulationData.ZoneKind kind = SimulationData.ZoneKind.valueOf(args[3]);
                SiteBounds bounds = new SiteBounds(site.bounds.dimension, coordinates(args, 4), coordinates(args, 7));
                runtime.submit(() -> data.registerZone(siteId, kind, bounds)).whenComplete((id, failure) -> {
                    if (failure != null) {
                        send(sender, "Subzone rejected. " + failure.getMessage());
                        return;
                    }
                    LOGGER.info("Operator {} registered {} subzone {} at site {}", sender.getName(), kind, id, siteId);
                    send(sender, "Registered " + kind + " subzone " + id);
                });
                return;
            }
            if ("record-supply".equals(action) && args.length == 5) {
                UUID site = UUID.fromString(args[2]);
                UUID receipt = UUID.fromString(args[3]);
                int units = Integer.parseInt(args[4]);
                UUID operator = sender == server ? new UUID(0, 0) : getCommandSenderAsPlayer(sender).getUniqueID();
                runtime.submit(() -> data.recordSiteSupply(receipt, site, operator, units))
                        .whenComplete((applied, failure) -> {
                            if (failure != null) {
                                send(sender, "Supply rejected. " + failure.getMessage());
                                return;
                            }
                            LOGGER.info("Operator {} recorded supply {} for site {} quantity {} applied={}",
                                    sender.getName(), receipt, site, units, applied);
                            send(sender, applied ? "Site supply recorded." : "Supply receipt already applied.");
                        });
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
                long now = simulationTick(sender);
                runtime.submit(() -> data.applySiteIncident(receipt, site, condition, stockLoss, now))
                        .whenComplete((applied, failure) -> {
                            if (failure != null) {
                                send(sender, "Site condition rejected. " + failure.getMessage());
                                return;
                            }
                            LOGGER.info("Operator {} recorded condition {} for site {} with receipt {}, applied={}",
                                    sender.getName(), condition, site, receipt, applied);
                            send(sender, applied ? "Site condition recorded." : "Receipt already applied.");
                        });
                return;
            }
            ConfigSnapshot config = core.getV2Config().current();
            if (config == null) throw new CommandException("Load a valid v2 configuration first");
            if (("preview".equals(action) || "register".equals(action)) && args.length == 10) {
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
                if ("preview".equals(action)) {
                    send(sender, "Site " + id + " proposed for rdp:" + facility.owner
                            + " in dimension " + dimension + " from " + bounds.min + " to " + bounds.max);
                    return;
                }
                SimulationData.Site proposed = new SimulationData.Site(id, bounds, args[2], "rdp:" + facility.owner, 0);
                runtime.submit(() -> data.registerSite(proposed)).whenComplete((result, failure) -> {
                    if (failure != null) {
                        send(sender, "Site registration rejected. " + failure.getMessage());
                        return;
                    }
                    LOGGER.info("Site registration by {} for {} in dimension {} returned {}", sender.getName(),
                            id, dimension, result);
                    send(sender, "Site " + id + " " + result);
                });
                return;
            }
            if ("transfer".equals(action) && args.length == 5) {
                UUID id = UUID.fromString(args[2]);
                String owner = config.normalizeFactionId(args[4]);
                if (data.getSite(id) == null || !config.factions.containsKey(owner)) {
                    throw new CommandException("Unknown site or new owner");
                }
                long now = simulationTick(sender);
                runtime.submit(() -> data.transferSite(id, args[3], "rdp:" + owner, now))
                        .whenComplete((transferred, failure) -> {
                            if (failure != null) {
                                send(sender, "Site transfer rejected. " + failure.getMessage());
                                return;
                            }
                            LOGGER.info("Site transfer by {} for {} from {} to {} accepted={}", sender.getName(),
                                    id, args[3], owner, transferred);
                            send(sender, transferred ? "Transferred site " + id : "Site owner changed before transfer");
                        });
                return;
            }
        } catch (IllegalArgumentException | IllegalStateException | ReflectiveOperationException error) {
            throw new CommandException("Site action rejected. " + error.getMessage());
        }
        throw new WrongUsageException("/faction site list | inspect <uuid> | register <archetype> <dimension> "
                + "<minX> <minY> <minZ> <maxX> <maxY> <maxZ> | transfer <uuid> <expected-owner> <new-faction>"
                + " | build <manual-template-id> <minX> <minY> <minZ> confirm"
                + " | record-condition <site> <operator-receipt> <condition> <stock-loss>"
                + " | record-supply <site> <operator-receipt> <units> | defense <site-uuid> <arm|warn>");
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
        SimulationRuntime runtime = core.getSimulation();
        if (sender.canUseCommand(2, "faction") && runtime != null && runtime.isLoaded()) {
            for (EventExecution execution : runtime.data().activeEventExecutions()) {
                send(sender, describeEvent(execution));
            }
        }
    }

    private void escalation(ICommandSender sender, String[] args) throws CommandException {
        SimulationRuntime runtime = simulation();
        if (args.length == 2 && ("war".equals(args[1]) || "front".equals(args[1]) || "airspace".equals(args[1]))) {
            runtime.war().describe().forEach(line -> send(sender, line));
            return;
        }
        if (args.length == 4 && ("ceasefire".equals(args[1]) || "truce".equals(args[1]))) {
            try {
                com.rdp.militarycore.simulation.WarCampaign.Phase next =
                        com.rdp.militarycore.simulation.WarCampaign.Phase.valueOf(args[1].toUpperCase(java.util.Locale.ROOT));
                long now = sender.getServer().getWorld(0).getTotalWorldTime();
                runtime.war().transition(args[2], args[3], next, now).whenComplete((changed, failure) ->
                        send(sender, failure == null ? (changed ? "Faction war is now " + next : "Faction war already " + next)
                                : "War transition refused. " + failure.getMessage()));
            } catch (IllegalArgumentException invalid) {
                throw new CommandException(invalid.getMessage());
            }
            return;
        }
        if (args.length >= 2 && "capabilities".equals(args[1])) {
            if (args.length == 2) {
                send(sender, "HBM CE verified=" + com.rdp.militarycore.integration.HbmMissileDefense.verified()
                        + " WarTech verified=" + WarTechProvider.verified());
                send(sender, "McHeliCE " + core.getMcHeliAdapterHealth());
                send(sender, "Combat scenarios " + core.getEventScheduler().combatScenarioIds());
                send(sender, "Provider filters mcheli [category selection], wartecmod, hbm");
                return;
            }
            if ("mcheli".equals(args[2]) && (args.length == 3 || args.length == 5)) {
                if (!net.minecraftforge.fml.common.Loader.isModLoaded("mcheli")) {
                    send(sender, "McHeliCE provider unavailable");
                } else {
                    try {
                        com.rdp.militarycore.integration.McHeliVehicleCatalog.describe(
                                args.length == 3 ? "" : args[3], args.length == 3 ? "" : args[4])
                                .forEach(row -> send(sender, row));
                    } catch (IllegalArgumentException invalid) {
                        throw new CommandException(invalid.getMessage());
                    }
                }
                return;
            }
            if (args.length == 3 && ("wartecmod".equals(args[2]) || "hbm".equals(args[2]))) {
                String provider = args[2];
                boolean available = net.minecraftforge.fml.common.Loader.isModLoaded(provider);
                send(sender, provider + " loaded=" + available + ". Entries are native registrations.");
                net.minecraftforge.fml.common.registry.ForgeRegistries.ENTITIES.getKeys().stream()
                        .filter(key -> provider.equals(key.getNamespace()))
                        .filter(key -> key.getPath().matches(".*(radar|air_defense|launcher|artillery|missile|geran|s400|buk|osa|tor_m1).*"))
                        .sorted().limit(48).forEach(key -> send(sender, key + " "
                        + net.minecraftforge.fml.common.registry.ForgeRegistries.ENTITIES.getValue(key).getEntityClass().getName()));
                return;
            }
            throw new WrongUsageException("/faction escalation capabilities [mcheli [category selection]|wartecmod|hbm]");
        }
        try {
            if (args.length == 5 && "run".equals(args[1]) && sender.getEntityWorld() instanceof WorldServer) {
                WorldServer world = (WorldServer) sender.getEntityWorld();
                Entity defender = world.getEntityFromUuid(UUID.fromString(args[3]));
                Entity subject = world.getEntityFromUuid(UUID.fromString(args[4]));
                UUID event = runtime.registeredSites().observeEscalationContact(args[2], defender, subject);
                if (event == null) throw new CommandException("No eligible contact for " + args[2]
                        + ". Check the loaded actors, site ownership, relation, scenario and cooldown.");
                send(sender, "Queued escalation " + event);
                return;
            }
            if (args.length == 3 && "site".equals(args[1])) {
                SimulationData.Site site = runtime.data().getSite(UUID.fromString(args[2]));
                if (site == null) throw new CommandException("Unknown site UUID");
                WorldServer world = net.minecraftforge.common.DimensionManager.getWorld(site.bounds.dimension);
                send(sender, "Site " + site.id + " owner=" + site.owner + " archetype=" + site.archetype
                        + " dimension=" + site.bounds.dimension + " min=" + site.bounds.min + " max=" + site.bounds.max
                        + " stock=" + site.stock + " operational=" + runtime.data().canUseSite(site.id)
                        + " defense=" + (world == null ? "dimension unloaded" : runtime.registeredSites().defenseHold(site, world)));
                return;
            }
            if (args.length == 5 && "bind-mobile".equals(args[1]) && sender.getEntityWorld() instanceof WorldServer) {
                WorldServer world = (WorldServer) sender.getEntityWorld();
                String owner = FactionIds.requireValid(args[2]);
                Entity vehicle = world.getEntityFromUuid(UUID.fromString(args[3]));
                int coverage = parseInt(args[4], 1, 4096);
                FactionNetworkRole role = WarTechProvider.mobileDefenseRole(vehicle, owner);
                if (role == null || runtime.activeAsset(vehicle) != null) {
                    throw new CommandException("Expected a loaded independent WarTech radar or defender with native owner " + owner);
                }
                UUID network = UUID.nameUUIDFromBytes(("mobile-defense/" + vehicle.getUniqueID()).getBytes(StandardCharsets.UTF_8));
                core.getNetworkRegistry(world).registerNetwork(world, network, owner,
                        Collections.singletonList(new FactionNetworkNode("mobile", role, net.minecraft.util.math.Vec3d.ZERO, coverage)),
                        Collections.emptyList(), Collections.singletonList(vehicle));
                send(sender, "Registered independent defense network " + network + " vehicle=" + vehicle.getUniqueID());
                return;
            }
            if (args.length == 3 && "network".equals(args[1]) && sender.getEntityWorld() instanceof WorldServer) {
                WorldServer world = (WorldServer) sender.getEntityWorld();
                FactionNetworkRegistry.NetworkSnapshot network =
                        core.getNetworkRegistry(world).getNetwork(UUID.fromString(args[2]));
                if (network == null) throw new CommandException("Unknown network UUID in this dimension");
                send(sender, "Network " + network.getId() + " owner=" + network.getFactionId()
                        + " dimension=" + network.getDimension());
                for (FactionNetworkRegistry.NodeSnapshot node : network.getNodes()) {
                    Entity entity = world.getEntityFromUuid(node.getEntityId());
                    send(sender, node.getId() + " " + node.getRole() + " uuid=" + node.getEntityId()
                            + " coverageBlocks=" + (node.getCoverageBlocks() == 0 ? "native" : node.getCoverageBlocks())
                            + " " + WarTechProvider.mobileDefenseStatus(entity, network.getFactionId()));
                }
                return;
            }
            if (args.length == 3 && ("explain".equals(args[1]) || "mission".equals(args[1]))) {
                EventExecution execution = runtime.data().getEventExecution(UUID.fromString(args[2]));
                if (execution == null) throw new CommandException("Unknown mission UUID or admission still pending");
                send(sender, describeEvent(execution));
                send(sender, "Owner=" + execution.faction + " dimension=" + execution.dimension
                        + " origin=" + execution.originSite + " contact=" + execution.contactEntity
                        + " receipts=" + execution.receipts);
                describeGroundTransport(sender, execution.transport);
                if (execution.assignedLauncher != null && execution.assignedLauncher.startsWith("entity/")) {
                    WorldServer world = net.minecraftforge.common.DimensionManager.getWorld(execution.dimension);
                    UUID participant = UUID.fromString(execution.assignedLauncher.substring("entity/".length()));
                    Entity asset = world == null ? null : world.getEntityFromUuid(participant);
                    if (asset == null) send(sender, "Participant " + participant + " unavailable in the loaded simulation");
                    else send(sender, "Participant " + participant + " position=" + asset.getPosition()
                            + " type=" + EntityList.getKey(asset) + " alive=" + asset.isEntityAlive()
                            + (net.minecraftforge.fml.common.Loader.isModLoaded("mcheli")
                            ? com.rdp.militarycore.integration.McHeliGround.status(asset) : ""));
                }
                for (EventExecution.StepReceipt receipt : execution.previousSteps) {
                    send(sender, receipt.step + " " + receipt.outcome + " launcher=" + receipt.assignedLauncher
                            + " receipts=" + receipt.nativeReceipts);
                    describeGroundTransport(sender, receipt.transport);
                }
                return;
            }
        } catch (IllegalArgumentException invalid) {
            throw new CommandException("Escalation request rejected: " + invalid.getMessage());
        }
        throw new WrongUsageException("/faction escalation <war|front|airspace|ceasefire <faction> <faction>|"
                + "truce <faction> <faction>|capabilities|site <uuid>|network <uuid>|"
                + "bind-mobile <faction> <vehicle-uuid> <coverage-blocks>|"
                + "explain <uuid>|mission <uuid>|run <scenario> <defender-uuid> <contact-uuid>>");
    }

    private static void describeGroundTransport(ICommandSender sender,
                                                com.rdp.militarycore.simulation.TransportAssignment manifest) {
        if (manifest != null) send(sender, "Squad=" + manifest.squad + " pilot=" + manifest.pilot
                + " assignedPassengerSeats=" + manifest.seats + " leftAtPickup=" + manifest.waiting);
    }

    private static String describeEvent(EventExecution execution) {
        return execution.id + " " + execution.template + "/" + execution.step + " " + execution.phase
                + " (" + execution.detail + ", receipts " + execution.receipts.size() + "/"
                + execution.expectedReceipts + ", expires at tick " + execution.deadline + ")"
                + (execution.assignedLauncher == null ? "" : " launcher=" + execution.assignedLauncher);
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
