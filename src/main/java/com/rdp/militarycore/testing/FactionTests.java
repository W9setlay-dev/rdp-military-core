package com.rdp.militarycore.testing;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.event.EventSpawnType;
import com.rdp.militarycore.event.JsonEventScheduler.TestScenario;
import com.rdp.militarycore.event.JsonEventScheduler.TestStep;
import com.rdp.militarycore.integration.HbmMissileDefense;
import com.rdp.militarycore.simulation.EventExecution;
import com.rdp.militarycore.simulation.AviationRelocation;
import com.rdp.militarycore.simulation.CheckpointRecord;
import com.rdp.militarycore.simulation.OperationRecord;
import com.rdp.militarycore.simulation.PlayerIncident;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.stream.Collectors;

/** The server-owned test setup and durable observation log used by both entry points. */
public final class FactionTests {
    private static final String HISTORY = "rdp_faction_test_runs";
    private static final List<String> PRESETS = Collections.unmodifiableList(Arrays.asList(
            "frontline", "aviation", "manual", "survival", "survival-advance-cooldown"));
    private final FactionCore core;
    private final MinecraftServer server;
    private final Map<UUID, Selection> drafts = new LinkedHashMap<>();
    private final Map<UUID, Map<String, Selection>> selections = new LinkedHashMap<>();

    public FactionTests(FactionCore core, MinecraftServer server) {
        this.core = core;
        this.server = server;
    }

    public static boolean permitted(ICommandSender sender) {
        return sender.canUseCommand(4, "faction");
    }

    public static void requirePermission(ICommandSender sender) throws CommandException {
        if (!permitted(sender)) throw new CommandException("commands.generic.permission");
    }

    public List<String> capabilities(ICommandSender sender, String faction) throws CommandException {
        requirePermission(sender);
        if (!faction.isEmpty() && !factions().contains(faction)) {
            throw new CommandException("Unknown faction. Use tab completion to choose a faction ID.");
        }
        return FactionTestCatalog.describe(core, faction);
    }

    public List<String> factions() {
        if (core.getV2Config() == null || core.getV2Config().current() == null) return Collections.emptyList();
        return core.getV2Config().current().factions.keySet().stream()
                .map(id -> "rdp:" + id).collect(Collectors.toList());
    }

    Map<String, TestScenario> scenarios() {
        return core.getEventScheduler().linkedTestScenarios();
    }

    public List<String> scenarioIds() {
        List<String> ids = new ArrayList<>(scenarios().keySet());
        ids.add(FactionTestFlight.SCENARIO);
        ids.add(FactionTestCheckpoint.SCENARIO);
        return ids;
    }

    public List<String> presetIds(ICommandSender sender) {
        List<String> ids = new ArrayList<>(PRESETS);
        if (sender instanceof EntityPlayerMP) ids.addAll(selections.getOrDefault(
                ((EntityPlayerMP) sender).getUniqueID(), Collections.emptyMap()).keySet());
        return ids;
    }

    public List<String> list(ICommandSender sender) throws CommandException {
        requirePermission(sender);
        List<String> result = new ArrayList<>();
        result.add("Preview checks the setup. Run requires confirm and a designated disposable test save.");
        result.add("Presets: frontline (survival), aviation (manual), manual, survival, survival-advance-cooldown.");
        result.add("mcheli-relocation — manual aviation preset with native takeoff, transit and recovery observations.");
        result.add("frontline-checkpoint — normal faction director with opposed squads, capture and supply handover.");
        scenarios().values().forEach(scenario -> result.add(scenario.id + " (" + scenario.faction + ") — "
                + (!scenario.enabled ? "disabled" : scenario.recon ? "hostile recon rehearsal"
                : scenario.contact ? "contact rehearsal" : scenario.observesCampaign()
                    ? "observe the normal survival scheduler" : "trigger fixture unavailable")));
        if (result.size() == 2) result.add("No linked scenarios are loaded.");
        return result;
    }

    Selection draft(EntityPlayerMP player) {
        return drafts.computeIfAbsent(player.getUniqueID(), ignored -> new Selection());
    }

    String publish(EntityPlayerMP player, String setupKey) {
        UUID playerId = player.getUniqueID();
        String id = "menu-" + UUID.nameUUIDFromBytes(setupKey.getBytes(StandardCharsets.UTF_8));
        Map<String, Selection> presets = selections.computeIfAbsent(playerId, ignored -> new LinkedHashMap<>());
        presets.computeIfAbsent(id, ignored -> new Selection(draft(player)));
        if (presets.size() > 16) presets.remove(presets.keySet().iterator().next());
        return id;
    }

