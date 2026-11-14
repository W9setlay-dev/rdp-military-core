# Operating the AI Director candidate

Use the disposable stage and a backup of any test world. The installer expects a save-free stage directory. Keep the original matching JAR, config and save set together when testing rollback.

`/faction ai status` lists the actor and squad counts, matching provider fingerprints, and active schedule configuration revision. `/faction ai actor <entity-uuid>` shows the enrollment receipt, provider archive hash, lifecycle, assigned squad and current movement reason. `/faction ai intel <site-uuid> <subject-uuid>` shows current access notices scoped to the original site authority.

Server operators can use the following commands.

1. Register or locate a site with `/faction site`. Obtain a live native Techguns ArmySoldier or CustomNPC UUID in that site. Use an exact pinned provider archive.
2. Run `/faction ai enroll <entity-uuid> <faction> <site-uuid> <role>`. Wait for the durable receipt before issuing the next mutating command. The dedicated console identifies itself in the record as the all-zero UUID. Player operator enrollments store the player's UUID.
3. Use `/faction ai squad create <squad-uuid> <site-uuid>` and `/faction ai squad join <squad-uuid> <entity-uuid>`. `show` reports the durable roster and loaded availability. `leave` removes a membership. `order` accepts `routine`, `relief`, `evacuate`, and `stand_down`. The candidate runs routine movement and persists other orders for operator inspection.
4. Use `/faction ai routine <entity-uuid> <duty-x> <duty-y> <duty-z> <rest-x> <rest-y> <rest-z>`. Choose distinct reachable locations in the actor's home site. For CustomNPCs opt in a stationary native NPC with a home configured in the same site. Native movement, combat and player interactions can pause the routine.
5. Use `/faction ai routine <entity-uuid> clear` to remove Military's schedule.

The candidate bundles `director.json`. Override it at `config/rdp-military-core/v3/ai/director.json`. Use `/faction ai config validate` and `/faction ai config reload` to inspect and activate changes. An invalid revision leaves the active settings in use. The 14 JSON documents under the AI Director design package are reference schemas. The runtime currently loads the typed director schedule settings.

On death the director retires the UUID and removes it from the squad. On unload squad membership stays recorded. A site that collapses, changes owner, or loses faction authority puts its affected squads on stand-down. After recovery an operator can explicitly reassign a routine order.
