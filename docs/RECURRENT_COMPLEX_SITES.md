# Recurrent Complex faction sites

Copy the packaged `config/rdp-military-core/v3/recurrent-complex-sites.json` into the server config directory if it is absent. The facility key and faction must exist in the Military configuration. Run `/faction config validate` to check the mappings and `/faction config reload` to apply changes on a running server.

The installed Recurrent Complex Volts 2.0.1.4 archive was fingerprinted as `6E6B4AEF94F7FD86EEBED8D4F7B5C82DABE00B77E3289EBDB1FE7AECBF237257`. Its `FileLoader.load()` uses the case-sensitive filename stem when no explicit name is supplied, and its registry lookup uses that key directly. Thus `militar.rcst` is looked up as `militar`, not as a guessed namespace-qualified ID. The installed Techguns 2.2.0.1 and WarTech Reforged 2.0.0 optimized for NTM-CE archives were also inspected for the native deployment adapter.

The shipped mapping recognizes the active `militar.rcst` as a natural RDUC forward-base site in dimension 0. Its exact `structure.json` includes a `type: natural` generation entry with the Overworld biome/dimension presets; Military intentionally admits only dimension 0. The installed template is 26x20x16, authored by Terri1237, and declares `mod:hbm`; its NBT contains 85 tile entities and no entities. The mapping configures two Techguns guards in the persistent `rduc_ground_troops` squad and 48-block radio reports on the `rduc-military` link, but this is not proof the actors can spawn or that the template provides powered communications. Military registers discovered placements with zero initial stock; successful native deployment, report delivery, and operating-base behavior still require runtime validation.

For cross-site mappings that enable `reports`, the configured `range` bounds actors to their local radio anchor and bounds the distance between linked radio anchors (using the smaller endpoint range). Delivery also requires both anchors powered and the same non-empty link name. This prevents a matching link label from becoming an unlimited-distance communication path.

`rdp_military_base_v1.rcst` remains excluded pending a safe-content pass; it contains 35 primed landmines, 46 Techguns spawner tile entities, 54 entities, and 367 tile entities. The already-mapped `basemilitar.rcst` contains 6 primed landmines, 43 Techguns spawners, and 49 entities; its mapping configures one RDUC Techguns guard, Grad/Smerch/Uragan assets, and radar/BUK/OSA defense pads. Their configured offsets fit the template's recorded 74x85x25 bounds, but clearance from authored hazards, successful native placement, actual WarTech ammunition acceptance, and live firing behavior have not been verified. Do not treat the JSON or this bounds check as a template safety pass. `factory.rcst` also has two site-bound Chaos Insurgency guard slots; their spawn locations and combat behavior have not been runtime-tested. `nuclearsilo.rcst` contains 83 entities and four vanilla mob spawners. These counts come from the exact active profile templates, not an in-game placement test.

The mapping and template were statically audited only. `/faction config validate`, live registry-size lookup, fresh-world generation, and server-side placement/reload checks remain outstanding. Do not copy or enable the broader templates based only on their names.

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
- `Outpost` -> RDUC forward-base site using the documented archive and field-station actor markers; it does not add an unverified NPC roster.
- `basemilitar` -> RDUC airfield with one configured Techguns guard, three MLRS assets, and three air-defense pads.
- `factory` -> Chaos Insurgency industrial factory.
- `factory` has two configured site-bound Chaos guard slots; no mobile frontline planner is implemented by this configuration.
- `puesto` -> Local Military Group outpost.

The `nuclearsilo` and `HostileOutpost` templates are the optional RDUC-versus-Chaos nuclear pair. They require the exact template-relative HBM anchors and remain disabled until `nuclear_escalation=true` and the HBM provider hash is verified.

The active `Outpost.rcst` has a documented RDUC field-station mapping and exact marker offsets. Its archived template payload is byte-identical to `HostileOutpost.rcst` and `MeridianCheckpoint.rcst`, but Recurrent Complex identifies them by their case-sensitive filename stems; only `Outpost` is assigned to RDUC, while `HostileOutpost` remains assigned to Chaos. `MeridianCheckpoint` is left unassigned rather than inferring its faction from the shared payload. Generic military-looking templates are likewise not assigned without evidence. `rduc_oil_rig_01.rcst` remains unassigned until an appropriate facility/production mapping is verified, and `rdp_military_base_v1.rcst` remains excluded because its authored mines, spawners, and entities have not passed a safety review.

The structure command ownership matrix is separate from RC mapping:

- RDUC: `MilitaryBaseStructure`, `AircraftCarrier`.
- Chaos Insurgency: `FactoryBig`, `FactoryHouseBig`, `FactoryHouseSmall`, `Train`, `SmallTrainstation`.
- Local Military Group: `SurvivorHideout`.

RC entries must remain in `recurrent-complex-sites.json`; native Techguns entries must remain in `structures.json` with a verified placement callback. Do not enable RDP-owned or `rdp_structure_overhaul` provider entries merely by adding an RC template ID.
