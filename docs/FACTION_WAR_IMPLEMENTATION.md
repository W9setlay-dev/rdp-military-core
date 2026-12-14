# Faction War and Escalation implementation

The supplied end-to-end specification remains the objective. Overall status is
**PARTIAL**. Work is in `RDP-Military-Core-Release` on
`codex/rdp-military-core-release`. Existing user changes are preserved. No live
Lab JAR, configuration or save has been changed.

## Implemented behavior

- Persistent Overworld scheduler receipts retain pending/active/terminal events,
  deterministic operation identities, revisions and interrupted-dispatch holds.
  Linked events retain their simulation owner. Forge artillery tickets recover
  only for eligible saved active windows. Duration expiry never certifies a hit.
- Escalation is Overworld-owned. Schema 2 imports loaded legacy dimension data
  once using maximum counters and stage unions. Unopened dimensions retain their
  original files. No native history is invented for old entities.
- `ThreatBoard` fuses bounded, expiring radar, visual, acoustic and seismic
  observations. Repeated observations of one sensor type do not manufacture
  corroboration. Friendly IFF conflicts hold targeting. Underground contacts
  require seismic evidence. HBM uses completed powered, unjammed native radar
  entries through the verified `com.hbm.api.entity` API.
- Summarized client alerts contain category, bearing and confidence. Squad reports
  and alerts require local reach or matching powered site radio links. They do
  not confer weapon authority. Optional aircraft warning classes are loaded only
  when McHeli is present.
- Per-dimension `PostureRegistry` persists GREEN/YELLOW/RED/BLACK orders. Confirmed
  hostile tracks raise GREEN to YELLOW; incoming munitions or direct attack raise
  BLACK. Native firing still requires the existing site, crew, service, ownership,
  targeting and provider checks. YELLOW holds weapons.
- `TerrainTrenches` excavates loaded natural terrain, without drops, inside an
  operating owned site. It journals the original blocks, atomically reserves
  finite stock, edits, validates floor and side walls, then settles once. Rollback
  refuses foreign block changes or tile entities. Damaged trenches lose cover.
  New snapshots use stable registry names and metadata. Experimental old numeric
  snapshots remain readable but cannot automatically restore terrain after a
  registry remap. Changed ownership holds settlement for review.
- `PersonnelSavedData` preserves explicitly enrolled crew UUIDs, assignments,
  fatigue, experience and deduplicated mission receipts. Missing/unloaded people
  are not declared dead. Death confirmation observes the final native event.
  CustomNPC boarding rechecks native faction, role, COTH state and ownership;
  disembarking requires a safe position beside a parked aircraft. Empty seats
  retain their commissioning receipt and cannot generate free replacement crew.
- `StrikeLedgerSavedData` separates reusable airframes from sorties, enforces
  configurable concurrency and target-grid deconfliction, and reserves aircraft
  and personnel until native recovery. Cancellation is allowed before ENGAGED,
  including ON_STATION. Landing away from home does not certify recovery.
  Corrupt list element types and duplicate active reservations are rejected.
- Existing McHeli RECON/FPV/CAP paths mirror native phases into the strike ledger.
  CAS/BAI tasking now selects one observed, authorized ground target through native
  Wingman, with finite native gun/rocket/AT missile use and collateral checks.
  Reconnaissance cannot inherit Wingman's global automatic hostile selector.
  CAS now has native flight/finite-release/home-recovery and separate-JVM reopen
  acceptance. BAI uses the same adapter but has no separate scenario acceptance.
- Actual native guided-missile launches can trigger trained crew flare reactions.
  The installed field is `antiFlareCount`; missing/changed native APIs disable or
  conservatively delay automatic handling. No ammunition or fuel is restored.
- Native defense nodes cap concurrent flights and require an observed miss before
  a second shot. Missing flight bodies retain reservations; no timer invents a
  kill. Loaded flight bodies are reacquired after launcher/entity load ordering.
