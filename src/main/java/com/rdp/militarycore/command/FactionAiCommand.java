package com.rdp.militarycore.command;

import com.rdp.militarycore.ai.actor.FactionActorRecord;
import com.rdp.militarycore.ai.actor.RoutineSchedule;
import com.rdp.militarycore.ai.learning.FactionExperienceLedger;
import com.rdp.militarycore.FactionCore;
import net.minecraft.util.math.BlockPos;
import com.rdp.militarycore.ai.squad.SquadRecord;
import com.rdp.militarycore.simulation.CheckpointRecord;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.WorldServer;

import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

final class FactionAiCommand {
    private static final String USAGE = "/faction ai <status|capacity|actor|enroll|vehicle|mobility|squad|routine|checkpoint|intel|escalation|learning|config>";

    static void execute(SimulationRuntime runtime, ICommandSender sender, String[] args) throws CommandException {
        requirePermission(sender, 2);
        SimulationData data = runtime.data();
        if (data.getReadError() != null) throw new CommandException(data.getReadError());
        if (args.length < 2) throw new WrongUsageException(USAGE);
        try {
            switch (args[1]) {
                case "status":
                    if (args.length != 2) throw new WrongUsageException(USAGE);
                    send(sender, "AI actors " + data.actorCount() + ", squads " + data.squadCount());
                    send(sender, runtime.actorProviderStatus());
                    send(sender, runtime.aiConfigStatus());
                    return;
                case "actor":
                    if (args.length != 3) throw new WrongUsageException("/faction ai actor <entity-uuid>");
                    actor(runtime, sender, UUID.fromString(args[2]));
                    return;
                case "capacity":
                    if (args.length != 3) throw new WrongUsageException("/faction ai capacity <faction>");
                    runtime.factionCapacity(args[2]).forEach(line -> send(sender, line));
                    return;
                case "enroll":
                    enroll(runtime, sender, args);
                    return;
                case "vehicle":
                    vehicle(runtime, sender, args);
                    return;
                case "mobility":
                    mobility(runtime, sender, args);
                    return;
                case "squad":
                    squad(runtime, sender, args);
                    return;
                case "checkpoint":
                    checkpoint(runtime, sender, args);
                    return;
                case "routine":
                    routine(runtime, sender, args);
                    return;
                case "intel": {
                    if (args.length != 4) {
                        throw new WrongUsageException("/faction ai intel <site-uuid> <subject-uuid>");
                    }
                    UUID site = UUID.fromString(args[2]);
                    UUID subject = UUID.fromString(args[3]);
                    long now = sender.getServer().getWorld(0).getTotalWorldTime();
                    java.util.List<com.rdp.militarycore.simulation.OperationRecord> local =
                            data.localAccessIntel(site, subject, now);
                    send(sender, "Current verified local access notices " + local.size());
                    local.stream().limit(16).forEach(notice -> send(sender, notice.id + " " + notice.reason
                            + " observed at " + notice.createdAt + " expires " + notice.deadline));
                    data.permittedAccessIntel(site, subject, now).stream().limit(16).forEach(notice -> send(sender,
                            notice.id + " " + notice.reason + " resolved by scoped permit"));
                    return;
                }
                case "escalation": {
                    if (args.length != 4) {
                        throw new WrongUsageException("/faction ai escalation <player-uuid> <faction>");
                    }
                    UUID player = UUID.fromString(args[2]);
                    String faction = args[3];
                    SimulationData.Standing standing = data.getStanding(player, faction);
                    com.rdp.militarycore.config.V3Profile profile = FactionCore.INSTANCE.getV3Profile();
                    if (profile == null) throw new CommandException("V3 escalation policy is unavailable");
                    send(sender, player + " vs " + faction + ": reputation " + standing.reputation
                            + ", stage " + profile.sites.escalationFor(standing.reputation)
                            + ", verified access incidents " + data.getPlayerIncidents(player, faction).size());
                    data.getPlayerIncidents(player, faction).stream().limit(16).forEach(incident ->
                            send(sender, incident.id + " " + incident.kind + " " + incident.action
                                    + " at site " + incident.site + " tick " + incident.observedAt
                                    + " reputation " + incident.reputationDelta
                                    + (incident.position == null ? "" : " position " + incident.position)
                                    + " policy " + incident.policyRevision));
                    return;
                }
                case "learning": {
                    if (args.length != 3) throw new WrongUsageException("/faction ai learning <site-uuid>");
                    UUID siteId = UUID.fromString(args[2]);
                    SimulationData.Site site = data.getSite(siteId);
                    if (site == null) throw new CommandException("Unknown site");
                    long now = sender.getServer().getWorld(0).getTotalWorldTime();
                    FactionExperienceLedger history = data.getSiteExperience(siteId);
                    if (history == null) history = new FactionExperienceLedger(site.owner);
                    send(sender, history.describe(now));
                    history.describeEvidence().forEach(row -> send(sender, row));
                    return;
                }
                default:
                    throw new WrongUsageException(USAGE);
            }
        } catch (IllegalArgumentException failure) {
            throw new CommandException("AI action rejected. " + failure.getMessage());
        }
    }

