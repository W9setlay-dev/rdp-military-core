# Build and validation

## Release crash investigation (2026-12-12)

Baseline: release branch `9c80e1c`. The installed Lab archive differs from
that source: it still includes the removed `FieldStationSmoke` fixture and
MCP-named Minecraft calls. December 12 failures include `getMinecraft`,
`gameDir`, `Items.ARROW`, `BlockPos.ORIGIN`, and Vec3d coordinate access.

Changes restore the guided projectile renderer, replace reflective coordinate
guessing with normal remappable field access, and add `verifyReleaseJar` to
fullPack `check` and as a `reobfJar` finalizer. The check reads class-file
member references against ForgeGradle's MCP-to-SRG mapping, including lambda
references, and rejects the removed smoke fixture. It does not prove full
runtime compatibility or validate arbitrary reflective member names.

- **PASS:** Java 8 / Gradle 4.10.3 fullPack `test build`; 283 tests, zero
  failures/errors, one optional active-site snapshot test skipped. API inputs
  use the configured RDP Core development JAR, McHeli development JAR, and
  `.gradle/war-release-acceptance/rdpcore-lab-mcp-test.jar` for tests.
- **PASS:** the bytecode gate accepts the candidate and rejects the installed
  Lab JAR, including its removed fixture and unmapped member references.
- **PASS:** an isolated loader executes the packaged coordinate helper against
  the local Forge 1.12.2-14.23.5.2864 SRG JAR and preserves distinct x/y/z values.
- **PASS:** read-only parsing of all 71 active Lab event definitions with the
  current source; the earlier `searchCenter` failure is not reproduced.
- **FAIL (active configuration):** the Lab site loader rejects `basemilitar`
  with stock 1 and maximum launches 2. A staged copy reduces maximum launches
  to 1 and parses all 15 site rows successfully. Live configuration is untouched.

All 53 reports from December 11-12 were classified: 36 HBM particle-dispatch
null failures, nine Military Core linkage/coordinate failures, one Military
Core event-catalog failure, one HBM radiation-generator buffer decode failure,
two inventory slot-update failures, two missing `World$2` class failures,
one Recurrent Complex placement heap exhaustion, and one WarTech model-warmup
system-resource failure. These other failures are not established as fixed.

Evidence: `.gradle/crash-investigation-verified-build.log`,
`.gradle/crash-investigation-installed-rejected.log`, and
`.gradle/crash-investigation-catalog.log`. The candidate and corrected site
configuration are staged under `.gradle/crash-fix-candidate/`.
No live JAR/configuration/save was changed. Exact Cleanroom client startup,
renderer behavior, world load/save/restart, and deployment remain **NOT RUN**.

## Territory claim rework

- **PASS (source tests):** Gradle 4.10.3 `test` passed all 149 tests across 41
  suites with zero failures, errors, or skips. The run used JDK 17.0.20 with
  `java.lang` and `java.util` module opens for the legacy Gradle wrapper, Forge
  14.23.5.2847, and the local RDP Core, CustomNPCs, Better Questing, Techguns,
  McHeliCE, GameStages, WarTech, and HBM API JARs.
- Regression coverage includes unrestricted/unmanned versus staffed tile
  access policy, extraction permission and low-standing rules, persisted and
  cooldown-deduplicated extraction incidents, complete capture-footprint
  claims, idempotent reconciliation of an objective-chunk-only legacy record,
  and conservative handling of conflicting owners.
- **PASS (Lab installation):** The reobfuscated candidate was installed at
  `D:\ElyPrismLauncher\instances\RDP-V3-Lab\minecraft\mods\rdp-military-core-1.0.0.jar`.
  Installed SHA-256:
  `B725ED4ED235F17657B01E1E35B34071B5CA57BD2B88F3AA54699213D9A4CAEF`.
  The prior installed JAR is backed up at
  `D:\Forge Modding\RDP-V3\backups\RDP-V3-Lab-military-claim-install-20261120-103215\rdp-military-core-1.0.0.jar`
  with SHA-256
  `38AF2209E059D828D6172F47A89782B02892D86004BEAE1F3989B79E436BE718`.
