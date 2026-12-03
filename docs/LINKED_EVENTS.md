# Linked faction events

Put a linked event in the same `config/rdp-military-core/events` directory as its action definitions. Use `/faction config validate` to check the candidate and `/faction config reload` to publish it. Version 1 action files and version 2 legacy envelopes still load. An action's `enabled` flag controls its standalone schedule. The linked template has its own `enabled` flag and can refer to an action with its standalone schedule disabled.

```json
{
  "schemaVersion": 3,
  "id": "rduc-flood-response",
  "enabled": false,
  "faction": "rdp:rduc",
  "dimension": 0,
  "trigger": "PHASE",
  "value": "flood:INUNDATION",
  "timeoutTicks": 4800,
  "steps": [
    {
      "id": "deploy",
      "action": "late-game-air-defense-network",
      "stockCost": 2,
      "onSuccess": "respond"
    },
    {
      "id": "respond",
      "action": "hbm-generic-missile",
      "stockCost": 1
    }
  ]
}
```

The first listed step is the entry point. Each step names an existing action in the same faction and dimension. Set `onSuccess` to continue after all native receipts arrive and `onUnavailable` to continue when the step could not be admitted. Both fields are optional. Use one to twelve steps. References must be reachable from the entry point, and cycles are rejected. The overall deadline includes each action's `delayTicks`.

Available triggers are `PHASE` with a phase ID, `MISSION_COMPLETED` with a mission definition ID, and `NATIVE_OUTCOME` with the ID of an upstream linked template in the same faction and dimension. `PLAYER_INCIDENT`, `FACTION_RECON`, and `HBM_INTERCEPTION` take no value. HBMCE supplies the interception trigger when an authorized ABM reduces its assigned hostile missile to zero health. An incident template may restrict admission with `maximumReputation` from −100 to 0. Eligible incident and recon templates compete for one response per source. Verified completions increase the preference for that template within the faction.

Each step reserves stock from a loaded, operational site owned by the template faction. Static actions take their origin from the action definition. For an HBMCE generic missile, set `ownedHbmPad` to `true` to require a loaded native round and to check its consumption. Add `siteOrigin` to select a ready pad belonging to the incident site or a nearby eligible site. `siteOrigin` on a recon step selects a launch point above the selected site. Incident MLRS steps use the incident site's enrolled launcher and its own native ammunition.

Operators can run `/faction events` for active instance IDs and `/faction events status <instance-uuid>` for a specific instance. An instance uses the template and action revisions it was admitted with. Changed or removed definitions cancel queued work. Work that crossed the dispatch boundary can enter `RECONCILE_NEEDED` when receipts are missing. The scheduler keeps the recorded dispatch identity and avoids replaying an ambiguous native call.

Impact receipts come from the pinned HBMCE generic missile and WarTech missile provider, including WarTech cruise missiles, Iskander, Geran and assigned MLRS rounds. The launcher rechecks the incident before firing. Mobile artillery uses a live deployment receipt. Air-defense network deployment requires the registered graph and all expected native nodes. Linked WarTech UAV and MQ9 group steps dispatch observation missions and wait for every native mission to produce survey data. Player-targeted payload steps require a verified owned native reservation.

The Lab overlay enables RDUC and Chaos incident and recon templates in dimension 0. RDUC can fall back through its assigned MLRS variants, a loaded HBMCE pad, and a recon flight. Chaos follows up with reconnaissance. HBMCE interceptions can trigger RDUC reconnaissance.

In the V3 sites profile, `war_operating_radius_blocks` accepts 0 to 128 and defaults to 0. It extends the site engagement area for formal war while preserving other factions' claims. Informal hostility stays within the site. A pending formal warning, ceasefire, or truce holds player engagement.
