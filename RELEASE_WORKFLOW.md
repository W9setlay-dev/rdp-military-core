# RDP Military Core release and deployment workflow

This workflow is for producing and validating an RDP Military Core artifact for
the current RDP-V3-Lab pack. It keeps build output separate from the live
launcher instance until every available gate passes.

## Release target and compatibility gate

The current profile runtime reports Minecraft 1.12.2, Forge 14.23.5.2864,
Cleanroom 0.6.12-alpha, and Azul Java 25.0.5. This repository's verified build
baseline is Forge 14.23.5.2847 with Java 8 and Gradle 4.10.3. ForgeGradle 2.3
does not currently resolve the 2864 `userdev` layout. A successful baseline
build is not evidence that the artifact works in the current pack. Treat a
staged launch on the exact profile runtime as a required release gate; if it
cannot be run, do not deploy and report the blocker.

The installed mod must be built from the reviewed source state. The latest
candidate was freshly built from this checkout and its archive contains every
entry in the installed JAR, including all 20 campaign class paths; it also adds
15 class entries for current source work. This closes the missing-entry finding
but does not prove behavioral equivalence. Compare packaged classes and entry
points before deployment, then require staged runtime validation.

## 1. Freeze and identify the source

1. Review `git status --short` and the complete diff. Do not discard existing
   changes. For a release, include only explicitly reviewed changes in a
   source revision; do not build a release from an unreviewed mixed worktree.
2. Record the source commit (or a patch/bundle identifier if the reviewed work
   is intentionally not committed), version, Java version, Gradle wrapper
   version, and exact API JAR versions used.
3. Use the Gradle wrapper in this repository. Do not copy third-party API JARs
   into the repository or release artifact.

## 2. Build and test

Use the Java 8 **JDK** build environment, not only the launcher's Java 8 JRE.
Set the API inputs to the exact local pack JARs and run:

```powershell
Set-Location 'D:\Forge Modding\RDP-Military-Core'
$env:JAVA_HOME = '<path-to-Java-8-JDK>'
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"

.\gradlew.bat clean test build --no-daemon --max-workers=1 `
  '-Dorg.gradle.jvmargs=-Xmx768m' `
  '-PtechgunsJar=<path-to-techguns-2.2.0.1.jar>' `
  '-PmcheliJar=<path-to-mcheli-ce-1.5.1.jar>' `
  '-PgameStagesJar=<path-to-GameStages-2.0.123.jar>' `
  '-PwartechJar=<path-to-WarTech-Reforged-2.0.0.jar>' `
  '-PhbmJar=<path-to-NTM-CE-2.6.1.0.jar>'
```

Inspect the exit code and JUnit XML reports. Require zero failing, errored, or
skipped tests; inspect the reobfuscated JAR for the expected classes,
resources, and `MixinConfigs` manifest entry. A test/build failure blocks
staging.

## 3. Stage and verify the candidate

1. Copy only the newly built `build\libs\rdp-military-core-1.0.0.jar` to a
   staging area outside the launcher's live `mods` directory.
2. Record its SHA-256:

   ```powershell
   Get-FileHash '<staged-jar-path>' -Algorithm SHA256
   ```

3. Launch a separate staging instance configured with the current pack's
   Forge/Cleanroom/runtime and exact required dependencies. Do not reuse the
   live instance's save. Create a disposable world, load it, save it, and stop
   normally.
4. Verify startup logs contain no `Escalation event handler is already
   started` exception, the mod loads once, commands and progression listeners
   are registered, and world startup/shutdown complete. Check the crash report
   and server log rather than relying on the title screen.
5. Record runtime versions, staged JAR SHA-256, test/build outcomes, and the
   disposable-world scenario. Any startup failure, new MCore exception, or
   unavailable exact-runtime check blocks live deployment.

## 4. Deploy with rollback available

Deploy only after the staged checks pass and the launcher is fully stopped.
Confirm the process is no longer using the instance, then:

1. Verify there is exactly one `rdp-military-core` JAR in the live `mods`
   directory.
2. Copy the existing JAR to a timestamped backup directory **outside** `mods`.
   Record and verify the backup SHA-256.
3. Copy the exact staged candidate into `mods\rdp-military-core-1.0.0.jar`;
   verify its SHA-256 equals the staged value.
4. Launch the live profile and inspect the startup/server logs. Use a new
   disposable test world for a post-deployment load/save/stop check; do not
   use or rewrite an existing player world for this check.
5. If launch or smoke validation fails, stop the launcher, restore the backed
   up JAR, verify its hash, and capture the failure logs. Do not leave both JARs
   in `mods`.

Do not edit world data, pack configs, or unrelated mods as part of this
workflow. Record the deployed artifact hash and the backup location in the
release record.

## Current status

The current checkout is dirty and contains pre-existing feature and
documentation work. The latest ownership candidate passed all 142 tests across
40 suites and `reobfJar` under Gradle 4.10.3 / Forge 14.23.5.2847 using JDK
17.0.20 with Java module opens and the exact local API inputs. Its SHA-256 is
`0B98C5D794E974285187312AC35A8EF0F4EFD18BD04A77D74DB1C9CAFB6240D0`.
Forge 14.23.5.2864 remains unavailable as a ForgeGradle 2.3 build target, and
the candidate has not been staged or launched on the current runtime. Do not
deploy until the exact-runtime gate and disposable-world smoke test are complete.
