package com.rdp.militarycore.testing;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.factory.GuiData;
import com.cleanroommc.modularui.factory.GuiFactories;
import com.cleanroommc.modularui.factory.SimpleGuiFactory;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.UISettings;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.value.sync.StringSyncValue;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.event.JsonEventScheduler.TestScenario;
import com.rdp.militarycore.simulation.SimulationData;
import net.minecraft.command.CommandException;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.event.ClickEvent;

import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

public final class FactionTestMenu {
    private static SimpleGuiFactory factory;

    private FactionTestMenu() {}

    public static void register() {
        factory = GuiFactories.createSimple("rdp_military_core:faction_tests", FactionTestMenu::build);
    }

    public static void open(EntityPlayerMP player) throws CommandException {
        FactionTests.requirePermission(player);
        if (factory == null) throw new CommandException("ModularUI could not register the faction dashboard.");
        factory.open(player);
    }

    private enum Tab {
        CAPABILITIES("Factions & Capabilities"), SETUP("Mission Setup"), LIVE("Live Tests"),
        ACTIVE("Active Runs"), RESULTS("Results");

        final String label;
        Tab(String label) { this.label = label; }
    }

    private enum Action {
        PREVIOUS, NEXT, REFRESH, FACTION, SCENARIO, OPPONENT, SITE, DEFENDER, SUBJECT, VEHICLE, MODE,
        PREVIEW, RUN, CONFIRM, STOP, COMMAND
    }

    private static ModularPanel build(GuiData data, PanelSyncManager sync, UISettings settings) {
        Session session = !data.isClient() && data.getPlayer() instanceof EntityPlayerMP
                ? new Session((EntityPlayerMP) data.getPlayer()) : null;
        StringSyncValue screen = new StringSyncValue(() -> session == null ? "" : session.text);
        StringSyncValue tab = new StringSyncValue(() -> session == null ? "" : session.tab.name());
        sync.syncValue("screen", 0, screen);
        sync.syncValue("tab", 0, tab);
        ModularPanel panel = ModularPanel.defaultPanel("rdp_faction_tests", 316, 228);
        panel.child(IKey.str("Faction simulation and testing").asWidget().pos(8, 7).size(300, 12));
        int[] widths = {95, 62, 47, 52, 42};
        int x = 7;
        for (Tab item : Tab.values()) {
            String key = "tab_" + item.name();
            sync.registerSyncedAction(key, false, true, packet -> {
                if (session != null && packet.readableBytes() == 0) session.select(item);
            });
            panel.child(button(sync, key, item.label, x, 23, widths[item.ordinal()]));
            x += widths[item.ordinal()] + 1;
        }
        panel.child(IKey.dynamic(() -> value(screen)).asWidget().alignment(Alignment.TopLeft)
                .maxWidth(294).pos(10, 44).size(294, 106));
        action(panel, sync, session, tab, Action.FACTION, "Faction", 8, 154, 60, Tab.SETUP);
        action(panel, sync, session, tab, Action.SCENARIO, "Mission type", 70, 154, 75, Tab.SETUP);
        action(panel, sync, session, tab, Action.OPPONENT, "Opponent", 147, 154, 79, Tab.SETUP);
        action(panel, sync, session, tab, Action.SITE, "Site / objective", 228, 154, 80, Tab.SETUP);
        action(panel, sync, session, tab, Action.DEFENDER, "Defender", 8, 170, 60, Tab.SETUP);
        action(panel, sync, session, tab, Action.SUBJECT, "Opposing unit", 70, 170, 75, Tab.SETUP);
        action(panel, sync, session, tab, Action.VEHICLE, "Vehicle", 147, 170, 79, Tab.SETUP);
        action(panel, sync, session, tab, Action.MODE, "Run mode", 228, 170, 80, Tab.SETUP);
        action(panel, sync, session, tab, Action.PREVIEW, "Preview", 8, 186, 60, Tab.SETUP);
        action(panel, sync, session, tab, Action.RUN, "Run Live", 70, 186, 75, Tab.SETUP);
        action(panel, sync, session, tab, Action.CONFIRM, "Confirm run", 147, 186, 79, Tab.SETUP);
        action(panel, sync, session, tab, Action.COMMAND, "Copy command", 228, 186, 80, Tab.SETUP);
        action(panel, sync, session, tab, Action.STOP, "Stop this run", 8, 186, 92, Tab.ACTIVE);
        action(panel, sync, session, tab, Action.PREVIOUS, "Previous", 8, 205, 64, null);
        action(panel, sync, session, tab, Action.NEXT, "Next", 74, 205, 64, null);
        action(panel, sync, session, tab, Action.REFRESH, "Refresh", 140, 205, 64, null);
        if (session != null) sync.onServerTick(session::tick);
        return panel;
    }

