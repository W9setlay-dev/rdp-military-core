# RDP Military Core reconciliation

**Scope:** Source-of-truth feature status, scheduler lifecycle hardening, and
evidence reconciliation against the RDP - V2 Edition Prism instance. This
document compares the current source and build with the November 1, 2026
profile logs. No CustomNPCs, LLM, Cultist chaos-engine, or unrelated feature
slice was started. Existing workspace changes remain uncommitted; clean
gameplay validation remains blocked by profile/runtime failures.

## Current crash and artifact follow-up (2026-11-11)

The November 11 server crash report identifies
`IllegalStateException: Escalation event handler is already started` from
`EscalationEventHandler.start`, called by `FactionCore.serverStarting` in the
installed mod. The installed JAR is 285,671 bytes with SHA-256
`24A9E4E5B3C33417EF7052BA395D86C1402809CC15AE0677EB78452BF88FCC04`. Bytecode
inspection confirms its handler is constructed in `preInitialize` and started
in `serverStarting`; the current source starts it in `preInitialize` and does
not start it from `serverStarting`. Repeated `start` on the same event bus is
now idempotent and covered by regression tests; an active handler still rejects
switching to a different bus.

The installed JAR also contains `com.rdp.militarycore.campaign` classes
(`FieldStation`, `OldFactory`, `LivingPerimeter`, `ArchitecturalProbe`,
`RducRelay`, and their support classes) and campaign command registration.
Those sources are absent from this checkout and its 181,918-byte built JAR.
Replacing the installed JAR would remove these pack features. No live
replacement is safe until their source is reconciled or the feature retirement
is explicitly approved. The full 58-test source suite and build pass on Java
8u512 / Forge 14.23.5.2847; current Forge 2864 / Cleanroom / Java 25 runtime
validation has not run. The profile is currently active, so no staged launch
or live file replacement was attempted.

## Feature status matrix

This is the authoritative status table. “Implemented” describes source in the
current checkout; “tests” describes focused test coverage plus the latest
aggregate compatibility run; “commit” distinguishes historical HEAD from
uncommitted workspace work. Build success does not imply runtime verification.

| Slice | Implementation in checkout | Tests | Commit status | Runtime status |
| --- | --- | --- | --- | --- |
| 0 — faction core | Faction relations, player capability, typed event bus, block/entity claims | Relation, bus, capability and claim persistence tests | Committed: `a66a2a4` | Not run |
| 1 — helicopter faction AI | Replaces native Techguns volley/player-target tasks with core AI | Target filter and projectile policy tests | Committed: `da709ae` | Not run; mixin/behavior gates below remain open |
| 2–4 — McHeli countermeasures/targeting | Reuses McHeli flare and adds narrow targeting/decoy bridges | Countermeasure threat and targeting/decoy policy tests | Present in committed source; no separate slice commits (`c9909d1` includes these files) | Not run |
| 5 — JSON event scheduler | Core-owned JSON, selector, optional-mod spawn adapter | Loader/selector tests; new capacity policy tests are part of this work | Committed base: `c9909d1`; scheduler hardening is uncommitted | Not run |
| 6 — faction network graph | Persistent core-owned network association metadata | Registry persistence/validation tests | Committed: `a111634` | Not run; no native WarTech linking claim |
| 7 — tamper/access | Server-side access checks and bounded tamper response | Access policy and typed event tests | Committed: `76799de` | Not run |
| 8 — escalation | Persistent progression, metrics and GameStages adapter | Persistence and event-handler tests | Committed: `fa2097d` | Not run |
| 9 — recon/research | Faction-owned UAV reports, login delivery, HBM research gates | Recon model, persistence and handler tests | Uncommitted workspace changes | Not run |
| Guided projectile | Core projectile, server guidance/impact checks, Techguns adapter | Guidance policy and NBT tests | Uncommitted workspace changes | Not run |
| 10 — player commands | Read-only `/faction status` and `/faction events` | Command formatting and claim-count tests | Uncommitted workspace changes | Not run |
| Build/toolchain | ForgeGradle 2.3, Java 8 baseline and MixinBooter manifest registration | Aggregate compatibility suite and package inspection | Committed: `8349373` | November 1 session crashed in TickDynamic; November 11 report separately identifies duplicate MCore handler start |

