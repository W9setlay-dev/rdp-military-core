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
import com.cleanroommc.modularui.widget.ScrollWidget;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;
import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.event.JsonEventScheduler.TestScenario;
import net.minecraft.command.CommandException;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Small-screen dashboard. All authority and selections live on the server. */
public final class FactionTestMenu {
    private static SimpleGuiFactory factory;
    private static final int PAGE_SIZE = 7;

    private FactionTestMenu() {}

    public static void register() {
        factory = GuiFactories.createSimple("rdp_military_core:faction_tests", FactionTestMenu::build);
    }

    public static void open(EntityPlayerMP player) throws CommandException {
        FactionTests.requirePermission(player);
        if (factory == null) throw new CommandException("ModularUI could not register the faction dashboard.");
        factory.open(player);
    }

    private enum Tab { OVERVIEW, SYSTEMS, SETUP, LIVE, RESULTS, PERFORMANCE }
    private enum Picker { NONE, FACTION, SCENARIO, OPPONENT, SITE, DEFENDER, SUBJECT, VEHICLE }

    private static ModularPanel build(GuiData data, PanelSyncManager sync, UISettings settings) {
        Session session = !data.isClient() && data.getPlayer() instanceof EntityPlayerMP
                ? new Session((EntityPlayerMP) data.getPlayer()) : null;
        StringSyncValue screen = new StringSyncValue(() -> session == null ? "" : session.text);
        StringSyncValue query = new StringSyncValue(() -> session == null ? "" : session.query,
                value -> { if (session != null) session.search(value); });
        sync.syncValue("screen", 0, screen);
        sync.syncValue("query", 0, query);
        ModularPanel panel = ModularPanel.defaultPanel("rdp_faction_tests", 316, 232);
        panel.child(IKey.str("Faction campaign laboratory").asWidget().pos(8, 6).size(300, 12));
        String[] tabs = {"Overview", "Systems", "Setup", "Live", "Results", "Performance"};
        for (Tab tab : Tab.values()) {
            action(panel, sync, session, "tab_" + tab.name(), tabs[tab.ordinal()], 7 + tab.ordinal() * 51, 21, 50,
                    () -> session.select(tab));
        }
        panel.child(new TextFieldWidget().value(query).setMaxLength(64).autoUpdateOnChange(true)
                .pos(8, 39).size(240, 14).addTooltipLine("Filter the current list"));
        action(panel, sync, session, "refresh", "Refresh", 250, 39, 58, () -> session.refresh());
        for (int index = 0; index < PAGE_SIZE; index++) {
            final int row = index;
            StringSyncValue choice = new StringSyncValue(() -> session == null ? "" : session.row(row));
            sync.syncValue("row", index, choice);
            String key = "choose_" + index;
            sync.registerSyncedAction(key, false, true, packet -> {
                if (session != null && session.authorized()) {
                    String id = packet.readString(128);
                    if (packet.readableBytes() == 0) session.choose(id);
                }
            });
            panel.child(new ButtonWidget<>().pos(8, 57 + index * 14).size(104, 13)
                    .overlay(IKey.dynamic(() -> first(choice.getStringValue())).scale(.75f))
                    .onMousePressed(mouse -> {
                        String value = choice.getStringValue();
                        if (mouse != 0 || !sync.isClient() || value == null || !value.contains("\n")) return false;
                        String id = value.substring(value.indexOf('\n') + 1);
                        sync.callSyncedAction(key, packet -> packet.writeString(id));
                        return true;
                    }));
        }
        ScrollWidget<?> detail = new ScrollWidget<>().pos(116, 57).size(192, 111);
        detail.child(IKey.dynamic(() -> screen.getStringValue() == null ? "" : screen.getStringValue())
                .asWidget().alignment(Alignment.TopLeft).maxWidth(180).pos(0, 0).width(180));
        panel.child(detail);
        action(panel, sync, session, "prev", "<", 8, 157, 32, () -> session.page(-1));
        action(panel, sync, session, "next", ">", 42, 157, 32, () -> session.page(1));
        action(panel, sync, session, "back", "Back", 76, 157, 36, () -> { session.picker = Picker.NONE; session.refresh(); });
        String[] fields = {"Faction", "Mission", "Opponent", "Site", "Defender", "Subject", "Vehicle"};
        Picker[] pickers = {Picker.FACTION, Picker.SCENARIO, Picker.OPPONENT, Picker.SITE,
                Picker.DEFENDER, Picker.SUBJECT, Picker.VEHICLE};
        for (int i = 0; i < fields.length; i++) {
            final Picker picker = pickers[i];
            action(panel, sync, session, "pick_" + picker.name(), fields[i], 8 + (i % 4) * 76,
                    174 + (i / 4) * 17, 74, () -> {
                        session.tab = Tab.SETUP;
                        session.picker = picker;
                        session.query = "";
                        session.page = 0;
                        session.confirmation = "";
                        session.refresh();
                    });
        }
        action(panel, sync, session, "mode", "Mode", 236, 191, 74, () -> session.mode());
        action(panel, sync, session, "preview", "Preview", 8, 213, 58, () -> session.preview());
        action(panel, sync, session, "run", "Run / confirm", 68, 213, 84, () -> session.run());
        action(panel, sync, session, "stop", "Stop", 154, 213, 46, () -> session.stop());
        action(panel, sync, session, "export", "Export", 202, 213, 50, () -> session.export());
        action(panel, sync, session, "context", "World", 254, 213, 54, () -> session.context());
        if (session != null) sync.onServerTick(session::tick);
        return panel;
    }

