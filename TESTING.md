# Slice 0 validation

## Toolchain

Use Java 8 and the included Gradle 4.10.3 wrapper. The MixinBooter JAR is a compile-time API input and is intentionally not redistributed. The successful compatibility-only test command is:

```powershell
$env:JAVA_HOME = 'D:\Forge Modding\jdk-1.8.0'
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
.\gradlew.bat clean test build "-PforgeVersion=1.12.2-14.23.5.2847" "-PmixinbooterJar=D:\ElyPrismLauncher\instances\RDP - (Reality Distortion Phenomen-v1)\minecraft\mods\-mixinbooter-11.18.jar" "-PtechgunsJar=D:\ElyPrismLauncher\instances\RDP - (Reality Distortion Phenomen-v1)\minecraft\mods\techguns-2.2.0.1.jar" "-PmcheliJar=D:\ElyPrismLauncher\instances\RDP - (Reality Distortion Phenomen-v1)\minecraft\mods\mcheli-ce-1.5.1.jar" "-PgameStagesJar=D:\ElyPrismLauncher\instances\RDP - (Reality Distortion Phenomen-v1)\minecraft\mods\GameStages-1.12.2-2.0.123.jar"
```

The project's default target remains Forge 1.12.2-14.23.5.2864 with the selected MCP mappings. The project requires the locally installed Techguns, McHeliCE, and GameStages JARs as compile-time API inputs and declares all three mods as required runtime dependencies; no third-party JAR is bundled.

Forge Maven currently publishes Forge 14.23.5.2864 with a `userdev3` artifact, but not the `userdev` artifact ForgeGradle 2.3 requests; the default target therefore cannot complete ForgeGradle setup against that repository metadata. Re-labeling `userdev3` does not help because its patch payload layout differs from what ForgeGradle 2.3 expects. Do not silently downgrade the target. For a compatibility-only compile/test against an older Forge release that still publishes ForgeGradle 2.3's expected artifact, set `JAVA_HOME`/`PATH` to JDK 8 and override the version explicitly with `-PforgeVersion=1.12.2-14.23.5.2847`; this does not replace the required 2864 target or count as its validation.

## Results recorded during Slice 0 and Slice 1 implementation

- **PASS (Slice 0, compatibility-only):** `clean test build -PforgeVersion=1.12.2-14.23.5.2847 -PmixinbooterJar=<local MixinBooter JAR>` on JDK 8 / Gradle 4.10.3. All eight JUnit tests passed; `reobfJar` completed and produced `rdp-military-core-1.0.0.jar`.
- **PASS (Slice 1, compatibility-only; rerun after the target-refresh change):** With `JAVA_HOME=D:\Forge Modding\jdk-1.8.0` and its `bin` prepended to `PATH`, `.\gradlew.bat clean test build "-PforgeVersion=1.12.2-14.23.5.2847" "-PmixinbooterJar=<local MixinBooter 11.18 JAR>" "-PtechgunsJar=<local Techguns 2.2.0.1 JAR>" --no-daemon --max-workers=1` completed successfully using Gradle 4.10.3. All 11 JUnit tests passed (3 air-to-air, 2 claim persistence, 3 faction relation, 1 event bus, 2 player capability; no failures/errors). `reobfJar` produced `build\libs\rdp-military-core-1.0.0.jar`; inspection confirmed the helicopter AI, mixin, and mixin configuration are packaged, and the manifest declares `FMLCorePlugin: com.rdp.militarycore.mixin.RdpMilitaryCoreMixinLoader` and `FMLCorePluginContainsFMLMod: true`.
- **PASS (Slice 2, compatibility-only):** With JDK 8 and local MixinBooter 11.18, Techguns 2.2.0.1, and McHeliCE 1.5.1 JAR inputs, `clean test build -PforgeVersion=1.12.2-14.23.5.2847` completed using Gradle 4.10.3. All 12 tests passed with no failures/errors, including the server-world spawn policy test. The compile confirmed the exact McHeliCE flare and Techguns helicopter signatures; the reobfuscated 1.0.0 JAR was produced.
- **PASS (Slices 2-4, compatibility-only):** With JDK 8, Gradle 4.10.3, Forge 14.23.5.2847, MixinBooter 11.18, Techguns 2.2.0.1, and McHeliCE 1.5.1 local JAR inputs, `clean test build` completed successfully. All 18 tests passed with zero failures, errors, or skips. `compileJava`, `compileTestJava`, `reobfJar`, and `build` succeeded. The packaged mod JAR contains `MixinMCHAirTargeting`, `MixinMCHAAMissileDecoys`, the existing Techguns mixin, and `mixins.rdp.militarycore.json`; no McHeliCE classes were bundled.
- **BLOCKED (required target):** Forge 14.23.5.2864 cannot be set up by ForgeGradle 2.3 because the requested Maven userdev artifact is unpublished and the available `userdev3` package has an incompatible patch layout.
- **NOT RUN:** In-game launch/smoke test. No packaged ForgeGradle build for the exact local 2864 modpack was obtainable.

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

