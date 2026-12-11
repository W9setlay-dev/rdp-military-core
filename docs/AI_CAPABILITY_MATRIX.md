# Military Core V3 AI Director capability audit

The inspected Prism instance resolves to `D:\Forge Modding\RDP-V3\runtime\RDP-V3-Lab`. The inventory found 268 active JARs and zero duplicate declared mod IDs. Prism selects Forge 14.23.5.2859 and Temurin 8u492. Its game log records Cleanroom 0.6.12-alpha, Forge API 14.23.5.2864 and Azul Java 25.0.5. The build uses Temurin 8u502, Gradle 4.10.3, ForgeGradle 2.3, Forge 14.23.5.2847 and stable_39.

The inventory, `javap -p -s -c` captures and server logs are in `D:\Forge Modding\RDP-V3\artifacts\military-v3-ai-director-evidence`. The hashes below are from the physical Lab. Dedicated gameplay used Forge 2859 with the exact Techguns and CustomNPCs archives in a reduced profile.

| Provider | SHA-256 | Inspected boundary and result |
| --- | --- | --- |
| Forge universal 2859 | `BD8314729D787E35164476D75AFB337AFB9783917E4F6FA1F77F049ADBA22F2D` | Check the registered entity against the live UUID map after join. The director gates membership publication and movement on actual world presence. The same-class negative control remained unregistered. Forced-spawn and cross-dimension acceptance are open. |
| Cleanroom 0.6.12-alpha | `48043F4EA69605EC9B1250B9BD01106B07023B78614BAC734A8A296E690E7893` | Target client runtime. Full-profile server and player acceptance are separate from reduced Forge results. |
| Cleanroom Relauncher 1.3.0 | `830895121F41C5C0B0D7B5E070FB70E858253975489678CAEAA562AA68E76E97` | Supplies the relaunch boundary. |
| Techguns 2.2.0.1 | `3A635790470150D5E13F79F71371A027C6C9ED1DC308847B8408036F5FABDAAD` | `techguns.entities.npcs.ArmySoldier` registered as `techguns:armysoldier`. `GenericNPC` registers native wander and combat tasks through `EntityAITasks.func_75776_a(ILnet/minecraft/entity/ai/EntityAIBase;)V`. The director uses idle native navigation for an explicitly enrolled actor. The fixture observed arrival and a shift change. A second ArmySoldier UUID had no enrollment. `ItemJetpack.onPlayerTick(ItemStack, PlayerTickEvent)` is player-tick driven; this does not establish NPC jetpack control. |
| CustomNPCs Unofficial 4.431 snapshot | `3CCA966C65B6B6F84593813864176A518CFA47DE7F5355EC4897ADEAD5416DF9` | `EntityCustomNpc` is a verified `EntityNPCFlying`. `DataAI.setNavigationType(1)` selects native flying navigation; the server's `updateAI` task rebuild installs `FlyingMoveHelper` and `PathNavigateFlying`. `MovementType` is serialized by CustomNPCs. Military now exposes `/faction ai mobility <uuid> status|jetpack|native` for enrolled actors; the reversible preference and prior navigation value are stored on the NPC. Enrolled CustomNPC targets and direct attacks require an exact current checkpoint-assigned target, an operating home site, and RDP hostility; neutral players are rejected. This is native CustomNPC flight, not Techguns Jetpack propulsion or fuel use: installed `ItemJetpack.onPlayerTick` is player-driven. Source/API evidence is verified; dedicated runtime flight, combat, and save/reload acceptance remain open. |
| McHeliCE 1.5.1 | Standard vehicle pin `7E5CC5864763450C956325460C273726EF82C99F6A2C925D190EAD1E3DE1C703`; FPV/Wingman pin `EAA3BE682F1FD2961709EDF87CC239BBA05A031B04E55FFDB65139826EC91CAB`; interception pin `542EA20D11639FD05FDDA23DB260E97E71910F0C2936DCCD060C8FD9DD1D58AC`; radar-invisible pin `CB363DF5F6DFBBB83BFD85519212B69C56C75C78C1EF4F5F66151EC82C98D50D` | The active lab's `542EA20D...` archive is explicitly allowlisted. Its `MCP_ItemPlane`, `MCH_EntityPlane`, `TaxiRouteRegistry`, `MarkerRegistry`, and `WingmanEntry` class bytes match the compile API archive. AIR_PATROL now accepts crewed plane items through native Wingman RECON orders, but fixed-wing deployment requires a registered PARKING marker, paired RUNWAY_A/RUNWAY_B markers, and a complete loaded TaxiRoute; the current `basemilitar.rcst` has only one HELIPAD at local `[16,0,56]`, so unsupported slots are fail-closed. Native UAVs such as `mcheli:mq-9` remain outside AIR_PATROL. Patrols do not autonomously fire; runtime takeoff, landing, combat, and save/reload behavior remain NOT RUN. |
| WarTech Reforged 2.0.0 | `6BBE1A31BB3EFCE6AF35E4501E38C4CBAD31CF137F70EF0173950658BECDA4E0` | Existing lifecycle-managed Grad/Smerch/Uragan and guarded defense hooks remain provider-owned. The AFA source now also has a manual-only, finite Iskander operation for loaded hostile registered sites: it checks `MissileChunkLoader.hasCapacity`, spawns `LegacyEntityTypes$IskanderMissile`, and records native impact observation from `EntityWarTechMissile.moveToWithImpact(DDD)Z`. WarTech owns the bounded forced-chunk-ticket window; Military Core does not create tickets, and autonomous launches remain disabled. `EntityWarTechBase.tryRepairDefense(EntityPlayer,ItemStack)Z` is gated for managed site assets and records successful native health increases. Site autonomy requires loaded sites and powered matching radio anchors. API/hash and configuration are statically verified; launch flight, impact, repair, defense firing, ticket expiry, restart reconciliation, and dedicated-server behavior are NOT RUN. The generic `EntityCustomUav.planningTaskCompleted(UUID)Z` remains insufficient for a durable generic scenario API. |
| HBM NTM CE 2.6.1.0 | `43B0A3F71E58CCA548D3FF1AA01FAF45AD2EAA5477ADFCAA9D161300B589266D` | `NBTControlPacket$Handler` checks the Forge block interaction result before `IControlReceiver.receiveControl(Lnet/minecraft/entity/player/EntityPlayerMP;Lnet/minecraft/nbt/NBTTagCompound;)V`. Actual allowed and denied state mutations remain unverified. |
| RDP Core | Lab `rdpcore-1.0.0.jar`: `9A813DD54AE7C07301BFD2E507330F1B8023BC2D0433D2D14038D132B0333B7F`; candidate API build: `9C4FBDFF23619B71B08125C8706F1C1A2F449F21ADB8B855309647B686C23ED9` | Both expose `IncidentCompletedEvent.getIncidentId()` and `PhenomenonAPI.getCampaignData(World)`. The Lab build lacks `PhenomenonAPI.civilizationPhases(World)` and exposes harvest `getPhase()` / `getRevision()`; the candidate adds the snapshot method and exposes `phase()` / `startedAt()`. Military prefers the snapshot method and supports both verified public getter contracts. Phase reconciliation in a live world remains unverified. New autonomy consequences following a Core incident are open. |
| RDP Chunk Rewriter | `0012990E0A9F27059012259718005CF3328AF68CF4599A3F1F728421A5A2317D` | `AuthoredStructureAPI.committedPlacements(Lnet/minecraft/world/World;II)Lnet/minecraft/nbt/NBTTagCompound;` returns committed initial jobs with matching protection claims. The dedicated fixture exercised both the factory and farmstead sites. Stock-backed factory repair checks the archive and uses `submit(Lnet/minecraft/world/World;Lnet/minecraft/nbt/NBTTagCompound;)Lnet/minecraft/nbt/NBTTagCompound;` and `status(Lnet/minecraft/world/World;Ljava/util/UUID;)Lnet/minecraft/nbt/NBTTagCompound;`. Military validates the matching job, its commit receipt and the live repair cell before restoring service. The installed API exposes cancellation only for biological revisions. |
| SCP Controller | `E141FC066B06026048E6E53287D6EF4505B83DD9F564B9773860DE33F89DABCA` | `SCPEncounterService.spawnFromRDP(Lnet/minecraft/world/World;Ljava/lang/String;IDDDZ)Ljava/util/List;` and rollback are present. Durable owner acknowledgment is unverified, so director dispatch is disabled. |
| SRP 1.10.7 | `DE0A4CABDE5F819C1F484E05A62AC0587546AA194CA68AC70EBE438028B0EBEE` | The installed archive exposes `SRPBestiaryApi`. Native COTH observation, care, and conversion boundaries require additional investigation and gameplay evidence. |
| Prior live Military Core | `2F17D019E52312DA42EA0A54E44944F60D05AB624253A7E439003992ABB486D6` | Backup and rollback baseline. |

