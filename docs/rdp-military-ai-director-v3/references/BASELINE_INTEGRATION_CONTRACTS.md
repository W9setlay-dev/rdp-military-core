# V3 Domain Ownership and Integration Contracts

## General contract

Every adapter exports `{capability, status, evidence, last_error, registry_version}`. Allowed `status`: `VERIFIED`, `LIMITED`, `DISABLED`, `MISSING`, `INCOMPATIBLE`. Do not expose enabled UI actions for unsupported capabilities. Retain server thread dispatch or verified thread handoff for native calls. All requests need owner, world/dimension, correlation UUID, config revision, dedupe key, timeout/deadline and immutable validated inputs. Durable state transitions use `PENDING` -> `ACCEPTED` -> `COMMITTED|REJECTED|EXPIRED|RECONCILE_NEEDED` and track owning mod receipt ID. Exactly-once *observable effect* requires idempotency/reconciliation, not simply retrying `spawnEntity`.

## Responsibility map

| Owner | Produces | Consumes | Unacceptable shortcut |
|---|---|---|---|
| RDP Core | Harvest/Flood/anomaly conditions, intensity and incident origin | Military status/response reporting | Military rolls its own RDP anomaly chance |
| Military Core | faction/site damage interpretation, claims, missions, equipment/service rights | RDP phase, structure receipts, native entity/vehicle events | Military spawns SCP entity directly |
| RDP Chunk Rewriter | post-commit placement and mutation receipts, chunk modifications | optional site/environment annotations | Claim a requested structure before commit |
| RDP Structure Overhaul | authored template placement and verified identity | authorized spawn-region rules | Guess authored structure IDs |
| SCP Controller | native SCP/GTFO construction, lifecycle and receipt | submitted Military containment request | Direct foreign entity construction |
| SRP | native parasite COTH, biological entities, existing infection progression | environmental compatibility annotations if supported | Replace SRP infection behavior wholesale |
| Techguns CE | native actors / combat tasks | Military relationship and ownership query via verified hook | Global class-wide hostility or fake target hook |
| HBM NTM CE | native machinery/industry and associated entities | verified authorized use / work-order gating | Pretend access-control of unhooked machines |
| WarTech Reforged | native WarTech vehicles/equipment/platform behaviors | Military ownership/task requests if supported | Promise vehicle/defense-network synchronization from metadata alone |
| McHeliCE | physics, native vehicle input and movement | verified seat/control access and optional task capability | Replace native flight physics |
| CustomNPCs Unofficial | native NPC actors/quests/dialogues | faction ID / dialogue rules where supported | Treat GUI permissions as server enforcement |
| GameStages | player stage persistence | eligibility derived from Military authoritative rules | Guess a stage exists or grant client-only |
| FTB Quests / Better Questing | quest UI/progression for whichever exists in profile | optional mirrored contract events | Depend on BQ when profile uses FTB Quests |

## Crucial observed API constraints to verify, not assume

- Installed Core historically had `RDPAPI` but not `PhenomenonAPI` / `IncidentCompletedEvent`. Do not depend on absent classes; implement a verified versioned Core API if editing sibling source, with runtime compatibility checks.
- SCP Controller historically had `spawnFromRDP` / `rollbackFromRDP`, but no durable receipt in method signatures. Design request/receipt in the authoritative owner or fail closed; no phantom success.
- Rewriter originally exposed `AuthoredStructureAPI.submit(World,NBTTagCompound)` and `status(World,UUID)`. An isolated candidate later added `committedPlacements(World,int,int)` with descriptor `(Lnet/minecraft/world/World;II)Lnet/minecraft/nbt/NBTTagCompound;`. Verify deployed JAR actually contains this method before enabling post-commit claims.
- The v2 core recorded air-defense graph *metadata*, not native WarTech network linkage. Do not label a simulated field `native_network_synced` until confirmed.
- A legacy WarTech MQ-9 is not the `EntityCustomUav` recon report path. Treat different implementations separately.
- Forge 1.12.2 forced spawns may bypass a cancelled entity join event. Native spawns require a proven admission hook plus reconciliation; never assume cancellation is universal.
- Techguns custom launcher mixin was removed from active V2 config for compatibility; preserve historical projectile registration for saves. Don't re-enable a removed mixin without exact-bin proof.
- Runtime mixin applied/server startup is not proof that seats, AI, machine rights or target guards are functional.

## Terminal-state correctness

The population ledger must distinguish: `abstract_humans`, `materialized_human_npcs`, `nonhuman_living_entities`, `unknown_external_populations` and `pending_spawns`. An EXTINCT faction can have surviving historical assets but no valid command/spawn authority. `LAST_SURVIVING_HUMAN`/`LAST_LIVING_BEING` requires a reconciliation barrier across configured dimensions and supported spawn producers; return `UNKNOWN` if any unmonitored mod can still create human/living entities. Preserve emergent anomalies and world physics, but suppress only verified relevant spawn sources when terminal state is authorized.
