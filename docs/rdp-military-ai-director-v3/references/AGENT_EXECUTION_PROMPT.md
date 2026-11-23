# LOCAL CODING AGENT — NEXT EXECUTION MISSION: RDP Military Core V3 / Living World AI

This prompt is superseded in scope by
`docs/COMPLETE_WAR_POLITICS_MILITARY_EXECUTION_PROMPT.md` and the up-to-date
`docs/UP_TO_DATE_MILITARY_BASELINE_AUDIT.md`. Use the new files for complete
war/politics/industrial/long-range implementation; use this prompt for the
living-world AI gate detail.

## Primary mission
Work directly in the REAL `rdp-military-core` repository, RDP companion repositories when explicitly required, and an isolated clone of the physical `D:/ElyPrismLauncher/instances/RDP-V3-Lab`. Load this `SKILL.md` and the baseline `rdp-military-core-v3` skill before taking any action. Implement, build and verify persistent AI groups, living faction autonomy and true owner-mod integrations. Treat this as a production coding mission. Do not stop after producing Markdown or changing JSON. Do not use historical file names or internet documentation as native API evidence. Maintain the current version baseline until compatibility evidence requires a change, and never upgrade the live instance speculatively.

## Hard invariants
- Preserve all dirty work and original saves, including previous V2 receipt changes. Use Git worktrees and physically separate instance copy. Confirm Windows junction target and hashes. No destructive `git reset`, `git clean`, global mod upgrades or live profile edits.
- One server-authoritative faction/member identity; local NPC task assignment must not override the actual native mod's world/entity ownership. Vanilla Forge cancellation is not assumed sufficient for forced spawns.
- No blanket registration of `techguns:armysoldier` or other native classes into RDUC or parasites. Unowned natural entities stay unowned unless specific audited provenance exists.
- Never assert functioning McHeliCE AI flight, WarTech native event, CustomNPC script or HBM machine transaction without bytecode + actual in-world receipt proof on exact installed JAR.
- RDP Core owns Harvest/Flood anomaly origin; SRP owns COTH infection; Military consumes receipts. Factions have finite rescue/medical stock, and extinction persists.
- Native combat, projectile effects, targeting and guidance are owned by native Minecraft mods. Implement only game-level ownership/task/operation state and owner API delegation, not real-world weapons control.

## Execute gates A0–A10

### A0 — Reconnaissance and capability evidence
Read current source, `gradle.properties`, active mixins, existing V2 `SimulationData`, `V2ConfigLoader`, site/personnel APIs and test reports. Inventory profile and selected world in READ-ONLY mode. Hash Forge/Cleanroom/Techguns CE/CustomNPCs Unofficial/WarTech Reforged/McHeliCE/WingMan/local UAV addon/HBM CE/RDP Core/Rewriter/SCP Controller/SRP JARs. Inspect **actual bytecode** for entity attributes, server callbacks, world spawn contracts, AI task controllers, block capabilities and vehicle seat control. Produce `docs/AI_CAPABILITY_MATRIX.md` with method descriptors and a negative control for every enabled capability. Mark absent or divergent APIs disabled. Record active instance and launcher Java vs Gradle Java independently.

### A1 — Durable personnel and faction actor enrollment
Extend authoritative save types with `FactionActorRecord`, `SpawnProvenance`, `ActorMembership`, `ActorHistory`, `SquadRecord`. Implement admission candidate, post-world-map confirmation, lifecycle transitions (loaded, unloaded, death, transfer, retirement), and idempotent lineage. Avoid tick-time global scans. Admin `enroll` command must require specific entity UUID, faction, permission and audit receipt. Backwards-compatible V2 migration, no saved actor orphaned. Test native Techguns actor and unrelated same-class actor, plus CustomNPCs actual instance.

### A2 — Behavioral composition for native actors
Add `AIProfile`, `RoutineSchedule`, `ActorTaskArbiter`, `PerceptionBuffer`, `RoleService` and `ActorStateMachine` with finite, inspectable transitions. Register tasks only through safe native owner capability. Prioritize survival/evacuation, service work, social and medical roles, nonviolent interactions, guard shift and investigation; delegate any native hostile encounter behavior as native task. Ensure CustomNPC dialogues, scripted quests, shops and vanilla AI survive. Add role-specific debug reason lines; no duplicate or competing AI task injection.

### A3 — Squad coordination
Persist stable group roster and service orders. Implement `SquadCoordinator`, `SquadAssignment`, `GroupObservation`, shared morale/fatigue/supply, member availability, controlled join/leave, fallback if command lost, cancellation on facility collapse. Groups have distinct routines and autonomous interests and may help allied factions; no hive-mind detections. Test at least two simultaneous groups of different factions with player interaction and unload/reload.

### A4 — Site autonomy + visual world changes
Reconcile actual Rewriter post-commit structure IDs into site claim/subzone map. Implement `SiteWorldModel`, state-dependent services, small authored Minecraft site upgrade tasks, material reservation, after-commit structure receipt and rollback. Support named concrete-themed shelter/field hospital/checkpoint/scenery templates **only if actual authored IDs exist**; never invent template names or block palettes. Independent isolated installation can perform bounded repairs and evacuations without making the base safe from RDP anomaly or SRP.

