# Master contract requirements and evidence

## Lab release candidate

| Check | Status | Evidence |
| --- | --- | --- |
| AFA-M1, AFA-A01 through A04 | PARTIAL | Reduced Cleanroom on the current Lab McHeliCE archive observed helicopter and fixed-wing relocation and cold reopen in separate runs. Concurrency and additional activity types remain open. |
| AFA-M2, AFA-A19 | RUNTIME_VERIFIED for save compatibility | A Zodiac enrolled under the previous archive reopened with the current archive, preserving ownership and UUID. Naval navigation remains open. |
| AFA-M6, AFA-A05 through A08 | PARTIAL | Read-only inspection checked stable ammunition and the hardpoint summary. Native use, reloading and player handoff remain open. |
| AFA-M18, AFA-A23 | TEST_VERIFIED | Pending membership, withdrawal, exact-match approval and committed membership round-trip through player capability serialization. |
| Build and package | TEST_VERIFIED | Java 8 full-pack build and reobfuscation passed all 210 tests. The staged archive retained all 310 installed runtime classes. |

## AFA equipment observation — 2026-12-01

| Requirement | Status | Evidence and remaining work |
| --- | --- | --- |
| AFA-M1/M6 loaded native equipment inspection | PARTIALLY_IMPLEMENTED | `/faction native vehicle <dimension> <entity-uuid> [page]` reads fuel, bounded inventory occupancy, magazine, reserve and cooldown state. Exact Lab McHeliCE AH-1Z replay preserved ten seeded rounds and 80 fuel across repeated observations. It rejected invalid pages/UUIDs, an absent entity and an unloaded dimension. See the current implementation checkpoint for logs and candidate hash. Native firing/reload/service and representative model coverage remain open. |
| Optional provider absence | RUNTIME_VERIFIED for command isolation | Reduced Forge 2864 booted without McHeliCE and returned native-state unavailable. Inherited CustomNPCs diagnostics remain; this is not whole-profile acceptance. |

## Build and quest acceptance

| Requirement | Status | Evidence and remaining work |
| --- | --- | --- |
| IDE core profile without local mod APIs | TEST_VERIFIED | Default `coreOnly` Java 8 `build` and 76 selected tests pass (0 failures, errors or skips); `jar` is skipped. The profile intentionally excludes native adapters and cannot package a deployable JAR. |
| Strict full-pack profile | TEST_VERIFIED | With the exact current Lab API JARs, Java 8 `test build` passes 207 tests (0 failures, errors or skips); candidate SHA-256 `122C1D029EA8ECF9C2A5280DEA64AF2C4B6EDC967BA54AB1620BBEF218EA9994`. A no-properties invocation also fails early on the missing required `rdpCoreJar`. Build evidence is not runtime acceptance. |
| Current FTB Quests mirror | STATIC_VERIFIED | Installed FTB Quests 1202.9.0.15 archive and the source mirror were inspected. The mirror uses the built-in `gamestage` task with no rewards. Military Core/GameStages remain authoritative. No runtime quest acceptance is claimed here. |
| Legacy BetterQuesting 4.3.2 | EXCLUDED | The custom task and smoke fixtures are isolated under `src/legacyBetterQuesting`; they are not in the current artifact or current quest path. |

## Ground readiness milestones

