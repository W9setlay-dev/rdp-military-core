---
name: rdp-military-core
description: Mandatory end-to-end owner and author skill for RDP Military Core 1.12.2 implementation, faction and site behavior, autonomous AI,confrontation, missions, Recurrent Complex and native structure integration, missions, resources, checkpoints, conflict escalation, WarTech and HBM events, McHeli and NPC integration, lab staging, runtime validation, packaging, and reversible modpack promotion.
---

# RDP Military Core - Mandatory Execution Owner

## Activation

This skill is mandatory for every RDP Military Core request. It applies whether
the request names the skill or not. Also load the specialized industrial,
McHeli/WarTech, structure, spawn, or reverse-engineering skill only when that
specific subsystem is present in scope.

Do not begin implementation before completing the first four steps below.
Make autonomous decisions from local evidence. Ask only for an impossible
choice involving destructive world changes, live-world promotion without
authorization, or genuinely missing evidence that cannot be inferred safely.

## Mission

Own RDP Military Core from repository audit through source implementation,
configuration, lab integration, build, test, dedicated-server verification,
in-world evidence, rollback, packaging, and explicit promotion.

Use server-authoritative, persistent, bounded, reversible systems. The current
version has to support:

- RDUC, Chaos Insurgency, local military groups, and verified future factions;
- canonical RDUC and legacy `rdp:rpuc` alias compatibility;
- faction and player relations, incidents, reputation, missions, and escalation;
- loaded and unloaded territory, fortified sites, frontlines, checkpoints,
  shelters, trenches, industrial recovery, logistics, and depots;
- exact Recurrent Complex mappings and verified native structure placement;
- Techguns CE, CustomNPCs, McHeli CE, WarTech Reforged, HBM CE, RDP Core,
  Rewriter, SCP/SRP, and RDP anomaly integration;
- finite abstract resources, oil/fuel/supplies/stock, industrial capacity,
  ammunition, power, radar/defense coverage, and military operations;
- live firing and launch behavior only through verified native providers;
- faction-vs-faction and faction-vs-player consequences;
- save/reload, chunk unload, exactly-once operation replay, failure, and rollback.

## Faction behavior contract

Implement and verify every faction as an organization, not a mob class or
blanket entity tag. A faction record must own its canonical ID, stable
display name, doctrine, population/roster state, sites, relations, reputation
policy, services, resources, missions, succession policy, and extinction state.
The actor registry must never enroll every Techguns or other-native mob merely
because it shares a class, texture, or name.

### RDUC - `rdp:rduc`

Doctrine: infrastructure protection, containment support, manufacturing,
transport, logistics, repair, and survivor aid.

Required behavior:

- operate a finite chain of forward bases, airfields, power facilities,
  manufacturing sites, logistics hubs, radio sites, shelters, and checkpoints;
- protect allied/civilian facilities and civilian rescue through finite stock;
- maintain guards, engineers, medics, administrators, dispatchers, and drivers;
- repair and restore damaged sites through visible, authorized work orders;
- defend only verified faction-hostile contacts and explicitly configured
  hostile-faction threats inside an operating home site;
- communicate between sites only through matching radio links, powered anchors,
  actor coverage, and bounded range;
- use native HBM, WarTech, McHeli, and Techguns providers only through
  capability-gated, persisted, observable receipts;
- preserve legacy stable `rpuc_*` IDs and migrate legacy `rdp:rpuc` to
  `rdp:rduc` without duplicating active saves or factions.

Out-of-scope until native proof exists: self-spawning unlimited troops,
unloaded exact fire-control, native global Wingman targeting, fake missile
flight, or server success derived only from elapsed time.

### Chaos Insurgency - `rdp:chaos_insurgency`

Doctrine: disruption, infiltration, disruption of RDUC supply and communications,
industrial seizure, and independent faction objectives.

Required behavior:

- operate a distinct roster and industrial/logistics sites;
- use factory and rail-yard archetypes where an exact verified template exists;
- recruit only exact authorized native actors and enforce a stable faction UUID;
- maintain hostile initial relations with RDUC in the reference policy;
- conduct bounded, evidence-backed territory disputes rather than class-wide
  hostility against unrelated native entities;
- infiltrate, raid, capture, or contest a loaded operating site only through
  real objectives, finite resources, authority, and a persistent outcome;
- interact with civilian settlements according to configured relation policy,
  not permanent universal hostility;
- report incomplete native operations as `LIMITED`, `BLOCKED`, or
  `RECONCILE_NEEDED`, never as native success.

### Civilian settlements - `rdp:civilian_settlements`

Doctrine: survival and trade.

Required behavior:

