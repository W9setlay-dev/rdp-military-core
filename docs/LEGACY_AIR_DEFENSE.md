# Tor, Pantsir and Patriot

Tor and Pantsir use the pinned WarTech dev148 legacy ground controller, not the
modern OSA/Buk controller. Site `wartech` slots accept `TOR_M1` and `PANTSIR_S2`.
They may appear in `defense.pads` beside `RADAR_9S18`, `RADAR_TRUCK` or `S400_RADAR`.
Configured initial interceptors are limited to eight for Tor and twelve for
Pantsir. Initial power and ammunition still belong to the existing one-time
deployment receipt; adopting an authored vehicle never supplies either.

Example slot inside an existing authorized site:

```json
{"id":"tor","type":"TOR_M1","offset":[12,1,16],"facing":"south","initialPower":0,"interceptors":0}
```

For an existing registered-site roster, supply an exact `existingName` as for
other authored vehicles. Mobile network enrollment uses the existing faction
network command and recognizes these native variants. Status includes the
variant because the two vehicles share a native registry identity.

Pantsir's gun belt remains a separate native inventory item. Interceptor stock
does not supply gun rounds. The native gun target and burst paths enforce the
same site, crew, hostility, coverage and reservation policy as missile release.
Native firing mode, deployment animation, cooldown, ammunition, power and
fire-control limits remain in force.

Patriot remains a physical `wartecmod:patriotlauncher` block. It uses its native
inventory, power, deployment and radar network. A matching faction-owned
launcher inside a configured defence site receives site authority and is
included in readiness. Military Core does not create, arm or power a Patriot
block from the mobile-vehicle slot schema. Managed missile guidance persists
the tile position and class and rejects an unloaded, removed or differently
owned launcher, in addition to the existing site, target UUID and crew checks.

The new legacy hooks are enabled only for the verified dev148 archive. Missing
hooks make legacy deployment unavailable; they do not silently fall back to
unmanaged faction fire. Independently placed native equipment outside a
configured defence site retains its provider behavior.

## Verification

Full-pack Java 8 `test reobfJar`: 273 tests, zero failures/errors, one pre-existing
optional check skipped. Receipt: `.gradle/layered-air-defense/legacy-regression-build.log`.
The separate opt-in fixture is compiled into the fixture JAR only. It exercises
native missile release, Pantsir gun ammunition, crew loss, disarming and a second
process restart in a disposable dedicated server. Runtime results are recorded
in `MODLOG.md`; compilation alone is not runtime acceptance.

The live Lab, existing user saves and provider JARs are not changed by this work.
