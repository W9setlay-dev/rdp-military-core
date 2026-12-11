# Military Core V3 runtime audit

## Baseline

The overhaul worktree branches from `4682edd60ce6ff16761b48b642f5c6c50dcacb22`. The clean baseline passed 96 tests and reobfuscation using Temurin 8u502, Gradle 4.10.3, ForgeGradle 2.3, Forge 14.23.5.2847 and stable_39. The normal offline cache lacked Forge userdev. The existing military-campaign local Maven init script supplied the pinned artifact. The rebuilt baseline SHA-256 was `D88B60EFF51C55D81829CAF617B12780075670D9FE06BDEFF966CCF5888F1D52`.

Prism metadata selects Forge 14.23.5.2859. The November 14 Lab log reports Cleanroom 0.6.12-alpha, Forge API 14.23.5.2864 and Azul Java 25.0.5. The live Lab junction resolves to `D:\Forge Modding\RDP-V3\runtime\RDP-V3-Lab`. The preflight found 268 active archives, no disabled archives and no duplicate declared IDs across archives. Full archive hashes, FML observations and config inventory are in `D:\Forge Modding\RDP-V3\artifacts\military-v3-overhaul-evidence\preflight\inventory.json`. The live Military is `2F17D019E52312DA42EA0A54E44944F60D05AB624253A7E439003992ABB486D6`.

Original V2 evidence covers 90 tests, strict config rejection, legacy migration and existing placement/asset records. The installed binaries now provide both owner APIs absent from the historical Lab. FTB Quests remains the pack quest UI. Better Questing is a legacy compile-only input.

## Native capabilities

| Owner | Installed evidence | Current status |
| --- | --- | --- |
| RDP Core | Lab `rdpcore-1.0.0.jar` SHA-256 `9A813DD54AE7C07301BFD2E507330F1B8023BC2D0433D2D14038D132B0333B7F` exposes `getCampaignData(World)`, `CampaignSavedData.getCampaign()`, and harvest/flood `getPhase()` / `getRevision()`, but not `PhenomenonAPI.civilizationPhases(World)`. The paired candidate API build SHA-256 `9C4FBDFF23619B71B08125C8706F1C1A2F449F21ADB8B855309647B686C23ED9` adds the snapshot method and uses harvest `phase()` / `startedAt()`. The Core dev JAR used for this source validation, SHA-256 `75DC61E1E778A8D550C20265E72D8D0E4C834586328AD19C3467EED2637FA703`, exposes Flood but no Harvest accessor. Military persists Flood-only state without fabricating a Harvest phase and preserves any legacy Harvest revision. All inspected APIs expose `IncidentCompletedEvent.getIncidentId(): UUID`. | PARTIAL. Both observed campaign accessor shapes are covered by source tests. Live phase reconciliation and physical effects remain unverified; physical effects require a verified site-specific committed mutation. |
| Recurrent Complex | Installed Volts 2.0.1.4 archive SHA-256 `6E6B4AEF94F7FD86EEBED8D4F7B5C82DABE00B77E3289EBDB1FE7AECBF237257`; loader uses case-sensitive filename stem as the default registry key. Packaged `militar.rcst` is mapped as `militar`, dimension 0, to an RDUC forward base. The template is 26x20x16, has 85 tile entities and no entities, and declares `mod:hbm`. | PARTIAL. Ownership mapping, two forward-base guard slots and parser test are configured. No live registry-size lookup, natural placement, server receipt, or restart check has been run. |
| Chunk Rewriter | `AuthoredStructureAPI.committedPlacements(World,int,int): NBTTagCompound`. Earlier matched fixture registered a single committed farmstead. | PARTIAL. Additional template mappings and acceptance replay are open. |
| Techguns CE | `techguns.entities.npcs.AttackHelicopter` plus existing Forge target and attack guard. `ItemJetpack.onPlayerTick(ItemStack, PlayerTickEvent)` is player-tick driven. Operator enrollment records exact live UUID and registry ID. | PARTIAL. Native paired-actor and restart proof open; player jetpack behavior does not prove NPC mobility. |
| CustomNPCs | Exact installed archive SHA-256 `3CCA966C65B6B6F84593813864176A518CFA47DE7F5355EC4897ADEAD5416DF9`. `EntityCustomNpc` extends `EntityNPCFlying`. `DataAI.setNavigationType(1)` sets the persisted `MovementType`; the server's `updateAI` rebuild selects `FlyingMoveHelper` and `PathNavigateFlying`. | PARTIAL. Added an operator mobility command for enrolled CustomNPCs, recording/restoring the previous navigation mode on the entity. Enrolled NPC target and damage events now require an exact active checkpoint target, an operating home site, and RDP hostility; neutral players are rejected. This is CustomNPC native flight, not Techguns Jetpack propulsion/fuel (the installed Techguns item is player-tick driven). Compile/unit validation does not establish in-world flight, combat, or save/reload behavior. |
| McHeliCE | Current Lab archive `7E5CC5864763450C956325460C273726EF82C99F6A2C925D190EAD1E3DE1C703`. `McHeliWingman.preInit` registers server-tick autonomy; `MCH_Navigation.flightControllers(WorldServer)` merges wingman and active-route state, and native `MissionNode` factories are present. | PARTIAL. Source now supports existing-aircraft enrollment with durable asset ownership and provider class/hash provenance. The native registry remains in-memory; autonomous Military dispatch, target/firing policy, restart reconciliation and survival acceptance remain unimplemented or unverified. The live site config has no verified McHeli pads, hangar inventory slots, routes or return markers. |
| WarTech Reforged | `EntityTubeArtillery`, `EntityModernVehicle`, and `TileEntityPlanningTerminal` exist in the exact archive. Installed FML ID is `wartecmod`. The configured RDUC site map declares Grad/Smerch/Uragan and radar/BUK/OSA slots; the JSON scheduler routes hostile player-site incidents and fresh hostile recon contacts to assigned assets. | PARTIAL. The older generic director/terminal dispatch path remains disabled. Source/config tests verify trigger definitions and require lifecycle-managed MLRS for evidence-triggered events; actual evidence dispatch and native firing, damage, reload, and save/reload gameplay have not been run. |
| HBM NTM CE | The exact `NBTControlPacket$Handler` calls `ForgeHooks.onRightClickBlock` and checks cancellation immediately before `IControlReceiver.receiveControl`. | PARTIAL. Military's Forge hook covers that cancellation boundary in bytecode. Actual machine actions, transfers and capabilities still need gameplay acceptance. |
| SCP Controller | `com.w9setlay.scp001controller.SCPEncounterService` has the historical spawn/rollback surface. | DISABLED pending idempotent owner request and durable receipt. |
| SRP | Installed `srparasites` 1.10.7. | DISABLED for V3 COTH consequences pending an owner observation. |
| GameStages / FTB Quests | `GameStageHelper.hasStage(EntityPlayer,String)` and `addStage(EntityPlayer,String)`; the installed FTB `gamestage` task checks the existing stage and reacts to stage add/remove events. | PARTIAL. RDUC site-inspection completion grants its existing `rpuc`-named stage after the Military snapshot commits; the FTB mirror has no rewards. Other mission families and runtime acceptance are open. |

