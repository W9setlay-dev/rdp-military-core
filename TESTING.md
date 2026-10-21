# Slice 0 validation

## Toolchain

Use Java 8 and the included Gradle 4.10.3 wrapper. The MixinBooter JAR is a compile-time API input and is intentionally not redistributed. The successful compatibility-only test command is:

```powershell
$env:JAVA_HOME = 'D:\Forge Modding\jdk-1.8.0'
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
.\gradlew.bat clean test build "-PforgeVersion=1.12.2-14.23.5.2847" "-PmixinbooterJar=D:\ElyPrismLauncher\instances\RDP - (Reality Distortion Phenomen-v1)\minecraft\mods\-mixinbooter-11.18.jar" "-PtechgunsJar=D:\ElyPrismLauncher\instances\RDP - (Reality Distortion Phenomen-v1)\minecraft\mods\techguns-2.2.0.1.jar"
```

The project's default target remains Forge 1.12.2-14.23.5.2864 with the selected MCP mappings. Slice 1 requires the locally installed Techguns JAR as a compile-time API input and declares Techguns as a required runtime dependency; no third-party JAR is bundled.

Forge Maven currently publishes Forge 14.23.5.2864 with a `userdev3` artifact, but not the `userdev` artifact ForgeGradle 2.3 requests; the default target therefore cannot complete ForgeGradle setup against that repository metadata. Re-labeling `userdev3` does not help because its patch payload layout differs from what ForgeGradle 2.3 expects. Do not silently downgrade the target. For a compatibility-only compile/test against an older Forge release that still publishes ForgeGradle 2.3's expected artifact, set `JAVA_HOME`/`PATH` to JDK 8 and override the version explicitly with `-PforgeVersion=1.12.2-14.23.5.2847`; this does not replace the required 2864 target or count as its validation.

## Results recorded during Slice 0 and Slice 1 implementation

- **PASS (Slice 0, compatibility-only):** `clean test build -PforgeVersion=1.12.2-14.23.5.2847 -PmixinbooterJar=<local MixinBooter JAR>` on JDK 8 / Gradle 4.10.3. All eight JUnit tests passed; `reobfJar` completed and produced `rdp-military-core-1.0.0.jar`.
- **PASS (Slice 1, compatibility-only; rerun after the target-refresh change):** With `JAVA_HOME=D:\Forge Modding\jdk-1.8.0` and its `bin` prepended to `PATH`, `.\gradlew.bat clean test build "-PforgeVersion=1.12.2-14.23.5.2847" "-PmixinbooterJar=<local MixinBooter 11.18 JAR>" "-PtechgunsJar=<local Techguns 2.2.0.1 JAR>" --no-daemon --max-workers=1` completed successfully using Gradle 4.10.3. All 11 JUnit tests passed (3 air-to-air, 2 claim persistence, 3 faction relation, 1 event bus, 2 player capability; no failures/errors). `reobfJar` produced `build\libs\rdp-military-core-1.0.0.jar`; inspection confirmed the helicopter AI, mixin, and mixin configuration are packaged, and the manifest declares `FMLCorePlugin: com.rdp.militarycore.mixin.RdpMilitaryCoreMixinLoader` and `FMLCorePluginContainsFMLMod: true`.
- **BLOCKED (required target):** Forge 14.23.5.2864 cannot be set up by ForgeGradle 2.3 because the requested Maven userdev artifact is unpublished and the available `userdev3` package has an incompatible patch layout.
- **NOT RUN:** In-game launch/smoke test. No packaged ForgeGradle build for the exact local 2864 modpack was obtainable.

## Focused coverage

- `ClaimRegistryPersistenceTest`: NBT round-trip for block and entity claims, including identical coordinates/UUIDs in distinct dimensions and unsupported schema rejection.
- `FactionDataPersistenceTest`: player faction/reputation serialization and unassigned defaults.
- `FactionRelationMatrixTest`: self-alliance, default neutrality, symmetric hostility, relation changes, and self-hostility rejection.
- `FactionEventBusTest`: typed event dispatch and subscription cleanup.
- `AIAirToAirAttackTest`: player/dead/low-altitude/out-of-range exclusion and the inclusive 192-block upper bound.

## Slice 1 runtime scenario

**Not run.** Runtime validation needs a game launch with the built JAR copied into the target modpack. The compile/test build verifies mapped API signatures but not live Mixin application or AI scheduling. The intended scenario is to spawn two owned non-player living entities above Y=80 (one hostile, one allied), plus a player; verify the helicopter selects only the nearest hostile, its native Techguns volley fires, and target ownership changes invalidate the target within the documented recheck interval.

## Runtime status

An in-game smoke test requires launching the user's modpack with the built mod installed. The test result must be reported separately from compilation and unit tests; do not infer runtime success from a successful build.
