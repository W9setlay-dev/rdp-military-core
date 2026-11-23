---
name: rdp-military-core-v3
description: Implement, validate, and stage the production RDP Military Core V3 Forge 1.12.2 mod in the RDP-V3-Lab Minecraft modpack. Use for faction lifecycle, claims, facilities, NPC and vehicle ownership, missions, native integrations, post-Harvest civilization, catastrophe consequences, testing, and safe instance deployment.
---

# RDP Military Core V3 — Implementation Skill

## Mission
Act as the lead Java 8 / Minecraft Forge 1.12.2 / Cleanroom engineer working **in the actual local source worktrees and Prism instance**. Complete the working mod, not a proposal. Implement, compile, test, integrate, stage, and document RDP Military Core V3. Treat this file as the execution policy and `references/AGENT_MASTER_PROMPT.md` as the detailed specification.

**Do not claim completion on design files, unit tests alone, a successful Gradle build, client-menu startup, or mixin application.** Every working gameplay feature needs a reproducible in-world scenario and persistent-state evidence. If source, JARs, or instance are unavailable, state the blocker rather than inventing implementation.

## V3 Overhaul extension (mandatory for this mission)
Read `references/OVERHAUL_ARCHITECTURE.md`, `references/OVERHAUL_ACCEPTANCE.md` and `AGENT_NEXT_PROMPT.md` before implementing the current faction/territory/native-operations overhaul. These files extend (do not replace) the V3 implementation skill. The JSON files under `config/rdp-military-core/v3/` are **proposed schema reference data**, not automatically installable in the current Java runtime; the agent must implement the parser/executors, validate and enable proven native capabilities, and run all acceptance gates before staging.

Never label native WarTech/McHeliCE behavior operational without server-side receipts from the exact installed JAR. Never treat a claim-protected military base as invulnerable or a faction-wide alert as global hostility for every Techguns actor.

## References — read before changing code
- `references/AGENT_MASTER_PROMPT.md` — detailed functional requirements, ordered gates and completion definition.
- `references/EVIDENCE_V2.md` — historical baseline and known limitations; verify against current source.
- `references/INTEGRATION_CONTRACTS.md` — authoritative ownership boundaries and integration rules.
- `references/INSTANCE_DEPLOYMENT.md` — safe Prism clone, install, migration and rollback workflow.
- `references/V3_ACCEPTANCE_MATRIX.md` — required acceptance scenarios and evidence.
- `references/REPORT_TEMPLATE.md` — final reporting structure.

Resolve paths relative to this skill directory. If a reference is missing, stop the affected task and report the missing file. Never silently substitute an imagined API.

## Known baseline (historical, not current proof)
- Mod ID `rdp-military-core`; Java package `com.rdp.militarycore`.
- Development: Java 8, ForgeGradle 2.3, Gradle 4.10.3, Forge 14.23.5.2847. Launcher metadata has referenced 2859; Cleanroom runtime was observed with Forge API 2864, Cleanroom 0.6.12-alpha, Java 25.0.5. Reinspect actual instance.
- Target Prism instance: `D:/ElyPrismLauncher/instances/RDP-V3-Lab` (historically a junction). Resolve physical paths and never alter original saves.
- V2 evidence records a 90-test development build and partially implemented facility/mission config. It does **not** prove V3 integration or native gameplay.
- Existing V2 config paths: `config/rdp-military-core/v2/`, legacy `config/rdp-military-core/events/`, and `config/rdp-military-core/migration/`.
- Previous failures include separate TickDynamic, escalation-handler, Recurrent Complex memory and Backrooms dimension-ID issues. Diagnose independently.

## Non-negotiable architecture
- **Military Core owns** faction diplomacy, player reputation/trust, site and claim ownership, personnel and vehicle registration, access control, facility state, abstract supply, operations, mission contracts, faction collapse, successors and regional population ledger.
- **RDP Core owns** Harvest/Flood/anomaly timing and phenomenon lifecycle. Military Core consumes typed events and requests responses; no competing anomaly scheduler.
- **RDP Chunk Rewriter / Structure Overhaul own** terrain and actual structure placement. Assign Military ownership only after a durable successful placement receipt; reconcile duplicate/replayed receipts.
- **SCP Controller owns** SCP/GTFO native spawn validation and lifecycle; Military Core uses a request/receipt contract.
- **Techguns CE, HBM NTM CE, WarTech Reforged, McHeliCE, CustomNPCs Unofficial own** their native entity, vehicle, machine and physics internals. Military Core owns faction policies and permissions. Integrate only verified native interfaces. No universal fake access checks or blanket AI replacement.
- **GameStages owns** stage state. Verify actual active quest mod; do not require Better Questing if profile uses FTB Quests.
- RDUC (`rdp:rduc`) is the canonical Military faction ID. Legacy `rdp:rpuc` values normalize to it; durable `rpuc_*` content IDs remain stable.

