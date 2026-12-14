package com.rdp.militarycore.command;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Predicate;

/** The player-facing syntax and permissions of the existing faction handlers. */
final class FactionCommandRoutes {
    private static final Route[] ROUTES = {
            route(0, "help [<branch>]"),
            route(2, "operation list"), route(2, "operation status <event-uuid>"),
            route(4, "operation cancel <event-uuid>"),
            route(4, "turret deploy <local-entity> <x> <y> <z> <new-uuid>"),
            route(4, "menu"), route(4, "check"), route(4, "capabilities [<faction>]"),
            route(4, "test"), route(4, "test quick <quick-scenario>"), route(4, "test rescan"),
            route(4, "test list"), route(4, "test preview <test-scenario> <test-preset>"),
            route(4, "test run <test-scenario> <test-preset> confirm"),
            route(4, "test status <run-uuid>"), route(4, "test stop <run-uuid>"),
            route(4, "test results [<run-uuid>]"),
            route(4, "test overview"), route(4, "test performance"), route(4, "test inspect"),
            route(4, "test bind confirm"), route(4, "test designate confirm"), route(4, "test export <run-uuid>"),
            route(0, "status"), route(0, "events"), route(2, "events status <event-uuid>"),
            route(0, "checkpoint"), route(0, "launch <launch-site> [<site-event>]"),
            route(0, "strike <source-site> <strike-id> <strike-target>"), route(2, "strike status <site>"),
            route(4, "nuclear status <site>"), route(4, "nuclear launch <site> <target-site>"),
            route(0, "mission status|survey|list|inspect|repair|report|abandon"),
            route(0, "mission accept <mission-definition>"),
            route(0, "membership status|withdraw"), route(0, "membership apply <active-faction>"),
            route(4, "membership approve <online-player> <active-faction>"),
            route(0, "conflict status <faction>"), route(4, "conflict status <player-uuid> [<faction>]"),
            route(4, "conflict set <player-uuid> <conflict-state>"),
            route(4, "conflict set <player-uuid> <faction> <conflict-state> <revision>"),
            route(2, "policy check <player-uuid> <mission-uuid>"),
            route(4, "policy close-suspended <mission-uuid>"),
            route(2, "config validate"), route(4, "config reload"),
            route(4, "config migrate-save|migrate-resources dry-run|apply"),
            route(4, "config stage-legacy <legacy-file>"),
            route(2, "lifecycle status"), route(4, "lifecycle set <faction> <faction-status> <faction-status>"),
            route(2, "adapter status"),
            route(2, "entities"), route(2, "operations"), route(2, "incidents"),
            route(2, "native capabilities"),
            route(2, "native vehicles [helicopter|plane|ship|tank|vehicle] [<page-or-definition>]"),
            route(2, "native vehicle <dimension> <entity-uuid> [<page>]"),
            route(2, "entity explain <asset>"), route(4, "entity preview|bind <local-entity> <site> <role>"),
            route(0, "access explain <site-action> <x> <y> <z>"),
            route(4, "access grant|revoke <site> <player-uuid> <site-action> [<zone>]"),
            route(2, "site list"), route(2, "site inspect|describe|readiness <site>"),
            route(2, "site damage-policy <event-uuid> <x> <y> <z>"),
            route(4, "site defense <site> arm|warn"),
            route(4, "site build <manual-template> <x> <y> <z> confirm"),
            route(4, "site preview|register <facility> <dimension> <x> <y> <z> <x> <y> <z>"),
            route(4, "site zone <site> <zone-kind> <x> <y> <z> <x> <y> <z>"),
            route(4, "site record-supply <site> <receipt-uuid> <units>"),
            route(4, "site record-condition <site> <receipt-uuid> <site-condition> <stock-loss>"),
            route(4, "site transfer <site> <current-owner> <faction>"),
            route(4, "site import-city <facility> <chunk-x> <chunk-z>"),
            route(2, "site city-status <site> <other-site>"),
            route(4, "site city-send <site> <other-site> <receipt-uuid> <units>"),
            route(2, "service status <service-uuid>"), route(4, "service cancel <service-uuid>"),
            route(4, "service link <service-uuid> <operation-uuid>"),
            route(4, "service request <request-uuid> <site> <service-type> <objective>"),
            route(2, "ai status"), route(2, "ai capacity <faction>"), route(2, "ai actor <actor>"),
            route(4, "ai enroll <local-entity> <faction> <site> <role>"),
            route(2, "ai vehicle list <site>"), route(2, "ai vehicle status <vehicle-uuid>"),
            route(4, "ai vehicle enroll <local-entity> <site> <role>"),
            route(2, "ai aviation status <aviation-uuid>"), route(2, "ai aviation facility <site> <faction>"),
            route(4, "ai aviation cancel|reconcile <aviation-uuid>"),
            route(4, "ai aviation marker <site> <x> <y> <z>"),
            route(4, "ai aviation relocate <request-uuid> <vehicle-uuid> <actor> <site> <origin-base> <origin-parking>"
                    + " <origin-taxi-or-dash> <destination-base> <destination-parking> <destination-taxi-or-dash>"
                    + " <cruise-y> [<seat-manifest>]"),
            route(2, "ai mobility <actor> status"), route(4, "ai mobility <actor> jetpack|native"),
            route(2, "ai squad show <squad>"), route(4, "ai squad create <new-uuid> <site>"),
            route(4, "ai squad join|leave <squad> <actor>"), route(4, "ai squad order <squad> <squad-order>"),
            route(2, "ai checkpoint show|history <site>"), route(4, "ai checkpoint disarm <site>"),
            route(4, "ai checkpoint stage|arm <site> <squad> <squad> <x> <y> <z> <x> <y> <z>"
                    + " <x> <y> <z> <x> <y> <z>"),
            route(4, "ai routine <actor> clear"), route(4, "ai routine <actor> <x> <y> <z> <x> <y> <z>"),
            route(2, "ai intel <site> <subject-uuid>"), route(2, "ai escalation <player-uuid> <faction>"),
            route(2, "ai learning <site>"), route(2, "ai config validate"), route(4, "ai config reload"),
            route(4, "escalation capabilities [mcheli|wartecmod|hbm]"),
            route(4, "escalation capabilities mcheli helicopter|plane|ship|tank|vehicle <page-or-definition>"),
            route(4, "escalation war"), route(4, "escalation front"), route(4, "escalation airspace"),
            route(4, "escalation ceasefire <faction> <faction>"), route(4, "escalation truce <faction> <faction>"),
            route(4, "escalation site <site>"), route(4, "escalation network <network-uuid>"),
            route(4, "escalation bind-mobile <faction> <local-entity> <coverage>"),
            route(4, "escalation explain|mission <event-uuid>"),
            route(4, "escalation run <combat-scenario> <actor> <local-entity>"),
            route(4, "campaign field-station repair|status"),
            route(4, "campaign field-station place <x> <y> <z>"),
            route(4, "campaign old-factory repair|revise|status"),
            route(4, "campaign old-factory place <x> <y> <z>"),
            route(4, "campaign relay status"), route(4, "campaign relay place <x> <y> <z>"),
            route(0, "campaign perimeter monitor"), route(4, "campaign perimeter place <x> <y> <z>"),
            route(0, "campaign probe"), route(4, "campaign registry")
    };