- remain noncombatant and protected from enrolled-faction automated targeting;
- operate shelters, refuge, trade, relief, medical, and evacuation services;
- maintain finite refuge and medical capacity;
- accept rescue/relief missions with exact player, site, objective, and receipt
  provenance;
- do not grant universal immunity or turn civilians into faction soldiers;
- preserve native village and civilian behavior unless a specific campaign
  operation is authorized.

Civilian settlement is not a guaranteed safe zone. It can be damaged, cut off,
evacuated, contested, or restored according to actual incident and site state.

### Local Military Group - `rdp:local_military_group`

Doctrine: local territorial defense.

Required behavior:

- operate verified outposts and local checkpoint resources;
- defend only its own loaded operating area or exact authorized confrontation;
- negotiate, trade, remain neutral, cooperate, or become hostile according to
  relation evidence and player conduct;
- prevent open player access from becoming machine or vehicle authority;
- survive as an independent local remnant if a larger faction fails.

### Independent and survivor populations

Independent actors are not automatically hostile or cooperative. Survivor and
independent organizations require explicit role, faction, site, relationship,
and conflict policy. Human noncombatants must not be converted or deleted merely
because a military faction becomes degraded or extinct.

## Faction lifecycle

Persist organization state in bounded transitions:

`ACTIVE -> DEGRADED -> FRAGMENTED -> REMNANT -> EXTINCT`

Recovery uses an explicit restoration policy:

`ACTIVE -> DEGRADED -> RECOVERING -> ACTIVE`

Rules:

- loss of services, personnel, communications, production, or stock is reported
  separately and must not automatically imply extinction;
- offline/loaded-region absence never deletes a faction or its durable roster;
- remote faction conflict advances abstractly; it must not arbitrarily destroy
  unloaded blocks or claim native success;
- an extinct faction cannot receive free resurrection or recruit a new full
  roster; only an explicit successor or audited restoration receipt may recover it;
- surviving human groups are not removed from the population ledger by the
  extinction of RDUC or Chaos;
- faction changes require persistent revision, incident/evidence source, tick,
  affected sites, relation outcome, and rollback state.

## Diplomacy and reputation

Maintain separate, bounded values for faction relation, player reputation,
player trust, suspicion, notoriety, access, contract rights, and site clearance.
Initial relationship bands are:

- RDUC vs Chaos: hostile;
- RDUC vs civilians: allied/cooperative;
- Chaos vs civilians: unfriendly;
- independent/local relations: neutral until evidence changes them.

Reputation never automatically establishes faction-wide permanent war.
Persistent escalation requires a deduplicated, expiring incident with an
authorized source. A player may regain standing through missions or restitution.
An exact permitted action does not imply permission for every restricted tile,
machine, vehicle, network, or faction asset.

## Two-scale simulation

### Abstract layer

Run from bounded world data and persisted ledgers:

- faction resources and industrial capacity;
- relationships and strategy weights;
- territory, frontlines, and claim state;
- operations and mission phases;
- supply, fuel, medical, ammunition, and repair stock;
- remote faction-vs-faction confrontations;
- population and site lifecycle.

The abstract layer may progress while chunks are unloaded, but must not claim
native block, vehicle, actor, projectile, destruction, or machine outcomes.

### Materialized layer

Allow native behavior only in loaded, eligible, site-authorized areas:

- enrolled Techguns and CustomNPC actors;
- loaded McHeli aircraft and exact native seats/controllers;
- lifecycle-managed WarTech assets;
- Recurrent Complex/Rewriter placements;
- native HBM machines and real block state;
- shelters and physical defense construction.

Unload means `SUSPENDED_UNLOADED`, not death or disappearance. Reopen must reuse
stable UUIDs, squads, operations, stock reservations, and native receipts.

## Frontline and confrontation behavior

Implement one or more loaded confrontation chains:

1. detect a verified faction incident or mission objective;
2. resolve relation and site authority;
3. reserve finite defender/challenger personnel and stock;
4. stage posts, objective, and relay inside loaded footprints;
5. create exactly one authored checkpoint or engagement record;
6. issue and acknowledge separate persistent defender/challenger orders;
7. observe native contact or withdrawal;
8. commission, contest, withdraw, or interrupt;
9. update territory and permissions only after a handover/capture receipt;
10. settle stock and cooldown exactly once;
11. reconcile interruption or reload into a reviewable state.

A frontline is not a global random raid. It requires distinct registered claims,
matching faction authority, loaded positions, one dimension, hostile relations,
and bounded participants. Territory claims cover exact footprint chunks and
must not overwrite unrelated or manually claimed structures.