The working tree intentionally contains uncommitted recon, projectile, command,
documentation, and scheduler-hardening changes. No commit was created for this
task.

## Plan-to-implementation comparison

**Version clarification:** The profile's `mmc-pack.json` selects Forge
14.23.5.2859, but the November 1 runtime log reports Forge 14.23.5.2864 and
Cleanroom 0.6.12-alpha. The instance configuration points to Temurin Java 8,
while the crash report identifies Azul Java 25.0.5. Treat the runtime/build
baseline as unresolved until these launch settings are reconciled.

| Plan item | Actual state | Gap | Action |
| --- | --- | --- | --- |
| Forge build/runtime target | Forge 14.23.5.2847 is the verified development target. Profile metadata selects 14.23.5.2859, but the November 1 runtime reports 14.23.5.2864 / Cleanroom 0.6.12-alpha. | Forge 14.23.5.2864 has a `userdev3` layout unsupported by this ForgeGradle 2.3 build. The launch's Java version also differs from the instance's configured Java path. | Keep 2847 as the development baseline and resolve the profile/runtime mismatch. Exact-runtime validation remains blocked. |
| MixinBooter runtime dependency | `-mixinbooter-11.18.jar` is installed in the current pack. Its `mcmod.info` reports mod ID `mixinbooter`; its JAR contains `IEarlyMixinLoader`. The project declares it as a required runtime dependency. | The November 1 CleanMix audit confirms all seven configured RDP Military Core mixins applied. This is transformation evidence, not proof of gameplay correctness. | Retain `MixinConfigs` manifest registration; mark mixin discovery/application verified and feature behavior open. |
| Four named factions (RDUC, SCP, Cultist, Unsected) | The relation matrix is generic and accepts namespaced faction IDs. `FactionCore` has no built-in named faction constants or seeded hostility configuration. | The named semantic model and target interaction matrix are not implemented. | Defer named-faction behavior and data configuration to an approved follow-on slice; no faction feature was added during reconciliation. |
| CustomNPCs adapter | No CustomNPCs faction adapter or NPC doctrine layer is implemented. | Not implemented. | Defer to the proposed CustomNPCs slice. No external CustomNPCs API was added or assumed here. |
| LLM Tactical Director (Groq/Ollama) | No LLM provider, tool registry, trigger-to-LLM bridge, or offline rule engine is implemented. Recon reports are typed and persisted in a core-owned event boundary. | Not implemented; provider/API assertions in the supplied future design have not been independently validated. | Defer all LLM work. Do not send player chat or sensitive data to an external service as part of reconciliation. |
| AttackHelicopter mixin behavior | The mixin injects at `func_184651_r` RETURN. It removes the exact task class `techguns.entities.npcs.AttackHelicopter$AIHelicopterAttack` and `TGEntityAIFindEntityNearestPlayer`, then adds `AIAirToAirAttack` and `AICountermeasureRelease`. | This is task replacement, not merely AI injection. Native Techguns attack-volley behavior is replaced; vanilla flight/look tasks are left untouched. Runtime effects are unproven. | Keep the replacement design documented; live flight, launch cadence, and non-duplication checks remain open because the November 1 session crashed during entity ticking (Gate 0.4). |
| Helicopter fire cadence and target reset | The core attack task checks hostile registered factions, refreshes targets on a 60-tick cadence, limits projectile launch attempts to 60 ticks, and clears its attack target on reset. | Test coverage exists for target filters, but actual Mixin/task lifecycle and cadence behavior are not observed in-game. | Retain these as runtime test cases; do not state that the behavior is runtime-verified. |
| Custom helicopter flare entity | The implementation reuses McHeliCE's `MCH_EntityFlare`; no `EntityHelicopterFlare` is present. Prior exact-JAR inspection identified its constructor, owner UUID setter, and native ticking. | No custom flare entity is needed; runtime distraction behavior remains untested. | Continue using the verified McHeliCE entity boundary; preserve runtime validation as open. |
| WarTech MQ-9 recon source | The scheduler's `WARTECH_UAV` path spawns the legacy `LegacyEntityTypes$Mq9Drone`. Recon mixins instead target `EntityCustomUav` configure/completion and persist faction/report state. | The scheduled MQ-9 is not the recon-report-capable UAV. | Keep strike and recon identities separate in docs; do not relabel the legacy MQ-9 as a report producer. |
| HBM satellite coverage | The implementation gates `ItemSatInterface` and `ItemSatDesignator` by GameStages; recon report detail is captured from research stages. No complete satellite command or rendering integration exists. | This is partial research/UI-item gating, not a full satellite reconnaissance system. | Document the precise covered interfaces; defer broader HBM satellite behavior. |
| WarTech network graph | The core persists declared network membership and links by dimension/entity UUID. It does not create native WarTech communications or target sharing. | Metadata-only graph, not a mirrored native WarTech network. | Defer native linking until a supported exact-version API is identified and runtime-verified. |
| Chunk claims | Claims are block- or entity-scoped. Entity claims use dimension plus stable UUID; chunk territorial claims are absent. | No gap against the confirmed deferred scope. | No action. |
| Groq function calling / provider claims | The supplied prompt describes OpenAI-compatible endpoints, tool calls, and specific provider features. The current repository does not use these APIs. | No project-level verification; not applicable to Slice 0 or reconciliation. | Defer verification until a future LLM slice is approved. |

