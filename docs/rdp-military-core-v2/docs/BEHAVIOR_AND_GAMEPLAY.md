# End-to-end gameplay: a living RDP faction world

## Persistent organization

RDUC (`rdp:rduc`) operates infrastructure across territory rather than existing only as nearby NPC spawns. Legacy `rdp:rpuc` faction values are normalized on read; durable `rpuc_*` mission and facility identifiers remain unchanged for saved-world compatibility. Sites have UUID identity, owners, personnel capacity, stored resources, access tiers, repair state and abstract links to other sites. An airfield, power plant, outpost, logistics center and manufacturing facility each have meaning even while no players are nearby. Offscreen simulation may update strategic state; native block machine production is never fabricated while unloaded.

Chaos Insurgency is a distinct competing faction with its own persistent membership, sites and relationships. Civilian settlements are protected service communities with different permitted behavior. SCP and parasite entities are classified as **anomaly categories**, not forcibly recruited into a military faction.

## State transitions

Faction: neutral -> cooperative -> allied OR unfriendly -> hostile, with policy-driven recovery; no sudden permanent diplomatic changes because of one player.

Player: visitor -> contractor -> technician -> vehicle operator -> site manager, gated by reputation, trust, actual GameStages and contracts. Permissions can be reviewed or revoked; client UI only requests a server decision.

Site: unregistered -> operational -> strained -> damaged/offline -> recovering -> operational. Contested/control-transfer is separate from physical condition. Repair requires services, time and real available materials (or clearly defined abstract economy sources).

Vehicle: proposed -> reserved -> spawned -> assigned -> active -> parked/repairing -> retired. Actual physical creation remains disabled until native registry identifiers, spawn contexts, seats and permission hooks have been proven.

Event: reported -> verified -> scheduled -> executing -> outcome -> cooldown -> archive. No arbitrary "spawn 8 NPCs because the player is close" behavior.

## Typical interactions

**Cooperative player:** A facility dispatcher offers work orders, access checks verify local permissions, the player repairs a disabled facility and receives a single server-side reward. Later trust unlocks manufacturing use or a properly transferred vehicle entitlement. The transfer survives server restart and dismount; it does not remove native ownership rights from other mods without a verified adapter.

**Hostile player:** Damage to a claimed structure creates a site incident and evidence entry. Nearby NPCs can warn, investigate and move the site into alert; repeating a validated infraction can suspend access and trigger a bounded response. The player can withdraw, pay restitution where configured, negotiate or contest the facility through a configured mission. Responses always respect world-spawn protection and global caps.

**Anomaly incident:** RDP Core emits a confirmed anomaly incident; Military Core checks whether an RDUC-controlled site is at risk, schedules observation, relief or containment support and asks SCP Controller only for actions that belong to that mod. RDP Chunk Rewriter modifies terrain independently. Interference can obscure reports without magically making an innocent player guilty.

**Transport disruption:** A fictional in-game logistics hub enters `strained`, then schedules a resource recovery operation. The mission board generates delivery, repair or escort jobs instead of instantly teleporting resources into storage. Supply and energy status have visible consequences.

**Site control:** After a completed event establishes control transfer, claims and all attached asset permissions are updated in a transaction. Contested sites remain unable to duplicate workshops, vehicles or NPC personnel.

**Territory claims:** A claim records faction control; it is not a block-break lock. Player mining and harvesting, native explosions, and block destruction by entities remain native. A captured site's durable handover receipt rebuilds claims for every chunk intersecting its registered bounds, including when an older world only has the former objective-chunk record. Restricted access applies only to tile/network interactions at an operating site with a loaded, active, verified faction actor inside its bounds. Entry and successful unauthorized harvesting remain possible, but generate bounded warnings and persistent reputation incidents for faction escalation.

The current configured RDUC/Chaos troop autonomy is limited to site-bound guard rosters, routine duty/rest, local movement and existing hostile-contact policy. It does not implement advancing or mobile frontlines; artillery and air-defense responses remain separate evidence-triggered or site-managed systems.

## Mission structure

Each offered contract has real prerequisites, actor/site IDs, a deadline, server-side evidence, state recovery and reward-once settlement. The current mission executor supports registered-site inspection and one specific authored Old Factory repair path: its repair receipt must be committed by the same player holding the contract. After inspecting the order, a player requests the existing stock-backed repair with `/faction mission repair`, then reports only after the server verifies the committed Rewriter receipt and restored site. Military Core mirrors completed receipts to FTB Quests through reward-free GameStage tasks; the Military ledger remains authoritative. The source provides the repair task under `config/ftbquests/normal/chapters/4d70636f/`; it must be merged into the active instance's FTB Quests chapter directory. Supply delivery, generic anomaly investigation, civilian evacuation and vehicle transfer remain catalog-only and disabled because their current receipts do not prove the configured player objective chains. They must not be made available by flipping a JSON `enabled` flag alone. Native combat stays governed by validated existing mods; Military Core does not implement ballistic aiming or weapon guidance.

Enrolled faction CustomNPCs preserve native behavior and may engage exact checkpoint targets or defend their own operating site against a configured hostile-faction threat physically inside that site. This does not authorize roaming pursuit. Players are neutral unless explicitly assigned to a hostile faction under those same bounds. Civilian-settlement entities are protected from other enrolled factions. Civilian-role actors may retaliate only against a verified direct attacker while the actor is in its operating home site; that authorization lasts 200 ticks and is deliberately not persisted.

## Presentation

Use CustomNPCs dialogues and mission boards as optional views. Add site banners, ownership overlays, caution notices, permission explanations, contact reports, faction reputation reports and maintenance indicators. No rendering system may be relied upon for access enforcement.
