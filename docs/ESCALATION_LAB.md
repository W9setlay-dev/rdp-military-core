# Faction escalation in the lightweight RDP V3 Lab

## Site rosters with WarTech garrison builds

The Lab provider `2.1.0-garrison-dev148` has SHA-256 `72F2B2E7E9694D70B70EB663F600F56A8166429C11E936596F80626B00CF963E`. The older verified vehicle build still loads, and its stored strike ledgers retain their stock and cooldown on upgrade to dev148. Native garrison slots require dev148.

Add `npcs` to a Recurrent Complex site entry in `config/rdp-military-core/v3/recurrent-complex-sites.json`. Each slot has `id`, `type`, `role`, `offset`, and `facing`. For `customnpcs:customnpc`, `existingName` matches the authored display name near the slot. `clone` and `cloneTab` optionally name an existing server-side CustomNPC clone. For `wartecmod:garrison_npc`, `garrisonRole` sets the native role of a site-created recruit. A named slot without a clone or garrison role only binds an existing NPC. A site records its initial spawner state and reuses the chosen entity UUID or the fallback deployment receipt across restarts.

Use `registeredRosters` at the root of the same config for existing registered territories and Techguns structures. Select one roster per faction, facility archetype, and dimension. Here `offset` starts at the minimum corner of the registered bounds. Techguns and WarTech vehicle adoption requires `existingName`. WarTech vehicles must already belong to the site's native team without a player owner. A roster with a radar and launcher can use the existing `defense` configuration with `LOCAL` autonomy. Native player recruits can be explicitly enrolled through the faction actor command by the recruit owner with a matching faction. WarTech continues to manage native training, orders, and crew assignments.

The mobile interception path requires a hostile eligible target, a powered radar and operational launcher, coverage, ammunition, and a site authorized to engage. dev148's mobile launchers exclude strategic missiles in their native eligibility check. Use the site readiness command to distinguish an armed network from one held by its site or equipment state.

## Source and profile

Implementation starts from release commit `db47a8c4b304aa6242e5699104b61921fc372b33`. The active installation was read from the Prism instance `RDP-V3-Lab`. The active profile is `balanced-post-harvest`. Prism selects Minecraft 1.12.2 and Forge 14.23.5.2859. The active and lightweight server logs report Forge 14.23.5.2864 and Cleanroom 0.6.12-alpha. Builds use ForgeGradle 2.3, Forge 14.23.5.2847 userdev and Java 8.

| Provider | Installed archive |
| --- | --- |
| McHeliCE and WingMan | `mcheli-ce-1.5.1.jar`, SHA-256 `542EA20D11639FD05FDDA23DB260E97E71910F0C2936DCCD060C8FD9DD1D58AC` |
| WarTech | `WarTech-Reforged-1.12.2-NTM-CE-2.0.0-optimized.jar`, SHA-256 `6BBE1A31BB3EFCE6AF35E4501E38C4CBAD31CF137F70EF0173950658BECDA4E0` |
| HBM CE | `NTM-CE-1.12.2-2.6.1.0.jar` |
| Recurrent Complex | `RecurrentComplexVolts-1.12.2-2.0.1.4.jar` |
| Actors | `techguns-2.2.0.1.jar`, `Custom NPCs 1.12.2 Unofficial-v.4.431-08Aug2025-Snapshot.jar` |
| Progression and mobs | `GameStages-1.12.2-2.0.123.jar`, `SRParasites-1.10.9.jar` |
| Previously installed Military Core | `rdp-military-core-1.0.0.jar`, SHA-256 `710A714F72611BEAD4BE1BCA5A91F560FFB55E05CE90E3E95222940A0C60EB0A` |

The lightweight fixture is under `build/release-evidence/escalation-light-lab`. The active Lab remains read-only. The disposable archive repair rewrites the two entries of `basemilitar.rcst` without ZIP compression. The uncompressed entry hashes match the active archive. The active `ruins` row also declares linked autonomy with no radio anchor. The fixture uses local autonomy and omits that link. The preflight cold start then reported 18 Recurrent Complex mappings, four campaign mappings and nine Techguns ownership mappings. Manual-placement attempts later changed only the copied profile. They encountered an existing placement overlap and an unloaded, claimed or protected footprint. Both attempts stopped before patrol dispatch. A later, smaller road fixture used an independent copy of the `Outpost` structure footprint and the installed guard and tank definitions.

