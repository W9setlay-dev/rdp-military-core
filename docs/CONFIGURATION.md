# Military Core configuration

All paths below are relative to the Minecraft instance's game directory. A V2 override replaces the entire named file. Start with the packaged copy when changing one property.

The canonical RDUC faction ID is `rdp:rduc` (V2 config key `rduc`). Legacy `rdp:rpuc` values are accepted and normalized when read. Existing `rpuc_*` mission, facility, slot, and quest-stage identifiers are durable content IDs and intentionally remain unchanged.

| File | Runtime controls |
| --- | --- |
| config/rdp-military-core/v3/profile.json | Access notice timing, global RC discovery budgets, spawn retry interval, default launch window, report delivery and native defense switches |
| config/rdp-military-core/v3/ai/director.json | Actor shifts by role, evaluation interval and budget, concurrent paths per dimension, actor evaluations per tick and path timeout |
| config/rdp-military-core/v3/recurrent-complex-sites.json | Exact RC template IDs, canonical site faction and facility category, source dimensions, anchors, Techguns and WarTech slots, manual waves, defense pads and local radio settings |
| config/rdp-military-core/v2/factions.json | Canonical factions and aliases, starting player reputation and trust |
| config/rdp-military-core/v2/relationships.json | Initial bilateral relations and score bands |
| config/rdp-military-core/v2/missions.json | Inspection admission, objectives, deadline, ledger rewards and cooldown |
| config/rdp-military-core/v2/facilities.json | Facility catalog used by site mappings and the mission board |
| config/rdp-military-core/events/*.json | Phase-, reconnaissance-, and military-escalation-triggered WarTech/HBM event definitions |

## Profiles and reload

Copy the chosen JSON from [the profile directory](../config/v3-profiles) to the instance's profile.json. The stage installer selects a packaged profile with its Profile argument. Balanced uses the prior limits. Hardcore limits reports to four local recipients and sets a shorter default dispatch window. Debug allows more time to run a manual wave. Minimal-safe suspends manual dispatch and native defense and stops new reports. Story uses balanced site behavior with its own notice timing. A profile name is an operator label. The values in the file determine behavior.

Run /faction config validate as a level 2 operator to parse and cross-check the on-disk files against the installed providers. Run /faction config reload as a level 4 operator to activate the complete set. /faction ai config validate and /faction ai config reload are equivalent entry points. Invalid reloads preserve the active profile, AI rules, faction snapshot and RC mappings. Edit files while the server is stopped or finish writing all related files before validating or reloading.

Event definitions load at startup. Phase events use a Core selector such as `harvest:INITIAL_OCCLUSION` or `flood:INUNDATION`; a definition may also have an evidence `escalationTrigger` and a `militaryEscalationTrigger`. Player incidents match when reputation is at or below the configured threshold. If several player-response definitions match, the scheduler selects only the most severe eligible threshold (−20, then −50, then −80 as standing worsens); equal-tier definitions are selected deterministically from the incident ID. Hostile non-player reconnaissance selects one configured response per verified fresh contact, subject to its faction, dimension, and maximum contact age. A `militaryEscalationTrigger` uses an exact per-operation `level` from accepted `PhaseAdvanceEvent` transitions; the phase-event faction must match the event definition's faction. Levels are bounded from 1 to 100. Air-defense defaults use levels 1, 2, and 3 for early, midgame, and late responses. When phase and military-escalation triggers match the same operation, the event ID/operation key prevents duplicate scheduling. RDUC MLRS dispatch still requires an active lifecycle-managed artillery slot; a failed dispatch is logged and is not retried. The air-defense network resolves its origin from the nearest loaded, operable RDUC site whose active recurrent-complex mapping declares a defense configuration. It does not fall back to static world-origin coordinates; all network nodes must have loaded, collision-free, supported placement or the event fails explicitly. Pending event schedules are held in memory and are lost on server shutdown, so these events do not have durable delivery. Static validation and unit tests do not establish that a site is physically clear or that WarTech accepts the loadout in a live world.

## Site settings

The optional sites object in schema version 3 inherits balanced values for omitted keys. Existing notice-only files still load.

| Field | Default | Range or effect |
| --- | --- | --- |
| natural_sites_per_tick | 8 | 1–32. Rotates through known, loaded natural RC sites per dimension tick. |
| discovery_queue_limit | 4096 | 4–4096. Maximum queued discovery chunks per dimension. |
| spawn_retry_ticks | 20 | 1–1200. Time between eligible attempts for a prepared slot. Native submissions with unknown outcomes require reconciliation. |
| launch_window_ticks | 600 | 20–72000. Default duration for newly queued manual waves. |
| report_recipient_limit | 16 | 0–32. Successful recipients per observation. Zero stops new deliveries. |
| cross_site_reports | true | Both sites need active, loaded, powered anchors on the same link; actors must be within their local `reports.range`, and linked anchors must be within the smaller endpoint range. Existing report assignments expire at their original deadline. |
| manual_launches | true | Disabling suspends new waves and cancels still-queued native dispatch work when reconciled. The wave ledger retains prior admissions. |
| native_defense | true | Disabling withdraws Military Core's permission for automatic engagement from managed pads. |
| nuclear_escalation | false | Enables [authored HBM nuclear orders](NUCLEAR_ESCALATION.md) through the level 4 operator command. |
| player_access_incidents | true | Persist and penalize unauthorized entry or harvesting inside registered site bounds, plus permission-denied actions. Allied faction membership or an `ENTER_SITE` grant authorizes entry; harvesting additionally requires faction authority or an `EXTRACT_RESOURCE` grant. Low-standing escalation overrides these permissions. Entry/harvest observations are not gated on site staffing. Does not count service outages, attacks, or strikes. |
| access_incident_reputation_penalty | -5 | Reputation change per unique player/site/kind/action/cooldown-window incident; range −20 to −1. |
| escalation_watch_reputation | -20 | Reputation at or below which the player is WATCH; range −100 to −1. |
| escalation_hostile_reputation | -50 | Reputation at or below which the player is HOSTILE; must be below WATCH. |
| escalation_war_reputation | -80 | Reputation at or below which the player is WAR; must be below HOSTILE. This label does not itself declare a faction war or authorize a response. |

An individual launch can set windowTicks to 1–72000 to override the profile default. A wave's absolute expiry is written at admission. Changing only the profile default affects new waves. Changing the authored launch definition requires a new eligible request. Canonical site owner and facility definition can differ because a captured or authored installation can use another faction's facility catalog entry.

The RC file rejects unknown settings and duplicate dimensions. The active site map now configures RDUC guards at its forward base and airfield and two Chaos guards at its factory. Guard actors use the existing bounded guard routine; this is local site behavior, not a mobile or advancing frontline planner. A routine slot must name a role in the same candidate director file. The AI file accepts evaluationsPerTick from 1 to 32 and pathTimeoutTicks from 20 to 1200, with defaults of 8 and 200. Actor paths use the timeout in force when the path starts. The director and RC mapping still require actual loaded and clear world geometry for physical movement.

## Mission board, evidence and quest mirror

Mission definitions support `enabled`, `minTrust` (−100 to 100), and `deadlineTicks` (1–144000). Earlier files can omit them. An offer requires a supported executor, compatible issuer and site, and the configured reputation and trust. Accepted contracts retain their deadline, rewards, cooldown and configuration revision.

Two executor paths are currently supported:

- `rpuc_site_inspection`: accept and inspect while present at the issuing site, then report there.
- `rpuc_facility_repair`: offered only at an operating, damaged, stock-backed Old Factory with the committed authored template. The player must accept and inspect at that site, run `/faction mission repair` to reserve the existing finite site stock and request the verified repair, then report only after the Military ledger contains a committed Rewriter receipt for that player and the site is restored.

Completion and reward settlement are committed by Military Core. Afterwards, the server grants `rdp.military.mission.<definition>` through GameStages. FTB Quests `gamestage` tasks are personal, reward-free display mirrors; they cannot complete or reward the Military contract. The repair mirror is under `config/ftbquests/normal/chapters/4d70636f/`; the RDP-V3-Lab integration adds this chapter to the existing index without replacing other quest files. If a stage grant is unavailable, the command reports that the Military completion is saved but the mirror is not synchronized. The quest mirror is configuration evidence only; it has not been verified in a running world.

The catalog entries `rpuc_supply_delivery`, `rpuc_anomaly_survey`, `rpuc_civilian_evacuation`, and `rpuc_vehicle_transfer` remain disabled and unavailable. Existing admin stock entries are not proof that a player collected and delivered supplies; Old Factory campaign survey evidence is not a generic safe-marker investigation; the farmstead evacuation has its own separate quest ledger and civilian-site issuer; and no verified vehicle-ownership-transfer receipt exists. Setting `enabled` to true does not create an executor: unsupported objective chains still cannot be accepted.

The repair executor requires the pinned Rewriter provider to verify successfully before its offer appears. Site ownership and operating state are rechecked during progression; a verified repair by another player, an administrative stock edit, or an uncommitted/ambiguous Rewriter result cannot complete the contract.

Configured faction standing applies until the first standing record is stored. Later edits affect new or unrecorded players. Recorded standing and settled receipts persist.

Entering a registered site without owner/allied faction access, an `ENTER_SITE` grant, or operator authority—or despite low-standing escalation—generates a durable unauthorized-entry incident. Successful harvesting without owner/allied faction authority or an `EXTRACT_RESOURCE` grant—or despite low standing—generates an unauthorized-extraction incident. These observations apply even when a site is inactive; only tile/network interaction denial requires an operating site with a loaded, active, verified faction actor in its bounds. Territory claims never cancel block-break events or ordinary block interactions; player mining, explosions, and entity-driven block damage remain native. Mining observations are recorded after harvest and do not roll back the break. Permission-denied placement and protected-tile/network actions generate restricted-access incidents. Incidents lower the player's reputation with the owning faction and are deduplicated by player, site, kind, action, and cooldown window; the cooldown uses `notice_cooldown_ticks`. Entry detection is server-side and queues bounded receipt writes while another snapshot is pending. Each receipt retains the policy revision and position where applicable. The `/faction ai escalation <player-uuid> <faction>` operator query reports reputation, the derived stage, and recent incident evidence. WATCH/HOSTILE/WAR are policy stages only: this slice does not change faction relations, launch campaigns, or authorize force. Other approved incident sources remain separate and unimplemented until their owner APIs provide verified receipts.

## Current implementation boundaries

The configuration files include legacy V2 catalogs for future operation, response, industry and integration executors. Settings for those features do not establish a native capability. The current report path uses loaded Techguns witnesses and faction-scoped recipients. Durable queued communications, a native HBM power projection, independent cell escalation, physical contractor logistics and mission families beyond the two evidence-backed executors remain open. Intrusion evidence is now available for permission-denied actions at operating registered sites only; airspace entry, damage, extraction, hostile assistance, and native strikes still require verified incident authority.
