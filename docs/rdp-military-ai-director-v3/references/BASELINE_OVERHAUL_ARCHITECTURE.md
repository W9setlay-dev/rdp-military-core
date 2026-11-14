# RDP Military Core V3 — Production Overhaul Architecture

**Status:** engineering implementation specification; this document does not assert the current installed mod behaves as specified.
**Authoritative baseline:** the attached `SKILL.md`, existing `references/*`, and the *current* local source, instance JARs, and runtime tests (in that order). V2 reports are historical evidence, not today's runtime proof.

## A. Product definition and non-negotiable behavior

Create a persistent, hostile-world faction simulation for Minecraft 1.12.2. The world is post-Harvest, **not uniformly empty**: organized governments, survivor communities, industry, and fragments of armed organizations coexist with abandoned and anomalous regions. Factions can degrade, fracture, retreat, recover, split, or go extinct as a direct consequence of observable facility loss and RDP incidents. Extinct organizations do not endlessly respawn assets.

The player can be accepted as a partner, contractor, staff member, visitor, intruder, or hostile actor **independently** of reputation. Cooperation can grant *specific* manufacturing and vehicle rights, not blanket access. A faction headquarters is not a universal player safe zone: permission enforcement and survival protection are entirely separate systems. Floods, SRP COTH pressure, power failure, and RDP anomalies can affect headquarters and their NPCs under configured rules, even while a civilian's access to machines is denied.

All authoritative decisions occur server-side. All native entity, vehicle, machinery, or anomaly effects must use inspected owner-mod APIs or verified compatible hooks. No imaginary third-party method or untested Mixin method may appear in production registration. All unverified capabilities default to `DISABLED`, with precise diagnostics.

## B. Exact-version evidence gate (start here every run)

Perform read-only inventory of the *resolved* Prism instance path, following Windows junctions, and the actual Java source/worktree. Record Minecraft/Forge runtime and launcher configurations separately; Cleanroom, effective Java; mod filename, SHA-256, FML ID, metadata version, actual class/registry IDs, exposed APIs, and bytecode descriptors. Compare tested native behavior against the installed artifacts, not against an internet release page. Do not upgrade to a newer public JAR merely because it exists.

Known public metadata as checked 2026-11-14: WarTech Reforged has a 1.12.2 2.0.0 branch oriented to NTM CE; McHeli CE published a 1.12.2 1.5.1; Techguns CE published a 1.12.2 2.2.0.1; HBM NTM CE has a 1.12.2 2.6.1.0; CustomNPCs Unofficial has multiple 1.12.2 code variants. **None** of these facts proves the profile uses those versions or that any claimed native method exists. Require exact live artifact evidence and separate results for each variant. Preserve the previous reported forge/build/runtime divergence and revalidate it rather than inheriting assertions.

## C. Service/module graph

### Military-owned authoritative domains

- `FactionRegistry`: stable faction ID, aliases (RPUC/RDUC only once current project settles identity), member types, diplomacy, successors, extinct historical state, inheritance policy.
- `PlayerStandingService`: multi-dimensional reputation/trust/suspicion, clearance, warrants, permits and contract status. **Standing does not grant a permission by itself.**
- `PersonnelRegistry`: native entity association, role, assignment, provenance, last known dimension, durable UUID, admission state and death/retirement.
- `AssetRegistry`: vehicles, facilities, inventory/service endpoints, building components and abstract unmateralized assets.
- `TerritoryService`: persistent multi-shape claims and ownership hierarchy; spatial indexes by dimension/chunk; region/site/subzone conflict resolution.
- `AuthorizationService`: the only decision point for player actions and external machine accesses; deny reason plus policy revision.
- `SiteService`: facility function and condition, internal roles, operational availability, dependencies, autonomy, evacuation and capture.
- `CivilizationService`: surviving population and stability; faction active/degraded/fragmented/remnant/extinct; uncertain global terminal-state predicate.
- `EvidenceService`: witnesses and site incidents with provenance, confidence, expiry and communication validity; no global omniscience.
- `OperationDirector`: persistent plans, capability request, cost reservation, materialization, owner-native operation callback and settlement.
- `EscalationDirector`: per-site and per-faction escalation with configurable cooldown, fairness, resource costs and recovery.
- `ConfigurationRegistry`: strict schema/semantic validation and atomic last-good-snapshot reload.
- `CapabilityRegistry`: native adapter evidence, versions, enabled state, diagnostics and runtime contract receipts.

### Not owned by Military

