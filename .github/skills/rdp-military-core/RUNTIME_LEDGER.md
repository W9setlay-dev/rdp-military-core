# RDP Military Core Runtime Ledger

Create or update this ledger once per bounded task. Record facts once; do not
duplicate the same evidence in later summaries.

```text
Task: Complete war/politics/military simulation baseline and agent contract
Scope: Repository prompt, mandatory skills, context index, and baseline audit
Branch: codex/rdp-military-core-v3-war-cooperation
Worktree before: Dirty with pre-existing source/config/documentation edits
Source JAR/config/structure hashes:
Target instance: D:\ElyPrismLauncher\instances\RDP-V3-Lab\minecraft
Target running: false during this documentation/build pass
Verified facts:
  - Current branch test build passed
  - 178 tests, 0 failures, 0 errors, 0 skipped
  - Reobfuscated JAR SHA-256 5323C7EE47421731B295E40730312423F55A1FBAAF71FF7E6783C6E869FAEAE8
  - No live world or Minecraft process was used
Files read: Mandatory skill context, existing runtime audit, master handoff,
  acceptance matrix, AI architecture, Meridian checkpoint, V2 behavior docs
Files changed: Master execution prompt, up-to-date baseline audit,
  AGENT_EXECUTION_PROMPT preface, mandatory skill/context/ledger
Commands executed: Gradle test build; test XML aggregation; JAR SHA-256;
  git diff check
Test/build outcome: PASS, BUILD SUCCESSFUL
Runtime evidence: None; source/build evidence only
Blockers: Native/live multiplayer/30-minute stress acceptance remains NOT_RUN
Rollback: No JAR, config, save, or live instance files changed
Next phase: G0 exact disposable-lab startup and runtime reconciliation
```

```text
Task: Make the full-pack project buildable with the required provider JARs
Scope: JDK/Gradle baseline, exact Lab provider JAR inventory, clean test/reobf build
Branch: codex/rdp-military-core-release
Worktree before: Three pre-existing modified Java sources
Source JAR/config/structure hashes:
  RDP Core dev: D9709771890DF6B35977AA35752BF553F49371355E4FA95072C57766CA76414A
Target instance: D:\ElyPrismLauncher\instances\RDP-V3-Lab\minecraft
Target running: false at build verification
Verified facts:
  - Java 8u502 / Gradle 4.10.3 / ForgeGradle 2.3 full-pack build passed
  - 262 tests, 0 failures, 0 errors, 1 skipped
  - Reobfuscated JAR SHA-256 0DD4E6937E178A528D7F3F78E38EB67DD9F9B1EE700278E71B4764E5CF021346
  - git diff --check passed
Files read: build.gradle, gradle.properties, README.md, RELEASE_WORKFLOW.md,
  Faction tests guide, mandatory context index, pre-existing dirty source diffs
Files changed: None
Commands executed: JDK 8 clean full-pack test reobfJar; JAR SHA-256; test XML aggregation
Test/build outcome: PASS; BUILD SUCCESSFUL
Runtime evidence: None; source/build evidence only
Blockers: Disposable lab startup and native world behavior remain NOT_RUN
Rollback: No repository source or active Lab/JAR/config/save files changed
Next phase: G10 disposable staging startup and runtime reconciliation
```

```text
Task: Add early/midgame air-defense, recon, and military escalation triggers
Scope: Release checkout event configs, trigger scheduling, tests, and docs
Branch: codex/rdp-military-core-release
Worktree before: Existing task edits were present; unrelated changes in
  LinkedEventRunner.java, SiteOperations.java, and TerritoryRegistry.java
  were preserved
Source JAR/config/structure hashes:
  No JAR produced. Packaged event config SHA-256 values match source:
  early 17BAB1714ED8E95E8A23E50B5EE18FAF5D2858B2443591C49BC1E7BDC4631018
  midgame DB9F066BC67C50347DBB9CD418B6C860BDC4EBE341C0F1D0A9685871D1D55380
  late 80F59BC1DBF2B6CED60E3E62E7CBFC4F6CE64EC1888CEFD7F466E4D1F6BD89C3
Target instance: D:\ElyPrismLauncher\instances\RDP-V3-Lab\minecraft
Verified facts:
  - Early/mid/late configs use escalation levels 1/2/3 and retain phase and
    hostile RDUC recon triggers; static topology and resource-hash checks pass
  - Accepted per-operation phase transitions publish a typed escalation event;
    stale/duplicate transitions do not publish one
  - Event class and direct source dependencies compile independently with javac
Files changed: Three air-defense configs; JsonEventScheduler,
  ScheduledEventDefinition, EscalationEventHandler, typed event and focused
  tests; README, configuration docs, runtime ledger
Commands executed: Gradle processResources/test focused task; static JSON,
  registration and packaged hash checks; isolated javac compile; git diff check
Test/build outcome: processResources PASS (UP-TO-DATE); focused JUnit BLOCKED
  because coreOnly excludes required project packages. Full-pack needs verified
  provider API JARs; tests were not reported as passing.
Runtime evidence: None. No live startup, disposable-world, dedicated-server,
  or modpack integration test; active lab was not modified.
Blockers: Focused JUnit execution needs a compatible full-pack build classpath.
Rollback: Revert only the listed feature files if rollback is requested;
  no JAR/config was promoted and no world save was touched.
Next phase: Run focused tests with verified provider APIs, then disposable
  server/client validation before any explicitly authorized promotion.
```