## Focused coverage

- `ClaimRegistryPersistenceTest`: NBT round-trip for block and entity claims, including identical coordinates/UUIDs in distinct dimensions and unsupported schema rejection.
- `FactionDataPersistenceTest`: player faction/reputation serialization and unassigned defaults.
- `FactionRelationMatrixTest`: self-alliance, default neutrality, symmetric hostility, relation changes, and self-hostility rejection.
- `FactionEventBusTest`: typed event dispatch and subscription cleanup.
- `AIAirToAirAttackTest`: player/dead/low-altitude/out-of-range exclusion and the inclusive 192-block upper bound.
- `TechgunsCountermeasureProjectileTest`: rejects remote worlds and non-server-world spawn contexts.
- `CountermeasureThreatPolicyTest`: verifies only living same-world missiles targeting the aircraft and within the configured distance are accepted.
- `TechgunsTargetingPolicyTest`: verifies hostile-only targeting and finite in-cone guidance angles.
- `TechgunsDecoyPolicyTest`: preserves native McHeli aircraft decoys and additionally accepts Techguns helicopters.

## Slice 1 runtime scenario

**Not run.** Runtime validation needs a game launch with the built JAR copied into the target modpack. The compile/test build verifies mapped API signatures but not live Mixin application or AI scheduling. The intended scenario is to spawn two owned non-player living entities above Y=80 (one hostile, one allied), plus a player; verify the helicopter selects only the nearest hostile, its native Techguns volley fires, and target ownership changes invalidate the target within the documented recheck interval.

## Slice 2 runtime scenario

**Not run.** The intended test is to invoke the spawner from a live server-side Techguns `AttackHelicopter`, confirm the registered McHeliCE flare is tracked to the client with the helicopter owner UUID, follows the supplied launch vector under server-side motion, emits its native client effect, and expires at its configured fuse. Confirm client-side invocation is rejected and no Techguns projectile is spawned from another entity type.

## Slice 4 runtime scenario

**Not run.** Verify that a server-owned Techguns helicopter releases at most one flare when a live McHeliCE air-to-air missile targets it within 64 blocks, observes the 100-tick cooldown, ignores missiles targeting other entities or in another world, and never releases on the client.

## Slices 3-4 MCHeli runtime scenario

**Not run.** Spawn a faction-owned MCHeli aircraft with a native AA weapon and a faction-hostile Techguns AttackHelicopter within its native lock parameters. Confirm the MCHeli missile can acquire the Techguns helicopter only on the server, honors the original lock angle/airborne limits, and follows its native guidance. With McHeli's flare seeker disruption option enabled, confirm the Techguns helicopter's auto-release is recognized by the missile's native decoy selection; with the option disabled, confirm decoy behavior remains disabled.

## Runtime status

An in-game smoke test requires launching the user's modpack with the built mod installed. The test result must be reported separately from compilation and unit tests; do not infer runtime success from a successful build.