RDP Core originates Harvest/Flood/anomaly state and incident timing; RDP Chunk Rewriter owns physical terrain changes and durable post-commit structure receipts; Structure Overhaul owns template placement; SCP Controller owns SCP/GTFO native entity creation; SRP owns its native COTH infection mechanics. WarTech, McHeliCE, Techguns CE, HBM NTM CE, CustomNPCs Unofficial own their native simulation. GameStages and the installed quest mod own their native progress records. Military translates only their verified events into persistent policy decisions.

## D. Entity registration and allegiance

### Canonical entity identity

`RegisteredEntity = {entityUUID, dimension, nativeRegistryId, providerModId, providerJarHash, ownerFactionId|null, affiliationSource, assignmentId|null, role, classOfAsset, nativeSpawnReceipt|null, registrationEpoch, lastObservedTick, state, policyRevision}`.

States: `UNOBSERVED`, `ADMISSION_PENDING`, `ACTIVE`, `UNLOADED`, `TRANSFER_PENDING`, `MISSING_RECONCILE`, `DEAD`, `RETIRED`. No entity's class alone implies faction. UUID uniqueness is scoped and checked across dimensions; replacement entities use a *new* UUID and a lineage record, never duplicate a retired UUID. `EntityJoinWorldEvent` is a candidate observation, **not proof of successful admission**. Delay confirmation until the entity is in the server world UUID map, and reconcile forced spawn and dimension transfer separately. Do not load chunks while reconciling. Exact Forge/native path must be verified.

Registration sources (ordered): (1) verified native spawn receipt owned by Military operation, (2) saved structure placement roster with approved entity-specific membership, (3) operator audit-logged bind command, (4) explicit external native integration callback. Unclaimed natural spawns stay unaffiliated unless *validated* source mapping permits enrollment; do not global-convert all Techguns actors to RPUC/hostile. Conflict or invalid provenance -> QUARANTINE and admin diagnostic, never silent reassignment.

### Relationship policy

An authoritative `RelationshipResolver` evaluates: exact owner, parent organization/successor, diplomacy, player identity and clearance, site jurisdiction, active incident, evidence validity, entity-specific orders, and anomaly override. Return `ALLY`, `FRIENDLY`, `NEUTRAL`, `SUSPICIOUS`, `HOSTILE`, `UNKNOWN` with explanations and revision ID. Relationship resolution is stable, testable, and does not replace the native entity's target-selection internals unless a hook is specifically proven. Friendly actors can refuse a player's entry; hostile actors cannot steal control of unrelated native entities by class tag.

### NPC roles and persistence

Roles include command, site administrator, guard, engineer, quartermaster, logistics worker, medic, researcher, contractor, refugee and civilian. Define native actor profiles, dialogue/quest binding, station assignment, schedule, autonomy ceiling, fallback when supervisor/facility disappears, and optional native scripts. Avoid executing client NPC scripts as server authority; avoid granting arbitrary client script privileges. CustomNPCs native faction lists may be mirrored if supported but do not become the authority for Military's faction state.

## E. Territory, claims, and facility autonomy

### Claim hierarchy and precedence

`dimension -> region -> installation/site -> building -> subzone -> asset/tile`. Claims may be configurable 3-D cuboids, 2-D polygons with explicit Y range (if implemented and tested), chunk areas and point assets. Every claim carries `claimId`, owner, parent, geometry, origin (`worldgen/legacy/operation/admin`), priority, policyId, revision, validity, active site state, transfer history. Default priority: explicit asset security overrides subzone, which overrides building, site, region; within the same scope choose a deterministic versioned policy resolver. Reject unresolved overlapping ownership rather than randomly selecting one.

A generated structure gets ownership only **after** the structure owner emits a durable successful placement receipt; the consumer validates template/instance ID, dimension, bounding boxes, revision, receipt key and complete generation, and records exactly one site UUID. For existing structures use controlled `/faction site register` wizard with preview. Never infer actual worldgen ownership from biome, structure name guess or chunk proximity alone.

### Site autonomy modes

`CONNECTED`: requests and orders flow to owning faction command; `ISOLATED`: local NPC and facility decisions bounded by preexisting assignment; `UNDER_CONTEST`: conflicted ownership, interrupted services and local security; `EVACUATING`: civilians and approved entities withdraw via validated game tasks; `ABANDONED`: no active command; `CAPTURED`: verified owner transfer and access revocation; `COLLAPSED`: no functioning site; `REBUILDING`: persistent reconstruction objectives. Sites must not magically regain power, resources, staff, communications or vehicles after restart.

