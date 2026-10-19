# Slice 0 validation

## Toolchain

Use Java 8 and the included Gradle 4.10.3 wrapper. The MixinBooter JAR is a compile-time API input and is intentionally not redistributed. The successful compatibility-only test command is:

```powershell
.\gradlew.bat clean test build "-PforgeVersion=1.12.2-14.23.5.2847" "-PmixinbooterJar=D:\ElyPrismLauncher\instances\RDP - (Reality Distortion Phenomen-v1)\minecraft\mods\-mixinbooter-11.11.jar"
```

The project's default target remains Forge 1.12.2-14.23.5.2864 with the selected MCP mappings. The project does not require or bundle Techguns, McHeliCE, or WarTech to compile Slice 0 because the verified helicopter mixin is deferred.

Forge Maven currently publishes Forge 14.23.5.2864 with a `userdev3` artifact, but not the `userdev` artifact ForgeGradle 2.3 requests; the default target therefore cannot complete ForgeGradle setup against that repository metadata. Re-labeling `userdev3` does not help because its patch payload layout differs from what ForgeGradle 2.3 expects. Do not silently downgrade the target. For a compatibility-only compile/test against an older Forge release that still publishes ForgeGradle 2.3's expected artifact, set `JAVA_HOME`/`PATH` to JDK 8 and override the version explicitly with `-PforgeVersion=1.12.2-14.23.5.2847`; this does not replace the required 2864 target or count as its validation.

## Results recorded during Slice 0 implementation

- **PASS (compatibility-only):** `clean test build -PforgeVersion=1.12.2-14.23.5.2847 -PmixinbooterJar=<local MixinBooter 11.11 JAR>` on JDK 8 / Gradle 4.10.3. All eight JUnit tests passed; `reobfJar` completed and produced `rdp-military-core-1.0.0.jar`.
- **BLOCKED (required target):** Forge 14.23.5.2864 cannot be set up by ForgeGradle 2.3 because the requested Maven userdev artifact is unpublished and the available `userdev3` package has an incompatible patch layout.
- **NOT RUN:** In-game launch/smoke test. No packaged ForgeGradle build for the exact local 2864 modpack was obtainable.

## Focused coverage

- `ClaimRegistryPersistenceTest`: NBT round-trip for block and entity claims, including identical coordinates/UUIDs in distinct dimensions and unsupported schema rejection.
- `FactionDataPersistenceTest`: player faction/reputation serialization and unassigned defaults.
- `FactionRelationMatrixTest`: self-alliance, default neutrality, symmetric hostility, relation changes, and self-hostility rejection.
- `FactionEventBusTest`: typed event dispatch and subscription cleanup.

## Runtime status

An in-game smoke test requires launching the user's modpack with the built mod installed. The test result must be reported separately from compilation and unit tests; do not infer runtime success from a successful build.
