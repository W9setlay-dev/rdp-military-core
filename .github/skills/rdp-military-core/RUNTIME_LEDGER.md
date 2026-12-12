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

## HBM native ballistic strike architecture 2026-12-11

Scope: `spawnHbmMissile`, linked HBM pad dispatch, HBM variant validation,
native pad ammo readiness, and direct native ballistic entity lifecycle.

Branch: `codex/rdp-military-core-release`
Worktree before: 15 existing dirty files/config/sources; HBM target files had
pre-existing edits. Existing unrelated changes were preserved.
Source provider: exact NTM-CE 2.6.1.0 JAR SHA-256
`43B0A3F71E58CCA548D3FF1AA01FAF45AD2EAA5477ADFCAA9D161300B589266D`.
Packaged JAR SHA-256:
`FD1873DF4A19623F91CEFD5E5BE4460BCBE4F5F906EA65C14BE3856EE37B4AA2`.

Verified:
- Java 8 fullPack `test build` passed 281 tests, 0 failures, 0 errors,
  1 skipped.
- `git diff --check` passed.
- HBM variant registry covers standard Tier 0 through Tier 4 launchables,
  MIRV/Nuclear Cluster, and HBM shuttle/stealth entity routes.
- Linked launches now pass the selected launch origin and selected variant
  through pad readiness and native `instantiateMissile/finalizeLaunch`.
- Direct HBM events now require the pinned provider, a native
  `EntityMissileBaseNT` instance, loaded origin/target chunks, and clear
  launch bounds. Constructors are target-aware when available.
- HBM direct launches no longer silently use the event's unoverridden origin
  when the linked runner supplies a pad/site origin.

Files changed: HBM defense/provider mapping, event scheduler validation,
linked event runner, Minecraft event spawner, faction test preflight,
scheduler test, and DESIGN.md.

Runtime evidence: Static JAR bytecode plus source/build/test evidence only.
No Minecraft process, live startup, disposable-world missile impact,
dedicated-server launch, save/reload reconciliation, or active-Lab
promotion was performed. Native flight/impact/stock-debit behavior remains
NOT_RUN/BLOCKED pending disposable runtime acceptance.

Rollback: Restore the named source files from git or session backups if
needed. No active Lab JAR, config, or world save was changed.

## Important faction structures defense-role regression - 2026-12-12

Branch `codex/rdp-military-core-release`; worktree was broadly dirty before
this task. The existing unrelated source/config/documentation edits were
preserved. No JAR, active Lab config, JAR, or world save was replaced.

Selected structures and distinct verified roles:
- RDUC `militar`: linked forward base, RDUC radar/OSA defense, ground troops.
- RDUC `Outpost`: linked forward base with radar/OSA defense.
- RDUC `basemilitar`: local airfield defense, finite missile/air assets,
  ground, frontline, and fixed-wing slots.
- RDUC `rduc_strategic_silo_bunker` and `nuclearsilo`: HBM nuclear silo roles
  with finite launch targeting against `HostileOutpost`.
- Chaos `factory` and `HostileOutpost`: linked Chaos industrial/factory defense.
- Local Military `puesto`: exact local guard roster.
- RDUC `oil`: HBM oil extraction plus guard and parked vehicle assets.

Added regression assertions to `RcSiteConfigTest` for each selected role,
including faction ownership, defense networks/radius, nuclear target,
native HBM oil, and exact native slot counts. Java 8/Gradle 4.10.3 focused
`RcSiteConfigTest` passed 43 tests with 0 failures/errors and 1 skipped
against the exact active-Lab RC site configuration. The pinned Java 8 rerun
was required because Java 25 prevented Gradle 4.10.3 Windows environment setup.
`git diff --check` passed.

No Minecraft process was started and no disposable world, live world, server,
or native targeting/fire behavior was exercised. The source/config gate is
PASS; live defense startup and in-world action remain NOT_RUN.

Air-defense verification 2026-12-10: Java8/Forge2847 server-cap-5 observes native CAP AA release, finite debit, target reservation and crew-loss acquisition/guidance HOLD. Production hash CD4EE70BE4E5F9043C9EE7183FE4616FF020F4EEAFFEF32DB120C6511ECF0B99. CoreOnly rerun passes 93 tests, no skips. FullPack with active Lab config fails 1/272 tests (no skips): invalid LINKED rows vijilancia/escola. Resume fixture mapping failure corrected and reobfuscated; actual restart result remains separate. See docs/V3_RUNTIME_AUDIT.md verification section. No active Lab promotion performed.
Native CAP restart server-cap-7 PASSED: stable aircraft/sortie, one registry entry on repeat reconciliation, spent=1/ammo=5, removed target denied; full receipt .gradle/layered-air-defense/server-cap-7-resume.log. Overall acceptance still incomplete.

