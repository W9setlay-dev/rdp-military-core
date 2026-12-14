package com.rdp.militarycore.integration;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.rdp.militarycore.ai.actor.RoutineSchedule;
import com.rdp.militarycore.config.StrictJson;
import com.rdp.militarycore.faction.FactionIds;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class RcSiteConfig {
    static final String FILE = "recurrent-complex-sites.json";

    static boolean supportsFpvType(String type) {
        return "mcheli:fpvof34".equals(type) || "mcheli:fpvskyrusoriz".equals(type);
    }

    static final String STATION = "rdp.site.foundation_field_station";
    static final String FACTORY = "rdp.site.old_factory";
    static final String RELAY = "rdp.site.rduc_relay";
    static final String FARM = "rdp.site.nearby_farmstead";

    enum Autonomy { MANUAL, LOCAL, LINKED }

    final Map<String, Site> sites = new LinkedHashMap<>();
    final Map<String, Site> registeredRosters = new LinkedHashMap<>();
    final Map<String, Site> campaign = new LinkedHashMap<>();
    final List<String> errors = new ArrayList<>();
    final List<DisabledNavalMapping> disabledNavalMappings = new ArrayList<>();

    static RcSiteConfig load(Path path) throws IOException {
        RcSiteConfig config = new RcSiteConfig();
        if (!Files.exists(path)) return config;
        JsonObject root = StrictJson.parseObject(StrictJson.readBytes(path), path.toString());
        checkFields(root, "version", "sites", "registeredRosters");
        if (integer(root.get("version")) != 1 || !root.has("sites") || !root.get("sites").isJsonArray()
                || root.getAsJsonArray("sites").size() > 128) {
            throw new IOException("Expected version 1 and at most 128 sites in " + path);
        }
        Set<String> ids = new LinkedHashSet<>();
        Set<String> stages = new LinkedHashSet<>();
        int row = 0;
        for (JsonElement item : root.getAsJsonArray("sites")) {
            row++;
            try {
                JsonObject source = item.getAsJsonObject();
                if (source.has("naval")) {
                    DisabledNavalMapping naval = new DisabledNavalMapping(source);
                    if (!ids.add(naval.id)) {
                        config.sites.values().removeIf(prior -> prior.id.equals(naval.id));
                        config.disabledNavalMappings.removeIf(prior -> prior.id.equals(naval.id));
                        throw new IllegalArgumentException("Duplicate RC ID or campaign key");
                    }
                    config.disabledNavalMappings.add(naval);
                    continue;
                }
                Site site = new Site(source);
                boolean unique = ids.add(site.id);
                boolean uniqueStage = site.campaign.isEmpty() || stages.add(site.campaign);
                if (!unique || !uniqueStage) {
                    config.sites.values().removeIf(prior -> prior.id.equals(site.id)
                            || (!site.campaign.isEmpty() && prior.campaign.equals(site.campaign)));
                    config.disabledNavalMappings.removeIf(prior -> prior.id.equals(site.id));
                    throw new IllegalArgumentException("Duplicate RC ID or campaign key");
                }
                config.sites.put(site.id, site);
            } catch (RuntimeException failure) {
                config.errors.add("Site row " + row + ": " + failure.getMessage());
            }
        }
        config.sites.values().forEach(site -> {
            if (!site.campaign.isEmpty()) config.campaign.put(site.campaign, site);
        });
        if (root.has("registeredRosters")) {
            if (!root.get("registeredRosters").isJsonArray() || root.getAsJsonArray("registeredRosters").size() > 32) {
                throw new IOException("Expected at most 32 registered site rosters in " + path);
            }
            Set<String> selectors = new LinkedHashSet<>();
            for (JsonElement item : root.getAsJsonArray("registeredRosters")) {
                try {
                    Site site = new Site(item.getAsJsonObject(), true);
                    if (config.registeredRosters.putIfAbsent(site.id, site) != null) {
                        throw new IllegalArgumentException("Duplicate registered roster ID " + site.id);
                    }
                    for (int dimension : site.dimensions) {
                        if (!selectors.add(site.faction + '/' + site.archetype + '/' + dimension)) {
                            throw new IllegalArgumentException("Overlapping registered roster " + site.id);
                        }
                    }
                } catch (RuntimeException failure) {
                    config.errors.add("Registered roster: " + failure.getMessage());
                }
            }
        }
        return config;
    }

    static final class DisabledNavalMapping {
        final String id;
        final List<String> templates = new ArrayList<>();

        DisabledNavalMapping(JsonObject row) {
            checkFields(row, "id", "faction", "facility", "natural", "manual", "optionalTemplate",
                    "dimensions", "naval");
            id = string(row, "id", "[A-Za-z0-9_./:-]{1,192}");
            string(row, "facility", "[a-z][a-z0-9_]{0,47}");
            if (!row.has("faction") || !row.get("faction").isJsonNull()
                    || !row.has("natural") || bool(row, "natural")
                    || !row.has("manual") || !bool(row, "manual")
                    || !row.has("optionalTemplate") || !bool(row, "optionalTemplate")) {
                throw new IllegalArgumentException("Unassigned naval mappings must remain optional, manual, and disabled");
            }
            if (!row.has("dimensions") || !row.get("dimensions").isJsonArray()
                    || row.getAsJsonArray("dimensions").size() < 1
                    || row.getAsJsonArray("dimensions").size() > 32) {
                throw new IllegalArgumentException("Specify 1 to 32 dimensions");
            }
            Set<Integer> dimensions = new LinkedHashSet<>();
            for (JsonElement dimension : row.getAsJsonArray("dimensions")) {
                if (!dimensions.add(integer(dimension))) throw new IllegalArgumentException("Duplicate dimension");
            }
            JsonObject naval = row.getAsJsonObject("naval");
            checkFields(naval, "templates", "commissioning", "factionAssignment");
            if (!"DISABLED".equals(string(naval, "commissioning", "DISABLED"))
                    || !"UNASSIGNED".equals(string(naval, "factionAssignment", "UNASSIGNED"))
                    || !naval.has("templates") || !naval.get("templates").isJsonArray()
                    || naval.getAsJsonArray("templates").size() < 1
                    || naval.getAsJsonArray("templates").size() > 8) {
                throw new IllegalArgumentException("Naval templates must remain disabled and unassigned");
            }
            Set<String> uniqueTemplates = new LinkedHashSet<>();
            for (JsonElement template : naval.getAsJsonArray("templates")) {
                if (template == null || !template.isJsonPrimitive() || !template.getAsJsonPrimitive().isString()
                        || !template.getAsString().matches("[a-z0-9_-]{1,96}\\.rcst")
                        || !uniqueTemplates.add(template.getAsString())) {
                    throw new IllegalArgumentException("Invalid or duplicate optional naval template");
                }
                templates.add(template.getAsString());
            }
        }
    }

    static final class Site {
        final String id;
        final String faction;
        final String archetype;
        final String campaign;
        final Set<Integer> dimensions = new LinkedHashSet<>();
        final boolean natural;
        final boolean manual;
        final boolean optionalTemplate;
        final boolean nativeHbmOil;
        final Map<String, BlockPos> anchors = new LinkedHashMap<>();
        final List<Slot> slots = new ArrayList<>();
        final List<com.rdp.militarycore.warfare.uid.UidAnchor> uid;
        final List<Squad> squads = new ArrayList<>();
        final List<ResourceField> abstractResources = new ArrayList<>();
        final Map<String, Launch> launches = new LinkedHashMap<>();
        final Map<String, Strike> strikes = new LinkedHashMap<>();
        final Autonomy autonomy;
        final Defense defense;
        final Nuclear nuclear;
        final int reportRange;
        final int reportTicks;
        final String link;

        Site(JsonObject row) {
            this(row, false);
        }

        private Site(JsonObject row, boolean registeredRoster) {
            if (registeredRoster) checkFields(row, "id", "faction", "facility", "dimensions", "npcs", "techguns",
                    "wartech", "squads", "autonomy", "defense", "uid");
            else checkFields(row, "id", "faction", "facility", "campaign", "natural", "manual", "dimensions", "anchors",
                    "npcs", "techguns", "wartech", "squads", "launches", "defense", "reports", "nuclear",
                    "abstractResources", "mcheli", "nativeHbmOil", "optionalTemplate", "autonomy", "strikes", "uid");
            id = string(row, "id", "[A-Za-z0-9_./:-]{1,192}");
            faction = FactionIds.requireValid(string(row, "faction", "rdp:[a-z][a-z0-9_]{0,47}"));
            archetype = string(row, "facility", "[a-z][a-z0-9_]{0,47}");
            uid = com.rdp.militarycore.warfare.uid.UidAnchor.parse(row.has("uid") ? row.getAsJsonArray("uid") : null);
            campaign = row.has("campaign") ? string(row, "campaign", "rdp\\.site\\.[a-z_]+") : "";
            natural = bool(row, "natural");
            manual = bool(row, "manual");
            autonomy = Autonomy.valueOf(row.has("autonomy")
                    ? string(row, "autonomy", "MANUAL|LOCAL|LINKED") : "MANUAL");
            optionalTemplate = bool(row, "optionalTemplate");
            boolean optionalSilo = optionalTemplate && row.has("nuclear");
            if (optionalTemplate && (!campaign.isEmpty() || !optionalSilo && (!manual || natural))) {
                throw new IllegalArgumentException("Optional templates must be manual-only or nuclear silo mappings outside the campaign");
            }
            nativeHbmOil = bool(row, "nativeHbmOil");
            for (JsonElement dimension : row.getAsJsonArray("dimensions")) {
                if (!dimensions.add(integer(dimension))) throw new IllegalArgumentException("Duplicate dimension");
            }
            if (dimensions.isEmpty() || dimensions.size() > 32) {
                throw new IllegalArgumentException("Specify 1 to 32 dimensions");
            }
            if (manual && (natural || row.has("campaign"))) {
                throw new IllegalArgumentException("Manual-only mappings cannot enable natural generation or campaigns");
            }
            if (optionalTemplate && (!optionalSilo && row.has("anchors") || row.has("techguns")
                    || row.has("wartech") || row.has("mcheli") || row.has("squads") || row.has("launches")
                    || row.has("defense") || row.has("reports") || row.has("nativeHbmOil")
                    || row.has("abstractResources") || row.has("strikes") || row.has("autonomy") || row.has("uid"))) {
                throw new IllegalArgumentException(
                        "Optional templates cannot enable site capabilities other than their nuclear silo");
            }
            if (!registeredRoster && !natural && campaign.isEmpty() && !manual) {
                throw new IllegalArgumentException("Specify dimensions and at least one placement source");
            }
            if (row.has("anchors")) row.getAsJsonObject("anchors").entrySet().forEach(
                    anchor -> anchors.put(anchor.getKey(), position(anchor.getValue())));
            String[] required;
            switch (campaign) {
                case STATION: required = new String[]{"archive", "actor"}; break;
                case FACTORY: required = new String[]{"survey", "sensor", "repair", "journal"}; break;
                case RELAY: required = new String[]{"console"}; break;
                case FARM: required = new String[]{"home", "shelter", "register"}; break;
                case "": required = new String[0]; break;
                default: throw new IllegalArgumentException("Unknown campaign key " + campaign);
            }
            for (String key : required) {
                if (!anchors.containsKey(key)) throw new IllegalArgumentException("Missing anchor " + key);
            }
            BlockPos repair = anchors.get("repair");
            if (STATION.equals(campaign) && repair != null
                    && (repair.equals(anchors.get("archive")) || repair.equals(anchors.get("actor")))) {
                throw new IllegalArgumentException("Station repair must use a separate window anchor");
            }
            Set<String> slotIds = new LinkedHashSet<>();
            for (String kind : new String[]{"techguns", "wartech", "mcheli", "npcs"}) {
                if (!row.has(kind)) continue;
                if (row.getAsJsonArray(kind).size() > 32) throw new IllegalArgumentException("Too many " + kind + " slots");
                for (JsonElement slot : row.getAsJsonArray(kind)) {
                    Slot parsed = new Slot(slot.getAsJsonObject(), kind.equals("wartech"), false, kind.equals("mcheli"));
                    if (kind.equals("npcs") != parsed.fallbackNpc()) {
                        throw new IllegalArgumentException("CustomNPC and WarTech garrison slots belong in npcs");
                    }
                    if (registeredRoster && !parsed.fallbackNpc() && parsed.existingName.isEmpty()) {
                        throw new IllegalArgumentException("Registered roster vehicle and Techguns slots require existingName");
                    }
                    if (!slotIds.add(parsed.id)) throw new IllegalArgumentException("Duplicate slot " + parsed.id);
                    slots.add(parsed);
                }
            }
            if (row.has("squads")) {
                if (!row.get("squads").isJsonArray() || row.getAsJsonArray("squads").size() > 8) {
                    throw new IllegalArgumentException("Expected at most 8 configured squads");
                }
                Set<String> squadIds = new LinkedHashSet<>();
                Set<String> assignedSlots = new LinkedHashSet<>();
                for (JsonElement element : row.getAsJsonArray("squads")) {
                    Squad squad = new Squad(element.getAsJsonObject(), slots, assignedSlots);
                    if (!squadIds.add(squad.id)) throw new IllegalArgumentException("Duplicate squad " + squad.id);
                    squads.add(squad);
                }
            }
            if (row.has("abstractResources")) {
                if (!row.get("abstractResources").isJsonArray()
                        || row.getAsJsonArray("abstractResources").size() > 8) {
                    throw new IllegalArgumentException("Expected at most 8 abstract resource accounts");
                }
                Set<String> resources = new LinkedHashSet<>();
                for (JsonElement element : row.getAsJsonArray("abstractResources")) {
                    ResourceField field = new ResourceField(element.getAsJsonObject());
                    if (!resources.add(field.resource)) {
                        throw new IllegalArgumentException("Duplicate abstract resource " + field.resource);
                    }
                    abstractResources.add(field);
                }
            }
            if (nativeHbmOil) {
                boolean hasTroop = slots.stream().anyMatch(slot -> !slot.vehicle);
                boolean hasVehicle = slots.stream().anyMatch(slot -> slot.vehicle);
                if (!natural || manual || !FactionIds.RDUC.equals(faction) || !abstractResources.isEmpty()
                        || !hasTroop || !hasVehicle) {
                    throw new IllegalArgumentException("Native HBM oil sites require a natural RDUC mapping, "
                            + "no abstract oil account, and at least one troop and vehicle slot");
                }
            }
            if (row.has("launches")) {
                if (row.getAsJsonArray("launches").size() > 8) throw new IllegalArgumentException("Too many launch events");
                for (JsonElement item : row.getAsJsonArray("launches")) {
                    Launch launch = new Launch(item.getAsJsonObject());
                    if (launches.putIfAbsent(launch.id, launch) != null) {
                        throw new IllegalArgumentException("Duplicate launch event " + launch.id);
                    }
                }
            }
            if (row.has("strikes")) {
                if (!natural || (!FactionIds.RDUC.equals(faction) && !"rdp:chaos_insurgency".equals(faction))
                        || row.getAsJsonArray("strikes").size() > 8) {
                    throw new IllegalArgumentException("Site strikes require a natural RDUC or Chaos mapping "
                            + "and at most 8 strike definitions");
                }
                for (JsonElement item : row.getAsJsonArray("strikes")) {
                    Strike strike = new Strike(item.getAsJsonObject());
                    if (strikes.putIfAbsent(strike.id, strike) != null) {
                        throw new IllegalArgumentException("Duplicate site strike " + strike.id);
                    }
                }
            }
            nuclear = row.has("nuclear") ? new Nuclear(row.getAsJsonObject("nuclear")) : null;
            if (nuclear != null && !anchors.containsKey("nuclear_silo")) {
                throw new IllegalArgumentException("Nuclear site requires a nuclear_silo anchor");
            }
            defense = row.has("defense") ? new Defense(row.getAsJsonObject("defense"), slots) : null;
            JsonObject reports = row.has("reports") ? row.getAsJsonObject("reports") : new JsonObject();
            checkFields(reports, "range", "ticks", "link");
            reportRange = bounded(reports, "range", 0, 64);
            reportTicks = bounded(reports, "ticks", reportRange == 0 ? 0 : 200, 1200);
            link = reports.has("link") ? string(reports, "link", "[a-z0-9_.-]{1,48}") : "";
            if (!link.isEmpty() && (!anchors.containsKey("radio") || reportRange == 0 || reportTicks == 0)) {
                throw new IllegalArgumentException("A radio link requires a radio anchor and enabled reports");
            }
            if (autonomy == Autonomy.LINKED && (defense == null || link.isEmpty())) {
                throw new IllegalArgumentException("Linked defense autonomy requires a defense and radio link");
            }
        }

        List<BlockPos> offsets() {
            List<BlockPos> result = new ArrayList<>(anchors.values());
            uid.forEach(anchor -> result.add(anchor.offset));
            slots.forEach(slot -> slot.addOffsets(result));
            launches.values().forEach(launch -> launch.slots.forEach(slot -> slot.addOffsets(result)));
            return Collections.unmodifiableList(result);
        }
    }

    static final class Squad {
        final String id;
        final Set<String> members = new LinkedHashSet<>();

        Squad(JsonObject row, List<Slot> slots, Set<String> assignedSlots) {
            checkFields(row, "id", "members");
            id = string(row, "id", "[a-z][a-z0-9_]{0,31}");
            JsonElement memberRows = row.get("members");
            if (memberRows == null || !memberRows.isJsonArray()
                    || memberRows.getAsJsonArray().size() == 0 || memberRows.getAsJsonArray().size() > 32) {
                throw new IllegalArgumentException("A configured squad needs 1 to 32 actor slots");
            }
            for (JsonElement element : memberRows.getAsJsonArray()) {
                if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()
                        || !element.getAsString().matches("[a-z][a-z0-9_]{0,31}")) {
                    throw new IllegalArgumentException("Invalid configured squad member");
                }
                String member = element.getAsString();
                boolean actorSlot = slots.stream().anyMatch(slot -> slot.id.equals(member) && !slot.vehicle);
                if (!actorSlot || !members.add(member) || !assignedSlots.add(member)) {
                    throw new IllegalArgumentException("Unknown, duplicate, or non-actor squad slot " + member);
                }
            }
        }
    }

    static final class ResourceField {
        final String resource;
        final long initialReserve;
        final long capacity;
        final long unitsPerInterval;
        final long intervalTicks;

        ResourceField(JsonObject row) {
            checkFields(row, "resource", "initialReserve", "capacity", "unitsPerInterval", "intervalTicks");
            resource = string(row, "resource", "[a-z0-9_.-]+:[a-z0-9_./-]+");
            initialReserve = boundedLong(row, "initialReserve", 0, 1_000_000_000_000L);
            capacity = boundedLong(row, "capacity", 1, 1_000_000_000_000L);
            unitsPerInterval = boundedLong(row, "unitsPerInterval", 0, 1_000_000_000_000L);
            intervalTicks = boundedLong(row, "intervalTicks", 1, 72_000);
            if (initialReserve > 0 && unitsPerInterval == 0
                    || initialReserve == 0 && unitsPerInterval != 0) {
                throw new IllegalArgumentException("Finite resource reserve and extraction rate must agree");
            }
        }
    }

    static final class Slot {
        final String id;
        final String type;
        final String role;
        final BlockPos offset;
        final EnumFacing facing;
        final boolean vehicle;
        final BlockPos waypoint;
        final RoutineSchedule routine;
        final int initialPower;
        final int interceptors;
        final int ammunition;

        final McHeliGround.Duty duty;
        final BlockPos frontline;
        final String texture;
        final int gunnerSeat;
        final String existingName;
        final String cloneName;
        final int cloneTab;
        final String garrisonRole;

        Slot(JsonObject row, boolean vehicle, boolean drone) {
            this(row, vehicle, drone, false);
        }

        Slot(JsonObject row, boolean vehicle, boolean drone, boolean mcheli) {
            if (mcheli) checkFields(row, "id", "type", "offset", "facing", "duty", "frontline",
                    "texture", "gunnerSeat", "fuel", "rounds", "existingName");
            else if (drone) checkFields(row, "id", "offset", "facing", "waypoint");
            else if (vehicle) checkFields(row, "id", "type", "offset", "facing", "initialPower",
                    "interceptors", "ammunition", "routine", "existingName");
            else checkFields(row, "id", "type", "role", "offset", "facing", "routine",
                    "existingName", "clone", "cloneTab", "garrisonRole");
            this.vehicle = vehicle || drone || mcheli;
            duty = mcheli ? McHeliGround.Duty.valueOf(string(row, "duty",
                    "PARKED|TURRET|FRONTLINE|AIR_PATROL|FPV|INTERCEPTOR|TRANSPORT")) : null;
            frontline = mcheli && row.has("frontline") ? position(row.get("frontline")) : null;
            texture = mcheli && row.has("texture") ? string(row, "texture", "[a-z0-9_.-]{1,96}") : "";
            gunnerSeat = mcheli && row.has("gunnerSeat") ? bounded(row, "gunnerSeat", 0, 15) : -1;
            if (mcheli && ((duty == McHeliGround.Duty.FRONTLINE || duty == McHeliGround.Duty.AIR_PATROL
                    || duty == McHeliGround.Duty.FPV || duty == McHeliGround.Duty.INTERCEPTOR || duty == McHeliGround.Duty.TRANSPORT) != (frontline != null)
                    || (duty == McHeliGround.Duty.TURRET && gunnerSeat < 0)
                    || ((duty == McHeliGround.Duty.PARKED || duty == McHeliGround.Duty.TRANSPORT) && gunnerSeat >= 0)
                    || (duty == McHeliGround.Duty.FPV && (gunnerSeat >= 0 || bounded(row, "rounds", 0, 4000) != 1))
                    || (duty == McHeliGround.Duty.INTERCEPTOR && (gunnerSeat >= 0
                        || bounded(row, "rounds", 0, 4000) < 1 || bounded(row, "rounds", 0, 4000) > 6))
                    || (row.has("rounds") && gunnerSeat < 0 && duty != McHeliGround.Duty.FPV
                        && duty != McHeliGround.Duty.INTERCEPTOR))) {
                throw new IllegalArgumentException("McHeliCE duty, frontline marker, gunner seat or rounds conflict");
            }
            waypoint = drone ? position(row.get("waypoint")) : null;
            id = string(row, "id", "[a-z][a-z0-9_]{0,31}");
            type = drone ? "RECON_UAV" : string(row, "type", mcheli ? "mcheli:[a-z0-9_./-]+" : vehicle
                    ? "[A-Z][A-Z0-9_]{0,63}" : "techguns:[a-z0-9_./-]+|customnpcs:customnpc|wartecmod:garrison_npc");
            existingName = row.has("existingName") ? string(row, "existingName", "[^\\p{Cntrl}]{1,96}") : "";
            cloneName = row.has("clone") ? string(row, "clone", "[\\p{L}\\p{N}_ -]{1,80}") : "";
            cloneTab = bounded(row, "cloneTab", 0, 19);
            garrisonRole = row.has("garrisonRole") ? string(row, "garrisonRole", "[A-Z_]{1,32}") : "";
            if ((row.has("cloneTab") && cloneName.isEmpty())
                    || (!cloneName.isEmpty() && !"customnpcs:customnpc".equals(type))
                    || (!garrisonRole.isEmpty() && !"wartecmod:garrison_npc".equals(type))
                    || (fallbackNpc() && existingName.isEmpty() && cloneName.isEmpty() && garrisonRole.isEmpty())) {
                throw new IllegalArgumentException("Native NPC slot requires an authored name, CustomNPC clone, or WarTech role");
            }
            if (mcheli && duty == McHeliGround.Duty.FPV && !supportsFpvType(type)) {
                throw new IllegalArgumentException("FPV duty requires a verified registered FPV model");
            }
            if (mcheli && duty == McHeliGround.Duty.INTERCEPTOR && !"mcheli:ah-6x".equals(type)) {
                throw new IllegalArgumentException("Interceptor duty requires the verified native AH-6X AA loadout");
            }
            role = drone ? "recon_drone" : mcheli ? "mcheli_" + duty.name().toLowerCase(java.util.Locale.ROOT)
                    : vehicle ? "parked_vehicle" : string(row, "role", "[a-z][a-z0-9_]{0,31}");
            initialPower = mcheli ? bounded(row, "fuel", 0, 32000) : vehicle ? bounded(row, "initialPower", 0, 1_200_000) : 0;
            interceptors = vehicle ? bounded(row, "interceptors", 0, "PANTSIR_S2".equals(type) ? 12 : 8) : 0;
            ammunition = mcheli ? bounded(row, "rounds", 0, 4000) : vehicle ? bounded(row, "ammunition", 0, 16) : 0;
            if (interceptors > 0 && !("BUK_M3".equals(type) || "OSA".equals(type)
                    || "TOR_M1".equals(type) || "PANTSIR_S2".equals(type))) {
                throw new IllegalArgumentException("Interceptors require BUK_M3, OSA, TOR_M1 or PANTSIR_S2");
            }
            if (!mcheli && ammunition > 0 && !("GRAD".equals(type) || "SMERCH".equals(type)
                    || "URAGAN".equals(type))) {
                throw new IllegalArgumentException("Ammunition is only supported for configured MLRS slots");
            }
            offset = position(row.get("offset"));
            facing = EnumFacing.byName(string(row, "facing", "north|south|east|west"));
            JsonObject schedule = row.has("routine") ? row.getAsJsonObject("routine") : null;
            if (schedule != null && (this.vehicle || schedule.entrySet().size() != 2
                    || !schedule.has("duty") || !schedule.has("rest"))) {
                throw new IllegalArgumentException("Actor routine requires exactly duty and rest offsets");
            }
            routine = schedule == null ? null
                    : new RoutineSchedule(position(schedule.get("duty")), position(schedule.get("rest")));
        }

        boolean fallbackNpc() {
            return "customnpcs:customnpc".equals(type) || "wartecmod:garrison_npc".equals(type);
        }

        void addOffsets(List<BlockPos> result) {
            result.add(offset);
            if (waypoint != null) result.add(waypoint);
            if (frontline != null) result.add(frontline);
            if (routine != null) {
                result.add(routine.duty);
                result.add(routine.rest);
            }
        }
    }

    static final class Nuclear {
        final String targetTemplate;
        final int maxLaunches;
        final int cooldownTicks;
        final boolean doomsday;
        final boolean hostileRecon;

        Nuclear(JsonObject row) {
            checkFields(row, "targetTemplate", "maxLaunches", "cooldownTicks", "missile", "trigger");
            doomsday = row.has("missile") && "DOOMSDAY".equals(string(row, "missile", "NUCLEAR|DOOMSDAY"));
            hostileRecon = row.has("trigger") && "HOSTILE_RECON".equals(string(row, "trigger", "HOSTILE_RECON"));
            if (hostileRecon && !doomsday) throw new IllegalArgumentException("Hostile recon requires a Doomsday silo");
            targetTemplate = string(row, "targetTemplate", "[A-Za-z0-9_./:-]{1,192}");
            maxLaunches = positive(row, "maxLaunches", 1, 8);
            cooldownTicks = positive(row, "cooldownTicks", 24_000, 1_728_000);
        }
    }

    static final class Strike {
        final String id;
        final String provider;
        final int initialStock;
        final int maxLaunches;
        final int cooldownTicks;
        final int maxRange;
        final String signature;

        Strike(JsonObject row) {
            checkFields(row, "id", "provider", "initialStock", "maxLaunches", "cooldownTicks", "maxRange");
            id = string(row, "id", "[a-z][a-z0-9_]{0,31}");
            provider = string(row, "provider", "WARTECH_ISKANDER");
            initialStock = positive(row, "initialStock", 1, 8);
            maxLaunches = positive(row, "maxLaunches", 1, 8);
            cooldownTicks = positive(row, "cooldownTicks", 24_000, 1_728_000);
            maxRange = positive(row, "maxRange", 512, 2_048);
            if (maxLaunches > initialStock) {
                throw new IllegalArgumentException("Site strike launch limit exceeds its finite initial stock");
            }
            signature = RegisteredSites.uuid(row.toString()).toString();
        }
    }

    static final class Defense {
        final String network;
        final int territoryRadius;
        final int linkRange;
        final Set<String> pads = new LinkedHashSet<>();

        Defense(JsonObject row, List<Slot> slots) {
            checkFields(row, "network", "territoryRadius", "linkRange", "pads");
            network = string(row, "network", "[a-z][a-z0-9_]{0,31}");
            territoryRadius = bounded(row, "territoryRadius", 0, 512);
            linkRange = positive(row, "linkRange", 512, 1024);
            for (JsonElement element : row.getAsJsonArray("pads")) {
                String pad = element.getAsString();
                if (!pads.add(pad) || slots.stream().noneMatch(slot -> slot.id.equals(pad) && slot.vehicle
                        && (WarTechProvider.isRadarType(slot.type) || "BUK_M3".equals(slot.type) || "OSA".equals(slot.type)
                        || "TOR_M1".equals(slot.type) || "PANTSIR_S2".equals(slot.type)))) {
                    throw new IllegalArgumentException("Invalid defense pad " + pad);
                }
            }
            if (pads.isEmpty()) throw new IllegalArgumentException("Defense requires a radar or interceptor pad");
        }
    }

    static final class Launch {
        final String id;
        final boolean intrusion;
        final int radius;
        final int maxWaves;
        final int cooldown;
        final int windowTicks;
        final List<Slot> slots = new ArrayList<>();
        final String signature;

        Launch(JsonObject row) {
            checkFields(row, "id", "trigger", "radius", "maxWaves", "cooldownTicks", "windowTicks", "troops", "drones");
            id = string(row, "id", "[a-z][a-z0-9_]{0,31}");
            intrusion = "intrusion".equals(string(row, "trigger", "manual|intrusion"));
            radius = positive(row, "radius", 64, 128);
            maxWaves = positive(row, "maxWaves", 1, 16);
            cooldown = positive(row, "cooldownTicks", 1200, 72000);
            windowTicks = row.has("windowTicks") ? positive(row, "windowTicks", 600, 72000) : 0;
            Set<String> ids = new LinkedHashSet<>();
            for (String kind : new String[]{"troops", "drones"}) {
                if (!row.has(kind)) continue;
                for (JsonElement item : row.getAsJsonArray(kind)) {
                    Slot slot = new Slot(item.getAsJsonObject(), false, "drones".equals(kind));
                    if (!ids.add(slot.id)) throw new IllegalArgumentException("Duplicate launch slot " + slot.id);
                    slots.add(slot);
                }
            }
            if (slots.isEmpty() || slots.size() > 8) throw new IllegalArgumentException("Launch events need 1 to 8 slots");
            signature = RegisteredSites.uuid(row.toString()).toString();
        }
    }

    private static void checkFields(JsonObject row, String... allowed) {
        for (Map.Entry<String, JsonElement> entry : row.entrySet()) {
            if ("$comment".equals(entry.getKey())) {
                string(row, "$comment", "(?s).*");
            } else if (!java.util.Arrays.asList(allowed).contains(entry.getKey())) {
                throw new IllegalArgumentException("Unknown RC setting " + entry.getKey());
            }
        }
    }

    private static int positive(JsonObject row, String key, int fallback, int max) {
        int value = bounded(row, key, fallback, max);
        if (value == 0) throw new IllegalArgumentException(key + " must be positive");
        return value;
    }

    private static boolean bool(JsonObject row, String key) {
        if (!row.has(key)) return false;
        JsonElement value = row.get(key);
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) {
            throw new IllegalArgumentException("Expected boolean " + key);
        }
        return value.getAsBoolean();
    }

    private static BlockPos position(JsonElement value) {
        if (!value.isJsonArray() || value.getAsJsonArray().size() != 3) {
            throw new IllegalArgumentException("Expected an offset [x,y,z]");
        }
        return new BlockPos(integer(value.getAsJsonArray().get(0)), integer(value.getAsJsonArray().get(1)),
                integer(value.getAsJsonArray().get(2)));
    }

    private static int bounded(JsonObject row, String key, int defaultValue, int max) {
        int value = row.has(key) ? integer(row.get(key)) : defaultValue;
        if (value < 0 || value > max) throw new IllegalArgumentException("Invalid " + key);
        return value;
    }

    private static long boundedLong(JsonObject row, String key, long min, long max) {
        JsonElement element = row.get(key);
        if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException("Expected an integer " + key);
        }
        long value;
        try {
            value = element.getAsBigDecimal().longValueExact();
        } catch (ArithmeticException failure) {
            throw new IllegalArgumentException("Invalid " + key, failure);
        }
        if (value < min || value > max) throw new IllegalArgumentException("Invalid " + key);
        return value;
    }

    private static int integer(JsonElement value) {
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException("Expected an integer");
        }
        return value.getAsBigDecimal().intValueExact();
    }

    private static String string(JsonObject row, String key, String pattern) {
        JsonElement value = row.get(key);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()
                || !value.getAsString().matches(pattern)) {
            throw new IllegalArgumentException("Invalid " + key);
        }
        return value.getAsString();
    }
}