- **NOT RUN (runtime):** Minecraft was not launched and no world was loaded
  or modified. Forge event delivery and actual in-game mining, tile access,
  explosions, and faction escalation remain to be verified in a disposable
  test world.

## Techguns native structure ownership

- **PASS (configuration):** The v2 loader test validates five factions and
  nine enabled Techguns structure bindings. The active Lab `factions.json`,
  `facilities.json`, and `structures.json` are valid JSON and contain the same
  faction/facility records and ownership mappings as the bundled defaults.
  The pre-existing disabled HBM example remains unchanged in the Lab config.
- **PASS (tests/package):** `gradlew.bat test reobfJar --no-daemon
  --max-workers=1 -Dorg.gradle.jvmargs=-Xmx768m` passed all 142 tests across
  40 suites (zero failures, errors, or skips) and produced the reobfuscated
  candidate. Build used Gradle 4.10.3, Forge 14.23.5.2847, JDK 17.0.20 with
  Java module opens for Gradle 4, the matching RDP Core development API, and
  the Lab's Techguns 2.2.0.1, McHeliCE 1.5.1, GameStages 2.0.123, WarTech
  2.0.0, HBM CE 2.6.1.0, CustomNPCs 4.431, and Better Questing 4.3.2 APIs.
- **PASS (static target evidence):** `javap` against the installed Techguns
  2.2.0.1 JAR confirms the redirected `WorldgenStructure.setBlocks` and
  `MilitaryCamp.setBlocks` descriptors and the public camp footprint fields.
  The candidate contains both mixins, their placement-event helper, bundled
  mappings, and the `MixinConfigs` manifest entry.
- **PASS (archive inventory):** Every entry in the installed MCore JAR is
  present in the candidate; all 20 campaign class paths are retained. The
  candidate adds 15 class entries. This inventory check does not prove
  behavioral equivalence.
- **NOT RUN (runtime):** No Minecraft world was loaded or modified. The
  candidate targets Forge 14.23.5.2847, while the profile reports Forge
  14.23.5.2864 / Cleanroom 0.6.12-alpha / Java 25.0.5. The candidate was not
  copied into the live `mods` folder.
- Candidate JAR: 703,241 bytes,
  SHA-256 `0B98C5D794E974285187312AC35A8EF0F4EFD18BD04A77D74DB1C9CAFB6240D0`.
  Installed JAR remains 667,904 bytes,
  SHA-256 `732C24556E8CC3F7B102BF46CECF5E00A09312FE89FFAFA4FF30DBCC62DB56FA`.

## Current crash investigation (2026-11-11)

- **Confirmed failure:** `crash-2026-11-11_10.17.59-server.txt` reports
  `IllegalStateException: Escalation event handler is already started` from
  `EscalationEventHandler.start`, called by `FactionCore.serverStarting`.
- **Confirmed artifact drift:** the installed
  `rdp-military-core-1.0.0.jar` is 285,671 bytes, SHA-256
  `24A9E4E5B3C33417EF7052BA395D86C1402809CC15AE0677EB78452BF88FCC04`.
  Bytecode inspection shows it constructs the escalation handler in
  `preInitialize` and calls `start` in `serverStarting`. The checked-out source
  instead starts the handler in `preInitialize` and only registers a command
  in `serverStarting`. The local pre-existing build artifact is also stale
  (181,873 bytes, SHA-256
  `B197FDA9AB7097C626713EE08DD04BF1577CD740CE294FF41925BBCDD8040BCC`).
- **Earlier feature-drift finding (superseded at archive-entry level):** the
  old local candidate omitted campaign entries. The current source candidate
  contains every installed archive entry, including the 20 campaign class
  paths; bytecode behavior parity still requires staged runtime validation.
- **Root-cause boundary:** the failing handler is being started while it
  already owns subscriptions. The report proves the duplicate-start condition,
  but does not identify why the old deployed lifecycle invokes `start` again.
  The source fix makes repeated starts on the same event bus harmless and
  rejects switching a still-active handler to another bus.
