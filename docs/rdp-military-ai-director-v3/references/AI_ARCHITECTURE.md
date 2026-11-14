# RDP Military Core V3 — Living World / Entity AI Architecture

**Status:** target architecture, not observed functionality. **Execution owner:** local AI coding agent with the exact Java repository, installed mod JARs and disposable RDP-V3-Lab.

## 1. Product invariants
- World is post-Harvest and inhabited: independent communities, organized RPUC/RDUC, SCP units, Chaos Insurgency, fractured local groups, noncombatants, enclaves. Two billion lost is lore, not NPC entity count.
- Faction ownership is an *individual enrollment*, never a Techguns entity class rewrite. Faction NPCs are not automatically infected, immune, friendly, hostile or immortal. SRP native infection remains authoritative; medical supply is finite and success uncertain.
- The simulation runs on server only. No player must be online for abstract faction-vs-faction tasks to progress; physical activity requires loaded areas and verified native capabilities. No artificial threat against an offline player.
- Experience/learning is bounded policy change from recorded **game outcomes**, never limitless reinforcement growth, omniscience or a generic hostile-Minecraft-mob behavior.
- Military bases control access but are not invulnerable safe zones: site power, services, stored assets, staff and ownership can collapse from RDP events and faction conflict.
- No native WarTech, McHeliCE, Techguns, CustomNPCs or HBM method/class is assumed to exist without inspection of actual JAR signatures and in-game negative controls.

## 2. Two-scale simulation: believable server, bounded TPS
**Abstract layer** (`WorldSimulation`): persistent region/faction/squad/asset records; economic costs, resource scarcity, commitments, diplomacy, rumors, facility health and progress. Advances through deterministic scheduled time budgets, not a giant world entity scan. Unloaded region progress is conservative: no phantom world placement, no simulated exact physical destruction, and no rewards on assumed native success. Produce journal entries and *pending materialization jobs*.

**Materialized layer** (`WorldActorRuntime`): native NPC/entity/vehicle instances when chunks are already loaded, site is eligible, and per-dimension caps permit. Synchronize via `MaterializationReceipt` and `ActorObservation`, never spawn blindly on each reload. Run pathing and real NPC interactions only here. If native actor fails to materialize, retain abstract record and mark `RECONCILE_NEEDED`. The world cannot claim a task 'completed' merely because time elapsed.

### Tick pipeline (server authoritative)
`WorldSignalQueue -> EvidenceLedger -> FactionWorldModel -> BoundedPriorityPlanner -> SquadTaskAllocator -> NativeCapabilityGate -> MaterializationCoordinator -> ReceiptReconciler -> JournalFlush`.

Use explicit bounded queues; per-dimension round robin; no disk/network I/O during Minecraft ticks; update schedule configurable; no force-loading by default; prioritize player-visible NPCs without starving remote factions. Deduplicate signals by `(provider,incident UUID,semantic phase)`. Never aggregate every entity each server tick.

## 3. Entity ownership, native actor and squads

### Durable records
```
FactionActorRecord {
 actorUuid, nativeRegistryId, providerJarSha256, dimension, provenance,
 factionId?, squadId?, homeSiteId?, role, permitIds[], aiProfile,
 materializationEpoch, liveState, lifeHistory[], lastConfirmedServerTick,
 nativeStatus, revision
}
SquadRecord {
 squadId, factionId, homeSite, memberUuidSet, desiredRoles,
 assignedTaskId?, status, missionRevision, moraleBand,
 supplies, fatigueBand, communicationLink, lastKnownReports[],
 reserveSlots, lastConfirmedServerTick
}
```
Enlistment sources: verified native operation receipt, named authored structure roster, specific admin binding with audit log, or proven native producer callback. Natural actor remains unaffiliated unless exact approved template mapping assigns it; `techguns:armysoldier` alone is not enough. A forced spawn can bypass Forge cancellation: confirm entity in server world UUID map after join; track dimension transfer and death separately. Unload = `DORMANT`, not `DEAD`.

### Relationship resolver
Resolve **at the time of interaction** from actor identity, faction diplomacy, player standing, local site jurisdiction, work/visitor permits, confirmed incidents, local knowledge, role and config revision. Return `{relationship,allowedActions,reason,confidence,revision}`. Deny protected machine use without silently converting NPCs to enemies. Separate organization hostility from permission to enter a site.

