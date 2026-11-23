# RDP Military Core — local AI engineering agent task

You are the lead Minecraft Forge 1.12.2 / Cleanroom architect implementing the production overhaul of `rdp-military-core`, Java package `com.rdp.militarycore`. The existing user-provided README is the authoritative baseline, and this directory is a **v2 design/config package**, not executable Java code. Work inside the actual local repository and use a feature branch. Preserve changes already in progress.

## Mission

Implement a persistent, server-authoritative military faction simulation with RDUC (`rdp:rduc`), Chaos Insurgency, civilians and independent actors, supporting site/structure/entity/vehicle ownership, claims, player relationships, native-mod integration, complete incident lifecycles, bounded NPC operations, cooperative missions, contracts and AI behavior policy. Legacy `rdp:rpuc` faction values normalize on read, while stable `rpuc_*` mission and facility identifiers remain unchanged. The simulation must connect to RDP Core, RDP Chunk Rewriter, SCP Controller and RDP Structure Overhaul without overlapping ownership. Keep native third-party game mechanics native.

## Mandatory workflow

1. Inspect `README.md`, `DESIGN.md`, `RECONCILIATION.md`, `DECISIONS.md`, `RESEARCH.md`, `TESTING.md`, changelog, Gradle and source tree before editing.
2. Obtain exact JAR filenames, SHA-256 fingerprints, Forge/FML mod IDs, public methods, loaded classes and signatures from the installed profile. Never invent class names, interfaces, spawn IDs or successful validation results.
3. Make a compatibility table for Forge 2847/2859/2860/2864, Cleanroom 0.6.12-alpha, build JDK 8 versus observed runtime JDK 25.0.5, MixinBooter and each installed mod. Distinguish build target from live deployment target.
4. Run existing tests and preserve baseline evidence. Identify the TickDynamic crash blocker separately from Military Core implementation.
5. Implement slices in `IMPLEMENTATION_ROADMAP.md` sequentially. Every slice must have source changes, deterministic unit/integration tests, actionable logs and an explicit pass/fail record. Do not mark a slice complete because a stub compiles.
6. Load proposed v2 JSON via strictly validated versioned DTOs, cross-reference checks and atomic reload. Leave unverified native entity bindings disabled until verified. Implement migration for old event definitions without silently changing their semantics.
7. Persist faction, player, site, incident, claim, asset and operation states across unloaded chunks, crashes and restarts without duplication. Enforce server permissions at actual native interaction/control boundaries. Never rely on client UI for authorization.
8. Implement typed adapters: `RdpCoreBridge`, `SCPControllerBridge`, `RdpChunkRewriterBridge`, `StructurePlacementBridge`, `TechgunsBridge`, `HbmCeBridge`, `WarTechCeBridge`, `McHeliCeBridge`, `CustomNpcsBridge`, `GameStagesBridge`. Names are internal proposed classes, NOT evidence of external APIs. Do not import optional mods into core data classes.
9. Include native fallback status per capability; optional failures cannot crash world creation. A feature that cannot enforce permissions must disable managed native spawns rather than silently allow bypass.
10. Demonstrate in-game player reputation, facility repair, missions, site claims, vehicle ownership transfers and anomaly-response events. Record actual traces of player interactions, entity unload/reload, restart, multiple dimensions and multiplayer.
11. Produce deterministic, bounded AI and event scheduling. Do not implement external weapon guidance, ballistic algorithms, or native mod physics replacements.
12. Commit only verified, cohesive changes. Never overwrite uncommitted user work or push to remote without a user request. Report uncommitted changes precisely.

## Stop criteria for declaring release-ready

- Full config load/reload/migration with exact validation evidence.
- No duplicate operations, assets, claims or reward issuance on restart.
- Player roles and faction decisions enforced server-side, including native vehicle control checks.
- Worldgen-based claims assigned only after verified placement; no arbitrary overwrite.
- RDP incidents stay owned by RDP Core / SCP Controller boundaries.
- Optional mods are compatible, explicitly disabled, or covered by a tested degradation path.
- In-game dedicated-server/multiplayer smoke tests completed against matching profile binaries.
- Performance and persistence tests are measured and reproducible.
- Existing bugs including TickDynamic collision documented or fixed with direct evidence.

## Required final report

For each slice: implementation status; actual modified paths; API evidence; tests run with commands and results; runtime proof; known gaps; performance; installation instructions; schema migration; commit status. If the runtime cannot start, report this as blocked, not complete. Never claim actual entity AI worked based solely on configuration files or successful mixin application.
