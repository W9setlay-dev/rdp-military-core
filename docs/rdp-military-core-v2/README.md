# RDP Military Core — v2 Overhaul Design and Configuration Package

This is a **proposed, syntactically validated v2 configuration contract and implementation handoff**, not an installed/compiled Minecraft mod and not proof of runtime functionality. The supplied README described a pre-existing v1 codebase that has not been provided here. External adapter/entity registry IDs intentionally remain disabled until the local AI agent inspects the exact dependency JARs.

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
3. Provide `docs/AGENT_PROMPT.md`, the repository, JAR inventory and this whole pack to your local AI agent.
4. Implement Java config DTOs, schema migration and each adapter with verified class/method signatures. Until then the game does not consume these files.
5. Start with disabled native integrations and enable them only after production-shaped in-game testing.

## Non-goals

The package does not supply third-party JARs, actual structure schematics, entity registry IDs, native weapon guidance, external vehicle AI implementations, installed patch JARs, or verified runtime behavior. These require local source/JAR inspection and live validation. Gameplay policies describe fictional Minecraft NPC and faction systems only.