The actor routine uses Forge's normal `PathNavigate.tryMoveToXYZ(DDDD)Z` entry point after checking loaded chunks across the inspected vanilla path search envelope. It relinquishes its path on an order change or native activity. Arrival reflects position at the anchor. Role services, combat policy and inter-site communication require separate acceptance.

## Current McHeli implementation state

The operator enrollment command records a loaded McHeli aircraft's site, provider class and archive fingerprint. The Recurrent Complex roster also supports native parked ground vehicles, fixed turret gunners and site-bound frontline tanks. A ground assignment uses native models and seats, finite machine-gun ammunition and an authored route shared with the site's operating and conflict states. The packaged `basemilitar` mapping is the first RDUC deployment. AIR_PATROL submits a finite Wingman RECON order for a site-assigned helicopter at a native HELIPAD or a fixed-wing aircraft at a verified runway/taxi route; it is reconnaissance, not autonomous weapon engagement. Cross-site armored movements and full-profile survival acceptance remain open.

FPV source integration now exists for the exact EAA archive and the installed `mcheli:fpvof34` / `mcheli:fpvskyrusoriz` models. Configuration accepts one native payload round with no gunner seat; deployment requires a registered Wingman HELIPAD directly under the slot, a loaded 8-to-32-block route, operating faction site, finite fuel, and an active frontline alert. The Wingman target hook replaces native global target selection for assigned FPVs, and the fire hook denies manual firing/resupply and forces the native use call to finite ammo. The active override has nine faction/site mappings plus three preserved but disabled, unassigned naval-template declarations and assigns exactly one RDUC FPV slot to `basemilitar`. The verified candidate `basemilitar.rcst` adds the HELIPAD block and tile entity at template local `[16,0,56]`; the candidate has a round-tripped RCST hash and must still receive an in-world native placement/runtime check before FPV launch claims. The naval declarations remain inert and do not provide DGG-51 operations.