The external evidence directory contains the raw `javap -public -s` captures. Archive metadata and public symbols establish what is present. Runtime gameplay status requires a real server action, negative control and persisted result.

The current Java 8 `test reobfJar` source validation completed with 131 tests, 0 failures, and 0 errors using the Core dev JAR above. The reobfuscated output SHA-256 is `0EA9585976C15402919659A81B22E91F647FBF71D8278B82430BA51D97156B32`. Cross-site Techguns reports now require matching links, powered anchors, both actors inside their local radio coverage, and the anchors inside the smaller configured radio range. This is unit-tested but not runtime-validated. The output has not been installed in the Lab; no disposable-world or live-server acceptance is implied by this build.

The November 18 flight-dispatch candidate was built with Gradle 4.10.3 on JDK 17 using the pinned Core development API. `test reobfJar` passed 133 tests with 0 failures, errors, or skips; the candidate SHA-256 is `CDA860FD37A89ACB0A15E537919654ABC32951AA413EF9415D01318234EC8EBC`. It is staged only in the save-free `RDP-V3-Lab-Disposable` clone, whose existing Military JAR was backed up before replacement. The live Lab remains on the prior JAR while its game process is open. No world was loaded; flight behavior and Lost Cities generation remain runtime-unverified.

## Territory claim implementation update

The current source adds a separate `rdp_military_core_territory` world-data registry, capped at 16,384 site/chunk claims. A claim is created or transferred only from a persisted checkpoint handover receipt after the challenger owns the registered site; reconciliation replays that receipt after the checkpoint dimension loads. The footprint includes every chunk intersecting the registered site bounds (up to the existing 1,024-chunk site limit). Reconciliation upgrades a prior objective-chunk-only record in place. Exact site bounds and explicit block claims retain lookup priority, and a chunk containing different site owners resolves as ambiguous rather than arbitrarily selecting one. Administrative site-owner edits do not change chunk territory; a later verified capture is required.

Focused source tests cover rejection before capture, capture ownership, full-footprint and idempotent replay, NBT save/reload, objective-chunk-only legacy reconciliation, rejection of administrative transfer as capture evidence, and conflicting owners sharing one chunk. These tests establish the data contract only; no client/server world, natural RC placement, multiplayer, or active Lab integration test has been run for this change.

## Player escalation implementation update

The V3 profile supports configurable reputation penalties for verified access incidents and ordered WATCH/HOSTILE/WAR thresholds. Ordinary block breaks are not canceled. Tile/network interactions are restricted only while a site is operating and has a loaded, active, verified actor inside its registered bounds; denied placement and protected-tile actions can produce `RESTRICTED_ACCESS` incidents. Server-tick entry and successful player harvesting inside a registered site produce deduplicated `UNAUTHORIZED_ENTRY` and `UNAUTHORIZED_EXTRACTION` incidents when the player lacks allied faction authority or the applicable action grant, or has low standing. Entry tracking and deferred incident writes are bounded; incidents retain site, position, owner faction, player, action, tick and policy revision. Service outages, fake players, ordinary presence in a site already entered, and unrelated damage/strike signals are not treated as evidence. Dedupe keys include player, site, incident kind/action and cooldown window; a profile edit does not permit replaying the same incident within that window. `/faction ai escalation` exposes standing, derived stage, and up to 16 receipts to operators. Unit tests cover the access policy, extraction persistence/deduplication, capture footprint, and legacy objective-chunk reconciliation; no runtime world test has been run for these changes.