```text
Task: Verify and scope WarTech Patriot air-defense integration
Scope: Exact installed WarTech archive and release-checkout air-defense event path
Branch: codex/rdp-military-core-release
Worktree before: Existing trigger changes and unrelated edits preserved; no files
  changed for this audit
Target instance: D:\ElyPrismLauncher\instances\RDP-V3-Lab\minecraft
Target running: No matching Minecraft/launcher process found
Verified facts:
  - Installed WarTech Reforged garrison-dev148 JAR SHA-256:
    72F2B2E7E9694D70B70EB663F600F56A8166429C11E936596F80626B00CF963E,
    matching the release source's pinned GARRISON_SHA256
  - WarTech registers a native Patriot launcher block `wartecmod:patriotlauncher`
    with a `LegacyTileTypes$PatriotLauncher` machine tile; it is not an Entity
  - Current event network spawning maps each role to an Entity class;
    FactionNetworkRegistry persists Entity UUIDs and resolves them with
    WorldServer.getEntityFromUuid
  - Patriot tile inherits PoweredAirDefenseTileEntity; it needs separate native
    placement, power/ammunition readiness, position persistence, and validated
    faction-safe target authority before it can be scheduled as RDUC defense
  - Existing runtime logs show the registry key registered with numeric ID
    remapping; no active Patriot behavior or safe RDUC ownership was verified
Files changed: Runtime ledger only
Commands executed: Git/worktree/hash/process audit; exact JAR class/resource
  inspection; targeted source and log inspection
Test/build outcome: NOT_RUN; this bounded phase was read-only
Runtime evidence: Static JAR and historical startup registry evidence only;
  no live startup, world, targeting, or firing verification
Status: BLOCKED pending the intended deployment/ownership behavior and a
  first-class tile-node integration design; no event JSON was changed
Rollback: Revert only this ledger entry if required; no modpack config, JAR,
  active instance, or world save was changed
Next phase: Implement only after confirming site-managed vs manually placed
  Patriot behavior and the required safe target/authority policy
```

Layered air defense candidate 2026-12-09 is PARTIAL. Java 8 coreOnly tests pass with deliberate packaging skip. FullPack test and reobfJar pass with 268 tests, zero failures and zero mixin target warnings. Current source changes and pending gates are recorded in docs/V3_RUNTIME_AUDIT.md under the dated candidate section. A copied full-pack startup is running from build/release-evidence/layered-air-defense-runtime with PID recorded in .gradle/layered-air-defense/runtime.pid. McHeliCE candidate build reached decompileSrgJar and failed allocating its fixed 3072 MiB worker heap while the copied game was running. Serialize those checks before retrying. Active Lab JARs and configuration have not been changed. Existing user event, site and territorial edits are preserved.
Copied-pack startup completed with 279 mods loaded at 12:15:18 local time and no captured mixin application/injection failure. The isolated client PID 16988 closed normally at 12:16:13. McHeliCE build is being retried sequentially with --max-workers=1 and a 1024 MiB Gradle heap after closing the game.
Ground deployment continuation implemented and built. FullPack 270 tests pass. See the latest continuation section in docs/V3_RUNTIME_AUDIT.md for portable Sentry defaults, command usage, current hashes and pending runtime gates. Active Lab unchanged.

## Completeness review continuation 2026-12-09

Release acceptance remains INCOMPLETE. The criterion-by-criterion evidence table is in docs/V3_RUNTIME_AUDIT.md under Completeness review 2026-12-09. Latest Java 8 fullPack test/reobfJar passed 270 tests with zero failures/errors, receipt .gradle/layered-air-defense/completeness-fullpack.log. Candidate SHA-256 A8FF9B94730DBF1DDAA897A9B10CB1B8312AF248B089F1BDEC5265DD6F860746 fixes autonomous-FPV restore eligibility and deployment claim-only identity classification.

