# Recurrent Complex faction sites

Copy the packaged `config/rdp-military-core/v3/recurrent-complex-sites.json` into the server config directory if it is absent. The facility key and faction must exist in the Military configuration. Run `/faction config validate` to check the mappings and `/faction config reload` to apply changes on a running server.

## Campaign templates

Install the four `rdp_campaign_*.rcst` files from `structures/active` in the adjoining `structures/active` directory. For an existing profile, merge the four `campaign` rows into its site config so its natural and manual assignments are preserved. The campaign templates have no natural generation rules. Place each through its campaign command to record the RC receipt and register the corresponding faction facility.

| Campaign command | Template | Site behavior |
| --- | --- | --- |
| `/rdpfieldstation place` | `rdp_campaign_field_station` | Archive, actor position, and a repairable glass window |
| `/rdpoldfactory place` | `rdp_campaign_old_factory` | Survey, sensor, damaged-work revision journal, and funded repair cell |
| `/rdprducrelay place` | `rdp_campaign_rduc_relay` | RDUC logistics site with a redstone-powered console |
| `/rdpperimeter place` | `rdp_campaign_farmstead` | Civilian home, shelter, and evacuation register |

Use the loaded template's lower corner for each command. Existing campaign saves can still read their original Rewriter placement receipts, and later block repairs continue through Rewriter. In Lab, an `Unknown RC registry ID basemilitar` error paired with `Push back buffer is full` on `basemilitar.rcst` can be repaired by rewriting the ZIP container with stored entries and preserving the exact member bytes.

The installed Recurrent Complex Volts 2.0.1.4 archive was fingerprinted as `6E6B4AEF94F7FD86EEBED8D4F7B5C82DABE00B77E3289EBDB1FE7AECBF237257`. Its `FileLoader.load()` uses the case-sensitive filename stem when no explicit name is supplied, and its registry lookup uses that key directly. Thus `militar.rcst` is looked up as `militar`, not as a guessed namespace-qualified ID. The installed Techguns 2.2.0.1 and WarTech Reforged 2.0.0 optimized for NTM-CE archives were also inspected for the native deployment adapter.

The shipped mapping recognizes the active `militar.rcst` as a natural RDUC forward-base site in dimension 0. Its exact `structure.json` includes a `type: natural` generation entry with the Overworld biome/dimension presets; Military intentionally admits only dimension 0. The installed template is 26x20x16, authored by Terri1237, and declares `mod:hbm`; its NBT contains 85 tile entities and no entities. The mapping configures two Techguns guards in the persistent `rduc_ground_troops` squad and 48-block radio reports on the `rduc-military` link, but this is not proof the actors can spawn or that the template provides powered communications. Military registers discovered placements with zero initial stock; successful native deployment, report delivery, and operating-base behavior still require runtime validation.

For cross-site mappings that enable `reports`, the configured `range` bounds actors to their local radio anchor and bounds the distance between linked radio anchors (using the smaller endpoint range). Delivery also requires both anchors powered and the same non-empty link name. This prevents a matching link label from becoming an unlimited-distance communication path.

`rdp_military_base_v1.rcst` has a manual-only RDUC `rpuc_forward_base` mapping for structure-owned Techguns spawners; natural generation remains disabled, and the mapping adds no radio, resource, vehicle, or defense anchors. This is not a content-safety approval: the template contains 35 primed landmines, 46 Techguns spawner tile entities, 54 entities, and 367 tile entities. Techguns spawners inside any registered faction-owned structure now inherit its current site and faction, independent of this template or facility. Successfully inserted living Techguns mobs inside that same footprint inherit ownership; supported troop types also enter the managed actor lifecycle. Native linked mobs are reconciled after delayed site admission or reload, existing conflicting ownership is preserved, and native spawner limits are unchanged. The already-mapped `basemilitar.rcst` contains 6 primed landmines, 43 Techguns spawners, and 49 entities; its mapping configures one RDUC Techguns guard, Grad/Smerch/Uragan assets, and radar/BUK/OSA defense pads. Their configured offsets fit the template's recorded 74x85x25 bounds, but clearance from authored hazards, successful native placement, actual WarTech ammunition acceptance, and live firing behavior have not been verified. Do not treat the JSON or this bounds check as a template safety pass. `factory.rcst` also has two site-bound Chaos Insurgency guard slots; their spawn locations and combat behavior have not been runtime-tested. `nuclearsilo.rcst` contains 83 entities and four vanilla mob spawners. These counts come from the exact active profile templates, not an in-game placement test.

