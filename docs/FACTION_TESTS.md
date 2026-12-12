# Faction simulation and testing

Open `/faction menu` in Minecraft 1.12.2 with ModularUI 3.1.6 installed. The menu and test commands require server operator level 4. The current dashboard has Overview, Systems, Setup, Live, Results and Performance views with searchable selection lists and scrolling details. See [the testing design and acceptance matrix](TEST_HARNESS_DESIGN.md) for current coverage and remaining gates.

For persistent creative testing, select **Enable this world** on Overview, press **World**, review and press **World** again. Stand inside each registered operational test site and use **Designate here** the same way. World changes remain after Stop. **Inspect here** reads native site readiness and enrolled assets. Select a run on Live or Results and press **Export** for a local report. The disposable-save workflow below remains supported for legacy fixtures.

- **Systems** shows configured factions, missions, installed vehicles, provider health, event triggers, expected outcomes and explicit coverage gaps. Registry availability and native mission support are reported separately.
- **Setup** provides searchable choices for missions, factions, sites, units and vehicles. Use **Preview**, then press **Run / confirm** twice against the reviewed selection.
- **Live** shows test progress and production activity. Select a test run and press **Stop** to save withdrawal intent. **Results** retains up to 256 historical runs; unresolved native work remains visible on Live.

```text
/faction menu
/faction capabilities [faction]
/faction test list
/faction test preview <scenario> <preset>
/faction test run <scenario> <preset> confirm
/faction test status <runId>
/faction test stop <runId>
/faction test results [runId]
```

## Designate a test save

Use a disposable copy of the Minecraft save with the desired modpack configuration. Start Minecraft with `-Drdp.factionTests.save=<absolute path to the copied world folder>`. In that world folder, create `rdp-faction-test-areas.properties` with one line per authorized test site in the format `registered-site-uuid=x,y,z`. An entry for a survival contact test must be inside its site, loaded, clear, and on solid ground. Stage the opposing unit just outside the site. Use `/faction site list` to find the registered site UUIDs.

For automatic command setup, the preset selects an operational designated site and finds loaded eligible units. Use Mission Setup to choose different units or a site explicitly.

| Rehearsal | Preview command | Expected world outcome |
|---|---|---|
| Two-faction contact and troop transport | `/faction test preview lab-rduc-chaos-transport frontline` | The normal contact observer triggers the response. The assigned carrier boards the squad, delivers passengers, and returns empty. |
| Two-faction checkpoint | `/faction test preview frontline-checkpoint frontline` | The usual faction director moves both squads. The challenger captures the checkpoint, commissions its relay, and completes a supply handover. |
| Sustained war front | `/faction test preview rdp-war-rduc-front survival` | The war director authorizes a front and dispatches its linked mission. The run records the selected native outcome and its receipts. |
| Player incident | `/faction test preview lab-rduc-incident survival` | A verified incident by the observing survival player enters the normal warning and response flow. The run records the linked mission result. |
| Native WarTech survey | `/faction test preview lab-rduc-recon aviation` | The native aircraft reaches the recon objective and reports its arrival. |
| Native McHeliCE relocation | `/faction test preview mcheli-relocation aviation` | The enrolled aircraft and pilot complete departure, transit, landing, and verified parking at the destination. |
| Assigned WarTech launcher | `/faction test preview test-wartech-grad-recon manual` | The enrolled GRAD launcher dispatches and the expected native impact is observed. Equivalent examples cover Smerch and Uragan. |
| Owned HBMCE launch pad | `/faction test preview test-hbm-generic-recon manual` | The ready pad launches the native missile and the expected impact is observed. |

The transport and survey definitions are in [events](../config/rdp-military-core/events). Copy each linked definition and its referenced action into the **disposable profile's** Military Core events directory. The [additional test definitions](../config/rdp-military-core/examples/faction-tests) reference the pack's default native actions. Keep each strike fixture in a separately prepared profile when testing survival selection so unrelated recon events cannot win the same trigger. Declare a hostile target site in the designated areas file and load an enrolled hostile unit there. Use a spectator account to observe an impact objective from within the provider's player exclusion radius.

For McHeliCE relocation, copy [the aviation preset](../config/rdp-military-core/examples/faction-tests/rdp-faction-test-aviation.properties) into the disposable world and supply the actual enrolled aircraft, pilot, native facility marker names, destination, and flight altitude. The test begins with a present aircraft. It records the native relocation lifecycle on that aircraft. The two owning-faction sites must both be designated test areas.

For the checkpoint, copy [the frontline preset](../config/rdp-military-core/examples/faction-tests/rdp-faction-test-checkpoint.properties) into the disposable world and provide the control marker position, the relay block, two hostile squads, and their rally posts. Designate the objective and both squad home sites. The preset stages a fresh checkpoint in the normal director. It does not force occupation, capture, or handover.

For a sustained-war front, designate the configured origin and objective and start observation before the front dispatches. The survival director handles the incidents, war declaration, and mission selection. For a player-incident run, start observation while standing inside the designated site in survival mode, then perform the intended action through normal gameplay. The player and site must match the saved incident. These presets observe a single linked mission. Use `/faction escalation war`, `/faction escalation front`, and `/faction conflict status` to inspect campaign authority.

`survival` uses normal scheduler selection. For contact scenarios it places the selected opposing unit at the test entry. For linked recon it supplies a verified hostile fixture objective at the scheduler's recon boundary, so it exercises mission selection and dispatch from that point. `survival-advance-cooldown` applies a zero-tick contact cooldown to the selected scenario, site, and opposing unit for that run. The run records the override. Named aviation relocation uses the manual handler. No test changes global world time.

Results require the native terminal evidence stated in each preset. Stop withdraws controllable work where possible. A native effect that already started may continue. A blocked provider or missing fixture remains visible in the catalog. Standalone legacy events, strategic HBM operations, and capabilities without a terminal observation driver still need separate verification.
