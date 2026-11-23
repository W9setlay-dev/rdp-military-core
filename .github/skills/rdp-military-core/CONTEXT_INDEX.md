# RDP Military Core Context Index

Use this index instead of broad repository rereads.

## Fast routing

| Need | Read first |
|---|---|
| Source state and build | `../../../../build.gradle`, `../../../../gradle.properties`, `FactionCore.java` |
| Faction IDs / aliases | `../../../../src/main/java/com/rdp/militarycore/faction/FactionIds.java` |
| Persistent simulation | `../../../../src/main/java/com/rdp/militarycore/simulation/SimulationData.java` |
| Tick decisions | `../../../../src/main/java/com/rdp/militarycore/simulation/SimulationRuntime.java`, `DecisionDirector.java` |
| AI actors / squads | `../../../../src/main/java/com/rdp/militarycore/ai/` |
| Native providers | `../../../../src/main/java/com/rdp/militarycore/ai/adapters/`, `McHeliVehicleProvider.java` |
| Sites / RC | `../../../../src/main/java/com/rdp/militarycore/integration/RcSiteConfig.java`, `RegisteredSites.java`, `SiteDeployment.java` |
| Recurrent Complex config | `../../../../config/rdp-military-core/v3/recurrent-complex-sites.json` |
| Events | `../../../../config/rdp-military-core/events/*.json` |
| Checkpoints | `../../../../src/main/java/com/rdp/militarycore/simulation/CheckpointRecord.java`, `DecisionDirector.java`, `CheckpointCommand.java` |
| Nuclear | `NuclearEscalation.java`, `NUCLEAR_ESCALATION.md` |
| Current runtime status | `V3_RUNTIME_AUDIT.md`, `AI_CAPABILITY_MATRIX.md` |
| Active lab config | `D:\ElyPrismLauncher\instances\RDP-V3-Lab\minecraft\config\rdp-military-core\` |
| Disposal test evidence | `D:\Forge Modding\RDP-V3\artifacts\` and exact scenario directories |
| Complete execution prompt | `../../../../docs/COMPLETE_WAR_POLITICS_MILITARY_EXECUTION_PROMPT.md` |
| Up-to-date baseline audit | `../../../../docs/UP_TO_DATE_MILITARY_BASELINE_AUDIT.md` |

## Known state

- RDUC canonical ID: `rdp:rduc`.
- Legacy RPUC/RPUC alias: normalize to `rdp:rduc`; preserve legacy stable keys.
- Chaos Insurgency canonical ID: `rdp:chaos_insurgency`.
- Local Military Group canonical ID: `rdp:local_military_group`.
- Recurrent Complex IDs are case-sensitive filename stems.
- `militar` is RDUC and has the `rduc_ground_troops` two-member guard squad.
- `Outpost` is RDUC.
- `basemilitar` is RDUC and contains lifecycle-managed MLRS plus defense assets.
- `factory` is Chaos Insurgency.
- `HostileOutpost` is Chaos Insurgency.
- `puesto` is Local Military Group.
- `nuclearsilo` is RDUC and remains paired with `HostileOutpost`.
- WarTech and HBM native firing remain capability-gated and require runtime evidence.
- McHeli autonomous dispatch, WarTech fake scenarios, and exact native flight
  claims are not automatically complete.
- Faction behavior must be organization-level; entity class alone does not
  establish faction membership or hostility.
- RDUC and Chaos relations, resources, sites, and operation outcomes must persist.
- Civilian and independent populations must survive faction failure unless an
  exact native incident or mission proves otherwise.

## Token-saving rule

Do not reread the architecture or status documents once recorded here. Read a
target file only when the task will change it or the recorded state is
contradicted by current evidence.