The stage is informational only: it does not change faction relations, start a campaign, or authorize force. Source tests cover action/player isolation, replay (including across a profile revision change), persistence and position validation, no penalty for non-permission denials, policy opt-out, and threshold boundaries. The entry adapter uses server-side player ticks, checks owner/allied faction/explicit `ENTER_SITE` grants/operator authority, queues bounded durable observations, and cleans up on logout and server shutdown. The writer acknowledgment is published on the server tick; the persisted mutation rechecks the site's current dimension, owner, bounds, and operating state. Gradle 4.10.3 `test reobfJar` passed 136 tests with 0 failures, errors, or skips. The uninstalled candidate at `build/libs/rdp-military-core-1.0.0.jar` has SHA-256 `4AB0A01A4D3C7B66A44BB6E42135A2CBDCCA79884BF12B6E4A39CA0A807AB604`. These results establish compilation and source-level/data tests only, not actual Forge event behavior in a running world; repeated-incident response and remaining approved trigger types still need implementation and runtime validation.

## Finite strategic resource account slice

`MilitaryResourceData` adds a separate versioned overworld `WorldSavedData` ledger. Optional `abstractResources` entries on a Recurrent Complex site mapping can provision finite reserves, bounded storage, and a configured extraction rate. Server-END ticks advance these accounts from persisted site ownership/condition without loading the site's chunks. Unavailable sites and full/exhausted accounts pause without banking offline time. Site-to-site transfers require matching faction and dimension, an available account at each site, sufficient source stock and destination capacity; transfer and consumption receipts are persisted and idempotent. The ledger is capped at 4,096 accounts and 16,384 transactions and rejects unreadable or conflicting state.

No current Recurrent Complex mapping configures an `abstractResources` account, so this code does not currently produce resources for any faction. These units are intentionally abstract: they are not HBM fluids/items, native machines, power, or proof of oil extraction. The exact installed HBM fluid/source-to-account transaction remains unverified, and the ledger does not yet fund campaigns or manufacturing.

Follow-up bytecode inspection of the installed `NTM-CE-1.12.2-2.6.1.0.jar` (SHA-256 `43B0A3F71E58CCA548D3FF1AA01FAF45AD2EAA5477ADFCAA9D161300B589266D`) narrows that blocker. The native oil well owns a 64,000-unit `Fluids.OIL` tank and exposes Forge's fluid-handler capability through HBM's wrapper. Its finite `ModBlocks.ore_oil` path adds the configured oil-per-deposit amount, produces gas, and can replace the source block with `ModBlocks.ore_oil_empty` according to its configured drain chance. `Fluids.OIL` has the internal name `OIL`; HBM derives its Forge fluid name as lowercase `oil` unless overridden. The separate bedrock-oil block/generator exists, but its source and extraction semantics are not interchangeable with the finite `ore_oil` path. No runtime registry-resolution or transaction test has been run. A crash-safe bridge from an external fluid drain to the separate faction ledger is still unresolved, so this evidence does not enable any current resource account or assert infinite/finite behavior for the bedrock source.

The changed ledger, runtime integration, site parser, and two focused test classes first passed standalone Java 8 compilation and 19 focused JUnit tests. The full source gate then passed `gradlew.bat test reobfJar --no-daemon` with **171 tests, 0 failures, 0 errors, 0 skips** using Gradle 4.10.3 and Temurin 17.0.20.101. Compile-only inputs were the RDP Core development API JAR (SHA-256 `58A16842F8511A53BE36615D75096C78157D61FBE5A2C55D9A7EA7F5FABE7BA0`), the exact Lab CustomNPCs archive, the archived BetterQuesting 4.3.2 compile API, and the exact installed Techguns, McHeli, GameStages, WarTech, and HBM archives. The reobfuscated candidate is `build/libs/rdp-military-core-1.0.0.jar`, SHA-256 `45F39484F1FD12202802D60AFE3268273609FEE3B40053057F8FA4A6BB1D61A7`. It was subsequently installed in the current Lab after backing up the prior JAR; see the active configuration integration below. Compilation and tests do not establish Forge runtime behavior. No Minecraft world/runtime test was run.

## Current Lab configuration integration

The active `config/rdp-military-core/v3/profile.json` now matches the balanced escalation settings: access incidents enabled, penalty −5, WATCH/HOSTILE/WAR thresholds −20/−50/−80. Native site defense remains enabled and nuclear escalation remains disabled. The enabled WarTech event files remain limited to the configured Grad player-incident response and Smerch/Uragan hostile-recon MLRS responses. The legacy phase-triggered static-coordinate air-defense event remains disabled; the RDUC air-defense configuration is instead the three site-managed radar/interceptor pads on `basemilitar`. The site map also configures RDUC guards at its forward base and airfield and two Chaos guards at its factory, using the existing bounded guard routine. These are local site garrisons, not a mobile frontline planner. Their placement, loaded-world authorization, and actual WarTech engagement have not been runtime-tested. Other drone/missile/phase definitions remain disabled.