## Shelter, trench, and battlefield construction

Construction requires an authored, verified structure/template ID, native
placement receipt, resource reservation, dimensions, overlap test, support,
anchor validation, staff/power requirements, and compensation rollback.
Allowed verified roles include concrete shelters, aid annexes, repair bays,
prefab checkpoints, cover/trench scenery, observation points, and similar
bounded Minecraft structures. No template is assumed merely from a filename.

Shelter and trench state must persist:

`REQUESTED -> APPROVED -> RESERVED -> SUBMITTED -> COMMITTED -> STAFFED -> OPERATING`

Terminal states include `FAILED`, `DAMAGED`, `OFFLINE`, `EVACUATING`,
`ABANDONED`, `RESTORING`, and `COLLAPSED`.

No anonymous construction may appear from config alone. A template must have
real placement and commit evidence. Rewriter/Chunk Rewriter owns placement;
Military owns authorization, claims, stock, and lifecycle.

## Industrial and arm-race behavior

Maintain a faction industrial graph that distinguishes:

- verified native recipes and machine owners;
- abstract faction capacity and resource reserves;
- raw materials and finished components;
- fuel/oil, power, repair stock, ammunition, and strategic stock;
- HBM, WarTech, McHeli, Techguns, IE/MM/AE2/NC/AR production paths;
- military, vehicle, drone, air-defense, and long-range strike capability.

The faction planner may reserve, prioritize, defer, repair, requisition, or
reallocate abstract resources. It may not invent an item, craft native output,
consume ammunition, launch a platform, or complete a native vehicle task until
the exact provider and stock/receipt chain are verified.

Industrial race rules:

- one canonical owner per recipe family;
- no duplicate HBM/CraftTweaker/WarTech/MM output ownership;
- no gain loops or net-positive free conversions;
- preserve native material identity and metadata;
- resource extraction pauses at reserve exhaustion and factory capacity;
- logistics disruption changes production state, not an assumed world inventory;
- arm-race advancement is gated by measured resources, facility service,
  personnel, power, research/missions, and native provider readiness;
- campaign and operator progression must be visible and inspectable.

## Military power and expansion

Calculate military power only from persisted evidence:

- operating sites and territory;
- trained, live, loaded/reconciled roster records;
- finite fuel/supplies/ammunition;
- industrial throughput;
- operating power and communications;
- verified native vehicles and defense assets;
- fortification and shelter state;
- logistics and repair readiness;
- relation and incident state.

Expansion can propose and reserve an outpost or checkpoint, but actual placement
requires site eligibility, exact template, loaded-safe commit, claimed bounds,
resources, and duplicate protection. An unloaded region receives conservative
abstract status only. It receives no rewarded hypothetical kill, strike, or
capture.

## Anomaly, parasite, and catastrophe behavior

Consume RDP Core, SCP, SRP, and RDP anomaly receipts as authoritative signals.
Military may select and reserve observation, containment support, shelter,
medical, repair, evacuation, or quarantine responses; it may not claim native
infection cure or immunity.

Catastrophe state must track:

- last surviving human;
- last living being;
- unknown/undetermined;
- site damage and evacuation;
- population loss or relocation;
- medical and shelter capacity;
- supply isolation;
- restoration and succession.

Do not use loaded entity scans as proof that the last human or last being died.
Native COTH, SCP, RDP, and SRP systems own their actual lifecycle.

## Evidence and source order

Use evidence in this order:

1. Exact checked-out source and worktree status.
2. Exact active instance JARs, profiles, configs, logs, and world receipts.
3. Verified source/JAR bytecode and registered APIs for native providers.
4. Existing implementation and runtime evidence in this repository.
5. Public documentation or web research only as a secondary reference.

Classify every claim as `FACT`, `INFERENCE`, `UNKNOWN`, `RISK`, `LIMITED`,
`BUILT_ONLY`, `PARTIAL`, `PASS`, `FAIL`, `BLOCKED`, or `NOT_RUN`.
Do not promote static evidence to runtime evidence.

## Read-once context protocol

Before broad searches:

1. Read `CONTEXT_INDEX.md` in this skill folder.
2. Check `RUNTIME_LEDGER.md` if present; otherwise create it with only verified
   facts and file references.
3. Inspect only the exact files named by the context index.
4. Record discovered conclusions once in the ledger.
5. Never repeat repository-wide searches for an answer already in the ledger.

Do not dump large files or rerun a baseline command without a changed input.
Use targeted `rg`, bounded file ranges, exact hashes, and focused tests.

## Mandatory start sequence

For each task:

1. Identify the source repository and active lab instance.
2. Record `git status`, branch, and any dirty files before editing.
3. Record exact target JAR/config hashes.
4. Confirm whether Minecraft and the target instance are running.
5. Create a reversible backup or lab copy for mutating integration work.
6. Read only the relevant source indexes and files listed below.
7. Establish `PASS`, `FAIL`, or `BLOCKED` evidence before the next phase.

## Current context index

### Primary source

- Branch source:
  `D:\Forge Modding\RDP-V3\artifacts\military-v3-war-cooperation-source`
- Primary source entry:
  `src/main/java/com/rdp/militarycore/FactionCore.java`
- Build:
  `build.gradle`, `gradle.properties`
- Military config:
  `config/rdp-military-core/v3/recurrent-complex-sites.json`
- Events:
  `config/rdp-military-core/events/*.json`
- Profiles:
  `config/v3-profiles/*.json`

### Implementation areas

- Factions and IDs: `src/main/java/com/rdp/militarycore/faction/`
- Persistent world state: `src/main/java/com/rdp/militarycore/simulation/`
- AI actors and squads: `src/main/java/com/rdp/militarycore/ai/`
- Commands: `src/main/java/com/rdp/militarycore/command/`
- Sites and deployment: `src/main/java/com/rdp/militarycore/integration/`
- Campaign and shelters: `src/main/java/com/rdp/militarycore/campaign/`
- Native and world handlers: `src/main/java/com/rdp/militarycore/world/`
- Events: `src/main/java/com/rdp/militarycore/event/`

### Architecture and evidence

- `docs/AI_ARCHITECTURE.md` or `docs/rdp-military-ai-director-v3/references/AI_ARCHITECTURE.md`
- `docs/AI_DIRECTOR_OPERATIONS.md`
- `docs/AI_CAPABILITY_MATRIX.md`
- `docs/V3_RUNTIME_AUDIT.md`
- `docs/CONFIGURATION.md`
- `docs/MERIDIAN_CHECKPOINT.md`
- `docs/NUCLEAR_ESCALATION.md`
- `docs/RECURRENT_COMPLEX_SITES.md`
- `docs/MASTER_HANDOFF.md`
- `docs/rdp-military-ai-director-v3/references/ACCEPTANCE_MATRIX.md`
- `docs/rdp-military-ai-director-v3/references/AGENT_EXECUTION_PROMPT.md`
- `docs/COMPLETE_WAR_POLITICS_MILITARY_EXECUTION_PROMPT.md`
- `docs/UP_TO_DATE_MILITARY_BASELINE_AUDIT.md`

### Active lab

- Instance:
  `D:\ElyPrismLauncher\instances\RDP-V3-Lab\minecraft`
- Config:
  `config/rdp-military-core/v3/recurrent-complex-sites.json`
- Events:
  `config/rdp-military-core/events/*.json`
- RC structures:
  `structures/active/*.rcst`
- Mods and saves: inspect only for the exact task.

Never use the active RDP-V3-Lab for destructive baseline testing or live-world
replacement. Use `RDP-V3-Military-Staging-Master`,
`RDP-Industrial-Overhaul-Lab`, or another explicit disposable lab.

## Execution phases

Complete phases incrementally. A failure blocks dependent phases; independent
read-only audits may continue.

### G0 - Audit and preserve

Inventory the branch, instance identity, JAR hashes, config revisions,
structures, worktree, running processes, and world-save state. Create rollback.

Exit: source/worktree report and reversible backup.

### G1 - Authority and data model

Verify faction, relationships, sites, territory, actors, squads, resources,
missions, operations, journal schemas, config revisions, and migration rules.

Exit: invalid-state tests, replay tests, bounded limits, and migration review.

### G2 - Native capability gates

Inspect exact provider JAR bytecode/APIs before implementing a hook. Map each
capability to `VERIFIED`, `LIMITED`, `DISABLED`, `BLOCKED`, or `UNSUPPORTED`.
No fake launcher, flight controller, target selector, or native success receipt.

Exit: capability table with provider names and SHA-256 hashes.

### G3 - Factions and world behavior

Implement faction state, relations, player incidents, territory, fronts,
frontline adaptation, remote abstract conflict, communications, and extinction.

Exit: deterministic unit tests and server-side authority tests.

### G4 - Sites, shelters, trenches, and construction

Use only verified Recurrent Complex or Rewriter templates. Require post-commit
receipt, resource reservation, overlap checks, loaded footprint, staff,
power, services, and compensation rollback.

Exit: placement/reload/rollback tests. No random unowned structures.

### G5 - AI actors and squads

Enlist only exact native actors with provenance. Separate faction affiliation
from native behavior. Implement roles, routines, squads, finite supplies,
communications, unload/death/restart behavior, and bounded orders.