Natural and manual placements share the existing durable placement and enrollment paths. The RDUC site map contains the `militar`, `Outpost` and `inseguro` forward bases, `basemilitar` and `rdp_military_base_v1` airfields, the RDUC oil and power sites, and `rduc_strategic_silo_bunker` in the release map. Chaos owns `factory`, `HostileOutpost` and the active `ruins` defense row. `chaos_insurgency_base_01.rcst` exists in the active pack, with no matching row in the inspected active site map. Techguns supplies an independent placement callback and registered a Chaos rail yard in the lightweight world. Keep registry, placement and mission evidence separate.

The transport follow-up inspected the active instance read-only. Its Military Core JAR has SHA-256 `1979FF53606BC4041222968652B869A1C4FB4DE41111F054C538BE8C16A103B2`. The active `balanced-post-harvest` profile and site map have SHA-256 `919666DF1B196B4F9F10FCBFADB2612544B350BFD6FD171D6AD50D9FB91BA6F8` and `C2BF8498500A67978255BA84F87B1BDD3B8AA140587990A2C21DD1F47B56AA98`, respectively. The current map includes `chaos_insurgency_base_01` with radio anchor `[67,10,67]` and `reports.link=chaos-industrial`. The active `ruins` row still declares this link without an `anchors.radio` field. The transport tests used the repaired lightweight profile.

## McHeliCE pack inventory

The native registry returned `mcheli:bnr32`, `mcheli:centauro`, `mcheli:growler`, `mcheli:kurganets25`, `mcheli:kv-2`, `mcheli:m1129`, `mcheli:m1a2`, `mcheli:m26`, `mcheli:merkava_mk4`, `mcheli:mxtmv`, `mcheli:t-90` and `mcheli:t84` from the default tank pack. The Leopard 2A7 add-on declares `l2a7`. These pack aircraft use the registered tank entity `mcheli:mch.e.tank`. The M1A2 is qualified for the site patrol exercised here.

The Kurganets-25 definition has ten seat declarations. The driver uses seat 0 and the gunner uses seat 1. The other eight seats are eligible for passengers when free. The MXT-MV definition has seven seat declarations and a container rack. The M1129 definition declares three seats with gunner settings and a separate rack capability. Only the Kurganets is configured by the example ground transport.

## WarTech defense definitions

These are individual capability rows from the native registry and archive. Registry availability describes the fixture's installed archive. Values for deployed readiness still come from the live provider.

| Definition and registry identity | Provider control evidence |
| --- | --- |
| 9S18, `wartecmod:radar9s18` and `wartecmod:modern_vehicle` | Independent radar identity, position change and removal verified in game. Native detection reason beyond the operational hold remains open. |
| OSA, `wartecmod:osa` and `wartecmod:modern_vehicle` | Independent native state and coverage metadata verified in game. The provider reported a hold. |
| Buk-M3, `wartecmod:bukm3` and `wartecmod:modern_vehicle` | Source only. The modern profile is recognized by site deployment and the mobile admission adapter. |
| Tor-M1, `wartecmod:mobileairdefensesystem` variant `tor_m1` | Source only. Uses the legacy short-range mobile defense entity. The modern mobile enrollment command does not qualify this variant. |
| Pantsir-S2, `wartecmod:mobileairdefensesystem` variant `pantsir_s2` | Source only. Separate native variant on the legacy short-range entity. Military Core mobile enrollment is unsupported. |
| Renault radar, `wartecmod:mobileradartruck` and `wartecmod:entity_mobile_radar` | Source only. Legacy network entity declaration and live registry. No observed detection result. |
| S-400 acquisition radar, `wartecmod:s400longrangeradar` and `wartecmod:entity_s400_radar` | Source only. Legacy network entity declaration and live registry. No observed detection result. |
| Ural command post, `wartecmod:airdefensecommandtruck` and `wartecmod:entity_ad_command` | Source only. Legacy network entity and command-post role. |
| Patriot, `wartecmod:patriotlauncher` | Source only. Physical `LegacyLauncherBlock` in the live item registry. Dedicated terminal interception remains open. |
| S-400, `wartecmod:s400launcher` | Source only. Separate native stationary launcher identity and guarded provider hook. |
| Strategic warning radar, `wartecmod:strategicearlywarningradar` | Source only. Native registered definition. Independent radar observation is unsupported in the mobile adapter. |
| Silo interceptor, `wartecmod:silointerceptor` and `wartecmod:silo_interceptor` | Source only. Native definition and entity are registered. Silo interception is outside modern mobile enrollment. |