### Personality and scheduling (no blanket AI replacement)
Each actor has an authored profile: job (`GUARD`, `ENGINEER`, `MEDIC`, `RESEARCHER`, `LOGISTICS`, `CIVILIAN`, `PILOT`, `ADMIN`), routine anchors, morale, fatigue, preferred service tasks, behavior tags and bounded autonomy. Native Techguns AI remains responsible for combat animation, valid target selection and weapon effects; Military attaches only proven relationship/task hooks. CustomNPCs should handle dialogue, professions and native scripted tasks where verified. Use one `TaskArbiter` per actor to avoid duplicate tasks from overlapping AI mods.

`ActorTask` phases: `REQUESTED -> ACCEPTED -> TRAVELING -> INTERACTING -> FINISHED/INTERRUPTED`, with `SUSPENDED_UNLOADED` and `FAILED`. Optional high-level NPC states `IDLE`, `SOCIAL`, `ON_DUTY`, `INVESTIGATING`, `ASSISTING`, `EVACUATING`, `RECOVERING`, `RESTING`. Different roles expose distinct interactions. Never define entity loyalty solely by health or entity type.

### Group AI without hive mind
`SquadCoordinator` maintains membership, role assignment, abstract intent and *local* memory; individual NPCs follow only compatible tasks. Personality, morale, fatigue and communications affect readiness. Group goals: maintain a facility presence, conduct routine patrols, escort civilians, deliver medicine, perform repairs, search for missing comrades in game, withdraw if unable to continue, investigate observed disturbances and cooperate with known allied NPCs. Delegating a native conflict task is conditional on true owner-mod support; the faction planner does not implement weapon guidance or real-world tactics.

Group observations use witnessed events with TTL; no instantaneous information transfer across disabled communications. Member death decreases real roster; survivors may request replacements using finite population and supply records. No group ever gets a fresh full roster for free at chunk reload.

## 4. Site autonomy and persistent construction
`SiteWorldModel`: site UUID, faction owner, 3D claim and subzones, power/service status, command connection, occupants, life support/shelter capacity, stock balances, active construction and defense projects, anomaly exposure, infection pressure, structural damage receipts, current autonomy mode.

Modes: `CONNECTED`, `ISOLATED`, `CAUTION`, `CONTESTED`, `EVACUATING`, `ABANDONED`, `OCCUPIED`, `RESTORING`, `COLLAPSED`. Site autonomy policy may continue ordinary guard patrols, local supply services, quarantine, repairs and evacuation with finite stock even if disconnected. A region can survive without a central faction commander; fallback chains and remnant succession are explicit.

### Visible construction without spawning random bunkers
`ConstructionProject` creates *fictional Minecraft structures* only from verified authored templates: temporary aid station, prefab checkpoint, concrete-themed shelter, debris clearing, maintenance annex, trench-style scenery segment, observation building. No generated template is presumed to exist. Require structure ID and native block palette discovery, site permission, worldgen job accepted, verified after-commit receipt, overlap protection, reserved materials, bounded chunks/tick, undo/repair procedure. Phase: `REQUESTED -> APPROVED -> RESOURCES_RESERVED -> PLACEMENT_SUBMITTED -> COMMITTED -> STAFFED -> OPERATING`, with explicit `FAILED/ROLLBACK`. A world structure remains physically damaged after a disaster; config alone never repairs it.

## 5. Multi-layered perception, relationships, conflict
**Signals:** registered witness, damaged claimed block, explicit player tamper, site alarm, faction radio report, approved anomaly event, recorded missing shipment, observed SRP expansion or verified native injury event. Each signal has `{incidentUUID,sourceActor?,siteId,affectedFactionId,subject?,serverTick,confidence,expiresAt,channel,visibilityScope,originMod}`. Never fabricate detection ranges, native network communications or global knowledge. Report distribution checks actual link status, actor authorization, authenticity, age and anti-spam.

**Reputation:** separate `trust`, `suspicion`, `reputation`, `siteClearance`, `contractRights`, `evidencePending`. Lowest reputation can establish *faction-level hostility* if explicitly authorized by policy, but mere low standing does not magically create target knowledge or permission to spawn anything. Specific facility violations can trigger site-specific investigation and access controls. A player can regain trust through genuine in-game missions and restitution. Named anti-faction organizations can conflict autonomously according to diplomacy and resources, without globally enrolling unrelated NPCs.

