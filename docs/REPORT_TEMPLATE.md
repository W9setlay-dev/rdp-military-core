# Military Core V3 candidate report

**Release status** — NOT RELEASE READY

## Site inspection follow-up

Military commit `47341f6` adds a command-driven site inspection for a configured RPUC base. It records accepted and inspected stages, the assigned site and issuer, the config revision, a 12,000-tick deadline, cooldown, and pinned rewards. Reporting commits the completed phase and reward receipt in the same snapshot. The legacy public survey remains available.

Run `/faction mission list` at an operating RPUC base, then `/faction mission accept rpuc_site_inspection`, `/faction mission inspect`, and `/faction mission report`. Use `/faction mission abandon` to close an active contract. At inspection and report, the server verifies the player's actual site and the issuer's authority.

The Mission candidate passed 95 Military tests. `inspectionResumesAndSettlesPinnedRewardsOnce` verifies restart and reward pinning across a config reload. `inspectionExpiresOrFailsWhenIssuerLosesAuthority` verifies expiration and a refusal to pay when the faction is extinct. The new mission still requires exact-profile interaction evidence. The prior candidate started its integrated fixture a second time and loaded the Military snapshot. The scripted post-reopen assertions were delayed by client resource rebuilding.

## Build and staging

- Military baseline `a2aaa8d` passed 90 tests. Candidate passed 93 tests, Core passed 188, and Rewriter passed 52. The manifest beside the candidate JARs records the exact artifact hashes and source bases. Core and Rewriter include copied pre-existing source changes, recorded in the preflight evidence directory.
- Military used Temurin 8u502 and ForgeGradle 2.3 with Forge 2847. Core and Rewriter used JDK 25 for their isolated Forge 2859 remap builds. The client target is Cleanroom 0.6.12-alpha with Forge API 2864 and Azul 25.0.5.
- The first disposable-world run used Military SHA-256 `F41FB6F5D7B8DDD64B39A3C9C5FAFA9EB9E1BC6AA0ED47693DE175AEE45DDEF9` and the original Lab Core and Rewriter. See `military-v3-preflight/stage-stdout.log` for the 270-mod load, fixture login, config revision, site registration, extinction, survey refusal, and shutdown.
- The paired candidate reopened that fixture. RPUC was still extinct, the operator restored it to REMNANT, and the server settled survey receipt `1ad75939-5893-3c7c-86a4-738626163cef`. The Rewriter then committed farmstead `8302623b-a736-35d0-a337-971aebf133c8` and Military created the corresponding dimension-0 claim. The Core phase read wrote Harvest DORMANT and Flood DORMANT. See `military-v3-preflight/stage-reopen-stdout.log`.
- The staged snapshot contains both site UUIDs, the remnant status, one survey receipt, and both owner phases. The staging inspector and survey replay completed in the paired session. A second reopen after farmstead placement remains open. The paired client did not exit during the shutdown wait while its client thread was rebuilding textures.
- The candidate includes a read-only Lab preflight, a hash-checked JAR staging script, and a separate archive of the JARs, config, launcher metadata, and fixture save captured before the paired upgrade. JAR-only dry-run, install, and rollback were verified in a separate empty fixture. A full matching save/config rollback followed by a world reopen remains open.

## Acceptance matrix

| Rows | Status | Evidence and work remaining |
| --- | --- | --- |
| G0.1–G0.2 | PARTIAL | Lab archive inventory and baseline tests exist. Full observed FML-to-JAR reconciliation and legacy save replay remain open. |
| P1, C2 | BUILT_ONLY | `SimulationDataTest.migratesV2OnlyOnApplyAndRetainsTheOriginalSnapshot` and future-schema refusal. V2 snapshot conversion is verified in a deterministic fixture. Exact-profile migration, interrupted commit, and legacy restoration remain open. |
| P2 | BUILT_ONLY | Existing UUID reservation, death, unload, and dimension transition tests pass. Native forced-spawn and cross-dimension acceptance remain open. |
| P3–P4 | PARTIAL | `appliesSiteDamageOnceAndPersistsExtinction` passes. Operator extinction prevented site survey settlement in the first integrated run. Automatic faction collapse, successor creation, and physically sourced damage remain open. |
| C1 | PARTIAL | V2 strict loader and atomic reload tests pass. A complete V3 config schema and native registry-driven profile remain open. |
| S1 | PARTIAL | `AuthoredPlacementReceiptTest` and the Military farmstead consumer pass. The paired Rewriter committed a farmstead and Military created the corresponding claim. |
| S2 | PARTIAL | Operator site registration produced UUID `c2fe1e73-ecd3-3c63-bd29-c4d674a45ebe` in dimension 0. Full transfer and existing structure validation remain open. |
| A1–A2, V1–V3 | NOT_RUN | Existing V2 hooks are listed in the native evidence matrix. New responsibilities and native enforcement acceptance remain open. |
| I1, I3, W1–W2 | PARTIAL | Core Harvest and phase replay tests pass. Military read and recorded the actual Core DORMANT phases in the paired run. Natural eclipse, physical damage or evacuation, and regional fate consequences remain open. The Core runtime still supplies false for Flood route readiness until an owner validates the refuge. |
| I2 | UNSUPPORTED | Existing SCP spawn and rollback signatures lack durable status lookup. The authoritative request and receipt implementation remains open. |
| O1–O4 | PARTIAL | Existing survey receipt and operation persistence tests pass. The first integrated run confirmed survey denial after extinction. Full mission and native materialization lifecycles remain open. |
| W3–W4 | PARTIAL | Diagnostics reports `UNDETERMINED` while external population evidence is unavailable. SRP consequence handling and terminal reconciliation remain open. |
| M1–M4 | NOT_RUN | Dedicated multiplayer, performance profiling, chunk load verification, and expanded restart acceptance remain open. |
| U1 | PARTIAL | Operator commands and config diagnostics are implemented. Player contract board, localization, and complete authorization explanations remain open. |
| D1–D4 | PARTIAL | The independent staging profile and candidate artifacts exist. Packaging contains the V2 reference configuration. Complete V3 profiles, two-client and dedicated acceptance, and full rollback verification remain open. |

## Reproduce the first smoke

Use a newly generated creative flat fixture in the disposable profile, with cheats enabled and structures disabled. Run `/faction config validate`, then `/faction site register rpuc_forward_base 0 <minX> <minY> <minZ> <maxX> <maxY> <maxZ>` around the fixture player. Run `/faction lifecycle set rpuc ACTIVE EXTINCT` and `/faction mission survey` at the site. The survey must refuse settlement. Inspect `/faction lifecycle status` and save and quit the integrated world. After reopening, use `/faction lifecycle set rpuc EXTINCT REMNANT` to verify explicit recovery. The staged technician can issue the toolkit inbox `save` request for an in-session save.

Run `/faction config migrate-save dry-run` on an independently copied V2 save. After checking its backup, use `/faction config migrate-save apply` to create the V3 snapshot beside the retained V2 snapshot.
