# RDP Military Core design

## Server authority and event lifecycle

The event engine is owned by `JsonEventScheduler`. JSON definitions are loaded during
mod pre-initialization, validated before any schedule is activated, and copied from the
bundled defaults only when the corresponding config files do not exist. The scheduler
starts and stops with the server. It accepts both `PhaseAdvanceEvent` and the separate
Core civilization phase event; Core selectors use `<phenomenon>:<phase>`, such as
`harvest:INITIAL_OCCLUSION` or `flood:INUNDATION`. Core transitions are published only
after the new phase snapshot is persisted, and the initial observed phase is a baseline,
not an event. A server-world tick decrements the configured delay, selects a target in
that same dimension, and invokes the typed spawn adapter. Client worlds never schedule
or spawn events.

Each schedule is keyed by definition ID and operation UUID. Pending, active, and
completed keys deduplicate triggers for the lifetime of the running server; this
ledger is in memory only. Server shutdown clears it, so a replayed phase event after
a restart can schedule the same operation again. Pending delays advance only while
the matching server dimension is ticking. They remain pending while that world is
unloaded and are discarded on server shutdown; they are not saved to `WorldSavedData`.
Core phase snapshots persist independently of this queue, so a server shutdown after a
Core transition but before its pending event spawns loses that schedule; event delivery
is not durable or exactly-once.

Only duration-bearing events count against concurrency limits: at most two active
events per faction across dimensions and five active events in one dimension. Due
duration-bearing events remain pending in trigger order while a limit is full and
start when capacity becomes available; they have no timeout. Zero-duration one-shot
events do not consume an active slot. A no-target result and a spawn/registration
failure are logged and marked completed for the current server lifetime, with no
retry. There is no per-operation cancellation API. Server shutdown clears pending
events and releases tickets.

`WARTECH_ARTILLERY` emits the existing `ArtilleryStrikeEvent` after a successful
spawn. Its active duration owns a Forge chunk ticket forcing exactly a 5-by-5 chunk
area centered on the target (two chunks in each direction). Partial ticket
acquisition failure releases the ticket before reporting a terminal spawn failure.
The ticket is unforced and released at duration expiry, world unload, or server
shutdown. Expiry ends the scheduler's ticket ownership; it does not despawn spawned
entities. World unload completes the active key and releases its ticket. Network
spawn failure or core-graph registration failure marks the entire spawned node
group dead; rejected or throwing single-entity spawns are also marked dead. Other
event types do not force chunks.

WarTech and HBM are optional runtime integrations. The scheduler does not assume a
WarTech JSON API: the core parses and validates its own format and uses a narrow
reflection-backed spawn adapter. Missing classes, constructors, methods, or rejected
entity spawns produce explicit event errors. Air-defense network node and edge
definitions are recorded by the core-owned faction network registry after all nodes
spawn successfully; they do not imply native WarTech communication.

## State ownership and integration boundaries

| State/decision | Owner | Persistence / boundary |
| --- | --- | --- |
| Block and entity faction claims | `ClaimRegistry` | Per-dimension `WorldSavedData`; entity identity is dimension plus UUID. |
| Player faction and personal reputation | `IFactionData` capability | Player NBT/capability lifecycle; not the source of faction-wide reputation. |
| Faction-wide progression and reputation | `EscalationTracker` | Overworld `WorldSavedData`; separate from player reputation. |
| UAV recon reports | `FactionReconSavedData` | Overworld `WorldSavedData`; faction-scoped reports and player delivery cursors. |
| Faction network associations | `FactionNetworkRegistry` | Per-dimension `WorldSavedData`; UUID association metadata, not native WarTech links. |
| Target policy and helicopter task selection | Core AI/policy | Server-side, faction-claim and hostility checks; external entity APIs stay in adapters/mixins. |
| Guided projectile simulation | `CoreGuidedProjectile` | Minecraft entity behavior, server-authoritative guidance and impact checks. |
| Countermeasure deployment | `AICountermeasureRelease` and its Techguns adapter | Separate response path; McHeliCE owns the reused flare's native flight/effects. |
| Event definition and schedule policy | `JsonEventScheduler` | Core-owned JSON; optional-mod construction remains behind `MinecraftEventSpawner`. |

Runtime validation has distinct gates: compilation, package/mixin registration,
successful game startup and mod discovery, successful Mixin application, then
behavioral smoke tests. Passing an earlier gate is not evidence that a later one
passed.

## Event JSON schema (version 1)

The loader enforces the following schema and rejects unknown keys, duplicate event
IDs, invalid resource locations, invalid enum values, non-finite coordinates, and
out-of-range values.