Subzones/policies: public perimeter, staff-only, maintenance, housing, warehouse, restricted command, critical power/machine hall, hangar, high-security headquarters, hazardous anomaly area. Provide exceptions for scripted objectives, licensed staff, explicitly public services and audited administrative actions. Permission is tied to *specific action + target + site + time*, not merely a player reputation number.

### Hard player interaction boundary

For unauthorized players in restricted subzones deny by default: block break/place, right-click interactions, native tile GUI use, container opening, item transfer, item/energy/fluid capability manipulation, seat/vehicle control, native network terminal commands and controlled entity use. Deny on the authoritative server **before** the native state change. Match Forge event coverage with observed installed Forge semantics, and add narrow verified adapter hooks where vanilla/Forge cancellation misses native actions. This includes indirect inventory/automation paths insofar as a supported, proven gate exists. Do not advertise protection for unhooked capabilities. Use a cancel+audit+explain result; never blind NBT rollback that can duplicate items. Log policy denials rate-limited; provide client-visible reason codes.

- `PLAYER_BREAK_BLOCK`, `PLAYER_PLACE_BLOCK`, `PLAYER_USE_BLOCK`, `PLAYER_USE_TILE`, `PLAYER_OPEN_CONTAINER`, `PLAYER_TRANSFER_ITEMS`, `PLAYER_USE_VEHICLE`, `PLAYER_USE_NETWORK`, `PLAYER_USE_NPC`, `PLAYER_TRIGGER_OBJECTIVE`.
- Distinguished actors: player, creative/operator, fake player, native automation, RDP hazard, faction NPC, quest service. Privilege does not auto-disable anomaly effects. Operator override must be explicit and audited; do not silently exempt all creative players.
- Native machines: guard entry *and* every verified execution endpoint needed to enforce the capability; default `UNKNOWN -> DENY` for protected player actions. Machines can continue server-side background simulation if the world event says they remain powered; restriction is not a world freeze.
- Player conflict objective: expose *dedicated, clearly marked gameplay sabotage/interactables* only under valid mission states; do not open unrestricted protected tile entities, and do not make an active main base globally harvestable. Factions can still lose infrastructure through validated cataclysm/operation damage receipts.

### Base is NOT a safe zone

Claim enforcement does not suppress ambient anomalies, SRP/COTH, ordinary environmental hazards, scripted invasion incidents, faction collapse, or Faction-vs-Faction conflict. Security strength is finite, bounded, impaired by lost communications/power and never guarantees NPC survival or player invulnerability. No indiscriminate permanent chunk tickets. If an area becomes unsafe, configured fallback includes emergency closure, evacuation, accessible shelter, degraded services or abandonment. Player can seek a temporary refuge but never a game-mechanical immunity bubble.

## F. World and region simulation

The Harvest's nearly two-billion disappearances are setting lore, not a demand to instantiate billions of NPC objects. Use abstract region population records, survival fractions and certainty markers. Keep plausible non-empty settlements and functioning industry. Model region states `ORGANIZED`, `FRAGMENTED`, `COLLAPSING`, `OCCUPIED`, `TERMINAL`; they are not necessarily linear. Direct facility loss and native anomaly events can change faction state. Support faction mortality `ACTIVE`, `DEGRADED`, `FRAGMENTED`, `REMNANT`, `EXTINCT`, including immediate extinction if configured essential authority is gone and no successor exists.

RDP Core begins Harvest, Flood and anomaly phenomena. Military consumes effect receipts with `originIncidentUUID`, `dimension`, `affectedRegion/site`, `appliedChange`, `authorityMod`, `configRevision`. RDP Chunk Rewriter reports physical terrain/structure effects; the site's service changes only when supported evidence confirms the dependency change. SCP and SRP remain their native owners. `LAST_SURVIVING_HUMAN`, `LAST_LIVING_BEING`, `UNKNOWN` must use known abstract+materialized populations, pending spawn producers and cross-dimension receipts, not `world.loadedEntityList` alone.

## G. Multi-layered detection and escalation (game-specific narrative)

Use game signals: local witness, protected-block tamper attempts, registered facility alarms, synthetic sensor events, site communication status, scripted investigation results and RDP anomaly interference. Evidence has source, subject, site, tick, confidence, TTL, authenticity and recipient scope. A site with lost communications cannot instantly share newly discovered information globally. Prevent permanent faction-wide hostility from one unconfirmed incident. Per-player and per-site escalation are distinct; no global class-wide Techguns retaliation.