The mapping and template were statically audited only. `/faction config validate`, live registry-size lookup, fresh-world generation, and server-side placement/reload checks remain outstanding. Do not copy or enable the broader templates based only on their names.

## Native HBM oil and persistent garrison

The source mapping for the natural `oil` template uses `nativeHbmOil: true` instead of an `abstractResources` account. Startup validation resolves HBM's `Fluids.OIL` and its registered Forge fluid, and verifies the installed `TileEntityOilDrillBase.canPump()Z` hook. The server-side hook pauses only HBM oil-well machines inside a mapped oil site's bounds while any configured garrison slot has a persistent `ACTIVE` or `UNLOADED` asset record. It leaves HBM's own tank and fluid accounting untouched; extraction can resume after all assigned assets are retired.

The oil template is 28×19×28. The configured Techguns guard at `[14,3,3]` and parked McHeli M1A2 at `[24,3,3]` use separate 5×5 pads with solid dirt/dirt-dead floors, three clear blocks above, and no template tile entities or entities in those pad areas. This is static template evidence only; successful spawn, garrison lifecycle, and pump pause/resume still require a disposable-world runtime test.

The active RDP-V3-Lab override is not changed by this source implementation: its installed Military Core JAR does not recognize `nativeHbmOil`. Promote the matching rebuilt JAR and config together; the older strict config parser would reject the new field.

## Site autonomy, air defense, strikes, and WarTech repair

Site autonomy is explicit and defaults to `MANUAL`. `LOCAL` permits a managed defense network to coordinate only within its own loaded, operating site. `LINKED` permits coordination between loaded sites only when both sites are `LINKED`, have the same faction owner, defense-network name and non-empty radio-link name, have a powered and loaded radio anchor, and the anchors are within the smaller configured report range. `cross_site_reports` must also be enabled. A matching string by itself never creates a network; unloaded, unpowered, cross-dimension, differently owned, or differently named sites do not coordinate. Automatic engagement still requires a deployed lifecycle-managed radar/interceptor pad and an exact hostile contact inside configured territory coverage. `MANUAL` sites never engage automatically.

The source map assigns linked defense to the RDUC `militar` and `Outpost` sites on `rduc-forward`, and to the Chaos `factory` and `HostileOutpost` sites on `chaos-industrial`. `basemilitar` is `LOCAL`: its existing radar, BUK, OSA, Grad, Smerch, Uragan and McHeli assignments remain local to the operating airfield. The new forward-base and factory radar/OSA offsets are within their recorded template dimensions, but the templates have not passed a loaded collision, support-floor, hazard, or native-spawn check. A config offset is a candidate placement, not clearance evidence.

Automatic interception and site-managed deployment require the profile to enable native defense, site autonomy not to be `MANUAL`, and the site's services to be available. A closed gate denies automatic interception and prevents new automatic deployment; an unavailable linked site cannot supply radar coverage. Native pads are not forcibly retracted, preserving player-operated native behavior. Restored service can reactivate eligible pads on the next bounded update. This gate suspends automatic defense at damaged sites; it does not repair site damage.

Faction-owned loaded sites also reconcile exact HBM turret tile entities already inside
their persisted footprint. Reconciliation enrolls only RDUC, Chaos Insurgency, and
Local Military Group sites, preserves civilian and unrelated sites, and refuses to
reassign a turret that already belongs to another site. This is a bounded
loaded-world defense binding, not a claim that the turret is powered, supplied,
or has verified a target.

`basemilitar` has one finite `iskander` definition using the pinned `WARTECH_ISKANDER` provider: one initial stock, at most one launch, 24,000 ticks cooldown and a 512-block horizontal range. A permission-level-2 server console may launch it; a player must have a `USE_NETWORK` grant for the source site. Use `/faction strike <source-site-uuid> iskander <target-site-uuid>` to request a launch or `/faction strike status <site-uuid>` to inspect its ledger. Both source and target must be loaded, operating registered sites in the same dimension; the target must belong to a hostile faction and be inside the configured range. The API does not accept arbitrary coordinates or offline-player targets, and the request is not an autonomous faction action.