    private Selection selection(ICommandSender sender, TestScenario scenario, String preset) throws CommandException {
        if (scenario.observesCampaign() && "survival".equals(preset)) return campaignSelection(sender, scenario);
        if (preset.startsWith("menu-")) {
            if (!(sender instanceof EntityPlayerMP)) throw new CommandException("Menu selections belong to the player who made them.");
            Selection selection = selections.getOrDefault(((EntityPlayerMP) sender).getUniqueID(),
                    Collections.emptyMap()).get(preset);
            if (selection == null || !scenario.id.equals(selection.scenario)) {
                throw new CommandException("Select this scenario in Mission Setup first.");
            }
            return selection;
        }
        if (!PRESETS.contains(preset)) throw new CommandException("Unknown preset. Use /faction test list.");
        if ("frontline".equals(preset) && !"FACTION_CONTACT".equals(scenario.trigger)) {
            throw new CommandException("The frontline preset requires a two-faction contact scenario.");
        }
        if ("aviation".equals(preset) && scenario.steps.stream().noneMatch(step ->
                step.action.getSpawnType() == EventSpawnType.WARTECH_UAV
                        || step.action.getSpawnType() == EventSpawnType.WARTECH_MULTI_DRONE_STRIKE)) {
            throw new CommandException("The aviation preset requires a native aircraft step.");
        }
        Selection selection = new Selection();
        selection.scenario = scenario.id;
        selection.faction = scenario.faction;
        selection.opponent = "FACTION_CONTACT".equals(scenario.trigger) ? scenario.value : "";
        selection.survival = preset.startsWith("survival") || "frontline".equals(preset);
        selection.advanceCooldown = preset.endsWith("advance-cooldown");
        WorldServer world = DimensionManager.getWorld(scenario.dimension);
        Map<UUID, BlockPos> designatedAreas = areas();
        UUID firstSite = null;
        for (SimulationData.Site site : sites(selection)) {
            if (world == null || !designatedAreas.containsKey(site.id)) continue;
            if (firstSite == null) firstSite = site.id;
            selection.site = site.id;
            List<Entity> defenders = scenario.recon ? Collections.emptyList() : units(selection, false);
            List<Entity> opponents = units(selection, true);
            if (scenario.recon) {
                SimulationRuntime runtime = core.getSimulation();
                for (Entity opponent : opponents) {
                    SimulationData.Site nearest = runtime.registeredSites().nearestEventSite(world, scenario.faction,
                            opponent.getPositionVector());
                    if (scenario.steps.stream().anyMatch(step -> step.siteOrigin)
                            && (nearest == null || !nearest.id.equals(site.id))) continue;
                    selection.subject = opponent.getUniqueID();
                    selection.opponent = runtime.activeAsset(opponent).owner;
                    return selection;
                }
            } else if (!defenders.isEmpty() && !opponents.isEmpty()) {
                selection.defender = defenders.get(0).getUniqueID();
                selection.subject = opponents.get(0).getUniqueID();
                return selection;
            }
        }
        selection.site = firstSite;
        return selection;
    }

    private Selection campaignSelection(ICommandSender sender, TestScenario scenario) {
        Selection selection = new Selection();
        selection.scenario = scenario.id;
        selection.faction = scenario.faction;
        selection.survival = true;
        SimulationRuntime runtime = core.getSimulation();
        if (runtime == null || !runtime.isLoaded()) return selection;
        Map<UUID, BlockPos> designated = areas();
        if ("PLAYER_INCIDENT".equals(scenario.trigger) && sender instanceof EntityPlayerMP) {
            EntityPlayerMP player = (EntityPlayerMP) sender;
            selection.subject = player.getUniqueID();
            SimulationData.Site site = runtime.data().findSite(player.dimension, player.getPosition());
            if (site != null && designated.containsKey(site.id) && site.owner.equals(scenario.faction)) {
                selection.site = site.id;
            }
        } else if ("WAR_FRONT".equals(scenario.trigger)) {
            selection.site = runtime.data().getSites().stream()
                    .filter(site -> designated.containsKey(site.id) && runtime.data().canUseSite(site.id)
                            && runtime.war().isFrontOrigin(scenario.id, site))
                    .map(site -> site.id).sorted().findFirst().orElse(null);
        }
        return selection;
    }

    public List<String> preview(ICommandSender sender, String id, String preset) throws CommandException {
        requirePermission(sender);
        if (FactionTestFlight.SCENARIO.equals(id)) {
            checkAviationPreset(preset);
            String status;
            try {
                status = "READY — " + flightFixture().preview(core.getSimulation());
            } catch (IllegalArgumentException | IllegalStateException blocked) {
                status = "BLOCKED — " + blocked.getMessage();
            }
            return Arrays.asList("McHeliCE flight relocation — manual", status,
                    "/faction test run " + id + " " + preset + " confirm");
        }
        if (FactionTestCheckpoint.SCENARIO.equals(id)) {
            checkCheckpointPreset(preset);
            String status;
            try {
                status = "READY — " + checkpointFixture().description();
            } catch (IllegalArgumentException | IllegalStateException blocked) {
                status = "BLOCKED — " + blocked.getMessage();
            }
            return Arrays.asList("Two-faction checkpoint — survival director", status,
                    "/faction test run " + id + " " + preset + " confirm");
        }
        TestScenario scenario = scenario(id);
        Selection selection = selection(sender, scenario, preset);
        List<String> out = new ArrayList<>();
        out.add(scenario.id + " — " + (selection.survival ? "Survival trigger" : "Manual launch"));
        if (selection.site != null) out.add("Test site " + selection.site);
        out.add("Expected: " + scenario.steps.stream().map(s -> FactionTestCatalog.readable(s.expected))
                .collect(Collectors.joining(" → ")));
        String hold = hold(scenario, selection);
        out.add(hold == null ? "READY — the scheduler will recheck native readiness at dispatch." : "BLOCKED — " + hold);
        if (hold == null && scenario.observesCampaign()) out.add(campaignInstruction(scenario));
        if (selection.advanceCooldown) out.add("Contact cooldown override: " + scenario.cooldown + " → 0 ticks for this test only.");
        out.add("/faction test run " + id + " " + preset + " confirm");
        return out;
    }

