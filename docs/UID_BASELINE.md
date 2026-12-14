# UID baseline — 2026-12-14

Source: RDP-Military-Core-Release, codex/rdp-military-core-release.
Existing faction-war changes are checkpointed before UID implementation.

- Java 8 fullPack `test build`: PASS, 364 tests, zero failures/errors,
  one optional active-instance configuration skip (`build/uid-planning-baseline.log`).
- Release bytecode verification: PASS. All 756 uncompressed JAR entries match
  `build/release-evidence/highway-continuation-20261214/highway-accepted-candidate.jar`.
- Existing reduced-server initial/cold-reopen highway, convoy and radar evidence
  is indexed in FACTION_WAR_IMPLEMENTATION.md. This is not complete full-pack,
  client or multiplayer acceptance.
- Explicit active-instance configuration test: FAIL at RcSiteConfigTest:194,
  `Site row 7: Site strike launch limit exceeds its finite initial stock`.
  Log: `build/uid-planning-active-config.log`. A configuration candidate lowers
  the invalid launch limit to its existing stock; live configuration is untouched.
- `git diff --check`: PASS before UID changes. Dependencies and build products
  are excluded from the checkpoint. No push or live deployment is authorized.

The existing-work checkpoint is `fef6dd1`. Subsequent UID verification passes
the corrected configuration candidate, not the unchanged active Lab file.
The optional configuration test now tolerates an absent optional farmstead
and variable optional-site counts while preserving parser, faction, defense,
oil and silo assertions. Mining-policy tests permit UID's non-cancelling
observations while retaining unrestricted player mining.
