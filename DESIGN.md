# RDP Military Core design

## Server authority and event lifecycle

The event engine is owned by `JsonEventScheduler`. JSON definitions are loaded during
mod pre-initialization, validated before any schedule is activated, and copied from the
bundled defaults only when the corresponding config files do not exist. A
`PhaseAdvanceEvent` queues matching definitions once per operation. A server-world
tick decrements the configured delay, selects a target in that same dimension, and
invokes the typed spawn adapter. Client worlds never schedule or spawn events.

Each schedule is keyed by definition ID and operation UUID. A schedule can run at most
once for that key. Target selection failure and adapter failure are logged explicitly;
the invalid or failed event is not silently retried. `WARTECH_ARTILLERY` emits the
existing `ArtilleryStrikeEvent` after a successful spawn. Its active duration owns a
Forge chunk ticket forcing exactly a 5-by-5 chunk area centered on the target (two
chunks in each direction). The ticket is unforced and released at duration expiry,
world unload, or server shutdown. Other event types do not force chunks.

WarTech and HBM are optional runtime integrations. The scheduler does not assume a
WarTech JSON API: the core parses and validates its own format and uses a narrow
reflection-backed spawn adapter. Missing classes, constructors, methods, or rejected
entity spawns produce explicit event errors. Air-defense network node and edge
definitions are recorded by the core-owned faction network registry after all nodes
spawn successfully; they do not imply native WarTech communication.

## Event JSON schema (version 1)

The loader enforces the following schema and rejects unknown keys, duplicate event
IDs, invalid resource locations, invalid enum values, non-finite coordinates, and
out-of-range values.

```json
{
  "schemaVersion": 1,
  "id": "unique-event-id",
  "enabled": true,
  "triggerPhase": "phase_2",
  "dimension": 0,
  "delayTicks": 0,
  "durationTicks": 0,
  "spawnType": "WARTECH_CRUISE_MISSILE",
  "variant": "TOMAHAWK",
  "spawnOrigin": { "x": 0.0, "y": 80.0, "z": 0.0 },
  "faction": "rdp:remnant",
  "target": {
    "mode": "PLAYER_NEAREST",
    "searchCenter": { "x": 0.0, "y": 64.0, "z": 0.0 },
    "radius": 128.0
  }
}
```

Top-level required properties are `schemaVersion`, `id`, `enabled`, `triggerPhase`,
`dimension`, `delayTicks`, `durationTicks`, `spawnType`, `spawnOrigin`, `faction`, and
`target`. The optional `module` property is required only for `WARTECH_ARTILLERY` and
must be `GREG` or `HENRY`. Optional `variant` values are `TOMAHAWK` or `KALIBR` for
`WARTECH_CRUISE_MISSILE`, `MQ9` for `WARTECH_UAV`, and `GENERIC` for `HBM_MISSILE`.
Artillery duration must be 1–72000 ticks; all other spawn types are one-shot and use a
zero duration. `delayTicks` is 0–72000. The target dimension is the event's
`dimension`.

| Target mode | Required target properties | Selection behavior |
| --- | --- | --- |
| `PLAYER_NEAREST` | `searchCenter`, `radius` | Nearest living player within radius. |
| `PLAYER_SPECIFIC` | `playerUuid` | Living player with the exact UUID in the event world. |
| `MOB_TYPE` | `searchCenter`, `radius`, `entityType` | Nearest living entity with that registry ID; players are excluded. |
| `STRUCTURE_SCAN` | `searchCenter`, `radiusX/Y/Z`, `blockTag` | Scan loaded blocks matching the inline tag and return the center of the 3D min/max bounds. |
| `HBM_MACHINE` | `searchCenter`, `radiusX/Y/Z`, `machineBlock` | Nearest loaded block with that registry ID; target is its block center. |
| `SHARED_COORDINATES` | `coordinates` | Use the explicit finite XYZ position. |

In Minecraft 1.12.2, block tags are represented by a core-owned inline object rather
than 1.13+ datapack tags:

```json
"blockTag": {
  "id": "rdp:military_structure_markers",
  "blocks": ["minecraft:diamond_block", "minecraft:emerald_block"]
}
```

Block scans are bounded to 64 blocks per axis and one million positions per query.
Only already-loaded blocks are inspected; target discovery does not load chunks.

