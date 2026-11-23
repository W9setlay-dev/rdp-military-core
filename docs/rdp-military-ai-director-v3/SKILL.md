---
name: rdp-military-ai-director-v3
description: Build and verify persistent faction NPCs, squad AI, site autonomy, bounded world simulation, native entity/vehicle task adapters, faction learning and event lifecycles for RDP Military Core 1.12.2.
---

# RDP Military Core — Living World AI Implementation Skill

## Authority and use
This skill is subordinate to the mandatory `rdp-military-core` skill for every
RDP Military Core request. Load `.github/skills/rdp-military-core/SKILL.md`
first; then use this file for living-world and entity-AI scope.

This skill **extends** `rdp-military-core-v3`; do not replace or bypass its G0–G9 and S0–S9 requirements. Before changes read this file, `references/AI_ARCHITECTURE.md`, `references/AGENT_EXECUTION_PROMPT.md`, `references/ACCEPTANCE_MATRIX.md`, `references/NATIVE_CAPABILITY_CONTRACTS.md`, and the bundled baseline references. The *actual* checked-out source, installed Lab JARs and observed runtime evidence supersede public pages and historical V2 notes. Work in a clean worktree and independent Prism clone. Do not modify the user's original RDP-V3-Lab, saves, configs or uncommitted files without explicit consent.

## Mission
Turn RDP into an autonomous post-Harvest world with persistent faction organizations, believable Techguns CE and CustomNPCs actor behaviors, coordinated NPC groups, logistics/medical/site operations, territorial ownership, bounded adaptation and supported McHeliCE/WarTech native event appearances. Faction power starts higher than player power but is finite; it can fragment, withdraw, recover or go extinct. Techguns native entities remain native. No class-wide faction enrollment. No fake vehicle autopilots. No magical respawn, unlimited resources or omniscient communications.

## Non-negotiable integration ownership
- **Military Core:** registry, affiliation, squad/task manager, site autonomy, evidence and relationships, abstract operations, policy learning, persistence, permissions, budgets, event lifecycle and reconciliation.
- **Techguns CE / CustomNPCs Unofficial:** native actor navigation/behavior/combat/dialogues; modify only through inspected server hooks and compatible integrations.
- **McHeliCE / verified companion:** native vehicles, flight mechanics, AI-control capability if truly present; Military assigns ownership and high-level abstract tasks only.
- **WarTech Reforged:** native gameplay asset behavior; Military owns scenario event lifecycle, records, permission and cleanup. Do not implement external targeting or weapon guidance.
- **HBM NTM CE:** native materials, facilities, machinery; Military can request confirmed authored *Minecraft structure templates* and account for site resources.
- **RDP Core / Rewriter / SCP Controller / SRP:** anomaly origin, terrain placement, SCP lifecycle and native infection respectively. Consume their receipts and state; do not duplicate owners.

## Development discipline
1. Audit source, installed JAR hashes, registry IDs, actual server APIs, mixin conflicts and installed AI companion mods; mark each native capability `VERIFIED`, `LIMITED`, `DISABLED`, `BLOCKED` or `UNSUPPORTED`.
2. Preserve V2 saves and receipts; use migration journals and immutable revision-pinned config snapshots. No mass automatic enrollments by entity class or spawned mob labels.
3. Implement authoritative server-side `FactionActor`, `Squad`, `Site`, `Region`, `Intent`, `Operation`, `Experience`, `MedicalStock` records. Every native actor gets a stable UUID and checked provenance.
4. Implement two simulation scales: physically materialized native actors in loaded chunks and abstract roster/tasks in unloaded regions. Never spawn in an unloaded chunk, force-load indefinitely or treat an unloaded entity as dead.
5. Implement actor behavior via verifiable task results: schedule, interact, guard service zones, ask/deny access, support NPCs, repair, evacuate, treat infection if native hooks exist, and delegate native conflict behavior to respective mods.
6. Implement faction/squad learning as **bounded, inspectable game policy adaptation** (site recovery, service resilience, relief prioritization, alert accuracy); no unbounded ML, retaliation optimization or automatic global hostility.
7. Event families must have persistent state from proposed through archive, caps, cooldown, offline-player policy, resource reservations, native receipts, retries and exactly-once settlement.
8. Make the post-Harvest world appear inhabited through schedules, travel records, radio notices, quests, requests for help and world-state changes—not just NPC density. Factions may have hostile relationships and independent conflict, but player involvement is not mandatory.
9. Supply installable configs **only after** implementing parser, semantics, native capability guards and exact-profile acceptance. Bundled examples under `config/.../ai` are *not plug-and-play* until the runtime recognizes them.
10. Compile Java 8 target, run deterministic tests, then integrated server and multiplayer smoke tests in the isolated Lab; record JAR/config hashes, receipt IDs and snapshots. A build/client-menu start does not prove gameplay.

## Completion gate
Only announce FULL PASS when mandatory acceptance scenarios in `references/ACCEPTANCE_MATRIX.md` are proven in game, with exact JAR evidence and 30-minute+ runtime test. Otherwise report explicit capability-level `PASS`, `PARTIAL`, `BLOCKED`, `NOT_RUN`, `UNSUPPORTED`. Include instructions for installation, validation, rollback and admin diagnostics. The exact native rendering, AI-control and entity spawn behavior must be observed; do not fabricate observations.

## Safety and scope
Implement fictional Minecraft NPC state machines and integrations only. Keep detailed weapon effects, fire control, targeting, guidance and projectile behavior entirely within existing native mods; this skill provides no real-world weapon design or operational guidance. Native actions absent in the installed JAR remain disabled. Keep player responses finite, explainable, optional for story mode, and no automated persecution of offline players.