- **Not yet verified:** the current source candidate has not been staged on
  the current pack runtime. The available build used JDK 17.0.20 with Gradle
  compatibility flags; the pack runtime reports Java 25.0.5. See
  [RELEASE_WORKFLOW.md](RELEASE_WORKFLOW.md).
- **PASS (source tests/package):** Java 8u512 / Gradle 4.10.3 / Forge
  14.23.5.2847 with the current profile's Techguns 2.2.0.1, McHeliCE 1.5.1,
  GameStages 2.0.123, WarTech Reforged 2.0.0, and HBM CE 2.6.1.0 API JARs.
  The focused `EscalationEventHandlerTest` passed; `test build` passed all 58
  tests across 23 suites with zero failures, errors, or skips. The built
  JAR is 181,918 bytes, SHA-256
  `0B7314BCA9EF962EF008F216B6AB27C7894AF84F7AF80FDBF963361504FA03C1`.
- **NOT RUN (runtime):** Candidate has not yet been staged and launched on
  Forge 14.23.5.2864 / Cleanroom 0.6.12-alpha / Java 25.0.5. A prior test
  attempt using the system Java 25.0.4 failed before compilation with Gradle
  4.10.3's `Unable to get mutable Windows environment variable map`; the
  Java 8 build path was used for the passing result above. The live profile is
  now running, so no candidate runtime launch or live replacement was attempted.
- **Deployment gate:** do not deploy until the candidate passes staged launch
  and disposable-world load/save/stop checks on the target pack runtime.

Use Java 8 and the included Gradle 4.10.3 wrapper. The project pins Forge
14.23.5.2847, MCP `stable_39`, and MixinBooter 11.18. Techguns, McHeliCE,
GameStages, WarTech, and HBM are compile-time API inputs supplied from the
local pack; they are not redistributed.

The verified development target is Forge 14.23.5.2847. The current profile
metadata selects Forge 14.23.5.2859, but the November 1, 2026 runtime reported Forge
14.23.5.2864, Cleanroom 0.6.12-alpha, and Java 25.0.5. It loads mods and
reaches a world, then crashes in TickDynamic. The profile's configured Java
path specifies Temurin 8.0.492. Forge 14.23.5.2864 still cannot be built with
ForgeGradle 2.3 because its expected `userdev` artifact is unavailable and the
published `userdev3` payload has a different layout.

## Historical verification (2026-11-01)

- **PASS (tests):** Temurin OpenJDK 8.0.502 / Gradle 4.10.3,
  `gradlew.bat test --no-daemon --max-workers=1
  -Dorg.gradle.jvmargs=-Xmx768m`, with Forge 14.23.5.2847 and local Techguns
  2.2.0.1, McHeliCE 1.5.1, GameStages 2.0.123, WarTech Reforged 2.0.0
  optimized, and HBM CE 2.6.1.0 API JARs. Build succeeded; XML reports show
  56 tests across 23 suites, with zero failures, errors, or skips.
- **PASS (package/build):** `gradlew.bat build` with the same environment and
  dependency properties completed `reobfJar`, `sourceJar`, and `build`.
  The resulting 181,873-byte
  `build\\libs\\rdp-military-core-1.0.0.jar` contains `FactionCore`,
  `FactionCommand`, `CoreGuidedProjectile`, `MixinAttackHelicopter`, and
  `mixins.rdp.militarycore.json`. The manifest contains
  `MixinConfigs: mixins.rdp.militarycore.json`; it does not use the removed
  `FMLCorePlugin` loader manifest.
- **PASS (mod loading/mixins only):** The November 1 profile launch loaded RDP
  Military Core and the CleanMix audit records all seven of its configured
  mixins applied to their targets. This verifies config discovery and
  transformation application, not behavior.
- **BLOCKED (clean gameplay smoke test; November 1 evidence):** That session's crash is
  `NullPointerException` in TickDynamic's `EntityIteratorTimed.hasNext` while
  ticking world entities. No MCore exception appears in that crash stack.
  The profile currently has an older 180,058-byte MCore JAR (dated Oct 25);
  the 181,873-byte development build was not installed into the profile.