| Requirement | Responsibility | Status | Evidence and remaining work |
| --- | --- | --- | --- |
| GRD-M0 | Baseline and assessment | TEST_VERIFIED | All 14 aviation edits matched before the ground baseline compile correction. Inventory and prior runtime evidence reviewed. |
| GRD-M1 | Territory and facility state | TEST_VERIFIED | Site readiness uses registered bounds, saved ownership and observed services. Native territory handover replay remains open. |
| GRD-M2 | Ground personnel | IMPLEMENTED | Readiness shows enrolled, committed, retired, and COTH-impaired personnel. Ground assignment and ammunition replays remain open. |
| GRD-M3 | Native equipment registry | IMPLEMENTED | Reports registered assets and verified loaded McHeli models. Further provider-backed functional readiness remains open. |
| GRD-M4 | WarTech native capabilities | IN_PROGRESS | Exact archive pinned and live registries enumerated in reduced Cleanroom. Native results and state reconciliation remain open. |
| GRD-M5 | HBM industry | IN_PROGRESS | Reduced Cleanroom observed native power, garrison gating and 750 mB of native extraction. Throughput, reserve depletion and wider industry remain open. |
| GRD-M6 | Shared service requests | TEST_VERIFIED | Durable requests correlate with authorized repair or aviation operation receipts. Other service categories remain pending. |
| GRD-M7 | Ground vehicles | IN_PROGRESS | Inherited McHeli ground controls and verification. Native parking, cargo and maintenance gates remain open. |
| GRD-M8 | Ground and aviation | IN_PROGRESS | A Cleanroom transport request settled from observed native CH-47 parking. A personnel request with a manifest passed the persisted simulation test. Other provider and service workflows remain open. |
| GRD-M9 | Cargo, personnel and transactions | IN_PROGRESS | Personnel settlement is inherited and linked to service requests. Ledger-backed cargo is open. |
| GRD-M10 | Facility compatibility | IN_PROGRESS | Inherited native behavior retained and evidence audited. Expanded runtime coverage remains open. |
| GRD-M11 | Confrontation outcomes | IN_PROGRESS | Existing checkpoint, incident and player-response ownership boundaries retained. Combined native outcome replay is open. |
| GRD-M12 | SRP, SCP and Reality Defense | BUILD_VERIFIED | Site personnel observes the registered COTH effect. SRP transformation, dispatcher, SCP and Reality Defense gates remain open. |
| GRD-M13 | Construction and recovery | IN_PROGRESS | Existing funded Old Factory and Field Station repairs can be linked. General funded construction remains open. |
| GRD-M14 | Persistence and unloaded execution | TEST_VERIFIED | Linked request state and historical association restore from the same operation journal. Representative unload tests remain open. |
| GRD-M15 | Full-system verification | IN_PROGRESS | Reduced Cleanroom replay prepared. Copied full Lab and client acceptance remain open. |
| GRD-M16 | Performance and regression | IN_PROGRESS | 205-test baseline and 207-test candidate passed. No representative workload or tick budget result. |
| GRD-M17 | Completion audit | IN_PROGRESS | Every requirement has a tracked evidence gate. |

### Ground readiness acceptance

| Requirement | Scenario | Status | Evidence and remaining work |
| --- | --- | --- | --- |
| GRD-A01 | Operational facility | IN_PROGRESS | Live airfield and HBM reports distinguish the facility record, native personnel, aircraft and storage. End-to-end facility operation and handover coverage remain open. |
| GRD-A02 | Decorative equipment | RUNTIME_VERIFIED | In reduced Cleanroom, the pumpjack block without a native controller tile gave no machine. A real pumpjack controller gave live power and tank status. |
| GRD-A03 | Persistent native ownership | IN_PROGRESS | Inherited proofs exist. Confirm against the ground candidate. |
| GRD-A04 | Existing native facility behavior | IN_PROGRESS | Inherited ground gameplay remains on its provider. Reduced ground replay is open. |
| GRD-A05 | Local incident and formal war | IN_PROGRESS | Existing separate ownership and scenario policies. Ground candidate replay is open. |
| GRD-A06 | Industrial readiness | RUNTIME_VERIFIED | Reduced Cleanroom distinguished missing, unpowered and garrison-gated machinery, then observed actual oil extraction in the native tank. |
| GRD-A07 | Duplicate production transactions | IN_PROGRESS | Existing abstract receipt coverage. Native output remains in HBM tanks. |
| GRD-A08 | Persistent personnel assignment | TEST_VERIFIED | Same crew and passenger IDs settle carrier relocation and associated request. |
| GRD-A09 | Native ammunition reload | NOT_STARTED | Requires live Techguns and McHeli provider tests. |
| GRD-A10 | Ground vehicle ownership | IN_PROGRESS | Inherited native ground fixture evidence. Candidate replay remains open. |
| GRD-A11 | Ground and aviation mission identity | RUNTIME_VERIFIED | Cleanroom settled a shared transport request using one linked native CH-47 operation after parking. |
| GRD-A12 | Exactly-once cargo resource delivery | NOT_STARTED | Physical custody and ledger bridge remain open. |
| GRD-A13 | Unavailable provider request | TEST_VERIFIED | An unlinked request expires across reopen without side effects. |
| GRD-A14 | Duplicate service callback | TEST_VERIFIED | Repeated and competing links cannot reuse one provider operation. |
| GRD-A15 | WarTech installed registries | RUNTIME_VERIFIED | The pinned provider registered ground vehicles, UAV, artillery, site equipment and fabricators in reduced Cleanroom. See the integration registry. |
| GRD-A16 | Exactly-once WarTech outcome | NOT_STARTED | No verified Military Core result-receipt contract. |
| GRD-A17 | Unsupported integration | TEST_VERIFIED | The service coordinator refuses incompatible provider operations. |
| GRD-A18 | Player-operated equipment | NOT_STARTED | Real-client inspection of the ground candidate remains open. |
| GRD-A19 | SRP personnel effect | RUNTIME_VERIFIED | Applying the pinned native Call of the Hive effect changed the same enrolled engineer from operational to suspended in reduced Cleanroom. |
| GRD-A20 | SRP transformation identities | NOT_STARTED | Requires the installed native transformation and dispatcher fixture. |
| GRD-A21 | SCP and RDP facility availability | NOT_STARTED | Needs facility-scoped provider observations and runtime replay. |
| GRD-A22 | Independent factions | IN_PROGRESS | Existing authority checks. Concurrent ground fixture remains open. |
| GRD-A23 | Funded recovery | RUNTIME_VERIFIED | Forge replayed interrupted Old Factory repair, linked recovery to its single native receipt and verified one stock debit. |
| GRD-A24 | Unloaded identity | IN_PROGRESS | Inherited lifecycle and ground request restore coverage. Live chunk unload gate remains open. |
| GRD-A25 | Permanent asset loss | RUNTIME_VERIFIED | The registered oil guard became retired after native entity death and stayed retired across the Cleanroom cold restart. Inherited CH-47 proof covers the retired-aircraft UUID. |
| GRD-A26 | Representative server budget | NOT_STARTED | Requires measured baseline and candidate using matching world and workload. |

