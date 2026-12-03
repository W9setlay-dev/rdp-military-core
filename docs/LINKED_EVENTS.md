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

Available triggers are `PHASE` with a phase ID, `PLAYER_INCIDENT` and `FACTION_RECON` without a value, `MISSION_COMPLETED` with a mission definition ID, and `NATIVE_OUTCOME` with the ID of another linked template in the same faction and dimension. Only a committed completion triggers `NATIVE_OUTCOME`. Configure each action's origin inside a loaded, operational site owned by the template faction. The step reserves a finite amount of site stock before dispatch. This stock is the Military Core site supply account. For an HBMCE generic missile action, set `ownedHbmPad` to `true` and use the pad's block coordinates as the action origin. This mode requires native ammunition and records the launch only when the provider spawns the expected entity and consumes its loaded round. It is required for linked HBMCE responses to eligible player incidents.

Operators can run `/faction events` for active instance IDs and `/faction events status <instance-uuid>` for a specific instance. An instance uses the template and action revisions it was admitted with. Changed or removed definitions cancel queued work. Work that crossed the dispatch boundary can enter `RECONCILE_NEEDED` when receipts are missing. The scheduler keeps the recorded dispatch identity and avoids replaying an ambiguous native call.

The linked runner recognizes impact receipts from the pinned HBMCE generic missile and WarTech missile provider, including WarTech cruise missiles, Iskander, and Geran. It recognizes air-defense network deployment after it can see the registered graph and all expected native nodes. A deployment receipt covers the network appearing in the world. Native interception is a separate outcome. Player-targeted payload steps require a verified owned native reservation. Unsupported actions follow the configured unavailable branch.

In the V3 sites profile, `war_operating_radius_blocks` accepts 0 to 128 and defaults to 0. It extends the site engagement area for formal war while preserving other factions' claims. Informal hostility stays within the site. A pending formal warning, ceasefire, or truce holds player engagement.