## Incident flow and pack configuration

A player extraction incident enters `SiteAuthorization`, persists the incident and standing, publishes `PlayerSiteIncidentEvent` and offers a matching linked template after the normal standing, ownership and availability checks. An enrolled guard additionally observes eligible hostile combat through normal targeting or damage events. The linked scheduler persists the site and subject identity and rechecks the expected opposing faction or mob namespace. A player observer does not enter this path. One active contact per site and template is admitted and successful or unsuccessful settlements start the configured cooldown.

Copy the `lab-rduc-m1a2-patrol-action.json`, `lab-rduc-chaos-contact.json`, `lab-rduc-parasite-contact.json` and `lab-rduc-observation-action.json` files into the copied profile's events directory. The examples use the installed `mcheli:m1a2` definition. They expect a deployed, fueled, crewed `FRONTLINE` tank at the responding site, at least one stock unit, and a compatible loaded patrol post and pad. The linked air survey requires `flood:CONVERGENCE`. Each example stage caps concurrent work at one using `maxConcurrent`. Without the gate, an observed patrol receipt settles the event locally. A missing vehicle or blocked route records an unavailable step and releases the reservation. A pack author can supply `onUnavailable` to select a validated alternate step.

Site patrol arrival requires the vehicle to reach its configured post and then return to the pad. The ground search works on loaded, same-level blocks within the operating bounds, tries a bounded alternate route and brakes if the route remains blocked. A patrol cannot complete from its timer. The provider must report the movement outcome. The site deployment's existing McHeliCE gunner handles are retained.

### Ground transport configuration

Merge the row from [recurrent-complex-kurganets-transport.json](../config/rdp-military-core/examples/recurrent-complex-kurganets-transport.json) into the copied profile's Recurrent Complex `sites` array. In the disposable world, copy the installed `Outpost.rcst` to `structures/active/transportroad.rcst`. Add [the Kurganets action](../config/rdp-military-core/events/lab-rduc-kurganets-transport-action.json) and [the Chaos contact template](../config/rdp-military-core/events/lab-rduc-chaos-transport.json) to the copied profile's events directory. Enable the contact template. Its action is linked-only and stays disabled as a standalone event.

The carrier's `offset` sets its pad and pickup point. The `frontline` position sets the drop-off. Both points must be at the same height, with a traversable road inside the loaded site bounds and open ground beside the drop-off. Eligible squad members must be loaded, on foot and within eight blocks of pickup. The `squad` field names a configured squad on the responding site. `minimumPassengers` controls whether a partial load may depart. The allocator reads native seat definitions, checks current occupancy and excludes driver seats, weapon controls, cargo racks and mutually exclusive seat combinations.

The mission records the squad, driver and selected seat UUIDs before moving the carrier. Members left at pickup keep their availability. The entire squad has one transport or checkpoint assignment at a time. Passengers disembark from native seats at collision-checked positions beside the drop-off. A successful receipt requires the empty carrier to return to its pad. A pack author can use `requiredPhase` for a gated deployment and `onUnavailable` for a fallback step. The example has no progression gate and closes with a diagnostic if it cannot dispatch or finish. Routes never request chunk tickets.

```text
/faction config reload
/faction site build transportroad -750 6 -367 confirm
/faction site record-supply <site-uuid> <new-receipt-uuid> 8
/faction escalation capabilities mcheli tank id:kurganets25
/faction escalation run lab-rduc-chaos-transport <defender-uuid> <chaos-actor-uuid>
/faction escalation mission <event-uuid>
```

The fixture uses a stone road across the footprint at Y=6, an unobstructed lane above it, and a loaded observer nearby. An enrolled Chaos actor entering the site can trigger the same mission through the normal contact observer. The mission command shows the intended manifest, current mounted seats, provider stage and terminal result.

The copied profile should retain its normal chunk-loading configuration. This patrol path does not request tickets. A linked launch can reserve a physical launcher by entity UUID or tile position, and a competing event cannot debit stock against the same launcher while the reservation is held. HBM generic launch is qualified through the owned pad option and WarTech MLRS through the existing assigned launcher interface. Historical scheduler actions still need individual review for physical launch and terminal evidence.

## Operator commands

These actions are available from the server console or a level-4 operator.

