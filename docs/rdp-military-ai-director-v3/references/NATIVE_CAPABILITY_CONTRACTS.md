# Native capability contracts and version policy

## Public research vs exact instance truth
Public project pages viewed November 14, 2026 advertise Minecraft 1.12.2 forks of Techguns CE, McHeliCE, WarTech Reforged, HBM NTM CE and CustomNPCs 1.12.2 Unofficial. This is *not* evidence of the files installed in the user's Prism instance. Never infer that the latest page's feature is callable from the active JAR; separate `releaseLead` from `exactInstanceProof`.

## Generic `NativeAdapterReceipt`
```
{
  capabilityId, ownerModId, jarSha256, providerClass, methodDescriptor,
  testedOnServer:bool, methodBehaviorEvidence, requestUuid, operationUuid,
  worldDimension, nativeEntityUuid?, accepted:bool, status, reason,
  observedTick, configRevision
}
```
Records are immutable event observations. Validate the hash and configuration revision on replay. Do not retry side-effecting requests without reconciliation.

## Capability gates
- `TECHGUNS_NATIVE_ENTITY`: real stable entity plus join/death/target-hook compatibility and server registry proof. No class-wide faction registration.
- `CUSTOMNPCS_NATIVE_ROLE`: server identity, verified role/dialogue dispatch and script side awareness; no client-owned permission decisions.
- `WARTECH_NATIVE_SCENARIO`: native asset/event creation, callbacks and cleanup verified by exact JAR. If only a spawn method exists, do not label native task control verified.
- `MCHELI_NATIVE_VEHICLE`: verifiable vehicle entity, seat/mount/ownership and native state.
- `MCHELI_NATIVE_BOT_TASK`: independently verified control source (McHeliCE itself, WingMan, or user UAV addon); must show movement/task acknowledgement and completion in world. A vehicle record or spawn alone is insufficient.
- `HBM_NATIVE_TILE_ACCESS`: actual server-side mutation interception of native machine, not client GUI appearance.
- `REWRITER_POST_COMMIT_PLACEMENT`: receipt producer present in deployed Rewriter JAR and post-commit replay tested.
- `RDP_CORE_ANOMALY_RECEIPT`: actual event signature matches deployed Core version.
- `SRP_NATIVE_INFECTION_OBSERVATION`: genuine infection/phase callback; fallback to general observed hazard only without native hook.

## Fail behavior
`ABSENT` -> disabled + operator diagnostic. `CLASS_PRESENT` -> not sufficient. `METHOD_PRESENT` -> not sufficient. `UNIT_TEST_PASS` -> `BUILT_ONLY`. `INTEGRATED_SERVER_OBSERVED` with negative control -> `VERIFIED`. Reproduce native event once, unload/restart, observe terminal receipt and correct cleanup. Do not ship unsupported mixin hooks as active defaults. Native source may be informative but runtime classes/descriptors and actual behavior decide.

## Vehicle and WarTech event boundaries
Military requests **high-level fictional game tasks**: arrival, patrol presence, ferry assistance, medical transport, site relief, scenario appearance, retirement. Native mod owns all physics and native action effects. No external weapon targeting, fire-control, ballistic, guidance or use instructions. Native game scenarios lacking an actual public lifecycle contract stay disabled; a world visual prop is not represented as a functioning actor.

## Performance obligations
Avoid permanent chunk tickets, unsafe asynchronous world reads/writes, client-authoritative task completions and global mob scans. Dedup all native materializations and stage migrations. Run unit + dedicated + integrated tests. Test when no companion AI mod is installed and when a conflicting mixin exists. Keep feature disabled if the installed pairing cannot be proven compatible.
