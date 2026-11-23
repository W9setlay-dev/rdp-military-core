# RDP Military Core — Up-to-Date Repository Baseline Audit

**Audit date:** 2026-11-22  
**Branch:** `codex/rdp-military-core-v3-war-cooperation`  
**Source:** `D:\Forge Modding\RDP-V3\artifacts\military-v3-war-cooperation-source`  
**Active Lab:** `D:\ElyPrismLauncher\instances\RDP-V3-Lab\minecraft`

This audit records source/build facts and marks native/in-world behavior
separately. It supersedes older summary percentages and historical test counts.

## Executive status

| Area | Status | Evidence |
|---|---|---|
| Java source/build | PASS | Current branch `test build` passed on 2026-11-22 |
| JUnit source suite | PASS | 178 tests, 0 failures, 0 errors, 0 skipped |
| Reobfuscated artifact | BUILT | SHA-256 `5323C7EE47421731B295E40730312423F55A1FBAAF71FF7E6783C6E869FAEAE8` |
| Config JSON parsing | SOURCE-PARTIAL | Existing docs report active configuration parsing; no current fresh runtime reload proof in this audit |
| Faction/diplomacy model | PARTIAL | Persistence and relation source/tests exist; full political behavior not runtime proven |
| Player escalation | PARTIAL | Source implementation/tests exist; active world incident behavior not runtime proven |
| Territory/checkpoints | PARTIAL | Persistence and test coverage exist; multiplayer/frontline world proof remains open |
| RDUC/Chaos RC assignments | CONFIGURED / RUNTIME-PARTIAL | Exact site mappings exist; placement and roster behavior remain in-world unverified |
| AI actor/squad behavior | PARTIAL | Source and unit coverage exist; two-faction live schedule and unload proof remain open |
| Native McHeli | PARTIAL/DISABLED | Enrollment source exists; autonomous flight dispatch is not proven |
| Native WarTech | PARTIAL/DISABLED | MLRS/defense/config source exists; native firing and state receipt not runtime proven |
| HBM | PARTIAL/DISABLED | Native inspection and resource code exist; live machine/oil transaction proof remains open |
| Anomaly/SRP/SCP | PARTIAL/DISABLED | Owner boundaries and bridge source exist; live catastrophe behavior is not proven |
| Long-range war | NOT_RELEASE_READY | Event/config implementation exists, but native lifecycle and impact are unverified |
| Full multiplayer/stress | NOT_RUN | No 30-minute 100-site/1000-actor/server acceptance evidence in this audit |

## Current build baseline

Build command used the JDK 17 module opening required by Gradle 4.10.3 and the
exact Lab API JAR properties:

- RDP Core development API;
- CustomNPCs Unofficial 4.431;
- Better Questing 4.3.2 compile-only API;
- Techguns CE 2.2.0.1;
- McHeli CE 1.5.1;
- GameStages 2.0.123;
- WarTech Reforged 2.0.0;
- HBM NTM CE 2.6.1.0.

Result:

- `BUILD SUCCESSFUL`;
- 178 tests;
- 0 failures, 0 errors, 0 skipped;
- artifact size 765,848 bytes;
- artifact SHA-256:
  `5323C7EE47421731B295E40730312423F55A1FBAAF71FF7E6783C6E869FAEAE8`

## Worktree baseline

The branch has substantial pre-existing modifications and untracked work. This
audit does not treat the working tree as clean or assert a commit. Before any
implementation:

1. record `git status`;
2. preserve unrelated dirty files;
3. use a worktree or disposable lab;
4. avoid destructive Git operations;
5. add only the exact files in the chosen gate.

## Faction baseline

### RDUC

- Canonical ID: `rdp:rduc`
- Legacy alias: `rdp:rpuc`
- Stable legacy content keys: remain unchanged
- RC mappings: `militar`, `Outpost`, `basemilitar`, `nuclearsilo`
- Existing behavior: persistent guard slots, routines, reports, MLRS/defense
  configuration, finite resource abstraction, site/territory source
- Unverified: physical placement, native roster, mobile frontline, live firing,
  exact industrial chain, complete long-range reaction

### Chaos Insurgency

- Canonical ID: `rdp:chaos_insurgency`
- RC mappings: `factory`, `HostileOutpost`
- Existing behavior: two factory guard slots, hostile relation model,
  nuclear target mapping where enabled
- Unverified: faction-vs-faction operations, captured/contested sites,
  industrial production, live troop conduct