- `FrontlineModel` derives friendly/contested/hostile zones from owned sites and
  current observations. Supply orders hold at observed hostile corridors until
  an escort is together with the courier. This does not yet implement composite
  vehicle convoys; the separate `ConvoyActor` path below now implements those leases.
- `ValidatedSavedData` prevents Forge `MapStorage` from caching a failed decode as
  writable empty history. Scheduler, escalation, sorties, personnel, posture and
  strikes use this guard. Corrupt files hold the affected feature without overwrite.
- Shared admission counts linked events, legacy scheduler reservations, strike
  ledger leases and composite cargo operations, including unresolved reservations.
  Same-tick provisional admission prevents independent owners overbooking a slot.
- Operator reconciliation distinguishes verified native parking from policy
  retirement. Neither path invents successful missions, kills, replacement bodies
  or refunds. Late crew recovery checks its unresolved receipt. Version-one stale
  `OperationMost/Least` crew tags from earlier releases are normalized on read.
- `ConvoyActor` keeps composition/progress in the existing command vehicle NBT:
  one command, 1-3 escorts, 2-6 cargo vehicles, optional radar member. The atomic
  simulation owner debits cargo once and credits only observed destination cargo
  positions. Existing native tank-chassis vehicles and pilots are leased; no
  replacements spawn. The native movement hook handles spacing, loaded collision
  checks, player takeover, missing-member/fuel/crew holds, threat holds and convoy
  capacity. Native last-mile movement, obstacle hold, interrupted cargo and cold
  reopen/arrival passed. Automatic empty return now retains a second movement
  receipt reserved atomically with cargo; delivery activates it without another
  stock debit. The same empty fleet must physically return before that receipt
  completes. Native delivery and empty-return acceptance passed in separate JVMs.
  New reservations also retain the original composition and route in the same
  atomic snapshot as the cargo debit. `/factionwar convoy restore <request>` can
  restore missing entity journals only onto all original, loaded, intact, parked,
  authorized bodies. It holds movement until an explicit resume; it never changes
  stock. Durable reservations hold a member whose entity lease is missing and
  prevent another convoy from leasing it. This additional recovery path still
  has paired native cold-restore/delivery/empty-return acceptance after correcting
  forward route reconstruction (December 14 evidence below). Long highway and complete mobile
  defense acceptance remain open. Operation faction is immutable across site
  capture; old records with unknown faction conservatively consume shared limits.
- The exact installed Lost Cities Reanimated archive exposes
  `planning().highways.getHighwayInfo(x,z)` and `BuildingInfo.groundLevel`. A bounded
  optional adapter uses loaded chunks and validates real deck blocks. A crossing
  on different levels does not create a road connection. Long routes hold when no
  verified loaded highway exists. Short last-mile travel uses native collision
  checks. Mobile native radar/SPAAG coverage and automatic convoy planning remain
  incomplete; recording a radar role does not confer a sensor capability.
- Faction action receipts drive tiers 0-4; time alone never increases them.
  Research, strikes, checkpoint handovers and asset attacks have deduplicated
  evidence. Observed hostile force weights now influence deterministic weighted
  selection among existing eligible linked-event responses alongside learned
  outcome weights. Observations expire; they do not grant assets, provider
  readiness, ammunition or escalation points. Full autonomous tier/package
  planning remains open. Existing five campaign classes remain in place.

## Operator interface

`/factionwar` requires permission 2 for inspection and 4 for mutation:

- `status`, `contacts <faction>`, `faction <faction>`
- `posture <site-uuid> [GREEN|YELLOW|RED|BLACK]`, `reload`
- `trench list`, `trench dig <site> <request> <min x y z> <max x y z> confirm`,
  `trench reconcile <request>`
- `crew <uuid>`, `crew-board <npc> <aircraft> <seat>`,
  `crew-leave <aircraft> <seat>`