    public String run(ICommandSender sender, String id, String preset) throws CommandException {
        requirePermission(sender);
        if (FactionTestFlight.SCENARIO.equals(id)) return runFlight(preset);
        if (FactionTestCheckpoint.SCENARIO.equals(id)) return runCheckpoint(preset);
        TestScenario scenario = scenario(id);
        Selection selection = selection(sender, scenario, preset);
        History history = history();
        if (history == null) throw new CommandException("The test result store is unavailable.");
        if (history.runs.values().stream().anyMatch(run -> !run.terminal() && selection.site != null && selection.site.equals(run.site))) {
            throw new CommandException("This area already has an active test.");
        }
        Run run = scenario.observesCampaign() ? new Run(scenario.id, preset, tick(), scenario.timeout + 72000,
                selection.site, selection.subject, true, 0) : new Run(scenario, selection, preset, tick());
        String hold = hold(scenario, selection);
        if (hold != null) run.finish("BLOCKED", hold, "Setup");
        history.add(run);
        if (hold != null) return run.summary();
        if (scenario.observesCampaign()) {
            run.step = "Campaign event admission";
            run.detail = campaignInstruction(scenario);
            history.markDirty();
            return run.summary();
        }
        WorldServer world = DimensionManager.getWorld(scenario.dimension);
        Entity defender = selection.defender == null ? null : world.getEntityFromUuid(selection.defender);
        Entity subject = world.getEntityFromUuid(selection.subject);
        if (scenario.recon) {
            if (!selection.survival) run.event = EventExecution.identity(scenario.id, run.id);
            boolean queued = core.getEventScheduler().offerFactionTestRecon(
                    selection.survival ? null : scenario.id, run.id, world, scenario.faction, subject.getPosition());
            if (!queued) run.finish("BLOCKED", "The normal scheduler did not admit the prepared recon objective.", "Recon admission");
            else run.detail = "Verified hostile objective supplied to the faction scheduler.";
        } else if (selection.survival) {
            BlockPos entry = areas().get(selection.site);
            if (entry == null) {
                run.finish("BLOCKED", "The test area entry was removed.", "Setup");
            } else {
                subject.setPositionAndUpdate(entry.getX() + 0.5, entry.getY(), entry.getZ() + 0.5);
                run.detail = "Contact placed. Waiting for the normal faction observer and scheduler.";
            }
        } else {
            run.event = core.getSimulation().registeredSites().observeEscalationContact(scenario.id, defender, subject);
            if (run.event == null) run.finish("BLOCKED", "The native contact handler declined this setup.", "Contact admission");
        }
        history.markDirty();
        return run.summary();
    }

    private void checkAviationPreset(String preset) throws CommandException {
        if (!"aviation".equals(preset)) {
            throw new CommandException("Use the aviation preset for McHeliCE relocation. The survival scheduler has no relocation fixture driver.");
        }
    }

    private static void checkCheckpointPreset(String preset) throws CommandException {
        if (!"frontline".equals(preset)) throw new CommandException("Use the frontline preset for the two-faction checkpoint.");
    }

    private FactionTestCheckpoint checkpointFixture() {
        Path world = fixtureWorld();
        return FactionTestCheckpoint.read(core, core.getSimulation(), world, areas());
    }

    private String runCheckpoint(String preset) throws CommandException {
        checkCheckpointPreset(preset);
        History history = history();
        if (history == null) throw new CommandException("The test result store is unavailable.");
        FactionTestCheckpoint checkpoint;
        try {
            checkpoint = checkpointFixture();
        } catch (IllegalArgumentException | IllegalStateException blocked) {
            Run run = new Run(FactionTestCheckpoint.SCENARIO, preset, tick(), 24200, null, null, true, 0);
            run.finish("BLOCKED", blocked.getMessage(), "Frontline setup");
            history.add(run);
            return run.summary();
        }
        if (history.runs.values().stream().anyMatch(run -> !run.terminal() && checkpoint.site().equals(run.site))) {
            throw new CommandException("This area already has an active test.");
        }
        Run run = new Run(FactionTestCheckpoint.SCENARIO, preset, tick(), 24200, checkpoint.site(), null, true, 0);
        run.step = "Squad staging";
        run.detail = checkpoint.description();
        run.event = checkpoint.encounter();
        history.add(run);
        checkpoint.run(core.getSimulation()).whenComplete((staged, error) -> {
            if (error != null || !Boolean.TRUE.equals(staged)) {
                run.finish("FAIL", error == null ? "The director declined the staged checkpoint." : error.getMessage(),
                        "Checkpoint staging");
            }
            history.markDirty();
        });
        return run.summary();
    }

    private Path fixtureWorld() {
        if (!designatedSave()) throw new IllegalArgumentException("Select a disposable test save first.");
        SimulationRuntime runtime = core.getSimulation();
        if (runtime == null || runtime.data().getReadError() != null || runtime.data().requiresMigration()) {
            throw new IllegalArgumentException("Faction simulation data is not ready. See /faction doctor.");
        }
        return DimensionManager.getWorld(0).getSaveHandler().getWorldDirectory().toPath();
    }

    private FactionTestFlight flightFixture() {
        Path world = fixtureWorld();
        if (!net.minecraftforge.fml.common.Loader.isModLoaded("mcheli")
                || !com.rdp.militarycore.integration.McHeliVehicleProvider.isVerified()) {
            throw new IllegalArgumentException("The verified McHeliCE aviation provider is unavailable.");
        }
        FactionTestFlight flight = FactionTestFlight.read(world);
        Map<UUID, BlockPos> areas = areas();
        if (!areas.containsKey(flight.origin(core.getSimulation())) || !areas.containsKey(flight.destination())) {
            throw new IllegalArgumentException("Both flight endpoints must belong to designated test sites.");
        }
        return flight;
    }

    private String runFlight(String preset) throws CommandException {
        checkAviationPreset(preset);
        History history = history();
        if (history == null) throw new CommandException("The test result store is unavailable.");
        FactionTestFlight flight;
        String preview;
        try {
            flight = flightFixture();
            preview = flight.preview(core.getSimulation());
        } catch (IllegalArgumentException | IllegalStateException blocked) {
            Run run = new Run(FactionTestFlight.SCENARIO, preset, tick(), 5000, null, null, false, 0);
            run.finish("BLOCKED", blocked.getMessage(), "Flight setup");
            history.add(run);
            return run.summary();
        }
        UUID site = flight.origin(core.getSimulation());
        if (history.runs.values().stream().anyMatch(run -> !run.terminal() && site.equals(run.site))) {
            throw new CommandException("This area already has an active test.");
        }
        Run run = new Run(FactionTestFlight.SCENARIO, preset, tick(), 5000, site, null, false, 0);
        run.step = "Aircraft and crew";
        run.detail = preview;
        history.add(run);
        flight.run(core.getSimulation(), run.id).whenComplete((operation, error) -> {
            if (error != null) run.finish("FAIL", error.getMessage(), "Flight reservation");
            else run.event = operation.id;
            history.markDirty();
        });
        return run.summary();
    }