The FTB Quests repair mirror is integrated as chapter `4d70636f`, quest `8f6c2a41`, indexed alongside the existing chapters. It only mirrors the `rdp.military.mission.rpuc_facility_repair` GameStage and has no rewards. The installed FTB Quests archive contains its GameStages task integration. No client/server quest screen or mission-completion flow was exercised.

The current Military Core V2 loader reads overrides from `config/rdp-military-core/v2`; that directory is absent, so packaged, validated V2 defaults are used. Root-level legacy JSON catalogs under `config/rdp-military-core/` are not inputs to this loader; their faction ownership fields were aligned to canonical RDUC for consistency. The active event directory and V3 profile/site mapping are separate runtime inputs. Packaged V2 defaults are assembled from `docs/rdp-military-core-v2/config/rdp-military-core`.

The RDUC identity and garrison update passed `gradlew.bat test reobfJar --no-daemon` with **173 tests, 0 failures, 0 errors, 0 skips** using the verified Lab APIs. All 62 active, source, and packaged configuration JSON files parse. The rebuilt candidate SHA-256 `E7E2EBFF5FCC33ECF324812526B0ED6AB875C6A3CF4C03853804CF22B84CF3A0` is installed as `mods/rdp-military-core-1.0.0.jar`; the prior JAR (`45F39484F1FD12202802D60AFE3268273609FEE3B40053057F8FA4A6BB1D61A7`) is retained at the session rollback backup. No Minecraft world was opened or modified; in-world spawn locations, local guard behavior, event firing, and runtime config reload/startup remain unverified.

## 2026-11-22 repository refresh

A new source/build refresh was run from branch
`codex/rdp-military-core-v3-war-cooperation` with JDK 17.0.20.101 and the
exact installed API JAR properties. The command was
`gradlew.bat test build --no-daemon --max-workers=1`.

- Result: **BUILD SUCCESSFUL**
- JUnit: **178 tests, 0 failures, 0 errors, 0 skipped**
- Reobfuscated JAR:
  `build/libs/rdp-military-core-1.0.0.jar`
- JAR SHA-256:
  `5323C7EE47421731B295E40730312423F55A1FBAAF71FF7E6783C6E869FAEAE8`
- JAR size: 765,848 bytes

This refresh establishes source compilation and unit-test behavior only. It
does not establish dedicated-server startup, live Minecraft placement,
multiplayer, native McHeli/WarTech/HBM firing, SRP/SCP catastrophe behavior,
30-minute stress, or live save/reload acceptance.

Use [UP_TO_DATE_MILITARY_BASELINE_AUDIT.md](UP_TO_DATE_MILITARY_BASELINE_AUDIT.md)
for the consolidated status matrix and
[COMPLETE_WAR_POLITICS_MILITARY_EXECUTION_PROMPT.md](COMPLETE_WAR_POLITICS_MILITARY_EXECUTION_PROMPT.md)
for the complete implementation sequence.

## Layered air defense candidate, 2026-12-09

Status is PARTIAL. The active RDP V3 Lab has not received this candidate.

Java 8 is Temurin 1.8.0_502. Military Core targets Forge 14.23.5.2847. FullPack test and reobfuscation verification passed with 268 tests and zero failures or errors. The final build log contains zero mixin target warnings. The candidate SHA-256 is AED4104D938B2AF16350D244C118ABC1711098644418159385333425690DF3FA.

The coreOnly baseline initially failed because WarDirector imported excluded runtime code and NativeActorProviders imported the integrated WarTech provider. The profile now excludes WarDirector and shares the WarTech hash constant through the model-compatible actor provider. Java 8 coreOnly tests pass and reobfJar is deliberately skipped.

Implemented source paths cover shared site and territorial airspace admission, overlapping foreign-claim vetoes, live registered remote sensor links, cross-faction HBM reservation exclusion, managed HBM turret control and GUI access, live explicitly enrolled air_defense_crew checks, and saved receipts for existing RDP wingman sorties. Crew bindings persist the site, owning faction, native faction and native role. Existing managed defenses enter HOLD until an eligible crew has been explicitly enrolled. Save reconciliation preserves confirmed FPV releases and caps restored ammunition at the lower saved or native amount.

McHeliCE source now accepts RadarInvisible in aircraft TXT and YAML definitions, defaults it to false, excludes those aircraft from advanced server radar acquisition and emitter handoff, and denies retained PPI locks. Its new provider artifact has not been built or consumed by Military Core. The installed provider remains the dependency for the passing Military Core build.

Exact executed Military Core commands are recorded below. The fullPack argument file contains all installed dependency paths and the existing MCP-remapped RDP Core test dependency.