**Narrative escalation:** `NORMAL -> SUSPICIOUS -> RESTRICTED -> SITE_ALERT -> SUPPORT_REQUESTED -> EVENT_ACTIVE -> RECOVERING -> RESOLVED`. State gates depend on witnessed and trusted gameplay events, site condition, permits, limited actor resources, player safety/fairness bounds and event cooldown. Explicitly block infinite replacement/respawn, offline-player pursuit, duplicated incident operations and omniscient alerts.

## 6. Faction adaptation — real learning without uncontrolled AI
Use **deterministic, explainable, persistent strategy weights** rather than neural-network training at runtime. A memory is `{factionId,siteId?,contextTag,outcomeTag,severityBand,sourceReceiptId,tick,confidence,priorWeightsVersion}`. Deduplicate; validate causal source; decay confidence; cap per-faction history. Adapt only gameplay management policy: maintenance scheduling, service redundancy, medical-stock priority, evacuation preparedness, evidence threshold calibration, post-catastrophe rebuilding, NPC staffing stability and negotiation preference. No automated evolution of projectile/strike guidance or attack optimization.

Each policy has a numeric `min/max`, update rate, minimum evidence count, history window, cooldown and reversible baseline; show administrator an explanation for every learned adjustment. Faction learning does not create items, change mod registry IDs, bypass claims, change native entity combat rules, or grant information it did not observe.

Example: repeated loss of a site's power services can increase the priority of *fictional maintenance contracts* and spare power services in the next approved build. It cannot guarantee immunity to Flood or COTH. A faction that has exhausted medicine or lost its medical team cannot produce a cure from adaptation alone.

## 7. Native game asset integrations — independent capability gates
**Techguns CE:** register only actors that have proven provenance. Use native AI for combat/animation and native hostility hooks if actually verified; otherwise keep Military affiliation separate from native behavior and label integration `LIMITED`. Do not globally retarget every `techguns:armysoldier`, or assume a native helicopter is the same as a McHeli vehicle.

**CustomNPCs Unofficial:** mirror identity to its faction/script system if real server hooks exist; continue existing role/job/dialogue. Do not trust client packets or mutable scripts as Military authority. Prefer safe, audited server handlers for medical, contracts and site access.

**WarTech Reforged:** `ScenarioAssetOperation` is a durable *game event* with native capability and receipt, not a new weapon system. Lifecycle: `PROPOSED -> VERIFIED -> RESERVED -> MATERIALIZATION_PENDING -> PRESENT -> ASSIGNED -> NATIVE_EVENT_ACKNOWLEDGED -> COOLDOWN -> RETIRED -> ARCHIVED`; early `FAILED/CANCELLED/RECONCILE_NEEDED`. Example assets: existing native scenario prop, vehicle or artillery-themed entity. Military checks permission, owner, scenario type, stock reservation and world eligibility; WarTech alone controls native effects. Do not create targeting, fire-control, missile guidance or simulated strike algorithms. If only a projectile path exists and no verified lifecycle API exists, keep the scenario disabled; do not claim a fake operational vehicle or launcher.

**McHeliCE / WingMan / local UAV addon:** `VehicleTaskOperation` ties persistent entity ID, verified seat/crew registration, fuel/service eligibility, ownership, optional supported native flight-task API and terminal cleanup. Lifecycle: `PLANNED -> REQUESTED -> VERIFIED -> MATERIALIZED -> CREW_BOUND -> TASK_ACTIVE -> TASK_ENDED -> RETURNED/PARKED/RETIRED`. If no real native AI controller, fall back to **abstract transit / parked asset** and report it, not a flying AI bot. Existing McHeliCE physics, camera, vehicle movement and any native defensive systems remain owned by their adapters. UAV reconnaissance reports are scoped by legitimate gameplay sensor sources, validity and faction communication state.

**HBM NTM CE:** finite material stock, machine availability and world structure receipt tracking; explicit site power state. For NPC shelters use authored concrete-themed Minecraft templates; materials deducted only on successful committed placement. Don't replace native block or energy logic.

