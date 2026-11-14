# End-to-end gameplay: a living RDP faction world

## Persistent organization

RPUC operates infrastructure across territory rather than existing only as nearby NPC spawns. Sites have UUID identity, owners, personnel capacity, stored resources, access tiers, repair state and abstract links to other sites. An airfield, power plant, outpost, logistics center and manufacturing facility each have meaning even while no players are nearby. Offscreen simulation may update strategic state; native block machine production is never fabricated while unloaded.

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

**Anomaly incident:** RDP Core emits a confirmed anomaly incident; Military Core checks whether an RPUC-controlled site is at risk, schedules observation, relief or containment support and asks SCP Controller only for actions that belong to that mod. RDP Chunk Rewriter modifies terrain independently. Interference can obscure reports without magically making an innocent player guilty.

**Transport disruption:** A fictional in-game logistics hub enters `strained`, then schedules a resource recovery operation. The mission board generates delivery, repair or escort jobs instead of instantly teleporting resources into storage. Supply and energy status have visible consequences.

**Site control:** After a completed event establishes control transfer, claims and all attached asset permissions are updated in a transaction. Contested sites remain unable to duplicate workshops, vehicles or NPC personnel.

## Mission structure

Each contract has real prerequisites, explicit objective phases, actor/site IDs, timers, evidence, state recovery, completion once, failure states and unique rewards. Emphasize facility restoration, investigation, exploration, anomaly observation, vehicle maintenance, civilian evacuation and secure transport. Native combat stays governed by validated existing mods; Military Core does not implement ballistic aiming or weapon guidance.

## Presentation

Use CustomNPCs dialogues and mission boards as optional views. Add site banners, ownership overlays, caution notices, permission explanations, contact reports, faction reputation reports and maintenance indicators. No rendering system may be relied upon for access enforcement.