- `strikes [uuid]`, `cancel <uuid>`, `task-air <aircraft> <target> CAS|BAI`
- `reconcile <operation> parked|retire`
- `convoy start <request> <destination-site> <units> <command> <escort-UUIDs> <cargo-UUIDs> [radar-UUID]`
- `convoy status|halt|resume <command>`, `convoy restore <request>`, `highway <x> <y> <z>`

`config/rdp-military-core/v3/war-policy.json` installs only when absent. Reload
validates the full candidate before publishing it. Existing linked and legacy
scheduler limits and new strike-ledger limits use this policy; they retain
separate lifecycle owners while sharing aggregate admission. Category limits
apply per faction across dimensions; the dimension cap remains shared. Target-grid
admission now checks linked operations, legacy receipts and aircraft sorties,
including same-tick provisional reservations, unknown active targets and terminal
cooldowns. Legacy receipts preserve their selected target and new timestamps;
old terminal records do not receive fabricated historical timestamps. Native
acceptance of the combined scheduler changes remains open. Legacy direct HBM,
WarTech cruise/Iskander/loitering and non-MQ9 munition salvos now journal every
native body before dispatch and retain shared reservations until every original
body supplies a native impact callback. Missing bodies never imply success.
Observation expiry (configured duration, or a bounded 72000-tick window for
zero-duration flights) and partial dispatch hold RECONCILE_NEEDED. Aircraft
packages and launcher tasks retain their separate lifecycle gaps.

## Verification and outstanding gates

The latest completed fullPack suite has **356 tests, zero failures/errors and one
optional skip**: `build/full-war-final-suite-20261214.log`.
Release/fixture reobfuscation and release bytecode verification passed in
`build/full-war-convoy-forward-recovery-20261214.log`. Final candidate SHA-256:
`D7820CCFDA13113B31B03EE9EE80C1588B3E8F02090041884A02220D7ACA7019`.
The unreadable-history callback guard also passed eight focused scheduler-storage
tests in `build/full-war-scheduler-flight-final-20261214.log`.
Native convoy escort combat and generated highway routes still need their
matching acceptance evidence. The original full empty return passed below.
The test worker is explicitly bounded to 256 MiB using the ignored local init
script `.gradle/full-war-small-tests.gradle`; an earlier unbounded test JVM hit
host memory exhaustion, and the smaller run passed.
The earlier 337-test native CAS candidate SHA-256 was
`544C717B5F8B975814208FDCE3471B661046CEC9C36088349B668F0360C728CD`.

Disposable terrain/stock/personnel/posture initial and separate-JVM reopen passed:
`build/release-evidence/full-war-20261213/warfare-2026-12-13T13-45-40-971Z-evidence.json`.
This used an earlier candidate. It proves that scenario only, not native aviation.

Layered native defense initial and separate-JVM reopen passed:
`build/release-evidence/full-war-20261213/air-defense-legacy-2026-12-13T15-07-57-899Z-evidence.json`.
This includes Tor/Pantsir/Patriot native release/finite ammunition, HBM native
pad release, actual target destruction and production receipt, inter-layer
reservation, crew/identity revocation and cold identity/ammo preservation.
Earlier intermittent guidance denial remains in the preserved failed run logs;
this evidence is scenario acceptance, not a general combat soak claim.

Native CAP initial and separate-JVM reopen passed:
`build/release-evidence/full-war-20261213/air-defense-cap-2026-12-13T15-24-52-304Z-evidence.json`.
Native AA release reduced ammunition 6 to 5, crew loss revoked acquisition and
guidance, and restart preserved the same airframe/release count/ammunition.

Native CAS initial and separate-JVM reopen passed:
`build/release-evidence/full-war-20261213/air-defense-cas-2026-12-13T15-53-39-236Z-evidence.json`.
Actual flight, two finite native weapon uses, physical home landing, one career
award and same reusable frame were observed. Cold reopen preserved the recovery,
ammunition and career without duplicate credit. This fixed a native returning
helicopter that had physically parked but previously timed out awaiting order removal.