Response chain is defined as configurable *narrative game states*, not a real-world combat playbook:

`NONE -> NOTICE -> ACCESS_DENIED -> SITE_ALERT -> LOCAL_RESPONSE -> REQUEST_SUPPORT -> OPERATION_ACTIVE -> RECOVERING/NEGOTIATING -> RESOLVED`.

Each transition requires verified incident evidence, severity threshold, capability readiness, cooldown, resource budget, player visibility/fairness caps, survival of authority and no duplicate active operation. All responses have termination conditions; sites can lose the ability to respond. Include warnings, lawful cooperation, relief, de-escalation, faction hostility and player amnesty missions. A recurring incident must not create infinite reinforcement loops or hunt an offline player.

## H. Operation Director and native asset lifecycle

### Pure simulation layer

`OperationDefinition` -> `Eligibility` -> `Intent` -> `ResourceReservation` -> `NativeCapabilityRequest` -> `Receipt` -> `Assignment` -> `Observation` -> `Outcome` -> `Release` -> `Archive`. An operation snapshot pins the config revision and resolved participating asset IDs. Operation status: `PROPOSED`, `VALIDATED`, `RESERVED`, `MATERIALIZING`, `READY`, `ACTIVE`, `PAUSED_UNLOADED`, `RESOLVING`, `COMPLETED`, `FAILED`, `CANCELLED`, `ARCHIVED`, `RECONCILE_NEEDED`. Each action is idempotent via operation UUID and phase receipt. Materialize only in valid loaded chunks; do not spawn into unloaded chunks or silently teleport persisted assets.

### Example gameplay operation families

- Site access enforcement and investigation; reinstate service or issue warnings.
- Site support, recovery and protected evacuation.
- Field patrol and temporary observation activity by existing faction NPCs.
- Remote presence / vehicle arrival as a *native-mod game event* only if the adapter and actor control are verified.
- WarTech native artillery **game event lifecycle** (authorization, appearance, assignment, native action acknowledgment, cooldown, withdrawal, storage). Military does **not** compute real-world aiming or weapons guidance. Event parameters describe authorizations, game objective IDs, native capability, bounded game spawn budget, duration and resolution; mechanics of native action remain inside WarTech and can be disabled.
- McHeliCE aircraft/ground vehicle NPC-bot **game lifecycle** (owner+seat assignment, verified bot control interface, spawn confirmation, supported abstract task, active telemetry, return/park/retire). An unverified bot interface becomes a parked/static/abstract operation with a visible reduced-capability label, not a fake functioning AI aircraft.
- Existing native air-defense installations: Military governs ownership, authorization, physical power state, site availability and high-level alert tokens; WarTech or another verified owner governs native radar/defense mechanics. Military must not synthesize false network targeting/radar coverage from metadata.
- Techguns CE: only Military-enrolled entities are eligible for faction relationship overrides. Native combat remains owner-managed. Faction-wide or global story consequences use reputation/diplomacy/incident records, not blindly marking every Techguns actor hostile.
- Catastrophe response: Harbor evacuation after Flood, broken power grid relief, containment facility anomaly interruption, late-game faction collapse/remnant rescue.

Every operation has `maxActive`, `maxMaterializedEntities`, `maxMaterializedVehicles`, `ticksPerEvaluation`, `cooldown`, `retryLimit`, `loadedChunkPolicy`, `offlinePolicy`, `finishCondition`, `releasePolicy`. Read hard caps from config, with safe defaults. Tick budget fairness: per-dimension budget, round-robin sites, adaptive evaluation frequency, and no scans of all loaded entities for every faction each tick.

## I. Native adapter matrix

| Integration | Military controls | Native owner retains | Required acceptance |
|---|---|---|---|
| Techguns CE | Enrollment, diplomacy, scoped faction resolution, mission association | Native entity AI and effects | Enrolled vs uninvolved entity, death/restart, native callback evidence |
| CustomNPCs Unofficial | Stable faction membership, dialogue eligibility, job assignment, site service rights | Native NPC and scripted behavior | Actual profile actor with authoritative server identity, GUI denial and permitted dialogue |
| WarTech Reforged | Ownership tags, facility dependencies, requested scenario operation, network terminal authorization | Native assets, network and artillery state | Verified native callback/receipt, controlled instance, restart and cleanup |
| McHeliCE | Vehicle registration, seat/control authorization, high-level native task | Native flight/ground physics and vehicle AI | One owned actor + allowed/denied access, task completes/cancels on actual native vehicle |
| HBM NTM CE | Site services, power/industry permission, capacity-dependent contracts | Native machinery and energy simulation | Actual machine denied/allowed, no item duplication, power loss recognized |
| RDP Core | Response to received anomaly origin | Event timing, Harvest/Flood state | Verified event ID and no duplicate local scheduler |
| RDP Chunk Rewriter | Claim on placement receipt, site condition on mutation | Placement and terrain edits | Verified after-commit receipt then claimed site once |
| SCP Controller | Containment request and faction reaction | Native SCP/GTFO spawn/lifecycle | Request->ack->commit/rollback with durable receipt |

