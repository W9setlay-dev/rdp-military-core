package com.rdp.militarycore.testing;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.config.ConfigSnapshot;
import com.rdp.militarycore.event.EventSpawnType;
import com.rdp.militarycore.event.JsonEventScheduler.TestStep;
import com.rdp.militarycore.event.ScheduledEventDefinition;
import com.rdp.militarycore.integration.HbmMissileDefense;
import com.rdp.militarycore.integration.McHeliVehicleCatalog;
import com.rdp.militarycore.integration.McHeliVehicleProvider;
import com.rdp.militarycore.integration.WarTechProvider;
import net.minecraftforge.fml.common.Loader;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class FactionTestCatalog {
    private FactionTestCatalog() {}

    /** Explicit coverage gaps stay in the same catalog as runnable scenarios. */
    static List<Entry> entries(FactionCore core) {
        List<Entry> entries = new ArrayList<>();
        String[][] systems = {
                {"identity", "Faction identity and diplomacy", "Ownership, relations, reputation and player membership"},
                {"progression", "Progression and player contracts", "GameStages, mission eligibility, objectives and rewards"},
                {"territory", "Territory and sites", "Claims, discovered structures, operational facilities and handover"},
                {"personnel", "Personnel and equipment", "Crew, assignments, ammunition, fuel, impairment and asset loss"},
                {"industry", "Resources and industry", "Production, storage, native machine output and depletion"},
                {"construction", "Construction and maintenance", "Funded repair, provider receipts, service loss and recovery"},
                {"logistics", "Logistics and shared services", "Reservation, physical carriage, delivery and exactly-once settlement"},
                {"comms", "Reconnaissance and communications", "Detection, contact attribution, reports and delivery"},
                {"ground", "Ground combat and transport", "Orders, boarding, delivery, capture and native combat outcomes"},
                {"aviation", "Aviation", "Taxi, takeoff, transit, landing, parking and crew custody"},
                {"defense", "Layered air defense", "Readiness, authorized engagement, ammunition debit and interception"},
                {"strikes", "Artillery and strategic strikes", "Native launch, flight, impact and durable resource accounting"},
                {"war", "Escalation and sustained war", "Incidents, declarations, fronts, ceasefire and resupply"},
                {"anomalies", "Anomaly integrations", "SRP impairment and transformation, SCP and Reality Defense facility state"},
                {"persistence", "Persistence and concurrency", "Restart, chunk unload, duplicate callbacks and competing operators"}
        };
        for (String[] system : systems) entries.add(new Entry("system:" + system[0], system[1], "UNVERIFIED",
                system[2] + ".\nFull-system acceptance is not established. Inspect registered sites and provider capabilities;"
                        + " use a matching scenario below for an observed native outcome.", ""));
        if (core.getEventScheduler() != null) core.getEventScheduler().linkedTestScenarios().values().forEach(scenario -> {
            String hold = !scenario.enabled ? "Disabled in configuration." : null;
            for (TestStep step : scenario.steps) {
                String stepHold = stepHold(step);
                if (stepHold != null) hold = stepHold;
            }
            boolean driver = scenario.contact || scenario.recon || scenario.observesCampaign();
            if (!driver) hold = "No native trigger observation driver.";
            entries.add(new Entry(scenario.id, readable(scenario.id), hold == null ? "AVAILABLE" : "BLOCKED",
                    "Faction: " + scenario.faction + "\nTrigger: " + scenario.trigger + "\nExpected: "
                            + scenario.steps.stream().map(step -> step.expected).collect(java.util.stream.Collectors.joining(" -> "))
                            + "\n" + (hold == null ? "Setup and native readiness are checked before admission." : hold), scenario.id));
        });
        entries.add(new Entry(FactionTestFlight.SCENARIO, "McHeliCE relocation", "FIXTURE_REQUIRED",
                "Aircraft, pilot and registered native facility markers are required. Success needs native verified parking.",
                FactionTestFlight.SCENARIO));
        entries.add(new Entry(FactionTestCheckpoint.SCENARIO, "Two-faction checkpoint", "FIXTURE_REQUIRED",
                "Opposed squads, objective and rally posts are required. Success needs capture, relay and supply handover.",
                FactionTestCheckpoint.SCENARIO));
        return entries;
    }

    static final class Entry {
        final String id, title, state, detail, scenario;
        Entry(String id, String title, String state, String detail, String scenario) {
            this.id = id;
            this.title = title;
            this.state = state;
            this.detail = detail;
            this.scenario = scenario;
        }
        String describe() { return title + "\n" + state + "\n" + detail; }
    }

    static List<String> describe(FactionCore core, String faction) {
        List<String> rows = new ArrayList<>();
        ConfigSnapshot config = core.getV2Config() == null ? null : core.getV2Config().current();
        if (config == null) rows.add("Faction configuration is unavailable. Review /faction config validate.");
        else {
            config.factions.values().stream().filter(f -> includes(faction, f.id)).forEach(f ->
                    rows.add(f.displayName + " (" + f.id + ") — faction relations, site ownership, and standing govern access. "
                            + "Frontline activity requires hostile factions, operational sites, and enrolled defenders."));
            config.missions.forEach((id, mission) -> {
                if (includes(faction, mission.owner)) rows.add(id + " — " + mission.owner + ". "
                        + (mission.enabled ? "Survival: eligible faction contract at " + mission.siteCategories
                        + ", reputation " + mission.minimumReputation + ", trust " + mission.minimumTrust
                        + ". Objectives: " + mission.objectives : "Blocked: disabled by faction configuration.")
                        + " Full rehearsal: no fixture registered for player contract progression.");
            });
        }
        rows.add("McHeliCE — " + McHeliVehicleProvider.status()
                + ". Ground patrol and troop transport use enrolled vehicles, eligible crews, fuel, and loaded routes. "
                + "A completed patrol or transport returns its vehicle to the assigned site.");
        rows.add("McHeliCE aviation — Wingman patrol, relocation and FPV require compatible native definitions, enrolled "
                + "crews, a prepared site and loaded airspace. Relocation has a native flight rehearsal. "
                + "Patrol and FPV have no dedicated terminal outcome driver.");
        rows.add("WarTech-Reforged — " + provider("wartecmod", WarTechProvider.verified()));
        rows.add("HBMCE — " + provider("hbm", HbmMissileDefense.verified())
                + ". Strategic orders use the configured strategic site, a ready native pad, and a valid hostile target. "
                + "Full strategic rehearsal: no dedicated test fixture registered.");
        if (Loader.isModLoaded("mcheli")) {
            try {
                for (String category : new String[]{"helicopter", "plane", "ship", "tank", "vehicle"}) {
                    for (String definition : McHeliVehicleCatalog.completions(category)) {
                        if (!definition.matches("[0-9]+")) rows.add("McHeliCE " + category + " " + definition
                                + " — installed definition. Mission eligibility depends on site assignment and native support.");
                    }
                }
            } catch (LinkageError | RuntimeException unavailable) {
                rows.add("McHeliCE installed catalog unavailable: " + unavailable.getClass().getSimpleName());
            }
        }
        if (core.getEventScheduler() == null) return rows;
        for (String id : core.getEventScheduler().getDefinitionIds()) {
            ScheduledEventDefinition event = core.getEventScheduler().getDefinition(id);
            if (event == null || !includes(faction, event.getFactionId())) continue;
            String hold = providerHold(event.getSpawnType());
            rows.add(id + " — " + event.getFactionId() + ", " + readable(event.getSpawnType().name()) + " "
                    + event.getVariant() + ". Survival: " + (event.isEnabled()
                    ? event.getTriggerPhase() + (event.getEscalationTrigger() == null ? ""
                            : ", " + readable(event.getEscalationTrigger().getMode().name()))
                    : "disabled as a standalone event") + ". Manual test: no standalone outcome tracker."
                    + (hold == null ? "" : " Blocked: " + hold));
        }
        core.getEventScheduler().linkedTestScenarios().values().stream()
                .filter(scenario -> includes(faction, scenario.faction)).forEach(scenario -> {
                    rows.add(scenario.id + " — " + scenario.faction + ". Survival: " + readable(scenario.trigger)
                            + (scenario.value == null ? "" : " (" + scenario.value + ")") + ". "
                            + (!scenario.enabled ? "Blocked: disabled by event configuration."
                            : scenario.contact || scenario.recon ? "Manual and survival rehearsal available with a matching test fixture."
                            : scenario.observesCampaign() ? "Survival observation available in a designated test save."
                            : "Full rehearsal blocked: no fixture driver for this trigger."));
                    for (TestStep step : scenario.steps) {
                        String hold = stepHold(step);
                        rows.add("  " + step.id + " — " + readable(step.action.getSpawnType().name()) + " "
                                + step.action.getVariant() + ". Expected: " + readable(step.expected)
                                + ". Stock: " + step.stock + (step.requiredPhase == null ? "" : ". Requires " + step.requiredPhase)
                                + (step.minimumPassengers == 0 ? "" : ". At least " + step.minimumPassengers + " passengers")
                                + (hold == null ? "" : ". Blocked: " + hold));
                    }
                });
        return rows;
    }

    static String stepHold(TestStep step) {
        EventSpawnType type = step.action.getSpawnType();
        String provider = providerHold(type);
        if (provider != null) return provider;
        if ("IMPACT".equals(step.expected) && type != EventSpawnType.WARTECH_MLRS_DEPLOYMENT
                && !(type == EventSpawnType.HBM_MISSILE && "GENERIC".equals(step.action.getVariant()) && step.ownedPad)) {
            return "This linked action needs an assigned launcher with a tracked native impact.";
        }
        return null;
    }

    private static String providerHold(EventSpawnType type) {
        String provider;
        switch (type) {
            case SITE_PATROL:
            case SITE_TRANSPORT: provider = provider("mcheli", McHeliVehicleProvider.isVerified()); break;
            case HBM_MISSILE: provider = provider("hbm", HbmMissileDefense.verified()); break;
            default: provider = provider("wartecmod", WarTechProvider.verified()); break;
        }
        return "Verified provider loaded".equals(provider) ? null : provider;
    }

    private static String provider(String mod, boolean verified) {
        if (!Loader.isModLoaded(mod)) return mod + " is missing from the server";
        return verified ? "Verified provider loaded" : mod + " is installed but its native provider API was not verified";
    }

    private static boolean includes(String filter, String faction) {
        return filter.isEmpty() || key(filter).equals(key(faction));
    }

    private static String key(String faction) {
        return faction == null ? "" : faction.startsWith("rdp:") ? faction.substring(4) : faction;
    }

    static String readable(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT).replace('_', ' ');
    }
}