## Event escalation regression 2026-12-10

Branch `codex/rdp-military-core-release`; worktree was clean before this task.
The bundled `late-game-air-defense-network` default incorrectly assigned
escalation level 2, duplicating midgame and conflicting with the existing
test's level-1/2/3 progression. Corrected it to level 3. No Minecraft process
was running; active Lab files and JARs were not modified.

Java 8u492 / Gradle 4.10.3 fullPack `test build` passed: 273 tests, 0 failures,
0 errors, 1 skipped. `git diff --check` passed. Packaged JAR SHA-256:
`4372572532B05D700334D2DDB5CD4432B421C6FFDEC22363B26DF3BB39DE9049`.
Changed source config SHA-256:
`80F59BC1DBF2B6CED60E3E62E7CBFC4F6CE64EC1888CEFD7F466E4D1F6BD89C3`.
No live startup, world behavior, or modpack promotion was performed.

## McHeli fixed-wing AIR_PATROL continuation 2026-12-10

Branch `codex/rdp-military-core-release`; pre-existing dirty changes to the
runtime ledger and `late-game-air-defense-network.json` were preserved. Source
changes add `MCP_ItemPlane` recognition, exclude native UAVs from general
AIR_PATROL, and gate fixed-wing launch on a registered PARKING marker, paired
runway markers, and a validated loaded TaxiRoute. Return tracking includes
DESCEND; completion requires both native PARKED phase and physical parking.
The pinned McHeli build API hash is
`CB363DF5F6DFBBB83BFD85519212B69C56C75C78C1EF4F5F66151EC82C98D50D`.

The source airfield JSON parses with 11 unique McHeli slots and 7 AIR_PATROL
slots; its SHA-256 is
`7040FC603A51FB77F3A332E8AEC18EBDB3740246FD8DE3CF332FA45141439ECF`.
Java 8 fullPack `RcSiteConfigTest` passed: 42 tests, 0 failures, 0 errors,
1 skipped. `git diff --check` passed. The first attempt under the default
Java 25 failed in Gradle 4.10.3's Windows environment handling; the pinned
Java 8 run succeeded. Native marker registration bytecode was checked and
imposes no ID-length limit.

The active `basemilitar.rcst` still has only its HELIPAD at local
`[16,0,56]`, with no PARKING, runway, or taxi-route markers; configured
AIR_PATROL slots therefore remain fail-closed in this template, and
`mcheli:mq-9` remains unsupported as a native UAV. No JAR was produced or
promoted. No active instance config, installed JAR, or world was modified;
startup and in-world behavior remain NOT RUN.

## Aircraft combat-policy follow-up — 2026-12-10

Source changes close two policy gaps: provider aircraft require a resolved
hostile faction before site combat can target them, and CAP gives the
aircraft's faction precedence over its pilot. Unknown, allied, and civilian
aircraft fail closed; a player operator must also be hostile. Techguns
AttackHelicopter affiliation is resolved through its provider bridge; WarTech
port aircraft use their verified owner team. AIR_PATROL and TRANSPORT gunner
duties are denied engagement; only TURRET and FRONTLINE duties can initiate
gunner fire.

Java 1.8.0_502 / Gradle 4.10.3 fullPack targeted tests passed against pinned
McHeli source API `CB363DF5F6DFBBB83BFD85519212B69C56C75C78C1EF4F5F66151EC82C98D50D`:
`RegisteredSitesCombatPolicyTest` 9/9, and `RcSiteConfigTest` 41 passed, 1
skipped; zero failures/errors. `git diff --check` passed. The first compile
using installed McHeli `542EA20D...` failed because its `MCH_AircraftInfo`
lacks `radarInvisible`; the pinned source API includes that field. No
reobfuscated JAR was produced. The optional active-override parsing test was
skipped because `RDP_MILITARY_RC_CONFIG` was unset; the prior recorded
active-Lab validation still fails its `vijilancia` and `escola` LINKED rows,
so this focused pass is not active-config acceptance.

The active McHeli `542EA20D...` pin is not accepted by the source FPV provider
gate (which accepts the EAA3 registry or CB363 radar-invisible pin), so the
configured FPV slot and any INTERCEPTOR slot fail closed against that
installed archive; the active site config has no INTERCEPTOR slot. The
`rduc_close_air_support` A-10 entry is still duty `AIR_PATROL`, not a dedicated
close-support mission. The configured FPV payload is ballistic and has no
verified guidance; a native use-accepted receipt is not evidence of impact or
damage. Player-operated automatic aircraft defense remains unverified.

