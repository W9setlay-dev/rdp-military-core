# RDP Military Core — Complete War, Politics, Cooperation, Escalation and Long-Range War Execution Prompt

## Mission

Act as the execution owner for RDP Military Core. Complete a persistent,
server-authoritative Minecraft 1.12.2/Forge 1.12.2 political-military
simulation in the checked-out repository, with isolated disposable lab and
modpack integration. The final result must distinguish implemented source,
source-tested behavior, static config behavior, live startup, and in-world
proof. Do not substitute a build, JSON parse, mock test, or title-screen startup
for real game behavior.

Load these before repository work:

- `.github/skills/rdp-military-core/SKILL.md`
- `.github/skills/rdp-military-core/CONTEXT_INDEX.md`
- `docs/UP_TO_DATE_MILITARY_BASELINE_AUDIT.md`
- `docs/rdp-military-ai-director-v3/references/AGENT_EXECUTION_PROMPT.md`
- `docs/rdp-military-ai-director-v3/references/ACCEPTANCE_MATRIX.md`

Do not reread baseline documents after they are recorded in the current runtime
ledger unless evidence or source files change.

## Non-negotiable constraints

- Preserve the current worktree and unrelated changes.
- Work in an independent worktree or lab clone. Never modify live saves or a
  running target instance.
- RDUC is canonical `rdp:rduc`; legacy `rdp:rpuc` input normalizes on read.
  Preserve existing `rpuc_*` stable identifiers.
- Register only exact proven native entities and actors. Entity class or
  texture alone never grants faction membership.
- Keep HBM, Techguns, CustomNPCs, McHeli, WarTech, Recurrent Complex,
  Rewriter, RDP Core, SCP, and SRP ownership boundaries explicit.
- Native firing, flight, projectile, missile, infection, and impact mechanics
  belong to their native mod. Military owns authorization, resource reservation,
  operation lifecycle, persistence, receipts, and settlement.
- No offline-player pursuit, fake native success, free respawn, global
  omniscience, class-wide targeting, forced chunk loading, or realistic
  weapon-guidance implementation.
- An extinct faction cannot gain free assets or resurrection. Civilians,
  independent settlements, and unrelated factions remain independent.
- Invalid reload preserves the last known good revision.
- Live configuration and native behavior require exact JAR hashes and
  in-world/server receipts.

## Required simulation domains

Implement or complete the following domains as server-authoritative systems:

1. **Factions**
   - RDUC, Chaos Insurgency, civilian settlements, local military group,
     independent/survivor populations, and verified successors.
   - persistent identity, doctrine, population, personnel, assets, sites,
     relations, resources, missions, strategy policy, lifecycle, and extinction;
   - canonical faction IDs and migration without duplicate records.

2. **Politics and diplomacy**
   - separate faction relation, player reputation, trust, suspicion, notoriety,
     site clearance, contract rights, warrants, and permits;
   - bilateral and regional diplomacy, cooperation, dispute, negotiation,
     restitution, amnesty, de-escalation, and recovery;
   - incident provenance, confidence, TTL, deduplication, and communication scope;
   - no instant permanent war from one player action.

3. **Player cooperation and escalation**
   - contractor, technician, operator, officer, manager, and hostile intruder;
   - mission-board work, restitution, access grants, tile and vehicle controls;
   - WATCH/HOSTILE/WAR are policy stages only until a verified response policy
     authorizes a bounded reaction;
   - allied, independent, and hostile conduct must be selected by evidence,
     not by a broad entity class.

4. **Industrial and military power**
   - finite stock for fuel/oil, supplies, spares, rations, medicals,
     ammunition, power, communications, personnel, and strategic capacity;
   - HBM/MM/IE/AE2/NC/AR/native factories and one canonical recipe owner;
   - operating sites and verified native assets contribute to military power;
   - abstract remote production is conservative and never claims native output;
   - no duplicate ownership, resource gain loops, or infinite reserve refill.

5. **Territory and frontline**
   - exact sites, claims, subzones, chunks, checkpoints, corridors, staging posts,
     depots, shelters, trenches, and repair infrastructure;
   - loaded confrontation chain with posts, objective, relay, participants,
     stock, order acknowledgments, contact/withdrawal, handover, territory
     update, and exactly-once settlement;
   - remote faction conflict advances conservatively while chunks are unloaded;
   - no arbitrary unloaded-world destruction or reward on hypothetical fire.

6. **Construction**
   - concrete shelters, aid annexes, repair bays, checkpoints, observation posts,
     and trench/cover scenery require a verified template and Rewriter receipt;
   - reserve finite resources, validate overlap/bounds/support, commit once,
     reconcile partial/failed placement, and compensate rollback;
   - every structure remains vulnerable to damage and catastrophe.

7. **AI actors, squads, and cooperation**
   - exact Techguns/CustomNPC/native provenance, stable UUID, role, duty/rest,
     route, squad, task, communication, morale/fatigue/supply, and lifecycle;
   - distinct RDUC and Chaos behavior and at least two persistent squads;
   - unload suspension, save/reopen, death, retirement, replacement, transfer,
     and no duplicate actor or free replenishment;
   - civilian and settlement protection unless a native incident proves otherwise.

8. **Long-range war**
   - evidence-driven artillery, loitering drones, cruise/strategic effects,
     air defense, radar, interceptors, HBM missile, McHeli, and WarTech event
     lifecycles;
   - stage, reserve, capability check, submission, native receipt, active,
     cooldown, outcome, cleanup, and reconcile needed;
   - only exact observed native assets and matching in-world authorities may fire;
   - disabled native APIs remain visibly limited and cannot spawn a fake prop.