```text
/faction config validate
/faction escalation capabilities
/faction escalation capabilities mcheli tank id:m1a2
/faction escalation capabilities mcheli tank id:kurganets25
/faction escalation capabilities mcheli plane id:a-10
/faction escalation capabilities wartecmod
/faction escalation capabilities hbm
/faction escalation site <site-uuid>
/faction escalation run lab-rduc-chaos-contact <defender-uuid> <contact-uuid>
/faction escalation run lab-rduc-parasite-contact <defender-uuid> <contact-uuid>
/faction escalation explain <event-uuid>
/faction escalation mission <event-uuid>
/faction escalation bind-mobile rdp:rduc <native-entity-uuid> 96
/faction escalation network <network-uuid>
```

The run command requires actual loaded entities and invokes the ordinary contact admission method. The mobile binding requires an existing, faction-owned WarTech modern radar or defender without a site asset assignment. The command records membership and configured coverage without changing the native team's targeting behavior. The network command reads current position, owner and operational state. A missing UUID is displayed as unloaded or removed. A configured radius is Military Core metadata and the provider retains control of detection and engagement.

### Road fixture

The disposable map used an `escalationroad` manual mapping for a copy of `Outpost.rcst`. The site was `rpuc_forward_base` for `rdp:rduc` in dimension 0. It defined `fixture_guard` as `techguns:armysoldier` at offset `[12,1,4]` and `fixture_tank` as `mcheli:m1a2` with duty `FRONTLINE`, pad `[6,1,4]`, post `[6,1,12]`, facing south, and fuel 240. The floor and obstacles in the isolated world used ordinary block commands.

```text
/faction site build escalationroad -720 6 -367 confirm
/fill -720 6 -367 -705 6 -351 minecraft:stone
/fill -720 7 -367 -705 15 -351 minecraft:air
/faction site record-supply e00668e9-6bd0-3b7c-b2fa-fe50d7f17a3c 00000000-0000-000b-0000-00000000000c 8
/summon srparasites:rupter -708 7 -361 {UUIDMost:13L,UUIDLeast:14L,PersistenceRequired:1b,NoAI:1b,Invulnerable:1b}
/faction escalation mission 993ba540-45fb-3181-ad4d-aa0c6d060078
```

The commands that use UUIDs refer to this recorded world. In a fresh save, use the IDs printed by placement, enrollment and mission diagnostics.

## Capabilities and remaining acceptance