```powershell
$env:JAVA_HOME = 'D:/Forge Modding/jdk-1.8.0'
./gradlew.bat --offline -PrdpBuildProfile=coreOnly test reobfJar
$argsList = Get-Content .gradle/layered-air-defense/fullpack-arguments.txt
./gradlew.bat @argsList
```

Build receipts are .gradle/layered-air-defense/core-final.log and fullpack-final.log. Raw javap signatures, bytecode and the platform route index are in the same directory. The signature ledger is docs/V3_NATIVE_API_EVIDENCE.md. The WorldSavedData, territorial overlap and managed-access regression tests pass. This test evidence does not establish native sortie flight or two-player access acceptance.

A copied full-pack startup fixture is under build/release-evidence/layered-air-defense-runtime. Its exact launch arguments are .gradle/layered-air-defense/runtime.args and its process output is runtime-out.log and runtime-err.log in that directory. The copied pack successfully loaded 279 mods at 12:15:18 local time, with no MixinApplyError or injection failure in the captured log. The client closed normally at 12:16:13. Gameplay acceptance remains pending.

McHeliCE build attempts and their exact failures are retained under McHeliCE-master/build/layered-air-defense-build-*.log. Recovery used a temporary build-local Gradle init script to select installed Temurin Java 8, fetch Kotlin library artifacts from Maven Central, and point RFG at build-local copies of verified Minecraft 1.12.2 SRG, exception and formatter inputs. The initial missing-toolchain and mapping-input failures were resolved. The latest attempt reached Minecraft decompilation and failed committing a 3072 MiB worker heap while the copied game was running. No provider replacement or Lab promotion occurred.

Outstanding implementation and acceptance cover native CAP interceptor drone missions, all per-platform altitude/speed envelopes, radar-invisible visual authorization and cross-provider integration, ground-unit turret placement with resource settlement and claim-only deployment identities, complete crew and machine-gun runtime checks, Geran-2/Geran-5 swarms and missile saturation, player aircraft and infantry-group protection, two real player access sessions, save/world-restart sortie fixtures, and final Lab installation. The rduc_balistic_interceptor_01 complex and exact launch-pad behavior still require an end-to-end fixture.

The copied runtime used Cleanroom 0.6.12-alpha, FML 14.23.5.2864 and OpenJDK 25.0.4.1, as recorded in its latest.log. This startup receipt covers the Military Core candidate with the installed McHeliCE provider. It does not cover the new McHeliCE aircraft setting. Subsequent sequential provider-build recovery completed vanilla decompilation and cleanup. The next failure was applyJST because net.neoforged.jst:jst-cli-bundle:1.0.67 could not be downloaded from Maven Central, with Java reporting Network is unreachable. Logs are McHeliCE-master/build/layered-air-defense-build-transformer.log and layered-air-defense-build-ipv4.log. Three aircraft-definition parser regression tests have been added in McHeliCE but remain unexecuted until that provider build reaches test execution.

## Ground deployment continuation 2026-12-09

This continuation supersedes the earlier source and build status. The candidate remains PARTIAL and awaits full gameplay acceptance and Lab promotion.

The user selected a native carried turret item, with native ammunition and power supplied separately. The initial portable model is HBM Sentry. GroundTurretDeployment accepts enrolled WarTech garrison NPCs, verified CustomNPCs and verified Techguns actors with linked TGSpawnerNPCData. A unit must be grounded, within four blocks and in the placement chunk. Ownership, loaded placement, foreign claims and live local crew are checked before placement. The native held-item setter/getter confirms the debit. Per-operation unit receipts and WorldSavedData preserve retry identities. Completed operations retain their IDs and do not recreate destroyed turrets. Claim-only deployments retain faction ownership and receive the same server interaction, GUI, container and control checks.

The command requires level 4. Player issuers also require owning-faction membership and the unit's dimension. Reuse the operation UUID when retrying.

```text
/faction turret deploy <unit UUID or selector> <x> <y> <z> <operation UUID>
/faction ai enroll <local-entity> <faction> <site> air_defense_crew
```

Java 8 coreOnly test/reobfJar passes with the deliberate packaging skip. FullPack test/reobfJar passes with 270 tests and 0 failures/errors. Current Military Core SHA-256 is AFC401F7C47B04337C786EC24663720C66142D3314B81F0119C3202B7952A6C6. Receipts are .gradle/layered-air-defense/deployment-core.log and deployment-fullpack.log. The fullPack dependency arguments are fullpack-candidate-arguments.txt in that directory. TurretDeploymentDataTest covers committed replay, conflicting identities, copy isolation and invalid reload preservation.

McHeliCE now passes 56 tests and packaging. Its Java 8 artifact SHA-256 is CB363DF5F6DFBBB83BFD85519212B69C56C75C78C1EF4F5F66151EC82C98D50D, with class major version 52 verified by javap. Military Core consumes the rebuilt API and pins this exact runtime artifact. WarTech long-range engagement denies radar-invisible aircraft. Tier-one mobile defense requires a current crew visual observation within 64 blocks, and guidance rechecks crew and contact authority. The YAML unit test exercises the javap-verified mapper, with full aircraft loading reserved for Forge acceptance.

