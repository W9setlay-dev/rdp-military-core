# Representative in-game scenarios — observable results, not forced outcomes

These are acceptance/playtest scripts for real Minecraft behavior. They are not guaranteed by JSON alone.

## Scenario A — a surviving RDUC station feels occupied
Player visits the edge of a functioning post-Harvest RDUC station. A named guard identifies their clearance and permits public interactions but denies restricted machinery. A medic processes finite supplies in the staffed care room; an engineer has a schedule and a repair task, and a civilian gives a separate dialogue. Officers are not silently converted from every loaded Techguns soldier. After logout and reload, the same staff roster and site stock remain, while unloaded actors do not magically perform native physical actions.

Expected proof: actual native actor UUIDs, separate tasks, server-side block/tile checks, persistent roster and inventory state, separate unaffiliated entity negative control.

## Scenario B — faction disagreement without player involvement
A Chaos Insurgency or local splinter regional incident influences a nearby faction's policy through confirmed game evidence. A station closes some services, schedules a guarded review, offers a neutral-player aid/recovery contract, and later reopens or becomes isolated depending on resources. The player can choose cooperation, avoidance, or a reputation conflict route without every human NPC in the world becoming hostile.

Expected proof: origin incident UUID, rumor delivery or bounded communications failure, per-site relation resolution, finite event resource costs and an archived operation. There is no instant faction omniscience.

## Scenario C — COTH outbreak and finite treatment
SRP emits or exposes a verified native infection/pressure signal for an inhabited region. The station records real risk, moves NPCs into its supported quarantine/evacuation behavior and consumes stocked supplies for support tasks. A medic is neither invincible nor universally able to cure infection. If medical stocks run out and the region worsens, the site can be abandoned, fractured or later restored if enough survivors remain. Nearby unrelated Techguns actors remain unchanged unless SRP itself applies an actual native effect to them.

Expected proof: SRP owner provenance, actual stock deductions, actor/state history, disabled/unknown native cure clearly labeled and no class-wide infection rewrite.

## Scenario D — infrastructure development and visible consequences
An organized faction receives a confirmed power outage and selects a maintenance request based on its own memories and available supplies. Its engineers request an authored, approved Minecraft prefab repair annex; the structure only exists after Rewriter's post-commit receipt. A later RDP anomaly visibly damages a facility. Defense or shelter art templates may be scheduled as fictional voxel scenery if they are actually authored, but no template can appear without resources, overlap validation and a real placement receipt.

Expected proof: official template ID, reserved stock, receipt ID, observed site geometry, no duplicate placement after restart, site remains vulnerable to catastrophes.

## Scenario E — aircraft and WarTech special events
A faction has an actual registered vehicle at a working airfield. If the installed McHeliCE+companion implementation has a proven native bot controller, the agent may assign a **high-level in-game transport/support task** to the registered vehicle. The native mod owns movement and any native effects. Otherwise the vehicle stays parked or the operation is represented only abstractly with an explicit `LIMITED` diagnostic. An independently authorized WarTech-themed event follows a similar native ownership/acknowledgment/cooldown/retirement lifecycle. The director must not fabricate a successful mission from elapsed timers or a spawned prop.

Expected proof: actual native actor/vehicle ID, capability hash/method and live server response, no duplicate asset across unload, operator can inspect phase receipts. Unsupported events visibly disabled.

## Scenario F — actual last surviving human
A global catastrophe causes some organizations to disband; other human enclaves can persist independently. If the world enters a terminal scenario, Military uses the authoritative population ledger, unload/unknown provider reconciliation and explicit spawn producer checks before declaring the player the last human or last living being. A disabled or unknown integration yields `UNDETERMINED`, not a false ending.

Expected proof: region population and pending-spawn ledgers plus verified RDP Core incident origin, no automatic NPC resurrection from squads after extinction.

## Game-feel rubric
Players should be able to notice persistent NPC identities, schedules, conversations, contested access, site state changes, finite responses, infrastructure projects, local rumors, imperfect factions, regional recovery and occasional distant faction news. They should **not** notice repeated identical squads on chunk load, universal instant hostility, mysteriously refilled stock or vehicles that advertise an autopilot they cannot execute.