Adapter status: `VERIFIED`, `PARTIAL`, `DISABLED`, `BLOCKED`, `UNSUPPORTED`; store hash, class/method descriptors, source location, tests, Mixin priority, counterfactual denial test and actual runtime log. These statuses are per capability, not per mod. Unknown means disabled. Any optional mod missing should degrade only its capabilities, unless explicitly required by verified pack dependencies.

## J. JSON, migration, usability

Use `config/rdp-military-core/v3/` for new definitions, keeping v1/v2 sources intact. Strict JSON: reject duplicate keys, invalid enums, unknown keys unless `extensions` explicit, negative budgets, invalid identifiers, broken references, conflicting overlapping policies, circular operation dependencies and disabled unsupported native capabilities marked enabled. Reject invalid reload atomically and retain last good config. No replacement of live configs without backup. Emit `audit/manifest.json` with schema version, hash and adapter results. Provide `/faction doctor`, `/faction config validate`, `/faction config reload`, `/faction debug site <id>`, `/faction debug entity <uuid>`, `/faction events`, `/faction operations`, `/faction claims`, `/faction access explain` (names may be adapted to the existing command tree with backward compatibility).

Installer must operate on **physically distinct** Prism instance copy; read-only preflight, hash exact JARs, dry-run diff, version guard, backup touched files, stage one Military reobfuscated JAR plus only compatible companion JARs, apply configs, start integrated+dedicated smoke, save/reload, test rollback. Default profiles: `balanced-post-harvest`, `hardcore-ongoing-collapse`, `story`, `debug-fixture`; no guaranteed safety of any base in any profile. Do not silently install into original Lab.

## K. Verification and measurable SLOs

Write deterministic unit/property tests, integration tests with exact native JARs, in-world scenarios and two-player dedicated-server tests; distinguish all. Required experiments:

1. Entity registration by a real native spawn, entity leave/die/reload/dimension transfer; no duplicate UUID, no unrelated Techguns actor relabel.
2. Register generated or operator-bound main base, critical power room, vehicle hangar, area claim, subzone; inspect exact map state after restart.
3. Unauthorized player: break, place, open tile, mutate protected inventory, vehicle access and network terminal all denied by the *actual* server hook; valid licensed player can perform only allowed actions; admin audit works.
4. Damage protected site via **authorized RDP anomaly receipt**; permission still enforced while facility service is lost. Prove base remains vulnerable to world hazards, not an invincibility shelter.
5. Operational WarTech/McHeliCE/Techguns hooks individually with actual entity instances and real receipts; blocked feature labeled blocked, never synthesized visual success.
6. Evidence-driven escalation, finite faction response, communications isolation, de-escalation, event cooldown and no infinite or offline-player harassment.
7. Artillery game event and vehicle-bot game event: request, native capability, appearance, owner confirmation, task result, cleanup, reload mid-stage, no duplication. Do not fake projectile/AI functionality.
8. Flood/SRP event: real owner-side origin causes regional/facility consequence and faction fallback, staff and services reconcile.
9. Terminal predicate returns UNKNOWN when external spawn registration incomplete; extinction never spontaneously reactivates a faction.
10. Performance at 100 sites/1000 abstract assets plus bounded native actors. Record ms/tick, entity count, heap/GC, forced chunk-load count and 30+min save/restart scenario. Set numeric acceptance from measured baseline; no invented performance outcomes.

Feature status only `PASS` when reproducible actual client/server evidence recorded with code revision, JAR SHA, config hash, world save, test log and negative control. Otherwise `BUILT_ONLY`, `PARTIAL`, `BLOCKED`, `UNSUPPORTED`, or `NOT_RUN`. Baseline V2 build tests do not become V3 evidence. Do not label overall release complete until all mandatory gates pass, or classify the release as a clearly named partial milestone.