The earlier 279-mod startup receipt used Military Core AED4104D938B2AF16350D244C118ABC1711098644418159385333425690DF3FA and the installed McHeliCE provider. It does not establish startup or gameplay acceptance of this newer pair. Remaining work includes native CAP interceptor-drone missions, the complete target/envelope and saturation fixtures, all-three-provider deployment fixtures, real player GUI/packet sessions, restart fixtures, complete crew-loss behavior and final Lab installation. The active Lab has not received these artifacts.

## Completeness review 2026-12-09, continuation

Overall acceptance is FAIL / INCOMPLETE. This review supersedes earlier candidate hashes and distinguishes passing builds from missing native acceptance.

| Definition-of-done criterion | Verified receipt | Remaining acceptance |
| --- | --- | --- |
| 1. Builds and native linkage | Java 8 fullPack test/reobfJar passed, 270 tests, zero failures/errors. Latest log is `.gradle/layered-air-defense/completeness-fullpack.log`. CoreOnly last passed with its agreed model-only packaging skip. McHeliCE passed 56 tests and packaging. | Exact Forge 14.23.5.2847 runtime fixture remains outstanding. The copied Lab uses Cleanroom 0.6.12-alpha / FML 14.23.5.2864 / Java 25. Zero-target-warning gate FAILS on two compatibility-mod targets listed below. |
| 2. Spatial authority | Territorial overlap policy JUnit cases pass. Shared site/claim admission and live network-link checks are implemented. | Native site-only/claim-only/foreign/outside/link-loss and moving-boundary interception fixtures remain outstanding. |
| 3. Target coverage and reservations | Provider signatures, route index and candidate stealth field are recorded. Native stealth acquisition filtering and crew visual checks compile. | Complete per-platform envelopes and all target-class, Geran swarm, mixed-group, player-aircraft and both-order/same-tick exactly-one-launch/debit fixtures remain outstanding. The exact rduc_balistic_interceptor_01 pad fixture is outstanding. |
| 4. Durable interceptor drones | WorldSavedData receipt tests pass. This continuation fixed a restore guard that incorrectly rejected autonomous FPVs merely because they are UAVs. | Native CAP AA mission support is not implemented. Native release, finite-ammo and full save/stop/restart/reload reconciliation remain unaccepted. Existing STRIKE regression flight remains outstanding. |
| 5. Deployment and access | Native-item Sentry deployment, persistent operation identities and server access guards compile. Saved-data and fail-closed access tests pass. This continuation fixed claim-only classification when a request UUID equals a registered site UUID. | All three physical ground-actor deployments, hostile/friendly behavior, interrupted retry, two-player GUI/open-container/packet/receiver mutations and successful member controls remain outstanding. Portable model currently covers Sentry only. |
| 6. Crew | Explicit native faction/role bindings, life/incapacitation checks and HOLD/fire guards are implemented. | Both-provider local/linked crew, machine-gun operations, loss/compromise/link-loss and recovery fixtures remain outstanding. Local visual/mobile-crew radius is currently 64 blocks. |
| 7. Audit | Signature evidence and all three required audit documents have been updated. Commands and raw logs are retained locally. | Complete native pass receipts are absent, so this gate cannot be signed off. |
| 8. Lab integration | Active Lab unchanged. Disposable copy isolated under build/release-evidence/layered-air-defense-runtime. | Backup, exact accepted-artifact installation, installed hashes, boot and representative managed-site operation remain gated on the preceding acceptance. |

The disposable candidate pair Military Core DF05DFD38F0E105A599A57C864F1112E3BD3147B5ED99B339DBCD939E4A3B222 and McHeliCE CB363DF5F6DFBBB83BFD85519212B69C56C75C78C1EF4F5F66151EC82C98D50D successfully loaded 279 mods at 17:10:37 local time. The owned client closed normally with exit code 0. Receipt: `.gradle/layered-air-defense/startup-candidate-df05.log`, monitored stdout/stderr and `runtime-monitored.exit`. This is a startup-only receipt.

Full startup inspection found two missing-target warnings: Celeritas Extra adaptive_sync.MixinDisplay targets org.lwjgl.opengl.Display, and Fugue customnpcs.ScriptPlayerEventHandlerMixin targets noppes.npcs.ScriptPlayerEventHandler. Neither is a Military Core mixin, but the requested pack-wide zero-target-warning gate is not satisfied. No MixinApplyError, InvalidMixin or InjectionError match was found in that captured startup log. Native target classes not loaded during startup still require gameplay fixtures.

The latest reobfuscated Military Core after the two continuation fixes is A8FF9B94730DBF1DDAA897A9B10CB1B8312AF248B089F1BDEC5265DD6F860746. It passed the fullPack build and has not yet received the startup receipt of the earlier DF05 candidate. Do not reuse that earlier hash's receipt as acceptance of this artifact.

CoreOnly was rerun after the continuation fixes and passed 93 tests, zero failures/errors, with jar/reobfJar deliberately skipped. Receipt .gradle/layered-air-defense/completeness-core.log. The disposable DF05 client shut down at 17:11:20 and exited 0. The complete archived startup log includes shutdown. The subsequent native-envelope inspection is recorded in V3_NATIVE_API_EVIDENCE.md and does not sign off the outstanding platform fixtures or CAP implementation.

