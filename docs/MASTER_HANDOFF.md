# Military V3 master implementation checkpoint

This candidate covers the shipped baseline, RC placement and deployment recovery, configuration validation, and staged installation and rollback. The full Military V3 release remains open.

## Source and build

Use branch `codex/rdp-military-core-v3-master` in the isolated worktree. Commit `a639cc1` preserves the shipped city logistics and RC source snapshot on top of `a4eee88`. The source for the Lost Cities compatibility build is kept under `integration/rtgc`.

Build with Java 8 and the pinned inputs listed in the city integration snapshot's `build-args-mcp.txt`. Use the Core development API for compilation and tests. Run the wrapper with those input properties and `test reobfJar`. The reconstructed baseline passed 114 tests. The deployment recovery regression extends the suite to 115.

See [deployment and rollback](DEPLOYMENT_RUNBOOK.md) for the staged profile and matched save backup. See [Recurrent Complex sites](RECURRENT_COMPLEX_SITES.md) for slot config and recovery behavior. The diagnostic package contains existing Outpost and HostileOutpost templates and their exact mappings. Those mappings require the matching provider registries and are intended for a disposable world.

The initial RDUC field station uses the diagnostic Outpost. The original Lab military base export is 88 × 114 × 38 blocks and contains 367 tile entities and 54 entity payloads, including native spawners, mines, and vehicles. Commissioning that export requires a prepared layout with verified pads and explicit roster enrollment.

## Reproduce the fixture

1. Use the reduced dedicated fixture with Forge `14.23.5.2859`, Java 8, and the candidate Military JAR. Start with a fresh flat test world. Load the two packaged RC fixtures and their diagnostic mappings, then run `/faction config validate`.
2. Place the field station as an operator in a loaded and clear footprint with `/rdpfieldstation place <x> 4 <z>`. Check `/rdpfieldstation status` for the matching facility UUID and `COMPLETE`. Save and reopen. Expect the same UUID and a single registered site.
3. Provide ground support at template offsets `(4,12,4)`, `(12,12,12)`, and `(4,12,12)` and clear the recon departure corridor. Queue `/faction launch rdp:rpuc patrol` from the console. Confirm the actual Techguns and WarTech entity UUIDs through `/faction entities`. Only one wave is allowed in this fixture. Save and reopen and check the UUIDs, wave count, and repeat-launch denial.
4. For the separate RTGC fixture, use the exact Cleanroom `0.6.12-alpha` server and the pinned Lost Cities, RTGC, and palette dependencies. Use seed `7654321`, world type `lc_rtgc`, and generator options `{ "profile": "rdp_reanimated" }`. Create, save, stop, and reopen. Inspect `level.dat` for the same generator metadata. Replay on a copy of the affected Lab save when the full profile can run.

### Outpost marker offsets

| Marker | X, Y, Z |
| --- | --- |
| Archive | 1, 1, 1 |
| Field station actor | 2, 1, 1 |
| Radar pad | 4, 13, 4 |
| Buk pad | 12, 13, 12 |
| Patrol guard | 4, 13, 12 |
| Recon departure | 12, 14, 4 |
| Recon waypoint | 14, 15, 15 |

## Acceptance limits

| Gate | Current result |
| --- | --- |
| G0 baseline | **PARTIAL.** Java 8 build and reduced Forge startup reproduced. Preflight records archive hashes and observed FML IDs. The Lost Cities patch created and reopened a reduced Cleanroom world with the original generator metadata. Full integrated Lab and existing-save terrain comparison remain open. |
| G1 authority | **PARTIAL.** RC spawn intent and dispatch states persist, and uncertain submissions are held. Invalid RC config is rejected before replacing the active configuration. Broad event migration and crash injection against every native effect remain open. |
| G2 first site | **PARTIAL.** The reduced fixture placed a real RC Outpost, committed its claim, and recovered the field station on restart. Two native entities were admitted from the manual wave. Complete RDUC HQ, industry and native defense commissioning remain open. |
| G3–G4 living site and player loop | **NOT_RUN** for full acceptance. Verified physical work routes, separate communications and power graphs, the two-player contractor transaction, evidence-based escalation, and drawdown remain open. |
| G5–G7 expansion | **NOT_RUN** for full acceptance. Material-to-service gameplay, the remaining native task lifecycles, and catastrophe survival continuity remain open. |
| G8 packaging | **PARTIAL.** The installer backed up and restored matching copied save, profile and JAR hashes on an independent Prism copy. Full-profile reopen, populated V2 migration, two-client acceptance, and the 30-minute scale run remain open. |