The operation reserves and flushes its finite ledger before constructing the native Iskander entity, assigns the native guidance target, and then records entity presence. WarTech's missile loader owns a bounded native forced-chunk-ticket window; Military Core does not create or bypass tickets and checks WarTech's native flight capacity before reservation and spawn. Because ticketed flight is an explicit exception to ordinary no-force-load simulation, keep this strike manual-only, finite, and provider-pinned; do not reuse it for autonomous or routine AI activity. HBM generic missile launch remains disabled because its provider also requests chunk tickets and is not part of this verified site path.

An impact receipt is recorded only when the pinned WarTech missile's native `moveToWithImpact(DDD)Z` reports its impact-block collision. The receipt means `NATIVE_IMPACT_OBSERVED`; it does not prove that the configured site was hit, that a desired block was damaged, or that a warhead produced a particular effect. A queued operation, entity spawn, elapsed time, or successful command response is not an impact receipt. Uncertain save/spawn outcomes remain reserved or require reconciliation rather than silently refunding stock or inventing a hit.

Managed WarTech defense assets can use WarTech's native `tryRepairDefense` interaction when the provider hash matches, the asset is active and owned by the registered site, the vehicle remains inside that site's bounds, and the repairer is a permission-level-2 player or has a `REPAIR` grant for that site. WarTech remains the owner of the actual repair calculation and material consumption (the inspected survival path consumes iron); Military Core does not set health or grant free materials. `/faction site inspect <site-uuid>` shows persisted `NATIVE_REPAIR_OBSERVED` receipts only after a successful native health increase. This is not an autonomous faction repair schedule or a general block/structure repair service.

Native API/hash verification is static evidence. Runtime launch, ticket expiry, flight, impact, repair consumption, multiplayer authorization, restart recovery, and dedicated-server behavior still require disposable-world acceptance. Do not copy these assignments into a player world or claim those behaviors from a passing config test.

## Manual-only templates

`RDP_Snow_Airbase` is mapped to `rdp:rduc` / `rpuc_airfield` with `natural: false` and `manual: true`. It is not eligible for natural generation. A permission-level-4 operator can build the exact mapped template at its lower corner with:

```text
/faction site build RDP_Snow_Airbase <minX> <minY> <minZ> confirm
```

The command uses Recurrent Complex's original transform and writes a persistent placement binding only after RC reports a completed placement with no generation-info ID. It refuses unknown or non-manual templates, dimensions not enabled by the mapping, unloaded chunks, world-border/build-height violations, claims, protected regions, overlapping placements, or an unreconciled Military save. It does not force-load chunks. Repeating the same command at the same origin reuses the saved receipt; a missing or inconsistent receipt is reported for reconciliation instead of silently rebuilding. The placement is registered as an RDUC airfield with no automatic troop or vehicle deployment from this manual-only mapping.

The Snow Airbase is 448×38×256 blocks, so prepare and validate it in a fresh disposable world; a normal player view distance may not keep its entire footprint loaded. Do not run the builder in an existing player save.

Required manual templates may declare the same supported anchors and operational capabilities as assigned RC sites. Automatic capabilities still follow the existing profile, ownership, loaded-area, and readiness rules. Optional manual templates such as the Snow Airbase accept ownership only.

This example uses an illustrative ID and offsets. Set the offsets for the actual template before enabling the row. Coordinates are relative to the template's minimum corner. Military applies RC's saved rotation and mirror to positions and facings.

```json
{
  "version": 1,
  "sites": [
    {
      "id": "PreparedOutpost",
      "faction": "rdp:rduc",
      "facility": "rpuc_manufacturing",
      "dimensions": [0],
      "natural": true,
      "campaign": "rdp.site.foundation_field_station",
      "anchors": {
        "archive": [4, 2, 3],
        "actor": [7, 2, 3],
        "radio": [8, 3, 3]
      },
      "techguns": [
        {"id": "sentry", "type": "techguns:armysoldier", "role": "guard", "offset": [6, 2, 7], "facing": "north"}
      ],
      "reports": {"range": 48, "ticks": 200, "link": "frontier"},
      "wartech": [
        {"id": "radar", "type": "RADAR_9S18", "initialPower": 1200000, "offset": [10, 1, 10], "facing": "north"},
        {"id": "launcher", "type": "BUK_M3", "initialPower": 1200000, "interceptors": 4, "offset": [20, 1, 10], "facing": "north"}
      ],
      "defense": {"network": "frontier", "pads": ["radar", "launcher"], "territoryRadius": 96, "linkRange": 512},
      "launches": [
        {
          "id": "patrol",
          "trigger": "manual",
          "maxWaves": 3,
          "cooldownTicks": 1200,
          "troops": [
            {"id": "lead", "type": "techguns:commando", "role": "guard", "offset": [4, 1, 9], "facing": "south"}
          ],
          "drones": [
            {"id": "observer", "offset": [10, 12, 10], "waypoint": [22, 14, 22], "facing": "south"}
          ]
        }
      ]
    }
  ]
}
```