The current archive's `WingmanTickHandler.tryFire` sets `MCH_WeaponParam.isInfinity=true` and passes the aircraft and leader/operator into the parameter, not the selected target. The integration therefore gates target selection at `resolveTarget` and finite use at the `MCH_WeaponSet.use` boundary. The persistent entity tag records a native use-accepted payload release and return/reconciliation state; it does not prove projectile impact, target damage, or structure effects. Disposable client/server acceptance, save/reload behavior, and live modpack launch remain NOT RUN.

The full-pack Java 8 build and reobfuscation passed against the active instance's exact API JARs. The focused `RcSiteConfigTest` passed all 30 cases, including parsing the unchanged active override and preserving its three disabled naval declarations. The full suite ran 215 tests; one unrelated `CoreIncidentReactionsTest.reconcilesCoreSavedAheadAndDeduplicatesAfterBothReload` test failed with `NoSuchMethodError` for `NBTTagCompound.func_74768_a` from the installed RDP Core API. Built and installed Military Core SHA-256: `F8D6996B352EF2C9C99DB2BF5B4202AE1A5827AAF0E4AF75D6D5549FD5AC9C10`. The inactive instance's prior JAR is backed up as `RDP-V3-Lab/backups/military-core/rdp-military-core-1.0.0.jar.before-fpv-157ECA82`; its active config was not changed. Startup and in-game behavior remain NOT RUN.

### Aircraft combat-policy follow-up — 2026-12-10

AIR_PATROL remains reconnaissance-only: assigned gunners on AIR_PATROL and
TRANSPORT cannot initiate fire; only TURRET and FRONTLINE duties can. Site
combat now requires supported provider aircraft to resolve to a known hostile
faction. CAP requires a known hostile aircraft owner, and a player operator
must also be hostile; unknown, allied, and civilian aircraft fail closed.
These source policies passed focused unit tests, but no new runtime negative
control was run. The optional active-override parse test was skipped in this
run; the prior active-Lab validation still reports invalid LINKED rows
`vijilancia` and `escola`, so config acceptance remains incomplete.

The active McHeli archive `542EA20D...` is the interception pin, not a valid
FPV provider under the current hash gate; FPV readiness accepts the EAA3
registry or CB363 radar-invisible archive. Thus the active configured FPV
slot, and any interceptor deployment, remains fail-closed on the installed
archive. The fullPack source tests compiled against the pinned CB363 API; the
first attempt against installed 542EA failed because `radarInvisible` is
absent from that API. The active config still has no INTERCEPTOR slot.

