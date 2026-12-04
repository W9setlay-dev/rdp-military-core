package com.rdp.militarycore.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Set;

/** The executable V3 access-response profile. Reference-only scenarios are not executable settings. */
public final class V3Profile {
    public final String name;
    public final String revision;
    public final int noticeCooldown;
    public final int noticeLifetime;
    public final SiteSettings sites;
    public final StructureCombatConfig structureCombat;

    private V3Profile(String name, String revision, int noticeCooldown, int noticeLifetime, SiteSettings sites,
                      StructureCombatConfig structureCombat) {
        this.name = name;
        this.revision = revision;
        this.noticeCooldown = noticeCooldown;
        this.noticeLifetime = noticeLifetime;
        this.sites = sites;
        this.structureCombat = structureCombat;
    }

    public static V3Profile load(Path file) throws IOException {
        if (Files.notExists(file)) return null;
        byte[] bytes = StrictJson.readBytes(file);
        JsonObject document = StrictJson.parseObject(bytes, file.toString());
        Set<String> keys = new java.util.HashSet<>(java.util.Arrays.asList(
                "schema_version", "profile", "notice_cooldown_ticks", "notice_lifetime_ticks"));
        for (java.util.Map.Entry<String, JsonElement> entry : document.entrySet()) {
            if ("sites".equals(entry.getKey()) || "structure_combat".equals(entry.getKey())) continue;
            if (!keys.remove(entry.getKey())) throw new IOException("Unknown V3 profile field " + entry.getKey());
        }
        if (!keys.isEmpty()) throw new IOException("Missing V3 profile fields " + keys);
        integer(document, "schema_version", 3, 3);
        JsonElement profile = document.get("profile");
        if (!profile.isJsonPrimitive() || !profile.getAsJsonPrimitive().isString()
                || !profile.getAsString().matches("[a-z][a-z0-9-]{0,47}")) {
            throw new IOException("Unknown V3 profile");
        }
        int cooldown = integer(document, "notice_cooldown_ticks", 20, 72000);
        int lifetime = integer(document, "notice_lifetime_ticks", 10, cooldown);
        JsonElement settings = document.get("sites");
        if (settings != null && !settings.isJsonObject()) throw new IOException("Expected sites object");
        return new V3Profile(profile.getAsString(), hash(bytes), cooldown, lifetime,
                settings == null ? SiteSettings.DEFAULTS : new SiteSettings(settings.getAsJsonObject()),
                StructureCombatConfig.read(document.get("structure_combat")));
    }

    public static final class SiteSettings {
        public static final SiteSettings DEFAULTS = defaults();
        public final int naturalSitesPerTick;
        public final int discoveryQueueLimit;
        public final int spawnRetryTicks;
        public final int launchWindowTicks;
        public final int reportRecipientLimit;
        public final boolean crossSiteReports;
        public final boolean manualLaunches;
        public final boolean nativeDefense;
        public final boolean nuclearEscalation;
        public final boolean playerAccessIncidents;
        public final int accessIncidentReputationPenalty;
        public final int escalationWatchReputation;
        public final int escalationHostileReputation;
        public final int escalationWarReputation;
        public final int warWarningTicks;
        public final int warOperatingRadiusBlocks;
        private final Set<String> formalWarFactions;