    private static String value(StringSyncValue value) {
        String text = value.getStringValue();
        return text == null ? "" : text;
    }

    private static void action(ModularPanel panel, PanelSyncManager sync, Session session, StringSyncValue tab,
                               Action action, String label, int x, int y, int width, Tab visibleIn) {
        String key = action.name();
        sync.registerSyncedAction(key, false, true, packet -> {
            if (session != null && packet.readableBytes() == 0 && (visibleIn == null || session.tab == visibleIn)) {
                session.act(action);
            }
        });
        ButtonWidget<?> button = button(sync, key, label, x, y, width);
        if (visibleIn != null) button.setEnabledIf(widget -> visibleIn.name().equals(value(tab)));
        panel.child(button);
    }

    private static ButtonWidget<?> button(PanelSyncManager sync, String key, String label, int x, int y, int width) {
        return new ButtonWidget<>().pos(x, y).size(width, 14)
                .overlay(IKey.str(label).scale(0.82f))
                .onMousePressed(button -> {
                    if (button != 0 || !sync.isClient()) return false;
                    sync.callSyncedAction(key);
                    return true;
                });
    }

    private static final class Session {
        final EntityPlayerMP player;
        final FactionTests tests;
        final FactionTests.Selection setup;
        Tab tab = Tab.CAPABILITIES;
        String text = "", message = "", launchConfirmation = "";
        int page, refreshTick;
        List<String> rows = Collections.emptyList();

        Session(EntityPlayerMP player) {
            this.player = player;
            tests = FactionCore.INSTANCE.getFactionTests();
            setup = tests == null || !FactionTests.permitted(player) ? null : tests.draft(player);
            refresh(true);
        }

        boolean authorized() {
            return setup != null && tests == FactionCore.INSTANCE.getFactionTests() && FactionTests.permitted(player);
        }

        void tick() {
            if (!authorized()) {
                text = "Server operator level 4 is required.";
                launchConfirmation = "";
            } else if (++refreshTick % 20 == 0 && tab == Tab.ACTIVE) {
                refresh(true);
            }
        }

        void select(Tab target) {
            if (!authorized()) return;
            tab = target;
            page = 0;
            message = "";
            launchConfirmation = "";
            refresh(true);
        }

