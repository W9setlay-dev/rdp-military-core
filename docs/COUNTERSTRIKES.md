# Projectile tracking and counterstrikes

The release branch fuses native radar, visual and enrolled HBM radar-satellite
observations. The server keeps up to 32 observations per munition contact, using
the existing faction-isolated, dimension-isolated contact lifetime. Duplicate
sensor timestamps do not refresh a track. Entity creation alone is not detection.

Supported incoming families are HBM ballistic missiles, artillery shells and
rockets; WarTech missiles, Geran attack drones and artillery projectiles;
McHeliCE rockets and guided missiles; Techguns rockets; and core guided
projectiles. Bullets and grenades do not enter this response pipeline. Native
sensor and interceptor capabilities still determine which of these can actually
be detected or intercepted. Detected unidentified projectiles retain `UNKNOWN`
IFF and appear in diagnostics; they cannot authorize automatic weapon release.
Approach estimates cover protected sites and enrolled moving friendly vehicles,
including vehicles operating outside their home site's bounds.

## Satellite ownership

An operator with permission level 4 enrolls an existing native radar satellite
and its connected ground station at an active owned site:

```
/factionwar satellite enroll <site-UUID> <station-x> <station-y> <station-z> <frequency>
/factionwar satellite status
/factionwar satellite remove <binding-UUID>
/factionwar tracks <faction-ID>
```

Enrollment does not launch a satellite or supply power, fuel, ammunition or crew. It
binds the native frequency and ground-station location to the site's current
faction. A frequency cannot belong to two factions. Remove the old binding
explicitly before reassignment. Site capture, service loss, station unloading,
disconnection or loss of the native radar satellite suspends new observations.
Old contacts age out without being refreshed from a cached entity list.

Surveys use the native satellite's configured target and coverage. At most two
enrollments are surveyed per interval, in round-robin order. Ground-station
surveys feed the core board and the pinned WarTech recon-contact API. Satellite
acquisition supplements staffed defenses at that station's own site; it does
not remove native weapon-envelope or reservation checks. WarTech's existing
eligible-threat scoring receives a bounded preference for tracks approaching
protected sites. Native radar detection receipts enter the board only after a
completed sweep, with the detecting radar's identity and timestamp.

## Source evidence and retaliation

Interception and source attribution are separate. An observed launch within two
native entity ticks may establish a source position if its confidence and
position uncertainty pass policy. This evidence survives the short contact
history, so a long vertical flight phase does not erase an observed launch.
Retaliation remains blocked until a current track threatens a friendly site or
vehicle. Later observations do not expose a missile's
hidden launch coordinates. A corroborated shell arc can establish a search
area; it cannot authorize fire until fresh visual, satellite or UAV recon
identifies an enrolled hostile launcher there. Guided missile and drone paths
are never reversed into an authoritative launch location.

All factions can receive generated `COUNTERSTRIKE` and `COUNTERSTRIKE_RECON`
templates from their enabled native action definitions. Generated templates
preserve harvest/flood phase gates. Responses use assigned MLRS launchers or an
owned HBM pad loaded with a conventional `GENERIC` missile. Uncertain sources
use site-origin WarTech UAV recon actions. Nuclear payloads, coordinate-only
launch origins and unsupported native launch/outcome paths are excluded from
these templates. Operators may also author schema-3 templates with those two
triggers, subject to the same restrictions.

Counterstrike UAV reports are read while the aircraft surveys, retaining native
contact timestamps and quality. Merely reaching a waypoint or completing a
mission does not confirm a launcher. These missions do not publish into the
general recon escalation/nuclear response path.

Source evidence includes projectile/salvo identity, observing faction, hostile
faction, source location, sensor provenance, confidence, uncertainty and original
observation/confirmation times. The source journal reaches disk before scheduler
admission. The existing `EventExecution` journal owns launcher and stock
reservations and native outcome receipts. A salvo gets one response opportunity
within the source cooldown, and its member projectile IDs remain deduplicated
after restart. Evidence expiry never refreshes merely because a save reopened.
Missing native outcomes retain reconciliation requirements instead of relaunching.
Confirmed native destruction receipts close a counterstrike as `FAILED` with
`native_intercepted`; an engagement warning is insufficient. Authorization still
gates each new release, while launched missiles continue outcome accounting even
when their source chunk or crew is temporarily unavailable during restoration.