- **OTHER MODPACK FAILURES (outside this project):** RDP Core repeatedly logs
  `UnsupportedOperationException` from `AbstractList.add` in
  `RDPSimulationEngine.runSimulationForWorld` across seven dimensions; a
  CubicChunks/JEID save path exhausts the 4 GB heap; and a separate RTG/Biomes
  O' Plenty report fails climate lookup. These require their owning sources
  and isolated-world tests; no live profile or world was modified.
- **BLOCKED (exact runtime match):** Profile metadata selects Forge
  14.23.5.2859, but the November 1 log reports 14.23.5.2864; instance config points
  to Temurin Java 8 while the crash report reports Azul Java 25.0.5. The
  14.23.5.2864 ForgeGradle build remains blocked at `extractUserdev`.

Earlier slice-by-slice compatibility results below are historical records of
their respective source states. The latest test/build above supersedes their
test totals and package assertions.

## Slice 5 verification

- **PASS (focused tests):** Java 8 / Gradle 4.10.3, Forge 14.23.5.2847 compatibility override, and the local MixinBooter 11.18, Techguns 2.2.0.1, and McHeliCE 1.5.1 API JARs. `JsonEventSchedulerTest` and `TargetSelectorTest` both pass, covering default-definition loading, retained network topology, unknown-key and duplicate-ID rejection, and all six target modes.
- **PASS (full clean test/build):** `clean test build` completed using JDK 8, Gradle 4.10.3, Forge 14.23.5.2847 as a compatibility override, and the local MixinBooter 11.18, Techguns 2.2.0.1, and McHeliCE 1.5.1 API JARs. All 27 tests passed with zero failures or errors. `reobfJar` and `build` completed. JAR inspection confirmed the scheduler, target selector, both McHeli mixins, and all three bundled event JSON defaults are packaged.
- **NOT RUN:** In-game scheduler/event spawn smoke test. Build-time API inspection and unit tests do not demonstrate live entity spawn behavior, WarTech visual behavior, HBM missile behavior, or Forge chunk-ticket lifecycle in a running modpack.

## Slice 6 verification

- `FactionNetworkRegistryTest` exercises NBT round-trip of faction/network identity, entity UUID membership, roles and undirected edges, lookup by member UUID, and rejection of duplicate entity membership.
- **PASS (full clean test/build):** After Slice 6 integration, the Java 8 / Gradle 4.10.3 compatibility build completed with Forge 14.23.5.2847 and the local MixinBooter 11.18, Techguns 2.2.0.1, and McHeliCE 1.5.1 API JARs. All 29 tests passed; `reobfJar` and `build` succeeded, and the packaged JAR contains the graph registry/model classes and bundled event JSON files.
- The graph is persisted and queryable independently of entity loading. No runtime test asserts native WarTech networking; the installed API inspection did not identify a link mutation method.

## Slice 7 verification

- `VehicleAccessPolicyTest` covers allied/self access, the required stage gate, neutral/hostile denial, and unassigned players. `TamperDetonationEventTest` covers stable block identity and configured radius/damage bounds.
- **PASS (full clean test/build):** With JDK 8, Gradle 4.10.3, the Forge 14.23.5.2847 compatibility override, and local MixinBooter 11.18, Techguns 2.2.0.1, McHeliCE 1.5.1, and GameStages 2.0.123 JARs, `clean test build` passed all 32 tests with zero failures or errors. `reobfJar` and `build` succeeded; the JAR contains both handlers and the typed tamper event.
- **NOT RUN:** In-game interaction smoke test. Verify claimed-block denial; McHeli aircraft, seat, and hitbox targets resolve to the claimed aircraft; Techguns `AttackHelicopter` gating; unclaimed control cases; event cancellation; damage range/radius; 100-tick cooldown; and that authorized players with `vehicle_access` still reach native MCHeli seat checks.
- A successful compile/test build demonstrates API compatibility only; it does not verify live Forge event ordering, damage behavior, or GameStages synchronization.

