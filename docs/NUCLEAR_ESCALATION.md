# Nuclear escalation

The RDUC strategic bunker can launch one native HBM Doomsday missile against the registered hostile outpost. A fresh confirmed RDUC recon contact inside the outpost can issue the order automatically. The level 4 operator command uses the same launch checks and order history. All packaged profiles default to disabled.

## Enable for an authored scenario

1. Set sites.nuclear_escalation to true in config/rdp-military-core/v3/profile.json.
2. Install the supplied Recurrent Complex archive for `rduc_strategic_silo_bunker` and merge the two silo rows into any instance-specific RC mappings. Its `nuclear_silo` anchor identifies the HBM standard launch pad. The legacy `nuclearsilo` mapping uses a large launch pad and remains operator-controlled.
3. Give the target site's mapping a nuclear_target anchor. Set targetTemplate to that mapping's exact RC template ID. The sites need different canonical factions and at least one common dimension. Both registered sites and their footprints must be loaded in the issuing command's dimension.

Example fields to merge into a launch-site row:

~~~json
{
  "anchors": { "nuclear_silo": [27, 1, 17] },
  "nuclear": {
    "targetTemplate": "HostileOutpost",
    "missile": "DOOMSDAY",
    "trigger": "HOSTILE_RECON",
    "maxLaunches": 1,
    "cooldownTicks": 24000
  }
}
~~~

Example field to merge into the target-site row:

~~~json
{
  "anchors": { "nuclear_target": [8, 1, 8] }
}
~~~

Keep existing anchors for campaign and staff functions. Use template-relative blocks. The launch limit defaults to 1 and accepts 1–8 attempts per silo site. The cooldown defaults to 24000 ticks and accepts 1–1728000. Run /faction config validate and /faction config reload. The enabled mapping requires NTM CE 2.6.1.0 with SHA-256 43B0A3F71E58CCA548D3FF1AA01FAF45AD2EAA5477ADFCAA9D161300B589266D.

## Order and inspect

- The strategic template supplies one `hbm:missile_doomsday`, one blank `hbm:designator_manual`, and enough oxygen for the loaded round. The pad must have power, fuel, and oxidizer and report native readiness. Military Core programs the designator for the authorized launch and restores its previous contents. The large legacy pad requires `hbm:missile_nuclear` and its native erection cycle.
- Run /faction nuclear launch <silo-site-uuid> <target-site-uuid>. The order requires an active silo faction, current hostility between the registered owners and the authored target template. The command takes site IDs, so operators cannot substitute arbitrary coordinates or players.
- Run /faction nuclear status <silo-site-uuid> to inspect the last order. OBSERVED means HBM returned LAUNCHED, the native missile entered the server world with the authored target, and the pad consumed a round. HBM owns flight, chunk tickets, interception and impact.
- An interrupted or unconfirmed submission reports RECONCILE_NEEDED. That silo cannot dispatch another Military nuclear order through the normal command until the saved and native state can be reconciled. Launch attempts and cooldowns carry across reload and restart.

The autonomous order requires a reported hostile non-player contact still present inside the authored target site, with confirmed faction ownership and a report age of at most 1,200 world ticks. The recorded recon operation can authorize one launch. Managed strategic pads accept launch inputs only during an authorized order. Tests should use a disposable world.

The RC lifecycle journal upgrades older `Bindings`-only saves by adding the `Operations` compound once. Reconciliation only flushes dirty journal data, so an idle or newly initialized journal does not trigger repeated persistence warnings.

## Bunker defenses

The strategic bunker has two persistent RDUC guards and nine enrolled HBM sentries. The sentries ignore troops assigned to the current site faction. For another RC structure, add an `hbm_turret_*` anchor at each native turret tile. For an HBM-generated structure outside RC, an exact Military Core block claim on the turret enrolls it. Native power, ammunition, and targeting settings still govern eligible targets.

HBM launch-pad tiles inside a loaded RDUC registered-site footprint are also
bound to that site's UUID and RDUC owner. Large legacy pads and standard
Doomsday pads use separate exact tile classes; neither is claimed from a
generic block name or from Chaos/civilian footprints. A pad must retain the
bound site and owner tags before nuclear readiness or launch is accepted.

## Strike lifecycle

The saved lifecycle is:

`SUBMITTED -> OBSERVED -> IN_FLIGHT -> terminal reconciliation`

- `SUBMITTED` records the target, issuer, pad, round counts, limit and cooldown before provider launch.
- `OBSERVED` is written only after HBM reports `LAUNCHED`, the expected HBM missile entity joins the server, the target coordinates match, and one nuclear round is consumed.
- `IN_FLIGHT` is reconciled while the same UUID remains present and provider health is above zero.
- `ENDED_AMBIGUOUS` means the native missile left the world or its health reached zero. It does not assert interception, successful impact, or damage attribution; HBM owns those mechanics.
- `RECONCILE_NEEDED` covers missing provider health evidence or an unexpected interrupted state.
- A reconcile state blocks another Military nuclear launch until the saved/native mismatch is reviewed.

The missile UUID, target site, origin faction, target faction, provider reply and outcome remain in the world journal across unload/reload. The HBM provider still owns flight, interception, collision and impact. Military does not simulate a second flight path or forge an impact result.
