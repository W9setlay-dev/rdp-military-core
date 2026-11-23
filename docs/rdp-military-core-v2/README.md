# RDP Military Core — v2 Overhaul Design and Configuration Package

This package began as a **proposed v2 configuration contract and implementation handoff**. The current source consumes the v2 configuration, and the Techguns native-structure ownership subset below has source mappings and callbacks. This is not proof of runtime behavior: the candidate has not passed the target profile's staged launch, and the installed mod JAR differs from this source checkout.

## Contents

- `config/rdp-military-core/*.json` — one coherent v2 configuration set.
- `config/rdp-military-core/events/*.json` — validated operation/event examples.
- `docs/ARCHITECTURE.md` — authoritative ownership and data-flow design.
- `docs/BEHAVIOR_AND_GAMEPLAY.md` — faction lifecycle, player careers, sites, anomalies and bounded responses.
- `docs/IMPLEMENTATION_ROADMAP.md` — migration slices, validation gates, compatibility blockers.
- `docs/AGENT_PROMPT.md` — local coding agent execution instructions.
- `docs/CONFIG_CONTRACT.md` — the precise parser and reload requirements.
- `validation/validate_config.py` — structural/cross-reference validator (Python 3, no external libraries).

## Usage

1. Copy this package into a feature branch or documentation workspace; do **not** overwrite existing v1 event files directly.
2. Run `python validation/validate_config.py` to lint the candidate contract.
3. Use the repository's build and test workflow before packaging or deployment.
4. Treat each external adapter as independent; enable behavior only after its exact dependency API and runtime path are verified.

## Techguns structure ownership

The source config enables new overworld-generation ownership bindings for the
exact inspected Techguns 2.2.0.1 structures:

- RDUC: `MilitaryBaseStructure`, `PoliceStation`, `AircraftCarrier`
- Chaos Insurgency: `FactoryBig`, `FactoryHouseBig`, `FactoryHouseSmall`,
  `Train`, `SmallTrainstation`
- Local Military Group: `SurvivorHideout`

Ownership is recorded only after the native placement method returns normally.
Overlapping existing claims are rejected; existing chunks and player worlds
are not scanned or rewritten. This creates site ownership metadata only; it
does not add garrisons, AI, or structure-specific behavior. The mixin and
worldgen path still require staged runtime verification before deployment.
The canonical Military faction ID is `rdp:rduc`; legacy `rdp:rpuc` values are
normalized on read. Existing `rpuc_*` mission and facility keys remain stable
content identifiers for saved-world compatibility.

## Non-goals

The package does not supply third-party JARs, actual structure schematics, entity registry IDs, native weapon guidance, external vehicle AI implementations, installed patch JARs, or verified runtime behavior. These require local source/JAR inspection and live validation. Gameplay policies describe fictional Minecraft NPC and faction systems only.
