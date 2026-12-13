# Faction simulation and testing

Open `/faction test` or `/faction menu` with ModularUI installed and operator level 4. Start on **Quick**, select **Native combat**, and press **Run selected** in creative mode on clear ground outside existing claims. The test creates two 5-by-5 registered faction sites, spawns and enrolls two native Techguns soldiers, stages a hostile contact, drives a native gun burst, and waits up to 60 seconds for attributed damage. It checks enrollment, faction permission and native damage, without asserting autonomous AI selection. No JVM flags, properties files, UUIDs, world binding, or staged units are required. Actors are removed after completion or Stop. Test sites and combat effects persist. An admitted run opens **Live** automatically.

Other Quick rows use the loaded mission definitions and automatically select nearby loaded sites and eligible units. Starting one enables this creative test save and records nearby test areas automatically. Mission-specific launchers, pilots, supplies, and native facilities still have to exist. Missing equipment is recorded as BLOCKED. Native combat is the self-contained smoke test. A PASS proves only the stated observed outcome.

- **Sites** reads nearby RC and saved Techguns placement receipts, configured owners, assignments, and blockers. **Rescan sites** queues loaded nearby chunks and replays saved Techguns callbacks. **Check here** also includes live site and asset readiness.
- **Advanced** retains explicit selection of missions, factions, sites, units and vehicles. Select fields in the list, use **Preview**, then confirm **Run selected**. **Tools** retains capability coverage and performance information.
- **Live** shows test progress and production activity. Select a test run and press **Stop** to save withdrawal intent. **Results** retains up to 256 historical runs; unresolved native work remains visible on Live.

```text
/faction menu
/faction test
/faction check
/faction test quick quick-native-combat
/faction test quick <loaded-scenario>
/faction test rescan
/faction capabilities [faction]
/faction test list
/faction test preview <scenario> <preset>
/faction test run <scenario> <preset> confirm
/faction test status <runId>
/faction test stop <runId>
/faction test results [runId]
```

`/faction check` replaces the old generic diagnostic output. `diagnostic`, `diagnostics`, and `doctor` remain compatibility aliases and return the same live checks. They are omitted from completion and help. Read-only checks never enable testing or change a world.

## Advanced fixtures

The file-based workflows below remain available for specialist tests. The Quick native combat test does not require them. For manual advanced setup, `/faction test bind confirm` enables the current creative save and `/faction test designate confirm` records the registered site you are standing in.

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