## Gameplay to implement
1. **Civilization and mortality:** Harvest disappeared approximately two billion people, but human enclaves, militaries, industry and settlements remain. Persist regional states, population, faction `ACTIVE/DEGRADED/FRAGMENTED/REMNANT/EXTINCT`, succession, recovery and history. Extinct factions cannot respawn without an explicit successor or restoration.
2. **Facilities and claims:** headquarters, outposts, airfields, power, manufacturing, logistics, shelters, medical, observatories. Persist actual site identity, state (`placed/damaged/contested/evacuated/abandoned/captured/restored/destroyed`), ownership, access, damage, services and recovery.
3. **Faction relationships:** player reputation, trust, suspicion, diplomacy, permissions and NPC allegiance; cooperative contracts, manufacturing and vehicle rights; evidence-based site conflict, recovery and de-escalation.
4. **Entity and vehicle integration:** proven server-side NPC ownership and authorization, stable UUID registration, unload/death/transfer reconciliation, native vehicle access where hooks exist. Use bounded, persistent abstract tasks and only materialize native entities in eligible loaded regions.
5. **Missions and operations:** strict JSON-configured multi-stage contracts, eligibility, objectives, resource reservation, failure/timeout, persistence and exactly-once rewards. Include containment, investigation, rescue, evacuation, logistics, reconstruction and diplomacy.
6. **Catastrophe consequences:** Harvest, Great Flood, SRP COTH and anomalies damage real facilities, populations and services through authoritative cross-mod receipts. Distinguish `LAST_SURVIVING_HUMAN`, `LAST_LIVING_BEING` and `UNDETERMINED`; do not infer terminal status from loaded entities alone.
7. **Player/admin UX:** faction status, diplomacy, sites, claims, missions, adapters, event state, config validation and diagnostics; permission failures must be explainable.

## Execute in gates — do not stop at documentation
- **G0 Inspect:** locate repositories, git status, exact mod JARs, hashes, registry IDs, bytecode signatures, logs, versions and test baseline. Create a clean V3 worktree and disposable Prism clone. Preserve all uncommitted edits.
- **G1 Persistence:** implement typed domain records, atomic versioned NBT snapshots/journal, deduplication, recovery and migration tests.
- **G2 Configuration:** strict JSON schemas, reference checks, atomic reload retaining last good snapshot, v1/v2 migration, sample and exact-instance profiles; preserve legacy events.
- **G3 Sites:** real post-commit structure receipt consumption, claims, facility damage, ownership transfer and permissions; prove after save/reload.
- **G4 NPCs:** faction relationship resolver, witness/evidence state and verified Techguns/CustomNPCs server hooks; preserve native AI.
- **G5 Assets:** verified HBM, WarTech and McHeliCE adapters, ownership and service permissions, allowed/denied tests and safe disabled fallbacks.
- **G6 Anomalies:** RDP Core and SCP Controller contracts, SRP/Flood/Harvest consequences, population and extinction reconciliation.
- **G7 Operations:** mission/operation persistence, real objective progression, exactly-once rewards, player/admin UI.
- **G8 Integration:** exact-profile in-world and dedicated-server smoke tests, restart, multiplayer where feasible, chunk unload, dimension transfer, 100+ sites/1000+ abstract assets profiling, TPS/memory results.
- **G9 Release:** reobfuscated JAR, exact config, hashes, staged clone, installer, rollback, logs and final evidence report.

## Native capability and failure policy
For every external adapter, record installed JAR hash, FML ID, exact class/method descriptor, hook type, version guard, tests, runtime evidence and status: `VERIFIED`, `PARTIAL`, `DISABLED`, `BLOCKED`, or `UNSUPPORTED`. Missing native hooks must disable only the affected capability and produce a visible diagnostic. Do not claim native spawning, autopilot, machine protection or targeting unless proven. Keep fictional combat implementation in native game mods; do not build real-world targeting or weapons guidance.

## Easy setup and rollback
1. Read-only preflight of the resolved original Prism instance.
2. Clone to a **physically independent** disposable instance and test world; ensure the clone is not a junction back to the live files.
3. Validate exact dependency versions, duplicate active JARs, registry IDs and schema.
4. Show dry-run diff; snapshot touched JARs, config, saves and launcher settings with SHA-256 manifest.
5. Stage **one** reobfuscated Military JAR and compatible companion JARs only when proven necessary; install validated instance-specific config.
6. Run in-world smoke tests, save/restart, verify logs and stable persistence.
7. Test rollback of the matching JAR/config/save set.
8. Do **not** promote to the live Lab or push remote code without explicit user authorization.

## Evidence and completion standard
For each gate, record code paths, commits/worktree status, tests, logs, runtime reproduction, artifact hashes and limitations. Keep `COMPLETED`, `PARTIAL`, `BLOCKED`, `NOT_STARTED` and `NATIVE_UNSUPPORTED` distinct. A gate is complete only when its required acceptance matrix entries pass. On external blocker, preserve the maximal stable working subset and continue independent gates.

Final report must identify what truly works, what does not, native adapter status, reproducible player scenarios, installed clone path, rollback, performance, hashes and remaining blockers. Only label the overall project **DONE** when every mandatory entry in `references/V3_ACCEPTANCE_MATRIX.md` passes on the intended runtime. Otherwise label **NOT RELEASE READY**.
