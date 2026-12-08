# Persistent faction confrontation implementation state

## S8–S12 live-save harness baseline gate

Blocked at release revision `be18a2c004d2d0974ced7014d560c43dad70e896`.
The local and remote release heads matched at inspection. No approved
S1–S7 revision was found on the release branch.

| Required production contract | Evidence at the inspected revision |
| --- | --- |
| Scenario submission and progression context | `JsonEventScheduler.offerFactionTestRecon` and `offerCombatContact` accept the current recon and combat-contact inputs. The inspected entry points have no per-submission sandbox or reputation and GameStage bypass context. |
| Run attribution and outcomes | `LinkedEventRunner` tags assigned native shots with an execution ID, and `JsonEventScheduler` observes native impact, recon, and HBM interception. The required `FactionComms`, `FactionAirDefenseNetwork`, `InterceptionAuthority`, `ProjectileInterceptionEvent`, and `StructureDefenseController` interfaces are absent from this revision. |
| Active cancellation and live-save containment | `LinkedEventRunner.withdrawTestContact` removes an entry from `incoming`. This does not establish cancellation after execution begins, causal attribution of all descendants, or containment and recovery for projectile flight, secondary effects, and persistent changes. |
| Native S3 ABM | The current HBM mixins target existing native methods, but this revision cannot demonstrate the approved S3 authority decision and typed destruction outcome. |

`javap -p -s -c` against the retained `NTM-CE-1.12.2-2.6.1.0.jar`
confirmed SHA-256
`43B0A3F71E58CCA548D3FF1AA01FAF45AD2EAA5477ADFCAA9D161300B589266D`.
`TileEntityLaunchPadBase` exposes `launchToEntity(Entity)` and
`launchToCoordinate(int, int)` returning `IBomb.BombReturnCode`, and
`finalizeLaunch(Entity)` returning `void`. `EntityMissileAntiBallistic`
exposes `func_70071_h_()` and `onImpact(RayTraceResult)`, both returning
`void`. The tick method contains the native entity query, and the tick
and impact methods call `ExplosionLarge.explode`. This is bytecode
evidence for the current mixins. S3 still requires verification of its
approved hooks and their runtime outcomes on the pinned baseline.

Return the missing contracts to S1–S7. Start S8 only after the approved
revision lands on the release branch and the contracts above are verified.

### S1 production execution observations

The linked scheduler now publishes `EventExecutionChangedEvent` on the
server after the save acknowledges admission, dispatch reservation,
native receipts, and terminal changes. Subscribers can correlate the
execution ID, source ID, template, and native receipts. They can recover
the latest snapshot by execution ID from `SimulationData` after restart.
An observer exception is logged and does not interrupt native dispatch.
This change adds no scheduler admission or cancellation authority.

### S2 native HBM destruction receipts

`javap -p -s -c` on the HBM archive above found the interceptor's
`PUTFIELD EntityMissileBaseNT.health:I` in `func_70071_h_()V`
and the target's `killMissile()V`, which calls `func_70106_y()V`.
The interceptor hook attributes the transition from positive to
nonpositive health to the managed interceptor and assigned target.
The target hook publishes `ProjectileInterceptionEvent.DESTROYED`
after native death, carrying both entity UUIDs and any linked
execution IDs. Repeated observations consume the attribution once.
The target's native death also produces explosion and shrapnel effects.
These require their own containment verification before a live-save
interception run can be enabled.

### S3 managed guidance authority

`InterceptionAuthority` resolves the saved target UUID in the same
server world and checks current provider policy before returning
`INTERCEPT`. Both HBM and WarTech guidance use this resolution. The
first authorized HBM guidance tick produces an `ENGAGED` receipt.
A native `DESTROYED` receipt must follow for the same entity pair.
The packaged S2 JAR started and stopped on a copied fixture. Its
transformed classes contain both new receipt hooks. An in-flight
engagement and the target's secondary effects still require testing.

### S4 site defence and supply communications

`FactionComms.Message` exposes the native site contact and accepted
defence order under a shared correlation ID. The existing site scan
uses `StructureDefenseController` to assign the authorized target
through the defender's normal targeting API. The campaign's supply
reservation and physical delivery publish separately correlated
messages only after the save acknowledges each stock change.
The ground response selects the nearest available, authorized defender
at the same site, with a stable UUID tiebreaker. This still needs a
multi-defender runtime check. An accepted order against an enrolled
enemy can request resupply on the matching active supply link. A
contact request lasts 600 ticks and allows dispatch at the configured
stock threshold. The normal route, stock, and courier checks still
apply. Once reserved, the delivery stores the originating contact ID
alongside its separate supply correlation ID.

### S5 air defence network readiness

`FactionAirDefenseNetwork` resolves saved node IDs using the loaded
entity table. The war director uses this same view for route decisions.
Each mobile node includes its role, loaded state, configured coverage,
active coverage, and native ammunition count when available.
`javap -p -s` on WarTech garrison-dev148 SHA-256
`72F2B2E7E9694D70B70EB663F600F56A8166429C11E936596F80626B00CF963E`
verified `EntityModernVehicle.loadedCount()I`,
`getDefenseEngagementRange()I`, and inherited
`EntityWarTechBase.isLegacyOperational()Z`. Static HBM pad telemetry
and a crewed network engagement still need live verification.

### S6 linked event cancellation

`JsonEventScheduler.cancelLinkedEvent` withdraws an incoming request
or closes a queued execution after the save acknowledges cancellation.
For a native WarTech survey already dispatched, it saves a recall
intent and the normal scheduler resumes observing the provider on
restart. The scheduler marks cancellation only after the aircraft
returns. Missing return evidence leads to reconciliation. Other live
payloads report that native recovery is required.
`javap -p -s` on the verified WarTech archive above confirmed
`EntityCustomUav.setLegacyState(I)V` and `hasStrikeWarhead()Z`, used
by the existing return-to-origin adapter.

### S7 partial containment for linked HBM interception

The HBM interceptor and its assigned linked target still use the
native damage and death path. The server suppresses secondary
explosions, shrapnel, and debris for the attributed linked interception.
The pinned HBM archive's bytecode contains
`ExplosionLarge.explode(World, Entity, double, double, double, float, boolean, boolean, boolean)`,
`spawnShrapnelShower(World, double, double, double, double, double, double, int, double)`,
and `spawnMissileDebris(World, double, double, double, double, double, double, double, List, ItemStack)`
inside `EntityMissileBaseNT.killMissile()V`. The same explosion method
appears in the interceptor's tick, guidance, and impact methods.
The copied-fixture server started and stopped with the packaged JAR.
Disassembly of the transformed classes confirmed the effect hooks
were applied. This coverage is limited to those attributed native
effects. It does not verify the full in-flight scenario.

The linked artillery adapter now uses the origin resolved by the
scheduler. Normal events still use their configured origin.
`javap -p -s` on the pinned WarTech archive confirmed
`LegacyEntityTypes.MobileArtillery(World)`,
`EntityWarTechBase.setVisual(String, int)`, and
`EntityWarTechBase.setOwnerTeam(String)`.

The baseline gate remains open while the production contracts below are
incomplete. The stationary deployment proof covers one adapter. It does
not establish flight containment or permission to mutate a live save.