The prior DF05 candidate with rebuilt McHeliCE CB363DF5 loaded all 279 mods and closed with exit 0 in the disposable copy. Pack-wide zero-target-warning acceptance fails on Celeritas Extra adaptive_sync.MixinDisplay and Fugue customnpcs.ScriptPlayerEventHandlerMixin. This startup does not establish gameplay acceptance or startup of the newer A8FF candidate. Native CAP AA missions, complete target/envelope/reservation fixtures, restart reconciliation, three-provider deployment, two-player access and crew-loss/machine-gun fixtures remain outstanding. Portable deployment currently covers native Sentry items, supplied in the unit main hand, with ammunition and power separate. Active Lab unchanged and promotion remains gated.

## IntelliJ IDEA dependency setup 2026-12-09

The project now reads the optional, git-ignored `gradle-local.properties` as
fallback build properties; explicit Gradle `-P` arguments still take priority.
The local file selects `fullPack` and points to verified local compile APIs:
RDP Core dev, CustomNPCs, Techguns, McHeliCE, ModularUI, GameStages, WarTech,
and HBM. IDEA's ignored `.idea/gradle.xml` selects the project JDK
`temurin-1.8`. The Lab's current McHeli archive does not expose
`MCH_AircraftInfo.radarInvisible`; the source-pinned McHeli candidate
`McHeliCE-master/build/libs/mcheli-ce-1.5.1.jar` does and matches the expected
source hash `CB363DF5F6DFBBB83BFD85519212B69C56C75C78C1EF4F5F66151EC82C98D50D`.

Java 8 / Gradle 4.10.3 `test reobfJar` passed with **270 tests, 0 failures,
0 errors, 1 skipped**. Reobfuscated JAR SHA-256:
`6CF520BD10A23D4D480FC69282F3C62964A92C613DCBD7919CD1BD386C7144FB`.
`git diff --check` passed. No Minecraft process was running; the running Java
processes were IDE language services and Gradle daemons. This verifies the
full-pack source/test classpath and package only; no Minecraft startup or
in-world behavior was tested.

2026-12-10 CAP continuation: native interceptor source and an explicit separate
Forge fixture are present. FullPack 271 tests, zero failures/errors and a real
reobfuscated JAR passed (cap-seeker-fixture-build.log); coreOnly passed with the
agreed packaging skip (cap-core-build.log). Current runtime candidate is
965021C4D0647B86EE590E2134E2249B3061F4E7B7FEA3D36A7672B59FEA6CE6 with McHeli CB363DF5.
Two client attempts failed in C2 native arena allocation before reaching the
fixture: hs_err_pid20044.log and hs_err_pid2996.log, retained under
.gradle/layered-air-defense. Neither is gameplay acceptance. The current third
attempt uses runtime-cap-c1.args, max heap 3500m, ActiveProcessorCount=2,
TieredStopAtLevel=1; stdout/stderr cap-c1-runtime-*.log. Only our idle test Gradle
daemon PID 6424 was closed to recover memory; user IDE processes were preserved.
The active Lab was not modified. Source adds a destroyed-aircraft rejection
after this runtime candidate, so a later build/hash is still required.

Native legacy route: MobileAirDefense/Tor/Pantsir and S400Radar inherit
EntityWarTechGroundVehicle, not EntityModernVehicle. Exact signatures and
bytecode are in wartech-ground-* and wartech-legacy-air-platforms.txt. This
route is not yet managed by the modern-site hook. The native CAP fixture has a
fixtureResume mode for a second real process run, not yet exercised.

Air-defense verification 2026-12-10: Java8/Forge2847 server-cap-5 observes native CAP AA release, finite debit, target reservation and crew-loss acquisition/guidance HOLD. Production hash CD4EE70BE4E5F9043C9EE7183FE4616FF020F4EEAFFEF32DB120C6511ECF0B99. CoreOnly rerun passes 93 tests, no skips. FullPack with active Lab config fails 1/272 tests (no skips): invalid LINKED rows vijilancia/escola. Resume fixture mapping failure corrected and reobfuscated; actual restart result remains separate. See docs/V3_RUNTIME_AUDIT.md verification section. No active Lab promotion performed.
Native CAP restart server-cap-7 PASSED: stable aircraft/sortie, one registry entry on repeat reconciliation, spent=1/ammo=5, removed target denied; full receipt .gradle/layered-air-defense/server-cap-7-resume.log. Overall acceptance still incomplete.
