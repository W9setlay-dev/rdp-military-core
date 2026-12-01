package com.rdp.militarycore.simulation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Predicate;

/** A point-in-time capacity report assembled from the owned sites and verified actor roster. */
final class FactionCapacity {
    private enum Readiness { AVAILABLE, COMMITTED, UNCONFIRMED, LOST }

    private final Map<Integer, Territory> territories = new TreeMap<>();

    static List<String> inspect(SimulationData data, String faction, long now,
                                Predicate<UUID> actorLoaded, Predicate<UUID> liveServices) {
        FactionCapacity capacity = new FactionCapacity();
        for (SimulationData.Site site : data.getSites()) {
            if (!faction.equals(site.owner)) continue;
            Territory territory = capacity.in(site.bounds.dimension);
            territory.sites++;
            if (data.canUseSite(site.id)) territory.operating++;
            territory.facilities.merge(SiteReadiness.infrastructure(data, site), 1, Integer::sum);
            territory.recordedStock += site.stock;
            if (data.serviceAvailable(site.id) && liveServices.test(site.id)) {
                territory.accessibleStock += site.stock;
                if (data.getCheckpoint(site.id) != null) territory.poweredCheckpoints++;
            }
        }
        for (SimulationData.Asset asset : data.getAssets()) {
            if (!faction.equals(asset.owner) || data.getActor(asset.id) == null) continue;
            Territory territory = capacity.in(asset.dimension);
            String role = asset.role;
            if (asset.status == SimulationData.AssetState.RETIRED) {
                territory.observe(role, Readiness.LOST);
            } else if (asset.status != SimulationData.AssetState.ACTIVE || !actorLoaded.test(asset.id)) {
                territory.observe(role, Readiness.UNCONFIRMED);
            } else if (data.isActorCommitted(asset.id) || data.aviationCrewAssigned(asset.id)) {
                territory.observe(role, Readiness.COMMITTED);
            } else {
                territory.observe(role, Readiness.AVAILABLE);
            }
        }
        List<String> output = new ArrayList<>();
        output.add(faction + " status " + data.getFactionStatus(faction) + " at tick " + now
                + " across " + capacity.territories.size() + " recorded dimensions");
        capacity.territories.entrySet().stream().limit(16).forEach(row -> row.getValue().describe(row.getKey(), output));
        return output;
    }

    private Territory in(int dimension) {
        return territories.computeIfAbsent(dimension, ignored -> new Territory());
    }

    private static final class Territory {
        int sites;
        int operating;
        int recordedStock;
        int accessibleStock;
        int poweredCheckpoints;
        final Map<SiteReadiness.State, Integer> facilities = new java.util.EnumMap<>(SiteReadiness.State.class);
        final Map<String, int[]> roles = new TreeMap<>();

        void observe(String role, Readiness readiness) {
            roles.computeIfAbsent(role, ignored -> new int[Readiness.values().length])[readiness.ordinal()]++;
        }

        void describe(int dimension, List<String> output) {
            output.add("Dimension " + dimension + " operating sites " + operating + "/" + sites
                    + ", serviceable ledger stock " + accessibleStock + "/" + recordedStock
                    + ", powered commissioned checkpoints " + poweredCheckpoints);
            roles.entrySet().stream().limit(16).forEach(row -> {
                int[] counts = row.getValue();
                output.add(row.getKey() + " present and uncommitted " + counts[Readiness.AVAILABLE.ordinal()]
                        + ", committed " + counts[Readiness.COMMITTED.ordinal()]
                        + ", unconfirmed " + counts[Readiness.UNCONFIRMED.ordinal()]
                        + ", retired " + counts[Readiness.LOST.ordinal()]);
            });
            output.add("Facility evidence " + facilities + ". Use /faction site readiness <site-uuid> for live details.");
        }
    }
}