    private static void actor(SimulationRuntime runtime, ICommandSender sender, UUID id) {
        SimulationData data = runtime.data();
        FactionActorRecord actor = data.getActor(id);
        SimulationData.Asset asset = data.getAsset(id);
        if (actor == null) {
            send(sender, asset == null ? "Entity has no Military record" : "Legacy Military asset " + asset.status);
            return;
        }
        send(sender, id + " " + asset.registryId + " " + asset.owner + " " + asset.role + " " + asset.status
                + " dimension " + asset.dimension + " loaded=" + runtime.isActorLoaded(id));
        send(sender, "Admission " + actor.provenance.receipt + " by " + actor.provenance.operator + " provider "
                + actor.provenance.providerClass + " SHA-256 " + actor.provenance.providerSha256);
        if (actor.schedule != null || data.getActorSquad(id) != null) {
            send(sender, "Task " + runtime.actorTaskStatus(id) + (actor.schedule == null ? ""
                    : " duty " + actor.schedule.duty + " rest " + actor.schedule.rest));
        }
        if ("customnpcs:customnpc".equals(asset.registryId)) {
            send(sender, "Mobility " + runtime.customNpcMobilityStatus(id));
        }
        SquadRecord squad = data.getActorSquad(id);
        if (squad != null) send(sender, "Squad " + squad.id + " " + squad.order);
        for (FactionActorRecord.Observation observation : actor.history) {
            send(sender, "Lifecycle " + observation.state + " dimension " + observation.dimension);
        }
        if (actor.loss != null) {
            send(sender, "Native death " + actor.loss.cause + " attribution " + actor.loss.attribution
                    + " at " + actor.loss.position + " tick " + actor.loss.tick
                    + " author " + (actor.loss.author == null ? "unknown" : actor.loss.author)
                    + " immediate " + (actor.loss.immediateSource == null ? "unknown" : actor.loss.immediateSource));
        }
    }

    private static void enroll(SimulationRuntime runtime, ICommandSender sender, String[] args)
            throws CommandException {
        requirePermission(sender, 4);
        if (args.length != 6) {
            throw new WrongUsageException("/faction ai enroll <entity-uuid> <faction> <site-uuid> <role>");
        }
        UUID id = UUID.fromString(args[2]);
        UUID site = UUID.fromString(args[4]);
        SimulationData.Site home = runtime.data().getSite(site);
        if (home == null) throw new CommandException("Unknown actor site " + site);
        WorldServer world;
        UUID operator;
        if (sender == sender.getServer()) {
            world = net.minecraftforge.common.DimensionManager.getWorld(home.bounds.dimension);
            operator = new UUID(0L, 0L); // Dedicated server console audit identity.
        } else {
            EntityPlayerMP player = CommandBase.getCommandSenderAsPlayer(sender);
            world = player.getServerWorld();
            operator = player.getUniqueID();
        }
        Entity entity = world == null ? null : world.getEntityFromUuid(id);
        if (entity == null) throw new CommandException("Actor UUID is not loaded in the selected dimension.");
        String role = args[5];
        if (!role.matches("[a-z][a-z0-9_]{0,31}")) throw new CommandException("Invalid actor role.");
        report(sender, runtime.enrollLoadedActor(entity, site, args[3], role, operator),
                "Enrollment receipt for " + id);
    }