    private TestScenario scenario(String id) throws CommandException {
        TestScenario result = scenarios().get(id);
        if (result == null) throw new CommandException("Unknown linked scenario. Use /faction test list.");
        return result;
    }

    private String hold(TestScenario scenario, Selection selection) {
        if (!scenario.enabled) return "The event is disabled in the loaded configuration.";
        if (scenario.observesCampaign()) return campaignHold(scenario, selection);
        if (!scenario.contact && !scenario.recon) return "This trigger has no registered test fixture driver.";
        if (selection.advanceCooldown && !scenario.contact) return "This trigger has no contact cooldown to advance.";
        if (!scenario.faction.equals(selection.faction)) return "Choose the scenario's faction, " + scenario.faction + ".";
        if ("FACTION_CONTACT".equals(scenario.trigger) && !scenario.value.equals(selection.opponent)) {
            return "This scenario requires opposing faction " + scenario.value + ".";
        }
        if (!designatedSave()) return "Live tests require a disposable save selected by -Drdp.factionTests.save.";
        SimulationRuntime runtime = core.getSimulation();
        if (runtime == null || runtime.data().getReadError() != null || runtime.data().requiresMigration()) {
            return "Faction simulation data is not ready. See /faction doctor.";
        }
        if (selection.site == null || !areas().containsKey(selection.site)) {
            return "Select a registered test site listed in the disposable save's test area file.";
        }
        SimulationData.Site site = runtime.data().getSite(selection.site);
        WorldServer world = DimensionManager.getWorld(scenario.dimension);
        if (site == null || site.bounds.dimension != scenario.dimension || world == null) return "The selected site's dimension is unavailable.";
        if (!site.owner.equals(scenario.faction) || !runtime.data().canUseSite(site.id)) return "The site is offline or belongs to another faction.";
        if (runtime.data().activeEventExecutions().stream().anyMatch(event -> site.id.equals(event.originSite))) {
            return "The selected site already has an active contact mission.";
        }
        Entity defender = selection.defender == null ? null : world.getEntityFromUuid(selection.defender);
        Entity subject = selection.subject == null ? null : world.getEntityFromUuid(selection.subject);
        if (!scenario.recon && (defender == null || units(selection, false).stream().noneMatch(entity -> entity == defender))) {
            return "Choose a loaded, enrolled defender inside the site.";
        }
        if (subject == null || units(selection, true).stream().noneMatch(entity -> entity == subject)) {
            return scenario.recon ? "Choose a loaded, enrolled hostile objective at a designated target site."
                    : "Choose a loaded opposing unit matching the scenario's contact trigger.";
        }
        if (scenario.recon) {
            SimulationData.Asset objective = runtime.activeAsset(subject);
            if (objective == null || !objective.owner.equals(selection.opponent)) {
                return "Choose the hostile faction that owns the selected recon objective.";
            }
            if (scenario.steps.stream().anyMatch(step -> step.siteOrigin)) {
                SimulationData.Site nearest = runtime.registeredSites().nearestEventSite(world, scenario.faction,
                        subject.getPositionVector());
                if (nearest == null || !nearest.id.equals(site.id)) {
                    return "Select the registered friendly site the recon scheduler will use as its launch origin.";
                }
            }
        } else if (selection.survival) {
            BlockPos entry = areas().get(site.id);
            if (site.bounds.contains(subject.getPosition())) return "Stage the opposing unit outside the site before running a survival test.";
            if (entry == null || !site.bounds.contains(entry) || !world.isBlockLoaded(entry, false)
                    || !world.isAirBlock(entry) || !world.isAirBlock(entry.up())
                    || !world.getBlockState(entry.down()).isTopSolid()
                    || !world.getCollisionBoxes(subject, subject.getEntityBoundingBox()
                            .offset(entry.getX() + 0.5 - subject.posX, entry.getY() - subject.posY,
                                    entry.getZ() + 0.5 - subject.posZ)).isEmpty()) {
                return "The configured test entry must be inside the site, loaded, clear, and on solid ground.";
            }
        } else if (!runtime.registeredSites().matchesEscalationContact(site, subject)) {
            return "The opposing unit must be inside the site for manual contact admission.";
        }
        for (TestStep step : scenario.steps) {
            String blocker = stepHold(runtime, world, site, selection, step, subject.getPosition(), scenario.recon);
            if (blocker != null) return step.id + " — " + blocker;
        }
        if (scenario.recon) return null;
        long now = tick();
        EventExecution candidate = new EventExecution(UUID.randomUUID(), scenario.id, scenario.revision, site.owner,
                scenario.dimension, subject.getPosition(), null, 0, now, now + scenario.timeout, now,
                scenario.steps.get(0).id, site.id, subject.getUniqueID());
        if (!selection.advanceCooldown && runtime.data().contactOnCooldown(candidate, scenario.cooldown)) {
            return "The site's contact cooldown is still active (" + scenario.cooldown + " ticks).";
        }
        return null;
    }

    private String campaignHold(TestScenario scenario, Selection selection) {
        if (!selection.survival || selection.advanceCooldown) return "Use the survival observation preset.";
        if (!designatedSave()) return "Select a disposable save with -Drdp.factionTests.save.";
        SimulationRuntime runtime = core.getSimulation();
        if (runtime == null || !runtime.isLoaded() || runtime.data().getReadError() != null
                || runtime.data().requiresMigration()) return "Faction simulation data is unavailable.";
        SimulationData.Site site = selection.site == null ? null : runtime.data().getSite(selection.site);
        if (site == null || !areas().containsKey(site.id) || site.bounds.dimension != scenario.dimension
                || !site.owner.equals(scenario.faction) || !runtime.data().canUseSite(site.id)) {
            return "Choose an operating, designated test site for this campaign.";
        }
        if ("WAR_FRONT".equals(scenario.trigger) && !runtime.war().isFrontOrigin(scenario.id, site)) {
            return "Enable warfare and designate the configured front's origin in the test area file.";
        }
        if ("PLAYER_INCIDENT".equals(scenario.trigger)) {
            EntityPlayerMP player = selection.subject == null ? null : server.getPlayerList().getPlayerByUUID(selection.subject);
            if (player == null || player.isSpectator() || player.capabilities.isCreativeMode
                    || player.dimension != scenario.dimension || !site.bounds.contains(player.getPosition())) {
                return "Run from a survival operator standing at the designated test site.";
            }
        }
        return null;
    }