## Slice 8 verification

- `EscalationTrackerPersistenceTest` covers operation phase/escalation, reputation, asset-operation counts, tamper incidents, dimension-scoped contacts, unlocked GameStages keys, and unsupported schema rejection across an NBT round-trip.
- `EscalationEventHandlerTest` covers typed event dispatch, duplicate/stale phase suppression, the explicit faction-scoped phase grant side effect, metric updates, and subscription cleanup.
- The production stage-grant adapter checks the server side, is idempotent, and verifies GameStages accepted each stage. Forge's cancellable `GameStageEvent.Add` can intentionally veto grants.
- **PASS (full clean test/build):** JDK 8 / Gradle 4.10.3 with the Forge 14.23.5.2847 compatibility override and local MixinBooter 11.18, Techguns 2.2.0.1, McHeliCE 1.5.1, and GameStages 2.0.123 JARs. With one worker and a bounded 768 MiB Gradle JVM, `clean test build` passed all 35 tests with zero failures or errors; `reobfJar` and `build` succeeded. The output JAR contains the escalation tracker, event handler, GameStages adapter, and reputation event.
- Runtime login/reconnect and stage-unlock smoke tests are not represented by unit tests and require a live modpack launch.

## Slice 9 verification

- `FactionReconReportTest` covers typed report NBT, immutable report collections, backward-compatible capability loading, and monotonic per-faction delivery cursors.
- `FactionReconSavedDataTest` covers faction-scoped persistence/order, three-in-game-day expiry, the 50-report faction cap, and the five-report login batch bound. `FactionReconEventHandlerTest` covers typed event-to-faction persistence and repeated-start idempotency without duplicate report delivery.
- **PASS (compatibility-only; JDK 8, Forge 14.23.5.2847):** `clean test build` completed with local MixinBooter 11.18, Techguns 2.2.0.1, McHeliCE 1.5.1, GameStages 2.0.123, WarTech Reforged 2.0.0 optimized, and HBM CE 2.6.1.0 API JARs. All 45 JUnit tests passed (20 suites, zero failures/errors); `compileJava`, `compileTestJava`, `reobfJar`, and `build` succeeded. The packaged JAR contains the typed report event, saved-data store, faction handler, and both custom-UAV mixins.
- **NOT RUN:** In-game mission completion, report login delivery, capability synchronization, HBM interface/designator gating, and restart persistence smoke tests. Runtime validation must verify that `EntityCustomUav`'s configure and finish hooks apply in the installed MixinBooter/WarTech runtime.
- **KNOWN LIMITATION:** The scheduler's `WARTECH_UAV` path remains the legacy MQ-9, not `EntityCustomUav`; scheduled MQ-9 events do not emit these recon reports. Forge 14.23.5.2864 remains unavailable as a ForgeGradle 2.3 build target. The November 1 runtime did load the pack, but its version mismatch and TickDynamic crash prevented clean behavioral validation.

## Guided projectile verification

- `ProjectileGuidancePolicyTest` covers server-only launch gating, same-world/alive/hostile/non-player/range validation, bounded-speed steering, zero-displacement handling, and impact revalidation for the expected target.
- `CoreGuidedProjectileNbtTest` covers complete owner/target UUID serialization and rejection of incomplete UUID data. Constructor review confirms position is set at the helicopter midpoint before initial motion is calculated.
- **PASS (guided projectile compatibility clean test/build; historical):** The earlier OpenJDK 8.0.502 / Gradle 4.10.3 run used Forge 14.23.5.2847 and reported 51 tests across 22 suites. The latest compatibility clean build at the top of this document supersedes that count and package result.
- **BLOCKED (runtime validation):** Profile metadata selects Forge 14.23.5.2859, while the November 1 runtime reported 14.23.5.2864 and loaded into a world before the TickDynamic crash. The 14.23.5.2847 development build is not exact-runtime validation, and the 2864 ForgeGradle build remains unavailable because the expected `userdev` artifact is unpublished.
- **NOT RUN:** In-game launch, Mixin task replacement, sound, renderer visibility, client tracking, server-side damage, hostility-change cancellation, and restart persistence.