Native composite convoy initial and separate-JVM reopen passed:
`build/release-evidence/full-war-20261213/air-defense-convoy-2026-12-13T21-03-49-333Z-evidence.json`.
Candidate SHA-256:
`9D1F88123B3AAAD57DF88EBFFAD5C8794A1777A29E000B74FBDB57103C183926`.
Four real MXT-MV tank-chassis vehicles moved, braked intact at a stone obstacle,
kept cargo reserved, reopened with original UUIDs/fuel/halt and obstacle intact,
then physically arrived after the fixture removed its obstacle. Origin stock
remained 24 and destination received exactly 8. An earlier failed run exposed
insufficient braking lookahead; native collision had destroyed the command car.
The fix scans ahead 16 blocks and excludes the predecessor's stopping space.
This is a short last-mile route in the reduced server, not a generated Lost
Cities highway or a mobile radar/SPAAG combat acceptance claim.

Native cargo delivery plus full empty return initial and separate-JVM reopen passed:
`build/release-evidence/full-war-20261213/air-defense-convoy-2026-12-13T21-49-42-057Z-evidence.json`.
Candidate SHA-256:
`68680E796070D2F1E012EC213CB727AAB209761C6E0B83D770CB5DAE96D64FAE`.
The same four vehicles physically returned home after delivering cargo. The
movement reservation remained active until every original vehicle was home;
stock stayed 24 at origin and 8 at destination without repeat credit.

The CustomNPC CAS pilot initial and separate-JVM reopen passed:
`build/release-evidence/full-war-20261213/air-defense-customcrew-2026-12-13T21-43-41-270Z-evidence.json`.
Candidate SHA-256:
`CB49FC040985D053A052B8790D0359462BF451B815DE271AE2CF65D3C9942231`.
The original generated pilot disembarked alive. An explicitly enrolled CustomNPC
occupied the native seat, flew CAS, spent ammunition, recovered with one career
award, and reopened with the same UUID, seat and native faction binding. Native
boarding now publishes the binding before invoking the mount guard and restores
it on rejection; cold passenger restoration checks saved identity before bodies
join the loaded table. Finished tasks clear both halves of their native UUIDs.
The disposable server requires `spawn-npcs=true`: vanilla `WorldServer` removes
`INpc` bodies when false. The temporary diagnostic injection was removed after
the call trace proved that fixture configuration cause.

Native zero-duration scheduler missile initial and separate-JVM reopen **PASS**:
`build/release-evidence/full-war-20261213/air-defense-scheduledstrike-2026-12-14T12-15-36-212Z-evidence.json`.
Candidate `D172D4837A86465DD79E3CD852FBDB0AB8F69526CAC75914DA95526CBB84834A`.
One actual WarTech Tomahawk retained its operation reservation while in flight,
reopened with its original projectile UUID, supplied the native impact callback,
completed, and rejected duplicate phase-trigger replay. Both JVMs exited zero.
This does not establish every missile variant, a confirmed target kill, a salvo,
launcher-task ownership, or the complete combined scheduler acceptance.

December 14 interrupted entity-journal native convoy run: **FAIL overall**.
`build/full-war-native-convoy-journal-20261214-run2.log`, candidate
`FBB4668A129DEF00157922F45C82061D132DD1A27A290D5CF9144BE634602B86`.
The original four chassis/finite fuel survived cold reopen; the operator restored
the missing journals without replacements or a stock write. Native delivery
settled exactly once (origin 24, destination 8). During empty return, two surviving
chassis had native AcDamage 43 and 99 and retained fuel and living pilots; a third
member was absent. Collision damage is the current explanation, not a proved
complete trajectory. The return reservation remained RESERVED, without fabricated
recovery. The runner timed out and exited nonzero; it did not certify acceptance.
Read-only saved-data extracts are under
`build/release-evidence/continuation-20261214/convoy-failure-world-data.json` and
`convoy-failed-run-entities.jsonl`.
Use Forge 2859 for this disposable root: installed Lost Cities rejects 2847.
The restore algorithm selected the nearest waypoint, which can be behind a
vehicle between endpoints. It now selects the forward endpoint of a unique
nearest route segment; repeated/crossing ambiguity and positions more than 16
blocks from the route refuse restoration. Existing command journals retain
their saved cursor. The matching native rerun is required before claiming this
fix resolves the observed damage. The fresh rerun below supplies that scenario's
acceptance, while the failed run remains preserved.

