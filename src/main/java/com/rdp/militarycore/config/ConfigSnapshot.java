package com.rdp.militarycore.config;

import com.rdp.militarycore.faction.FactionRelation;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

/** Validated runtime definitions and the revision they were loaded from. */
public final class ConfigSnapshot {
    public final String revision;
    public final Map<String, Faction> factions;
    public final Map<String, String> factionAliases;
    public final Map<String, String> siteOwners;
    private final Map<String, FactionRelation> initialRelations;
    public final int strategicUpdateTicks;
    public final int tacticalUpdateTicks;
    public final int maxActiveOperationsGlobal;
    public final int maxActiveOperationsPerDimension;
    public final int maxEventQueueEntries;

    ConfigSnapshot(String revision, Map<String, Faction> factions, Map<String, String> factionAliases,
                   Map<String, String> siteOwners, Map<String, FactionRelation> initialRelations,
                   int strategicUpdateTicks, int tacticalUpdateTicks, int maxActiveOperationsGlobal,
                   int maxActiveOperationsPerDimension, int maxEventQueueEntries) {
        this.revision = revision;
        this.factions = Collections.unmodifiableMap(new TreeMap<>(factions));
        this.factionAliases = Collections.unmodifiableMap(new TreeMap<>(factionAliases));
        this.siteOwners = Collections.unmodifiableMap(new TreeMap<>(siteOwners));
        this.initialRelations = Collections.unmodifiableMap(new TreeMap<>(initialRelations));
        this.strategicUpdateTicks = strategicUpdateTicks;
        this.tacticalUpdateTicks = tacticalUpdateTicks;
        this.maxActiveOperationsGlobal = maxActiveOperationsGlobal;
        this.maxActiveOperationsPerDimension = maxActiveOperationsPerDimension;
        this.maxEventQueueEntries = maxEventQueueEntries;
    }

    public String normalizeFactionId(String id) {
        return factionAliases.getOrDefault(id, id);
    }

    public FactionRelation initialRelation(String first, String second) {
        String pair = first.compareTo(second) <= 0 ? first + "|" + second : second + "|" + first;
        return initialRelations.getOrDefault(pair, FactionRelation.NEUTRAL);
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
}