| Coverage area | Remaining contract or evidence |
| --- | --- |
| Native HBM pad launch and ABM | Journal the launcher's inventory, fuel, energy and provider state before either pad launches. Attribute both vehicles at creation and prove the complete flight and recovery in one loaded footprint. The native GUIDANCE and destruction hooks are present. |
| WarTech crewed artillery and air defence | Verify native crew assignment, consumption of the authorized engagement order, fire or launch acknowledgement, and cleanup of native crew assignments, ammunition and descendant ordnance. |
| Aviation | Prove bounded native flight and impact, including aborted flight and saved launch effects. A native survey recall alone does not cover armed variants. |
| McHeliCE armor, IFV and linked frontline | Expose the requested combined group and native waypoint receipts. Add the logistics handoff, group leader promotion, and propagation of a frontline change. |
| Site defence and comms delivery | Exercise the nearest-defender order and correlated physical delivery through production, with isolated actor lifetime, inventory and stock accounting. |
| Escalation and war declarations | Observe the real rank selection and durable war transition in a scope that can recover the affected standing, escalation and downstream orders. |
| Dynamic faction and site setup | Atomically bind faction identity, ownership, claims, and detected structures through production registries. |
| Player projectile interception | Demonstrate live player-origin hostility, unassisted defensive launch and both receipts from the same engagement. |
| Existing-save verification | Run S8–S12 and the full multiplayer matrix after the production gate. Record the approved save and backup before any mutation. |

### Contained WarTech artillery deployment

The linked scheduler now accepts an explicit server-side request for a
configured `WARTECH_ARTILLERY` deployment. It persists the run, operator,
zone, bounds, and deterministic native UUID before the adapter spawns
the vehicle. The reputation override exists only in live submission
authority. The deployment records native receipts without spending site
stock, adding faction learning, or starting campaign follow-ups.

The pinned WarTech dev148 archive described above was verified with
`javap -p -c -s`. The stationary native vehicle is
`LegacyEntityTypes.MobileArtillery(World)`. The containment guards
attach to `EntityWarTechGroundVehicle.func_70071_h_()V`,
`func_184230_a(EntityPlayer, EnumHand)Z`, and
`func_70097_a(DamageSource, float)Z`. The transformed runtime class
implements the adapter's guard interface. The scheduler refuses the
deployment if that interface is missing. Recovery requires the native
UUID and matching execution, run, and zone tags.

Java 8 full-pack build and reobfuscation passed all 261 tests. The copied
server fixture confirmed the normal reputation gate, the opt-in
override, concurrent request rejection, native ownership and UUID
receipts, damage protection, and exact-entity removal after cancellation.
In a separate run the fixture stopped while the execution was observing a
native entity. The reopened server cancelled the saved execution and
removed that entity. Logs are under
`build/release-evidence/contained-artillery-runtime-8dd063e7/startup.log`
and `build/release-evidence/contained-artillery-cold-d0f343be/`. These
checks cover stationary deployment only. Native firing and other provider
containment still need coverage before S8.

### Projectile tracking and static ABM readiness

The pinned WarTech dev148 tracker now recognizes an attributed
`CoreGuidedProjectile`. WarTech resolves its launch faction and uses
the same hostility policy as registered sites. Managed guidance
publishes an engagement receipt after authority resolves the UUID and a
destruction receipt after the native terminal callback.
`javap -p -c -s` confirmed
`MissileTrackingService.getTargetTier(Entity)I`,
`NetworkTeamHelper.getEntityTeam(Entity)String`,
`NetworkTeamHelper.isFriendly(String, Entity)Z`, and
`VlsInterceptorGuidance.successfulIntercept(World, EntityWarTechMissile, Entity)V`.
The copied-server probe demonstrated native classification and correctly
excluded friendly and unattributed controls. Player launch and unassisted
interception remain open. See
`build/release-evidence/core-projectile-runtime-b2e5dd2c/startup.log`.

`FactionAirDefenseNetwork.readStaticPads` exposes loaded native ABM
round count and readiness using the existing pad, radar, and site gates.
Disassembly of the pinned HBM archive confirmed
`TileEntityLaunchPadBase.canLaunch()Z`,
`TileEntityMachineBase.inventory:ItemStackHandler` and the radar fields
`scanMissiles:Z`, `jammed:Z`, `power:J`, and `consumption:I`.
The static view reports loaded pads carrying ABM rounds. Empty pad
identity and live ammunition transitions still need provider coverage.

### Claim validation for a bounded footprint

`SimulationRuntime.permitsClaimFootprint` checks the entire area against
saved block claims, chunk territory, and registered site bounds. A caller
can supply an authorized owner faction or require unclaimed land.
The check uses current server data in the requested dimension and
checks every chunk claim even when the point owner lookup is ambiguous.
The claim persistence and checkpoint tests cover the allowed-owner
exception, inclusive bounds, and isolation across dimensions.

Contained artillery definitions may require a `containedGameStage`.
The scheduler checks it at submission and immediately before dispatch.
The optional per-submission override skips reputation and this
GameStage check. It never grants a stage or applies to ordinary events.
`javap -p -s` verified `GameStageHelper.hasStage(EntityPlayer, String)Z`
in GameStages 2.0.123. Dispatch uses the existing GameStages bridge.

## WarTech interception authority in flight

Registered faction batteries bind native mobile and block interceptors
to their launching site, faction and target UUID. Guidance checks
current site ownership, defense status, coverage and target hostility.
When authority ends, the interceptor releases its reservation and stops
without a terminal impact. A stale numeric entity ID is rebound to the
recorded UUID only after the target passes the current authority check.

A disposable Cleanroom fixture used the exact Lab McHeliCE and WarTech
archives and the Lab AIM-9X addon definition. Native WarTech classified
the AIM-9X, and the faction gate authorized a hostile target and
excluded a friendly one. The fixture verified recovery from a stale
target ID and an in-flight stand-down after changing the relationship
to neutral. Calling the provider's terminal callback in a separate case
removed the hostile missile while the nearby friendly missile survived.
Automatic launch, unassisted terminal flight and damage to McHeliCE
airframes still require verification.

The reviewed-source Java 8 build passed 226 tests and reobfuscation.
The dedicated startup check using all 256 Lab archives stopped before
world load when Hotbar Lock attempted to load the client-only GuiScreen
class. See
`build/release-evidence/wartech-flight-authority-terminal/resume-console.log`
and `build/release-evidence/full-lab-release-smoke/release-survival-console.log`.

## Native guard defense and Lab helicopter compatibility

Verified enrolled guards and infantry join a bounded local defense scan.
The same site target policy covers manually enrolled Techguns guards,
CustomNPCs and deployment slots. In a disposable Cleanroom world, an
enrolled Techguns Army Soldier inflicted native damage on a zombie and
a Scape and Run Parasites Stage I Beckon inside its site. The two
targets were stationary fixture spawns.

The standard McHeliCE vehicle and crew adapters accept the exact
currently installed Lab archive with SHA-256
`542ea20d11639fd05fdda23db260e97e71910f0c2936dccd060c8fd9dd1d58ac`.
In a reduced Cleanroom pack with that archive, an enrolled RDUC AH-1Z and
native gunner took off, flew between two registered helipads and parked.
The operation, vehicle and pilot remained available after a cold restart.
Replaying the same request returned the original completion receipt.