Corrected lost-journal convoy initial and separate-JVM reopen **PASS**:
`build/release-evidence/full-war-20261213/air-defense-convoy-2026-12-14T12-20-44-223Z-evidence.json`.
Candidate `D7820CCFDA13113B31B03EE9EE80C1588B3E8F02090041884A02220D7ACA7019`.
The same four native vehicles moved, braked at the real obstacle, and were saved
with the command journal and one member lease deliberately removed. Cold reopen
held the original reserved member; operator restoration reattached the original
bodies and stayed halted until explicit resume. Forward movement, finite cargo
delivery (24 origin, 8 destination), and physical empty-fleet return then passed;
the recovery receipt completed only after all original members reached home.
Both JVMs exited zero. This remains a short last-mile scenario, without generated
highway, mobile radar or escort combat acceptance.

### Generated highways and radar continuation — December 14

The old highway fixture failed because none of its 625 loaded spawn candidates
contained native highway metadata. It now uses public native hub/route metadata
to select a road, generates only its disposable test footprint through Lost
Cities, and moves that disposable world's spawn for cold reopening. It never
paves the generated road. Production `LostCitiesHighways` still checks only
loaded chunks. The exact provider remains SHA-256
`12BE287E6358D6C58E4BCDD0BA2998B861501BEB71D817B23C95E1AC5BB9BBB9`.

Native road testing exposed two controller defects: return heading changes
while coasting could leave the deck, and the leader's truncated collision scan
could miss an obstacle just before a waypoint. `ConvoySteering` brakes before
large heading changes and uses native reverse only when the chassis supports
it; leader scans now include the entire waypoint. Follower stopping distance
was increased after a cold restoration correctly refused a missing original
pilot. No replacement pilot or cargo success was fabricated. Failed runs remain
in `build/highway-native-setup-run-20261214.log`,
`build/highway-braking-native-20261214.log` and
`build/highway-full-goal-native-20261214.log`. Road metadata, deck rejection,
actual movement and an intact obstacle passed. The later
`build/highway-spacing-native-20261214.log` restored all original pilots but
failed when the lead vehicle coasted past the destination before cargo entered.
Dispatch now validates loaded parking for the entire column at both sites,
uses separate positions along the local road approach, and begins final braking
from observed native speed. It never sets a vehicle's physical position or
fabricates cargo arrival.

PASS: corrected generated-highway initial and cold-reopen scenario:
`build/release-evidence/full-war-20261213/air-defense-highwayconvoy-2026-12-14T13-02-09-731Z-evidence.json`.
Both JVMs exit zero. Native metadata/physical deck and no production chunk
generation, intact obstacle braking, original four vehicles/authorized pilots,
lost-journal restoration, 24/8 exactly-once stock and actual same-fleet empty
return passed. Candidate
`7CF68C1AD3B3179D8E9D09A4F61DE57E216FF2EAF43F24824E842F5940BD43D8`;
fixture `A900E29A120BAF320FC1BADE7A9430B946AEA450BAC08052A55DF183AA3BD77B`.
This is one short native generated road leg, not an acceptance of long routes,
every crossing/bridge/deck, every chassis, or native escort combat.

PASS on the same final candidate: ordinary flat-road lost-journal convoy
regression, both JVMs exit zero:
`build/release-evidence/full-war-20261213/air-defense-convoy-2026-12-14T13-06-41-408Z-evidence.json`.
Native movement and intact obstacle, original fleet/crew restoration, 24/8 stock
and actual empty return passed with the new column parking/steering policy.