| Requirement | Evidence state | Evidence or missing integration |
| --- | --- | --- |
| Local faction response and escalation | verified in game | Ordinary Scape and Run contact drove the local M1A2 patrol to its post and back to its pad, then held the air survey at the progression gate. An enrolled Chaos actor independently triggered a RDUC patrol with the observer present. With the gate open in the test fixture, the same event also completed a native WarTech air survey. Progression to `flood:CONVERGENCE` through the full campaign remains open. |
| Tank movement and contention | verified in game | An unobstructed patrol returned to its pad. A full road barrier inserted after departure caused bounded failure and release. The first narrow alternate-lane run physically rounded the wall but failed to finish. A wider, clear alternate lane passed and the native tank returned. The focused tests additionally exercise alternative paths and exclusive reservation across restart. Tank escort and reinforcement remain open. |
| Troop carrier and McHeliCE IFV | verified in game | The native `mcheli:kurganets25` carried eight enrolled Techguns actors in native seats 2–9, unloaded them beside the drop-off and returned empty. A ninth eligible squad member remained at pickup. Other carrier definitions retain pack evidence only. |
| WarTech Greg carrier | source only | WarTech registers `wartecmod:mobileartillery` and `wartecmod:entity_mobile_artillery`. The `greg` item variant displays as HEMTT Greg Artillery Carrier. `LegacyEntityTypes$MobileArtillery` exposes native ammo state and an operator-dependent artillery designator method through its parent. A durable faction assignment and return to availability have no current run. HBM CE independently names `hbm:turret_arty` Artillery Turret “Greg”. |
| Site adapters | source only | The lightweight preflight validated the mappings and the world logged a native Techguns placement. Repeated-chunk patrol and emplacement deduplication, including HBM silo acceptance, need a new run against this candidate. |
| Independent WarTech defense | verified in game | The copied Lab registered a native OSA and 9S18 with independent identities. The operator saw the radar's new position after a move and its unavailable status after removal. The OSA retained its own state. The pinned `EntityModernVehicle` also exposes operation and owner state for BUK-M3. The live registry also exposes `wartecmod:entity_mobile_radar`, `wartecmod:entity_s400_radar`, `wartecmod:entity_mobile_air_defense` and `wartecmod:entity_ad_command`. These legacy entities and the Patriot, S-400 and strategic radar blocks need independent controller evidence. |
| WingMan, handed-off control and flight profiles | source only | The installed McHeliCE archive has `wingman.mission.MissionOrder`, `wingman.wingman.WingmanRegistry` and `wingman.handler.WingmanTickHandler` under `com.norwood.mcheli`. Those sources also exist in the inspected McHeliCE worktree, but Git does not track them at its head `22d84d543a77c9fdd671c6a342c3682cece0141a`. The archive-to-source revision remains unresolved. The existing relocation bridge uses WingMan. Low/high route acceptance and aircraft-bot comparison remain open. |
| McHeliCE FPV | pack definition only | `fpvdrones` provides `fpvof34` with `fpvbombaa` and `fpvskyrusoriz` with `fpvbombat`. Existing faction FPV code checks the native loadout. Two-operator custody and loss recovery remain open. |
| A-10 support | pack definition only | `default/assets/mcheli/planes/a-10.yml` mounts `gau-8`. Native support employment and squad-loss cancellation were not observed. |
| B-2 bunker | pack definition only | `default/assets/mcheli/planes/b-2a.yml` mounts `gbu57`, which references `hbm:warhead_buster_large` in the copied default overlay. Native bunker outcome remains open. |
| B-2 laser-guided equipment | blocked by missing artifact | The default overlay contains `weapons/gbu-12.yml` with `WarTechProfile: GBU12`. There is no matching mount in the installed `planes/b-2a.yml`. No replacement loadout was inferred. |
| B-52 and Meridian | pack definition only | `b52h/assets/mcheli/planes/b52h.yml` declares the model and bay equipment. “Meridian” names an existing Military Core checkpoint. A compatible installed Meridian equipment definition was not found. B-52 faction and parasite runs remain open. |
| Geran-2 and Geran-5 | source only | WarTech registers `wartecmod:entity_geran_2` and `wartecmod:geran_5` separately. The native catapult is `wartecmod:geranlauncher` and uses `LegacyLauncherBlock`. Faction authorization through that physical launcher and distinct unloaded-target outcomes need verification. |
| HBM and WarTech native missiles | source only | Owned HBM pad and assigned WarTech MLRS retain the existing native dispatch and receipt paths. The new exclusive reservation was tested through the persistence model. Native terminal effects with competing requests need a server run. |
| Restart, destruction and missing optional provider | verified in game | The copy without WarTech retained all 18 RC mappings and reported 16 unavailable WarTech slots. One active patrol resumed with the same mission and tank UUIDs after server restart, then settled as a bounded route failure. A separate mission reported destruction of its assigned tank and no completion receipt. |

### Run evidence

