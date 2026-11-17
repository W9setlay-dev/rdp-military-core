# Military Core configuration

All paths below are relative to the Minecraft instance's game directory. A V2 override replaces the entire named file. Start with the packaged copy when changing one property.

| File | Runtime controls |
| --- | --- |
| config/rdp-military-core/v3/profile.json | Access notice timing, global RC discovery budgets, spawn retry interval, default launch window, report delivery and native defense switches |
| config/rdp-military-core/v3/ai/director.json | Actor shifts by role, evaluation interval and budget, concurrent paths per dimension, actor evaluations per tick and path timeout |
| config/rdp-military-core/v3/recurrent-complex-sites.json | Exact RC template IDs, canonical site faction and facility category, source dimensions, anchors, Techguns and WarTech slots, manual waves, defense pads and local radio settings |
| config/rdp-military-core/v2/factions.json | Canonical factions and aliases, starting player reputation and trust |
| config/rdp-military-core/v2/relationships.json | Initial bilateral relations and score bands |
| config/rdp-military-core/v2/missions.json | Inspection admission, objectives, deadline, ledger rewards and cooldown |
| config/rdp-military-core/v2/facilities.json | Facility catalog used by site mappings and the mission board |

## Profiles and reload

Copy the chosen JSON from [the profile directory](../config/v3-profiles) to the instance's profile.json. The stage installer selects a packaged profile with its Profile argument. Balanced uses the prior limits. Hardcore limits reports to four local recipients and sets a shorter default dispatch window. Debug allows more time to run a manual wave. Minimal-safe suspends manual dispatch and native defense and stops new reports. Story uses balanced site behavior with its own notice timing. A profile name is an operator label. The values in the file determine behavior.

Run /faction config validate as a level 2 operator to parse and cross-check the on-disk files against the installed providers. Run /faction config reload as a level 4 operator to activate the complete set. /faction ai config validate and /faction ai config reload are equivalent entry points. Invalid reloads preserve the active profile, AI rules, faction snapshot and RC mappings. Edit files while the server is stopped or finish writing all related files before validating or reloading.

## Site settings

The optional sites object in schema version 3 inherits balanced values for omitted keys. Existing notice-only files still load.

| Field | Default | Range or effect |
| --- | --- | --- |
| natural_sites_per_tick | 8 | 1–32. Rotates through known, loaded natural RC sites per dimension tick. |
| discovery_queue_limit | 4096 | 4–4096. Maximum queued discovery chunks per dimension. |
| spawn_retry_ticks | 20 | 1–1200. Time between eligible attempts for a prepared slot. Native submissions with unknown outcomes require reconciliation. |
| launch_window_ticks | 600 | 20–72000. Default duration for newly queued manual waves. |
| report_recipient_limit | 16 | 0–32. Successful recipients per observation. Zero stops new deliveries. |
| cross_site_reports | true | Both sites must have active, loaded, powered anchors on a matching link. Existing report assignments expire at their original deadline. |
| manual_launches | true | Disabling suspends new waves and cancels still-queued native dispatch work when reconciled. The wave ledger retains prior admissions. |
| native_defense | true | Disabling withdraws Military Core's permission for automatic engagement from managed pads. |
| nuclear_escalation | false | Enables [authored HBM nuclear orders](NUCLEAR_ESCALATION.md) through the level 4 operator command. |

An individual launch can set windowTicks to 1–72000 to override the profile default. A wave's absolute expiry is written at admission. Changing only the profile default affects new waves. Changing the authored launch definition requires a new eligible request. Canonical site owner and facility definition can differ because a captured or authored installation can use another faction's facility catalog entry.

The RC file rejects unknown settings and duplicate dimensions. A routine slot must name a role in the same candidate director file. The AI file accepts evaluationsPerTick from 1 to 32 and pathTimeoutTicks from 20 to 1200, with defaults of 8 and 200. Actor paths use the timeout in force when the path starts. The director and RC mapping still require actual loaded and clear world geometry for physical movement.

## Inspection missions and standing

Mission definitions support enabled, minTrust (−100 to 100), and deadlineTicks (1–144000). Earlier files can omit them. Existing inspection behavior defaults to enabled, trust −100 and a 12000-tick deadline. Enabling an offer still requires a supported executor, a compatible issuer and site, and the configured reputation and trust. An accepted inspection retains the absolute deadline, reward values, cooldown and definition revision written at acceptance. Site ownership and current site availability are checked during progression.

Configured faction standing applies until the first standing record is stored. Later edits affect new or unrecorded players. Recorded standing and settled receipts persist.

## Current implementation boundaries

The configuration files include legacy V2 catalogs for future operation, response, industry and integration executors. Settings for those features do not establish a native capability. The current report path uses loaded Techguns witnesses and faction-scoped recipients. Durable queued communications, a native HBM power projection, independent cell escalation, physical contractor logistics and full FTB Quests progression remain open. The launch trigger named intrusion remains unavailable pending verified incident authority.