    private static String first(String value) {
        if (value == null) return "";
        String label = value.split("\n", 2)[0];
        return label.length() > 21 ? label.substring(0, 20) + "~" : label;
    }

    private static void action(ModularPanel panel, PanelSyncManager sync, Session session, String key,
                               String label, int x, int y, int width, Runnable action) {
        sync.registerSyncedAction(key, false, true, packet -> {
            if (session == null || !session.authorized() || packet.readableBytes() != 0) return;
            try { action.run(); }
            catch (RuntimeException failure) { session.text = "Action unavailable: " + failure.getClass().getSimpleName(); }
        });
        panel.child(new ButtonWidget<>().pos(x, y).size(width, 14).overlay(IKey.str(label).scale(.8f))
                .onMousePressed(mouse -> {
                    if (mouse != 0 || !sync.isClient()) return false;
                    sync.callSyncedAction(key);
                    return true;
                }));
    }

    private static final class Choice {
        final String id, label, detail;
        Choice(String id, String label, String detail) { this.id = id; this.label = label; this.detail = detail; }
    }

    private static final class Session {
        final EntityPlayerMP player;
        final FactionTests tests;
        final FactionTests.Selection setup;
        Tab tab = Tab.OVERVIEW;
        Picker picker = Picker.NONE;
        String text = "", query = "", selected = "", confirmation = "";
        List<Choice> choices = Collections.emptyList();
        int page, ticks;

        Session(EntityPlayerMP player) {
            this.player = player;
            tests = FactionCore.INSTANCE.getFactionTests();
            setup = tests == null || !FactionTests.permitted(player) ? null : tests.draft(player);
            refresh();
        }

        boolean authorized() {
            return setup != null && tests == FactionCore.INSTANCE.getFactionTests() && FactionTests.permitted(player);
        }

        void tick() {
            if (!authorized()) { text = "Server operator level 4 required."; confirmation = ""; }
            else if (++ticks % 20 == 0 && picker == Picker.NONE
                    && (tab == Tab.LIVE || tab == Tab.PERFORMANCE)) refresh();
        }

        void select(Tab target) {
            tab = target; picker = Picker.NONE; page = 0; selected = ""; query = ""; confirmation = ""; refresh();
        }

        void search(String value) {
            if (!authorized()) return;
            String clean = value == null ? "" : value.replaceAll("[\\p{Cntrl}]", "");
            query = clean.substring(0, Math.min(64, clean.length()));
            page = 0; confirmation = ""; refresh();
        }

        void page(int delta) { page = Math.max(0, Math.min((choices.size() - 1) / PAGE_SIZE, page + delta)); }

        String row(int index) {
            int at = page * PAGE_SIZE + index;
            return at >= choices.size() ? "" : choices.get(at).label + "\n" + choices.get(at).id;
        }