| Trigger | Expected and observed result | Identities and log |
| --- | --- | --- |
| `summon srparasites:rupter -694 4 -362` beside the enrolled RDUC guard | Ordinary guard contact queued the configured template. The scheduler reported `FAILED patrol_vehicle_or_stock_unavailable` for the stock-supplied fixture without a tank. The terminal failure is verified in game. | Event `86dc0f87-2b17-3730-a01e-ca450532bb39`, RDUC site `fb8d6760-d457-3564-80a8-3787b2318bfb`, Techguns guard `00000000-0000-0001-0000-000000000002`, parasite `00000000-0000-0003-0000-000000000004`. `contact-resume-console.log` lines 2026–2043. |
| `/faction site build escalationroad -720 6 -367 confirm`, then ordinary Scape and Run contact | The opened road patrol reached its post and returned. The event completed with one recorded receipt and `stayed_local_progression_gate_closed`. | Event `993ba540-45fb-3181-ad4d-aa0c6d060078`, site `e00668e9-6bd0-3b7c-b2fa-fe50d7f17a3c`, M1A2 `b6dbd976-f992-34e2-a1ce-08cf2e931146`. `road-console.log` lines 2029–2105. |
| Move an enrolled Chaos guard into the RDUC footprint and insert a full-width barrier | Ordinary faction contact queued the mission without targeting the observer. The tank braked at the wall and returned its assignment after `FAILED patrol_route_blocked`. | Event `0938def9-006f-3730-81d7-975e00af3ad6`, Chaos guard `00000000-0000-000f-0000-000000000010`, pilot `15451dd4-0761-38a8-aea2-e610a39db9a3`. `road-replay-console.log` lines 2130–2176. |
| Insert a column at `-714 7 -359` after departure and leave the adjacent lane open | The RDUC tank moved around the obstruction and returned. The Chaos contact completed with `stayed_local_progression_gate_closed`. Rebuilding the manual site reused its existing placement UUID. | Event `b95b2958-6254-3333-8841-aeffe682985b`, M1A2 `b6dbd976-f992-34e2-a1ce-08cf2e931146`, placement `b1aec177-7064-4b9f-af9a-3cd60b7fe056`. `road-wide-console.log` lines 2055–2166. |
| Two eligible patrol templates request the same tank | The first active assignment retained the tank and a competing event reported `patrol_vehicle_reserved`. A new assignment could start after the earlier reservation released. | `road-wide-console.log`, including competing event `d5e3ede2-8512-3265-ac99-973d39103151` and the succeeding event `e9dd211c-aa7b-3c73-9e2f-f85cf04ef924`. |
| Leave an eastern opening in the narrower barrier | The tank progressed from `-714 7 -360` to `-711 7 -355` through the opening, then failed to finish the route. | Event `62f0bdee-68f5-32c1-8b98-4b20c5a938e2`. `road-alt-console.log` lines 2041–2127. |
| Save and stop the server during an active RDUC patrol, then reopen the same world | The earlier candidate closed on a transient startup authority gap. The corrected candidate reopened the same mission and participant in `OBSERVING`, then recorded a route failure and released the tank. The linked air survey did not dispatch. | Event `2ab67ed5-590a-3f5b-9ee1-8f57bd26ba87`, M1A2 `b6dbd976-f992-34e2-a1ce-08cf2e931146`. `patrol-interrupt-console.log` and `patrol-resume-console.log` lines 2029–2051. |
| Move the enrolled Chaos guard into the RDUC road site with the air-survey gate open in the fixture config | Ordinary contact progressed from the completed M1A2 patrol to a native WarTech `EntityCustomUav` survey. Both steps recorded receipts, and a subsequent server run read the saved event as `COMPLETED native_outcome_verified`. The packaged example still gates the survey on `flood:CONVERGENCE`. | Event `ae20cafc-ca20-35d2-a929-68f48aee245a`, M1A2 `b6dbd976-f992-34e2-a1ce-08cf2e931146`, survey entity receipt `f14f5e53-3678-3ce1-bb04-5770b5e99b12`. `native-chain-console.log` lines 2069–2090 and `destroy-console.log` lines 2029–2038. |
| `/kill b6dbd976-f992-34e2-a1ce-08cf2e931146` during a separate patrol | The mission transitioned from observing to `FAILED patrol_vehicle_destroyed` with zero of one expected receipts. | Event `49a3689d-a140-3021-a65b-618c5d6aaf03`. `destroy-console.log` lines 2078–2095. |
| `/faction escalation network` before and after moving and removing the 9S18 | The native radar moved from `-700 4 -360` to `-699 4 -357`. Removal changed its diagnostic to `unloaded_or_removed`. The OSA retained its position, independent provider hold and 96-block configured coverage. Both native providers reported a hold during this run. | Radar network `2c390b86-0998-3b31-a962-dd98abea7005`, OSA network `67689fd8-1e21-34ea-9811-d3f1a69334ef`. `mobile-console.log` lines 2030–2087. |
| Clean start with the WarTech archive omitted | Site configuration validated with six factions. The scheduler remained available and diagnostics reported WarTech unavailable, as expected. | `../escalation-no-wartech/missing-wartech-console.log` lines 1860–2024. |
| Move enrolled Chaos guard `00000000-0000-000f-0000-000000000010` into the transport fixture at `-737 7 -359` with a neutral observer | The normal contact observer started the route. Eight matching UUIDs actually boarded and later disembarked. The empty carrier returned with 236 fuel from 240 at dispatch. The command showed `COMPLETED native_outcome_verified`, one of one receipts and empty seats. | Event `abcf81d1-8e72-30d3-b9cd-86e90e99f0ba`, carrier `21a21506-3799-3f00-aa12-fa8f5d6d4a7e`, pilot `ea6cb071-c821-318e-b732-1e0a97a70456`, squad `e29bcf16-62cb-38bc-8917-6a5560c5635f`, member left behind `5a6bd9c9-f0f6-331d-9bc1-1fb144c1a07c`, receipt `80512c6e-828c-3cd4-8e3d-f9190729fb80`. `../escalation-transport-lab/transport-road-console.log` lines 2092–2204 lists every native seat and drop-off. |
| Reopen the transport world and repeat `/faction site build transportroad -750 6 -367 confirm` | The server returned the original placement UUID. It reused the physical carrier and the existing actors. The fixed site roster enrolled actors left outside their configured squad by the earlier deployment bug. | Placement `34be970f-e42d-4884-a8f2-529a0d54b324`, site `707d719b-7003-32e5-8d23-e1f1de28fc23`. `../escalation-transport-lab/transport-recovered-console.log` lines 1983–2054 and `transport-road-console.log` lines 2092–2118. |
| Run `save-all flush` and `stop` while the carrier is moving with eight occupied passenger seats. Reopen the same world and inspect the mission. | The saved mission reopened in `OBSERVING` with the same native driver and eight passenger UUIDs in their assigned seats. The original carrier unloaded all passengers, returned, released its reservation and recorded one terminal native receipt. | Event `6a400ef8-9631-32b9-9cad-1ec016934ba2`, same carrier `21a21506-3799-3f00-aa12-fa8f5d6d4a7e`. `../escalation-transport-lab/transport-interrupt-console.log` lines 2116–2178 and `transport-resume-console.log` lines 2029–2088. |
| After boarding, run `/fill -750 7 -359 -735 11 -359 minecraft:stone`. After the mission ends, set `steps[0].minimumPassengers=9` and run `/faction config validate`. | The full-width barrier caused `FAILED transport_route_blocked` with zero receipts. The carrier released its reservation and all native passenger seats were empty. Configuration validation named the file, field, value and eight-seat limit. Restoring the fixture's original value validated. | Event `0f59926d-2302-36c4-bf6f-f3d53b2b60bc`, carrier `21a21506-3799-3f00-aa12-fa8f5d6d4a7e`. `../escalation-transport-lab/transport-blocked-console.log` lines 2112–2194. |
| Repeat the ordinary Chaos incursion with the clean release archive after clearing the barrier. | The same carrier moved back to pickup, carried eight of nine members, unloaded them, returned and released its reservation. The mission reported `COMPLETED native_outcome_verified` with one receipt. A repeat nine-passenger validation produced the same capacity error. | Event `c170ecc2-e337-3a11-9b0b-b68683d36d23`, same carrier `21a21506-3799-3f00-aa12-fa8f5d6d4a7e`. `../escalation-transport-lab/transport-clean-console.log` lines 2112–2236. |

