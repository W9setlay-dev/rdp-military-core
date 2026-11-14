```
# V2 implementation evidence

## Gate 0

The implementation branch starts at `1ef6292`. The active V3 Lab is the Prism instance at
`D:/ElyPrismLauncher/instances/RDP-V3-Lab`, a junction to the V3 runtime directory.
The Lab JAR manifest records observed FML IDs separately from declared metadata.
Observed rows come from the November 13 crash report and match by filename.

| Component | Role and evidence |
| --- | --- |
| Forge 14.23.5.2847 | Development build on MCP stable_39 and Gradle 4.10.3 |
| Forge 14.23.5.2859 | Launcher profile component |
| Forge 14.23.5.2860 | WarTech design package target, pending runtime corroboration |
| Forge 14.23.5.2864 | Observed Forge API version under Cleanroom. Legacy ForgeGradle expects userdev, while the local artifact uses userdev3 |
| Cleanroom 0.6.12-alpha / CleanMix 0.7.2 | Observed runtime, fingerprinted in the manifest |
| Temurin 8u502 / Azul 25.0.5 | Build and observed runtime respectively. Launcher initially selects Temurin JRE 8u492 |
| MixinBooter 11.18 | Compile dependency and installed JAR. Check effective provider and applied hooks on each staged run |
| RDP Core / SCP Controller | Installed Core has RDPAPI but lacks PhenomenonAPI and IncidentCompletedEvent. SCPEncounterService has spawnFromRDP and rollbackFromRDP, with no durable request receipt in these signatures |
| Chunk Rewriter | AuthoredStructureAPI exposes submit(World, NBTTagCompound) and status(World, UUID). A post-commit typed receipt is pending |
| GameStages 2.0.123 | GameStageHelper has hasStage(EntityPlayer, String) and addStage(EntityPlayer, String) |
| Techguns / HBM CE / WarTech / McHeliCE / CustomNPCs | Installed filenames, IDs and hashes are in the manifest. Existing bytecode findings are in RESEARCH.md. Native v2 control, targeting, spawn and machine transactions require per-capability proof |

- **PASS** Baseline `gradlew.bat clean test build --no-daemon --max-workers=1 '-Dorg.gradle.jvmargs=-Xmx768m'` with the five exact Lab API JAR properties. All 58 tests across 23 suites passed. Reobfuscated SHA-256 `4CC19B6310DB20F8C2A7E895E9AE2FA79CB389E8078C7753BE83C2CD1D8E27F7`.
- **PASS** `uv run --no-project --offline --python 3.15 -- python -B validation/validate_config.py` from the package. Twenty files passed syntax and static reference checks.
- **PASS** Campaign reconciliation build `gradlew.bat test build --no-daemon --max-workers=1 '-Dorg.gradle.jvmargs=-Xmx768m'` with the original five JAR properties, the exact Lab CustomNPCs JAR, the V3 Core development API JAR, and Better Questing Unofficial 4.3.2 as a legacy compile-only input. All 73 tests across 28 suites passed. All 25 campaign/incident class entries from the disabled Lab JAR are present. Candidate SHA-256 `3027460C03076E00C72A32A5FFF88D955A27FE3D4651D4B2507607F4CD1CB1C9`. Core compilation input SHA-256 `223E4F2EF53DD198EF1C82B2E9DDBADB03D6D2A4FD85B5288E2C86CB9E4697E7`. The current Lab uses FTB Quests. Better Questing remains conditional at runtime.
- **BLOCKED** November 1 TickDynamic entity iterator exception is historical V2 evidence from TESTING.md. The current Lab has no TickDynamic-named JAR. November 11 Lab crash is from repeated escalation-handler startup in the disabled Military JAR. November 12 Lab server crash is heap exhaustion in Recurrent Complex placement. November 13 Lab startup fails at Backrooms dimension registration for occupied ID 1000. These have distinct stacks.
- **PASS (client startup only)** The disposable baseline loaded 270 mods with Forge 2864, Cleanroom 0.6.12-alpha and Azul 25.0.5. The first direct run failed at model loading because Windows refused a native memory allocation (error 1455). The retry used a 3300 MiB heap and Serial GC and shut down from the client menu. The dimension 1000 collision did not recur during this retry. Logs are in `D:/ElyPrismLauncher/instances/RDP-V3-Military-V2-Baseline/minecraft`. The live Lab and its saves were left intact.
- **PASS (candidate client startup only)** Military candidate `180401B4E6FAD4C6D9965F82A88B7690CBF1E79C56896B9037D67153EF2AE66C` loaded 271 mods using the same lower-memory JVM arguments and reached client shutdown. It predates placement and targeting changes.
- **PASS (Rewriter build)** Online `gradlew.bat test build --no-daemon --max-workers=1` on Temurin 25.0.4 passed 51 tests. The offline attempt lacked the Foojay plugin in cache. Reobfuscated artifact SHA-256 `9FD9D9174DEEB17BAD45A64F0AE5C2F5DD679F8C9C8E3959E6306C7185413523`. The new signature is `committedPlacements(World,int,int): NBTTagCompound`, descriptor `(Lnet/minecraft/world/World;II)Lnet/minecraft/nbt/NBTTagCompound;`. The existing 51 tests cover the Rewriter baseline. The Military farmstead test checks the consumer contract.
- **PASS (Rewriter receipt test)** A subsequent cached `test build --offline` passed 52 tests in 16 suites, including an initial-placement-only receipt test with the verified marker coordinates. Rewriter changes remain in the isolated `codex/military-v2-placement` worktree at `D:/Forge Modding/RDP-V3/artifacts/military-v2-rewriter`, which carries the original uncommitted V3 source snapshot. The implementation changes only `AuthoredStructureAPI.java`, `AuthoredStructureJob.java`, and the new `AuthoredPlacementReceiptTest.java` relative to that snapshot.
- **PASS (Military development build)** `gradlew.bat test build --no-daemon --max-workers=1 '-Dorg.gradle.jvmargs=-Xmx512m'` exited 0 with the eight API JAR inputs above. 86 tests in 32 suites passed. Reobfuscated artifact SHA-256 `FA7F4607E5D7469AC41A7E8F950F840EF5F07288B44BE1A242089B389E29B8FE`.
- **PASS (integrated start, login and save)** The paired smoke used Military `C8ECD3F73CB7699A6CAD43CA0A378C85A59C43127BA2288105A844CC9FA0307C` and the Rewriter candidate above. In `paired-stdout.log`, the integrated server accepted v2 config revision `8f894c6acc3aab8fc13a273ccdca24dbb2e13578edb75c28b03222073f08f390`, detected the committed-placement API, admitted the fixture player, then saved multiple dimensions after a shutdown request. The installed Core reported its missing incident event. The shutdown preceded the scripted station interaction. No farmstead claim or native controls were demonstrated.
- **PASS (legacy staging build)** The same Military Gradle command passed 87 tests in 32 suites after adding idempotent staging of original, converted and hashed receipt files. Reobfuscated artifact SHA-256 `F2B681A9C3B8377EA099BFCFF4682A11E1D6E188E8645E8E6C65EE827FB8D579`. The build contains the staging command. The preceding runtime smoke used an earlier artifact.

## Slice progress

| Slice | Evidence and remaining acceptance |
| --- | --- |
| 1 | Per-save NBT snapshot and atomic replacement, indexed sites, symmetric diplomacy, asset observations, operation phase receipts and abstract settlement deduplication. Tests cover reopen, dimension moves, invalid writes, conflict, expiry and future schema refusal. Legacy block claims and player capabilities retain their existing saves. Live crash injection, migration of legacy state, and scale profiling remain pending. |
| 2 | Packaged v2 defaults, strict JSON, shape/reference validation and atomic server-side config publication. The legacy event envelope preserves the original fields and runs through the v1 interpreter. Original files are kept. Tests cover malformed JSON, duplicate properties, rejected reload and all three event conversions. A world migration journal and complete typed gameplay DTOs remain pending. |
| 3 | Chunk Rewriter receipt producer in an isolated worktree, bounded replay consumer, farmstead template and bookshelf marker validation, and audited admin commands. Native receipt replay and exact-profile claim assignment remain pending. |
| 4 | Initial site access enforcement at player block interactions and a one-time public site survey. Site condition, evidence, restitution and full role policies remain pending. |
| 5 | Techguns custom launcher mixin removed from the active config, with the projectile registration retained for old saves. Server target-change and attack events guard claimed helicopters. Native firing-path and CustomNPCs v2 behavior remain pending. |
| 6 | Server-side GameStages lookup and confirmed grants are routed through the bridge. Native vehicle control and industry transactions remain pending. |
| 7–9 | NOT_RUN for owner incident lifecycle integration, full missions, multiplayer, performance and release. |

### Slice 1 asset admission follow-up

- Military source changes are in `FactionCore.java`, `simulation/SimulationRuntime.java`,
  and `simulation/SimulationData.java`. The save opens during overworld load. A cancellable
  join records a candidate that is confirmed against the server's live UUID map at tick end.
  Checks cover tracked assets and pending admissions. The tick does no chunk scans and requests
  no chunk loads. An unconfirmed disappearance leaves the UUID reserved for reconciliation.
- Forge 2847 development bytecode for `MinecraftServer.loadAllWorlds` posts
  `WorldEvent.Load` before `initialWorldChunkLoad`. In `WorldServer.loadEntities`,
  `EntityJoinWorldEvent` precedes `onEntityAdded`, which populates the UUID map.
  The checks use `Entity.isAddedToWorld()Z` and
  `WorldServer.getEntityFromUuid(Ljava/util/UUID;)Lnet/minecraft/entity/Entity;`.
  Forge `World.spawnEntity` can ignore event cancellation for forced spawns, including
  the vanilla dimension transfer path. Managed native spawns remain gated on a verified
  admission boundary. This change introduces no third-party API calls.
- **PASS (development build)** The documented Military Gradle command with all eight API JAR
  inputs exited 0 with 88 tests in 32 suites and zero failures, errors or skips.
  `SimulationDataTest` verifies that a confirmed death before active-state publication
  retires the existing UUID and keeps it retired on reopening the save.
  Military SHA-256 `33378EEE543D0AE009727DE8E9640FF00C6D63D06795758E15C1F6A43D86CAAC`.
  Existing v2 snapshots use the same schema. Asset reconciliation performance, repeated
  chunk unload, duplicate rejection and dimension transfer still need live acceptance.
- **BLOCKED (integrated fixture)** The disposable Lab run used intermediate Military SHA-256
  `00BEBE5B80EB5EA0C30177B964A314AF9108BC6ADE422EC9753529CB5D8464F5`
  with the paired Rewriter above. The client identified 271 mods and entered its render loop.
  The field station request did not launch an integrated world during the run.
  See `asset-reconcile-stdout.log` and `asset-reconcile-threads.txt` in the disposable
  profile. The rebuilt artifact includes the subsequent vanilla dimension-transfer check.

### Slice 2 facility and mission configuration

- `config/ConfigSnapshot.java` and `config/V2ConfigLoader.java` now publish immutable
  facility and mission definitions with ordered objectives. Facility records expose
  services, resource requirements, capacity and capture policy. Mission records expose
  eligibility, rewards and cooldowns. Facility resources and mission categories must
  resolve before either definition set is published. Admin site registration and the
  farmstead receipt consumer now read the typed facility definition.
- **PASS (development build)** `gradlew.bat test build --offline --no-daemon --max-workers=1
  '-Dorg.gradle.jvmargs=-Xmx512m'` with the eight pinned JAR inputs passed 90 tests in 32
  suites on Temurin 8u502. `V2ConfigLoaderTest` checks ordered objectives, snapshot
  retention and the rejection of bad resource references and negative credit rewards.
  Workspace build SHA-256 `0037FD10BCD7E63FC79579AB65DAB35B0F8525F1F7E3BF1D7035CD54D1506227`.
  That workspace build also contains two preexisting cosmetic changes in the tamper and
  helicopter classes, which are outside the configuration commit.
- Existing JSON and save schemas are unchanged. This change has no external API bindings,
  durable contract state or live performance measurements. A started contract still needs
  to carry the resolved inputs and configuration revision across a save restart.

### Disposable toolkit fixture

- **PASS (early store initialization)** With Military
  `33378EEE543D0AE009727DE8E9640FF00C6D63D06795758E15C1F6A43D86CAAC`,
  the paired Rewriter, and installed Agent Test Toolkit
  `DC23D8C23F03EEC18417CCA99C870D3AF75E8D29C3EBD4CA45C57B9DBA44789C`,
  the menu command `create MilitaryV2Fixture seed=730067 type=flat mode=creative structures=false cheats=true`
  opened a fresh integrated save. The Military store opened at 09:32:12, before spawn preparation
  at 09:32:32. Config revision `8f894c6acc3aab8fc13a273ccdca24dbb2e13578edb75c28b03222073f08f390`
  loaded at 09:32:57 and the fixture player logged in at 09:33:22.
- The disposable profile alone enables toolkit menu requests and the operator inbox.
  Backups and original launch arguments are under
  `D:/Forge Modding/RDP-V3/artifacts/military-v2-launcher`. The client and server
  logs are in `military-v2-fixture-stdout.log` in the disposable game's root.
  The toolkit refuses requests written before its status file indicates readiness.

## Staging and rollback

Build with the exact JAR inputs above, plus the compatible campaign Core development API,
Lab CustomNPCs, and the legacy Better Questing compile-only artifact. Put the fresh reobfuscated
Military JAR only in the disposable profile. Install the matching Rewriter candidate there when
testing placement receipts. Preserve the disabled historical artifact in the evidence baseline.

Override v2 configuration in `config/rdp-military-core/v2`. Existing v1 event files remain
under `config/rdp-military-core/events`. Use `/faction config validate` and
`/faction config reload` to check and activate the snapshot. Use
`/faction config stage-legacy early-artillery.json` (operator level 4) to stage an
original, converted definition and SHA-256 receipt under `config/rdp-military-core/migration`.
After review, install the converted definition in the disposable profile under the original
filename before launching. Successful loading does not
validate any native spawn or packet boundary. Restore the paired save, config, and JAR set
from the pre-migration copy when rolling back a staged run.

```