        void choose(String id) {
            Choice choice = choices.stream().filter(item -> item.id.equals(id)).findFirst().orElse(null);
            if (choice == null) { text = "Selection changed. Refresh and select again."; return; }
            confirmation = "";
            if (picker != Picker.NONE) {
                switch (picker) {
                    case FACTION: setup.faction = id; setup.scenario = ""; setup.site = null; clearUnits(); break;
                    case SCENARIO:
                        setup.scenario = id;
                        TestScenario scenario = tests.scenarios().get(id);
                        if (scenario != null) { setup.faction = scenario.faction; setup.opponent = scenario.contact ? scenario.value : ""; }
                        setup.site = null; clearUnits(); break;
                    case OPPONENT: setup.opponent = id; setup.subject = null; break;
                    case SITE: setup.site = UUID.fromString(id); clearUnits(); break;
                    case DEFENDER: setup.defender = UUID.fromString(id); break;
                    case SUBJECT: setup.subject = UUID.fromString(id); break;
                    case VEHICLE: setup.vehicle = UUID.fromString(id); break;
                    default: break;
                }
                picker = Picker.NONE; query = ""; refresh();
            } else { selected = id; text = choice.detail; }
        }

        void clearUnits() { setup.defender = null; setup.subject = null; setup.vehicle = null; }

        String setupKey() {
            TestScenario scenario = tests.scenarios().get(setup.scenario);
            return (scenario == null ? "" : scenario.revision) + "/" + setup.scenario + "/" + setup.faction + "/" + setup.opponent + "/" + setup.site + "/"
                    + setup.defender + "/" + setup.subject + "/" + setup.vehicle + "/" + setup.survival + "/" + setup.advanceCooldown;
        }

        String preset() {
            if (FactionTestFlight.SCENARIO.equals(setup.scenario)) return "aviation";
            if (FactionTestCheckpoint.SCENARIO.equals(setup.scenario)) return "frontline";
            TestScenario scenario = tests.scenarios().get(setup.scenario);
            if (scenario != null && scenario.observesCampaign()) return "survival";
            return tests.publish(player, setupKey());
        }

        void mode() {
            confirmation = "";
            if (!setup.survival) setup.survival = true;
            else if (!setup.advanceCooldown) setup.advanceCooldown = true;
            else { setup.survival = false; setup.advanceCooldown = false; }
            refresh();
        }

        void preview() {
            try { text = previewText(); }
            catch (CommandException failure) { text = failure.getMessage(); }
        }

        void run() {
            if (tab != Tab.SETUP) { text = "Choose a mission in Setup first."; return; }
            try {
                String preview = previewText();
                String reviewed = setupKey() + "\n" + preview;
                if (!confirmation.equals(reviewed)) {
                    text = preview + "\nPersistent world changes. Press Run / confirm again after reviewing.";
                    confirmation = reviewed;
                    return;
                }
                confirmation = "";
                text = tests.run(player, setup.scenario, preset());
            }
            catch (CommandException failure) { text = failure.getMessage(); }
        }

        String previewText() throws CommandException {
            return tests.preview(player, setup.scenario, preset()).stream().filter(line -> !line.startsWith("/faction "))
                    .collect(java.util.stream.Collectors.joining("\n"));
        }

        void stop() {
            try {
                if (tab != Tab.LIVE || selected.isEmpty()) { text = "Select an active run on Live first."; return; }
                if (selected.contains(":")) { text = "This is a production operation. Its owning controller retains stop authority."; return; }
                text = tests.stop(player, selected);
            } catch (CommandException failure) { text = failure.getMessage(); }
        }

        void export() {
            try {
                if ((tab != Tab.RESULTS && tab != Tab.LIVE) || selected.isEmpty()) { text = "Select a run first."; return; }
                if (selected.contains(":")) { text = "Select a test run to export its journal."; return; }
                text = tests.export(player, selected);
            } catch (CommandException failure) { text = failure.getMessage(); }
        }

        void context() {
            try {
                if (tab != Tab.OVERVIEW) { text = "World controls are on Overview."; return; }
                if (!"bind-world".equals(selected) && !"designate-site".equals(selected)) {
                    text = String.join("\n", tests.inspectHere(player)); return;
                }
                if (!confirmation.equals(selected)) {
                    confirmation = selected;
                    text = "Confirm " + selected + " in this creative save. Campaign changes persist. Press World again."; return;
                }
                confirmation = "";
                text = "bind-world".equals(selected) ? tests.bindCampaign(player) : tests.designateHere(player);
            } catch (CommandException failure) { text = failure.getMessage(); }
        }

