# Nuclear escalation

The Nuclear Escalation command enables a level 4 operator to order one native HBM missile from an authored faction silo against a configured hostile site. All packaged profiles default to disabled.

## Enable for an authored scenario

1. Set sites.nuclear_escalation to true in config/rdp-military-core/v3/profile.json.
2. In config/rdp-military-core/v3/recurrent-complex-sites.json, set a nuclear_silo anchor on the launch site's template. The anchor must be the origin tile of a placed HBM large launch pad. Add a nuclear object to that site mapping.
3. Give the target site's mapping a nuclear_target anchor. Set targetTemplate to that mapping's exact RC template ID. The sites need different canonical factions and at least one common dimension. Both registered sites and their footprints must be loaded in the issuing command's dimension.

Example fields to merge into a launch-site row:

~~~json
{
  "anchors": { "nuclear_silo": [8, 13, 8] },
  "nuclear": {
    "targetTemplate": "HostileOutpost",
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

- Load hbm:missile_nuclear into the native pad and supply its native power, fuel and oxidizer. Erect the launcher through HBM. Military Core checks live HBM readiness and uses its normal launch path.
- Run /faction nuclear launch <silo-site-uuid> <target-site-uuid>. The order requires an active silo faction, current hostility between the registered owners and the authored target template. The command takes site IDs, so operators cannot substitute arbitrary coordinates or players.
- Run /faction nuclear status <silo-site-uuid> to inspect the last order. OBSERVED means HBM returned LAUNCHED, the native missile entered the server world with the authored target, and the pad consumed a round. HBM owns flight, chunk tickets, interception and impact.
- An interrupted or unconfirmed submission reports RECONCILE_NEEDED. That silo cannot dispatch another Military nuclear order through the normal command until the saved and native state can be reconciled. Launch attempts and cooldowns carry across reload and restart.

Nuclear escalation currently uses explicit operator orders for authored faction objectives. Automatic retaliation and confirmed impact attribution remain outside this option. Test on a disposable world before commissioning a survival silo.

The RC lifecycle journal upgrades older `Bindings`-only saves by adding the `Operations` compound once. Reconciliation only flushes dirty journal data, so an idle or newly initialized journal does not trigger repeated persistence warnings.

## Strike lifecycle

The saved lifecycle is:

`SUBMITTED -> OBSERVED -> IN_FLIGHT -> terminal reconciliation`

- `SUBMITTED` records the target, issuer, pad, round counts, limit and cooldown before provider launch.
- `OBSERVED` is written only after HBM reports `LAUNCHED`, the exact nuclear missile entity joins the server, the target coordinates match, and one nuclear round is consumed.
- `IN_FLIGHT` is reconciled while the same UUID remains present and provider health is above zero.
- `ENDED_AMBIGUOUS` means the native missile left the world or its health reached zero. It does not assert interception, successful impact, or damage attribution; HBM owns those mechanics.
- `RECONCILE_NEEDED` covers missing provider health evidence or an unexpected interrupted state.
- A reconcile state blocks another Military nuclear launch until the saved/native mismatch is reviewed.

The missile UUID, target site, origin faction, target faction, provider reply and outcome remain in the world journal across unload/reload. The HBM provider still owns flight, interception, collision and impact. Military does not simulate a second flight path or forge an impact result.