    private static String campaignInstruction(TestScenario scenario) {
        return "WAR_FRONT".equals(scenario.trigger)
                ? "Waiting for the war director to authorize this front and dispatch a mission."
                : "Waiting for your verified player incident, warning interval, and native response.";
    }

    private String stepHold(SimulationRuntime runtime, WorldServer world, SimulationData.Site site,
                            Selection selection, TestStep step, BlockPos objective, boolean recon) {
        String provider = FactionTestCatalog.stepHold(step);
        if (provider != null) return provider;
        if (step.requiredPhase != null) {
            String[] phase = step.requiredPhase.split(":", 2);
            if (!phase[1].equals(runtime.data().civilizationPhase(phase[0]))) return "Requires progression " + step.requiredPhase + ".";
        }
        if (site.stock < step.stock) return "The site needs " + step.stock + " stock.";
        EventSpawnType type = step.action.getSpawnType();
        if ("IMPACT".equals(step.expected) && (!recon || world.playerEntities.stream().anyMatch(player ->
                player.isEntityAlive() && !player.isSpectator() && player.getDistanceSqToCenter(objective) < 32D * 32D))) {
            return "The native impact handler requires a hostile objective clear of nearby players.";
        }
        if (type == EventSpawnType.WARTECH_MLRS_DEPLOYMENT) {
            try {
                Entity launcher = runtime.registeredSites().findAssignedMlrs(world, site, step.action.getVariant(), objective);
                if (launcher == null) return "No assigned, operational " + step.action.getVariant() + " launcher at the source site.";
                if (runtime.data().eventLauncherReserved("entity/" + launcher.getUniqueID())) return "The launcher is already reserved.";
            } catch (ReflectiveOperationException | LinkageError unavailable) {
                return "The native WarTech launcher API is unavailable.";
            }
        }
        if (type == EventSpawnType.SITE_PATROL || type == EventSpawnType.SITE_TRANSPORT) {
            Entity vehicle = runtime.registeredSites().findGroundVehicle(world, site, step.action.getVariant(),
                    type == EventSpawnType.SITE_TRANSPORT);
            if (vehicle == null) return "No available enrolled " + step.action.getVariant() + " at the selected site.";
            if (selection.vehicle != null && !vehicle.getUniqueID().equals(selection.vehicle)) {
                return "The chosen vehicle does not match the site's native assignment for this step.";
            }
            if (runtime.data().eventLauncherReserved("entity/" + vehicle.getUniqueID())) return "The vehicle is already reserved.";
        } else if (step.ownedPad) {
            String variant = HbmMissileDefense.normalizeVariant(step.action.getVariant());
            BlockPos pad = HbmMissileDefense.findPad(world, site, variant);
            if (pad == null || !HbmMissileDefense.padReady(world.getTileEntity(pad), variant)) {
                return "The site needs a loaded, ready HBMCE " + variant + " pad.";
            }
        } else if (step.siteOrigin && runtime.registeredSites().eventReconOrigin(world, site) == null) {
            return "The site has no loaded native launch origin.";
        }
        return null;
    }

    List<SimulationData.Site> sites(Selection setup) {
        SimulationRuntime runtime = core.getSimulation();
        return runtime == null ? Collections.emptyList() : runtime.data().getSites().stream()
                .filter(site -> setup.faction.isEmpty() || site.owner.equals(setup.faction))
                .sorted(Comparator.comparing(site -> site.id)).collect(Collectors.toList());
    }

    List<Entity> units(Selection setup, boolean opposing) {
        SimulationRuntime runtime = core.getSimulation();
        SimulationData.Site site = runtime == null || setup.site == null ? null : runtime.data().getSite(setup.site);
        if (site == null) return Collections.emptyList();
        WorldServer world = DimensionManager.getWorld(site.bounds.dimension);
        if (world == null) return Collections.emptyList();
        TestScenario scenario = scenarios().get(setup.scenario);
        if (scenario == null || !scenario.contact && !scenario.recon) return Collections.emptyList();
        Map<UUID, BlockPos> testAreas = scenario.recon && opposing ? areas() : Collections.emptyMap();
        return world.loadedEntityList.stream().filter(entity -> entity.isEntityAlive() && !(entity instanceof EntityPlayerMP))
                .filter(entity -> {
                    SimulationData.Asset asset = runtime.activeAsset(entity);
                    if (!opposing) return asset != null && site.id.equals(asset.siteId) && site.owner.equals(asset.owner)
                            && runtime.data().getActor(asset.id) != null && site.bounds.contains(entity.getPosition())
                            && ("guard".equals(asset.role) || "infantry".equals(asset.role));
                    if (scenario.recon) {
                        SimulationData.Site target = runtime.data().findSite(scenario.dimension, entity.getPosition());
                        return asset != null && target != null && testAreas.containsKey(target.id)
                                && asset.owner.equals(target.owner) && core.areHostile(site.owner, target.owner)
                                && (setup.opponent.isEmpty() || setup.opponent.equals(target.owner));
                    }
                    if (!scenario.value.equals(runtime.registeredSites().escalationContactType(entity))) return false;
                    if (setup.survival == site.bounds.contains(entity.getPosition())) return false;
                    if (!setup.survival) return runtime.registeredSites().matchesEscalationContact(site, entity);
                    if (entity.getDistanceSqToCenter(site.bounds.min) > 262144) return false;
                    return asset == null || asset.owner.equals(setup.opponent) && core.areHostile(site.owner, asset.owner)
                            && runtime.data().getActor(asset.id) != null;
                }).sorted(Comparator.comparing(Entity::getUniqueID)).collect(Collectors.toList());
    }