The Java 8 full-pack build passed 226 tests and reobfuscation. The native
checks are in `build/release-evidence/guard-combat-smoke/guard-fixture-console.log`
and `build/release-evidence/mcheli-current-flight/release-helicopter*.log`.
Full-pack runtime acceptance remains open.

## Structure policy and defense candidate

The optional V3 profile field `structure_combat` declares block-damage
authority for linked event templates. Operations without assignments
preserve blocks in the covered native paths. Site objectives default to
capture-only. Use the existing site capture flow for ownership and access
handover.

- `objectives` maps registered site UUIDs to `capture_only`, `bounded` or `war_zone`.
- `areas` maps names to a policy, an acting faction (`attacker`), a
  dimension, and inclusive `min` and `max` coordinates. A bounded area
  names one registered `site` or `player` UUID. A war zone names a
  faction `defender` or `player` UUID.
- `assignments` maps names to `faction`, `template` and `area`. Each
  faction and linked event template pair has at most one area. Faction
  damage requires current hostility. A player area also requires current
  formal war for that player and the operation's conflict revision.

`/faction site damage-policy <event-uuid> <x> <y> <z>` explains the
operation's authorization at a position in the current dimension. Spawn,
legacy claims, Chunk Rewriter protection, and overlapping stricter
objectives override the assigned area.

The block-write checks cover linked HBMCE generic missile and WarTech HE
MLRS impacts. The linked scheduler routes other explosive types to their
unavailable branch. HBMCE and WarTech check existing interception
reservations for the same target. Site guards scan for local hostile mobs
and SRParasites. McHeliCE operator, aircraft, and projectile ownership feed
the WarTech faction gate. The native vehicle catalog now lists tanks and
ground vehicles alongside aircraft and ships.

Java 8 `test reobfJar` passed 226 tests with zero failures, errors or skips.
A disposable Cleanroom fixture called both native impact methods and
observed bounded factory damage, eligible war-zone damage, and intact
depot and neutral claim blocks. It exercised a live relationship change and
an administrative depot handover. A separate HBMCE fixture observed native
ammo use and hostile missile damage with a nearby friendly control.
The fixture used assisted impact and interception setup. See
`build/release-evidence/structure-operation-smoke/native-structure-console.log`
and `build/release-evidence/hbm-coordination-smoke/reopen-console.log`.

Release acceptance remains open for unassisted missions and interception,
the full McHeliCE faction roster and damage paths, SRParasites combat
scenarios, delayed block effects, Lost Cities objective registration,
ordinary-player Survival and Hardcore, and full-pack multiplayer and
performance. The live Lab requires those checks before updating.

## Lab faction integration candidate

The Lab overlay adds incident and recon templates for RDUC and Chaos,
with native MLRS, HBMCE pad and recon fallback for RDUC. Assignment requires
an operational owned site, available stock and a loaded provider. The WarTech
queue rechecks the order before launch and stamps the native projectile for
impact. Native WarTech observation missions are credited on survey completion.
An authorized HBMCE interception can trigger a subsequent observation mission.
Existing site mappings are preserved when the four campaign rows are added.

Java 8 ran 225 tests with zero failures, errors or skips and built the
reobfuscated JAR. Reduced Cleanroom loaded the Lab event files, reloaded the
profile, and reopened all four campaign sites with their physical markers.
See `build/release-evidence/linked-events-disposable/reopen-console.log`.
Native dispatch through final outcome for the new MLRS, observation,
interception and pad branches, multiplayer and full-pack performance
remain unverified by this run.

## Linked events and bounded formal war

Version 3 event templates can chain existing actions and branch on verified
outcomes or unavailable steps. The simulation saves the dispatch identity,
site stock reservation, and step receipts. Restart can resume queued work and
reconcile an ambiguous dispatch. Successful events update a bounded faction
experience weight that ranks later eligible templates. See
[the linked event guide](../LINKED_EVENTS.md) for configuration and commands.

The shared player engagement check holds during a pending formal warning,
ceasefire, and truce. Guards, McHeli crew, and WarTech defense checks use the
current conflict state. Configured formal war operating areas extend a site's
engagement area while respecting other factions' claims.

The Java 8 full-pack build passed 224 tests and reobfuscation. A disposable
Cleanroom fixture recovered a queued step on cold restart. Instrumented
HBMCE and WarTech native callbacks then completed a two-step run, with one
site-stock charge for each step. The unassisted HBMCE flight trial stopped
awaiting its native outcome when the fixture timed out. Runtime logs are
under `build/release-evidence/linked-events-disposable/`.

Linked receipts for assigned WarTech MLRS, mobile artillery, and UAVs, HBMCE
radar and ABM outcomes, shared support orders, and broader learning signals
remain open. The native HBMCE pad path, ordinary-player multiplayer, and
representative full-pack performance still require runtime acceptance.

## Autonomous player conflict candidate

On `codex/rdp-military-core-release`, player conflict records are now keyed by
player and faction. Legacy RDUC rows are imported without opening new wars.
A verified extraction or attributed native damage can start a durable war
warning once standing reaches the configured threshold. RDUC is formal by
default, other factions use local hostility, and operators can configure
`formal_war_factions` and `war_warning_ticks` in the V3 site profile.
`/faction conflict status <faction>` reports the caller's state.
Operator status and revision-checked changes also accept a player UUID and
faction. Ceasefire ends new responses from the affected faction.

Loaded, enrolled CustomNPCs guards and infantry can acquire eligible players
at their operating site. The incident dispatcher recovers recent evidence
after restarting and uses the verified incident location. Its native admission
currently requires an assigned WarTech MLRS at the site. HBMCE generic missiles,
WarTech Iskander and Geran still lack qualified asset reservations on this
autonomous route. Existing authored event and site-defense paths are separate.
A provider accepting a request is not a verified native outcome.

Java 8 full-pack `test reobfJar` passed 220 tests, including the observed Lab
site config. The candidate SHA-256 is
`6838AD462F7234B3CD0317075C34776BB5880B1866F71BEF1FF9AA42AD3DB8B9`.
In the copied Meridian Cleanroom fixture, the console changed RDUC to war,
rejected a stale revision, and entered ceasefire and truce. Cold restart
preserved truce, the separate Chaos record, and the completed checkpoint.
See `build/release-evidence/conflict-reopen-20261203-123801/`.
This is console and persistence evidence. Automatic declaration is covered
by the simulation test. Ordinary player multiplayer, durable ground mission
assignment and completion, exact native provider outcomes and resource
settlement, and representative performance are still release gates.

## RDP V3 Lab release worktree

Release work continues in `D:\Forge Modding\RDP-Military-Core-Release` on
`codex/rdp-military-core-release` from AFA commit `353337a`. The starting
full-pack build passed 208 tests. The candidate adds player faction
applications, backed by the existing Forge player capability. Applications
survive save and clone, and permission level 4 is required to approve an
online applicant. Approval checks the exact pending faction and canonicalizes
aliases. Older capability snapshots require no migration.