**SCP / SRP / RDP:** consume incident and infection state. No faction can be universally immune to COTH because of a label. Medicine is a finite service and any native recovery requires verified hooks and resources; otherwise label intervention as symptom/support only. Core owns Flood/Harvest anomaly timing; Military responds to event receipts and changes real site and population state.

## 8. Operation graph and event catalog
`OperationDefinition -> Eligibility -> DecisionReceipt -> ResourceReservation -> WorldEligibility -> AdapterRequest -> NativeReceipt -> ActorAssignment -> Observation -> Outcome -> Settlement -> Archive`.

States: `PROPOSED`, `VALIDATED`, `RESERVED`, `MATERIALIZING`, `READY`, `ACTIVE`, `SUSPENDED_UNLOADED`, `RECONCILE_NEEDED`, `RESOLVING`, `COMPLETED`, `FAILED`, `CANCELLED`, `ARCHIVED`. Store config revision and native JAR capability evidence at operation creation. Materialization must be exactly-once observable across retries/restarts; request acceptance alone != native success.

Event families: `SITE_ROUTINE`, `SITE_ALERT`, `AID_DELIVERY`, `MEDICAL_EVAC`, `CIVILIAN_EVAC`, `MAINTENANCE`, `RECONNAISSANCE`, `FACTION_DISPUTE`, `TERRITORY_CHANGE`, `CONSTRUCTION`, `SRP_QUARANTINE`, `FLOOD_RESPONSE`, `RDP_ANOMALY_RESPONSE`, `NATIVE_WARTECH_SCENARIO`, `NATIVE_MCHELI_VEHICLE_TASK`, `SITE_RECOVERY`. Every event stores affected site, faction, receipts, expected participant count, rollback strategy, visibility and cleanup result.

## 9. Real-server feeling: game design requirements
- NPCs have homes, rosters, shifts, travel plans, remembered incidents and resource limits; encounters can be helpful, neutral, suspicious or hostile depending on specific circumstances.
- Factions independently change ownership, close facilities, relocate, publish notices, ask for aid, rebuild, reopen gates, assign labor or negotiate with other groups.
- Players see evidence in the world: actual workers and guards at loaded facilities, damaged infrastructure, resource inventories, sign/radio announcements, visible medical responses and recorded consequences from prior sessions.
- Actors are still real native mobs when materialized, not pure chat decorations. Conversely, abstract operations do not pretend to fly or fight while chunks are unloaded.
- Variation comes from authored NPC personalities, schedules and reasoned faction state—not random surprise events or universal aggression. Site policy can mark a facility out-of-bounds even to a high-reputation contractor.
- The final-world scenario can remove organized life according to authoritative population ledger, without destroying every other settlement merely because one RPUC base failed.

## 10. Acceptance, diagnostics, instrumentation
Commands (adapt to existing command root): `/faction ai status`, `/faction ai actor <uuid>`, `/faction ai squad <id>`, `/faction ai site <id>`, `/faction ai intel <id>`, `/faction ai learning <faction>`, `/faction ai op <uuid>`, `/faction ai adapters`, `/faction ai doctor`, `/faction ai config validate|reload`. Give operator a precise reason for disabled capability, denied action, missing receipt and current task. Do not expose private server config to unauthorized players.

Regression fixtures: genuine Techguns actor registered plus unrelated non-enrolled soldier; CustomNPC shops and dialogue continue; 2+ squads coexist; chunk unload/reload mid-task; faction site without power; loss of communications; two-player server authority; Flood and native SRP event; death/dimension transfer; valid/denied vehicle access; actual native vehicle task when supported; native WarTech scenario only when actually proven; duplicate operation replay; faction extinct no respawn; 100 sites/1000 abstract actors benchmark plus bounded visible actors. Record timestamps, UUIDs, config hash, JAR hash, target Forge/Cleanroom and game logs. Do not invent FPS/TPS performance metrics; compare to live baseline.

### Release invariant
Only mark a capability `PASS` after successful, reproducible in-world behavior. All other claims must say `LIMITED`, `BUILT_ONLY`, `BLOCKED` or `NOT_RUN`. Ship source, reobfuscated JAR, default config, migration, installer, rollback and exact log/evidence artifacts together. Do not silently replace user's live Lab.