        private SiteSettings(JsonObject settings) throws IOException {
            for (java.util.Map.Entry<String, JsonElement> entry : settings.entrySet()) {
                String key = entry.getKey();
                if (!java.util.Arrays.asList("natural_sites_per_tick", "discovery_queue_limit",
                        "spawn_retry_ticks", "launch_window_ticks", "report_recipient_limit",
                        "cross_site_reports", "manual_launches", "native_defense", "nuclear_escalation",
                        "player_access_incidents", "access_incident_reputation_penalty",
                        "escalation_watch_reputation", "escalation_hostile_reputation",
                        "escalation_war_reputation", "war_warning_ticks", "formal_war_factions",
                        "war_operating_radius_blocks").contains(key)) {
                    throw new IOException("Unknown V3 sites setting " + key);
                }
            }
            naturalSitesPerTick = setting(settings, "natural_sites_per_tick", 8, 1, 32);
            discoveryQueueLimit = setting(settings, "discovery_queue_limit", 4096, 4, 4096);
            spawnRetryTicks = setting(settings, "spawn_retry_ticks", 20, 1, 1200);
            launchWindowTicks = setting(settings, "launch_window_ticks", 600, 20, 72000);
            reportRecipientLimit = setting(settings, "report_recipient_limit", 16, 0, 32);
            crossSiteReports = flag(settings, "cross_site_reports");
            manualLaunches = flag(settings, "manual_launches");
            nativeDefense = flag(settings, "native_defense");
            nuclearEscalation = settings.has("nuclear_escalation") && flag(settings, "nuclear_escalation");
            playerAccessIncidents = settingFlag(settings, "player_access_incidents", true);
            accessIncidentReputationPenalty = setting(settings, "access_incident_reputation_penalty", -5, -20, -1);
            escalationWatchReputation = setting(settings, "escalation_watch_reputation", -20, -100, -1);
            escalationHostileReputation = setting(settings, "escalation_hostile_reputation", -50, -100, -1);
            escalationWarReputation = setting(settings, "escalation_war_reputation", -80, -100, -1);
            warWarningTicks = setting(settings, "war_warning_ticks", 1200, 200, 72000);
            warOperatingRadiusBlocks = setting(settings, "war_operating_radius_blocks", 0, 0, 128);
            formalWarFactions = new java.util.HashSet<>();
            JsonElement configuredFactions = settings.get("formal_war_factions");
            if (configuredFactions == null) {
                formalWarFactions.add(com.rdp.militarycore.faction.FactionIds.RDUC);
            } else {
                if (!configuredFactions.isJsonArray()) throw new IOException("Expected formal_war_factions array");
                for (JsonElement entry : configuredFactions.getAsJsonArray()) {
                    if (!entry.isJsonPrimitive() || !entry.getAsJsonPrimitive().isString()) {
                        throw new IOException("Expected faction ID in formal_war_factions");
                    }
                    try {
                        formalWarFactions.add(com.rdp.militarycore.faction.FactionIds.requireValid(entry.getAsString()));
                    } catch (IllegalArgumentException invalid) {
                        throw new IOException("Invalid faction ID in formal_war_factions", invalid);
                    }
                }
            }
            if (escalationWatchReputation <= escalationHostileReputation
                    || escalationHostileReputation <= escalationWarReputation) {
                throw new IOException("Player escalation thresholds must descend from watch to hostile to war");
            }
        }

        private static SiteSettings defaults() {
            try {
                return new SiteSettings(new JsonObject());
            } catch (IOException impossible) {
                throw new IllegalStateException(impossible);
            }
        }

        private static int setting(JsonObject row, String key, int fallback, int low, int high) throws IOException {
            return row.has(key) ? integer(row, key, low, high) : fallback;
        }

        private static boolean flag(JsonObject row, String key) throws IOException {
            JsonElement value = row.get(key);
            if (value == null) return true;
            if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) {
                throw new IOException(key + " must be a boolean");
            }
            return value.getAsBoolean();
        }

        private static boolean settingFlag(JsonObject row, String key, boolean fallback) throws IOException {
            if (!row.has(key)) return fallback;
            JsonElement value = row.get(key);
            if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) {
                throw new IOException(key + " must be a boolean");
            }
            return value.getAsBoolean();
        }

        public boolean declaresFormalWar(String faction) {
            return formalWarFactions.contains(faction);
        }

        public PlayerEscalation escalationFor(int reputation) {
            if (reputation <= escalationWarReputation) return PlayerEscalation.WAR;
            if (reputation <= escalationHostileReputation) return PlayerEscalation.HOSTILE;
            if (reputation <= escalationWatchReputation) return PlayerEscalation.WATCH;
            return PlayerEscalation.NONE;
        }
    }

    public enum PlayerEscalation { NONE, WATCH, HOSTILE, WAR }

    private static int integer(JsonObject document, String key, int low, int high) throws IOException {
        JsonElement value = document.get(key);
        if (value instanceof JsonPrimitive && ((JsonPrimitive) value).isNumber()) {
            try {
                int number = value.getAsBigDecimal().intValueExact();
                if (number >= low && number <= high) return number;
            } catch (ArithmeticException invalid) {
                // Report the valid range below.
            }
        }
        throw new IOException(key + " must be an integer from " + low + " through " + high);
    }

    private static String hash(byte[] bytes) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
            StringBuilder hex = new StringBuilder(64);
            for (byte value : digest) {
                hex.append(Character.forDigit((value & 255) >>> 4, 16));
                hex.append(Character.forDigit(value & 15, 16));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException failure) {
            throw new IllegalStateException(failure);
        }
    }
}
