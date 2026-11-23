# Meridian Corridor checkpoint

Meridian uses existing Recurrent Complex site and actor enrollment receipts. A checkpoint is opt-in. A site, defending home and challenging depot need distinct registered claims, matching faction authority and loaded positions in one dimension. Use the canonical Military ID `rdp:rduc` for RDUC actors and sites; legacy `rdp:rpuc` records normalize on read. The campaign retains `rdp.faction.rduc` for its journals.

## Commission a fixture

1. Place the checkpoint and two staging sites through their authored campaign or Recurrent Complex placements. Confirm each UUID with `/faction site describe <site>`.
2. At each home, enroll a pinned CustomNPC officer, a CustomNPC engineer and two Techguns infantry with `/faction ai enroll <entity> <faction> <site> <role>`. Use the roles `officer`, `engineer` and `guard`. Create and populate each squad with `/faction ai squad create <squad> <site>` and `/faction ai squad join <squad> <entity>`. A separately enrolled deputy can take over after confirmed officer retirement.
3. Make the factions hostile through the existing relation policy. Credit finite fixture stock at each home with `/faction site record-supply <site> <receipt> <units>`. Meridian starts with one defending unit and four challenging units. Supply units are Military ledger stock.
4. Author clear approach lanes, separate posts within their home claims, the objective over a control block, and a relay endpoint within eight blocks of the objective. Place the relay so its block can receive redstone power. Leave the endpoint unpowered to replay the outage branch.
5. Stage the authored engagement.

   ```text
   /faction ai checkpoint stage <site> <defender> <challenger> <objective xyz> <relay xyz> <defense post xyz> <challenge post xyz>
   ```

Use `/faction ai checkpoint show <site>` for the current decision and alternative, pinned AI revision, review tick, separate order revisions, native contact timestamp and delivery channel, and control handover UUID. `/faction ai actor <entity>` shows the current native navigation disposition and the saved lifecycle. `/faction site describe <site>` shows ownership, stock, and relay status. An authorized player at the endpoint can use `/rdpcheckpoint` or interact empty-handed with the relay. Both use the current owner's `USE_NETWORK` grant.

Operators can use `/faction ai capacity <faction>` to inspect each dimension's recorded sites, serviceable stock, powered checkpoints, and confirmed, committed, unconfirmed or retired roles. The query accepts the RDUC campaign ID and reports the same Military roster as `rdp:rduc`.

The defending officer has a local withdrawal policy for verified contact and exhaustion of the home reserve. Settlement requires 100 consecutive qualifying server ticks with the control block intact, the challenger officer and infantry present, and all surviving defenders confirmed at their own post. A cold restart restarts the occupation observation window. A committed handover survives restart and invalidates old permissions in the same write. Commissioning requires an engineer at the powered endpoint. A funded following operation requires the engineer to travel to the depot and return with the reserved ledger supply. During a relay outage, the command report retains its originating timestamp and can arrive by physical handover at the defense post.

The loaded-area checks and original path ownership guard still apply. Keep a genuine client near the authored route for an uninterrupted replay. Dedicated Minecraft can stop ticking entities after its no-player grace period. A cold replay can resume an in-progress order without repeating its reserve debit. The three fixture scripts and logs in the staging package show the disposable paths and phase checks.

## Current limits

The checkpoint director supports one authored engagement per site and admits up to 16 checkpoint records. The route uses the native ground navigator and the authored home and objective positions. The local fallback is scoped to this engagement. The relay and stock transaction do not provide an HBM production, transport or inventory adapter. The report path uses enrolled actor identity and scope. Local direct radio additionally requires tagged off-hand compasses on both peers. Full multiplayer, scale, migration and scenario acceptance are tracked with their own evidence in the staging package.