`WARTECH_AIR_DEFENSE_NETWORK` requires `networkNodes` and may declare `networkLinks`.
Each node has a unique `id`, a `role` (`COMMAND_TRUCK`, `MOBILE_AIR_DEFENSE`,
`RADAR_TRUCK`, or `S400_RADAR`), and a relative XYZ `offset`. Links are undirected
node-ID pairs and must reference declared nodes. WarTech entities in a network receive
the same faction owner-team. After every node spawns successfully, the server registers
the node UUIDs and edge list in the dimension-local `FactionNetworkRegistry`
(`WorldSavedData`). The graph can be queried by network UUID or member entity UUID and
survives world saves. It stores stable identities rather than loaded entity references;
unloading an entity does not remove its record.

This is a core-owned association graph only. Inspection of the installed WarTech JAR
did not identify a supported native network-link mutation API, so the registry does
not claim that WarTech nodes have begun native communication, radar sharing, or target
coordination. A failed graph registration marks the just-spawned group dead and
surfaces the event failure.

## Tamper and vehicle access

`TamperDetectionHandler` observes server-side block interaction events. Unclaimed
blocks are unchanged; a claimed block may be interacted with by its owner faction or
an allied faction. Neutral, hostile, and unassigned players are denied. `VehicleAccessHandler`
applies the same faction policy to claimed McHeliCE aircraft and Techguns
`AttackHelicopter` entities, and additionally requires the GameStages stage
`vehicle_access` (a server-managed stage; this slice does not grant it automatically).
The MCHeli entity's native seat/team checks still run for allowed interactions.

An unauthorized interaction is canceled before the action reaches the block or
entity. The core applies normal entity damage to living and vehicle entities inside a
server-calculated spherical radius (random integer 5–10, inclusive), with random damage
30–50, inclusive. The effect does not destroy blocks. A 100-tick actor/target
cooldown prevents held interaction from repeatedly detonating. `TamperDetonationEvent`
reports the actor, owner faction, dimension, target identity, position, and chosen
radius/damage through `FactionEventBus`; escalation consumers can subscribe without
the handler depending on the escalation implementation.

## Escalation and phase gating

`EscalationTracker` is a versioned `WorldSavedData` record attached to the overworld.
It persists per-operation current phase and escalation level, per-faction reputation,
cumulative artillery asset operations and tamper incidents, dimension-scoped
coordinated-contact counts, and faction-scoped unlocked GameStages keys.
This server-wide faction reputation is distinct from the per-player reputation map
in `IFactionData`; `ReputationChangeEvent` changes only the faction-wide value.

`EscalationEventHandler` consumes typed events on the publisher's server thread:

- A phase transition is accepted once only when its `previousPhase` matches the
  persisted current phase; the first observed transition establishes the next phase.
  Replayed and stale transitions do not increase escalation or grant stages.
- A phase event may name both a faction and a GameStages key. Only then is the key
  unlocked for that faction; the core does not guess a mapping from operation phase
  labels. Matching online players receive it immediately. Persisted unlocks are
  applied to faction members on login.
- Reputation changes carry an explicit nonzero delta and reason. The core does not
  assign an undocumented reputation penalty to tamper incidents.
- Coordinated contacts increment a dimension counter; artillery-strike events
  increment a cumulative asset-operation counter for their faction; tamper events
  increment the identified actor faction's incident counter. These counters do not
  represent currently loaded entities or active artillery assets.

`GameStagesGrantSink` runs only on the server and checks `hasStage` before calling
`addStage`, making repeated grants idempotent. It verifies the stage was actually
added and surfaces a rejection; third-party `GameStageEvent.Add` listeners may veto
the grant. A later login retries persisted unlocks.

## Spawn types

| Type | Server-side spawn contract |
| --- | --- |
| `WARTECH_ARTILLERY` | Spawn the verified WarTech mobile artillery entity with the selected Greg/Henry visual module variant; force target chunks only for the active duration. |
| `WARTECH_CRUISE_MISSILE` | Spawn a WarTech Tomahawk or Kalibr entity, assign faction owner-team and selected target. |
| `WARTECH_UAV` | Spawn the WarTech MQ-9 entity, assign faction owner-team and selected guidance target. |
| `WARTECH_AIR_DEFENSE_NETWORK` | Spawn declared WarTech command/radar/air-defense nodes as a same-faction group. |
| `HBM_MISSILE` | Spawn the HBM-CE generic missile at the configured origin and provide the selected target X/Z through its verified constructor. |

## Extending event integrations

New spawn integrations should implement a narrow adapter; do not put optional-mod
classes in the scheduler or assume an external scheduler/JSON API. Before calling an
external API, inspect the exact installed JAR with `javap`, cite the verified class and
method in the adapter, and add a focused test for the core policy or fallback. An
unavailable API must fail the event visibly and be documented rather than silently
skipped.