### A5 — World intelligence and faction relationships
Implement scoped evidence sources and expiration, local knowledge, report distribution tied to *verified* communication status, diplomacy, site jurisdiction and permits. Add faction-to-faction dispute and cooperation contexts, reputation consequences and fair de-escalation paths. A player with minimum reputation may be hostile to a particular faction but other factions and random Techguns mobs must remain separate. Actor must be able to explain why it thinks another actor/player is suspicious or hostile. Never chase absent players or endlessly respawn responses.

### A6 — Bounded faction experience / adaptation
Implement `FactionExperienceLedger` and versioned explainable management policy weight adjustments with strict min/max bounds, evidence thresholds, cooling periods and decay. Learning examples: maintenance scheduling, supply redundancy, medical inventory prioritization, safer evac fallback, evidence quality and diplomacy. No unbounded ML, auto-generated entities/items, or gameplay-perfect intelligence. Test rollback of corrupt memories, deterministic replay and lack of omniscient communication.

### A7 — vehicle and WarTech strikes / operation event adapters
Build versioned capability gates. McHeliCE integration must separately prove actor spawning, vehicle ownership, seats, crew assignment and actual bot task control (possibly from verified installed companion). If native AI isn't present, support PARKED / ABSTRACT_TRANSIT as honest fallback. WarTech scenario events must implement an exact-once operation **lifecycle** that includes native presence and status receipts, resource usage, persistence, cancellation and cleanup, while leaving native weapon mechanics exclusively in WarTech. Handle optional WarTech native scene without a prefab physical launcher only if the installed native API actually supports that operation; otherwise disable it. Test ownership, non-duplication, save/reopen and invalid/absent capability behavior.

### A8 — Medical, SRP and anomaly ecosystem
Build `MedicalStock`, `ExposureObservation`, `QuarantineTask`, `SupportRequest`. A medical unit requires equipment, personnel, authorized service and actual native state; do not claim cures unless supported by installed SRP/API. Treat medics as finite NPCs. Investigate zombie/parasitic replacements without duplicating entities or conflating unrelated Techguns actors. Flood, COTH and anomaly events are incoming owner incidents, never generated anew by Military. Test facility collapse and fallback chains.

### A9 — JSON v3 AI definition loader and live config
Implement strict config schema from bundled example data `config/rdp-military-core/v3/ai` with duplicate-key rejection, references, immutability, event capability checks, per-profile defaults, safe atomic hot reload and migration. Config revisions pin existing operations. Validate all cross references, registrar permissions and template IDs against actual instance. Include operator diagnostics and documentation. Ship actual parser tests; reference JSON alone is not a working feature.

### A10 — Real-world-game acceptance and release
Run Java 8 target build, standard unit tests, dedicated server and integrated client test with true JARs. Spawn registered Techguns/CustomNPC actors and verify independent routines and native dialogs. Exercise a faction-vs-faction story incident, player intrusion, safe refusal of protected tile interaction, allied relief mission, facility loss, outage, SRP event, one verified McHeliCE task if available, one verified WarTech scenario if available, and 30+ minute stress/save/reload fixture. Record entity UUIDs, class/provider identity, owner decisions, native task receipts, branch/commit, artifacts and sha256. Verify no duplicate squads and no strange class-wide targeting. Record actual TPS/heap/GC and forced chunk loads. Provide staged reobfuscated JAR, config package, operator docs, safe installer and rollback manifest. Mark blocked/native-disabled slices transparently and do not call product complete if mandatory acceptance is missing.

## Required architecture modules
`com.rdp.militarycore.ai.actor`, `.ai.squad`, `.ai.world`, `.ai.site`, `.ai.intel`, `.ai.learning`, `.ai.operations`, `.ai.adapters`, `.ai.medical`, `.ai.config`, `.ai.debug`, `.ai.persistence` — names may adapt to source conventions, but boundaries and ownership remain explicit. Add deterministic pure-model tests; hook owner-mod integration under separately testable adapters and preflight.

## Implementation definition of done
- At least 2 factions with real enrolled Techguns/CustomNPCs actors and observable distinct schedules (not fake UI only).
- At least 2 concurrently tracked squads, persistent across unload, death and restart, no duplicate roster/entity UUID.
- At least 2 visibly changing real sites using post-commit receipt and permissions; tests include unauthorized block/tile interactions.
- A faction can repair, lose, abandon and restore a facility with finite supplies; an unrelated faction/settlement remains independent.
- Player cooperation and hostility both have in-game consequences, with finite and explainable responses.
- Scoped intel + memory changes can be inspected and replayed; no omniscient intelligence and no infinite NPC population.
- Every native McHeliCE/WarTech feature is either actually verified as functional or clearly disabled and reported; no fake bots/events.
- All installed files reproducible from source, staged in separate instance, with migration and rollback verified.

## Final status report format
For each A0–A10: `commit`, `files changed`, `tests`, `exact JAR hashes`, `native class/method evidence`, `in-game scenario`, `persistent save evidence`, `result [PASS|PARTIAL|BLOCKED|NOT_RUN]`, `remaining gap`. Include a short playthrough showing life at an ordinary facility, a player incident, a faction recovery event, an independent operation and persistent consequences. No speculative success labels.