## Unified aviation milestones

| ID | Current evidence and next gate |
| --- | --- |
| AVI-M0 | TEST_VERIFIED for the isolated snapshot. All 35 changed Overhaul files matched before edits. Java 8 focused build completed. |
| AVI-M1 | RUNTIME_VERIFIED for reported capabilities of CH-47 and Cessna 172 in reduced Cleanroom. Native use of racks and cargo remains open. |
| AVI-M2 | TEST_VERIFIED for existing UUID backfill, retirement and reservation. Persistent general crew and maintenance services remain in progress. |
| AVI-M3 | RUNTIME_VERIFIED for two CH-47 relocations using the same aircraft. Cold restart and duplicate request replay passed. Player handoff remains open. |
| AVI-M4 | RUNTIME_VERIFIED for Cessna 172 on reduced Forge and Cleanroom continuous-runway fixtures, including native taxi, takeoff, approach, parking and cold restart. Additional aircraft and full-profile acceptance remain open. |
| AVI-M5 | IMPLEMENTED for player, external Wingman and UAV ownership checks on site sorties and the relocation controller. Multiplayer handoff remains open. |
| AVI-M6 | RUNTIME_VERIFIED for a single native relocation, one settlement and idempotent request replay. Other mission categories remain open. |
| AVI-M7 | IMPLEMENTED in part for registered facilities, pinned native markers and an existing pilot lease. Additional services and crew roles remain open. |
| AVI-M8 | NOT_STARTED for independent configurable aviation service profiles. |
| AVI-M9 | NOT_STARTED for aviation-specific native scenario association and accounting. |
| AVI-M10 | RUNTIME_VERIFIED for an enrolled Techguns passenger and for CH-47 native inventory carriage. Vehicle racks and organizational cargo accounting remain open. |
| AVI-M11 | IMPLEMENTED in part for the local dimension altitude and loaded-chunk checks. Long-distance abstract flight and Cubic Chunks acceptance remain open. |
| AVI-M12 | NOT_STARTED for native Reality Defense and containment services. |
| AVI-M13 | RUNTIME_VERIFIED for native Call of the Hive pilot admission with SRParasites 1.10.9. Transformation and dispatcher reconciliation remain open. |
| AVI-M14 | BLOCKED pending a supported moving-multiblock provider. |

## Strike and escalation acceptance

