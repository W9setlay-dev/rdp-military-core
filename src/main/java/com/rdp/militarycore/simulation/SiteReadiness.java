package com.rdp.militarycore.simulation;

import com.rdp.militarycore.config.ConfigSnapshot;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;

final class SiteReadiness {
    enum State { OPERATIONAL, DEGRADED, RESTRICTED, SUSPENDED, UNAVAILABLE, UNKNOWN }

    private SiteReadiness() {}

    static List<String> inspect(SimulationData data, SimulationData.Site site, ConfigSnapshot.Facility facility,
                                long tick, Predicate<UUID> actorLoaded, Predicate<UUID> impaired,
                                Function<UUID, String> vehicleObservation,
                                Function<String, MilitaryResourceData.Account> resourceAccount) {
        List<String> rows = new ArrayList<>();
        rows.add("Site " + site.id + " owner " + site.owner + " dimension " + site.bounds.dimension + " tick " + tick);
        rows.add("Structure " + infrastructure(data, site) + " condition " + site.condition
                + " bounds " + site.bounds.min + " to " + site.bounds.max);
        rows.add(facility == null ? "Facility UNKNOWN archetype " + site.archetype
                : "Facility " + site.archetype + " configured services " + facility.services);
        rows.add("Site stock " + site.stock + " recorded units");
        if (facility != null) {
            for (String resource : facility.requiredResources) {
                if (!MilitaryResourceData.isResourceId(resource)) {
                    rows.add("Strategic stock " + resource + " UNKNOWN no ledger ID configured");
                    continue;
                }
                MilitaryResourceData.Account account = resourceAccount.apply(resource);
                rows.add("Strategic stock " + resource + " " + resourceState(data, site, account)
                        + (account == null ? " account unavailable" : " " + account.balance + "/" + account.capacity));
            }
        }
        int shown = 0;
        for (SimulationData.Asset asset : data.getAssets()) {
            if (!site.id.equals(asset.siteId)) continue;
            boolean personnel = data.getActor(asset.id) != null;
            if (shown++ == 24) {
                rows.add("Showing up to 24 associated assets");
                break;
            }
            String status = personnel ? personnel(data, site, asset, actorLoaded.test(asset.id), impaired)
                    : equipment(site, asset, vehicleObservation.apply(asset.id));
            rows.add((personnel ? "Personnel " : "Equipment ") + asset.id + " " + asset.role + " " + status);
        }
        if (shown == 0) rows.add("Personnel and equipment UNKNOWN no associated asset records");
        return rows;
    }

    static State infrastructure(SimulationData data, SimulationData.Site site) {
        if (site.condition == SimulationData.SiteCondition.DESTROYED
                || site.condition == SimulationData.SiteCondition.ABANDONED
                || data.getFactionStatus(site.owner) == SimulationData.FactionStatus.EXTINCT) return State.UNAVAILABLE;
        if (site.condition == SimulationData.SiteCondition.CONTESTED) return State.RESTRICTED;
        if (!data.serviceAvailable(site.id)) return State.SUSPENDED;
        return site.authoredTemplate.isEmpty() ? State.UNKNOWN : State.DEGRADED;
    }

    private static State resourceState(SimulationData data, SimulationData.Site site, MilitaryResourceData.Account account) {
        if (account == null) return State.UNKNOWN;
        if (!site.owner.equals(account.owner)) return State.RESTRICTED;
        if (!data.serviceAvailable(site.id)) return State.SUSPENDED;
        return account.balance > 0 ? State.OPERATIONAL : State.DEGRADED;
    }

    private static String personnel(SimulationData data, SimulationData.Site site, SimulationData.Asset asset,
                                    boolean loaded, Predicate<UUID> impaired) {
        if (asset.status == SimulationData.AssetState.RETIRED) return "UNAVAILABLE retired";
        if (!site.owner.equals(asset.owner)) return "RESTRICTED faction differs from facility owner";
        if (!loaded) return "UNKNOWN native entity unconfirmed";
        if (impaired.test(asset.id)) return "SUSPENDED native Call of the Hive effect";
        if (data.isActorCommitted(asset.id) || data.aviationCrewAssigned(asset.id)) return "RESTRICTED committed";
        return "OPERATIONAL enrolled and present";
    }

    private static String equipment(SimulationData.Site site, SimulationData.Asset asset, String observation) {
        if (asset.status == SimulationData.AssetState.RETIRED) return "UNAVAILABLE retired";
        if (!site.owner.equals(asset.owner)) return "RESTRICTED faction differs from facility owner";
        return observation;
    }
}