```json
{
  "schemaVersion": 1,
  "id": "unique-event-id",
  "enabled": true,
  "triggerPhase": "harvest:INITIAL_OCCLUSION",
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
`WARTECH_CRUISE_MISSILE`, `MQ9` for `WARTECH_UAV`, and a registered HBMCE
launchable variant such as `GENERIC`, `NUCLEAR`, `MIRV`, `DOOMSDAY`, or `EMP_STRONG`
for `HBM_MISSILE`.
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
| `HBM_MISSILE` | Resolve a pinned HBMCE launchable variant, require native ballistic entity construction and a loaded/clear origin and target, and launch through the native HBM pad when `ownedHbmPad` is set. |

## JSON event escalation

Any supported spawn type may declare one `escalationTrigger` for a hostile
player-site incident or a fresh hostile faction-recon contact. Player incidents
select only the eligible definition with the most severe reputation threshold;
ties use the stable incident UUID and sorted event IDs, preventing one incident
from scheduling a full stack of responses. Recon continues to select one
eligible response per contact. Phase triggers remain active when a definition
also has an escalation trigger.

`spawnOriginMode: "NEAREST_CONFIGURED_RDUC_DEFENSE_SITE"` is valid only for
`WARTECH_AIR_DEFENSE_NETWORK`. The resolver selects the nearest loaded,
operable RDUC site in the event dimension whose recurrent-complex mapping
declares a defense configuration. It uses the site footprint center at its
lower interior level, does not load chunks, and has no static-origin fallback.
Before spawning, every declared network node must fit in loaded chunks, be
inside the world border, avoid blocks/entities/liquids, and have solid ground.
Missing sites or unsafe placements are logged as event failures; pending
schedules are in-memory and failed events are not retried.

## Faction-shared UAV recon

The exact WarTech `EntityCustomUav` mission-completion path emits a typed
`FactionReconReportEvent`. Its immutable `FactionReconReport` payload is the raw,
bounded report data shared under the faction ID captured when the UAV is configured.
That source identity and the dispatcher's research stages are stored in the entity's
persistent Forge entity data, so completion does not depend on the dispatcher remaining
online or remaining in the same faction.

`FactionReconEventHandler` persists the typed event in overworld `WorldSavedData`,
independent of dimension. Reports expire after 72,000 overworld ticks, are capped at
50 per faction (oldest first), and are delivered to a matching faction member on login
as up to five summary messages. Each player's persisted per-faction sequence cursor
prevents duplicate announcements and allows later logins to continue the queue. The
raw bounded report remains in `FactionReconSavedData` for same-faction server-side
consumers; no new GUI, network packet, or LLM integration is introduced.

The event bus is the typed adapter boundary for future consumers. A future LLM
adapter can subscribe to `FactionReconReportEvent` without reading WarTech classes or
owning persistence. Any such consumer must remain server-side and treat the faction
ID, reporter, report timestamp, and bounded cell/contact data as the complete payload.

The scheduled `WARTECH_UAV` event still spawns the legacy `LegacyEntityTypes$Mq9Drone`,
which is not `EntityCustomUav` and does not expose `UavReconReport`. This integration
does not claim that scheduled MQ-9 entities produce recon reports.

## Techguns guided projectile

The faction-aware `AttackHelicopter` AI is the sole launch caller. The core removes
Techguns' verified native `AIHelicopterAttack` task and the player-only target task
before the helicopter AI begins ticking, preventing duplicate native and core volleys.
It selects the nearest registered hostile non-player living target above Y=80 and
within 192 blocks, refreshes target selection every 60 ticks, and launches no faster
than once per 60 ticks; remaining cooldown is preserved across task interruption and
reacquisition. Successful launches briefly set Techguns' attacking animation
state and play the vanilla arrow-release sound on the server.

`TechgunsGuidedProjectileLauncher` is the Techguns boundary: it validates the server
world, living helicopter and target, shared world, faction ownership, hostility, and
range before spawning the core-owned `CoreGuidedProjectile`. The projectile's
constructor sets its launch position at the helicopter's vertical midpoint before
computing initial displacement and motion. Its target UUID, owner UUID, and captured
launch faction are persisted in entity NBT.

The projectile performs guidance and impact decisions only on the server. It has a
200-tick lifetime, 192-block target validity range, 1.4-block/tick speed, and 4 points
of Minecraft damage. Guidance stops and the projectile expires if the expected target
is removed, leaves the world/range, becomes a player, loses faction ownership, or is
no longer hostile. Impact damages only the expected living target after repeating
those checks. Damage is attributed to the UUID-resolved owner when alive in the same
world; otherwise the projectile is the damage source. Block collisions and collisions
with other entities do not damage them.

Forge tracks the entity over a 192-block range with velocity updates. The common
proxy contains no client classes; the client-only proxy renders the projectile with
the vanilla arrow item model. This is a visible model, not a claim that the projectile
is a vanilla arrow entity. Live mixin application, client tracking, damage, and impact
remain runtime smoke-test items.

## Player faction commands

The server registers `/faction status` and `/faction events`. `status` is available
only to a player and reads the authoritative player capability, GameStages data,
per-world claim registry, and overworld escalation tracker. It reports player
reputation separately from faction-wide reputation, the player's acquired stages
separately from persisted faction stage unlocks, and block/entity claim totals for
the faction in the player's current dimension (including its dimension ID). The command is read-only; an
unassigned player receives explicit `N/A` for faction-only values.

`events` lists configured JSON event IDs and marks each as configured, scheduled,
active, or both, including concurrent occurrences. These values are queried from
the scheduler's definitions, pending schedules, and active schedules, not copied
into a second command state store. Both command branches are read-only; the
subcommands are tab-completed.

Tamper responses for unauthorized interactions include the actor's personal
reputation with the owning faction. The message is emitted only when a new
cooldown-gated response is triggered, avoiding repeated feedback while an
interaction is held. It covers claimed blocks and supported vehicles. The current
codebase has no anomaly-specific interaction surface, so this slice does not add
an inferred anomaly API or hook.

## Extending event integrations

New spawn integrations should implement a narrow adapter; do not put optional-mod
classes in the scheduler or assume an external scheduler/JSON API. Before calling an
external API, inspect the exact installed JAR with `javap`, cite the verified class and
method in the adapter, and add a focused test for the core policy or fallback. An
unavailable API must fail the event visibly and be documented rather than silently
skipped.