`MobileRadarState` records dimension, horizontal position, observed time and
stationary history in the original entity NBT. Fresh native observations are
separate from the infantry contact-scan budget. Movement, power loss, a dimension
change or observation gap restart spinup. Missing/stale observations hold coverage;
corrupt history is preserved and held. The existing `convoySpinupTicks` setting is now
used; optional `movingRadarPercent` defaults to 25 (0–100), and existing policy
files that omit it remain valid. Native readiness/power and explicit asset/site
authority remain required. Core network telemetry, dominance and site vehicle
acquisition use the effective range; this is not acceptance of a moving convoy's
entire native radar/launcher/crew chain.

PASS: native radar power loss/restoration, controlled displacement, unenrolled
and wrong-faction negative controls, original UUID/finite power, and unfinished
spinup across two JVMs:
`build/release-evidence/full-war-20261213/air-defense-mobileradar-2026-12-14T13-08-34-215Z-evidence.json`.
Both JVMs exit zero. Candidate
`7CF68C1AD3B3179D8E9D09A4F61DE57E216FF2EAF43F24824E842F5940BD43D8`.
This fixture deliberately moves an actual native radar to exercise observation
policy; it does not demonstrate autonomous native radar convoy movement.
Accepted archives and failed-world extracts are preserved under
`build/release-evidence/highway-continuation-20261214/`.

PASS: fullPack 364 tests, zero failures/errors, one optional skip; release
bytecode verification, build and fixture reobfuscation in
`build/war-highway-radar-accepted-build-20261214.log` and
`build/highway-native-parking-build-20261214.log`. Final candidate is the
accepted highway hash above, also accepted by the final radar and flat-road
regression runs. Radar observation rejects client/off-thread access.
The exact native-tested archive is
`build/release-evidence/highway-continuation-20261214/highway-accepted-candidate.jar`.
The subsequent full build produced container SHA-256
`BD6FD1374AECF85E3678659F33383B6F19AAA5446BCC85A7367C35195C442FBC`;
all 756 ZIP entry contents match the accepted archive exactly. Verification:
`build/release-evidence/highway-continuation-20261214/archive-equivalence-20261214.json`.
Client, two-player and full-modpack gameplay remain NOT_RUN.

Still required by the full specification:

- Complete native BAI/SEAD, strategic strike, escort/tanker,
  transport/MEDEVAC packages, long-range flight corridors and recovery.
- Complete dominance scoring, adaptive task selection and faction tier behavior.
- Complete long highway/crossing routes, native escort combat and mobile defense, engineering,
  mines/hazards, sniper relocation, armor/infantry coordination, shoot-and-scoot.
- Full native RWR/passive contact ingestion, mobile communications/power testing,
  defense-flight archive/reconciliation and combined scheduler acceptance.
- Client/two-player, scale, performance and soak acceptance, plus complete
  optional-provider failure scenarios. No full-system release is claimed.

Prior scheduler evidence remains under
`build/release-evidence/war-foundation-20261213-final/`. A later installation must
back up its save: older binaries cannot safely consume the new persistent data.
No power-loss durability guarantee or live-save acceptance is claimed.

## Underground Interception Drill — 2026-12-14

The previous faction-war work is checkpointed as `fef6dd1`. UID is a separate
change: physical faction sensors/launchers, permission-aware seismic contacts,
finite stock and a persisted core drill with a scoped native HBM mining charge.
The site/command/config contract and verification limits are in
`UNDERGROUND_INTERCEPTION_DRILL.md`; baseline/config drift is in `UID_BASELINE.md`.

Java 8 fullPack build and release checks PASS, 383 tests, zero failures/errors/
skips using the corrected configuration candidate. Reduced-server initial/cold
JVM pair PASS at `build/release-evidence/uid-2026-12-14T14-26-30-776Z/evidence.json`.
Candidate SHA-256: `46BA1E09C06DD440DEC620F54B0ABD9DEFC5A93A87D7498EC5C8356AD70CA510`.
No live Lab promotion, client/two-player or complete water/movement/provider-
failure runtime acceptance is claimed. The full faction-war design remains PARTIAL.