        void act(Action action) {
            if (!authorized()) return;
            if (action != Action.CONFIRM && action != Action.COMMAND) launchConfirmation = "";
            try {
                switch (action) {
                    case PREVIOUS: page = Math.max(0, page - 1); break;
                    case NEXT: page = Math.min(page + 1, Math.max(0, rows.size() - 1)); break;
                    case REFRESH:
                        message = "";
                        refresh(true);
                        return;
                    case FACTION:
                        setup.faction = cycle(tests.factions(), setup.faction);
                        if (setup.faction == null) setup.faction = "";
                        setup.scenario = "";
                        setup.opponent = "";
                        setup.site = null;
                        clearUnits();
                        break;
                    case SCENARIO:
                        List<String> ids = tests.scenarios().values().stream()
                                .filter(item -> setup.faction.isEmpty() || item.faction.equals(setup.faction))
                                .map(item -> item.id).collect(Collectors.toList());
                        ids.add(FactionTestFlight.SCENARIO);
                        ids.add(FactionTestCheckpoint.SCENARIO);
                        setup.scenario = cycle(ids, setup.scenario);
                        if (setup.scenario == null) setup.scenario = "";
                        TestScenario scenario = tests.scenarios().get(setup.scenario);
                        if (scenario != null) {
                            setup.faction = scenario.faction;
                            setup.opponent = "FACTION_CONTACT".equals(scenario.trigger) ? scenario.value : "";
                        }
                        if (FactionTestFlight.SCENARIO.equals(setup.scenario)) {
                            setup.survival = false;
                            setup.advanceCooldown = false;
                        }
                        setup.site = null;
                        clearUnits();
                        break;
                    case OPPONENT:
                        setup.opponent = cycle(tests.factions().stream().filter(faction -> !faction.equals(setup.faction))
                                .collect(Collectors.toList()), setup.opponent);
                        if (setup.opponent == null) setup.opponent = "";
                        setup.subject = null;
                        break;
                    case SITE:
                        setup.site = cycle(tests.sites(setup).stream().map(site -> site.id)
                                .collect(Collectors.toList()), setup.site);
                        clearUnits();
                        break;
                    case DEFENDER: setup.defender = cycleEntity(tests.units(setup, false), setup.defender); break;
                    case SUBJECT: setup.subject = cycleEntity(tests.units(setup, true), setup.subject); break;
                    case VEHICLE: setup.vehicle = cycleEntity(tests.vehicles(setup), setup.vehicle); break;
                    case MODE:
                        if (!setup.survival) setup.survival = true;
                        else if (!setup.advanceCooldown) setup.advanceCooldown = true;
                        else {
                            setup.survival = false;
                            setup.advanceCooldown = false;
                        }
                        setup.subject = null;
                        break;
                    case PREVIEW: message = String.join("\n", tests.preview(player, setup.scenario, preset())); break;
                    case RUN:
                        launchConfirmation = setupKey();
                        message = String.join("\n", tests.preview(player, setup.scenario, preset()))
                                + "\nReview the setup, then press Confirm run to change the test world.";
                        break;
                    case CONFIRM:
                        if (!launchConfirmation.equals(setupKey()) || launchConfirmation.isEmpty()) {
                            message = "Press Run Live to review the selected setup first.";
                        } else {
                            launchConfirmation = "";
                            message = tests.run(player, setup.scenario, preset());
                        }
                        break;
                    case STOP:
                        String displayed = page < rows.size() ? rows.get(page) : "";
                        message = displayed.startsWith("RUNNING ") ? tests.stop(player, displayed.substring(8, 44))
                                : "There is no active run on this page.";
                        refresh(true);
                        return;
                    case COMMAND:
                        if (setup.scenario.isEmpty()) {
                            message = "Choose a mission type first.";
                            break;
                        }
                        String command = command();
                        player.sendMessage(new TextComponentString(command).setStyle(new Style()
                                .setClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, command))));
                        message = "Command sent to chat. Click it to place it in the command input.";
                        break;
                    default: break;
                }
                if (action.ordinal() >= Action.FACTION.ordinal() && action.ordinal() <= Action.MODE.ordinal()) message = "";
            } catch (CommandException failure) {
                message = failure.getMessage();
            }
            refresh(false);
        }

        private void clearUnits() {
            setup.defender = null;
            setup.subject = null;
            setup.vehicle = null;
        }

        private String setupKey() {
            return String.join("/", setup.scenario, setup.faction, setup.opponent, String.valueOf(setup.site),
                    String.valueOf(setup.defender), String.valueOf(setup.subject), String.valueOf(setup.vehicle),
                    String.valueOf(setup.survival), String.valueOf(setup.advanceCooldown));
        }

        private String command() {
            return "/faction test run " + setup.scenario + " " + preset() + " confirm";
        }

        private String preset() {
            if (FactionTestFlight.SCENARIO.equals(setup.scenario)) return "aviation";
            if (FactionTestCheckpoint.SCENARIO.equals(setup.scenario)) return "frontline";
            TestScenario scenario = tests.scenarios().get(setup.scenario);
            if (scenario != null && scenario.observesCampaign()) return "survival";
            return tests.publish(player, setupKey());
        }

        void refresh(boolean rebuild) {
            if (!authorized()) {
                text = "Server operator level 4 is required.";
                return;
            }
            try {
                if (tab == Tab.SETUP) {
                    if (!message.isEmpty()) {
                        text = "Mission Setup\n\n" + message;
                        return;
                    }
                    if (FactionTestCheckpoint.SCENARIO.equals(setup.scenario)) {
                        text = "Mission: Two-faction checkpoint\nMode: Survival director\n"
                                + "The test save's frontline preset provides the site, opposing squads, and rally points.\n"
                                + command();
                        return;
                    }
                    if (FactionTestFlight.SCENARIO.equals(setup.scenario)) {
                        text = "Mission: McHeliCE relocation\nMode: Manual flight rehearsal\n"
                                + "Aircraft, pilot, departure, and destination come from the test save's aviation preset.\n"
                                + command();
                        return;
                    }
                    TestScenario scenario = tests.scenarios().get(setup.scenario);
                    if (scenario != null && scenario.observesCampaign()) {
                        text = String.join("\n", tests.preview(player, setup.scenario, "survival"));
                        return;
                    }
                    SimulationData.Site site = tests.sites(setup).stream().filter(item -> item.id.equals(setup.site))
                            .findFirst().orElse(null);
                    String location = site == null ? "Choose site" : site.archetype + " at " + site.bounds.min.getX()
                            + ", " + site.bounds.min.getY() + ", " + site.bounds.min.getZ();
                    text = "Mission: " + shown(setup.scenario) + "\nFaction: " + shown(setup.faction)
                            + "\nOpponent: " + shown(setup.opponent) + "\nSite: " + location
                            + "\nDefender: " + label(setup.defender) + " / Opposing unit: " + label(setup.subject)
                            + "\nVehicle: " + (setup.vehicle == null ? "Assigned by site" : label(setup.vehicle))
                            + " / Mode: " + (!setup.survival ? "Manual" : setup.advanceCooldown ? "Survival + cooldown override" : "Survival")
                            + "\n" + (setup.scenario.isEmpty() ? "Choose a mission type to begin." : command());
                    return;
                }
                if (rebuild) {
                    if (tab == Tab.CAPABILITIES) rows = tests.capabilities(player, "");
                    else if (tab == Tab.LIVE) rows = tests.list(player);
                    else rows = tests.results(player, null, tab == Tab.ACTIVE);
                }
                page = Math.min(page, Math.max(0, rows.size() - 1));
                text = tab.label + "  " + (page + 1) + " / " + Math.max(1, rows.size()) + "\n\n"
                        + (rows.isEmpty() ? "" : rows.get(page)) + (message.isEmpty() ? "" : "\n\n" + message);
            } catch (CommandException failure) {
                text = failure.getMessage();
            }
        }

        private String label(UUID id) {
            if (id == null) return "None";
            for (SimulationData.Site site : tests.sites(setup)) {
                if (!site.id.equals(setup.site)) continue;
                net.minecraft.world.WorldServer world = net.minecraftforge.common.DimensionManager.getWorld(site.bounds.dimension);
                Entity entity = world == null ? null : world.getEntityFromUuid(id);
                if (entity != null) return entity.getName() + " " + id.toString().substring(0, 8);
            }
            return id.toString().substring(0, 8) + " (unloaded)";
        }

        private static String shown(String value) { return value.isEmpty() ? "None selected" : value; }

        private static UUID cycleEntity(List<Entity> entities, UUID current) {
            return cycle(entities.stream().map(Entity::getUniqueID).collect(Collectors.toList()), current);
        }

        private static <T> T cycle(List<T> choices, T current) {
            if (choices.isEmpty()) return null;
            int index = choices.indexOf(current);
            return choices.get((index + 1) % choices.size());
        }
    }
}