    private static void mobility(SimulationRuntime runtime, ICommandSender sender, String[] args)
            throws CommandException {
        if (args.length != 4) {
            throw new WrongUsageException("/faction ai mobility <entity-uuid> <status|jetpack|native>");
        }
        UUID id = UUID.fromString(args[2]);
        if ("status".equals(args[3])) {
            try {
                send(sender, runtime.customNpcMobilityStatus(id));
                return;
            } catch (IllegalArgumentException | IllegalStateException failure) {
                throw new CommandException("Mobility status unavailable. " + failure.getMessage());
            }
        } else if (!"jetpack".equals(args[3]) && !"native".equals(args[3])) {
            throw new WrongUsageException("/faction ai mobility <entity-uuid> <status|jetpack|native>");
        }
        requirePermission(sender, 4);
        try {
            send(sender, runtime.setCustomNpcJetpackFlight(id, "jetpack".equals(args[3])));
        } catch (IllegalArgumentException | IllegalStateException failure) {
            throw new CommandException("Mobility change rejected. " + failure.getMessage());
        }
    }

    private static void vehicle(SimulationRuntime runtime, ICommandSender sender, String[] args)
            throws CommandException {
        if (args.length == 4 && "status".equals(args[2])) {
            send(sender, runtime.vehicleStatus(UUID.fromString(args[3])));
            return;
        }
        if (args.length == 4 && "list".equals(args[2])) {
            UUID site = UUID.fromString(args[3]);
            if (runtime.data().getSite(site) == null) throw new CommandException("Unknown vehicle site " + site);
            int count = 0;
            for (SimulationData.Asset asset : runtime.data().getAssets()) {
                if (!site.equals(asset.siteId) || runtime.data().getVehicleOrder(asset.id) == null) continue;
                send(sender, runtime.vehicleStatus(asset.id));
                count++;
            }
            if (count == 0) send(sender, "No enrolled McHeli vehicles at this site.");
            return;
        }
        requirePermission(sender, 4);
        if (args.length != 6 || !"enroll".equals(args[2])) {
            throw new WrongUsageException("/faction ai vehicle list <site-uuid> | status <entity-uuid> | "
                    + "/faction ai vehicle enroll <entity-uuid> <site-uuid> <role>");
        }
        UUID entityId = UUID.fromString(args[3]);
        UUID siteId = UUID.fromString(args[4]);
        SimulationData.Site site = runtime.data().getSite(siteId);
        if (site == null) throw new CommandException("Unknown vehicle site " + siteId);
        UUID operator;
        if (sender == sender.getServer()) {
            operator = new UUID(0L, 0L);
        } else {
            operator = CommandBase.getCommandSenderAsPlayer(sender).getUniqueID();
        }
        WorldServer world = net.minecraftforge.common.DimensionManager.getWorld(site.bounds.dimension);
        Entity entity = world == null ? null : world.getEntityFromUuid(entityId);
        if (entity == null) throw new CommandException("McHeli aircraft UUID is not loaded in the selected site dimension.");
        report(sender, runtime.enrollLoadedAircraft(entity, siteId, args[5], operator),
                "Vehicle enrollment " + entityId);
    }

    private static void checkpoint(SimulationRuntime runtime, ICommandSender sender, String[] args)
            throws CommandException {
        String usage = "/faction ai checkpoint show <site> | stage <site> <defender> <challenger> "
                + "<objective xyz> <relay xyz> <defense post xyz> <challenge post xyz>";
        if (args.length < 4) throw new WrongUsageException(usage);
        UUID site = UUID.fromString(args[3]);
        if (args.length == 4 && "show".equals(args[2])) {
            CheckpointRecord record = runtime.data().getCheckpoint(site);
            if (record == null) throw new CommandException("Unknown checkpoint " + site);
            send(sender, record.describe());
            send(sender, "Current " + runtime.checkpointStatus(record));
            if (record.defenseOrder != null) send(sender, "Defense " + record.defenseOrder);
            if (record.challengeOrder != null) send(sender, "Challenge " + record.challengeOrder);
            if (record.contact != null) send(sender, "Contact " + record.contact);
            return;
        }
        requirePermission(sender, 4);
        if (args.length != 18 || !"stage".equals(args[2])) throw new WrongUsageException(usage);
        report(sender, runtime.stageCheckpoint(site, UUID.fromString(args[4]), UUID.fromString(args[5]),
                position(args, 6), position(args, 9), position(args, 12), position(args, 15)),
                "Checkpoint " + site + " staged");
    }