The old and current Lab McHeliCE archives share the existing persisted
enrollment lineage. Reduced Cleanroom observed AH-1Z and Cessna 172
relocations through native movement and physical parking, and reopened the
completed orders. The same Zodiac enrolled under the old archive reopened
under the current Lab archive with the same UUID and faction. The test
observer kept the routes loaded. Fixed-wing runs that reached the edge of
the ticking area stopped with `aircraft_tick_paused`. The passing replay
covered the full landing circuit. The current Lab provider also reports
stored and unmapped hardpoints, payload mass, and the live revision through
the operator observation command.

The active Lab preflight found 275 enabled archives, 8,612 config files, and
no duplicated declared mod IDs. The initial disposable profile matched those
config hashes and differed only in the Military Core archive. Its build
retained all 310 installed runtime classes and the Mixin registration.
The active Lab Chunk Rewriter archive
`F6A4FF9AC14A8642628DA022228807FB3B1A97C2956F999658AF0396F4EF3084`
exposes the known job API and lacks committed placement enumeration.

Current evidence and candidate builds are under `build/release-evidence`.
Release acceptance still requires the open AFA and inherited rows, including
physical cargo settlement, native outcome receipts, placement discovery,
multiplayer, copied-save verification, and representative performance.

## Ground and defense continuation — 2026-12-03

The isolated release checkout preserves the existing membership and vehicle
changes. It also reconciles the AFA working source behind the newer installed
Military Core JAR, including WarTech site operations and FPV classes. The
candidate retains every runtime class from the current installed JAR. The Java 8
full-pack build reobfuscated and passed 219 tests with zero failures, errors or
skips, including validation of a read-only snapshot of the current Lab site
configuration. The site arming regression covers default warning mode, owner
validation, restart, ownership transfer and disarm.

- Operators use `/faction site defense <site-uuid> <arm|warn>`. The arming check
  requires a loaded, operational managed launcher and linked native radar.
  `/faction site readiness <site-uuid>` reports the effective mode and hold
  reason. Existing saves start in warning mode. Ownership transfer clears
  arming in the same snapshot. The managed vehicle and registered defense-site
  WarTech block launch gates require a live, identified hostile target and
  covered airspace. The block gate leaves native detection and engagement
  execution with WarTech.
  The disposable WarTech fixture rejected arming while its radar and launcher
  were unavailable, armed once they became operational, retained arming across
  restart, and returned to warning mode on operator command.
- `/faction native vehicle` reads `canLockMissile` and `canBeIntercepted` on
  McHeliCE archive `542EA20D11639FD05FDDA23DB260E97E71910F0C2936DCCD060C8FD9DD1D58AC`.
  Cleanroom repeatedly read an AH-1Z's native hardpoints, ammunition and
  interception flags, then saved and reopened cleanly. A second disposable test
  loaded the Lab AIM-9X definition on an F-35A and read both flags as true.
  The archive qualifies for observation.
  Control admission still requires its separate provider replay.
- Checkpoint troops retry adjacent native navigation anchors after obstructions
  and rejected or interrupted paths. The CustomNPCs checkpoint hook filters
  unauthorized targets before the provider enters native combat. In a fresh
  reduced Cleanroom world, Meridian completed contact, withdrawal and capture
  without repositioning troops. After reopening, native engineer movement
  completed relay commissioning and supply delivery.

The staged candidate is `build/release-evidence/rdp-military-core-ground-defense-candidate.jar`
with SHA-256 `E8393F477AA6C8AABB279256A8841958C4DAECDE5892C3DEBA02CCFF2C2DFEA4`.
Its 375 internal entries match the earlier reconciled runtime trial build by
content. Build, disposable evidence and trial scripts are under `build/release-evidence`.
The ground release is gated on the all-provider matrix, including physical
custody and native outcome receipts, plus exact full-pack multiplayer, save and
performance acceptance. The installed Lab instance was read only.

### HBMCE faction defense continuation

The site defense command accepts either operational WarTech equipment or a
powered local HBMCE radar configured for missile scans and a ready ABM pad. On
the pinned HBMCE archive, an ABM pad inside a registered site holds launches in
warning mode and requires a live, identified hostile ballistic entity with a
destination inside that site. Direct coordinate commands hold the ABM round.
The managed interceptor stores its original site, owner and target UUID. Site
disarm, ownership change, or loss of target permission ends that flight. Both
native proximity damage and the resulting explosion exclude other HBMCE
missile entities from damage.

The exact HBMCE candidate passed 219 tests and a disposable Cleanroom probe for
warning mode, friendly and unknown targets, coverage, native ammunition use,
projectile identity, and in-flight disarm. An instrumented terminal replay
placed the interceptor beside hostile and friendly missiles. The native update
damaged the authorized hostile missile while the nearby friendly missile kept
its health. The probe saved and shut down cleanly.
The candidate is `build/release-evidence/rdp-military-core-hbm-defense-candidate.jar`
with SHA-256 `08CCB89CF29BD944052BB09FE8C49194FEA4BC1EA7806DACC74014AE43FA7513`.
Automatic warning delivery, unassisted radar-to-terminal flight, durable
shared provider reservations and outcomes, and full-pack player acceptance
remain open.

## AFA native equipment observation continuation — 2026-12-01

The active continuation is `D:\Forge Modding\RDP-Military-Core-AFA`, branch
`codex/rdp-military-core-afa`. Its inherited working changes are preserved.
`/faction native vehicle <dimension> <entity-uuid> [page]` is a permission-level-2,
read-only observation of one loaded native vehicle. It reports fuel, destruction,
inventory occupancy (at most 256 provider slots), and 12 equipment sets per page
with native magazine, reserve, maximum ammunition and cooldowns. Inventory includes
utility slots and is not a cargo manifest or organizational stock receipt.

Observation accepts the existing control pin and the separately inspected Lab
McHeliCE SHA-256 `EAA3BE682F1FD2961709EDF87CC239BBA05A031B04E55FFDB65139826EC91CAB`.
The Lab movement and crew gate remains closed. A missing provider, unloaded
dimension, absent entity or unavailable definition reports unavailable/unknown.
No dimension or chunk is loaded on behalf of the command. This advances AFA-M1/M6
inspection only; native firing, reloading, equipment service and custody remain open.

The repeatable runtime scenario is `scripts/verify-native-vehicle.cjs`. Run it only
against a disposable server; its `present` mode summons an AH-1Z with a fixed UUID,
fuel and ammunition, and `reopen` checks the same saved native identity. The scenario
also checks invalid UUID/page, an unloaded dimension, an absent entity and repeated
observations without an ammunition change. Build and runtime results follow below.

Java 8 full-pack `test reobfJar` passed all 208 tests with zero failures, errors or
skips. The first offline build lacked legacy Minecraft dependencies; normal
resolution succeeded and the final offline rebuild passed. Logs are
`build/afa-evidence/observation-build.log`, `observation-build-online.log` and
`observation-build-final.log`. Candidate SHA-256 is
`DD7BD02D9341BC4F99DD16DAFD7CE633C3EC6F6A8D4E80DB231683BFF17C341E`.
The candidate is copied only to the two new disposable equipment fixtures.

The Forge 14.23.5.2864 fixture without McHeliCE returned provider-unavailable and
exited with code 0. It retains the inherited CustomNPCs wrapper/shutdown
diagnostics; this check does not certify those providers. See
`build/afa-evidence/equipment-no-mcheli/observation-forge-current.log`.

