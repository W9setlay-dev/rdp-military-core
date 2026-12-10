# RDP Military Core

## Master completion documents

- [Current source and modpack integration audit](docs/agent/SOURCE_AND_MODPACK_INTEGRATION_AUDIT.md)
- [Complete war/politics/military execution prompt](docs/COMPLETE_WAR_POLITICS_MILITARY_EXECUTION_PROMPT.md)
- [Up-to-date repository baseline audit](docs/UP_TO_DATE_MILITARY_BASELINE_AUDIT.md)
- [Mandatory RDP Military Core agent skill](.github/skills/rdp-military-core/SKILL.md)

The master prompt defines the complete server-authoritative simulation target.
The baseline audit is the current source/build/status record; it does not
upgrade static or unit evidence to runtime-pass evidence.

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
JAR differs from the current candidate, but the latest candidate preserves all
installed archive entries and adds the Techguns ownership hooks. This does not
prove bytecode behavior parity or runtime compatibility. Forge 14.23.5.2864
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
  WarTech/HBM entities. The defaults include evidence-triggered RDUC artillery
  and RDUC site air-defense configuration in
  `config/rdp-military-core/events/` and `config/rdp-military-core/v3/`.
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
| `/faction membership <status\|apply <faction>\|withdraw>` | Shows membership and lets an unassigned player apply to a configured faction or withdraw their pending application. |
| `/faction membership approve <online-player> <faction>` | Lets a permission-level-4 operator approve the online player's matching pending application. |
| `/faction events` | Lists loaded event definition IDs and whether each has scheduled or active occurrences. |
| `/faction menu` | Opens the level-4 ModularUI faction dashboard. See the [faction testing guide](docs/FACTION_TESTS.md) for preview, live runs, and presets. |
| `/faction native vehicle <dimension> <entity-uuid> [page]` | Operator inspection of a loaded McHeliCE vehicle's fuel, inventory occupancy, ammunition and cooldowns. The supported Lab archive also reports stored and unmapped hardpoints, external mass, and loadout revision. |

Membership applications and accepted affiliations use the player's Forge save data.
Players can have one pending application at a time. An operator can review and approve
it when the applicant is online. Event and native vehicle reports are also available
from the server console.

## Event definitions

Event JSON files are read from:

```text
config/rdp-military-core/events/
```

Bundled definitions:

- `early-artillery.json`
- `early-air-defense-network.json`
- `midgame-cruise-missile.json`
- `midgame-air-defense-network.json`
- `late-game-air-defense-network.json`
- `hbm-generic-missile.json`
- `wartech-grad-strike.json`
- `wartech-smerch-strike.json`
- `wartech-uragan-strike.json`
- `wartech-geran-loitering.json`
- `wartech-geran5-loitering.json`
- `wartech-mq9-multi-drone.json`
- `wartech-geran-multi-drone.json`

The core owns the schema and scheduler; WarTech is not treated as providing a
JSON event API. Definitions may trigger from typed phase events, verified
hostile-faction recon, or a configured per-operation military escalation level.
Player incidents select one strongest eligible response at the configured
−20/−50/−80 reputation tiers; hostile non-player recon selects one configured
response per fresh contact. RDUC's recurrent-complex airfield mapping supplies
lifecycle-managed MLRS assets and the loaded site origin for the configured
air-defense network. Phase, evidence, and military escalation triggers may
coexist on one definition. See
[configuration](docs/CONFIGURATION.md) and
[site mappings](docs/RECURRENT_COMPLEX_SITES.md) for activation and validation
limits, and [DESIGN.md](DESIGN.md) for the event schema, target modes, spawn
adapters, and failure behavior.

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

## Quest integration

The current FTB Quests mirror uses the built-in `gamestage` task and has no
rewards. Military Core and GameStages remain authoritative for mission receipts
and stage grants; FTB Quests is only a progress view. The BetterQuesting 4.3.2
task and its smoke fixtures are retained under `src/legacyBetterQuesting` for
reference, but are excluded from both current build profiles and the shipped
artifact.

## Build and tests

Use the Gradle 4.10.3 wrapper and JDK 8. With no profile property, Gradle
selects `coreOnly`: this compiles the faction, configuration, actor-record and
simulation-model sources for IDE sync and runs their focused tests. It does
not compile native mod adapters or produce a deployable JAR (`jar` is
disabled). No local mod API JAR paths are needed:

```powershell
$env:JAVA_HOME = 'C:\Path\To\JDK8'
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
.\gradlew.bat test build --no-daemon --max-workers=1 `
  '-Dorg.gradle.jvmargs=-Xmx768m'
```

For full IntelliJ IDEA code insight on this checkout, Gradle also reads the
optional, git-ignored `gradle-local.properties` file as a fallback for build
properties. It is configured locally with `rdpBuildProfile=fullPack` and the
exact RDP Core, CustomNPCs, Techguns, McHeliCE, ModularUI, GameStages, WarTech,
and HBM API JAR paths from the development pack. Gradle command-line `-P`
properties take precedence. Set IDEA's Gradle JVM to the project JDK
`temurin-1.8`, then reload the Gradle project to attach those APIs to the
source and test classpaths. Keep the local properties file and dependency
JARs out of version control.

Use `fullPack` to compile and package the integrated mod. This profile fails
during Gradle configuration unless every exact local API JAR is supplied
through command-line `-P` properties or `gradle-local.properties`; do not copy
or commit those dependencies:

```powershell
.\gradlew.bat test build --no-daemon --max-workers=1 `
  '-Dorg.gradle.jvmargs=-Xmx768m' `
  '-PrdpBuildProfile=fullPack' `
  '-PrdpCoreJar=C:\mods\rdpcore-dev.jar' `
  '-PcustomNpcsJar=C:\mods\CustomNPCs.jar' `
  '-PtechgunsJar=C:\mods\techguns.jar' `
  '-PmcheliJar=C:\mods\mcheli-ce.jar' `
  '-PmcheliModularUiJar=C:\mods\modularui-3.1.6.jar' `
  '-PgameStagesJar=C:\mods\GameStages.jar' `
  '-PwartechJar=C:\mods\WarTech.jar' `
  '-PhbmJar=C:\mods\NTM-CE.jar'
```

Forge, mappings, and MixinBooter versions are pinned in `gradle.properties`.
`betterQuestingJar` is not used by the current profile. The optional
civilization-phase bridge prefers the replayable snapshot API and supports the
older public campaign-state getters present in the Lab Core.
Forge 14.23.5.2847 is the configured development target. The expected output artifact is
`build/libs/rdp-military-core-1.0.0.jar` after a successful build.

## Authority and limitations

- Persistent faction state and gameplay mutations are server-authoritative.
- The event bus is synchronous; publishers must post authoritative gameplay
  events from the server thread.
- Entity claims use dimension plus stable entity UUID; explicit block claims
  use dimension plus block position. Receipt-backed territorial claims cover
  every chunk intersecting a captured site's registered bounds and do not
  cancel native block breaking, harvesting, explosion, or entity block damage.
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
