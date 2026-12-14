# Underground Interception Drill

UID is a server-owned, loaded-world site defense. Players can still excavate
and enter tunnels. UID does not grant machine access or cancel movement.

## Commissioning

Add optional `uid` anchors to an exact RC site mapping, or a `registeredRosters`
mapping to opt in all sites of that facility, owner and dimension:

```json
"uid": [{"id": "seismic", "offset": [2, 0, 2], "initialStock": 2}]
```

Offsets are relative to **site bounds.min**, not surface height. The sensor
must occupy supported, empty, loaded space inside the site. Its mouth is the
cell immediately below it; choose a lowest-level anchor with eligible natural
terrain below the structural footprint. No block is overwritten to make room.
Exact RC bindings use placement identity rather than sharing another template's
capabilities. Sites without a mapping receive no automatic sensor.

The controller commissions a bounded number of sites in rotation, or an
operator can run `/factionwar uid commission <site-uuid>`. Power the physical
sensor with a real redstone signal and arm site defense (`RED` or `BLACK`).
Site services, faction ownership and power must remain valid. Destroying or
disabling the sensor disables coverage and disarms its active drill.

Each anchor receives its finite initial drill/charge allocation exactly once.
The initial allocation is a commissioned site resource, not a native item
inventory. Subsequent restocking consumes one crafted UID cartridge and one
actual HBM mining-charge item per unit from an operator standing within eight
blocks: `/factionwar uid restock <sensor-uuid> <units>`. Creative mode does not
bypass consumption. The global ledger retains depleted stock when a sensor is
destroyed. Place a replacement sensor at the original anchor and commission
again to bind it to that same stock; replacement never grants an allocation.

## Detection and response

Default coverage: 48 blocks from a powered sensor, beneath the site's structural
bounds and within its horizontal footprint plus eight blocks. Loaded roof
evidence is required. Completed excavation is strong evidence. Underground
movement needs three moving readings spanning at least 40 ticks. Quiet actors
and unattributed changes do not manufacture excavation evidence.

Players use current site entry permissions, reputation and conflict policy.
Owned entities resolve a live player owner or an explicit faction claim/asset;
class names do not establish hostility. Non-hostile permitted, spectator, creative,
operator, offline-owner and unidentified actors do not qualify. An entry grant
does not override an active hostile faction relation or player conflict. Noncombatant factions
are excluded. Authorization is checked again during travel and detonation.

Verified digging adapters call `UidRuntime.reportExcavation(world, actor,
position, beforeState)` immediately before removal. UID verifies server thread,
same world, live actor, distance, the pre-removal solid block, and a subsequent
solid-to-air transition. Forge player breaking is wired automatically. Other
mods' diggers require this attributed callback; anonymous explosions and
arbitrary machine changes are not blamed on nearby entities.

A dispatch consumes one drill and charge and shares the faction/dimension and
target-grid admission controller. One active UID per site; default cooldown
600 ticks. Actual natural-terrain excavation and loaded A* routing move the
core entity toward the last verified contact. No chunk generation, teleport,
protected structural tunneling or timer-based success is used.

The drill arms within three blocks of the contact, or upon entering a cave,
tunnel or water pocket within six blocks. Unrelated cavities do not arm it.
A visible 40-tick fuse precedes the native HBM mining-charge blast. Native
terrain effects/drops are retained, constrained to eligible natural terrain
within three blocks. Claims, site structures, tile entities, spawn protection
and Rewriter protections remain intact. HBM's charge has `NOHURT`; a separate
UID-attributed, line-of-sight hit deals at most six health points to eligible
intruders within three blocks. Unrelated HBM explosions are unchanged.

The client renders a metallic body and rotating drill bit; an armed body flashes
and the server emits fuse particles and sound. Rendering supplies no authority.

Missing pinned HBM API/archive or the required explosion hook blocks dispatch.
This integration targets HBM CE 2.6.1.0, archive SHA-256
`43B0A3F71E58CCA548D3FF1AA01FAF45AD2EAA5477ADFCAA9D161300B589266D`.

## Persistence and operation

`/factionwar uid status` reports stock, power, operation/fuse state, contact age
and holds. `/factionwar uid cancel <operation>` disarms known active work
without refunding stock. Mutation commands require permission level 4;
read-only command status requires level 2. Authorized users can inspect a
sensor by interacting with its physical block.

Stock and effect intent are journaled before spawn/explosion. The original
drill UUID and remaining fuse survive normal save/reopen. Unloaded chunks pause
physical progress; contacts need fresh sensor evidence after expiry. Missing
drills in loaded chunks and interrupted spawn/effect intent enter
`RECONCILE_NEEDED`, hold admission and never create replacements or replay a
blast. Restore/repair the recorded history explicitly; cancellation does not
pretend to certify an uncertain native effect. Default maximum loaded travel
is 1200 ticks. No automatic stock refunds are issued.

Restocking verifies the consumed inventory in the saved player file before
crediting sensor stock. Unacknowledged saves fail without stock credit.

Optional `uid` inside `war-policy.json` overrides validated ranges, timing and
budgets. Omitted configuration retains defaults and invalid reload preserves
the existing policy. Ledger schema is independent of existing campaign saves.

## Verification

Baseline and active-Lab configuration distinction: UID_BASELINE.md.
Unit coverage: UidLedgerTest (stock, identity, NBT, replay, cooldown and policy).
`node scripts/verify-uid.cjs` copies the existing reduced-server fixture into a
fresh `build/release-evidence/uid-*` directory and runs initial/cold JVM checks.
It changes no Lab installation or prior save. Native acceptance, client and
full-pack verification results must be reported separately.

### Verified candidate — 2026-12-14

- **PASS source/build:** Java 8 fullPack `test build`, 383 tests, zero failures,
  errors or skips, including the corrected configuration candidate. Release
  bytecode and fixture remapping passed (`build/uid-final-accepted-build.log`).
- **PASS reduced dedicated server:** initial and separate-JVM cold reopen,
  both exit zero. Actual power/allied controls, physical burrowing, explicit
  faction claim, finite stock, original UUID/fuse, HBM terrain destruction,
  claimed/structural-block preservation and hostile-only damage passed.
  Evidence: `build/release-evidence/uid-2026-12-14T14-26-30-776Z/evidence.json`.
- Candidate SHA-256:
  `46BA1E09C06DD440DEC620F54B0ABD9DEFC5A93A87D7498EC5C8356AD70CA510`.
- **NOT_RUN:** client rendering/gameplay, two-player permissions, full Lab pack,
  a dedicated water-pocket/unrelated-cavity scenario, movement-only detection
  and the complete provider/save-failure runtime matrix. Those paths are
  implemented but are not established by the digging/cold-fuse fixture.
- No active Lab JAR/configuration, existing save, push or publication changed.

Keep a pre-UID world backup for rollback. Worlds containing UID blocks/entities
must not be opened with an older binary as a substitute for restoring that backup.