    private static void routine(SimulationRuntime runtime, ICommandSender sender, String[] args)
            throws CommandException {
        requirePermission(sender, 4);
        if (args.length != 9 && (args.length != 4 || !"clear".equals(args[3]))) {
            throw new WrongUsageException("/faction ai routine <entity-uuid> <duty-x duty-y duty-z rest-x rest-y rest-z|clear>");
        }
        UUID id = UUID.fromString(args[2]);
        SimulationData data = runtime.data();
        SimulationData.Asset asset = data.getAsset(id);
        if (args.length == 9 && (asset == null || !runtime.hasRoutineRole(asset.role))) {
            throw new CommandException("Actor role has no loaded routine definition.");
        }
        RoutineSchedule schedule = args.length == 4 ? null : new RoutineSchedule(position(args, 3), position(args, 6));
        report(sender, runtime.submit(() -> data.setActorSchedule(id, schedule)), "Routine at " + id);
    }

    private static BlockPos position(String[] args, int start) {
        return new BlockPos(Integer.parseInt(args[start]), Integer.parseInt(args[start + 1]),
                Integer.parseInt(args[start + 2]));
    }

    private static void squad(SimulationRuntime runtime, ICommandSender sender, String[] args)
            throws CommandException {
        if (args.length < 4) throw new WrongUsageException("/faction ai squad <show|create|join|leave|order> <squad-uuid>");
        UUID id = UUID.fromString(args[3]);
        SimulationData data = runtime.data();
        if ("show".equals(args[2]) && args.length == 4) {
            SquadRecord squad = data.getSquad(id);
            if (squad == null) throw new CommandException("Unknown squad " + id);
            long loaded = squad.members.stream().filter(runtime::isActorLoaded).count();
            send(sender, id + " " + squad.faction + " site " + squad.site + " " + squad.order
                    + " available=" + loaded + "/" + squad.members.size()
                    + " site-operational=" + data.squadCanOperate(squad));
            squad.members.forEach(member -> send(sender, "Member " + member));
            return;
        }
        requirePermission(sender, 4);
        if (args.length != 5) {
            throw new WrongUsageException("/faction ai squad <create|join|leave|order> <squad-uuid> <site|actor|order>");
        }
        switch (args[2]) {
            case "create": {
                UUID site = UUID.fromString(args[4]);
                report(sender, runtime.submit(() -> data.createSquad(id, site)), "Squad " + id + " creation");
                return;
            }
            case "join":
            case "leave": {
                UUID entity = UUID.fromString(args[4]);
                boolean join = "join".equals(args[2]);
                report(sender, runtime.submit(() -> data.setSquadMember(id, entity, join)), "Squad membership");
                return;
            }
            case "order": {
                SquadRecord.Order order = SquadRecord.Order.valueOf(args[4].toUpperCase(Locale.ROOT));
                report(sender, runtime.submit(() -> data.orderSquad(id, order)), "Squad order " + order);
                return;
            }
            default:
                throw new WrongUsageException("/faction ai squad <show|create|join|leave|order> <squad-uuid>");
        }
    }

    private static void requirePermission(ICommandSender sender, int level) throws CommandException {
        if (!sender.canUseCommand(level, "faction")) throw new CommandException("commands.generic.permission");
    }

    private static void report(ICommandSender sender, CompletableFuture<?> result, String action) {
        result.whenComplete((value, failure) -> send(sender, failure == null
                ? action + " " + value : action + " rejected. " + failure.getMessage()));
    }

    private static void send(ICommandSender sender, String text) {
        sender.sendMessage(new TextComponentString(text));
    }
}