## Slice 10 faction command verification

- `FactionCommandTextTest` verifies separation of personal/faction reputation, current-dimension claim display, GameStages/faction unlock output, unassigned-player output, and configured/scheduled/active event summaries.
- `ClaimRegistryPersistenceTest` additionally verifies faction-specific claim counts are filtered by dimension.
- **PASS (Slice 10 compatibility clean test/build; historical):** The prior 54-test compatibility build used Forge 14.23.5.2847. Its package result is superseded by the latest verification at the top of this document, which inspected the current `MixinConfigs` manifest attribute.
- **NOT RUN:** In-game command execution, permission visibility, tab completion, live player/GameStages state, and tamper action-bar feedback require a clean modpack smoke test. The November 1 runtime crashed in TickDynamic before those checks; all seven configured MCore mixins were observed applying. No anomaly-specific interaction API exists in the codebase, so it is intentionally not covered.

## Focused coverage

- `ClaimRegistryPersistenceTest`: NBT round-trip for block and entity claims, including identical coordinates/UUIDs in distinct dimensions and unsupported schema rejection.
- `FactionDataPersistenceTest`: player faction/reputation serialization and unassigned defaults.
- `FactionRelationMatrixTest`: self-alliance, default neutrality, symmetric hostility, relation changes, and self-hostility rejection.
- `FactionEventBusTest`: typed event dispatch and subscription cleanup.
- `JsonEventSchedulerTest`: duration-event faction/world caps and one-shot exclusion, in addition to schema/default loading.
- `AIAirToAirAttackTest`: player/dead/low-altitude/out-of-range exclusion and the inclusive 192-block upper bound.
- `TechgunsCountermeasureProjectileTest`: rejects remote worlds and non-server-world spawn contexts.
- `CountermeasureThreatPolicyTest`: verifies only living same-world missiles targeting the aircraft and within the configured distance are accepted.
- `TechgunsTargetingPolicyTest`: verifies hostile-only targeting and finite in-cone guidance angles.
- `TechgunsDecoyPolicyTest`: preserves native McHeli aircraft decoys and additionally accepts Techguns helicopters.

## Slice 1 runtime scenario

**Not run.** A feature smoke test needs a disposable profile using the newly built JAR. The current profile's older JAR has a live audit showing mixin application, but the compile/test build and audit do not verify AI scheduling. The intended scenario is to spawn two owned non-player living entities above Y=80 (one hostile, one allied), plus a player; verify the helicopter selects only the nearest hostile, the core projectile replaces (rather than duplicates) the native volley, and target ownership changes invalidate the target within the documented recheck interval.

## Slice 2 runtime scenario

**Not run.** The intended test is to invoke the spawner from a live server-side Techguns `AttackHelicopter`, confirm the registered McHeliCE flare is tracked to the client with the helicopter owner UUID, follows the supplied launch vector under server-side motion, emits its native client effect, and expires at its configured fuse. Confirm client-side invocation is rejected and no Techguns projectile is spawned from another entity type.

## Slice 4 runtime scenario

**Not run.** Verify that a server-owned Techguns helicopter releases at most one flare when a live McHeliCE air-to-air missile targets it within 64 blocks, observes the 100-tick cooldown, ignores missiles targeting other entities or in another world, and never releases on the client.

## Slices 3-4 MCHeli runtime scenario

**Not run.** Spawn a faction-owned MCHeli aircraft with a native AA weapon and a faction-hostile Techguns AttackHelicopter within its native lock parameters. Confirm the MCHeli missile can acquire the Techguns helicopter only on the server, honors the original lock angle/airborne limits, and follows its native guidance. With McHeli's flare seeker disruption option enabled, confirm the Techguns helicopter's auto-release is recognized by the missile's native decoy selection; with the option disabled, confirm decoy behavior remains disabled.

## Runtime status

An in-game feature smoke test requires launching a disposable profile with the built mod installed. The November 1 profile session loaded an older JAR and crashed in TickDynamic before the feature scenarios could be exercised. The November 11 MCore crash and artifact mismatch are recorded above. Report runtime results separately from compilation and unit tests.