## Scheduler lifecycle change

The scheduler now limits active duration-bearing events to two per faction
across dimensions and five per dimension. A due event that encounters a full
limit remains pending in deterministic insertion order and is reconsidered on
later ticks. Expired and world-unloaded active keys are marked completed so a
replayed phase event cannot start them again during the same server session.
Pending, active, and completed keys remain memory-only: restart replay is not
deduplicated. Spawn failures and no-target outcomes remain terminal for that
session; there is no retry or per-operation cancellation API. Artillery
duration controls the scheduler's chunk ticket only; it does not despawn its
entity. Partial chunk-ticket failure and partial network spawn/registration
failure now release the ticket or mark spawned entities/nodes dead before the
failure is reported.

## Validation gates

Statuses distinguish source/build evidence from live runtime evidence.

| Gate | Result | Evidence |
| --- | --- | --- |
| **0.2 — Actual pack runtime** | **BLOCKED (exact baseline mismatch)** | The Forge 14.23.5.2847 development build succeeds. `mmc-pack.json` selects Forge 14.23.5.2859, but the November 1 log reports Forge 14.23.5.2864 / Cleanroom 0.6.12-alpha; its crash report identifies Azul Java 25.0.5 although the instance config points to Temurin Java 8. That session reached a world but crashed in TickDynamic. The separate November 11 MCore startup failure and feature-parity deployment gate are documented above. Forge 14.23.5.2864 cannot be built with this ForgeGradle 2.3 setup because its expected `userdev` artifact is unavailable. |
| **0.3 — Mixin application** | **PASS (application only)** | MixinBooter 11.18 is present and declared as a required mod dependency. The development JAR manifest contains `MixinConfigs: mixins.rdp.militarycore.json`; the current CleanMix audit records all seven configured RDP Military Core mixins applied. Gameplay correctness remains unverified. |
| **0.4 — Helicopter behavior** | **BLOCKED** | Exact task replacement and injection point are confirmed by source and prior inspection of Techguns 2.2.0.1. The vanilla movement/look tasks are not removed, but the native volley is replaced by the core projectile cadence. No live helicopter behavior was observed. |
| **0.5 — WarTech binary compatibility** | **BLOCKED** | Installed WarTech metadata identifies version 2.0.0, requires mod ID `hbm`, and describes HBM NTM CE 2.6.1.0; the matching HBM 2.6.1.0 JAR is installed. Earlier API inspection and the compatibility build do not prove runtime entity construction, ticking, or absence of `AbstractMethodError`. |
| **0.6 — Smoke test** | **BLOCKED** | The installed JAR's handler-start exception is confirmed; the profile is currently active, so candidate runtime tests are deferred. The candidate also lacks campaign classes present in the installed JAR and must not be deployed until parity is addressed. Commands, live saved-data persistence, and restart behavior remain unverified. |
| **Build migration commit** | **PASS** | Build-only changes were committed as `8349373` after the Forge 14.23.5.2847 clean test/build; subsequent gameplay/documentation changes remain unstaged. |

## Build and package evidence

- The latest Java 8 / Gradle 4.10.3 JUnit XML reports contain **56 tests across 23 suites,
  0 failures, 0 errors, and 0 skipped**. This corresponds to the recorded Java
  8 / Gradle 4.10.3 build using Forge 14.23.5.2847 as the pinned development target.
