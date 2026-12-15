package com.rdp.militarycore.command;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.simulation.*;
import com.rdp.militarycore.warfare.*;
import net.minecraft.command.*;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.WorldServer;
import java.util.*;

/** Operator surface for saved warfare policy and physical construction. */
public final class WarfareCommand extends CommandBase {
    private final FactionCore core;
    public WarfareCommand(FactionCore core) { this.core = core; }
    @Override public String getName() { return "factionwar"; }
    @Override public int getRequiredPermissionLevel() { return 2; }
    @Override public String getUsage(ICommandSender sender) { return "/factionwar status|contacts|tracks|satellite|posture|trench|uid|crew|crew-board|crew-leave|task-air|convoy|highway|strikes|cancel|reconcile|faction|reload"; }
    @Override public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (!(sender.getEntityWorld() instanceof WorldServer) || core.warfare() == null || !core.getSimulation().isLoaded()) throw new CommandException("Warfare service unavailable");
        WorldServer world = (WorldServer) sender.getEntityWorld(); SimulationRuntime runtime = core.getSimulation();
        if (!sender.canUseCommand(2, getName())) throw new CommandException("commands.generic.permission");
        try {
            if (args.length == 2 && "tracks".equals(args[0])) {
                com.rdp.militarycore.faction.FactionIds.requireValid(args[1]);
                for (String row : core.warfare().tracking().describe(world, args[1])) send(sender, row);
                return;
            }
            if (args.length > 0 && "satellite".equals(args[0])) {
                if (!net.minecraftforge.fml.common.Loader.isModLoaded("hbm")) throw new IllegalStateException("HBM satellite provider absent");
                if (args.length == 1 || args.length == 2 && "status".equals(args[1])) {
                    for (NBTTagCompound row : TrackingSavedData.get(world).satellites()) if (row.getInteger("Dimension") == world.provider.getDimension())
                        send(sender, row.getUniqueId("Id") + " faction=" + row.getString("Owner") + " frequency=" + row.getInteger("Frequency")
                                + " " + com.rdp.militarycore.integration.HbmSatelliteTracking.status(world, runtime, row));
                    return;
                }
                admin(sender);
                if (args.length == 3 && "remove".equals(args[1])) {
                    boolean changed = TrackingSavedData.get(world).removeSatellite(UUID.fromString(args[2]));
                    server.getWorld(0).getPerWorldStorage().saveAllData(); send(sender, "Satellite binding removed=" + changed); return;
                }
                if (args.length == 7 && "enroll".equals(args[1])) {
                    send(sender, "Satellite enrolled " + com.rdp.militarycore.integration.HbmSatelliteTracking.enroll(world, runtime,
                            site(runtime, args[2], world), parseBlockPos(sender, args, 3, false), parseInt(args[6]))); return;
                }
                throw new WrongUsageException("/factionwar satellite status|enroll <site> <station-x> <station-y> <station-z> <frequency>|remove <binding>");
            }
            if ("uid".equals(args.length == 0 ? "" : args[0])) {
                if (core.uid() == null) throw new IllegalStateException("UID service unavailable");
                if (args.length == 1 || args.length == 2 && "status".equals(args[1])) {
                    for (NBTTagCompound sensor : com.rdp.militarycore.warfare.uid.UidLedger.get(world).sensors())
                        if (sensor.getInteger("Dimension") == world.provider.getDimension()) send(sender, core.uid().describe(world, sensor.getUniqueId("Id"), null));
                    for (NBTTagCompound op : com.rdp.militarycore.warfare.uid.UidLedger.get(world).operations())
                        if (op.getInteger("Dimension") == world.provider.getDimension()) send(sender, op.getUniqueId("Id") + " " + op.getString("State")
                                + " contactAge=" + (com.rdp.militarycore.warfare.uid.UidRuntime.now(world) - op.getLong("ContactAt"))
                                + " fuse=" + op.getInteger("Fuse") + " travel=" + op.getInteger("Travel") + " " + op.getString("Reason"));
                    return;
                }
                admin(sender);
                if (args.length == 3 && "cancel".equals(args[1])) { core.uid().cancel(world, UUID.fromString(args[2])); send(sender, "UID cancelled; stock consumed"); return; }
                if (args.length == 3 && "commission".equals(args[1])) {
                    SimulationData.Site site = site(runtime, args[2], world);
                    for (com.rdp.militarycore.warfare.uid.UidAnchor anchor : runtime.registeredSites().uidAnchors(site))
                        send(sender, "UID sensor " + core.uid().commission(world, site, anchor));
                    return;
                }
                if (args.length == 4 && "restock".equals(args[1])) {
                    core.uid().restock(world, UUID.fromString(args[2]), getCommandSenderAsPlayer(sender), parseInt(args[3], 1, 64)); send(sender, "UID restocked from inventory"); return;
                }
                throw new WrongUsageException("/factionwar uid status|commission <site>|restock <sensor> <units>|cancel <operation>");
            }
            if (args.length == 0 || args.length == 1 && "status".equals(args[0])) {
                send(sender, "Warfare: server fusion, persistent crew, native sortie ledger and terrain journal; policy fusionTicks=" + core.warfare().policy().fusionTicks);
                send(sender, "posture <site-uuid> [GREEN|YELLOW|RED|BLACK]; trench dig <site-uuid> <request-uuid> <x> <y> <z> <x> <y> <z> confirm");
                return;
            }
            if ("contacts".equals(args[0]) && args.length == 2) {
                for (ThreatBoard.Contact contact : core.warfare().board().contacts(args[1], world.provider.getDimension(), world.getTotalWorldTime()))
                    send(sender, contact.target + " " + contact.kind + " " + contact.iff + " confidence=" + Math.round(contact.confidence * 100) + " sensors=" + contact.sensors);
                return;
            }
            if ("posture".equals(args[0]) && (args.length == 2 || args.length == 3)) {
                SimulationData.Site site = site(runtime, args[1], world);
                if (args.length == 3) { admin(sender); PostureRegistry.get(world).order(site.id, PostureRegistry.Defense.valueOf(args[2].toUpperCase(Locale.ROOT))); TerrainTrenches.flush(world); }
                send(sender, site.id + " " + PostureRegistry.get(world).defense(site.id, site.defenseArmed)); return;
            }
            if ("reload".equals(args[0]) && args.length == 1) { admin(sender); core.warfare().reload(); send(sender, "Warfare policy reloaded"); return; }
            if ("trench".equals(args[0])) {
                if (args.length == 2 && "list".equals(args[1])) {
                    for (NBTTagCompound row : PostureRegistry.get(world).records()) send(sender, row.getUniqueId("Id") + " " + row.getString("State") + " owner=" + row.getString("Owner")); return;
                }
                admin(sender);
                if (args.length == 3 && "reconcile".equals(args[1])) {
                    TerrainTrenches.reconcile(world, runtime, UUID.fromString(args[2])).whenComplete((result, failure) -> report(sender, result, failure)); return;
                }
                if (args.length != 11 || !"dig".equals(args[1]) || !"confirm".equals(args[10])) throw new WrongUsageException("/factionwar trench dig <site> <request> <x> <y> <z> <x> <y> <z> confirm");
                TerrainTrenches.dig(world, runtime, UUID.fromString(args[3]), site(runtime, args[2], world),
                        parseBlockPos(sender, args, 4, false), parseBlockPos(sender, args, 7, false), core.warfare().policy().trenchCost)
                        .whenComplete((result, failure) -> report(sender, result, failure)); return;
            }
            if ("crew".equals(args[0]) && args.length == 2) {
                NBTTagCompound row = PersonnelSavedData.get(world).find(UUID.fromString(args[1]));
                if (row == null) throw new IllegalArgumentException("Unknown enrolled personnel");
                send(sender, row.getString("Name") + " " + row.getString("State") + " role=" + row.getString("Role")
                        + " experience=" + row.getInteger("Experience") + " fatigue=" + row.getInteger("Fatigue") + " missions=" + row.getInteger("Missions")); return;
            }
            if ("crew-board".equals(args[0]) && args.length == 4) {
                admin(sender);
                requireAircraftProvider(true);
                send(sender, com.rdp.militarycore.integration.CustomNpcCrew.board(getEntity(server, sender, args[1]),
                        getEntity(server, sender, args[2]), parseInt(args[3], 0, 32))); return;
            }
            if ("task-air".equals(args[0]) && args.length == 4) {
                admin(sender); requireAircraftProvider(false);
                send(sender, com.rdp.militarycore.integration.McHeliStrikeCombat.request(getEntity(server, sender, args[1]),
                        getEntity(server, sender, args[2]), args[3])); return;
            }
            if ("highway".equals(args[0]) && args.length == 4) {
                com.rdp.militarycore.integration.LostCitiesHighways.Result route = com.rdp.militarycore.integration.LostCitiesHighways.route(world, sender.getPosition(), parseBlockPos(sender, args, 1, false));
                send(sender, "Loaded highway route: " + route.state + " waypoints=" + route.waypoints.size()); return;
            }
            if ("convoy".equals(args[0]) && args.length >= 3) {
                requireAircraftProvider(false);
                if ("status".equals(args[1]) && args.length == 3) { send(sender, com.rdp.militarycore.integration.McHeliConvoys.status(getEntity(server, sender, args[2]))); return; }
                admin(sender);
                if ("restore".equals(args[1]) && args.length == 3) { send(sender, com.rdp.militarycore.integration.McHeliConvoys.restore(world, UUID.fromString(args[2]))); return; }
                if ("halt".equals(args[1]) && args.length == 3) { send(sender, com.rdp.militarycore.integration.McHeliConvoys.halt(getEntity(server, sender, args[2]))); return; }
                if ("resume".equals(args[1]) && args.length == 3) { send(sender, com.rdp.militarycore.integration.McHeliConvoys.resume(getEntity(server, sender, args[2]))); return; }
                if ("start".equals(args[1]) && (args.length == 8 || args.length == 9)) {
                    LinkedHashMap<UUID, ConvoyActor.Role> members = new LinkedHashMap<>();
                    addMember(members, getEntity(server, sender, args[5]).getUniqueID(), ConvoyActor.Role.COMMAND);
                    for (String id : args[6].split(",")) addMember(members, UUID.fromString(id), ConvoyActor.Role.ESCORT);
                    for (String id : args[7].split(",")) addMember(members, UUID.fromString(id), ConvoyActor.Role.LOGISTICS);
                    if (args.length == 9) addMember(members, UUID.fromString(args[8]), ConvoyActor.Role.RADAR);
                    com.rdp.militarycore.integration.McHeliConvoys.start(world, UUID.fromString(args[2]), UUID.fromString(args[3]), parseInt(args[4], 1, 384), members)
                            .whenComplete((result, failure) -> send(sender, failure == null ? result : "Convoy held: " + failure.getMessage())); return;
                }
                throw new WrongUsageException("/factionwar convoy start <request> <destination-site> <units> <command> <escort-UUIDs> <cargo-UUIDs> [radar-UUID]; convoy status|halt|resume <command>; convoy restore <request>");
            }
            if ("crew-leave".equals(args[0]) && args.length == 3) {
                admin(sender); requireAircraftProvider(true);
                send(sender, com.rdp.militarycore.integration.CustomNpcCrew.disembark(getEntity(server, sender, args[1]), parseInt(args[2], 0, 32))); return;
            }
            if ("cancel".equals(args[0]) && args.length == 2) {
                admin(sender); requireAircraftProvider(false); send(sender, com.rdp.militarycore.integration.McHeliAir.cancelOperation(world, UUID.fromString(args[1]))); return;
            }
            if ("reconcile".equals(args[0]) && args.length == 3) {
                admin(sender); requireAircraftProvider(false);
                if (!"parked".equals(args[2]) && !"retire".equals(args[2])) throw new IllegalArgumentException("Use parked or retire");
                send(sender, com.rdp.militarycore.integration.McHeliAir.reconcileOperation(world, UUID.fromString(args[1]), "retire".equals(args[2]))); return;
            }
            if ("faction".equals(args[0]) && args.length == 2) {
                com.rdp.militarycore.world.EscalationTracker escalation = com.rdp.militarycore.world.EscalationTracker.get(world);
                send(sender, args[1] + " tier=" + escalation.factionTier(args[1]) + " actionPoints=" + escalation.factionActionPoints(args[1])
                        + " observed-response-weights=" + escalation.responseWeights(args[1], world.getTotalWorldTime()));
                send(sender, "Local air dominance estimate " + core.warfare().dominance(world, args[1], sender.getPosition())); return;
            }
            if ("strikes".equals(args[0]) && args.length <= 2) {
                UUID id = args.length == 2 ? UUID.fromString(args[1]) : null;
                for (NBTTagCompound row : StrikeLedgerSavedData.get(world).records()) if (id == null || id.equals(row.getUniqueId("Id")))
                    send(sender, row.getUniqueId("Id") + " " + row.getString("Profile") + " " + row.getString("Phase") + " " + row.getString("Reason")); return;
            }
            throw new WrongUsageException(getUsage(sender));
        } catch (IllegalArgumentException | IllegalStateException | java.io.IOException failure) { throw new CommandException(failure.getMessage()); }
    }
    private static SimulationData.Site site(SimulationRuntime runtime, String id, WorldServer world) {
        SimulationData.Site site = runtime.data().getSite(UUID.fromString(id));
        if (site == null || site.bounds.dimension != world.provider.getDimension()) throw new IllegalArgumentException("Choose a registered site in this dimension"); return site;
    }
    private void admin(ICommandSender sender) throws CommandException { if (!sender.canUseCommand(4, getName())) throw new CommandException("commands.generic.permission"); }
    private static void requireAircraftProvider(boolean custom) {
        if (!net.minecraftforge.fml.common.Loader.isModLoaded("mcheli") || custom && !net.minecraftforge.fml.common.Loader.isModLoaded("customnpcs")) throw new IllegalStateException("Required native aircraft or crew provider is absent");
    }
    private static void send(ICommandSender sender, String message) { sender.sendMessage(new TextComponentString(message)); }
    private static void addMember(Map<UUID, ConvoyActor.Role> members, UUID id, ConvoyActor.Role role) { if (members.putIfAbsent(id, role) != null) throw new IllegalArgumentException("A vehicle cannot fill two convoy roles"); }
    private static void report(ICommandSender sender, String result, Throwable failure) { send(sender, failure == null ? result : "Construction held: " + failure.getMessage()); }
    @Override public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args, BlockPos position) {
        if (args.length == 1) return getListOfStringsMatchingLastWord(args, "status", "contacts", "tracks", "satellite", "posture", "trench", "uid", "crew", "crew-board", "crew-leave", "task-air", "convoy", "highway", "strikes", "cancel", "reconcile", "faction", "reload");
        if (args.length == 2 && "satellite".equals(args[0])) return getListOfStringsMatchingLastWord(args, "status", "enroll", "remove");
        if (args.length == 2 && "uid".equals(args[0])) return getListOfStringsMatchingLastWord(args, "status", "commission", "restock", "cancel");
        if (args.length == 2 && "convoy".equals(args[0])) return getListOfStringsMatchingLastWord(args, "start", "status", "halt", "resume", "restore");
        if (args.length == 3 && "reconcile".equals(args[0])) return getListOfStringsMatchingLastWord(args, "parked", "retire");
        if (args.length == 4 && "task-air".equals(args[0])) return getListOfStringsMatchingLastWord(args, "CAS", "BAI");
        if (args.length == 2 && "trench".equals(args[0])) return getListOfStringsMatchingLastWord(args, "list", "dig", "reconcile");
        if (args.length == 3 && "posture".equals(args[0])) return getListOfStringsMatchingLastWord(args, "GREEN", "YELLOW", "RED", "BLACK");
        return Collections.emptyList();
    }
}