## Reconciliation gate evidence (2026-11-01)

The latest Java 8 / Gradle 4.10.3 verification passed 23 suites and 56 tests,
with zero failures, errors, or skips. Its 181,873-byte
`build\libs\rdp-military-core-1.0.0.jar` contains the faction commands, guided
projectile, helicopter mixin, recon saved data, and mixin configuration. The
manifest contains `MixinConfigs: mixins.rdp.militarycore.json`. The build used
Forge 14.23.5.2847, not the profile metadata's 2859 or the observed 2864
runtime.

| Gate | Result | Evidence / limitation |
| --- | --- | --- |
| 0.2 — Exact runtime | **BLOCKED (version mismatch)** | `mmc-pack.json` selects Forge 14.23.5.2859, but the latest log reports Forge 14.23.5.2864 / Cleanroom 0.6.12-alpha and the crash report identifies Azul Java 25.0.5 despite the configured Temurin Java 8 path. Forge 14.23.5.2864 cannot be built with this ForgeGradle 2.3 setup because the expected `userdev` artifact is unavailable. |
| 0.3 — Mixin application | **PASS (application only)** | MixinBooter 11.18 is installed. The built JAR manifest contains `MixinConfigs: mixins.rdp.militarycore.json`; the current CleanMix audit records all seven configured RDP Military Core mixins applied. Runtime behavior remains unverified. |
| 0.4 — Helicopter behavior | **BLOCKED** | Source inspection confirms the mixin removes the exact Techguns `AttackHelicopter$AIHelicopterAttack` task and nearest-player target task, then adds the core air-to-air and countermeasure tasks. Vanilla flight/look tasks are not removed. Runtime flight, cadence, animation, and attack behavior are unobserved. |
| 0.5 — WarTech binary compatibility | **BLOCKED** | Installed WarTech metadata names HBM CE 2.6.1.0, which matches the installed HBM JAR. API inspection and compilation are not a live entity-spawn test; no `AbstractMethodError`/compatibility conclusion can be established. |
| 0.6 — Smoke test | **BLOCKED (November 1 evidence)** | The older MCore JAR loaded, but that server session crashed in TickDynamic while ticking entities. The newly built JAR was not installed. November 11 crash/artifact findings and current deployment blocker are recorded at the top of this document. Commands, live saved-data persistence, and restart behavior were not smoke-tested. |
| 0.7 — Commit state | **BLOCKED by explicit user decision** | The user directed that current recon, projectile, Slice 10, and related workspace changes remain uncommitted. No files were staged or committed. |

See `RECONCILIATION.md` for the complete plan-to-implementation comparison and
scope decisions. Runtime gates remain open; compatibility tests and JAR
inspection do not substitute for them.

## November 1 log failure triage (historical)

The November 1, 2026 profile session loaded 272 mods (271 active), entered a
world using the RTG world type, and then crashed during entity ticking. The
crash report's stack identifies `TickDynamic`'s `EntityIteratorTimed.hasNext`
and `ListManagerEntities.size`; this is the direct cause of that session's crash.
The report does not implicate RDP Military Core.

Separate failures in the same profile belong to other mods/projects:

- RDP Core logs `UnsupportedOperationException` from `AbstractList.add` in
  `RDPSimulationEngine.runSimulationForWorld` across seven dimensions.
- CubicChunks save-time cube serialization fails with heap exhaustion in the
  JEID-patched block-state NBT path (4 GB configured heap).
- A separate RTG/Biomes O' Plenty world-generation crash reports a climate
  lookup/index error.
- Older reports include a Celeritas/RDP Cubic Compat missing-class failure
  and invalid directional metadata from SCP blocks.

The current log also contains absent optional-module warnings, a malformed
NuclearCraft Additions `mcmod.info`, numerous missing item models, and missing
sound resources. These are recorded as pack content/compatibility defects,
not MCore source failures. Do not copy the development JAR into the live
profile or edit saves/configuration as part of this source-only validation.
