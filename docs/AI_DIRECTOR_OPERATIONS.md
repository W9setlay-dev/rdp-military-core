# Operating the AI Director candidate

Use the disposable stage and a backup of any test world. The installer expects a save-free stage directory. Keep the original matching JAR, config and save set together when testing rollback.

`/faction ai status` lists the actor and squad counts, matching provider fingerprints, and active schedule configuration revision. `/faction ai actor <entity-uuid>` shows the enrollment receipt, provider archive hash, lifecycle, assigned squad and current movement reason. `/faction ai intel <site-uuid> <subject-uuid>` shows current access notices scoped to the original site authority. A matching permit from `/faction access grant` resolves a notice for the same player, action and subzone. The receipt remains visible as resolved until it expires. A transfer closes the previous authority's notices, even if the former owner later recaptures the site.

Server operators can use the following commands.

1. Register or locate a site with `/faction site`. Obtain a live native Techguns ArmySoldier or CustomNPC UUID in that site. Use an exact pinned provider archive.
2. Run `/faction ai enroll <entity-uuid> <faction> <site-uuid> <role>`. Wait for the durable receipt before issuing the next mutating command. The dedicated console identifies itself in the record as the all-zero UUID. Player operator enrollments store the player's UUID.
3. Use `/faction ai squad create <squad-uuid> <site-uuid>` and `/faction ai squad join <squad-uuid> <entity-uuid>`. `show` reports the durable roster and loaded availability. `leave` removes a membership. `order` accepts `routine`, `relief`, `evacuate`, and `stand_down`. The candidate runs routine movement and persists other orders for operator inspection.
4. Use `/faction ai routine <entity-uuid> <duty-x> <duty-y> <duty-z> <rest-x> <rest-y> <rest-z>`. Choose distinct reachable locations in the actor's home site. For CustomNPCs opt in a stationary native NPC with a home configured in the same site. Native movement, combat and player interactions can pause the routine.
5. Use `/faction ai routine <entity-uuid> clear` to remove Military's schedule.

The candidate bundles `director.json`. Override it at `config/rdp-military-core/v3/ai/director.json`. Use `/faction ai config validate` and `/faction ai config reload` to inspect and activate changes. An invalid revision leaves the active settings in use. The 14 JSON documents under the AI Director design package are reference schemas. The runtime currently loads the typed director schedule settings.

On death the director retires the UUID and removes it from the squad. On unload squad membership stays recorded. A site that collapses, changes owner, or loses faction authority puts its affected squads on stand-down. After recovery an operator can explicitly reassign a routine order.

## Authored sites and factory recovery

The existing `/rdpoldfactory place <x> <y> <z>` and `/rdpperimeter place <x> <y> <z>` commands submit the layouts to Rewriter. Once Rewriter commits the placement, `/faction site inspect <site-uuid>` shows the owner template and its default subzone. The Old Factory's crafting table is a STAFF subzone. The farmstead's bookshelf is a PUBLIC subzone. Each subzone uses the same grant checks as an operator-defined zone. Existing operator subzones take precedence when a receipt is attached to a compatible older claim.

After the factory's authored revision 2 damages the production line and Military records the site as DAMAGED, an operator can use `/faction site record-supply <site-uuid> <delivery-receipt-uuid> <units>`. Reuse the receipt when replaying a delivery. This command records an administrative delivery in the site's stock ledger. The site accepts at most 4,096 units including any held for a repair.

Run `/rdpoldfactory repair` in the factory dimension to reserve one unit and queue the existing revision 3. The reservation persists before Rewriter is called. `/faction site inspect <site-uuid>` shows the reservation and the owner's completion receipt. A verified iron block restores service for a still-authorized damaged site. The obsidian survey marker from revision 2 remains part of the campaign.

An occupied repair cell prevents a new job from starting and releases the reserved unit. Clear the obstruction through the site's permissions and retry. Damage, transfer or faction extinction interrupts pending authorization. If Rewriter has already accepted the job, the director reconciles its journal and records the outcome. A conflict or ambiguous outcome leaves the reserved unit held for review. Physical rollback uses a matched backup of the JARs and world, including the Rewriter journal and Military snapshot.

## Maintenance experience

`/faction ai learning <site-uuid>` shows the local faction's maintenance policy, its current weight and recent damage receipts. Three distinct, recorded transitions into DAMAGED within three Minecraft days can increase the weight. An adjustment requires at least one day since the previous one. The weight starts at 400/1000, can rise by 50 per adjustment up to 900, and decays toward baseline over ten days. The extra engineer duty is at most 1,000 ticks. The duty shift still requires a live enrolled engineer, a configured routine and permission to operate at that site.

Only the reporting site uses its experiences. Transferring the site resets the policy for the next authority. Missing or invalid policy data uses baseline weights and preserves the site and original incident receipts. The JSON learning catalog remains reference data.