    static List<String> complete(String[] args, Predicate<Route> visible,
                                 BiFunction<String, String[], List<String>> values) {
        int index = args.length - 1;
        if (index < 0) return Collections.emptyList();
        Set<String> candidates = new LinkedHashSet<>();
        Set<String> arguments = new LinkedHashSet<>();
        for (Route route : ROUTES) {
            if (index >= route.tokens.length || !visible.test(route) || !route.matchesPrefix(args, index)) continue;
            String token = route.token(index);
            if (token.startsWith("<")) {
                if (arguments.add(token)) candidates.addAll(values.apply(token, args));
            } else {
                Collections.addAll(candidates, token.split("\\|"));
            }
        }
        return new ArrayList<>(candidates);
    }

    static List<String> usage(String branch, Predicate<Route> visible) {
        List<String> lines = new ArrayList<>();
        for (Route route : ROUTES) {
            if (route.root().equalsIgnoreCase(branch) && visible.test(route)) lines.add("/faction " + route.syntax);
        }
        return lines;
    }

    static String[] canonicalCommand(String[] args) {
        for (Route route : ROUTES) {
            int length = args.length;
            if (length > route.tokens.length || !route.matchesPrefix(args, length)
                    || length < route.tokens.length && !route.tokens[length].startsWith("[")) continue;
            String[] canonical = args.clone();
            for (int i = 0; i < length; i++) {
                String literal = route.literal(i, args[i]);
                if (literal != null) canonical[i] = literal;
            }
            return canonical;
        }
        return args;
    }

    static boolean hasRoot(String root) {
        for (Route route : ROUTES) {
            if (route.root().equals(root)) return true;
        }
        return false;
    }

    private static Route route(int permission, String syntax) {
        return new Route(permission, syntax);
    }

    static final class Route {
        final int permission;
        final String syntax;
        private final String[] tokens;

        private Route(int permission, String syntax) {
            this.permission = permission;
            this.syntax = syntax;
            this.tokens = syntax.split(" ");
        }

        String root() {
            return tokens[0];
        }

        String campaignTool() {
            return "campaign".equals(root()) ? tokens[1] : "";
        }

        private String token(int index) {
            String token = tokens[index];
            return token.startsWith("[") ? token.substring(1, token.length() - 1) : token;
        }

        private static boolean isUuid(String value) {
            try {
                java.util.UUID.fromString(value);
                return true;
            } catch (IllegalArgumentException invalid) {
                return false;
            }
        }

        private String literal(int index, String input) {
            String token = token(index);
            if (token.startsWith("<")) return null;
            for (String option : token.split("\\|")) {
                if (option.equalsIgnoreCase(input)) return option;
            }
            return null;
        }

        private boolean matchesPrefix(String[] args, int length) {
            for (int i = 0; i < length; i++) {
                String token = token(i);
                if (token.startsWith("<")) {
                    if (args[i].isEmpty()) return false;
                    if (("<site>".equals(token) || "<player-uuid>".equals(token)
                            || "<source-site>".equals(token) || "<actor>".equals(token) || "<asset>".equals(token)
                            || "<squad>".equals(token) || token.endsWith("-uuid>"))
                            && !isUuid(args[i])) return false;
                    continue;
                }
                if (literal(i, args[i]) == null) return false;
            }
            return true;
        }
    }
}
