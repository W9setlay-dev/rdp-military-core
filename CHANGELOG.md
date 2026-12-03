# Changelog

This changelog tracks feature milestones in the repository. The slice headings
are development milestones, not separate published releases. The working tree
currently contains uncommitted changes; entries below explicitly separate
current workspace additions from earlier implementation milestones. This is a
feature history, not a one-entry-per-commit ledger.

## Unreleased

### Added

- **Autonomous Minecraft faction conflict:** store standings and formal conflict per
  player and faction, preserve legacy RDUC cases, and let verified severe
  incidents open a timed war review. Players can inspect their own conflict
  status. Operators can apply revision-checked decisions and ceasefires.
  See the [candidate evidence](docs/agent/IMPLEMENTATION_STATE.md#autonomous-player-conflict-candidate)
  for verification and remaining release gates.

- **Slice 9 — faction UAV recon and satellite research (uncommitted):** capture
  faction and research context at the verified WarTech `EntityCustomUav`
  configuration boundary; publish typed recon reports; persist bounded reports
  by faction; deliver summaries to faction members on login with persisted
  cursors; gate the implemented HBM satellite interface/designator behind
  GameStages research.
- **Guided Techguns projectile (uncommitted):** register a core-owned Minecraft
  projectile, render it on clients, and launch it through a server-only
  Techguns adapter. Persist owner and target UUIDs and launch faction. Guidance
  and impact validation are server-side; apply damage only to the expected
  target while it remains alive, in-world, and hostile. Replace the native
  Techguns helicopter volley task to prevent duplicate attacks.
- **Slice 10 — faction status and event commands (uncommitted):** add
  `/faction status` for player/faction reputation, GameStages, faction unlocks,
  and dimension-filtered claim totals; add `/faction events` for configured,
  scheduled, and active event definitions.
- Add read-only faction-specific block/entity claim counts and tests.
- Add reputation-aware tamper feedback when a cooldown-gated unauthorized
  interaction response occurs.
- Add project README and this feature changelog.

### Changed

- Retain the guided projectile's 60-tick launch cooldown across AI task
  interruption and reacquisition.
- Report the dimension ID alongside the claim totals shown by `/faction status`.
- Limit active duration-bearing scheduled events to two per faction and five
  per dimension; keep capacity-blocked schedules ordered and pending, and
  prevent expired or world-unloaded keys from replaying in the same server run.
- Clean up partial event chunk tickets and entity spawns on failure. Replace
  the helicopter mixin's unresolved inherited-field shadows with direct access
  to the verified public `EntityLiving` task fields.
- Update project design, decisions, API research, and testing records for the
  recon, projectile, command, scheduler, build, and runtime status.

### Validation and known limits

- The current full compatibility build uses Java 8, Gradle 4.10.3, and Forge
  14.23.5.2847. Latest workspace validation passed 56 tests across 23 suites
  with no failures, errors, or skips, and produced
  `build/libs/rdp-military-core-1.0.0.jar` (181,615 bytes; see `TESTING.md`
  for the current artifact inspection).
- The actual modpack runtime is Forge 14.23.5.2859 but currently fails before
  mod loading in Cleanroom relaunch. An earlier requested Forge 14.23.5.2864
  build target remains blocked under ForgeGradle 2.3 because its expected
  `userdev` artifact is unavailable and the available `userdev3` layout is
  incompatible.
- In-game smoke tests for the recon, projectile, commands, and interaction
  feedback have not been run.
- No anomaly-specific interaction API exists in the inspected source; no
  anomaly hook is claimed.

## Previously implemented milestones

### Slice 8 — Escalation tracker and phase gating

- Persist operation phase and escalation, faction reputation and metrics,
  dimension-scoped coordinated contacts, and faction-scoped GameStages
  unlocks.
- Consume typed faction events, reject duplicate/stale phase transitions, and
  apply persisted stage unlocks to matching online players and on login.

### Slice 7 — Tamper detection and vehicle access

- Enforce server-side access policy for claimed blocks and supported McHeliCE
  and Techguns vehicles.
- Add cooldown-bounded tamper detonation and typed tamper events for progression
  consumers.

### Slice 6 — Faction network graph

- Persist core-owned network nodes and links by stable entity UUID and faction.
- Keep the graph as association metadata rather than claiming native WarTech
  communications or targeting links.

### Slice 5 — Data-driven event scheduler and target selector

- Load and validate versioned core-owned JSON event definitions.
- Schedule phase-triggered events and support the documented player, mob,
  structure, HBM-machine, and shared-coordinate target modes.
- Add WarTech/HBM spawn adapters and bounded artillery chunk-ticket lifecycle.

### Slice 4 — Automatic helicopter countermeasures

- Detect nearby McHeliCE missiles targeting a Techguns helicopter and release
  an owned McHeliCE flare under the configured cooldown.
- Extend the narrow decoy eligibility check while preserving native seeker
  settings and behavior.

### Slice 3 — Faction-aware McHeliCE targeting

- Allow the verified McHeliCE air-target validator to accept faction-hostile
  Techguns `AttackHelicopter` targets while retaining native airborne and
  guidance-angle checks.

### Slice 2 — McHeliCE countermeasure integration

- Reuse McHeliCE's flare entity for helicopter countermeasures rather than
  introducing a duplicate flare implementation.
- Restrict spawning to the server-side Techguns helicopter adapter and assign
  the helicopter UUID as flare owner.

### Slice 1 — Faction-aware Techguns helicopter AI

- Inject faction-aware target selection into the verified Techguns
  `AttackHelicopter` AI initialization path.
- Exclude players and select registered hostile non-player living targets
  within the configured altitude and range limits.

### Slice 0 — Faction core foundation

- Add the `FactionCore` facade, symmetric faction relationships, typed
  `FactionEventBus`, persistent block/entity `ClaimRegistry`, player faction
  capability, and typed operation events.
- Establish server-authoritative mutation and UUID/dimension-scoped entity
  ownership.

The visible Git history has dedicated milestone commit subjects for Slices 0,
1, 5, 6, 7, and 8. Slices 2–4 are listed as implemented functionality here but
do not have separate slice-named commits in the visible history.
