# Harness implementation and acceptance — 2026-12-12

Status: partial implementation; live Lab promotion is held. The menu and harness control plane are implemented and have reduced-server evidence. The entire requested faction simulation, all-family native drivers and existing-world acceptance are not complete.

## Delivered

- Six-view searchable ModularUI dashboard with guided selections, a scrolling detail pane, explicit world/site confirmation, current-site/asset inspection, active production activity and local report export.
- Save-local atomic write-ahead journal, operator attribution, linked revision and native evidence, bounded transition history, restart observation and distinct stop/cancellation/reconciliation states. Unresolved work remains visible and retains its site reservation.
- Completed-server-tick and observer telemetry, eight-run admission ceiling and overload backpressure. Workload targets are documented; no representative campaign capacity is claimed.
- Optional radar-invisibility access no longer requires a field absent from the installed Lab McHeliCE API. Existing archive verification gates are unchanged. No provider JAR was edited.
- Full copied Military Core configuration candidate: 94 JSON files parsed. `basemilitar` / `iskander` maxLaunches was reduced from 2 to 1, preserving its one-unit stock. A semantic comparison verified that every other value was preserved. The live configuration remains unchanged.

## Verification

The final Java 8 full-pack run against the installed Lab McHeliCE API completed 295 tests: 294 passed, zero failed/errored, one skipped. The skipped optional test is `RcSiteConfigTest.activeInstanceSiteOverrideParsesWhenPathIsProvided`. Reobfuscation and `verifyReleaseJar` passed.

The optional active-instance check was also explicitly run before preparing the configuration correction. It failed on the original live file: `Site row 7: Site strike launch limit exceeds its finite initial stock`. Its XML is retained at `build/release-evidence/faction-harness-lab-api/active-config-validation.xml`. The corrected candidate was then checked by the owning runtime loaders, rather than treating a skipped test as configuration acceptance.

Disposable Forge 14.23.5.2847 / Java 8 initial and cold-reopen runs passed:

- Unauthorized campaign binding rejected; creative campaign and site binding persisted.
- Site inspection used the registered site and enrolled-asset path.
- Missing native flight fixture remained BLOCKED and never became PASS.
- Local report export and terminal Stop idempotency passed.
- One historical run and its timeline survived restart without redispatch.
- The corrected copied configuration loaded 15 RC mappings (three campaign mappings), 49 event definitions, and reported zero unavailable optional templates/provider slots.

The nearly empty 200-sample fixture window measured server-tick p95 2.074 ms and test-observer p95 0.005 ms. This is a control-plane baseline, not a stress-test result. The fixture uses a fake operator and does not establish real-client, multiplayer, flight, impact or full-pack behavior. Its inherited CustomNPCs/recipe diagnostics and absent Rewriter placement bridge remain separate limitations.

Evidence:

- `build/release-evidence/faction-harness/harness-2026-12-12T18-12-45-171Z-evidence.json`: initial control-plane candidate and cold reopen using the development McHeliCE archive.
- `build/release-evidence/faction-harness-lab-api/harness-2026-12-12T18-21-03-708Z-evidence.json`: installed McHeliCE API, corrected full configuration, initial run and cold reopen.
- `build/release-evidence/faction-harness-lab-api/harness-2026-12-12T18-25-02-396Z-evidence.json`: final package cold reopen, including unchanged terminal history during shutdown.
- `build/release-evidence/lab-config-candidate/manifest.json`: source/candidate hashes and the single semantic correction. Candidate files are under its `rdp-military-core` directory.

The final package SHA-256 is `B6F5B868FEFAEE1366680846D0FA0D7FC32D2508D69024626565A4D0F997F12A`. Its cold reopen exited successfully and preserved binding, designated site, one historical run, timeline and terminal elapsed time without redispatch. The prior initial/reopen pair's candidate hash is retained separately in its evidence JSON.

## Remaining gates

The coverage matrix and test scenarios are specified in [TEST_HARNESS_DESIGN.md](TEST_HARNESS_DESIGN.md). Remaining implementation includes generalized fixture authoring and resource/progression assistance, all-family functional drivers and their missing production contracts, world overlays, suite/workload generation, representative scaling, full Lab client rendering and multiplayer acceptance, then the identified existing creative save. The flight and checkpoint drivers still accept their legacy fixture files.

No live instance JAR, configuration or existing save was changed. No commit or publication was made. Pre-existing release/build/client/recon changes were preserved; the candidate is a mixed working-tree build and is not a clean committed release.

## Short verification entry points

From the release checkout:

```powershell
.\scripts\Test-FactionHarness.ps1 -LabApi
.\scripts\Test-FactionHarness.ps1 -Focused
.\scripts\Prepare-FactionLabConfig.ps1
```

An explicitly staged disposable server can run `node scripts/verify-faction-harness.cjs <fixture>` for the initial/cold-reopen pair, or append `--reopen-only` to replay a retained fixture. These scripts never install into the live Lab.