### Civilian settlements

- Canonical ID: `rdp:civilian_settlements`
- Existing source config: cooperation, refuge, trade, and relief catalog
- Unverified: complete civilian mission chain, evacuation, medical, and
  shelter runtime behavior

### Local Military Group

- Canonical ID: `rdp:local_military_group`
- RC mapping: `puesto`
- Unverified: full local autonomy, dispute behavior, territorial expansion,
  and reload/multiplayer conduct

### Independent and survivor populations

- Source model and noncombatant protections exist in architecture/config
- Runtime ledger, succession, terminal population, and SRP/COTH verification
  remain open

## Native capability baseline

| Provider | Implemented evidence | Runtime result |
|---|---|---|
| Techguns CE | Actor/routine/target policy source and tests | Native in-world squad proof open |
| CustomNPCs | Native NPC/flight source investigation and commands | Flight, dialogue, combat, reload proof open |
| McHeli CE | Vehicle/seat/provider/hash source and enrollment | Autopilot/task/finite ammo/survival open |
| WarTech | Grad/Smerch/Uragan and radar/defense source/config | Native firing/reload/cleanup open |
| HBM | Oil/fluid bytecode evidence and machine adapter boundaries | Live registry/fluid/machine transaction open |
| RDP Core | Phase bridge and incident source | Live phase and physical consequence open |
| Rewriter/Recurrent Complex | Placement/recovery/RC mapping source | Exact active lab placement/runtime open |
| SCP | Evidence/boundary source | Native spawn/receipt blocked |
| SRP | Evidence/boundary source | Native infection/medical behavior blocked |

## Source implementation baseline

Verified source areas include:

- faction IDs and relation matrix;
- simulation persistence and bounded resource ledger;
- territory registry and chunk claims;
- checkpoint state and territory handover;
- player access incidents and escalation stages;
- RC site config and deployment;
- event JSON loading and legacy migration;
- WarTech MLRS/defense slot configuration;
- McHeli enrollment and capability diagnostics;
- HBM/nuclear configuration boundaries;
- FTB Quest stage mirror for the existing repair mission.

No source claim should be promoted beyond the observed test/build boundary.

## Open completion backlog

### P0 - Build and restore baseline

- run exact-profile startup in disposable lab;
- preserve all matching JAR/config/save backup;
- record live startup, Mixin application, and registry IDs;
- verify no live profile or world changes.

### P1 - Political/diplomatic simulation

- complete faction lifecycle and successors;
- complete bilateral and regional diplomacy;
- complete player trust/reputation/permit/restitution/recovery;
- complete faction-vs-faction and faction-vs-player evidence chains.

### P2 - AI actors and squads

- add exact actor admission and reload behavior;
- complete two persistent faction squads;
- complete Civilian and independent protection;
- prove unrelated same-class actors remain unaffiliated.

### P3 - Frontline and checkpoints

- complete a real RDUC/Chaos or RDUC/local confrontation fixture;
- prove staged orders, contact, withdrawal, capture, resupply, and de-escalation;
- prove chunk unload and multiplayer authority.

### P4 - Frontline construction

- identify exact shelter/trench/checkpoint templates;
- implement post-commit resource-backed construction;
- prove no duplicate placement and compensating rollback.

### P5 - Industrial/arm race

- configure oil/supplies/power/spares/ammunition only with native bridge proof;
- add canonical production graph;
- prevent duplicate recipes and gain loops;
- tie faction military power to real operating evidence.

### P6 - Long-range war

- prove only a native HBM/WarTech/McHeli/defense provider callback;
- implement exactly-once lifecycle and cancel/reconcile/cleanup;
- reject static coordinate success or fake native objects.

### P7 - Anomaly/parasite

- bind RDP Core/SRP/SCP receipts;
- prove evacuation, quarantine, medical, recovery, and faction fallback;
- preserve civilian and independent populations.

### P8 - Stress/release

- 100 sites and 1000 abstract actors;
- bounded materialized actors;
- 30-minute dedicated-server and multiplayer run;
- TPS/heap/GC/forced-load measurement;
- installer, migration, and rollback evidence.

## Acceptance decision

The current repository is **NOT RELEASE READY** for the complete war/political/
military/industrial/long-range simulation. It has substantial persistence,
configuration, event, checkpoint, territory, resource, and test coverage, but
mandatory live-world acceptance remains open.