- Set `natural` to adopt completed RC world-generation placements. Set `campaign` to let the matching campaign command place and bind one copy. Both can be enabled on the same row. Natural copies have independent faction ownership and rosters.
- Campaign anchors are `archive` (bookshelf) and `actor` (standing space) for `rdp.site.foundation_field_station`, `survey`, `sensor`, `repair`, and `journal` for `rdp.site.old_factory`, `console` for `rdp.site.rduc_relay`, and `home`, `shelter`, and `register` for `rdp.site.nearby_farmstead`. The factory survey and repair anchors use iron blocks and the journal anchor uses air.
- A field station campaign mapping can also opt into window maintenance with a separate `repair` anchor. Military checks the actual registered template for vanilla glass at that position when validating the mapping. The inspected `Outpost` template (SHA-256 `D0F8E851C3028D02C2771489BE4E17ACD5A016DB665D4AA5C175C8DAEC99B3F0`) has a glass window block at local `[8, 3, 3]`. The campaign command records the approved cell when placing the site. Previously placed sites without a recorded window retain their existing behavior.
- At a committed, damaged field station with an approved repair window and stock, an operator can run `/rdpfieldstation repair`. The work order reserves one site stock unit and places glass only into that air block through Rewriter. An occupied cell releases the reservation. Inspect the operation and receipt with `/faction operations` and `/faction site inspect <site>`. The initial placement receipt and the maintenance receipt are independent. A later loss of the repaired block suspends service and preserves the historical repair. This first window work order supports one committed repair per station.
- The verified Techguns archive supports Army Soldier, Commando, Bandit and Stormtrooper enrollment. Give troops supported blocks and clear standing space. Enrolled troops send visible injury-source reports to nearby same-site allies. Same-faction inter-site reports require matching link names, powered radio anchors, both actors inside their local radio coverage, and the anchors within the smaller configured range.
- An actor slot can pin a `routine` with template-relative `duty` and `rest` offsets, for example `"routine": {"duty": [9,13,4], "rest": [4,13,4]}`. Both positions must be distinct and inside the template. Choose a role in the AI director profile. Rotation and mirror transform the anchors with the slot, and the enrollment receipt saves the resulting schedule. Existing actors keep their saved schedules. Use `/faction ai routine` to edit one explicitly.
- A site may define up to eight named `squads`, each listing 1–32 unique IDs from its non-vehicle Techguns actor slots. The stable squad record is created per placed site and eligible enrolled actors join it; invalid, missing, or vehicle slots are rejected during config loading. For `militar`, `rduc_ground_troops` groups `rduc_guard` and `rduc_guard_north`.
- Use `/faction ai actor <uuid>` to inspect duty, rest, travel and blocked destinations. A blocked destination pauses the actor's owned navigation path so it can try again after the space clears. Confirmed native roster deaths retire the actor and show the cause, position, time, immediate source and attribution in the same command. Vanilla direct melee and verified arrow source pairs support attribution. Other causes retain unknown authorship when no supported evidence is available.
- Run `/faction launch rdp:rduc` to list events or `/faction launch rdp:rduc patrol` to queue a manual wave. Select a site UUID if more than one accessible site matches. Grant a player access with `/faction access grant <site UUID> <player UUID> USE_NETWORK`. The server checks that the requesting player is still present and authorized before dispatch. The console can approve its own launch. Automatic intrusion waves are held pending a verified incident authority path. Keep event IDs stable to retain wave counts and cooldowns.
- A wave can contain up to eight troops and drones total. Drones are unarmed WarTech recon UAVs with a template-relative observation waypoint. Use clear air for the launch and waypoint and plan a clear flight path. Launches stay queued for up to 600 ticks while slots are blocked or unavailable. A partial wave consumes one configured wave, and its deployed entities keep their existing identities.
- Defense pads automatically deploy when their committed vehicle is unmanned and on its pad. A loaded, operating `RADAR_9S18` in the same faction and named network enables `BUK_M3` or `OSA` engagement. Keep radar and launcher within the configured link range. Set optional `initialPower` and `interceptors` on new pads for a one-time initial supply. Replenish them through WarTech's normal inventory and power systems. Military permits engagement only for confirmed hostile air contacts inside configured coverage. A radius of zero covers the airspace directly above the structure and a positive radius extends that coverage horizontally. WarTech supplies the contact data, firing conditions and interceptor behavior.
- Lifecycle-managed MLRS slots may additionally set `ammunition` (0–16); only `GRAD`, `SMERCH`, and `URAGAN` accept this setting. Zero leaves the slot without an initial ammunition supply. The Lab `basemilitar` slots provision four rounds each. A matching active RDUC slot is required for the evidence-triggered event definitions; a JSON event does not spawn an extra unmanaged launcher.
- Candidate validation checks the faction, facility, template and installed slot types before replacing an active configuration. On restart, a submitted slot needs a matching registered entity before it can settle. Missing or ambiguous outcomes are held for reconciliation. Inspect them with `/faction entities` and `/faction adapter status`. Preserve the world with its matching binaries when rolling back.