Existing player-conflict rules authorize interception of player projectiles.
Player retaliation continues through the existing player-incident reservation
path; sensor detection does not manufacture a hostile-damage incident or bypass
player protections. Identified moving launchers must remain within the confirmed location
tolerance when a counterstrike dispatches. Protected territories and nearby
players retain the scheduler's impact guards.

## Policy and diagnostics

New optional fields in `v3/war-policy.json` have backward-compatible defaults:

| Field | Default | Meaning |
| --- | ---: | --- |
| `trackFreshTicks` | 40 | Maximum age for acquisition and source recon observations |
| `trackingBudget` | 64 | Tracks and fresh source records processed per fusion pass |
| `satelliteScanTicks` | 20 | Native satellite survey interval |
| `counterstrikeCooldown` | 1200 | Salvo/source response grouping interval |
| `sourceLifetime` | 1200 | Maximum source-evidence age before dispatch |
| `sourceConfidencePercent` | 80 | Minimum confirmed source confidence |
| `sourceUncertaintyBlocks` | 16 | Maximum source uncertainty before firing |

The ownership journal holds 256 satellite bindings and 4096 source records;
each source retains at most 256 salvo members. Reaching a source-history limit
holds new source admission. `/factionwar tracks` reports observation age, sensor
provenance, predicted site arrival, confirmation, uncertainty and response holds.
Satellite API failures disable the affected bridge with a server diagnostic.
Unreadable journals hold the service rather than creating empty ownership or
response history.

## Verification

Unit coverage includes incoming/crossing/receding motion, moving vehicle risk, corroborated ballistic
search areas, guided-path rejection, bounded history and expiry, ownership
conflicts, salvo replay across cold reopen, stale/future evidence, malformed
journals, configuration bounds and conventional-only template authorization.

`scripts/verify-air-defense.cjs <disposable-server> --counterstrike` runs the
opt-in native satellite/coverage-loss/finite-launch fixture and a separate JVM
reopening its save to observe the original counterstrike's impact. The fixture
artifact is excluded from the production JAR. Acceptance results must be taken
from the resulting evidence JSON and logs, not inferred from unit-test success.
Live Lab installations and saves are outside this workflow.

### Accepted candidate — December 14, 2026

- Full-pack Java 8 suite: **398 tests, zero failures/errors, one optional skip**.
  Release remapping and the reobfuscated fixture build passed; see
  `build/counterstrike-build-final.log`.
- Native satellite-only acquisition, station-loss revocation, radar/satellite
  fusion, observed-launch attribution, finite HBM counterstrike launch, original
  missile impact after cold reopen, and no duplicate launch/debit: **PASS**.
  Evidence: `build/release-evidence/counterstrike-20261214-run1/air-defense-counterstrike-2026-12-14T21-05-24-248Z-evidence.json`.
- Native Tor/Pantsir/Patriot/HBM release, crew holds, layer contention, terminal
  interception, and cold-reopen identity/ammunition regression: **PASS**.
  Evidence: `build/release-evidence/counterstrike-radar-regression-20261214/air-defense-legacy-2026-12-14T21-05-24-255Z-evidence.json`.

Both paired JVM runs used the same candidate and fixture hashes:

```
candidate 5bf0d157d263c1d627f9565debada5411da9cd4012e933dbe3db293e925bc12c
fixture   2f078abe1d790a3ed898448f921e06ea9b157c7f6b310459ced0a87abf7b516a
```

These isolated native scenes do not establish a complete provider/weapon matrix,
an uncertain-source UAV sortie, multiplayer or soak acceptance. The live Lab
installation and existing user saves were not changed.