| Requirement | Status | Evidence and remaining work |
| --- | --- | --- |
| STRK-01 RDUC Iskander | IN_PROGRESS | Event type, native entity construction, owner/target/armed API calls, and shared-coordinate configuration are implemented. Static provider evidence only; native movement, impact, resource use, durable receipt, and restart replay remain NOT_RUN. |
| STRK-02 Chaos Geran-2/Geran-5 | IN_PROGRESS | Faction-owned recon/player-response defaults and configured target selection have focused unit coverage. Native launch and outcome remain NOT_RUN. |
| STRK-03 Chaos artillery | BLOCKED | Bundled event is disabled because the inspected MobileArtillery path exposes no verified firing API or outcome receipt. |
| STRK-04 Site-owner Grad/Smerch | IN_PROGRESS | Existing dispatch restricts to active registered assets owned by the event faction/site and checks variant/inventory. Provider acceptance is not a native volley or impact receipt; durable ammunition settlement remains open. |
| STRK-05 AI escalation and player response | IN_PROGRESS | Verified incidents can start a persistent war review. Unit tests cover autonomous declaration. Reduced Cleanroom verified operator transitions and cold restart. Recon schedules, ordinary-player multiplayer, and autonomous native outcomes remain open. |
| STRK-06 Scoped-contract player cooperation | NOT_STARTED | No strike authorization path tied to a player mission/contract and exact site/faction permissions has been implemented. |
| STRK-07 Exactly-once native strike operation | NOT_STARTED | No persistent autonomous strike journal/native receipt reconciliation for duplicate callbacks, save/reload, or chunk unload. |
| STRK-08 Current modpack acceptance | PARTIAL | Rebuilt candidate and seven event defaults are installed in both the save-free staging clone and the explicitly authorized active modpack folder. The original 11 active event overrides remain preserved. Static validation passes; post-install startup/native behavior is NOT_RUN. Profile Forge metadata says 14.23.5.2859 but source build remains pinned to 14.23.5.2847; the 2859 userdev artifact was unavailable. Active site-map rejection and config drift remain unresolved. |
| AVI-M15 | IMPLEMENTED in part for finite fuel admission, native fuel exhaustion handling and permanent asset loss. Abstract ledger migration preserves historical receipts. Ledger-backed aircraft replenishment and maintenance remain open. |
| AVI-M16 | NOT_STARTED for combined multi-faction acceptance. |
| AVI-M17 | IN_PROGRESS. Focused persistence tests pass. Native acceptance, load benchmarks and full-profile multiplayer remain open. |
| AVI-M18 | IN_PROGRESS. Continue through the remaining gates before issuing a completion verdict. |

### Aviation acceptance evidence