        void refresh() {
            if (!authorized()) { text = "Server operator level 4 required."; return; }
            try {
                List<Choice> all = new ArrayList<>();
                if (picker != Picker.NONE) {
                    if (picker == Picker.FACTION || picker == Picker.OPPONENT) tests.factions().stream()
                            .filter(id -> picker != Picker.OPPONENT || !id.equals(setup.faction))
                            .forEach(id -> all.add(new Choice(id, id, id)));
                    else if (picker == Picker.SCENARIO) FactionTestCatalog.entries(FactionCore.INSTANCE).stream()
                            .filter(entry -> !entry.scenario.isEmpty()).forEach(entry -> all.add(new Choice(entry.id, entry.title, entry.describe())));
                    else if (picker == Picker.SITE) tests.sites(setup).forEach(site -> all.add(new Choice(site.id.toString(),
                            site.archetype, site.owner + " / " + site.bounds.min)));
                    else {
                        List<Entity> entities = picker == Picker.VEHICLE ? tests.vehicles(setup)
                                : tests.units(setup, picker == Picker.SUBJECT);
                        entities.forEach(entity -> all.add(new Choice(entity.getUniqueID().toString(),
                                entity.getName() + " " + entity.getUniqueID().toString().substring(0, 8), entity.getName())));
                    }
                    text = "Choose " + picker.name().toLowerCase(Locale.ROOT) + ". Filter the list above.";
                } else if (tab == Tab.SYSTEMS) {
                    FactionTestCatalog.entries(FactionCore.INSTANCE).forEach(entry -> all.add(new Choice(entry.id,
                            entry.title, entry.describe())));
                    int i = 0;
                    for (String detail : tests.capabilities(player, "")) all.add(new Choice("capability:" + i++, first(detail), detail));
                    text = "System coverage and configured capabilities. Select a row to inspect evidence and blockers.";
                } else if (tab == Tab.OVERVIEW) {
                    all.add(new Choice("bind-world", "Enable this world", "Enable persistent testing in this creative save. Press World to review."));
                    all.add(new Choice("designate-site", "Designate here", "Stand inside a registered operational site. Press World to review."));
                    all.add(new Choice("inspect", "Inspect here", "Press World to inspect the site at your position."));
                    text = String.join("\n\n", tests.overview(player));
                } else if (tab == Tab.SETUP) {
                    text = "Mission: " + setup.scenario + "\nFaction: " + setup.faction + "\nOpponent: " + setup.opponent
                            + "\nSite: " + setup.site + "\nDefender: " + setup.defender + "\nSubject: " + setup.subject
                            + "\nVehicle: " + setup.vehicle + "\nMode: " + (!setup.survival ? "manual trigger"
                                : setup.advanceCooldown ? "normal trigger + recorded cooldown assistance" : "strict normal trigger")
                            + "\nChoose fields below, Preview, then Run / confirm.";
                } else if (tab == Tab.PERFORMANCE) {
                    text = String.join("\n\n", tests.performance(player));
                } else {
                    for (String id : tests.runIds(tab == Tab.LIVE)) {
                        String report = tests.results(player, id, false).get(0);
                        if (tab == Tab.RESULTS || report.startsWith("RUNNING ") || report.startsWith("STOPPING ")
                                || report.startsWith("RECONCILIATION_REQUIRED "))
                            all.add(new Choice(id, report.split(" ", 2)[0] + " " + id.substring(0, 8), report));
                    }
                    Collections.reverse(all);
                    if (tab == Tab.LIVE) tests.campaignActivity(player).forEach((id, description) ->
                            all.add(new Choice(id, id.substring(0, Math.min(19, id.length())), description)));
                    text = "Select a run to inspect its persisted observations. Stop retains completed campaign effects.";
                }
                String needle = query.toLowerCase(Locale.ROOT);
                all.removeIf(choice -> !(choice.label + " " + choice.detail).toLowerCase(Locale.ROOT).contains(needle));
                choices = all;
                page = Math.min(page, Math.max(0, (choices.size() - 1) / PAGE_SIZE));
                if (picker == Picker.NONE) choices.stream().filter(choice -> choice.id.equals(selected)).findFirst()
                        .ifPresent(choice -> text = choice.detail);
            } catch (CommandException failure) { text = failure.getMessage(); }
        }
    }
}