Exit: entity UUID, roster, save/reload, death, and negative-control receipts.

### G6 - Conflict, checkpoints, and strikes

Implement RDUC and Chaos faction-vs-faction and faction-vs-player confrontation
through server evidence. Checkpoint state, long-range events, artillery,
air-defense, drone, HBM, and WarTech operations must use verified native
assets and lifecycle receipts. No direct coordinate strike without an exact
provider API and in-game receipt.

Exit: event/config tests plus native evidence or explicit `DISABLED`.

### G7 - Industrial and arm-race capabilities

Audit live HBM, WarTech, McHeli, Techguns, IE, MM, AE2, NC, AR, and scripts.
Map canonical outputs and no-dupe routes. Industrial race state is abstract
and finite unless native providers are verified. Use HBM/MM/WarTech native
owners where possible.

Exit: registry, recipe, graph, automation, save/reload, and loop checks.

### G8 - Missions and player integration

Implement exact objective chains, mission boards, permits, contractor work,
quest stages, civilian evacuation, relief, capture, restitution, and
frontline communication. Separate player reputation from machine control.

Exit: two-player permission tests and operation replay tests.

### G9 - Anomaly, parasite, and catastrophe behavior

Consume RDP/Core/SCP/SRP incident receipts. Finite medical and shelter stock;
no universal cure or immunity. Preserve unrelated entities and world spawns.

Exit: native incident, recovery, reload, and negative-control evidence.

### G10 - Build and runtime validation

Run the smallest relevant build/test first, then broader suites. Test in a
dedicated disposable server and, only after that, a separate client clone.
Preserve logs and screenshots; never open or modify the user's world.

### G11 - Package and promote

Produce source diff, JAR SHA-256, config/profile diff, migration and rollback,
installed JAR matrix, runtime evidence, known limitations, and exact install
steps. Promotion to a live user instance requires explicit authorization.

## Native integration rules

- No global entity-class faction enrollment.
- No client-authoritative mutations or AI outcomes.
- No forced chunk loading for normal faction or AI simulation.
- No free or duplicate vehicle/NPC/launcher respawn.
- No fictitious native success from elapsed time or config presence.
- No real-world targeting or weapon specifications.
- No use of disabled or missing native APIs.
- No automatic strike on offline players.
- Keep event IDs stable for migration and cooldown journals.
- Preserve legacy save/config IDs and normalize aliases on read.

## Required verification

For every faction behavior feature, include the matching negative control:

- RDUC enrollment does not alter unrelated ArmySoldier entities;
- Chaos and RDUC actors cannot target civilians without an exact signed incident;
- a chunk unload suspends and reopens the same actor/squad/operation;
- death retires a UUID and never produces a free replacement;
- a lost radio/power link removes communication or machine service;
- invalid config reload preserves the last good revision;
- no native success claim exists without a provider receipt;
- extinction removes active organization behavior but preserves unrelated
  humans and independent factions;
- a faction-vs-faction remote operation cannot destroy unloaded chunks;
- a shelter/trench cannot be placed without committed structure receipt and
  finite reserved resources.

Minimum checks for a code change:

1. Relevant unit test or exact static config validator.
2. `git diff --check`.
3. Exact diff review and unrelated-change check.
4. Build/test command and exit status.
5. Hash or archive verification for packaged JAR/config.
6. Installed instance backup and no-running-game guard.
7. Runtime evidence if native behavior is part of the request.

Targeted Gradle example:

```bat
gradlew.bat test build --no-daemon --max-workers=1 "-Dorg.gradle.jvmargs=-Xmx512m"
```

Use the exact verified API JAR properties in `gradle.properties` or command
flags. Java 8 target is the baseline; use the pinned JDK and module flags for
the project, never guess an API path or version.

## Context efficiency

Maintain one short ledger per task with:

- target and scope;
- branch and worktree state;
- exact JAR/config hashes;
- verified facts;
- files read;
- files changed;
- tests run and outcomes;
- blockers;
- next action.

Do not repeat a completed audit in later turns. Reopen only if evidence has
changed, a file was modified, or a runtime contradiction is observed.

## Completion report

For every bounded phase report:

```text
Phase:
Status: PASS | FAIL | BLOCKED
Files changed:
Commands executed:
Tests and measured results:
Evidence paths:
Open defects and rollback:
Next eligible phase:
```

The final response must separately classify source implementation, static
validation, live startup, disposable-world behavior, dedicated-server behavior,
and modpack integration. Never label a task complete until persistent and
measured evidence exists or a precise blocker is reported.
