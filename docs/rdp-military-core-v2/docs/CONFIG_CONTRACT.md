# Configuration contract: proposed v2

## Format and loading

All files are UTF-8 strict JSON. Every file has `schemaVersion: 2`. The implementation must parse into immutable DTOs, perform complete validation with meaningful diagnostics, then atomically publish a single config snapshot. Never reinterpret an invalid file as an empty one or partially enable features. On reload, running operations use the version of the snapshot that created them; new operations use the next snapshot.

Source hierarchy: bundled defaults -> profile configs -> operator override (future). Never silently rewrite user-authored JSON on startup. Missing optional adapter IDs disable only their dependent content; invalid IDs **must not** turn into arbitrary target/entity selection.

## File responsibilities

- `core.json`: authority, budgets, fairness, feature gates and fail-safe behavior.
- `factions.json`: canonical factions, aliases, default roles and public services.
- `relationships.json`: initial faction relation matrix and player relationship metrics.
- `ownership.json`: claim types, precedence, role-to-action permissions and transfer semantics.
- `facilities.json`: types and physical site states, capacity, services and production assumptions.
- `structures.json`: explicitly allowlisted worldgen assignment rules and marker contracts.
- `entity_bindings.json`: optional native entity type/template bindings and spawn-group limits.
- `vehicles.json`: optional native vehicle type bindings and asset lifecycle.
- `detection.json`: bounded fictional observation channels and incident evidence model.
- `responses.json`: escalation, warnings, investigation and restorative responses.
- `economy.json`: abstract inventory/maintenance contracts only; native crafting remains native.
- `missions.json`: full player contracts and reward transactions.
- `operations.json`: durable operation template phase graph, caps and timeout policy.
- `progression.json`: GameStages plus reputation/trust permissions.
- `integrations.json`: exact adapter capabilities, compatibility gates and fallback policies.
- `monitoring.json`: logs, reload checks, metrics, admin commands.
- `events/*.json`: externally triggered event definitions that reference operation templates.

## Immutable identities

Identifiers are lowercase ASCII snake_case and cannot change meaning after creation. `factionId`, `siteId`, `assetUuid`, `structureUuid`, `operationUuid` and `sourceEventId` must be unique within their domain. RDUC (`rdp:rduc`) is canonical; `rpuc` is a legacy faction alias normalized on read. Stable `rpuc_*` mission, facility, slot and quest-stage identifiers remain distinct content IDs and must not be renamed as part of this faction migration.

## v1 migration

Preserve old `early-artillery.json`, `midgame-cruise-missile.json`, `late-game-air-defense-network.json` and all saved faction data until the agent audits the actual implementations. Do not load them into v2 as if their schema were equivalent. Develop an explicit v1-to-v2 converter, maintain a migration journal and require world backups. Native third-party equipment action semantics are out of scope for the generic event contract.

## Missing native IDs

A `nativeEntityId: null` + `enabled: false` is intentional. The local agent must enumerate the actual registered IDs and map them after compatibility tests. Inventing `wartech:vehicle` or `hbm:tank` would turn a design package into an unusable or misleading configuration.