The Java 8 full-pack test run used the repaired Lab site's configuration snapshot through `RDP_MILITARY_RC_CONFIG`. All 229 tests passed with zero skips. The verified reobfuscated candidate SHA-256 was `1979FF53606BC4041222968652B869A1C4FB4DE41111F054C538BE8C16A103B2`. Reobfuscation and `git diff --check` passed. Cleanroom gameplay verification used the lightweight copy and a test observer to keep ordinary entity ticks active. A separate plain Forge gameplay run has no new evidence.

The transport follow-up built commit `7744185` from a clean checkout with the same Java 8 and provider inputs. All 231 tests passed with zero failures or skips. The clean reobfuscated archive SHA-256 is `A422E16AA5FDA1F5A1827A761FCF8B98DCDA3312BFEE638AC2A26B601E7151D1`. Build output is in `build/release-evidence/transport-committed-final-build.log`. The first road, restart and blocked transport runs used an earlier assembly of the same transport sources in the release worktree.

A declaration, registry entry or provider command acceptance alone does not qualify as a completed mission.

## Plan completeness audit

The release branch covers a playable local-to-air-survey escalation. The table tracks the scope of the original eight requirements. Unqualified cases remain open.

| Plan section | Evidence and remaining acceptance |
| --- | --- |
| 1. Installed capabilities | The inventories above identify the inspected profile, exact definition keys and the two similarly named “Greg” assets. Known provider registrations have **source only** or **pack definition only** evidence unless a run is listed. The active Lab archive still has the original `basemilitar.rcst` hash. Acceptance uses the repaired copy. |
| 2. Faction escalation and assignments | Chaos and Scape and Run incidents and the local-to-native-survey chain are **verified in game** with an observer. Independent triggers, standing, gate and cooldown checks are implemented. The test opened the survey gate in the fixture. Advancing naturally to `flood:CONVERGENCE` and an equivalent new faction-versus-player run remain open. |
| 3. Ground missions | Tank patrol, an alternate route, a blocked route, competing vehicle assignments and Kurganets partial-capacity transport are **verified in game**. Tank escort and reinforcement are **unsupported** by the linked ground mission types. WarTech Greg has **source only** evidence for the native designator interface. The linked scheduler needs assignment and release through the legacy HEMTT entity. |
| 4. Structures and air defense | The Recurrent Complex road site and two independent modern WarTech units are **verified in game** at the scope described above. The transport site remained operational with no defense pads, as reported at line 2457 of `transport-setup-console.log`. Techguns placement and HBM silo ownership have **source only** evidence for the full patrol/emplacement reload lifecycle. Legacy definitions retain the individual states in the WarTech table. |
| 5. Aviation and FPV | WingMan relocation and control ownership have **source only** evidence for this acceptance request. The tested WarTech survey uses its own controller. WingMan's source-revision mapping is **blocked by missing artifact**. Low/high terrain-relative logs and the two-operator FPV custody and loss cases remain open. |
| 6. Named pack events | A-10 `gau-8`, B-2 `gbu57` and B-52 `b52h` have **pack definition only** evidence for these scenarios. The B-2 laser mount and a compatible “Meridian” definition are **blocked by missing artifact**. Geran-2/5 and HBM/WarTech native launcher cases have **source only** evidence for the requested launch and terminal behavior. Unloaded-destination acceptance remains open. |
| 7. Pack configuration | Patrol, local escalation, air survey, mobile defense commands and the ground transport example use registered provider IDs. Site and native vehicle settings validate on the server. Configurable named aircraft flight/equipment and long-range scenarios remain incomplete. |
| 8. In-game proof | The runs above cover ordinary incidents, native progression, blocked roads, vehicle contention and loss, one server restart and missing optional WarTech. Plain Forge dedicated acceptance and a full active-profile replay remain open. |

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

