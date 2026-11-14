# Release acceptance scenarios (must run against actual game)

The cases below are **required evidence scenarios, not executed test results**.

## Ownership and structure assignment

- **S01 Generated base:** verified structure-complete callback assigns one site UUID, faction, territory and asset slots. All players see the same owner after reconnect.
- **S02 Chunk replay:** unload/reload its chunks 100 times; no duplicate site, claim, staff or vehicle.
- **S03 Existing world:** unmarked pre-existing HBM native structure is not silently assigned. Operator can register an inspected bounding box, with audit log and rollback.
- **S04 Conflicting claims:** explicitly registered site claim wins over broader territorial claim, with a visible explanation for any denied action.
- **S05 Control change:** ownership moves after a completed authorized event. All assets, machine-work-order permissions, site contracts and NPC allegiance are reconciled once; site UUID remains unchanged.

## Diplomacy and relationships

- **D01 Player trust:** RPUC friendly visitor receives dialogue and service access but cannot operate restricted machinery or vehicles.
- **D02 Earned privileges:** authorized contracts grant reputation/trust; GameStages are checked separately. One reward per completed contract, including after restart.
- **D03 Neutral entity:** a naturally spawned Techguns/CustomNPCs unit does not acquire RPUC ownership simply because of its entity class.
- **D04 Faction target predicate:** every enabled native bridge honors explicit faction ownership, directionality and temporary player evidence. Log adapter feature status if native filters cannot be safely intercepted.
- **D05 Restitution:** an escalating site violation creates bounded suspicion and a recoverable dialogue/repair option. Expired evidence leads to de-escalation, do not make reputation ressetable every time.

## Vehicle and machine integration

- **V01 Native vehicle spawn:** after native registry and actual spawn points are validated, the vehicle receives a persistent UUID-based owner and asset profile. Otherwise feature is visibly disabled.
- **V02 Native control enforcement:** an unauthorized second player cannot mount/control a restricted vehicle through any supported native interaction path, including remote packets. A UI-only denial is not acceptable.
- **V03 Server restart:** same vehicle UUID and entitlements persist; no duplicate physical entity is spawned.
- **V04 Manufacturing:** authorized player initiates an HBM native machine job; output and resources reconcile exactly once. If native transaction boundaries cannot be verified, automatic work orders remain disabled.
- **V05 Unloaded facility:** no invented native block production while unloaded; strategic stock accounting does not bypass native crafting or energy systems.

## Events and AI state

- **E01 RDP anomaly:** exactly one authoritative RDP Core event produces one military operation ID; SCP Controller remains responsible for its entities.
- **E02 Missing SCP Controller:** the event reports degraded capability and safe fallback; no direct SCP/GTFO construction by Military Core.
- **E03 Save/reload:** restart between `reserved` and `materializing`; operation resumes or compensates without double spend or double spawn.
- **E04 Saturated budgets:** when max active operations or NPC caps are reached, events remain queued/deferred with a reason, not dropped silently or over-spawned.
- **E05 Site damage:** validate site state progression, maintenance and player reputation response. No indefinite NPC retaliation or spawn harassment.
- **E06 Dynamic anomaly terrain:** after RDP Chunk Rewriter changes a site's surrounding region, site records remain intact and pathfinding requests are invalidated when appropriate.

## Server, multiplayer and performance

- **P01 Dedicated-server/headless:** all adapters initialize server-side; no client-only class loading in common paths.
- **P02 Multiple players:** conflicting rights, personal reputation and contracts cannot be forged through client packets.
- **P03 Absent optional JAR:** Military Core loads with a predictable supported degraded profile, or fails explicitly if truly declared required; no silent half-initialization.
- **P04 Cleanroom profile:** full 300-mod-style test with observed Forge/Cleanroom/JVM and TickDynamic compatibility measured independently.
- **P05 Stress:** >=100 sites, >=1,000 abstract assets, >500 queued historical events and two dimensions; track MSPT, heap churn, active AI counts and journal size under repeatable load.
- **P06 Configuration reload:** malformed, unknown, duplicate or incompatible JSON rejects the entire new snapshot and leaves the previous valid snapshot active.
- **P07 Migration:** old v1 world backup migrates with documented reversible data transformations; prior event definitions are not silently reinterpreted.

## Documentation discipline

Each case needs its test commit, exact mods/JAR SHA256, server log, player action trace, result and defect ticket. Mark results `PASS`, `FAIL`, `BLOCKED` or `NOT_RUN`. No blanket claims of production readiness before necessary runtime scenarios pass.