    List<Entity> vehicles(Selection setup) {
        SimulationRuntime runtime = core.getSimulation();
        SimulationData.Site site = runtime == null || setup.site == null ? null : runtime.data().getSite(setup.site);
        TestScenario scenario = scenarios().get(setup.scenario);
        if (site == null || scenario == null) return Collections.emptyList();
        WorldServer world = DimensionManager.getWorld(site.bounds.dimension);
        if (world == null) return Collections.emptyList();
        return scenario.steps.stream().filter(step -> step.action.getSpawnType() == EventSpawnType.SITE_PATROL
                        || step.action.getSpawnType() == EventSpawnType.SITE_TRANSPORT)
                .map(step -> runtime.registeredSites().findGroundVehicle(world, site, step.action.getVariant(),
                        step.action.getSpawnType() == EventSpawnType.SITE_TRANSPORT))
                .filter(entity -> entity != null).distinct().collect(Collectors.toList());
    }

    private boolean designatedSave() {
        WorldServer overworld = DimensionManager.getWorld(0);
        String designated = System.getProperty("rdp.factionTests.save", "");
        if (overworld == null || designated.isEmpty()) return false;
        try {
            Path configured = Paths.get(designated);
            return configured.isAbsolute() && configured.toRealPath().equals(
                    overworld.getSaveHandler().getWorldDirectory().toPath().toRealPath());
        } catch (IOException | IllegalArgumentException unavailable) {
            return false;
        }
    }