## Live faction assignment matrix

The active Lab uses four installed RC factions for existing natural structures. `rdp:rduc` is canonical; legacy `rdp:rpuc` faction values are normalized on read. Stable mission, facility, slot, and quest-stage identifiers that contain `rpuc` are retained for existing save/config compatibility:

- `militar` -> RDUC forward base with two configured Techguns guard slots enrolled in `rduc_ground_troops`.
- `militar` -> RDUC forward base with two configured Techguns guard slots, a linked local radar/OSA network, and the `rduc-forward` radio link.
- `Outpost` -> RDUC forward-base site using the documented archive and field-station actor markers; it does not add an unverified NPC roster. Its linked radar/OSA assets use the same `rduc-forward` network.
- `basemilitar` -> RDUC airfield with one configured Techguns guard, three MLRS assets, three existing air-defense pads, local-only defense autonomy, and one finite operator-initiated WarTech Iskander strike.
- `factory` -> Chaos Insurgency industrial factory with two guards and a linked local radar/OSA network.
- `HostileOutpost` -> Chaos Insurgency forward site with linked radar/OSA assets on `chaos-industrial`.
- `factory` has two configured site-bound Chaos guard slots; no mobile frontline planner is implemented by this configuration.
- `puesto` -> Local Military Group outpost.

The `nuclearsilo` and `HostileOutpost` templates are the optional RDUC-versus-Chaos nuclear pair. They require the exact template-relative HBM anchors and remain disabled until `nuclear_escalation=true` and the HBM provider hash is verified.

The active `Outpost.rcst` has a documented RDUC field-station mapping and exact marker offsets. Its archived template payload is byte-identical to `HostileOutpost.rcst` and `MeridianCheckpoint.rcst`, but Recurrent Complex identifies them by their case-sensitive filename stems; only `Outpost` is assigned to RDUC, while `HostileOutpost` remains assigned to Chaos. `MeridianCheckpoint` is left unassigned rather than inferring its faction from the shared payload. Generic military-looking templates are likewise not assigned without evidence. `rduc_oil_rig_01.rcst` remains unassigned until an appropriate facility/production mapping is verified. `rdp_military_base_v1.rcst` is assigned to RDUC as manual-only, but its authored hazards and entities remain unreviewed; do not generate or place it in an existing player save. The mapping does not manage embedded vehicles, defenses, or other authored entities.

The structure command ownership matrix is separate from RC mapping:

- RDUC: `MilitaryBaseStructure`, `AircraftCarrier`.
- Chaos Insurgency: `FactoryBig`, `FactoryHouseBig`, `FactoryHouseSmall`, `Train`, `SmallTrainstation`.
- Local Military Group: `SurvivorHideout`.

RC entries must remain in `recurrent-complex-sites.json`; native Techguns entries must remain in `structures.json` with a verified placement callback. Do not enable RDP-owned or `rdp_structure_overhaul` provider entries merely by adding an RC template ID.

## McHeliCE ground assignments

The packaged `basemilitar` mapping assigns three RDUC assets to the airfield. The motor pool uses a native M1A2 with the bundled `m1a2_1` texture. The runway watch is a native Mk.15 with a gunner in seat 0. The response M1A2 has a driver in seat 0 and a machine gunner in seat 1. The route stays on the western paved strip between template offsets `[11, 1, 26]` and `[11, 1, 36]`. The slot offsets are local to the structure and follow its placement rotation and mirror.