### Interceptor CAP continuation — 2026-12-10

`INTERCEPTOR` is a distinct McHeli ground assignment. Its verified content is
`mcheli:ah-6x` with 1–6 finite native `aim92_l` Stingers, no gunner seat and a
loaded native Wingman HELIPAD. Use the usual `frontline` coordinate as the CAP
station, 8–32 blocks above the pad. Fuel must exceed the native reserve. Other
AH-6X weapons are disabled for this assignment. Existing FPV STRIKE is retained.

Example slot inside a site's `mcheli` array (coordinates are template offsets;
validate the actual footprint and marker before enabling):

```json
{"id":"aa_interceptor","type":"mcheli:ah-6x","duty":"INTERCEPTOR",
 "offset":[20,1,20],"frontline":[20,17,28],"facing":"south",
 "fuel":600,"rounds":6}
```

Enroll live WarTech/CustomNPC crew with role `air_defense_crew`. Sites without
eligible stationed crew remain HOLD. The normal site-defense arm command now
accepts an operational interceptor as a readiness layer. Ground Sentry deployment
still spends the native held turret item; ammunition and power are separate.

The explicit `reobfAirDefenseFixtureJar` fullPack task builds a separate fixture
mod from `src/fixture/java`, excluded from the release JAR. It only runs with
`-Drdp.airDefense.fixture=true`, creates its named disposable world, and shuts
down its own client on pass/failure. Never install this fixture in the active Lab.
The current native CAP run is pending; fixture source/build is not acceptance.

Verification 2026-12-10: native CAP launch/release, finite ammunition debit, drone reservation and crew-loss HOLD passed in the Java 8 Forge 2847 disposable server (server-cap-5.log). FullPack with the active Lab configuration now executes the formerly skipped test and FAILS: 272 tests, one failure, zero skips, invalid LINKED rows vijilancia/escola. Overall air-defense acceptance and Lab promotion remain incomplete. See docs/V3_RUNTIME_AUDIT.md, Verification of unfinished air defense, for hashes, exact receipts and remaining gates. No active Lab installation has been performed.

Restart verification server-cap-7 PASSED. Same aircraft UUID 934bd14d-0423-42b9-8dfd-4e1ee37ceefe and stable sortie UUID survived a real process restart. Native CAP registry reconstruction succeeded; repeated reconciliation retained the same entry; accepted releases remained 1 and ammunition 5, with no gain/replay. Removed target was denied. One persisted site sortie was asserted. The server saved and exited normally (0). Receipt .gradle/layered-air-defense/server-cap-7-resume.log. This closes this CAP restart scenario only; interruption at debit boundaries, unloaded/destroyed aircraft cases, full exhaustion and existing FPV STRIKE regression remain unaccepted. All other unfinished gates listed above remain open.