| ID | Scenario | Result |
| --- | --- | --- |
| AVI-A01 | Repeated flights on one helicopter asset | RUNTIME_VERIFIED. The same CH-47 and pilot settled two relocations and remained enrolled after each restart. |
| AVI-A02 | Fixed-wing native controller | RUNTIME_VERIFIED for Cessna 172. Native takeoff, circuit, touchdown, taxi-in, observed parking and cold restart passed. |
| AVI-A03 | Concurrent helicopter and fixed-wing flight | RUNTIME_VERIFIED. Native CH-47 and Cessna 172 orders overlapped on Forge and each completed with its own aircraft, pilot and site. |
| AVI-A04 | Direct player takeover and exit | BUILD_VERIFIED for the movement handoff hook. Live entry, exit and resumption remain open. |
| AVI-A05 | Passenger occupancy | RUNTIME_VERIFIED for an enrolled NPC in native seat 3 during the CH-47 return. Real-player passenger and pilot handoff remain open. |
| AVI-A06 | Transport enrolled personnel | RUNTIME_VERIFIED for the enrolled Techguns actor. The same passenger UUID disembarked and moved to the destination site with one record. |
| AVI-A07 | Cargo transfer | IN_PROGRESS. A fixture transferred four native items from an origin chest through the CH-47 to the destination chest. Organizational resource credit remains open. |
| AVI-A08 | Interrupted cargo | IN_PROGRESS. Normal cold restarts before and after fixture unload preserved the four items without a second copy. An interruption during the organizational debit and credit still needs a workflow and replay. |
| AVI-A09 | Native fuel | RUNTIME_VERIFIED in the reduced AH-1Z patrol. Fuel fell from 600 to 593 on the first returning sortie. |
| AVI-A10 | Native equipment | NOT_STARTED for this candidate. The reduced fixture observed ammunition state during its first patrol only. |
| AVI-A11 | Duplicate WarTech callback | NOT_STARTED for aviation-specific outcomes. |
| AVI-A12 | Facility loss | RUNTIME_VERIFIED. Destination damage during native transit closed the operation with `facility_unavailable`. |
| AVI-A13 | Distinct RDUC and RPUC operations | NOT_STARTED. RDUC enrollment was exercised independently of the Chaos-owned patrol fixture. |
| AVI-A14 | Foundation containment | NOT_STARTED. |
| AVI-A15 | Chaos independent assets | IN_PROGRESS. The reduced fixture enrolled and flew a Chaos-owned AH-1Z. Independent aviation progression remains open. |
| AVI-A16 | Existing player scenario ownership | IN_PROGRESS. The inherited scenario ran in a disposable fixture with a synthetic player. |
| AVI-A17 | Faction-versus-faction mission IDs | NOT_STARTED for integrated aviation. |
| AVI-A18 | Concurrent activity reservations | RUNTIME_VERIFIED for overlapping same-faction relocation orders. The store also tests exclusivity and idempotent replay. Live multi-faction concurrency remains open. |
| AVI-A19 | Anomaly availability | NOT_STARTED. |
| AVI-A20 | COTH crew state | RUNTIME_VERIFIED for departure admission before and after a cold restart. Clearing the native effect allowed the same pilot to reserve a departure. |
| AVI-A21 | Transformation identity | NOT_STARTED. |
| AVI-A22 | Native dispatcher | NOT_STARTED for live aviation. |
| AVI-A23 | Long-distance persistent flight | NOT_STARTED for a physical-to-abstract handoff. |
| AVI-A24 | Extended world height | BLOCKED in this profile. Qualify a loaded Cubic Chunks provider and world. |
| AVI-A25 | Invalid flight coordinates | RUNTIME_VERIFIED for departure height. Cruise heights at pad level and above the dimension ceiling were rejected. A valid height reserved once the world was ticking. |
| AVI-A26 | Moving naval facility | BLOCKED pending a verified moving structure provider. |
| AVI-A27 | Unsupported moving interaction | BLOCKED pending an appropriate moving structure fixture. |
| AVI-A28 | Exceptional RDP events | NOT_STARTED for aviation. |
| AVI-A29 | Chunk unload without duplicates | TEST_VERIFIED for persistent aircraft identity across unloaded and active states. Native chunk replay remains open. |
| AVI-A30 | Restart with crew, cargo and missions | RUNTIME_VERIFIED for the reduced passenger and native inventory fixtures. Restart preserved their original aircraft, crew, completed relocations and expected native cargo contents. Organizational cargo accounting remains open. |
| AVI-A31 | Permanent loss | RUNTIME_VERIFIED. Removing the enrolled CH-47 retired its UUID. The same UUID was refused on resummon and remained retired after restart. |
| AVI-A32 | Maintenance without replacement | NOT_STARTED. |
| AVI-A33 | Bounded failures | RUNTIME_VERIFIED for paused native ticking, wrong-height parking, destination damage and explicit return-to-origin reconciliation. |
| AVI-A34 | Representative performance | NOT_STARTED. The reduced one-aircraft fixture does not establish the 16-aircraft gate. |
| AVI-A35 | Ordinary player McHeliCE controls | NOT_STARTED for real clients. |

Statuses apply to each named slice. The active milestone and evidence locations are in the [implementation state](IMPLEMENTATION_STATE.md).

