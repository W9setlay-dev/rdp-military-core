# RDP Military Core — V3 Living World / Entity AI skill extension

## What is included
- `SKILL.md`: local AI agent skill, **extension** to the previously loaded `rdp-military-core-v3` skill.
- `references/AI_ARCHITECTURE.md`: design contract for persistent faction actors, squads, area autonomy, explainable bounded learning, Native capability gates, SRP medical pressure, operations and performance.
- `references/AGENT_EXECUTION_PROMPT.md`: execute gates A0–A10 in the REAL local code/worktrees/isolated Prism instance; test and release.
- `references/ACCEPTANCE_MATRIX.md`: AI-01–AI-22 in-world acceptance scenarios and negative controls.
- `references/PLAYTHROUGH_SCENARIOS.md`: what completed gameplay should feel like, with observable proof.
- `references/NATIVE_CAPABILITY_CONTRACTS.md`: no fake native API claims, exact JAR verification, tested callbacks and status handling.
- `references/BASELINE_*.md`: previously supplied V3 skill, architecture, integration contracts and V2 evidence for continuity. This package does not claim those historical files are the latest repository state.
- `config/rdp-military-core/v3/ai/*.json`: 14 strictly validated **REFERENCE** JSON configuration examples; these are **not drop-in installable** until the local coding agent implements and tests the Java v3 AI schema loader.
- `tools/validate_reference_config.py`: local static syntax/reference validator (Python standard library only).
- `tests/`: 12 automated Python validator tests.
- `tools/audit_instance_readonly.ps1`: Windows PowerShell script to hash installed JARs and detect obvious instance junctions without changing files.

## Installation for a local coding agent
1. Extract this package to the agent's skills directory, preserving all relative reference paths, e.g. `.claude/skills/rdp-military-ai-director-v3/` or another configured skill path. Keep the original V3 skill as a separate loaded skill.
2. Load `SKILL.md`, then `references/AGENT_EXECUTION_PROMPT.md` as the agent's mission. Do not overwrite the original RDP-V3-Lab.
3. In Windows PowerShell run `powershell -NoProfile -File tools/audit_instance_readonly.ps1` to inspect actual installed JAR names and hashes. Confirm physical junction target separately.
4. Run `python tools/validate_reference_config.py config/rdp-military-core/v3/ai --json` for the static examples.
5. Run `python -m unittest discover -s tests -v` for validator negative controls.
6. The agent must implement real Java parsing, faction AI/operation behavior and adapters *before* placing any new JSON in the live Minecraft instance. Test in a physically separate Prism clone and verify rollback.

## Status
**Prepared:** independent AI architecture, implementation prompt, acceptance contracts, 14 example JSONs, strict static checker, 12 passing test cases, and read-only audit script.

**Not prepared / not claimed:** a compiled Java 8 Forge mod, native actor/vehicle AI, native WarTech event activation, actual structure templates, in-world integration logs or live RDP-V3-Lab setup. The project source and installed dependency JARs were not available in this environment.

## Version and ownership caution
Public 2026 project descriptions are research leads, not runtime proof. Exact source/JAR hash/bytecode/in-world evidence takes precedence. The user has alternated RPUC and RDUC naming; the reference config uses `rpuc` with `rduc` alias solely for continuity. The agent must confirm the actual canonical identity from source and V3 design before migration.
