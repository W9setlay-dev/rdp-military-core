# Engineering plan and release gates

## Gate 0 — evidence and compatibility

Inventory repository sources, uncommitted work, dependency JARs, profile mod list, exact server runtime, mappings, existing mixins, unit tests and current exceptions. Run clean baseline build on JDK 8 and record results. Address TickDynamic entity iterator crash independently; do not pretend Military Core caused or fixed it without evidence. Verify WarTech 2.0.0 CE against installed NTM CE, Forge 2864, Cleanroom and MixinBooter. Preserve existing v1 behavior until tests are in place.

## Slice 1 — model and persistence

Implement immutable definitions, bidirectional faction relation model, player capability, UUID/dimension claims, site ledger, controlled asset registry, data-versioned NBT and migration tests. Reconciliation tests for chunk unload, restart, changed dimension, entity death, duplicate spawn and partial transaction.

## Slice 2 — v2 parser and transaction engine

Versioned Jackson/Gson JSON DTOs, strict range checks, cross refs, atomic reload, migration staging, typed event bus. Fail closed where denial must be enforced. Add compatibility-report command before hooking native mods. Unit tests must assert rejected snapshots leave the previous config active.

## Slice 3 — structure registration

Implement post-commit structure event contract; register committed bounding boxes/markers, prevent same-structure duplicate claim, support admin registration for existing worlds, never scan arbitrary blocks indefinitely. Validate at least an RDP structure, HBM native structure if a reliable event or marker exists, unloaded/reloaded structure and admin transfer.

## Slice 4 — relationship and player gameplay

NPC->NPC and NPC->player server-side relation queries, suspicion/evidence, dialogues, permissions, site services, career contracts, trust, resource transactions, recovery/de-escalation. Friendly or neutral NPCs cannot be coerced into global hostile targets merely because of class name.

## Slice 5 — optional entity adapters

Discover exact Techguns and CustomNPCs binaries. Implement whitelisted ownership attach, native-faction sync, target-policy guards and lifecycle reconciliation without duplicating native AI or replacing entire task lists. Provide no-op behavior if the optional mod is missing. Confirm behavior in actual game worlds.

## Slice 6 — vehicle and industry adapters

Probe exact NTM CE, WarTech CE and McHeliCE installed JAR APIs; identify verified spawn entry points, vehicle UUID behavior, native seat/control checks, machine work-order/energy transaction APIs. Wire ownership and permission gates before enabling physical spawns. Use an explicit compatibility matrix: proven / degraded / disabled. Do not reproduce third-party vehicle internals.

## Slice 7 — operations and runtime

Implement event idempotency, operation reservations, phase transitions, sleep/defer policy for unloaded chunks, timeouts, per-dimension caps, cross-world recovery and event journals. Integrate RDP Core anomaly reports, SCP Controller requests and RDP Chunk Rewriter world-risk queries with strict typed interfaces. Ensure only the owning mod constructs and mutates its native entities.

## Slice 8 — gameplay and instrumentation

Provide an in-game mission board with repair, transportation, investigation, evacuation and service contracts. Admin tools for faction/site inspection, claims, adapter health, config validation and metrics. User-facing reasons for permission denials and site changes. Validate dedicated server and integrated singleplayer separately.

## Slice 9 — stress, regressions and release

Test large 300-mod-type profile, Cleanroom, persistent 100+ sites, 1,000+ abstract assets, multiple dimensions, loaded/unloaded entities, repeated operation triggers, two concurrent players with conflicting rights, config reload during active operations, and restart during ticket materialization. Report timings and performance baselines; no arbitrary assertion that a test pass proves parity with target profile.

## Required evidence per slice

Deliver exact changed-file list; public adapter signatures and JAR SHA-256; config diffs; Gradle test results; runtime log; in-world scenario traces; bugs remaining; migration/rollback notes; commit hash if and only if actually committed. Do not substitute plans, mock-only tests or startup logs for finished runtime validation.