`rduc_close_air_support` labels an A-10 slot whose actual duty is AIR_PATROL;
there is no verified dedicated close-support mission. The FPV payload has
ballistic parameters but no verified guidance, and the integration's accepted
native-use receipt does not establish impact or damage. No player-operated
automatic aircraft-defense path has been runtime-verified. Fixed-wing
deployment remains fail-closed at `basemilitar` because its structure lacks
the required parking, runway, and taxi-route markers.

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

## Completeness review continuation 2026-12-09

Release acceptance remains INCOMPLETE. The criterion-by-criterion evidence table is in docs/V3_RUNTIME_AUDIT.md under Completeness review 2026-12-09. Latest Java 8 fullPack test/reobfJar passed 270 tests with zero failures/errors, receipt .gradle/layered-air-defense/completeness-fullpack.log. Candidate SHA-256 A8FF9B94730DBF1DDAA897A9B10CB1B8312AF248B089F1BDEC5265DD6F860746 fixes autonomous-FPV restore eligibility and deployment claim-only identity classification.

The prior DF05 candidate with rebuilt McHeliCE CB363DF5 loaded all 279 mods and closed with exit 0 in the disposable copy. Pack-wide zero-target-warning acceptance fails on Celeritas Extra adaptive_sync.MixinDisplay and Fugue customnpcs.ScriptPlayerEventHandlerMixin. This startup does not establish gameplay acceptance or startup of the newer A8FF candidate. Native CAP AA missions, complete target/envelope/reservation fixtures, restart reconciliation, three-provider deployment, two-player access and crew-loss/machine-gun fixtures remain outstanding. Portable deployment currently covers native Sentry items, supplied in the unit main hand, with ammunition and power separate. Active Lab unchanged and promotion remains gated.

CoreOnly was rerun after the continuation fixes and passed 93 tests, zero failures/errors, with jar/reobfJar deliberately skipped. Receipt .gradle/layered-air-defense/completeness-core.log. The disposable DF05 client shut down at 17:11:20 and exited 0. The complete archived startup log includes shutdown. The subsequent native-envelope inspection is recorded in V3_NATIVE_API_EVIDENCE.md and does not sign off the outstanding platform fixtures or CAP implementation.

CAP continuation 2026-12-10: `INTERCEPTOR` selects the verified native AH-6X
Stinger loadout (1–6 rounds), preserving FPV STRIKE. Acquisition/release and
retained native guidance require current crew, hostility, protected airspace,
LOS, collateral clearance and fresh visual authority for invisible aircraft.
Managed HBM turret acquisition/firing now also denies neutral or out-of-airspace
contacts. FullPack 271 tests and reobfuscation pass; coreOnly 93 tests pass with
packaging skipped. Runtime acceptance is still open: both disposable client
attempts exhausted native memory before the fixture ran. A third run limits
CPU and uses the C1 compiler; its result must be recorded separately. No active
Lab promotion is authorized until all original gates actually pass. Legacy
Tor/Pantsir and S400 radar use a separate native vehicle path and must not be
counted as covered by the modern vehicle mixin.

Verification 2026-12-10: native CAP launch/release, finite ammunition debit, drone reservation and crew-loss HOLD passed in the Java 8 Forge 2847 disposable server (server-cap-5.log). FullPack with the active Lab configuration now executes the formerly skipped test and FAILS: 272 tests, one failure, zero skips, invalid LINKED rows vijilancia/escola. Overall air-defense acceptance and Lab promotion remain incomplete. See docs/V3_RUNTIME_AUDIT.md, Verification of unfinished air defense, for hashes, exact receipts and remaining gates. No active Lab installation has been performed.

Restart verification server-cap-7 PASSED. Same aircraft UUID 934bd14d-0423-42b9-8dfd-4e1ee37ceefe and stable sortie UUID survived a real process restart. Native CAP registry reconstruction succeeded; repeated reconciliation retained the same entry; accepted releases remained 1 and ammunition 5, with no gain/replay. Removed target was denied. One persisted site sortie was asserted. The server saved and exited normally (0). Receipt .gradle/layered-air-defense/server-cap-7-resume.log. This closes this CAP restart scenario only; interruption at debit boundaries, unloaded/destroyed aircraft cases, full exhaustion and existing FPV STRIKE regression remain unaccepted. All other unfinished gates listed above remain open.