### Native CAP implementation and fixture continuation — 2026-12-10

Status remains PARTIAL pending runtime receipts. Added verified AH-6X CAP duty,
finite native Stinger release, per-UUID drone reservations shared with managed
WarTech/HBM launch admission, and retained-guidance crew/airspace checks. The
existing sortie store restores CAP identity and conservatively merges accepted
release counts and ammunition. Added a configuration boundary test (0/7 rounds,
wrong model, occupied seat and missing station are rejected).

Java 8 fullPack `test reobfJar` passed 271 tests, zero failures/errors. Receipt:
`.gradle/layered-air-defense/cap-fixture-build.log` (the later independent fixture
compile failed there and was fixed; do not treat that entire command as PASS).
The subsequent `reobfAirDefenseFixtureJar` passed in
`.gradle/layered-air-defense/cap-fixture-build-retry.log`.

The disposable native runtime is testing Military Core
`C2E8F202A8585F90C6A5F9F0A092E8BB2CE0695DE3844B8EBEAB814F5D667BE7`,
fixture `B132BDBC14D28A4E7584B971BF4231967EF62892DA4CD4D3DEC6800918D49D8F`,
and the unchanged pinned McHeliCE CB363DF5 candidate. Its exact launch arguments
are `.gradle/layered-air-defense/runtime-cap.args`; full stdout/stderr are
`cap-runtime-out.log` and `cap-runtime-err.log` in that directory. The active Lab
is unchanged. New source edits after this runtime candidate add managed HBM
neutral/outside-airspace rejection and broader aircraft collateral checks; they
require a new build and runtime receipt before promotion.

## Verification of unfinished air defense — 2026-12-10

Overall acceptance remains INCOMPLETE. This review supersedes older assertions that CAP has no native release receipt, and older build counts and artifact hashes.

The Java 8 fullPack rerun supplied RDP_MILITARY_RC_CONFIG pointing at the active Lab v3/recurrent-complex-sites.json. It executed all 272 tests with zero skips, one failure and zero errors. RcSiteConfigTest.activeInstanceSiteOverrideParsesWhenPathIsProvided rejects rows 20 (vijilancia) and 22 (escola): LINKED autonomy lacks the required defense/radio-link configuration. The rows have report links but no defense definition. Do not conceal this by omitting the environment variable. Receipt: .gradle/layered-air-defense/verification-fullpack.log and verification-fullpack-test-results. The command exited 1 before reobfJar. The previous candidate's successful reobfuscation remains recorded in headless-cap-fixture-build-checked.log (272 tests, one optional skip).

Native CAP fixture server-cap-5 PASSED on Java 1.8.0_502 / Forge 14.23.5.2847. It observed a real native AA missile, finite ammunition debit, per-target drone reservation, crew-loss acquisition HOLD and retained-guidance denial. Site UUID cbe2da13-473c-39af-bf26-b4381950560e; aircraft UUID 934bd14d-0423-42b9-8dfd-4e1ee37ceefe. The world was saved and the server exited normally (0). Complete receipt: .gradle/layered-air-defense/server-cap-5.log. This verifies those assertions only, not impact/destruction, full ammunition exhaustion, every target class or provider reservation contention.

Exact tested production Military Core SHA-256 CD4EE70BE4E5F9043C9EE7183FE4616FF020F4EEAFFEF32DB120C6511ECF0B99; McHeliCE CB363DF5F6DFBBB83BFD85519212B69C56C75C78C1EF4F5F66151EC82C98D50D; separate fixture 2163C5681B880096C0977947291DA93BF94AF0F207C25A0599F1DE0FA5F79BEC. Fixture build receipt headless-active-fixture-build.log. The fixture is not included in the production artifact. Forced chunks are fixture-only: the earlier empty-server run stopped aircraft physics and failed the timeout. The copied 279-mod client exhausted memory; its process exit 0 does not establish success.

A separate process restart uses the same disposable Server-04 world and -Drdp.airDefense.fixtureResume=true. Its result must be recorded independently. No active Lab artifact installation has been performed.

Remaining release gates: complete site/claim/foreign-boundary/network fixtures; legacy Tor/Pantsir/S400-radar native management; all target classes and native altitude/speed boundaries; mixed and saturated contacts; both provider reservation orders and same-tick debit; actual sortie restart, replay boundaries and STRIKE regression; three native deployer providers and interrupted item debit; two connected player sessions at block/GUI/container/packet/receiver boundaries; both crew providers, linked authorization, machine-gun operation and recovery; warning-free copied full-pack startup; final backed-up Lab installation. Managed turret access currently checks world/server thread and faction capability, but canonical connected-player identity and fake-player rejection are not explicitly enforced in permitsControl. These are unfinished implementation/verification work, not accepted capabilities.

CoreOnly verification rerun PASSED: 93 tests, zero failures/errors/skips; model-only jar/reobfJar skipped by contract. Receipt verification-core.log. The failed active-Lab configuration input SHA-256 is 47682DD760F0B3BBD304800D1F4FB6CDA49BC5BFB8506E6AA72BF3215964FD02.

