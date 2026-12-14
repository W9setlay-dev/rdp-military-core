# Tor, Pantsir and Patriot air defence continuation

2026-12-10. Scope: finish the legacy native air defence integration in the
user-selected `RDP-Military-Core-Release` checkout on `codex/rdp-military-core-release`.
The pre-existing dirty source, fixtures, configuration and documentation are preserved.
No live instance promotion is authorized by this task.

Native provider: WarTech dev148 SHA-256
`72F2B2E7E9694D70B70EB663F600F56A8166429C11E936596F80626B00CF963E`.
Initial source site configuration SHA-256
`3C3B75D04FFC36B43D30B2641FCE57C9B207D8BE81B8FD4CE318615A20AD4C8C`.
At intake the only Java process was a Gradle daemon; no Minecraft process ran.

Route: extend the existing provider and site authority with a pinned legacy
ground-vehicle mixin. Keep native selection, deployment animation, tier,
fire control, power, ammunition and reservations. Tor has eight native launch
slots; Pantsir has twelve, plus a separate native gun route. Patriot uses
`TileEntityWarTechMachine.engageTarget`, already intercepted by the block mixin.
Bytecode receipts are under the ignored `.gradle/layered-air-defense` directory.

Initial focused full-pack `RcSiteConfigTest` plus `reobfJar`: PASS (Java 8,
Gradle exit 0). Further native and regression validation is in progress.

2026-12-13 native API evidence: installed HBM CE `BlockDummyable.onBlockPlacedBy`
returns without placement for non-player placers. `LaunchPad` controllers require
direction ordinal + 10 metadata and its public `fillSpace(World,int,int,int,
ForgeDirection,int)` constructs the footprint around the offset controller.
The disposable fixture now uses that provider method. Bytecode inspection is
under `D:/Forge Modding/RDP-native-api-evidence/`; native acceptance remains open.
Installed McHeli weapon data exposes lower-case `antiFlareCount`; automatic
flare handling is bounded and triggered by a real guided missile launch.

## Faction warfare continuation - 2026-12-13

Verified the installed Lost Cities Reanimated JAR SHA-256
12BE287E6358D6C58E4BCDD0BA2998B861501BEB71D817B23C95E1AC5BB9BBB9.
`LostCityChunkGenerator.planning().highways` is an IntercityHighwayPlanner;
`getHighwayInfo(int,int)` returns xLevel/zLevel metadata. getRealHeight(level)
is the profile GROUNDLEVEL plus level*6. Metadata is not proof of a physical
road: the adapter requires loaded chunks and checks deck/headroom, while native
vehicle movement checks actual swept collision, support and claim ownership.
Different levels at a crossing do not establish a navigable junction.

The installed McHeli 542EA20D11639FD05FDDA23DB260E97E71910F0C2936DCCD060C8FD9DD1D58AC
archive passed native CAP and CAS disposable initial/cold-reopen assertions.
The finite Wingman marker gate is separate from the FPV archive gate. Native
Wingman tryFire uses infinite ammunition unless guarded. CAS AT guidance now
clears native lock in finally after use. Native AcWeaponsAmmo persists finite
remaining ammunition across cold reopen.

A real MapStorage decode failure was verified to leave a cached instance. Saved
warfare owners now reject writes to an instance that never decoded successfully.
A personnel release bug removed a UUID prefix instead of OperationMost/Least;
both halves are now cleared, and released version-one records normalize on load.
Provider SHA-256 checks cache bounded hashes by file identity/size/timestamps,
rechecking attributes after hashing. Same-size changed-file invalidation is tested.

CustomNPC crew native acceptance: CB49FC040985D053A052B8790D0359462BF451B815DE271AE2CF65D3C9942231
passed native CAS and cold reopen with the same NPC, seat, finite ammunition and
career. Fixture flag spawn-npcs=false had caused vanilla WorldServer to call
setDead on INpc. Verified mapped WorldServer.updateEntityWithOptionalForce
bytecode checks canSpawnNPCs; no production death suppression was added.
Lost Cities native generateHighwayPart starts at BuildingInfo.groundLevel+level*6;
installed highway open/bridge/tunnel and bi-axis template centers put floor at
slice zero. Feet therefore use +1, with actual block checks. No upward deck search.
Native WarTech planning APIs were inspected; their scope/role authority remains
required. PlanningCommand and MCH_WarTechWeaponRelease are not public constructors/
release APIs, respectively; avoid reflective bypass of their native admission.

## 2026-12-14 — Underground Interception Drill

Checkpointed prior faction-war work as fef6dd1. Added mapped physical, redstone-
powered faction seismic sensors, finite drill/charge allocations and inventory-
backed restocking, loaded-only excavation/movement evidence, site/player IFF,
shared admission and a core drill entity with a persisted fuse. HBM CE 2.6.1.0
BlockChargeMiner.explode(World,BlockPos,Entity) uses ExplosionNT(4), NOHURT and
ALLDROP and skips the ordinary Forge detonation event; the pinned, UID-scoped
ExplosionNT block-phase hook filters protected cells before native destruction.
Hostile UID damage is separately attributed. Unrelated HBM explosions retain
their native behavior. UID recipes/models, operator commands and a dedicated
initial/cold-reopen fixture are included.

PASS: 383 tests, zero failures/errors/skips with the corrected configuration
candidate, release bytecode verification and the reduced-server UID pair.
See docs/UNDERGROUND_INTERCEPTION_DRILL.md for hashes, evidence and NOT_RUN
client/full-pack/water/movement/provider-failure boundaries. Lab remains untouched.
