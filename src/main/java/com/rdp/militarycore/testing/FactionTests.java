package com.rdp.militarycore.testing;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.event.EventSpawnType;
import com.rdp.militarycore.event.JsonEventScheduler;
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
            "frontline", "aviation", "manual", "quick", "survival", "survival-advance-cooldown"));
    private final FactionCore core;
    private final MinecraftServer server;
    private final Map<UUID, Selection> drafts = new LinkedHashMap<>();
    private final Map<UUID, Map<String, Selection>> selections = new LinkedHashMap<>();
    private final TestTelemetry telemetry = new TestTelemetry();
    private int observationTick;
    private History loadedHistory;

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

    /** Explicitly binds this save, never whichever save happens to be newest on disk. */
    public String bindCampaign(EntityPlayerMP player) throws CommandException {
        requirePermission(player);
        if (!player.isCreative()) throw new CommandException("Select the creative campaign world while in creative mode.");
        History history = history();
        if (history == null) throw new CommandException("The campaign store is unavailable.");
        history.campaign = true;
        history.boundBy = player.getUniqueID();
        history.markDirty();
        history.flush();
        return "Creative campaign enabled for this save. Captures, spending, damage and diplomacy persist.";
    }

    public String designateHere(EntityPlayerMP player) throws CommandException {
        requirePermission(player);
        History history = history();
        SimulationRuntime runtime = core.getSimulation();
        if (history == null || !history.campaign || runtime == null || !runtime.isLoaded()) {
            throw new CommandException("Start a Quick mission, or use /faction test bind confirm in creative mode.");
        }
        SimulationData.Site site = runtime.data().findSite(player.dimension, player.getPosition());
        if (site == null) throw new CommandException("Stand inside a registered faction site first.");
        if (!runtime.data().canUseSite(site.id)) throw new CommandException("This site is not operational.");
        history.areas.put(site.id, player.getPosition());
        history.markDirty();
        history.flush();
        return "Designated " + site.archetype + " at your position. Campaign effects at this site persist.";
    }

    public List<String> overview(ICommandSender sender) throws CommandException {
        requirePermission(sender);
        History history = history();
        SimulationRuntime runtime = core.getSimulation();
        return Arrays.asList("Campaign: " + (history != null && history.campaign ? "PERSISTENT" : "not enabled")
                        + "\nSave: " + (DimensionManager.getWorld(0) == null ? "unavailable"
                            : DimensionManager.getWorld(0).getSaveHandler().getWorldDirectory().getName())
                        + "\nDesignated sites: " + areas().size() + "\nActive runs: " + runIds(true).size()
                        + "\nLoaded factions: " + factions().size() + "\nLinked scenarios: " + scenarios().size()
                        + "\nSimulation: " + (runtime != null && runtime.isLoaded() ? "loaded" : "unavailable")
                        + "\nTest journal: " + (history == null ? "unavailable" : history.storageError.isEmpty() ? "ready" : history.storageError),
                "Persistent effects\nCompleted captures, spending, damage and diplomacy remain after Stop."
                        + "\nUse Quick for automatic setup. Advanced fixtures can use test bind and test designate."
                        + "\nA listed capability is not proof of native operation.");
    }

    public List<String> performance(ICommandSender sender) throws CommandException {
        requirePermission(sender);
        return Arrays.asList(telemetry.describe(),
                "Workload targets (not measured capacity)\nSmall: 2 factions / 8 sites / 32 actors / 2 operations"
                + "\nMedium: 4 / 16 / 128 / 4\nLarge: 8 / 32 / 256 / 8"
                + "\nAdmission ceiling: 8 active tests. Existing gameplay continues when new tests pause.");
    }

    public List<String> inspectHere(EntityPlayerMP player) throws CommandException {
        requirePermission(player);
        SimulationRuntime runtime = core.getSimulation();
        if (runtime == null || !runtime.isLoaded()) return Collections.singletonList("Simulation unavailable.");
        SimulationData.Site site = runtime.data().findSite(player.dimension, player.getPosition());
        if (site == null) return Collections.singletonList("Stand inside a registered site to inspect its live readiness.");
        List<String> result = new ArrayList<>();
        result.add("Site " + site.id + "\n" + site.archetype + " / " + site.owner + "\nStock: " + site.stock
                + "\nDimension: " + site.bounds.dimension + "\nBounds: " + site.bounds.min + " to " + site.bounds.max);
        result.addAll(runtime.siteReadiness(site.id));
        runtime.data().getAssets().stream().filter(asset -> site.id.equals(asset.siteId)).limit(32).forEach(asset -> {
            WorldServer world = DimensionManager.getWorld(asset.dimension);
            Entity entity = world == null ? null : world.getEntityFromUuid(asset.id);
            result.add("Asset " + asset.id + "\nOwner: " + asset.owner + "\nRole: " + asset.role
                    + "\nAdmission: " + asset.status + "\nNative entity: "
                    + (entity == null ? "UNLOADED / UNKNOWN" : entity.isDead ? "DEAD" : entity.getName()));
        });
        return result;
    }

    public List<String> check(ICommandSender sender) throws CommandException {
        requirePermission(sender);
        List<String> rows = new ArrayList<>();
        SimulationRuntime runtime = core.getSimulation();
        if (runtime == null || !runtime.isLoaded()) return Collections.singletonList("BLOCKED simulation is not loaded.");
        rows.add(runtime.data().getReadError() == null ? "Military store ready / migration=" + runtime.data().requiresMigration()
                : "BLOCKED " + runtime.data().getReadError());
        rows.add(runtime.placementHealth());
        if (sender instanceof EntityPlayerMP) {
            EntityPlayerMP player = (EntityPlayerMP) sender;
            rows.addAll(runtime.registeredSites().inspectAssignments(player.getServerWorld(), player.getPosition()));
            rows.addAll(inspectHere(player));
        } else rows.add("Run /faction check as a player at the structure to inspect its assignment receipt.");
        return rows;
    }

    public String rescan(EntityPlayerMP player) throws CommandException {
        requirePermission(player);
        SimulationRuntime runtime = core.getSimulation();
        if (runtime == null || !runtime.isLoaded()) throw new CommandException("Simulation is not loaded.");
        runtime.registeredSites().rescanAssignments(player.getServerWorld(), player.getPosition());
        return "Queued nearby loaded chunks and saved Techguns receipts. Refresh Sites to see assignment results.";
    }

    /** Explicit Run is the only action that enables persistent tests in this creative save. */
    public String quick(EntityPlayerMP player, String id) throws CommandException {
        requirePermission(player);
        if (!player.isCreative()) throw new CommandException("Use creative mode for quick tests.");
        SimulationRuntime runtime = core.getSimulation();
        if (runtime == null || !runtime.isLoaded() || runtime.data().requiresMigration()
                || runtime.data().getReadError() != null) throw new CommandException("Simulation store is not ready. Open Sites or use /faction check.");
        if (QuickCombatTest.ID.equals(id)) {
            if (!telemetry.permitsAdmission() || runIds(true).size() >= 8) throw new CommandException("Test admission is busy. Stop or finish an active run.");
            History history = history();
            if (history == null) throw new CommandException("Test history is unavailable.");
            history.flush();
            Run run = new Run(id, "quick", tick(), 1200, null, null, false, 0);
            run.operator = player.getUniqueID();
            history.add(run);
            try {
                QuickCombatTest.start(core, player, run).whenComplete((ignored, failure) -> {
                    if (failure != null) {
                        run.finish("BLOCKED", "Native setup failed " + failure.getMessage(), run.step);
                        QuickCombatTest.cleanup(run);
                    }
                    history.markDirty();
                });
            } catch (RuntimeException failure) {
                run.finish("BLOCKED", failure.getMessage(), "Quick setup");
                QuickCombatTest.cleanup(run);
            }
            history.markDirty();
            history.flush();
            return run.summary();
        }
        TestScenario scenario = scenario(id);
        if (scenario.dimension != player.dimension) throw new CommandException("This scenario requires dimension " + scenario.dimension);
        bindCampaign(player);
        History history = history();
        // Automatically discover loaded local sites. Never load distant chunks or edit fixture files.
        runtime.data().getSites().stream().filter(site -> site.bounds.dimension == player.dimension
                && runtime.data().canUseSite(site.id) && site.bounds.min.distanceSq(player.getPosition()) <= 262144
                && player.world.isBlockLoaded(site.bounds.min, false)).forEach(site -> {
                    BlockPos entry = site.bounds.contains(player.getPosition()) ? player.getPosition() : site.bounds.min;
                    history.areas.putIfAbsent(site.id, entry);
                });
        history.markDirty();
        history.flush();
        return run(player, id, scenario.observesCampaign() ? "survival" : "quick");
    }

    Map<String, String> campaignActivity(ICommandSender sender) throws CommandException {
        requirePermission(sender);
        Map<String, String> result = new LinkedHashMap<>();
        SimulationRuntime runtime = core.getSimulation();
        if (runtime == null || !runtime.isLoaded()) return result;
        runtime.data().getOperations().stream().filter(operation -> !operation.phase.isTerminal()).limit(64).forEach(operation ->
                result.put("operation:" + operation.id, "Operation " + operation.id + "\n" + operation.sourceOwner + " / "
                        + operation.template + "\nPhase: " + operation.phase + "\nReason: " + operation.reason
                        + "\nSite: " + operation.site + "\nSource: " + operation.sourceId + "\nRevision: " + operation.revision
                        + "\nDeadline: " + operation.deadline + "\n" + (operation.aviation == null ? ""
                            : "Aircraft: " + operation.aviation.aircraft + "\nPilot: " + operation.aviation.pilot
                                + "\nNative leg: " + operation.aviation.leg)
                        + "\nProduction observation; use its owning controller for cancellation."));
        runtime.data().getEventExecutions().stream().filter(event -> !event.phase.terminal()).limit(64).forEach(event ->
                result.put("event:" + event.id, "Native event " + event.id + "\nFaction: " + event.faction
                        + "\nTemplate: " + event.template + "\nPhase: " + event.phase + "\nStep: " + event.step
                        + "\nReason: " + event.detail + "\nSource: " + event.source
                        + "\nReceipts: " + event.receipts.size() + "/" + event.expectedReceipts
                        + "\nProduction observation; listing is not an outcome assertion."));
        return result;
    }

    Map<String, TestScenario> scenarios() {
        return core.getEventScheduler().linkedTestScenarios();
    }

    public List<String> scenarioIds() {
        List<String> ids = quickScenarioIds();
        ids.add(FactionTestFlight.SCENARIO);
        ids.add(FactionTestCheckpoint.SCENARIO);
        return ids;
    }

    public List<String> quickScenarioIds() {
        List<String> ids = new ArrayList<>(scenarios().keySet());
        ids.add(QuickCombatTest.ID);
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
        result.add("Use /faction test for Quick tests, or /faction test quick quick-native-combat for a self-contained native smoke test.");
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
        List<SimulationData.Site> candidates = sites(selection);
        if ("quick".equals(preset) && sender instanceof EntityPlayerMP) {
            EntityPlayerMP player = (EntityPlayerMP) sender;
            candidates = candidates.stream().filter(site -> site.bounds.dimension == player.dimension
                    && site.bounds.min.distanceSq(player.getPosition()) <= 262144)
                    .sorted(Comparator.comparingDouble(site -> site.bounds.min.distanceSq(player.getPosition())))
                    .collect(Collectors.toList());
        }
        for (SimulationData.Site site : candidates) {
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
        if (QuickCombatTest.ID.equals(id)) {
            if (!"quick".equals(preset)) throw new CommandException("Use the quick preset for native combat.");
            return Arrays.asList("Automatic native gunfire smoke test. Creative operator and clear loaded ground required.",
                    "Creates two 5-by-5 faction sites and two enrolled soldiers, stages a contact, and drives a native gun burst. "
                            + "Verifies attributed damage. Actors are removed, sites and combat effects persist. AI selection is not asserted.",
                    "/faction test quick " + id);
        }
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
        if (QuickCombatTest.ID.equals(id)) {
            if (!"quick".equals(preset) || !(sender instanceof EntityPlayerMP))
                throw new CommandException("Run native combat as a creative player with the quick preset.");
            return quick((EntityPlayerMP)sender,id);
        }
        if (!telemetry.permitsAdmission()) throw new CommandException("New tests paused: server tick p95 exceeds 50 ms.");
        if (runIds(true).size() >= 8) throw new CommandException("Eight tests are already active. Stop or finish a run first.");
        if (FactionTestFlight.SCENARIO.equals(id)) return runFlight(sender, preset);
        if (FactionTestCheckpoint.SCENARIO.equals(id)) return runCheckpoint(sender, preset);
        TestScenario scenario = scenario(id);
        Selection selection = selection(sender, scenario, preset);
        History history = history();
        if (history == null) throw new CommandException("The test result store is unavailable.");
        if (history.runs.values().stream().anyMatch(run -> run.needsAttention() && selection.site != null && selection.site.equals(run.site))) {
            throw new CommandException("This area already has an active test.");
        }
        Run run = scenario.observesCampaign() ? new Run(scenario.id, preset, tick(), scenario.timeout + 72000,
                selection.site, selection.subject, true, 0) : new Run(scenario, selection, preset, tick());
        run.operator = sender instanceof EntityPlayerMP ? ((EntityPlayerMP) sender).getUniqueID() : null;
        run.revision = scenario.revision;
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

    private String runCheckpoint(ICommandSender sender, String preset) throws CommandException {
        checkCheckpointPreset(preset);
        History history = history();
        if (history == null) throw new CommandException("The test result store is unavailable.");
        FactionTestCheckpoint checkpoint;
        try {
            checkpoint = checkpointFixture();
        } catch (IllegalArgumentException | IllegalStateException blocked) {
            Run run = new Run(FactionTestCheckpoint.SCENARIO, preset, tick(), 24200, null, null, true, 0);
            run.operator = sender instanceof EntityPlayerMP ? ((EntityPlayerMP) sender).getUniqueID() : null;
            run.finish("BLOCKED", blocked.getMessage(), "Frontline setup");
            history.add(run);
            return run.summary();
        }
        if (history.runs.values().stream().anyMatch(run -> run.needsAttention() && checkpoint.site().equals(run.site))) {
            throw new CommandException("This area already has an active test.");
        }
        Run run = new Run(FactionTestCheckpoint.SCENARIO, preset, tick(), 24200, checkpoint.site(), null, true, 0);
        run.operator = sender instanceof EntityPlayerMP ? ((EntityPlayerMP) sender).getUniqueID() : null;
        run.step = "Squad staging";
        run.detail = checkpoint.description();
        run.event = checkpoint.encounter();
        history.add(run);
        checkpoint.run(core.getSimulation()).whenComplete((staged, error) -> server.addScheduledTask(() -> {
            if (error != null || !Boolean.TRUE.equals(staged)) {
                run.finish("FAIL", error == null ? "The director declined the staged checkpoint." : error.getMessage(),
                        "Checkpoint staging");
            }
            history.markDirty();
        }));
        return run.summary();
    }

    private Path fixtureWorld() {
        if (!designatedSave()) throw new IllegalArgumentException("Start a Quick mission or use /faction test bind confirm first.");
        SimulationRuntime runtime = core.getSimulation();
        if (runtime == null || runtime.data().getReadError() != null || runtime.data().requiresMigration()) {
            throw new IllegalArgumentException("Faction simulation data is not ready. See /faction check.");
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

    private String runFlight(ICommandSender sender, String preset) throws CommandException {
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
            run.operator = sender instanceof EntityPlayerMP ? ((EntityPlayerMP) sender).getUniqueID() : null;
            run.finish("BLOCKED", blocked.getMessage(), "Flight setup");
            history.add(run);
            return run.summary();
        }
        UUID site = flight.origin(core.getSimulation());
        if (history.runs.values().stream().anyMatch(run -> run.needsAttention() && site.equals(run.site))) {
            throw new CommandException("This area already has an active test.");
        }
        Run run = new Run(FactionTestFlight.SCENARIO, preset, tick(), 5000, site, null, false, 0);
        run.operator = sender instanceof EntityPlayerMP ? ((EntityPlayerMP) sender).getUniqueID() : null;
        run.step = "Aircraft and crew";
        run.detail = preview;
        history.add(run);
        flight.run(core.getSimulation(), run.id).whenComplete((operation, error) -> server.addScheduledTask(() -> {
            if (error != null) run.finish("FAIL", error.getMessage(), "Flight reservation");
            else run.event = operation.id;
            history.markDirty();
        }));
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
        if (!designatedSave()) return "Use a Quick mission for automatic setup, or /faction test bind confirm for an advanced fixture.";
        SimulationRuntime runtime = core.getSimulation();
        if (runtime == null || runtime.data().getReadError() != null || runtime.data().requiresMigration()) {
            return "Faction simulation data is not ready. See /faction check.";
        }
        if (selection.site == null || !areas().containsKey(selection.site)) {
            return "Use Quick to discover nearby sites, or stand in the site and use /faction test designate confirm.";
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
        if (!designatedSave()) return "Start from Quick or use /faction test bind confirm first.";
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
        History history = history();
        if (history != null && !history.storageError.isEmpty()) return false;
        if (overworld != null && history != null && history.campaign) return true;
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
        History history = history();
        if (history != null) result.putAll(history.areas);
        if (!Files.isRegularFile(path)) return result;
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            rows.load(reader);
            for (String key : rows.stringPropertyNames()) {
                String[] xyz = rows.getProperty(key).trim().split("\\s*,\\s*");
                if (xyz.length != 3) return history == null ? Collections.emptyMap() : new LinkedHashMap<>(history.areas);
                result.put(UUID.fromString(key), new BlockPos(Integer.parseInt(xyz[0]), Integer.parseInt(xyz[1]), Integer.parseInt(xyz[2])));
            }
        } catch (IOException | IllegalArgumentException unavailable) {
            return history == null ? Collections.emptyMap() : new LinkedHashMap<>(history.areas);
        }
        if (history != null) result.putAll(history.areas);
        return result;
    }

    public int effectiveCooldown(EventExecution event, int configured) {
        if (event.originSite == null) return configured;
        History history = history();
        if (history == null || !designatedSave()) return configured;
        return history.runs.values().stream().anyMatch(run -> !run.terminal() && !run.stop && run.override > 0
                && run.scenario.equals(event.template) && event.createdAt >= run.started
                && event.createdAt < run.deadline && run.site.equals(event.originSite)
                && run.subject.equals(event.contactEntity) && (run.event == null || run.event.equals(event.id))) ? 0 : configured;
    }

    public boolean stopBeforeDispatch(EventExecution event) {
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
        if (tick.phase == TickEvent.Phase.START) {
            return;
        }
        long observerStarted = System.nanoTime();
        // Native directors still tick normally; the observer uses a bounded 5 Hz cadence.
        if (++observationTick % 4 != 0) {
            telemetry.record(previousServerTick(), 0);
            return;
        }
        SimulationRuntime runtime = core.getSimulation();
        History history = history();
        if (runtime == null || history == null || !server.isServerRunning()) return;
        long now = tick();
        for (Run run : history.runs.values()) {
            if (run.terminal()) {
                if (QuickCombatTest.ID.equals(run.scenario)) QuickCombatTest.cleanup(run);
                continue;
            }
            run.elapsed = Math.max(0, now - run.started);
            if (QuickCombatTest.ID.equals(run.scenario)) {
                QuickCombatTest.stageContact(runtime, run);
                if (run.stop) run.finish("CANCELLED", "Stopped. Test actors removed. Test sites persist.", "");
                else if (run.fixtureVictim != null) {
                    WorldServer world = DimensionManager.getWorld(run.fixtureDimension);
                    Entity entity = world == null ? null : world.getEntityFromUuid(run.fixtureVictim);
                    if (entity instanceof net.minecraft.entity.EntityLivingBase
                            && ((net.minecraft.entity.EntityLivingBase) entity).getHealth() < run.fixtureHealth) {
                        run.finish("PASS", "Observed attributed native combat damage between the enrolled test soldiers.", "");
                    }
                }
                if (!run.terminal() && now >= run.deadline) run.finish("FAIL", "No verified native damage within 60 seconds.", run.step);
                if (run.terminal()) QuickCombatTest.cleanup(run);
                if (run.observe(now)) history.markDirty();
                continue;
            }
            if (FactionTestFlight.SCENARIO.equals(run.scenario)) {
                observeFlight(runtime, run);
                if (run.observe(now)) history.markDirty();
                continue;
            }
            if (FactionTestCheckpoint.SCENARIO.equals(run.scenario)) {
                observeCheckpoint(runtime, run);
                if (run.observe(now)) history.markDirty();
                continue;
            }
            TestScenario scenario = scenarios().get(run.scenario);
            EventExecution event = run.event == null ? runtime.data().getEventExecutions().stream()
                    .filter(entry -> entry.createdAt >= run.started && (run.id.equals(entry.source)
                            || run.survival && matchesObservedEvent(runtime, run, scenario, entry)))
                    .findFirst().orElse(null)
                    : runtime.data().getEventExecution(run.event);
            if (event != null) {
                run.event = event.id;
                if (run.stop && !event.phase.terminal()) requestNativeStop(run, event);
                run.nativeEvidence = "Execution " + event.id + "\nRevision " + event.revision + "\nStep " + event.step
                        + "\nNative receipts " + event.receipts + "\n" + event.previousSteps.stream()
                            .map(receipt -> receipt.step + " / " + receipt.outcome + " / " + receipt.nativeReceipts)
                            .collect(Collectors.joining("\n"));
                run.step = event.step;
                run.detail = FactionTestCatalog.readable(event.detail) + " (" + event.receipts.size()
                        + "/" + event.expectedReceipts + " native receipts)";
                if (event.phase.terminal()) {
                    String firstFailure = event.previousSteps.stream()
                            .filter(step -> !"native_outcome_verified".equals(step.outcome))
                            .map(step -> step.step).findFirst().orElse(event.step);
                    boolean passed = verifiedOutcome(event, run.scenario, run.stop)
                            && (run.revision.isEmpty() || run.revision.equals(event.revision));
                    String detail = !run.scenario.equals(event.template) ? "The survival scheduler chose " + event.template
                            + " instead. " + run.detail : run.detail;
                    if (!run.revision.isEmpty() && !run.revision.equals(event.revision)) {
                        detail = "The native execution used a different configuration revision. " + detail;
                    }
                    run.finish(event.phase == EventExecution.Phase.RECONCILE_NEEDED ? "RECONCILIATION_REQUIRED"
                            : run.stop ? "CANCELLED" : passed ? "PASS" : "FAIL", detail, passed ? "" : firstFailure);
                }
            }
            if (!run.terminal() && now >= run.deadline) {
                run.finish(run.stop || run.event != null || !run.survival ? "RECONCILIATION_REQUIRED" : "FAIL", run.stop ? "Stop deadline reached. Native effects may remain active."
                        : "Timed out. " + run.detail, run.step);
            }
            if (run.observe(now)) history.markDirty();
        }
        try { history.flush(); }
        catch (CommandException failure) { /* Stored in History and shown on Overview; new admissions fail closed. */ }
        long finished = System.nanoTime();
        telemetry.record(previousServerTick(), finished - observerStarted);
    }

    @SubscribeEvent(priority = net.minecraftforge.fml.common.eventhandler.EventPriority.LOWEST)
    public void quickCombatDamage(net.minecraftforge.event.entity.living.LivingDamageEvent event) {
        if (loadedHistory == null || event.getAmount() <= 0 || event.getEntityLiving().world.isRemote) return;
        Entity source = event.getSource().getTrueSource();
        if (source == null || core.getSimulation() == null || !core.getSimulation().belongsToServer(source.world)) return;
        for (Run run : loadedHistory.runs.values()) {
            UUID victim = event.getEntityLiving().getUniqueID(), attacker = source.getUniqueID();
            if (run.acceptsFixtureDamage(attacker, victim)) {
                run.fixtureVictim = victim;
                run.fixtureHealth = event.getEntityLiving().getHealth();
                run.nativeEvidence = "Damage source " + attacker + " -> " + victim + " / amount " + event.getAmount();
                loadedHistory.markDirty();
            }
        }
    }

    @SubscribeEvent(priority = net.minecraftforge.fml.common.eventhandler.EventPriority.LOWEST)
    public void quickCombatDeath(net.minecraftforge.event.entity.living.LivingDeathEvent event) {
        if (loadedHistory == null || core.getSimulation() == null
                || !core.getSimulation().belongsToServer(event.getEntityLiving().world)) return;
        Entity source = event.getSource().getTrueSource();
        if (source == null) return;
        for (Run run : loadedHistory.runs.values()) {
            if (run.acceptsFixtureDamage(source.getUniqueID(),event.getEntityLiving().getUniqueID())) {
                run.nativeEvidence = "Native lethal damage " + source.getUniqueID() + " -> " + event.getEntityLiving().getUniqueID();
                run.finish("PASS", "Observed attributed native combat damage, including a lethal hit.", "");
                loadedHistory.markDirty();
            }
        }
    }

    @SubscribeEvent
    public void quickActorLoaded(net.minecraftforge.event.entity.EntityJoinWorldEvent event) {
        if (event.getWorld().isRemote || loadedHistory == null
                || !event.getEntity().getEntityData().getBoolean("RdpQuickTestActor")) return;
        for (Run run : loadedHistory.runs.values()) {
            if (run.terminal() && Arrays.asList(run.fixtureActors).contains(event.getEntity().getUniqueID())) {
                event.setCanceled(true);
                event.getEntity().setDead();
                return;
            }
        }
    }

    private long previousServerTick() {
        return server.tickTimeArray[Math.floorMod(server.getTickCounter() - 1, server.tickTimeArray.length)];
    }

    public void close() {
        if (loadedHistory == null) return;
        for (Run run : loadedHistory.runs.values()) {
            if (!run.terminal()) run.elapsed = Math.max(run.elapsed, tick() - run.started);
            if (QuickCombatTest.ID.equals(run.scenario)) {
                if (!run.terminal()) run.finish("CANCELLED", "Server stopped during the quick test.", run.step);
                QuickCombatTest.cleanup(run);
            }
            run.observe(tick());
        }
        loadedHistory.markDirty();
        try { loadedHistory.flush(); }
        catch (CommandException failure) {
            org.apache.logging.log4j.LogManager.getLogger("rdp_faction_tests").error("Cannot flush test journal: {}", failure.getMessage());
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
            run.nativeEvidence = "Operation " + operation.id + "\nRevision " + operation.revision
                    + "\nPhase " + operation.phase + "\nReason " + operation.reason + "\nAircraft " + operation.aviation.aircraft
                    + "\nPilot " + operation.aviation.pilot + "\nLeg " + operation.aviation.leg;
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
                run.finish(run.stop ? "CANCELLED" : passed ? "PASS" : "FAIL", run.detail, passed ? "" : run.step);
                return;
            }
        }
        if (tick() >= run.deadline) run.finish("RECONCILIATION_REQUIRED", "Flight rehearsal timed out. " + run.detail, run.step);
    }

    private void observeCheckpoint(SimulationRuntime runtime, Run run) {
        CheckpointRecord record = runtime.data().getCheckpoint(run.site);
        if (record != null && record.encounterId().equals(run.event)) {
            run.nativeEvidence = "Encounter " + record.encounterId() + "\nPhase " + record.phase
                    + "\nReason " + record.reason + "\nCommissioned " + record.commissioned
                    + "\nSupply handover " + record.handover;
            if (run.stop && !record.phase.terminal() && !runtime.isWritePending()) runtime.interruptTestCheckpoint(record);
            String last = run.step;
            run.step = FactionTestCatalog.readable(record.phase.name());
            run.detail = FactionTestCatalog.readable(record.reason);
            if (record.phase.terminal()) {
                boolean passed = !run.stop && record.phase == CheckpointRecord.Phase.COMPLETE
                        && record.handover != null && record.commissioned && "observed_supply_handover".equals(record.reason);
                run.finish(run.stop ? "CANCELLED" : passed ? "PASS" : "FAIL", run.detail, passed ? "" : last);
                return;
            }
        }
        if (tick() >= run.deadline) run.finish("RECONCILIATION_REQUIRED", "Frontline rehearsal timed out. " + run.detail, run.step);
    }

    public String stop(ICommandSender sender, String id) throws CommandException {
        requirePermission(sender);
        Run run = find(id);
        if (run.terminal() || run.stop) return run.summary();
        run.stop = true;
        run.status = "STOPPING";
        run.observe(tick());
        history().markDirty();
        history().flush();
        SimulationRuntime runtime = core.getSimulation();
        if (FactionTestCheckpoint.SCENARIO.equals(run.scenario) && runtime != null) {
            run.detail = "Stop requested. Waiting for the director to release the squad assignments.";
        } else if (FactionTestFlight.SCENARIO.equals(run.scenario) && runtime != null) {
            OperationRecord operation = runtime.data().aviationRelocationForRequest(run.id);
            if (operation != null) runtime.cancelAviationRelocation(operation.id);
            run.detail = "Stop requested. Watching for the native flight order to close.";
        } else if (run.event != null && (runtime == null || !runtime.isWritePending())
                && core.getEventScheduler().withdrawTestContact(run.event)) {
            run.finish("CANCELLED", "Stopped before scheduler admission.", "Contact admission");
        } else if (run.event != null && runtime != null) {
            EventExecution event = runtime.data().getEventExecution(run.event);
            WorldServer world = event == null ? null : DimensionManager.getWorld(event.dimension);
            if (event != null && world != null) requestNativeStop(run, event);
            run.detail = "Stop requested. Tracking any native work that may already have started.";
        } else {
            run.detail = "Stop requested. Watching for survival work already accepted by the scheduler.";
        }
        history().markDirty();
        run.observe(tick());
        history().flush();
        return run.summary();
    }

    private void requestNativeStop(Run run, EventExecution event) {
        if (event.phase.terminal() || event.id.equals(run.cancellationFor)) return;
        WorldServer world = DimensionManager.getWorld(event.dimension);
        SimulationRuntime runtime = core.getSimulation();
        if (world == null || runtime == null || runtime.isWritePending()) return;
        run.cancellationFor = event.id;
        core.getEventScheduler().cancelLinkedEvent(world, event.id).whenComplete((result, error) ->
                server.addScheduledTask(() -> {
                    if (run.terminal()) return;
                    if (error == null && (result == JsonEventScheduler.Cancellation.BUSY
                            || result == JsonEventScheduler.Cancellation.UNAVAILABLE)) {
                        run.cancellationFor = null;
                        return;
                    }
                    run.detail = error == null ? "Stop result: " + result + ". Completed campaign effects persist."
                            : "Native cancellation failed; reconciliation required.";
                    if (error != null) run.finish("RECONCILIATION_REQUIRED", run.detail, run.step);
                    run.observe(tick());
                    history().markDirty();
                }));
    }

    public List<String> runIds(boolean activeOnly) {
        History history = history();
        if (history == null) return Collections.emptyList();
        return history.runs.values().stream().filter(run -> !activeOnly || run.needsAttention())
                .map(run -> run.id.toString()).collect(Collectors.toList());
    }

    public List<String> results(ICommandSender sender, String id, boolean activeOnly) throws CommandException {
        requirePermission(sender);
        if (id != null) return Collections.singletonList(find(id).report());
        History history = history();
        if (history == null) return Collections.singletonList("The test result store is unavailable.");
        List<String> rows = history.runs.values().stream().filter(run -> activeOnly ? run.needsAttention() : run.terminal())
                .map(Run::summary).collect(Collectors.toList());
        Collections.reverse(rows);
        if (rows.isEmpty()) rows.add(activeOnly ? "No active test runs." : "No previous test results.");
        return rows;
    }

    public String export(ICommandSender sender, String id) throws CommandException {
        requirePermission(sender);
        Run run = find(id);
        WorldServer world = DimensionManager.getWorld(0);
        if (world == null) throw new CommandException("The save is unavailable.");
        Path directory = world.getSaveHandler().getWorldDirectory().toPath().resolve("rdp-test-reports");
        try {
            Files.createDirectories(directory);
            Path report = directory.resolve(run.id + ".txt");
            Files.write(report, run.report().getBytes(StandardCharsets.UTF_8));
            return "Report saved locally: rdp-test-reports/" + report.getFileName();
        } catch (IOException failure) {
            throw new CommandException("Cannot write the local report: " + failure.getClass().getSimpleName());
        }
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
        if (loadedHistory != null) return loadedHistory;
        History history = (History) world.getMapStorage().getOrLoadData(History.class, HISTORY);
        if (history == null) {
            history = new History(HISTORY);
            world.getMapStorage().setData(HISTORY, history);
        }
        loadedHistory = history;
        history.journal = new TestJournal(world.getSaveHandler().getWorldDirectory().toPath());
        try {
            NBTTagCompound saved = history.journal.read();
            if (saved != null) history.readFromNBT(saved);
        } catch (IOException | RuntimeException failure) {
            history.storageError = "Journal recovery failed: " + failure.getClass().getSimpleName();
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

    static final class Run {
        final UUID id, site, subject;
        final String scenario, preset;
        final long started, deadline;
        final boolean survival;
        final int override;
        boolean stop;
        long elapsed;
        UUID event;
        UUID cancellationFor;
        UUID operator;
        String revision = "";
        String nativeEvidence = "";
        UUID[] fixtureActors = new UUID[0];
        UUID fixtureVictim;
        int fixtureDimension;
        float fixtureHealth;
        final List<TestObservation> observations = new ArrayList<>();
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
            if (!nbt.hasUniqueId("Run")) throw new IllegalArgumentException("Test run is missing its identity");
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
            if (!Arrays.asList("RUNNING", "STOPPING", "PASS", "FAIL", "BLOCKED", "CANCELLED", "RECONCILIATION_REQUIRED").contains(status)
                    || started < 0 || deadline <= started || scenario.isEmpty()) {
                status = "RECONCILIATION_REQUIRED";
                detail = "Recovered run has an unknown state or invalid execution bounds. Inspect native state.";
            }
            operator = nbt.hasUniqueId("Operator") ? nbt.getUniqueId("Operator") : null;
            revision = nbt.getString("Revision");
            nativeEvidence = nbt.getString("NativeEvidence");
            if (nbt.hasUniqueId("FixtureFirst") && nbt.hasUniqueId("FixtureSecond"))
                fixtureActors = new UUID[]{nbt.getUniqueId("FixtureFirst"), nbt.getUniqueId("FixtureSecond")};
            fixtureDimension = nbt.getInteger("FixtureDimension");
            fixtureVictim = nbt.hasUniqueId("FixtureVictim") ? nbt.getUniqueId("FixtureVictim") : null;
            fixtureHealth = nbt.getFloat("FixtureHealth");
            NBTTagList timeline = nbt.getTagList("Timeline", 10);
            for (int i = Math.max(0, timeline.tagCount() - 128); i < timeline.tagCount(); i++) {
                observations.add(new TestObservation(timeline.getCompoundTagAt(i)));
            }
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
            if (operator != null) nbt.setUniqueId("Operator", operator);
            nbt.setString("Revision", revision);
            nbt.setString("NativeEvidence", nativeEvidence);
            if (fixtureActors.length == 2) {
                nbt.setUniqueId("FixtureFirst", fixtureActors[0]);
                nbt.setUniqueId("FixtureSecond", fixtureActors[1]);
                nbt.setInteger("FixtureDimension", fixtureDimension);
                if (fixtureVictim != null) nbt.setUniqueId("FixtureVictim", fixtureVictim);
                nbt.setFloat("FixtureHealth", fixtureHealth);
            }
            NBTTagList timeline = new NBTTagList();
            observations.forEach(entry -> timeline.appendTag(entry.write()));
            nbt.setTag("Timeline", timeline);
            return nbt;
        }

        boolean terminal() { return !"RUNNING".equals(status) && !"STOPPING".equals(status); }

        boolean acceptsFixtureDamage(UUID attacker, UUID victim) {
            return !terminal() && !stop && QuickCombatTest.ID.equals(scenario)
                    && "Native combat damage".equals(step) && fixtureActors.length == 2
                    && attacker != null && victim != null && !attacker.equals(victim)
                    && Arrays.asList(fixtureActors).contains(attacker) && Arrays.asList(fixtureActors).contains(victim);
        }

        boolean needsAttention() { return !terminal() || "RECONCILIATION_REQUIRED".equals(status); }

        boolean observe(long now) {
            if (!observations.isEmpty() && observations.get(observations.size() - 1).matches(status, step, detail)) return false;
            if (observations.size() == 128) observations.remove(0);
            observations.add(new TestObservation(now, status, step, detail));
            return true;
        }

        String report() {
            return summary() + "\nOperator: " + (operator == null ? "legacy/console" : operator)
                    + "\nConfiguration revision: " + revision + "\nPersistent campaign effects remain."
                    + "\nNative evidence:\n" + nativeEvidence + "\nObserved transitions:\n" + observations.stream().map(TestObservation::toString)
                        .collect(Collectors.joining("\n"));
        }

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
        boolean campaign;
        UUID boundBy;
        final Map<UUID, BlockPos> areas = new LinkedHashMap<>();
        TestJournal journal;
        String storageError = "";
        boolean changed;

        public History(String name) { super(name); }

        void add(Run run) throws CommandException {
            if (!storageError.isEmpty()) throw new CommandException(storageError);
            run.observe(run.started);
            runs.put(run.id, run);
            if (runs.size() > 256) runs.values().stream().filter(old -> !old.needsAttention()).findFirst().ifPresent(old -> runs.remove(old.id));
            markDirty();
            flush();
        }

        @Override public void markDirty() { super.markDirty(); changed = true; }

        void flush() throws CommandException {
            if (!storageError.isEmpty()) throw new CommandException(storageError);
            if (journal == null || !changed) return;
            try {
                journal.replace(writeToNBT(new NBTTagCompound()));
                changed = false;
            } catch (IOException | RuntimeException error) {
                storageError = "Test journal write failed: " + error.getClass().getSimpleName();
                throw new CommandException(storageError);
            }
        }

        @Override
        public void readFromNBT(NBTTagCompound nbt) {
            if (nbt.getInteger("Schema") < 0 || nbt.getInteger("Schema") > 2) throw new IllegalArgumentException("Unsupported test journal schema");
            runs.clear();
            areas.clear();
            campaign = nbt.getBoolean("Campaign");
            boundBy = nbt.hasUniqueId("BoundBy") ? nbt.getUniqueId("BoundBy") : null;
            NBTTagList sites = nbt.getTagList("Areas", 10);
            for (int i = 0; i < sites.tagCount(); i++) {
                NBTTagCompound site = sites.getCompoundTagAt(i);
                if (site.hasUniqueId("Site")) areas.put(site.getUniqueId("Site"), BlockPos.fromLong(site.getLong("Position")));
            }
            NBTTagList rows = nbt.getTagList("Runs", 10);
            for (int i = 0; i < rows.tagCount(); i++) {
                Run run = new Run(rows.getCompoundTagAt(i));
                if (!run.terminal() && (run.site == null || run.subject == null
                        && !FactionTestFlight.SCENARIO.equals(run.scenario)
                        && !FactionTestCheckpoint.SCENARIO.equals(run.scenario))) {
                    run.finish("RECONCILIATION_REQUIRED", "Recovered run has incomplete attribution; inspect native state before reuse.", run.step);
                    run.observe(run.started + run.elapsed);
                }
                runs.put(run.id, run);
            }
        }

        @Override
        public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
            nbt.setInteger("Schema", 2);
            nbt.setBoolean("Campaign", campaign);
            if (boundBy != null) nbt.setUniqueId("BoundBy", boundBy);
            NBTTagList sites = new NBTTagList();
            areas.forEach((id, position) -> {
                NBTTagCompound site = new NBTTagCompound();
                site.setUniqueId("Site", id);
                site.setLong("Position", position.toLong());
                sites.appendTag(site);
            });
            nbt.setTag("Areas", sites);
            NBTTagList rows = new NBTTagList();
            runs.values().forEach(run -> rows.appendTag(run.write()));
            nbt.setTag("Runs", rows);
            return nbt;
        }
    }
}