    private Map<UUID, BlockPos> areas() {
        if (!designatedSave()) return Collections.emptyMap();
        WorldServer world = DimensionManager.getWorld(0);
        Path path = world.getSaveHandler().getWorldDirectory().toPath().resolve("rdp-faction-test-areas.properties");
        Properties rows = new Properties();
        Map<UUID, BlockPos> result = new LinkedHashMap<>();
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            rows.load(reader);
            for (String key : rows.stringPropertyNames()) {
                String[] xyz = rows.getProperty(key).trim().split("\\s*,\\s*");
                if (xyz.length != 3) return Collections.emptyMap();
                result.put(UUID.fromString(key), new BlockPos(Integer.parseInt(xyz[0]), Integer.parseInt(xyz[1]), Integer.parseInt(xyz[2])));
            }
        } catch (IOException | IllegalArgumentException unavailable) {
            return Collections.emptyMap();
        }
        return result;
    }

    public int effectiveCooldown(EventExecution event, int configured) {
        if (event.originSite == null || System.getProperty("rdp.factionTests.save", "").isEmpty()) return configured;
        History history = history();
        if (history == null || !designatedSave()) return configured;
        return history.runs.values().stream().anyMatch(run -> !run.terminal() && !run.stop && run.override > 0
                && run.scenario.equals(event.template) && event.createdAt >= run.started
                && event.createdAt < run.deadline && run.site.equals(event.originSite)
                && run.subject.equals(event.contactEntity) && (run.event == null || run.event.equals(event.id))) ? 0 : configured;
    }

    public boolean stopBeforeDispatch(EventExecution event) {
        if (System.getProperty("rdp.factionTests.save", "").isEmpty()) return false;
        History history = history();
        if (history == null || !designatedSave()) return false;
        return history.runs.values().stream().anyMatch(run -> run.stop && event.createdAt >= run.started
                && event.createdAt < run.deadline && (event.id.equals(run.event) || run.id.equals(event.source)
                || run.event == null && run.survival && run.site != null && run.subject != null
                        && run.site.equals(event.originSite)
                        && run.subject.equals(event.contactEntity)));
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent tick) {
        if (tick.phase != TickEvent.Phase.END) return;
        SimulationRuntime runtime = core.getSimulation();
        History history = history();
        if (runtime == null || history == null || !server.isServerRunning()) return;
        long now = tick();
        for (Run run : history.runs.values()) {
            if (run.terminal()) continue;
            run.elapsed = Math.max(0, now - run.started);
            if (FactionTestFlight.SCENARIO.equals(run.scenario)) {
                observeFlight(runtime, run);
                history.markDirty();
                continue;
            }
            if (FactionTestCheckpoint.SCENARIO.equals(run.scenario)) {
                observeCheckpoint(runtime, run);
                history.markDirty();
                continue;
            }
            TestScenario scenario = scenarios().get(run.scenario);
            EventExecution event = run.event == null && run.survival ? runtime.data().getEventExecutions().stream()
                    .filter(entry -> entry.createdAt >= run.started && matchesObservedEvent(runtime, run, scenario, entry))
                    .findFirst().orElse(null)
                    : run.event == null ? null : runtime.data().getEventExecution(run.event);
            if (event != null) {
                run.event = event.id;
                run.step = event.step;
                run.detail = FactionTestCatalog.readable(event.detail) + " (" + event.receipts.size()
                        + "/" + event.expectedReceipts + " native receipts)";
                if (event.phase.terminal()) {
                    String firstFailure = event.previousSteps.stream()
                            .filter(step -> !"native_outcome_verified".equals(step.outcome))
                            .map(step -> step.step).findFirst().orElse(event.step);
                    boolean passed = verifiedOutcome(event, run.scenario, run.stop);
                    String detail = !run.scenario.equals(event.template) ? "The survival scheduler chose " + event.template
                            + " instead. " + run.detail : run.detail;
                    run.finish(passed ? "PASS" : "FAIL", detail, passed ? "" : firstFailure);
                }
            }
            if (!run.terminal() && now >= run.deadline) {
                run.finish("FAIL", run.stop ? "Stopped observing after the deadline. Native effects may have finished separately."
                        : "Timed out. " + run.detail, run.step);
            }
            history.markDirty();
        }
    }

    private boolean matchesObservedEvent(SimulationRuntime runtime, Run run, TestScenario scenario, EventExecution event) {
        if (scenario != null && scenario.observesCampaign()) {
            if ("WAR_FRONT".equals(scenario.trigger)) {
                return scenario.id.equals(event.template) && run.site.equals(event.originSite)
                        && areas().containsKey(event.contactEntity);
            }
            if (!scenario.faction.equals(event.faction) || !run.subject.equals(event.player)) return false;
            PlayerIncident incident = runtime.data().getPlayerIncident(event.source);
            return incident != null && run.site.equals(incident.site) && incident.observedAt >= run.started;
        }
        return run.id.equals(event.source) || run.site != null && run.subject != null
                && run.site.equals(event.originSite) && run.subject.equals(event.contactEntity);
    }

    static boolean verifiedOutcome(EventExecution event, String scenario, boolean stopped) {
        return !stopped && scenario.equals(event.template)
                && event.phase == EventExecution.Phase.COMPLETED && "native_outcome_verified".equals(event.detail)
                && event.allReceipts()
                && event.previousSteps.stream().allMatch(step -> "native_outcome_verified".equals(step.outcome));
    }

    private void observeFlight(SimulationRuntime runtime, Run run) {
        OperationRecord operation = runtime.data().aviationRelocationForRequest(run.id);
        if (operation != null) {
            run.event = operation.id;
            if (run.stop && !operation.phase.isTerminal() && !runtime.isWritePending()) {
                runtime.cancelAviationRelocation(operation.id);
            }
            run.step = FactionTestCatalog.readable(operation.aviation.leg.name());
            run.detail = "Aircraft " + operation.aviation.aircraft + ", pilot " + operation.aviation.pilot
                    + " — " + FactionTestCatalog.readable(operation.reason);
            if (operation.phase.isTerminal()) {
                boolean passed = !run.stop && operation.phase == OperationRecord.Phase.COMPLETED
                        && operation.aviation.leg == AviationRelocation.Leg.PARKED
                        && "flight_arrival_verified".equals(operation.reason);
                run.finish(passed ? "PASS" : "FAIL", run.detail, passed ? "" : run.step);
                return;
            }
        }
        if (tick() >= run.deadline) run.finish("FAIL", "Flight rehearsal timed out. " + run.detail, run.step);
    }

    private void observeCheckpoint(SimulationRuntime runtime, Run run) {
        CheckpointRecord record = runtime.data().getCheckpoint(run.site);
        if (record != null && record.encounterId().equals(run.event)) {
            if (run.stop && !record.phase.terminal() && !runtime.isWritePending()) runtime.interruptTestCheckpoint(record);
            String last = run.step;
            run.step = FactionTestCatalog.readable(record.phase.name());
            run.detail = FactionTestCatalog.readable(record.reason);
            if (record.phase.terminal()) {
                boolean passed = !run.stop && record.phase == CheckpointRecord.Phase.COMPLETE
                        && record.handover != null && record.commissioned && "observed_supply_handover".equals(record.reason);
                run.finish(passed ? "PASS" : "FAIL", run.detail, passed ? "" : last);
                return;
            }
        }
        if (tick() >= run.deadline) run.finish("FAIL", "Frontline rehearsal timed out. " + run.detail, run.step);
    }

    public String stop(ICommandSender sender, String id) throws CommandException {
        requirePermission(sender);
        Run run = find(id);
        if (run.terminal() || run.stop) return run.summary();
        run.stop = true;
        SimulationRuntime runtime = core.getSimulation();
        if (FactionTestCheckpoint.SCENARIO.equals(run.scenario) && runtime != null) {
            run.detail = "Stop requested. Waiting for the director to release the squad assignments.";
        } else if (FactionTestFlight.SCENARIO.equals(run.scenario) && runtime != null) {
            OperationRecord operation = runtime.data().aviationRelocationForRequest(run.id);
            if (operation != null) runtime.cancelAviationRelocation(operation.id);
            run.detail = "Stop requested. Watching for the native flight order to close.";
        } else if (run.event != null && (runtime == null || !runtime.isWritePending())
                && core.getEventScheduler().withdrawTestContact(run.event)) {
            run.finish("FAIL", "Stopped before scheduler admission.", "Contact admission");
        } else if (run.event != null && runtime != null) {
            EventExecution event = runtime.data().getEventExecution(run.event);
            if (event != null && event.phase == EventExecution.Phase.QUEUED) {
                runtime.submit(() -> runtime.data().reviseEvent(event,
                        event.close(EventExecution.Phase.CANCELLED, "operator_stopped_test", tick())));
            }
            run.detail = "Stop requested. Tracking any native work that may already have started.";
        } else {
            run.detail = "Stop requested. Watching for survival work already accepted by the scheduler.";
        }
        history().markDirty();
        return run.summary();
    }

    public List<String> runIds(boolean activeOnly) {
        History history = history();
        if (history == null) return Collections.emptyList();
        return history.runs.values().stream().filter(run -> !activeOnly || !run.terminal())
                .map(run -> run.id.toString()).collect(Collectors.toList());
    }

    public List<String> results(ICommandSender sender, String id, boolean activeOnly) throws CommandException {
        requirePermission(sender);
        if (id != null) return Collections.singletonList(find(id).summary());
        History history = history();
        if (history == null) return Collections.singletonList("The test result store is unavailable.");
        List<String> rows = history.runs.values().stream().filter(run -> activeOnly != run.terminal())
                .map(Run::summary).collect(Collectors.toList());
        Collections.reverse(rows);
        if (rows.isEmpty()) rows.add(activeOnly ? "No active test runs." : "No previous test results.");
        return rows;
    }

    private Run find(String id) throws CommandException {
        try {
            History history = history();
            Run run = history == null ? null : history.runs.get(UUID.fromString(id));
            if (run != null) return run;
        } catch (IllegalArgumentException invalid) {
            throw new CommandException("Expected the run ID from /faction test results.");
        }
        throw new CommandException("Unknown test run. Use /faction test results or the Active Runs tab.");
    }

    private long tick() {
        WorldServer world = DimensionManager.getWorld(0);
        return world == null ? 0L : world.getTotalWorldTime();
    }

    private History history() {
        WorldServer world = DimensionManager.getWorld(0);
        if (world == null || world.getMinecraftServer() != server) return null;
        History history = (History) world.getMapStorage().getOrLoadData(History.class, HISTORY);
        if (history == null) {
            history = new History(HISTORY);
            world.getMapStorage().setData(HISTORY, history);
        }
        return history;
    }

    static final class Selection {
        String scenario = "", faction = "", opponent = "";
        UUID site, defender, subject, vehicle;
        boolean survival, advanceCooldown;

        Selection() {}

        Selection(Selection original) {
            scenario = original.scenario;
            faction = original.faction;
            opponent = original.opponent;
            site = original.site;
            defender = original.defender;
            subject = original.subject;
            vehicle = original.vehicle;
            survival = original.survival;
            advanceCooldown = original.advanceCooldown;
        }
    }

    private static final class Run {
        final UUID id, site, subject;
        final String scenario, preset;
        final long started, deadline;
        final boolean survival;
        final int override;
        boolean stop;
        long elapsed;
        UUID event;
        String status = "RUNNING", step = "Contact admission", detail = "Waiting for the scheduler.";

        Run(TestScenario scenario, Selection setup, String preset, long now) {
            this(scenario.id, preset, now, scenario.timeout + 200, setup.site, setup.subject,
                    setup.survival, setup.advanceCooldown ? scenario.cooldown : 0);
        }

        Run(String scenario, String preset, long now, int timeout, UUID site, UUID subject,
            boolean survival, int override) {
            id = UUID.randomUUID();
            this.scenario = scenario;
            this.preset = preset;
            started = now;
            deadline = now + timeout;
            this.site = site;
            this.subject = subject;
            this.survival = survival;
            this.override = override;
        }

        Run(NBTTagCompound nbt) {
            id = nbt.getUniqueId("Run");
            scenario = nbt.getString("Scenario");
            preset = nbt.getString("Preset");
            started = nbt.getLong("Started");
            deadline = nbt.getLong("Deadline");
            site = nbt.hasUniqueId("Site") ? nbt.getUniqueId("Site") : null;
            subject = nbt.hasUniqueId("Subject") ? nbt.getUniqueId("Subject") : null;
            event = nbt.hasUniqueId("Event") ? nbt.getUniqueId("Event") : null;
            survival = nbt.getBoolean("Survival");
            stop = nbt.getBoolean("Stop");
            elapsed = nbt.getLong("Elapsed");
            override = nbt.getInteger("Override");
            status = nbt.getString("Status");
            step = nbt.getString("Step");
            detail = nbt.getString("Detail");
        }

        NBTTagCompound write() {
            NBTTagCompound nbt = new NBTTagCompound();
            nbt.setUniqueId("Run", id);
            nbt.setString("Scenario", scenario);
            nbt.setString("Preset", preset);
            nbt.setLong("Started", started);
            nbt.setLong("Deadline", deadline);
            if (site != null) nbt.setUniqueId("Site", site);
            if (subject != null) nbt.setUniqueId("Subject", subject);
            if (event != null) nbt.setUniqueId("Event", event);
            nbt.setBoolean("Survival", survival);
            nbt.setBoolean("Stop", stop);
            nbt.setLong("Elapsed", elapsed);
            nbt.setInteger("Override", override);
            nbt.setString("Status", status);
            nbt.setString("Step", step);
            nbt.setString("Detail", detail);
            return nbt;
        }

        boolean terminal() { return !"RUNNING".equals(status); }

        void finish(String result, String outcome, String failed) {
            status = result;
            detail = outcome == null ? "The server rejected the operation without a reason." : outcome;
            step = failed;
        }

        String summary() {
            return status + " " + id + " — " + scenario + " / " + preset + " (" + (survival ? "survival" : "manual") + ")"
                    + (step.isEmpty() ? "" : (terminal() ? ". First unmet step: " : ". Current step: ") + step)
                + ". " + detail + (override == 0 ? "" : (detail.endsWith(".") ? " " : ". ")
                        + "Contact cooldown override " + override + " → 0 ticks")
                    + (override == 0 && detail.endsWith(".") ? " " : ". ") + "Elapsed " + elapsed + " ticks"
                    + (event == null ? "" : ". Native event " + event);
        }
    }

    public static final class History extends WorldSavedData {
        private final Map<UUID, Run> runs = new LinkedHashMap<>();

        public History(String name) { super(name); }

        void add(Run run) {
            runs.put(run.id, run);
            if (runs.size() > 256) runs.values().stream().filter(Run::terminal).findFirst().ifPresent(old -> runs.remove(old.id));
            markDirty();
        }

        @Override
        public void readFromNBT(NBTTagCompound nbt) {
            NBTTagList rows = nbt.getTagList("Runs", 10);
            for (int i = 0; i < rows.tagCount(); i++) {
                Run run = new Run(rows.getCompoundTagAt(i));
                if (!run.terminal() && (run.site == null || run.subject == null
                        && !FactionTestFlight.SCENARIO.equals(run.scenario)
                        && !FactionTestCheckpoint.SCENARIO.equals(run.scenario))) continue;
                runs.put(run.id, run);
            }
        }

        @Override
        public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
            NBTTagList rows = new NBTTagList();
            runs.values().forEach(run -> rows.appendTag(run.write()));
            nbt.setTag("Runs", rows);
            return nbt;
        }
    }
}