The current Lab McHeliCE archive passed the reduced Cleanroom live observation
scenario: UUID `00000000-0000-0000-0000-000000000259`, AH-1Z, fuel 80/1200,
equipment set 0 `m197`, magazine 10/900 and reserve 0. Repeated reads retained
the same ammunition and fuel. Invalid page/UUID, missing entity and unloaded
dimension checks passed; save and process exit returned successfully. See
`build/afa-evidence/equipment-cleanroom/observation-lab-equipment-final.log`.
The two earlier attempts exposed fixture setup mistakes (unloaded summon chunk,
then an incorrect helicopter registry ID); the final script uses the existing
observer probe and the verified `mcheli:mch.e.heli` ID.

Cold reopening passed with the same loaded UUID, fuel 80/1200, magazine 10/900
and reserve 0. The invalid-input and repeated-read checks passed again, followed
by save and exit code 0. See
`build/afa-evidence/equipment-cleanroom/observation-lab-equipment-cold.log`.
These are reduced dedicated-server checks, not full-profile, real-client,
multiplayer or native firing/reload acceptance.

This continuation changed `.gitignore`, `README.md`, the three agent ledgers
(`IMPLEMENTATION_STATE.md`, `REQUIREMENTS_MATRIX.md`, `INTEGRATION_REGISTRY.md`),
`command/FactionCommand.java`, `integration/McHeliVehicleProvider.java`, the new
`integration/McHeliVehicleObservation.java`, and
`scripts/verify-native-vehicle.cjs`. No commit or production deployment was made.
Next: qualify movement, crew ownership and lifecycle on the changed Lab archive
before widening its control pin, then establish the cargo destination intake
authority and durable custody receipt. Inspection alone cannot settle cargo.

## GRD checkpoint

- The ground worktree uses aviation commit `8801cba` and an exact copy of 14 working changes. The baseline initially stopped at `wpackage` in `AircraftProfile.java`. After the one-character correction, Java 8 `test reobfJar` passed 205 tests. The baseline JAR is `build/ground-evidence/baseline.jar`, SHA-256 `3A90FED53CBA1F7B79FD3A593B776BF6A29D93E0E5ECC4D7262CBC2D9744060F`. The offline build uses an untracked mirror of local compile-time JARs under `build/ground-evidence`.
- GRD-M1/M3/M5 add `/faction site readiness <site-uuid>`, an evidence summary in `/faction ai capacity`, and bounded loaded-chunk HBM machine inspection. `RegisteredSites` uses the existing dimension index for its inherited garrison check. `SiteReadiness` uses the original site, actor and vehicle rows and reports configured services separately from loaded-world evidence.
- GRD-M6/M8/M14 add `/faction service request <request-uuid> <site-uuid> <type> <objective>` and `status`, `link` and `cancel` actions. The command prints the durable operation UUID used by the other three actions. `SimulationData` journals pending requests and unique provider links. Only an existing funded repair or compatible native relocation can be linked. The linked operation owns execution and resources. The request waits, settles, or closes through the existing server-owned operation journal. The focused test closes a personnel request once, reopens it and rejects a second request using the same provider.
- The candidate passed 207 Java 8 tests and reobfuscation. `build/libs/rdp-military-core-1.0.0.jar` has SHA-256 `5A576788A4F09CF2CB901889F60727EBD35E310947BD3AECEDDC611D81917DF1`. See `build/ground-evidence/ground-provider-isolation-build.log`. The added cases cover legacy facility resource labels and a persisted native repair completed in time and reconciled after the request deadline, with one stock debit. An unlinked request expires in the same replay.
- A reduced Forge repair profile without McHeliCE failed while registering the inherited simulation listener. Forge method discovery tried to resolve the `WingmanEntry` superclass exposed in a runtime method signature. `AviationExecution` now keeps that provider type out of listener signatures while preserving the existing controller and flight state.
- GRD-M12 shares the pinned native Call of the Hive observation between the aviation departure check and ground personnel readiness. In reduced Cleanroom the same enrolled Techguns engineer was initially operational and reported `SUSPENDED native Call of the Hive effect` when the actual SRP potion was applied. Provider transformation and dispatcher evidence remain open.
- The first reduced runtime had only the earlier aviation fixture's templates. Copying the full RC mapping correctly rejected the missing template IDs. The reduced retry retains its verified prior templates and includes the Lab's oil template and oil mapping. It exposed bare facility resource labels that previously made the new readiness command fail. The command now reports those labels with `UNKNOWN no ledger ID configured` and continues. A subsequent replay reported the registered airfield, the CH-47, the new oil site with no native machine, and the live WarTech registries. The registry comparison is in the integration registry. Full-profile acceptance remains open.
- Reduced Cleanroom placed a pumpjack controller and observed 0/200 native power, the garrison gate, and reopening of that gate after retirement of the registered guard. A fixture probe seeded 250/64,000 mB of physical oil. A separate run retained the 250 mB, placed an HBM oil deposit and supplied native machine power. Native ticks increased the tank to 1,000 mB and the site stock stayed at 0. The pumpjack produced the 750 mB increase in the disposable world. Throughput, reserve depletion and linked plumbing remain open. See `build/ground-evidence/cleanroom/ground-native-extraction.log`.
- The final Cleanroom candidate linked transport request `e53f78fd-89f9-3d4d-95a4-1b8361892af5` to the native CH-47 operation `5831a38c-1b32-3db7-81ae-b71a314f813f`. The provider parked at (80, 65, 8) and the request completed after the observed parking. Cold restart and a replay of the same request returned the original completed IDs. The oil guard stayed retired and the native oil tank retained 250 mB. See `build/ground-evidence/cleanroom/ground-readiness-acceptance*.log`.
- The final Forge candidate booted without McHeliCE. The Old Factory repair used one Rewriter dispatch, observed and settled its receipt after cold restart, and left one of two issued stock units. The linked recovery request settled from the same repair operation. Removing the repaired block suspended service. A second cold restart preserved the completed recovery, the physically missing block, the one-unit balance and the damage snapshot hash. See `build/ground-evidence/ground-forge-provider-isolation.log`.

The remaining GRD requirements are in the [requirements matrix](REQUIREMENTS_MATRIX.md). For the next service extension, establish the destination intake authority and a persisted custody receipt for an identified native cargo manifest. Use the existing aviation restart cargo fixture to exercise withdrawal, parking and exactly-once settlement. Existing abstract supply accounts cannot be credited from physical inventory samples.

## AVI checkpoint

The aviation worktree matched all 35 changed Overhaul files byte-for-byte before editing. Gradle 4.10.3 with Java 8 passed the 198-test suite and reobfuscation. Use the Overhaul cached Java 8 and Gradle distribution with the provider arguments from the V4 build. The build uses a 640 MiB daemon with Serial GC and two compiler threads. All flight trials use the copied Cleanroom profile and the installed McHeliCE 1.5.1 archive.

