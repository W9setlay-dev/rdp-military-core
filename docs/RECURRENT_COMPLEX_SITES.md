# Recurrent Complex faction sites

Copy the packaged `config/rdp-military-core/v3/recurrent-complex-sites.json` into the server config directory if it is absent. The shipped site list is empty. Add the case-sensitive ID that Recurrent Complex reports for each prepared structure. The facility key and faction must exist in the Military configuration. Run `/faction config validate` to check the mappings and `/faction config reload` to apply changes on a running server.

The tested providers are Recurrent Complex Volts 2.0.1.4, Techguns 2.2.0.1, and WarTech Reforged 2.0.0 optimized for NTM-CE. Native troop and vehicle deployment checks the installed provider archive.

This example uses an illustrative ID and offsets. Set the offsets for the actual template before enabling the row. Coordinates are relative to the template's minimum corner. Military applies RC's saved rotation and mirror to positions and facings.

```json
{
  "version": 1,
  "sites": [
    {
      "id": "PreparedOutpost",
      "faction": "rdp:rpuc",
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
- The verified Techguns archive supports Army Soldier, Commando, Bandit and Stormtrooper enrollment. Give troops supported blocks and clear standing space. Enrolled troops send visible injury-source reports to nearby same-site allies. Same-faction inter-site reports require matching link names and a powered block at each radio anchor.
- An actor slot can pin a `routine` with template-relative `duty` and `rest` offsets, for example `"routine": {"duty": [9,13,4], "rest": [4,13,4]}`. Both positions must be distinct and inside the template. Choose a role in the AI director profile. Rotation and mirror transform the anchors with the slot, and the enrollment receipt saves the resulting schedule. Existing actors keep their saved schedules. Use `/faction ai routine` to edit one explicitly.
- Use `/faction ai actor <uuid>` to inspect duty, rest, travel and blocked destinations. A blocked destination pauses the actor's owned navigation path so it can try again after the space clears. Confirmed native roster deaths retire the actor and show the cause, position, time, immediate source and attribution in the same command. Vanilla direct melee and verified arrow source pairs support attribution. Other causes retain unknown authorship when no supported evidence is available.
- Run `/faction launch rdp:rpuc` to list events or `/faction launch rdp:rpuc patrol` to queue a manual wave. Select a site UUID if more than one accessible site matches. Grant a player access with `/faction access grant <site UUID> <player UUID> USE_NETWORK`. The server checks that the requesting player is still present and authorized before dispatch. The console can approve its own launch. Automatic intrusion waves are held pending a verified incident authority path. Keep event IDs stable to retain wave counts and cooldowns.
- A wave can contain up to eight troops and drones total. Drones are unarmed WarTech recon UAVs with a template-relative observation waypoint. Use clear air for the launch and waypoint and plan a clear flight path. Launches stay queued for up to 600 ticks while slots are blocked or unavailable. A partial wave consumes one configured wave, and its deployed entities keep their existing identities.
- Defense pads automatically deploy when their committed vehicle is unmanned and on its pad. A loaded, operating `RADAR_9S18` in the same faction and named network enables `BUK_M3` or `OSA` engagement. Keep radar and launcher within the configured link range. Set optional `initialPower` and `interceptors` on new pads for a one-time initial supply. Replenish them through WarTech's normal inventory and power systems. Military permits engagement only for confirmed hostile air contacts inside configured coverage. A radius of zero covers the airspace directly above the structure and a positive radius extends that coverage horizontally. WarTech supplies the contact data, firing conditions and interceptor behavior.
- Candidate validation checks the faction, facility, template and installed slot types before replacing an active configuration. On restart, a submitted slot needs a matching registered entity before it can settle. Missing or ambiguous outcomes are held for reconciliation. Inspect them with `/faction entities` and `/faction adapter status`. Preserve the world with its matching binaries when rolling back.
