package com.rdp.militarycore.config;

import com.rdp.militarycore.faction.FactionRelation;
import com.rdp.militarycore.faction.MissionEligibility.Parties;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Validated runtime definitions and the revision they were loaded from. */
public final class ConfigSnapshot {
    public final String revision;
    public final Map<String, Faction> factions;
    public final Map<String, String> factionAliases;
    public final Map<String, Facility> facilities;
    public final Map<String, Mission> missions;
    public final Map<String, StructureBinding> structures;
    private final Map<String, FactionRelation> initialRelations;
    public final int strategicUpdateTicks;
    public final int tacticalUpdateTicks;
    public final int maxActiveOperationsGlobal;
    public final int maxActiveOperationsPerDimension;
    public final int maxEventQueueEntries;

    ConfigSnapshot(String revision, Map<String, Faction> factions, Map<String, String> factionAliases,
                   Map<String, Facility> facilities, Map<String, Mission> missions,
                   Map<String, StructureBinding> structures,
                   Map<String, FactionRelation> initialRelations,
                   int strategicUpdateTicks, int tacticalUpdateTicks, int maxActiveOperationsGlobal,
                   int maxActiveOperationsPerDimension, int maxEventQueueEntries) {
        this.revision = revision;
        this.factions = Collections.unmodifiableMap(new TreeMap<>(factions));
        this.factionAliases = Collections.unmodifiableMap(new TreeMap<>(factionAliases));
        this.facilities = Collections.unmodifiableMap(new TreeMap<>(facilities));
        this.missions = Collections.unmodifiableMap(new TreeMap<>(missions));
        this.structures = Collections.unmodifiableMap(new TreeMap<>(structures));
        this.initialRelations = Collections.unmodifiableMap(new TreeMap<>(initialRelations));
        this.strategicUpdateTicks = strategicUpdateTicks;
        this.tacticalUpdateTicks = tacticalUpdateTicks;
        this.maxActiveOperationsGlobal = maxActiveOperationsGlobal;
        this.maxActiveOperationsPerDimension = maxActiveOperationsPerDimension;
        this.maxEventQueueEntries = maxEventQueueEntries;
    }

    public String normalizeFactionId(String id) {
        if (id == null) return null;
        if (id.startsWith("rdp:")) {
            String path = id.substring("rdp:".length());
            return "rdp:" + factionAliases.getOrDefault(path, path);
        }
        return factionAliases.getOrDefault(id, id);
    }

    public FactionRelation initialRelation(String first, String second) {
        String normalizedFirst = relationFactionKey(first);
        String normalizedSecond = relationFactionKey(second);
        String pair = normalizedFirst.compareTo(normalizedSecond) <= 0
                ? normalizedFirst + "|" + normalizedSecond : normalizedSecond + "|" + normalizedFirst;
        return initialRelations.getOrDefault(pair, FactionRelation.NEUTRAL);
    }

    private String relationFactionKey(String id) {
        String normalized = normalizeFactionId(id);
        return normalized.startsWith("rdp:") ? normalized.substring("rdp:".length()) : normalized;
    }

    public static final class Faction {
        public final String id;
        public final String displayName;
        public final int defaultReputation;
        public final int defaultTrust;

        Faction(String id, String displayName, int defaultReputation, int defaultTrust) {
            this.id = id;
            this.displayName = displayName;
            this.defaultReputation = defaultReputation;
            this.defaultTrust = defaultTrust;
        }
    }

    public static final class Facility {
        public final String owner;
        public final String category;
        public final List<String> services;
        public final List<String> requiredResources;
        public final int personnelSlots;
        public final int assetSlots;
        public final boolean supportsCapture;

        Facility(String owner, String category, List<String> services, List<String> requiredResources,
                 int personnelSlots, int assetSlots, boolean supportsCapture) {
            this.owner = owner;
            this.category = category;
            this.services = Collections.unmodifiableList(new ArrayList<>(services));
            this.requiredResources = Collections.unmodifiableList(new ArrayList<>(requiredResources));
            this.personnelSlots = personnelSlots;
            this.assetSlots = assetSlots;
            this.supportsCapture = supportsCapture;
        }
    }

    public static final class Mission {
        public final String owner;
        public final Parties parties;
        public final String type;
        public final int minimumReputation;
        public final int minimumTrust;
        public final int deadlineTicks;
        public final boolean enabled;
        public final List<String> siteCategories;
        public final List<String> objectives;
        public final int reputationReward;
        public final int trustReward;
        public final int creditReward;
        public final int cooldownTicks;

        Mission(String owner, String sponsor, String beneficiary, String payoutAuthority, String type,
                int minimumReputation, int minimumTrust, int deadlineTicks,
                boolean enabled, List<String> siteCategories,
                List<String> objectives, int reputationReward, int trustReward, int creditReward, int cooldownTicks) {
            this.owner = owner;
            this.parties = new Parties(
                    "rdp:" + owner, "rdp:" + sponsor, "rdp:" + beneficiary, "rdp:" + payoutAuthority);
            this.type = type;
            this.minimumReputation = minimumReputation;
            this.minimumTrust = minimumTrust;
            this.deadlineTicks = deadlineTicks;
            this.enabled = enabled;
            this.siteCategories = Collections.unmodifiableList(new ArrayList<>(siteCategories));
            this.objectives = Collections.unmodifiableList(new ArrayList<>(objectives));
            this.reputationReward = reputationReward;
            this.trustReward = trustReward;
            this.creditReward = creditReward;
            this.cooldownTicks = cooldownTicks;
        }
    }

    public static final class StructureBinding {
        public final String templateId;
        public final String ownerFaction;
        public final String siteArchetype;
        public final int claimPaddingBlocks;

        StructureBinding(String templateId, String ownerFaction, String siteArchetype, int claimPaddingBlocks) {
            this.templateId = templateId;
            this.ownerFaction = ownerFaction;
            this.siteArchetype = siteArchetype;
            this.claimPaddingBlocks = claimPaddingBlocks;
        }
    }
}