| Contract | Existing owner and evidence | Status and remaining work |
| --- | --- | --- |
| §2, M0 | Agent notes, V4 snapshot, Gradle build and 195 tests | TEST_VERIFIED for the current source. Provider coverage continues milestone by milestone. |
| §§3–4, 12, 23–24, M1–M2 | SimulationData, OperationRecord, MissionContract, durable snapshot and native reconciliation | TEST_VERIFIED for existing repair, mission and placement fixtures. Consolidate remaining balances, leases and save evidence. |
| §§5–9, 27, M3 | DecisionDirector, existing faction config, policy gates and checkpoints | IMPLEMENTED in part. Independent profiles, political gates and conflict policy coverage remain open. |
| §§10–11, 28, M4 | FactionEventBus, faction network graph and existing commands | IMPLEMENTED in part. Old Factory and Field Station publish acknowledged service changes on repair and block loss. Persistent service requests and capability admission remain open. |
| §§17–18, M5 | MilitaryResourceData, SiteOperations and stock receipts | TEST_VERIFIED for finite abstract accounts, including inbound transfers filling a producer and save reopening before consumption. Native production and physical cargo outcomes remain open. |
| §§13–15, M6–M8 | NativeActorProviders, ActorTaskArbiter, McHeliGround and McHeliAir | IMPLEMENTED in part. Verify equipment-gated NPC flight, independent vehicle classes and moving-structure providers. |
| §16, M9 | JsonEventScheduler and V4 response reservations | TEST_VERIFIED for the V4 duplicate fence. Actual outcome and finite provider resources need runtime evidence. |
| §§20–21, M10 | Existing actor loss and RDP campaign adapters | IMPLEMENTED in part. Test installed SRP transformations and existing RDP/SCP event-driven degradation. |
| §§6, 19, 22, M11 | FundedSiteRepair, Old Factory, Field Station and the pinned Rewriter job API | RUNTIME_VERIFIED for reduced operator repairs, obstructed release, retry and restart. Field Station validates a second template and preserves its separate placement. Automatic Lab placement enumeration and general funded construction remain open. |
| §§25–26, 29–34, M12 | Existing build and disposable fixtures | BLOCKED for full-system acceptance pending provider and runtime work. Complete the A–W evidence and measure representative load. |

## Acceptance scenarios

| ID | Current result |
| --- | --- |
| A | NOT_STARTED. The representative two-faction unloaded run remains open. |
| B | TEST_VERIFIED in part. Existing local incident records and political gates need integrated replay. |
| C | NOT_STARTED. Existing Meridian evidence involves territorial checkpoints. A formal conflict with no frontline needs a separate replay. |
| D | TEST_VERIFIED in part. Test real player enrollment into an active conflict. |
| E | TEST_VERIFIED in part. Prior provider probe covered native payout denial. Repeat with real dialogue, quests and rewards. |
| F | TEST_VERIFIED in part. Reassign an enrolled group and follow its identity in runtime. |
| G | IMPLEMENTED in part. CustomNPCs navigation exists. Equipment, landing and competing ownership require runtime coverage. |
| H | IMPLEMENTED in part. Prior ground and helicopter fixtures provide partial evidence. Naval motion and broader air classes remain open. |
| I | NOT_STARTED. Demonstrate an actual vehicle delivery and a durable transfer receipt. |
| J | NOT_STARTED. Interrupt the physical delivery and confirm zero destination credit. |
| K | RUNTIME_VERIFIED for the reduced Old Factory and Field Station window repairs, obstruction and retry. Native machinery services remain open. |
| L | TEST_VERIFIED in part. Native WarTech callback replay remains open. |
| M | NOT_STARTED. Observe the installed native ammo reload path. |
| N | NOT_STARTED. Exercise COTH and native transformation against enrolled identities. |
| O | NOT_STARTED. Replay an existing anomaly and verify a service or mission transition. |
| P | NOT_STARTED. A Chaos-owned fixture alone establishes ownership. Demonstrate independent progression. |
| Q | BLOCKED until a moving-multiblock provider and compatible onboard machinery are verified. |
| R | BLOCKED until the moving-structure compatibility boundary is available. |
| S | TEST_VERIFIED in part. The repair lease resists competition and refunds a same-server pre-call skip once. The dedicated fixture observed a distinct funded retry after a blocked placement. Exercise concurrent activities across asset types. |
| T | TEST_VERIFIED in part. Native chunk unload and reload across abstract transitions remains open. |
| U | RUNTIME_VERIFIED for the two reduced repair operations, stock, receipts and world blocks, including a dedicated shutdown after dispatch. Full roster, vehicles, cargo and pending requests remain open. |
| V | BLOCKED at full-profile acceptance. Verify progression, SCP/SRP behavior and player equipment in the copied Lab. |
| W | NOT_STARTED. Measure representative workload percentiles, queue depth and loaded chunks. |
