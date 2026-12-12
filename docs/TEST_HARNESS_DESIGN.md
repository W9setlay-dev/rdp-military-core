# Creative campaign testing specification

The target is RDP V3 Lab. Work belongs to the release checkout. Existing campaign effects persist: Stop does not undo damage, ownership, diplomacy, inventory consumption or delivered resources. The full-system acceptance gate remains open until the native and client scenarios below have evidence.

## Operator flow

Open `/faction menu` as a level-4 operator. The panel fits a 320-by-240 scaled screen and has six views:

| View | Behavior |
| --- | --- |
| Overview | Save name, campaign binding, journal health, designated sites and counts. Select Enable this world, press World, review, then press World again. Stand inside an operational registered site and use Designate here the same way. Inspect here reads site readiness and up to 32 enrolled assets. |
| Systems | Search coverage families, configured factions, missions, equipment, provider readiness and linked scenarios. Availability is separate from successful runtime acceptance. |
| Setup | Choose fields from searchable lists. Preview lists prerequisites and expected outcomes. Run / confirm requires a second press against the same setup, configuration revision and preview. |
| Live | Active test IDs and persisted transitions, plus up to 64 active production operations and 64 native events. Production rows retain their owning controller's cancellation authority. |
| Results | Test summaries, native evidence and the latest 128 distinct observed transitions. Export writes a local text report in the save's `rdp-test-reports` directory. |
| Performance | Rolling server-tick and test-observer p95, admission health, and workload targets. These targets are not a capacity claim. |

The search field filters the current list. Lists contain seven rows per page. The detail area scrolls. Identifiers travel as explicit server-validated row IDs; Stop never extracts an ID from formatted display text. All actions and text updates recheck authorization. Existing command entry points remain supported; commands are optional.

## Execution and persistence contract

- Admission checks native prerequisites again and writes an atomic, fsynced save-local journal before a test can submit work to production. A failed journal blocks new admissions. Recovery errors remain visible on Overview.
- The journal is `data/rdp_faction_test_journal.dat`, schema 2. Legacy `rdp_faction_test_runs` saved data and disposable-save designation remain readable. Menu-designated sites are saved without requiring JVM arguments or a properties file. Existing legacy areas remain supported.
- Runs retain IDs, operator identity, scenario/preset, linked configuration revision, site and subject, stop intent, native execution/operation ID, native evidence and bounded observations. Recovery observes accepted work; it never resubmits it.
- States are RUNNING, STOPPING, PASS, FAIL, BLOCKED, CANCELLED and RECONCILIATION_REQUIRED. A timeout with potentially active native work requires reconciliation. Such a run remains on Live and reserves its site. It cannot be evicted as ordinary terminal history.
- An incomplete legacy run is retained for reconciliation rather than silently discarded. PASS requires the expected template, verified native terminal outcome, all expected receipts, successful prior steps, and no operator stop request.
- Stop saves intent before requesting withdrawal/cancellation. Native recon uses the production cancellation and recall path. Effects already underway may continue. A terminal run's Stop is idempotent.
- Normal triggering preserves gameplay policy. The existing manual trigger and scoped contact cooldown override are explicit test assistance. General fixture grants for crew, fuel, ammunition, progression and standing are not implemented by this increment.
- Native flight and checkpoint setup still use their existing fixture properties. The menu does not yet author those fixtures or arbitrary facilities.

## Full-system acceptance matrix

Every row needs a normal success, a policy/readiness rejection, persistence across restart, and a concrete native or durable-authority receipt. Catalog presence, registry enumeration, command success and provider launch acceptance do not satisfy the outcome gate.

| Family | Required observable success | Essential negative control |
| --- | --- | --- |
| Faction identity and diplomacy | Stable player/asset/site owners, bilateral relation change and saved authority | Unknown/allied faction cannot acquire hostile authority |
| Progression and contracts | Real objectives settle once and authoritative rewards/stages persist | Ineligible player and duplicate completion cannot gain rewards |
| Territory and sites | Native discovery, claims and handover agree with saved ownership | Overlap, wrong owner and unloaded fixture are rejected |
| Personnel and equipment | Native crew assignment, finite ammo/fuel use, impairment and retirement | Crew loss, empty equipment and dead UUID cannot remain ready |
| Resources and industry | Native output and funded ledger movement agree without duplication | Missing controller, no power, full storage and depletion |
| Construction and maintenance | Funded repair commits one native receipt and one debit, then observes damage | Obstruction, interruption and duplicate callbacks |
| Logistics and services | Physical custody, arrival and single settlement for the same operation | Lost carrier, competing reservation and duplicate delivery |
| Recon and communications | Same contact correlation reaches authorized recipients and orders | Unknown contact, wrong faction, unavailable recipient |
| Ground combat and transport | Native movement/fire, boarding, delivery, capture and handover | Friendly target, missing passengers, missing route |
| Aviation | Same aircraft/pilot performs taxi, takeoff, transit, landing and verified parking | Missing markers, pilot loss, interrupted flight and player handoff |
| Air defense | Authorized hostile target receives engagement and native destruction receipts with ammo debit | Allied/unknown aircraft, empty launcher, crew loss |
| Artillery and strategic strikes | Assigned launcher/pad produces attributed flight, impact and accounted consumption | Unready pad, wrong owner, unverified provider, absent impact |
| Escalation and war | Real incident leads through declaration, front orders, capture, resupply and ceasefire | Local incident cannot fabricate a formal war or bypass policy |
| Anomaly integrations | Native SRP/SCP/Reality Defense state changes the correct enrolled personnel/facility | Unsupported provider is visibly blocked, never simulated as success |
| Persistence and concurrency | Same identities/outcomes survive save/reopen, unload and competing operators | Duplicate dispatch, stale selection and mismatched callbacks |

Current functional drivers remain linked contact/recon/campaign observation, native McHeli relocation, and the two-faction checkpoint. Other full-system families are explicitly UNVERIFIED; this document is not a claim that their native acceptance or missing production contracts have been completed.

## Workload and rollout gates

| Preset target | Factions | Sites | Actors | Concurrent operations |
| --- | ---: | ---: | ---: | ---: |
| Small | 2 | 8 | 32 | 2 |
| Medium | 4 | 16 | 128 | 4 |
| Large | 8 | 32 | 256 | 8 |

The observer samples runs every four ticks, the menu refreshes live data once per second, and the telemetry ring holds 200 completed server-tick samples. More than 50 ms p95 pauses new test admissions after warm-up. Eight active/attention-required runs are the hard admission ceiling. Existing gameplay continues. Presets currently specify acceptance workloads; automatic workload generation, bounded suite scheduling and representative capacity measurements remain open.

Validation proceeds through focused regression tests, full-pack tests and bytecode inspection, a disposable server control-plane replay and cold reopen, then copied full Lab client/native scenarios. Finally select the existing creative save explicitly, stop it cleanly, back it up, record provider/candidate hashes and repeat acceptance there. Record blockers independently from passed scenarios. The disposable fake operator fixture is not real-client or multiplayer evidence.

Real-client acceptance must inspect all six views at GUI scales that yield 320x240 and larger, scrolling, search and pagination, changed selections/configuration between confirmation presses, revoked permissions, two concurrent operators, reconnect and save reopen. Optional world overlays, full fixture authoring, fixture resource grants and all-family native drivers remain required before claiming the complete requested harness.