- AVI-M1/M2 persist category, native definition, declared seats and racks, observed inventory capacity, fuel capacity and UAV flag in the existing vehicle row. Enrollment and loaded-entity reconciliation backfill older rows. The original asset record still owns faction, site, dimension, unload and permanent retirement. Definition drift is a conflict on enrollment.
- AVI-M3/M5 add a watchdog and physically observed parking to existing site sorties. Direct pilot entry reserves movement for the player. External Wingman entries and UAV control retain ownership. Passenger seats alone do not trigger a handoff. The changes use the dimension provider height for the site corridor. Extended-height provider behavior still needs its own runtime gate.
- AVI-M4/M6/M7/M10 add relocation with a durable dispatch fence, exclusive aircraft and existing crew reservations, and ordered departure, transit, arrival and parking observations. A request can name enrolled passengers in their native seat numbers. Verified parking and disembarkation settle the same aircraft and people at the destination. A cold restart can settle a previously recorded PARKED leg after checking the same loaded aircraft, pilot, destination marker and disembarked passengers. An ambiguous native order enters reconciliation without resubmission.
- AVI-M15 adds opt-in `/faction config migrate-resources <dry-run|apply>` to import the existing abstract resource ledger and historical transaction receipts into the atomic simulation snapshot. The copied world exercised migration and the automated suite reopened receipts. Aircraft cargo, replenishment and maintenance transactions remain open.
- The reduced Cleanroom CH-47 flight traveled from one registered helipad to another, parked at (80, 65, 8) and consumed 32 native fuel units. The repeated request and cold restart returned the same completed operation and the same loaded aircraft and pilot UUIDs. Evidence is in `build/aviation-evidence/cleanroom-aircraft/relocation-observed-helicopter*.log`.
- The same CH-47 and pilot carried an enrolled Techguns actor in native seat 3 on the return flight. It disembarked before settlement. After cold restart the simulation file had one active row for each of the three original UUIDs at the return destination. Evidence is in `relocation-helicopter-transport*.log` and the saved aircraft-home check.
- Forge stops entity updates after 300 ticks in a dimension without players or persistent chunks. In the playerless replays Wingman continued advancing phases while aircraft physics paused. The Cessna reached its runway through native taxi and alignment. The AH-1Z and CH-47 stalled in vertical departure. A disposable observer kept the dimension active for the successful CH-47 replay. The adapter requires an active dimension at dispatch and tracks the aircraft tick counter during execution.
- The first observed Cessna replay stopped with `aircraft_tick_paused` at the edge of the entity-ticking area. With a wider loaded circuit the Cessna reached landing and taxi-in, then Wingman reported PARKED below the marker after crossing a gap in the fixture's elevated ground strip. Core closed the operation as `native_arrival_unverified`. Both attempts leave destination assignment uncredited. Evidence is in `relocation-observed-fixed-wing.log` and `relocation-loaded-circuit.log`.
- The latest Cessna fixture used a continuous strip and view distance 14. Core seeds Wingman's first ground-roll sample from the observed position during final approach. This avoids reusing the origin taxi sample. Native PARKED can settle for up to 40 ticks before Core checks that the aircraft is physically stopped at the registered spot. The Cessna completed native taxi-out, takeoff, circuit, landing, taxi-in and physical parking. The saved aircraft and pilot have the destination site. Evidence is in `relocation-fixed-final*.log`.
- The same completed Cessna save reopened under Forge 14.23.5.2864 with the verified aircraft definition and original pilot. Evidence is in `forge-aircraft/relocation-forge-cold-reopen.log`.
- AVI-A07/A08/A30 exercised McHeliCE native inventory with a fixture probe. Four paper items moved from the origin chest into slot 7 of the CH-47, were present after landing and cold restart, and were extracted into the destination chest. A second cold restart showed four items at the destination and empty aircraft and origin slots. See `relocation-native-cargo-*.log`. This establishes native carriage and persistence. No campaign resource transaction was exercised.
- AVI-A12/A31/A33 exercised an operating destination becoming damaged after departure. The flight closed with `facility_unavailable`. A separate game removal of the same enrolled aircraft retired the asset, a summon with its original UUID was rejected, and a cold restart retained the retirement and terminal operation. The runtime observes known loaded aircraft on a bounded rotation and publishes same-dimension native deaths through the existing durable lifecycle. Evidence is in `relocation-native-loss*.log`.
- AVI-A20 exercised the installed SRParasites 1.10.9 effect before and after a cold restart. Affected pilot admission was rejected using the same active pilot UUID. Clearing the native effect allowed one reservation, then the operator cancelled it. Evidence is in `relocation-coth-cold-*.log`.
- AVI-A25 rejected a departure in an idle world, cruise height at pad level and cruise height beyond the normal dimension ceiling. The same request ID reserved after the world began ticking and the operator supplied a valid height. Evidence is in `relocation-height-admission.log`.
- AVI-A03 ran a CH-47 and Cessna 172 concurrently on Forge 14.23.5.2864. Both native orders were active in the same second under separate aircraft, pilot and operation UUIDs. Both transfers completed, and the saved records assigned each aircraft and pilot to its own destination. The second reservation retried with the same request ID during an earlier snapshot write. The first cold startup exceeded the fixture's 90-second window. The longer retry reopened both completed operations with the final candidate and the original loaded aircraft. Evidence is in `forge-aircraft/relocation-forge-concurrent-flight.log` and `forge-aircraft/relocation-forge-concurrent-cold-final.log`.

The Gradle candidate is `build/libs/rdp-military-core-1.0.0.jar`, SHA-256 `DF56A8F6125B71C1E97DF41E1A31B99AFC2CC0E42F1343EAB4AD4FF91C7327C7`. Its bytes match the deployed copy used for the Cleanroom height replay. The Forge concurrent replay used the prior candidate `31399A0AD2F6DBA43033292397947937642D9238978D18F56FDA14ADE126A3AE`. The final source change gives out-of-range cruise height its own admission error. The full suite recorded 198 tests with zero failures, errors or skips. See the [requirements matrix](REQUIREMENTS_MATRIX.md) for the remaining milestone and acceptance gates.

For organizational cargo, qualify an existing depot's physical-to-abstract stock mapping and its inventory receipt boundary. Attach the cargo reservation and destination receipt to the existing relocation fence and shared resource ledger. Replay interruption on either side of unload and verify both physical custody and a single account transfer. The current reduced cargo probe provides the native inventory reference without introducing a resource mapping.

## Funded Field Station window maintenance

M1/M2, M4 and M11 now reuse the Old Factory reservation, dispatch acknowledgment, reconciliation and service event for a second template. The operator entry is `/rdpfieldstation repair`. The station must have a completed RC campaign placement, a saved window anchor, a damaged condition and one available stock unit. The RC configuration is validated against the native template block collection and the placement pins the approved glass block inside its claim. The recorded cell is optional for save compatibility. A completed station without it keeps its previous campaign behavior.

`FundedSiteRepair` owns the shared Rewriter path, and station operations use a distinct one-cell native footprint keyed by operation UUID. The station checks the native plan and commit digests and the loaded block before debiting the reservation permanently, restoring service or publishing its change. The initial campaign placement and actor proof retain their original identity. With a later block loss, the service goes offline and the historic repair remains recorded. This is an opt-in one-time maintenance operation.

