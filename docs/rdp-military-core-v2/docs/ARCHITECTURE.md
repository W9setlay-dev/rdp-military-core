# Architecture — authoritative faction simulation

## 1. Domain ownership

RDP Military Core is the exclusive source of truth for **faction membership, faction-to-faction diplomacy, player reputation/trust/notoriety, claims, military site registry, asset entitlement, player contracts, military response policy, and military operation instances**.

- RDP Core owns phenomenon state, stage/intensity decisions and authoritative RDP incident notification. It does **not** directly spawn military assets, mutate diplomacy, or assign military site owners.
- SCP Controller owns SCP/GTFO entity validation, creation and native state. Military Core may request support through typed requests only; it never directly constructs those entities.
- RDP Chunk Rewriter owns world mutation and region topology; Military Core receives region risk/site impairment summaries.
- RDP Structure Overhaul owns placement, with a committed placement event containing world/dimension, structure UUID, template ID, bounding box and markers. Military Core attaches an ownership record only *after* placement commits.
- HBM/WarTech/McHeli/Techguns/CustomNPCs own their native game objects and mechanics. Military Core wraps them with ownership, eligibility and conflict rules, not competing physics or AI schedulers.

## 2. Logical modules

`api`: immutable typed event/request/permission interfaces, no hard deps on optional mods.

`faction`: canonical faction IDs, aliases, symmetric diplomacy, player reputation, trust, suspicion and notoriety.

`claim`: dimension-aware territory/structure/site/block/entity/vehicle claims with precedence, transactions, audit and migrations.

`site`: registered site identity, objective labels, bounded facilities, integrity, resource ledger, services, linked local assets, persistent state.

`asset`: UUID-based entity and vehicle records; role profile, owner, ticket and lifecycle. Never infer faction from entity type alone.

`perception`: evidence-led NPC observation and server-side in-game incident attribution; indexed by site and region, not world scans.

`response`: finite state machine for warnings, investigation, site emergencies, recovery and anomaly support. Bound incidents and de-escalate.

`operation`: durable event-triggered orchestration; tickets, idempotency, reservation, execution, reconciliation and timeouts.

`mission`: server-owned player objectives, dialogues, work orders, privileges and rewards.

`adapter`: isolated, version-checked bridges for installed dependencies with safe no-op fallback.

`runtime`: budgets, persistence, metrics, admin tooling and crash recovery.

## 3. Persistence

Use WorldSavedData per world/server for faction graph, site registry, asset registry, territory index, operation journal and incident ledger. Use Forge capability for player faction profile and entity ownable metadata. Use stable UUIDs, dimension IDs and data-versioned NBT; never rely on runtime entity ID or chunk load order. Introduce atomic logical transactions for ownership transfer, reward issuance and spawn reservations.

On restart: restore immutable ownership records; reopen pending tickets with a deduplication key; materialize **only if** the original entity UUID is absent and policy permits. Reconcile delayed `EntityJoinWorldEvent` without duplicate NPC assignments. On unload: retain site assets abstractly and discard transient AI path caches.

## 4. Event and operation pipeline

1. Receive a typed source event with a unique origin key, dimension, spatial reference, source owner and provenance.
2. Validate schema/version, known source and server thread; deduplicate by event key.
3. Compute eligibility (stage, site, jurisdiction, faction, cooldown, load state, capacity).
4. Reserve site, NPC and vehicle slots and resources transactionally.
5. Materialize only at validated loaded and safe Minecraft positions. Never force whole landscapes to stay loaded.
6. Run operation phase machine with native AI delegated to validated adapters; aggregate reports.
7. Resolve outcomes and award/revoke permissions exactly once.
8. Archive journal and release reservations; retain site/asset ownership.

Operation states: `proposed -> validated -> reserved -> materializing -> active -> resolving -> completed`. Alternative terminal states: cancelled, expired, failed. Timeouts and retries must be explicit.

## 5. Relationship resolution

Resolve on the authoritative server:

```
CanInteract(subject, target, action, world):
  verify UUID + server-side player profile
  load explicit entity/vehicle claim, then structure/site claim, then territory policy
  resolve role + site contract + progression gates
  check incident-specific restrictions, never class-name hostility alone
  return ALLOW / DENY / DEFER with reason code; audit decision
```

A single relation score cannot replace personal reputation, transient suspicion and trust. Faction-to-faction diplomacy is symmetric in this design, personal reputation is directional and per-player. A player's unlawful actions against a faction create bounded incident evidence; they do not silently set global world-wide war.

## 6. Integration boundaries

Every optional adapter exposes `detectInstalledFingerprint()`, `supportedFeatures()`, `validateHandles()`, `registerHooks()`, `unregisterHooks()`, `health()` and clearly named actions. No invented native API. Safe fallback depends on feature: ownership metadata may run without native vehicle control, but **operator enforcement must fail closed** if native control packets cannot be validated.

Native entities remain native to their mods. Use mixins only when verified event APIs cannot supply the required checks. For each mixin, record exact binary target, descriptor, mapped/obfuscated signature, invocation phase, failure handling and compatibility tests. No unconditional global task-list replacement.

CustomNPCs native faction data is a view synchronized from Military Core where hooks exist; do not let two contradictory faction graphs become authoritative. HBM machines remain governed by their native transactional rules. WarTech in-game headquarters and network mechanics remain native; Military Core records owner and whether use is allowed, not a fake replacement network.

## 7. Nonviolent simulation safety and fairness

Player-owned spawn zones remain protected, contracts have restorative alternatives, NPC groups expire or return to site, and reports with anomaly-induced uncertainty cannot be used as definitive guilt. The mod must offer a viable cooperative career as well as game conflict outcomes. No infinite spawn harassment or forced loaded-region chases.

## 8. Observability

Every record needs a world/dimension/site/faction/operation ID and an audit reason. Publish budgets and adapter health via administrative commands. Summaries should distinguish native callback validated, test-only, runtime-tested, and unverified. A mod startup and mixin application log is not a multiplayer smoke test.
