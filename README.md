# RDP Military Core

The v2 implementation branch adds save-scoped simulation data, configuration
validation, campaign compatibility sources and staged Lab integration. See
[v2 implementation evidence](docs/rdp-military-core-v2/evidence/IMPLEMENTATION_STATUS.md)
for current build inputs, runtime status, and outstanding acceptance.

RDP Military Core (`rdp-military-core`, Java package `com.rdp.militarycore`) is a
Minecraft 1.12.2 Forge mod providing server-authoritative faction ownership,
relationships, event scheduling, vehicle access rules, and integrations with the
RDP modpack.

The project is configured for Java 8, ForgeGradle 2.3, and Forge 14.23.5.2847,
the verified development baseline. The current profile metadata selects Forge
14.23.5.2859, but the latest observed launch reports Forge 14.23.5.2864,
Cleanroom 0.6.12-alpha, and Java 25.0.5. A November 11 crash report records a
duplicate escalation-handler start in the installed MCore JAR; a November 1
report separately records a TickDynamic entity-iterator failure. The installed
MCore JAR also contains campaign classes absent from this checkout, so its
freshly built candidate is not yet a safe replacement. Forge 14.23.5.2864
still cannot be built with this ForgeGradle version because its expected
`userdev` artifact is absent. See
[RECONCILIATION.md](RECONCILIATION.md), [TESTING.md](TESTING.md), and
[RELEASE_WORKFLOW.md](RELEASE_WORKFLOW.md).

## Features

- **Faction foundation:** symmetric faction relationships, a player capability
  for faction ID and personal reputation, server-side block/entity claims, and
  a typed in-process faction event bus.
- **Techguns helicopter integration:** faction-filtered target selection and a
  core-owned guided projectile. The projectile is launched server-side, tracks
  owner/target UUIDs, and rechecks hostility before applying damage. The
  helicopter's verified native volley task is replaced to avoid duplicate fire.
- **McHeliCE countermeasures and targeting:** reuse McHeliCE flares, enable the
  narrow hostile-faction targeting bridge for Techguns helicopters, and release
  a flare in response to a nearby missile targeting that helicopter.
- **Data-driven events:** validate core-owned JSON definitions, schedule events
  from phase transitions, select targets, and use adapter boundaries for
  WarTech/HBM entities. Three default event definitions are bundled in
  `config/rdp-military-core/events/`.
- **Faction network metadata:** persist declared air-defense network membership
  and links by stable entity UUID. This core-owned graph does not imply native
  WarTech communications or target sharing.
- **Access and progression:** server-side claimed block/vehicle access checks,
  bounded tamper response, persistent escalation metrics, and explicit
  faction-scoped GameStages unlocks.
- **Recon and research hooks:** persist bounded faction UAV reports for offline
  delivery and gate the implemented HBM satellite interfaces/designator through
  GameStages research.
- **Player commands:** `/faction status` reports player and faction state;
  `/faction events` reports configured, scheduled, and active JSON event
  definitions.

The detailed architecture and event schema are documented in
[DESIGN.md](DESIGN.md). Milestones and workspace changes are recorded in
[CHANGELOG.md](CHANGELOG.md).

## Commands

| Command | Description |
| --- | --- |
| `/faction status` | Shows the player's faction, personal reputation, faction-wide reputation, GameStages, faction-unlocked stages, and the faction's block/entity claim totals in the player's current dimension. |
| `/faction events` | Lists loaded event definition IDs and whether each has scheduled or active occurrences. |

Both subcommands are read-only. Status is player-only; event status can also be
requested from the server console.

## Event definitions

Event JSON files are read from:

```text
config/rdp-military-core/events/
```

Bundled defaults:

- `early-artillery.json`
- `midgame-cruise-missile.json`
- `late-game-air-defense-network.json`

The core owns the schema and scheduler; WarTech is not treated as providing a
JSON event API. Definitions trigger from typed phase events and are validated
before scheduling. See [DESIGN.md](DESIGN.md) for the schema, target modes,
spawn adapters, limits, and failure behavior.

## Dependencies

The mod metadata declares these required runtime mods:

- Techguns CE (`techguns`)
- McHeliCE (`mcheli`)
- GameStages (`gamestages`)

WarTech Reforged and HBM Nuclear Tech CE are used through optional event/recon
integration boundaries where present. Their runtime APIs are inspected and
documented in [RESEARCH.md](RESEARCH.md); no third-party mod JAR is bundled.
MixinBooter 11.18 is declared as a required runtime dependency. The mod JAR
registers its mixin configuration with the `MixinConfigs` manifest attribute.

## Build and tests

Use the Gradle 4.10.3 wrapper and JDK 8. MixinBooter 11.18 resolves from the
Cleanroom Maven repository. The build still requires local API JAR paths for
Techguns, McHeliCE, GameStages, WarTech, and HBM. Supply them as Gradle
properties; do not copy or commit those dependencies into the project.
Example PowerShell invocation (adjust local paths as needed):

```powershell
$env:JAVA_HOME = 'C:\Path\To\JDK8'
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
.\gradlew.bat clean test build --no-daemon --max-workers=1 `
  '-Dorg.gradle.jvmargs=-Xmx768m' `
  '-PtechgunsJar=C:\mods\techguns.jar' `
  '-PmcheliJar=C:\mods\mcheli-ce.jar' `
  '-PgameStagesJar=C:\mods\GameStages.jar' `
  '-PwartechJar=C:\mods\WarTech.jar' `
  '-PhbmJar=C:\mods\NTM-CE.jar'
```

Forge, mappings, and MixinBooter versions are pinned in `gradle.properties`.
On the v2 branch, also supply `-PcustomNpcsJar` for the Lab's CustomNPCs 4.431
binary, `-PbetterQuestingJar` for the legacy Better Questing Unofficial 4.3.2
compile-only API, and `-PrdpCoreJar` for the V3 Core development JAR containing
`IncidentCompletedEvent` and `PhenomenonAPI`.
Forge 14.23.5.2847 is the configured development target. The expected output artifact is
`build/libs/rdp-military-core-1.0.0.jar` after a successful build.

## Authority and limitations

- Persistent faction state and gameplay mutations are server-authoritative.
- The event bus is synchronous; publishers must post authoritative gameplay
  events from the server thread.
- Entity claims use dimension plus stable entity UUID; block claims use
  dimension plus block position. Territorial chunk claims are not implemented.
- The faction graph records core metadata only; it does not create native
  WarTech network links.
- The scheduler's legacy WarTech MQ-9 is not the recon-report-capable
  `EntityCustomUav`.
- The current recon mixins cover the verified `EntityCustomUav` mission path
  and the implemented HBM item research gates; they do not establish a complete
  satellite command or rendering integration.
- A prior profile log confirms RDP Military Core loaded and all seven
  configured mixins were applied. This does not prove gameplay behavior,
  multiplayer synchronization, or clean session stability. The November 11
  crash reports an already-started escalation handler in the installed JAR;
  the current source build also lacks campaign classes present in that JAR.
  Staged current-runtime validation and in-game feature smoke tests remain
  incomplete, and the candidate has not been installed.

## Workspace status

`RECONCILIATION.md` is the source of truth for slice implementation, test,
commit, and runtime status. The `CHANGELOG.md` records milestone changes.
Current uncommitted workspace changes include Slice 9 recon integration, the
guided projectile, and Slice 10 commands. Nothing in this README implies those
workspace edits have been committed.

## Project documents

- [CHANGELOG.md](CHANGELOG.md) — implemented milestone history and current
  uncommitted additions
- [RECONCILIATION.md](RECONCILIATION.md) — plan comparison, evidence, and open
  validation gates
- [DESIGN.md](DESIGN.md) — architecture, authority model, and event schema
- [DECISIONS.md](DECISIONS.md) — recorded scope and architecture decisions
- [RESEARCH.md](RESEARCH.md) — inspected dependency/API evidence
- [TESTING.md](TESTING.md) — build commands, test results, and runtime status
- [RELEASE_WORKFLOW.md](RELEASE_WORKFLOW.md) — staged validation, live deployment, and rollback gates