9. **Anomalies and parasites**
   - consume RDP Core, SCP, SRP, and RDP incident receipts;
   - medical, quarantine, shelter, evacuation, and support require finite stock,
     staff, power, and a verified native service;
   - no universal parasite cure or immunity;
   - preserve population and survivor uncertainty where producers are missing.

10. **Industrial, political, military race**
    - factions compete through site access, production, logistics, personnel,
      research, defenses, territory, and diplomacy;
    - expansion and arm-race readiness require real or abstract reserves,
      operating capacity, and native provider gates;
    - defeat means degradation/fragmentation/remnant, never forced human deletion.

## Execution gates

Complete the gates in order. Independent static work may continue after a
blocked gate, but dependent behavior stays blocked.

### G0 - Reconcile baseline

Inventory branch, worktree, build, exact JARs, runtime, profiles, active
structures, event files, world state, and running process. Freeze live edits.
Create source/build/instance hashes and rollback.

Exit: `UP_TO_DATE_MILITARY_BASELINE_AUDIT.md` accepted and runtime ledger filled.

### G1 - Versioned persistence and migration

Verify data schemas and implement or complete:

- faction records and canonical alias migration;
- player and faction standing;
- assets and actor records;
- squads and operations;
- site/territory/chunk ownership;
- resources and transactions;
- incidents and communication;
- operation and construction journals.

Exit: save/reopen, replay, migration, corruption, and future-schema tests.

### G2 - Strict configuration

Implement or verify parser, reference validation, duplicate-key rejection,
last-good reload, config revision pinning, profile-site relationship checks,
legacy event migration, and live diagnostics.

Exit: malformed JSON rejected, active state preserved, reload/restart proven.

### G3 - Faction and diplomacy engine

Implement faction lifecycle, bilateral relations, local regional relations,
successors, player standing, incident evidence, and de-escalation.

Exit: unit tests plus server-side authority tests.

### G4 - Sites and territory

Complete exact RC/Rewriter site registration, subzones, claim precedence,
capture transfer, protection, repair, loss, evacuation, abandonment,
restoration, and territory handover receipts.

Exit: live disposable-world placement/reopen/multiplayer/rollback evidence.

### G5 - Actor and squad implementation

Complete exact native actor admission, routines, roles, squads, comms,
observation, injury/death, transfer, unload, death, retirement, and replacement.
Preserve native actor AI and no blanket class enrollment.

Exit: UUID-ledger, two faction squads, negative controls, restart evidence.

### G6 - Frontline and political conflict

Implement or complete checkpoint, contest, withdrawal, capture, supply,
de-escalation, negotiations, faction-vs-faction and faction-vs-player
operations. Keep no-offline-player pursuit and bounded participation.

Exit: dedicated-server confrontation fixture and post-restart results.

### G7 - Long-range strikes and defense

Implement or verify native event adapters for artillery, drones, air defense,
MLRS, HBM, McHeli, and WarTech. No fake provider success.

Exit: native receipt or explicit disabled status for each capability.

### G8 - Industrial arm race

Audit live recipes and outputs; implement finite abstract and native bridges
only for verified ownership and material balances. Add military production
tiers, maintenance, transport, hangars, logistics, shelters, and strategic
manufacturing.

Exit: registry/recipe/build/automation/save/reload/no-dupe checks.

### G9 - Missions and player loop

Complete or verify exact contract objectives, permits, contractor work,
restitution, evacuation, repair, relief, capture, reward, quest mirror,
and no-duplicate settlement.

Exit: two-player mission and permission acceptance.

### G10 - Catastrophe and anomaly

Connect RDP/Core/SCP/SRP incident receipts to finite faction/medical/shelter
fallback. Prove no universal cure, no civilian conversion, and no false
last-human/last-being claim.

Exit: dedicated incident/restart/negative-control evidence.

### G11 - Stress and release

Run 100-site/1000-abstract-actor or clearly scoped stress fixture. Measure TPS,
heap/GC, forced chunk loads, tick cost, logs, and duplicate state. Run
installer and rollback.

Exit: evidence package and release candidate.

## Stop and diagnostic rules

Stop mutation and report a precise blocker when:

- source/instance identity is ambiguous;
- a save or world may be live or user-modified;
- an exact native API cannot be established;
- a JAR or registry mismatch can affect save continuity;
- resource or recipe ownership has duplicate unbounded routes;
- placement can overwrite existing structures or player modifications;
- runtime memory/heap or crash evidence suggests data loss.

Continue independent read-only audit and preserve the maximal stable subset.

## Acceptance matrix

At minimum demonstrate:

- AI-01 through AI-22 in the exact acceptance matrix;
- two factions with real distinct actors and persistent squads;
- faction-vs-player and faction-vs-faction incident outcomes;
- one real checkpoint or frontline chain;
- one verified shelter/trench/construction chain;
- one verified long-range or defense native capability or explicit disabled status;
- finite industrial/resource race behavior;
- save/reload/chunk unload/multiplayer/rollback;
- no unrelated actors or settlements silently converted;
- no offline player pursuit or hypothetical native success.

## Required phase report

```text
Phase:
Status: PASS | PARTIAL | FAIL | BLOCKED | NOT_RUN
Files changed:
Commands executed:
Tests and measured results:
Native provider/JAR hashes:
In-world/server receipts:
Evidence paths:
Open defects:
Rollback reference:
Next eligible phase:
```

The overall result is complete only after mandatory acceptance passes. Otherwise
the final status remains `NOT RELEASE READY` with exact remaining gates.