No live startup or new in-world tests were run. Earlier CAP server receipts
remain positive-path evidence only and do not test friendly-aircraft rejection
or the reconnaissance gunner restriction. The active lab and its existing
dirty files were not modified; promotion remains NOT AUTHORIZED.

## Broken event-config follow-up — 2026-12-10

The crash report pointed to the active Lab's `lab-rduc-m1a2-patrol-action.json`:
it enabled `SITE_PATROL`, although this is a linked-only action and must remain
disabled as a standalone definition. The source copy was already disabled;
the Lab copy now matches it. Parsing the full Lab catalog then found the
RDUC war-front transport step lacked its required squad and was unreachable.
It now follows successful patrol, uses configured `rduc_ground_troops`, and
requires one passenger. `lab-rduc-chaos-transport` also referenced nonexistent
`rduc_pickup`; source and Lab definitions now use that configured squad.

Disabled `rdp-rduc-evacuation-relocation` in both source and Lab configs. No
`rduc_evacuation` squad is configured, and `McHeliTransport` transports living
members of the named faction squad, not civilian-settlement residents. The
prior event claimed relocation without an evacuation squad or civilian
passenger provider; keep it disabled until that capability exists.

Java 8 fullPack `WarFrontTemplateTest` and `JsonEventSchedulerTest` passed
against both the source event catalog and the exact active-Lab event folder:
12 tests per run, zero failures/errors/skips. All 41 Lab event files parse as
JSON; every enabled transport step references a configured site squad.
`git diff --check` passed in source and Lab. The active Military Core JAR
SHA-256 was `0231EEC6EA2833379217ABF6C206717A2CBB007E1F4060B09DF2DCAB05AFC7F8`;
it was inspected but not replaced. No Minecraft process was running, no
world was opened/modified, and no startup or in-game behavior was tested.
Event-file backups are under the session `files/broken-events-before-fix`
directory; the initially failing action backup is
`files/lab-rduc-m1a2-patrol-action.json.before-event-fix`.

## RDUC troop-escort event rebuild - 2026-12-10

The user selected troop escort only: do not move civilians, use the configured
`rduc_ground_troops` squad, and rename the event semantics. This supersedes the
temporary disabled state recorded above. The source and exact active-Lab
`rdp-rduc-evacuation-relocation` templates are enabled for RDUC civilian-contact
response, but the transport step is now `troop-escort`, requires one passenger,
and references `rduc_ground_troops`. It carries registered squad members only;
it does not evacuate or transport settlement residents.

The persistent template ID remains `rdp-rduc-evacuation-relocation` to preserve
cooldown and journal compatibility. The linked-only
`lab-rduc-kurganets-transport-action` remains disabled as a standalone action.
Both event files are byte-identical with SHA-256
`59572EEF654B2C30648BD717C83F0139DB73F54F8E1080639D500F9B839C1A8B`.

Java 8 fullPack `WarFrontTemplateTest` and `JsonEventSchedulerTest` passed
against the source catalog and active-Lab catalog: 12 tests per run, zero
failures, errors, or skips. Static validation parsed all 41 event JSON files
in each catalog and confirmed this event is enabled with the expected squad
and passenger minimum. `git diff --check` passed in both repositories. No
Minecraft process was running; no JAR was built or installed, no world was
opened or modified, and startup/in-game transport behavior remains NOT RUN.

## Recurrent Complex Volts placement bridge fix - 2026-12-12

The active Lab reported `Structure placement disabled: committed placement
receipt API unavailable`, while RC mappings were loaded. The installed
RDP Chunk Rewriter JAR lacked `committedPlacements(World,int,int)`, although
Military's placement bridge requires it.

Added the bounded `committedPlacements` replay API to RDP Chunk Rewriter and
added an RC/Volts fallback status in Military's placement bridge. Rebuilt and
installed both JARs in the RDP-V3-Lab without changing config or world saves.

JAR SHA-256 values:
- Rewriter `F32DE1FAC6B4A383CFDCD0B46C21B6800B2AF203C281E018EA9C081EB1D8F13D`
- Military Core `50171F401F930023DF5231D7776209174574DBFE4D894A76383C0A0E3DFF072B`
- Previous Rewriter/Military JARs were backed up in the session files folder.

Military Java 8 fullPack `test build` passed.
Rewriter JDK 25/Gradle 9.6 `test build` passed and verified Java 8 runtime
bytecode. `git diff --check` passed for both source trees.

No Minecraft process was running and no startup, world placement, save/reload,
or dedicated-server verification was performed. The bridge is source/build
verified but runtime acceptance remains NOT_RUN. Previous Lab JARs are
available for rollback.