Add a `mcheli` array to a Recurrent Complex site mapping to author additional slots. Each row specifies `id`, the registered McHeliCE item in `type`, `duty`, `offset` and `facing`. `texture` selects a compatible native texture and `fuel` supplies an initial native fuel amount. `TURRET` takes a fixed McHeliCE vehicle and a zero-based `gunnerSeat`. `FRONTLINE` takes a tank chassis and a short, loaded, clear `frontline` post inside the same site. It can also take a gunner seat. `rounds` are a finite commissioning amount for the assigned seat's compatible machine gun. Supply beyond commissioning uses McHeliCE's native mechanisms.

Use `/faction ai vehicle list <site-uuid>` to list the assets. Both the list and `/faction ai vehicle status <asset-uuid>` show the native model, texture, fuel, crew, rounds and duty state when the vehicle is loaded. Grant a player access with `/faction access grant <site-uuid> <player-uuid> USE_VEHICLE`. The mount and inventory checks use current site ownership and hostilities as well as the permit. Ordinary McHeliCE vehicles retain their usual access behavior.

A frontline driver moves between its own pad and authored post during the site's authorized checkpoint engagement or a living hostile player's presence inside the site. The driver brakes on unsafe geometry and returns when pressure ends. Crew use native McHeliCE seats and ammunition. The targeting check requires hostile faction or player conflict, an accountable operating site, visibility, and a target within the site's bounds. During a checkpoint-only response, mobile gunners can engage enrolled challenger infantry near the objective. A fixed turret can defend its site independently. RDUC uses the player's explicit conflict state, including war, open conflict and truce. Other factions can react to their own hostile relations or the configured war-level standing threshold. Missing or incompatible providers leave the relevant McHeliCE slots unavailable.

AIR_PATROL assigns a native McHeliCE helicopter and pilot to a Wingman reconnaissance sortie. Place a registered Wingman HELIPAD marker directly under the slot, with a unique base ID and pad ID. The frontline offset sets the orbit center, 8 to 32 blocks above the pad. Keep the approach and orbit clear and inside loaded site airspace. A living hostile player inside the site or an authorized checkpoint engagement allows one sortie per alert. Clearing the alert, reaching fuel reserve, or approaching the site airspace boundary requests native return and landing. The vehicle status command reports native flight phases, missing helipad, or required recovery. The bundled basemilitar AH-1Z remains grounded until its native helipad is registered. Its gunner uses finite native rounds and the site hostility and visibility rules while Wingman reports ON_STATION.

`FPV` is a separate, crewless McHeli duty available only for `mcheli:fpvof34` (`fpvbombaa`) and `mcheli:fpvskyrusoriz` (`fpvbombat`) on the exact EAA3 provider archive. Configure exactly one `rounds`, finite `fuel`, a `frontline` post 8 to 32 blocks above the pad, and an `offset` directly above a registered Wingman HELIPAD marker. The route and full site footprint must be loaded; the site must be operating and owned by RDUC or Chaos. A single STRIKE pass is submitted only during an active frontline engagement. Native target resolution is replaced with the RDP site/faction policy; non-player targets must be current checkpoint challengers, and targets must be outside a 16-block horizontal buffer around the site with no non-hostile living entity within 12 blocks. The configured round is a one-time per-airframe commissioning quota, not an inventory-backed item debit or recurring site stock; direct player weapon use and manual resupply are denied. A recorded `NATIVE_USE_ACCEPTED` means McHeli accepted the native weapon call only; it is not an impact, damage, or block-destruction receipt. A saved mid-sortie FPV is not relaunched after registry loss and reports `RECONCILE_NEEDED`.

The original `basemilitar.rcst` has no Wingman HELIPAD marker. A separately verified reversible candidate now adds one HELIPAD at local `[16,0,56]` under the active `rduc_frontline_fpv` slot `[16,1,56]`, with the configured frontline post at `[16,15,70]`. This proves the static template patch and active config mapping; it does not prove native placement, aircraft spawn, Wingman steering, weapon impact, or recovery. Those remain disposable-lab checks and must not be inferred from the template or config.

The active override also contains three optional naval-template declarations with `faction: null`, `commissioning: DISABLED`, and `factionAssignment: UNASSIGNED`. The parser preserves these as inactive metadata, reports their count, and never registers them as faction sites or deploys naval assets. This compatibility handling does not implement DGG-51 behavior or make McHeli custom packs a dependency.