- `build\libs\rdp-military-core-1.0.0.jar` exists (181,873 bytes). Inspection
  confirmed `FactionCommand`, `CoreGuidedProjectile`, `MixinAttackHelicopter`,
  `FactionReconSavedData`, and `mixins.rdp.militarycore.json`. Its manifest
  declares `MixinConfigs: mixins.rdp.militarycore.json`.
- `git diff --check` passes.
- These results do not validate a clean runtime session, gameplay behavior,
  WarTech entity spawning/ticking, or in-game commands. Mixin application was
  independently verified from the current `cleanmix.log`.

## Current log failure triage

The November 1 profile session loaded 272 mods (271 active), entered a
world using the RTG world type, and then crashed during entity ticking. The
crash report's stack identifies `TickDynamic`'s `EntityIteratorTimed.hasNext`
and `ListManagerEntities.size`; this is the direct cause of that crash.
The report does not implicate RDP Military Core.

Separate failures in the same profile belong to other mods/projects:

- RDP Core logs `UnsupportedOperationException` from `AbstractList.add` in
  `RDPSimulationEngine.runSimulationForWorld` across seven dimensions. A
  read-only inspection of the sibling source checkout corroborates the cause:
  `RegionManager.selectRegionBatch` returns `Collections.emptyList()` for an
  empty batch, `RDPSimulationEngine` assigns that list to `activeKeys`, then
  appends the spawn fallback with `activeKeys.add(key)`. The sibling checkout
  has extensive uncommitted changes, so it was not modified from this
  RDP-Military-Core task. The owning-project fix should keep the batch mutable
  (and test the empty-batch fallback).
- CubicChunks save-time cube serialization fails with heap exhaustion in the
  JEID-patched block-state NBT path (4 GB configured heap).
- A separate RTG/Biomes O' Plenty world-generation crash reports a climate
  lookup/index error.
- Older reports include a Celeritas/RDP Cubic Compat missing-class failure
  and invalid directional metadata from SCP blocks.

The current log also contains absent optional-module warnings, a malformed
NuclearCraft Additions `mcmod.info`, numerous missing item models, and missing
sound resources. These are recorded as pack content/compatibility defects,
not MCore source failures. Do not copy the development JAR into the live
profile or edit saves/configuration as part of this source-only validation.

## Scope and state

This work reconciles the build target, MixinBooter registration, scheduler
lifecycle, and validation evidence. No named faction implementation,
CustomNPCs adapter, LLM client, offline rules engine, or runtime installation
was performed. The earlier build migration commit remains in history; all
current workspace edits, including this task's changes, remain uncommitted and
unstaged.

Before any follow-on feature work, resolve the intended Forge/Cleanroom pack
baseline and obtain a successful game startup. Then rerun Gates 0.2–0.6 with
the packaged JAR and record observed runtime evidence separately from the
compatibility build.
## V3 implementation reconciliation

| Topic | Current evidence | Resolution |
| --- | --- | --- |
| Military source | V2 commit `a2aaa8d` contains the newer persistence and config code. The existing V2 worktree has three local modifications and the separate V3 Military worktree contains uncommitted campaign code. | Branch from the committed V2 state. Existing worktrees stay intact. |
| V3 phase feed | Installed Core lacks `PhenomenonAPI`. The isolated Core worktree provides the versioned phase view and a distinct Harvest clock driven by evidence of the native eclipse. | Military reads the owner phase view. Flood remains gated by verified route readiness in Core. |
| Placement | Installed Lab Rewriter lacks the V2 receipt query. The V2 candidate contains an earlier owner source snapshot. | Restore the versioned query in the current Rewriter source snapshot and retain biological revisions. |
| Quests | The installed pack uses FTB Quests. V2 contains a Better Questing compatibility class. | Keep the legacy branch conditional and use the local legacy JAR only to compile it. |
| Rollback | V2 owns its existing save-local file. | V3 loads V2 in read-only mode and writes a separate snapshot only after an operator explicitly applies migration. |
| Acceptance terminology | The attachment lists `UNKNOWN`. The assignment specifies `UNDETERMINED`. | Report `UNDETERMINED` until population and spawn producers have been reconciled. |