The source changes are in `campaign/FundedSiteRepair.java`, `campaign/FieldStation.java`, `campaign/OldFactory.java`, `campaign/AuthoredSites.java`, `simulation/SimulationData.java`, `simulation/SiteRepair.java`, `integration/RegisteredSites.java`, `integration/RcSiteConfig.java`, `integration/RecurrentComplexProvider.java` and `command/FactionCommand.java`. The checks extend `SimulationDataTest.java`, `RcSiteConfigTest.java` and `scripts/verify-factory-repair.mjs`.

The station work order uses the pinned Rewriter `AuthoredStructureAPI.submit(World, NBTTagCompound)` and `status(World, UUID)` interfaces. Recurrent Complex Volts supplies the original placement receipt and reads the source block through `GenericStructure.blockCollection()` and `IvBlockCollection.getBlockState(BlockPos)`.

The Java 8 `test reobfJar` build passed 195 tests with no errors, failures or skips. It produced candidate SHA-256 `46AD6957D01C27A3D18832A161903DCE0FD26372C080E721078E26552C05BE67`. See `build/overhaul-evidence/station-maintenance-final-build.log`. The regressions cover separate role markers, older configurations without repair, refusal of a competing operator and cross-template admission, debit and operation replay, a corrupted pinned cell and persistent block loss.

Reproduce the station scenario with the optional `station` argument to `scripts/verify-factory-repair.mjs` on an already staged disposable server. Its `Outpost` campaign mapping uses the verified local window at `[8, 3, 3]`. The scenario verifies the existing target and neighboring glass in-world, injects the initial damage and stock through operator commands, checks an obstructed refund and a distinct retry, then restarts between native dispatch and receipt observation. Actual transport of the initial stock, live players, representative load and native industrial work remain unverified here.

The final candidate passed the reduced Forge station replay. The obstructing stone remained in-world and stock returned to 2. The funded retry `7bc36ac2-e1cc-35ef-b10b-0523ea17b09e` used Rewriter job `8dd77709-1f42-3331-89f8-2d0b3b8d8ebc` and receipt `dc86dc2dadc1df8d01d826957b72727b930142b9e04cf69a5ead0f0d6ad72fd1`. It settled once after restart with stock 1. The neighbor and campaign placement remained present. The block-loss state survived another restart with simulation digest `7815d86d32b5563cb4dcbaac215516f67885ac498d506aec9c50c434b3ae1c3b`. The final Cleanroom replay produced the same operation and receipt and preserved the second-restart snapshot at `0131413eff505ffb1931b259fae9ffbe7f71a8effa328dc8280fab0fe3ad59e8`. The Forge fixture's saved RC binding, Military snapshot and native journal agree on the pinned cell and show separate campaign and repair receipts. See `build/overhaul-evidence/station-maintenance-final-forge.log`, `station-maintenance-final-cleanroom.log` and `station-maintenance-native-receipts.txt`.

The shared repair runner also passed the Old Factory scenario on Forge before the station-only placement hardening. The final candidate then reopened a copy of that factory's damaged save, preserving stock 1, the missing iron block, the original receipt and the exact snapshot hash. See `station-maintenance-factory-regression.log` and `station-maintenance-final-factory-reopen.log`. Reduced servers still emit the known CustomNPCs wrapper warning and Forge can emit the shutdown diagnostic. Both final station replays and the factory reopen exited successfully.

Next, persist an M4 service request that can target an available registered facility and survive a restart, reusing the operation and authority records. Extend coverage to an interrupted service request and a verified native delivery before treating the facility network as complete.

## Repair dispatch recovery continuation

The Old Factory waits for the origin chunk before creating a durable dispatch fence. If a required chunk unloads, the repair cell becomes occupied, or authorization changes while that fence is being written, the acknowledgment holder can release the lease with `dispatch_skipped`. The one-unit refund follows the existing ownership rules. A subsequent repair creates a new operation. A fence reopened from disk still requires a provider receipt or manual reconciliation because the previous process may have called Rewriter.

The Java 8 build passed `test reobfJar` with 193 tests, no failures, errors or skips. The regression checks publication after a disk acknowledgment, a single refund, rejection by a reopened simulation and rejection of the old acknowledgment after a distinct retry. The strengthened regression passed in the final full run recorded in `build/overhaul-evidence/repair-dispatch-release-final-tests.log`. The candidate SHA-256 is `FC31DE6A2EA7ECFA7254278429A0B42BE85A6AA111B0B4E78BF957B04960992A`. See `build/overhaul-evidence/repair-dispatch-release-build.log`.

The candidate passed the expanded disposable Forge 14.23.5.2864 and Cleanroom 0.6.12-alpha replays. Both preserved an obstructing stone block, refunded the reservation to stock 2, and retained the cancelled operation. After the obstruction was removed, operation `6b03b2ec-049e-3417-87d1-0ae8a8864db0` dispatched exactly once and settled after restart with stock 1. A later block loss suspended service and persisted across a second restart. The final snapshot digests were `36b66319daae270aa3613f31f9420ebce6f8da985415872212292ad529b0e86e` on Forge and `8a248706f07396ca9651147922fe4d0a2e70c14251962ad89095454569b2e544` on Cleanroom. See `build/overhaul-evidence/repair-dispatch-release-forge.log` and `repair-dispatch-release-cleanroom.log`. The live obstruction exercised release before the dispatch fence. Simulated asynchronous acknowledgments cover the skip after the fence. Both reduced profiles still logged the existing CustomNPCs player wrapper error during startup.

The Foundation Field Station was selected as the second maintenance template. Its opt-in window work order is recorded in the continuation above.

## Repair operation and storage continuation

M1/M2 and M11 now share one snapshot for an Old Factory lease, its one-unit debit and its operation. The first attempt references the site. A retry after release references the previous operation, preserving its cancellation. Submission, native receipt, settlement and manual review update the operation alongside the repair. Existing repair rows without a link keep their original recovery rules. New rows with broken links fail the snapshot read. The operator can inspect the resulting record with `/faction operations`.

M4 publishes `FacilityServiceChangedEvent` on the shared bus after the server acknowledges a repair or a loaded-block loss that changes availability. The event carries site, dimension, owner, receipt and current availability. Consumers that start after an event can read `SimulationData.serviceAvailable`. Durable request delivery remains open.

M5 pauses a producing destination when an inbound transfer fills it. Full paused accounts leave the production index. Consumption or transfer out re-enrolls a producer with free storage and a remaining reserve. The regression test saves and reloads the full account before freeing capacity.

The Java 8 Gradle build produced `build/libs/rdp-military-core-1.0.0.jar` with SHA-256 `222E33A6067285CF81B44B2500EFBC5F8EE6FFB026FC83928E164E2358D9D9E9`. After adding acknowledgment coverage, the full suite ran 192 tests with zero errors, failures or skips. See `build/overhaul-evidence/operation-storage-build.log` and `operation-storage-final-tests.log`.

The dedicated replay stops the server after the Rewriter submission and before Military observes its receipt. After reopening it checks a single settlement, the physical block, stock, operation and availability. Removing the block suspends service. A second reopen compares the simulation file hash and checks the missing block. The setup uses an operator-supplied stock delivery and two placed marker blocks. The fixture uses graceful server stops. Hard process termination and full modpack clients remain open.