Restart attempt server-cap-6 failed in fixture code with NoSuchMethodError: AirSortieData.writeToNBT, before reconciliation assertions. Its exit 0 is not acceptance. Receipt server-cap-6-resume.log. The separate fixture now invokes the inherited WorldSavedData method explicitly; javap of the reobfuscated fixture confirms WorldSavedData.func_189551_b(NBTTagCompound)NBTTagCompound. Fixture rebuild PASSED in verification-resume-fixture-build.log; SHA-256 D5F689A0A7C64450280D386FDFC535AEE172AE35ECB4E3EAADB4F647AF6D562A. Production Military Core and McHeliCE are unchanged. The next restart attempt is server-cap-7.

Restart verification server-cap-7 PASSED. Same aircraft UUID 934bd14d-0423-42b9-8dfd-4e1ee37ceefe and stable sortie UUID survived a real process restart. Native CAP registry reconstruction succeeded; repeated reconciliation retained the same entry; accepted releases remained 1 and ammunition 5, with no gain/replay. Removed target was denied. One persisted site sortie was asserted. The server saved and exited normally (0). Receipt .gradle/layered-air-defense/server-cap-7-resume.log. This closes this CAP restart scenario only; interruption at debit boundaries, unloaded/destroyed aircraft cases, full exhaustion and existing FPV STRIKE regression remain unaccepted. All other unfinished gates listed above remain open.

## Aircraft combat-policy follow-up — 2026-12-10

Source policy now blocks AIR_PATROL and TRANSPORT gunner engagement, requires
known hostile affiliation for supported provider-aircraft targets, and
requires a hostile aircraft owner (plus a hostile player operator, when
present) for CAP. Unknown, allied, and civilian aircraft fail closed. Focused
Java 8 fullPack tests passed: `RegisteredSitesCombatPolicyTest` 9 tests and
`RcSiteConfigTest` 42 tests (one skipped), with zero failures/errors. The
compile used the pinned McHeli source API CB363; using the installed
interception-pin archive 542EA failed compilation because it lacks
`MCH_AircraftInfo.radarInvisible`. This is a provider/API mismatch, not a
runtime test result. The active-override parsing test was skipped because
`RDP_MILITARY_RC_CONFIG` was unset; the previously recorded active-Lab config
failure on LINKED rows `vijilancia` and `escola` remains unresolved.

The active 542EA archive does not satisfy the FPV provider predicate, and the
active site config has no INTERCEPTOR slot. The A-10 `rduc_close_air_support`
slot is configured as AIR_PATROL; no dedicated close-support mission or
guided-bomb behavior is verified. Existing native CAP receipts are positive
path only and predate these policy changes. Friendly-aircraft rejection,
reconnaissance gunner suppression, strike impact/damage, and player-operated
aircraft defense remain NOT RUN. No Minecraft startup, active-lab change, or
promotion was performed.

## Event configuration repair — 2026-12-10

The crash-triggering Lab action `lab-rduc-m1a2-patrol-action` was enabled
despite `SITE_PATROL` being linked-only; it is now disabled as a standalone
definition, while the enabled war-front template still references it. The
Lab war-front transport step was missing its required squad and had no path
from the patrol step; it now uses the configured `rduc_ground_troops` squad
and follows successful patrol completion. The Lab chaos-transport step's
missing `rduc_pickup` reference was corrected to the same configured squad.

Disabled `rdp-rduc-evacuation-relocation` in source and Lab configuration:
the configured transport carries registered squad members, not civilian
residents, and no evacuation squad/provider is configured. This avoids
claiming civilian relocation until native passenger support is implemented.
The source and exact Lab event catalogs both passed Java 8
`WarFrontTemplateTest` and `JsonEventSchedulerTest` (12 tests each, no
failures/skips). All 41 Lab event JSON files parsed, and enabled transport
steps resolved to configured squads. The installed Lab JAR was not replaced;
no game startup or world test was run.

## RDUC troop-escort event rebuild - 2026-12-10

The temporary disabled state above is superseded by the user's selected
escort-only behavior. The source and active-Lab
`rdp-rduc-evacuation-relocation` templates are enabled for civilian-contact
response, with the transport step renamed `troop-escort`. It selects the
configured `rduc_ground_troops` squad and requires at least one passenger.
This transports registered faction squad members only; it does not move
civilians. The stable template ID is retained for cooldown/journal
compatibility. The referenced Kurganets transport action remains linked-only
and disabled as a standalone scheduled event.

Both catalogs passed Java 8 fullPack `WarFrontTemplateTest` and
`JsonEventSchedulerTest`: 12 tests each, zero failures/errors/skips. Static
validation parsed all 41 JSON files in both catalogs and confirmed the
escort-event settings. Source and Lab event hashes match:
`59572EEF654B2C30648BD717C83F0139DB73F54F8E1080639D500F9B839C1A8B`.
`git diff --check` passed in both worktrees. No JAR build/install, Minecraft
startup, world access, or in-game behavior test was performed.