The `222E33A6` candidate passed this dedicated replay with Forge 14.23.5.2864 and Cleanroom 0.6.12-alpha using the installed Lab Rewriter archive. Both observed one native dispatch and one settlement, one availability edge in each direction, and stock 1 after both reopens. The damage-state snapshots remained unchanged across the second restart at `3f3fad74da2233695a6860543805a9dc56fa9b518f230c0a7821efc864f15277` in Forge and `119df3896223ed526333460e4f27a6440b142985166e3bf79cb0a76e58483ce9` in Cleanroom. Both transcripts are under the loader fixture directories in `build/overhaul-evidence` as `dispatch-run.txt`. The reusable runner passed in a separate Forge world before its obstruction checks were added, with transcript `portable-fixture-run.log`. Prior parallel shutdown timeouts were resolved by giving each loader a separate run and a longer graceful stop window.

Reproduce with Node 24 using `node scripts/verify-factory-repair.mjs <fixture-directory> <java-executable> <server-jar>` against a staged reduced dedicated server with this candidate installed. The runner creates a fresh world and a sibling evidence directory for each invocation. Check the server logs for provider errors independently of the repair assertions.

Next, fund a second registered maintenance template and verify its block and stock receipts under interruption and competing requests. Complete the broader M4 service request lifecycle and M5 producer budget before representative load acceptance.

## Master contract increment 1

- Covered M0, the repair slice of M1/M2 and M11, and the producer indexing slice of M5. See [individual acceptance results](REQUIREMENTS_MATRIX.md).
- `ProviderArchive`, `SimulationRuntime` and `OldFactory` qualify the installed Lab Rewriter for the existing funded repair path. Known native job UUIDs work with either pinned archive. Placement enumeration stays on its separate provider boundary. Check the persisted receipt before updating campaign proof.
- `OldFactory` and `SimulationData` suspend service when the loaded repair block is lost. The repair remains settled and the stock debit remains recorded. `SimulationDataTest` checks mismatched receipt rejection, duplicate loss observation and save reopen.
- `MilitaryResourceData` indexes accounts that still need production work and removes the per-tick copy of the entire account map. Production pauses immediately when storage fills. `MilitaryResourceDataTest` checks consumption before the next tick without banked production. A bounded due queue for active producers remains open.
- Gradle 4.10.3 on Temurin JDK 8u492 passed `test reobfJar` with 189 tests and zero failures, errors or skips. Use the existing V4 build script's provider paths with Java 8 and remove the Java 17 `--add-opens` arguments. The checksum-verified distribution and JDK are cached in `build/overhaul-evidence`. The built JAR SHA-256 is `1B10BF268066FD48B7976B36AE05D482013E043E03474D27B314B153AF5ACD3D`. A separate direct Java 8-targeted compilation also passed 189 tests. The early runtime candidate used that compilation and the original V4 generated Mixin artifacts.
- Disposable Forge 14.23.5.2864 with the standard Gradle JAR and installed Rewriter archive observed one revision-3 job, one committed receipt, `RESTORED` with stock 1 and service available. After cold restart the same command replayed the historical repair with zero new dispatches. Removing the repair block switched to `DAMAGED` with stock 1 and service unavailable. The second cold restart preserved the block loss and historic receipt without a second dispatch. The final snapshot hash stayed `9a6f48638dd8f0fabc78059f1463d1a1f922488231b35113dfd4c0a280421474`. The fixture used operator commands and installed its expected survey and repair markers. See `build/overhaul-evidence/forge-repair-installed/gradle-*.log`.
- Disposable Cleanroom 0.6.12-alpha reproduced the same sequence with the remapped class overlay and installed Rewriter archive. The final snapshot hash stayed `7a5cb605f8893c1ee9ba9614fe0fed8f03a66ce24beee6bd4a5ecb75b921c7c3` across the loss restart. See `build/overhaul-evidence/cleanroom-repair-installed/recovery-*.log`.
- Automatic Lab placement enumeration still lacks `committedPlacements`. Full Lab save, real-client multiplayer, interruption during a native write, and representative performance remained open at this stage. The repair operation and service event were added to the next increment above.

## Previous V4 checkpoint

## Completed in source

- Opt-in recurring checkpoints publish a durable proposed operation at admission. The director rallies eligible groups, waits for loaded authored markers, cooldown and home stock, and creates a distinct encounter with fresh orders. Previous terminal records and handovers remain queryable. Captured authority determines which faction defends the next encounter. Previously commissioned services retain their established owner's authority until a new handover.
- New player contracts link to persistent operations. The contract still owns quest progress and payout authority. Admission, terminal transitions, and reward settlement use the existing atomic simulation snapshot. Older contracts remain readable.
- WarTech player-incident dispatch reserves a durable response slot before invoking the provider. The original site, actor, verified position and current hostile authority gate the request. The player must still be present inside the site when the provider is called. On restart an ambiguous dispatch expires without replay, and a provider request with no observed outcome expires without a completion claim.

## Runtime verification

- The baseline build passed before edits. The final `test reobfJar` run passed 189 tests with zero failures, errors, or skips. Rebuild with `build/v4-evidence/rebuild-v4.ps1`. Candidate SHA-256 `E2D631C941E5D2CA62F29B52CA4A18E4EBA133B0B75A97E695A0DE9421D4B7B1`.
- Disposable Cleanroom logs for the recurring fixture are in `build/v4-evidence/cleanroom-frontline` under `meridian-recurring-v4-*-console.log`. The fixture recorded native contact, withdrawal, tank return after marker loss, capture, relay commissioning, stock delivery, and persisted completion. One surviving guard stalled at a formation anchor and was repositioned by the fixture before capture. The additional rearm replay supplied replacement personnel and stock and advanced the disposable clock through the cooldown. It observed a new engagement and one archived handover with both squad roles reversed.
- The final candidate reopened the second encounter, retained the archived handover and powered relay, and reported one supply unit at each of the two squad homes. The durable player response reservation, expiry, and duplicate fence are covered by automated tests. A native WarTech launch and impact from this change still require runtime verification.

## Modified subsystems

Checkpoint commands, records and decision director, player mission commands and contracts, SimulationData and its owning runtime, and the existing WarTech event scheduler and site authorization boundary. The working tree also contains the Meridian documentation and native McHeliCE checkpoint support changes from the preceding task.

## Remaining and next action

The full overhaul is ongoing. Next, establish a verified placement receipt path on a staged copy of the primary profile. The installed Chunk Rewriter archive lacks `committedPlacements(World, int, int)`, which the disposable fixture's archive provides and Military uses for placement discovery. Then extend the Old Factory prepare, submit and observe path to one funded, protected prefab and verify its debit, world receipt, and interruption across restart. Broader diplomatic integration, native industry and logistics, general construction, anomaly objectives, additional provider roles, scale and multiplayer acceptance remain open.

Primary Lab rollout is gated on copied full-client and copied-save checks plus the reduced dedicated multiplayer replay with real clients. The current run used console-controlled disposable fixtures. A previous full-content dedicated copy encountered client-only dependencies. The primary Lab JAR inspected at the start of this increment was SHA-256 `70F98C51DCC04E89536CEC19FFCB98BDC53DAA0DA9B715CCA17FDD1339D6337D`. No primary files or saves were edited in this increment.
