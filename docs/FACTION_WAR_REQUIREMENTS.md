# Full-system requirements verification — 2026-12-14

Authority: the supplied **Faction War and Escalation — Full System Design**.
Target: `codex/rdp-military-core-release`, `RDP-Military-Core-Release`.
Overall: **PARTIAL**. Source implementation does not establish native acceptance.
Existing changes from the preceding session are preserved.

| Design section | Current evidence and requirement gap | Status |
|---|---|---|
| 0–1 Authority and integrations | Server policy and optional adapters exist. Installed API names/version hashes take precedence over illustrative names in the specification. Complete provider-failure scenarios remain open. | PARTIAL |
| 2 Detection | ThreatBoard fusion, expiring corroboration, underground seismic gating and summarized alerts exist. Enrolled native radar displacement, power loss and interrupted spinup passed an isolated cold-reopen scenario. Passive RWR, moving convoy integration and propagation acceptance remain open. | PARTIAL |
| 3 Air defense | Prior paired native Tor/Pantsir/Patriot/HBM and CAP receipts are indexed in FACTION_WAR_IMPLEMENTATION.md. Persistent radar motion/spinup now gates core readiness and vehicle acquisition range. Complete mobile cluster combat, every listed layer and broader envelope/crew reload scenarios remain open. | PARTIAL |
| 4 Strike lifecycle | Reusable-frame and sortie ledgers, admission, cancellation and native home recovery exist. New legacy projectile ownership retains reservations through observed impacts. Full strategic/SEAD/escort/tanker packages remain open. | PARTIAL |
| 5 Context-driven pilots | Prior native CAS and persistent CustomNPC pilot recovery passed their specific scenarios. Separate A-10/FAC, weather, corridor and complete weapon-selection behavior is not established by those receipts. | PARTIAL |
| 6 Rotary/UAV/transport | Existing native CAP/CAS/recon and ground transport paths do not establish all airlift, tiltrotor, MEDEVAC or UAV risk-response requirements. | PARTIAL |
| 7 Ground war and logistics | Native last-mile and generated Lost Cities highway scenarios now pass lost-journal cold restoration, exactly-once delivery and same-fleet empty return. Native tests exposed and corrected coasting turns, truncated obstacle checks and final parking/spacing. Long highway/crossing routes, native escort combat, engineering, squad coordination and shoot-and-scoot remain open. | PARTIAL |
| 8 Sites | Registered site ownership, roster/service gates and persistent posture exist. Physical UID sensor, finite drill, native HBM mining charge and cold fuse/faction recovery passed a reduced dedicated-server scenario; see UNDERGROUND_INTERCEPTION_DRILL.md. Client/full-pack UID acceptance, mines, sniper relocation and every defended-site scenario remain open. | PARTIAL |
| 9 Mask and trenches | Physical excavation, validation, finite reservations, rollback and cover are implemented. Complete native projectile/explosion/suppression and defensive-structure acceptance remains open. | PARTIAL |
| 10 Escalation | Faction-owned tier/action receipts, migration and weighted responses exist. Full dominance scoring and autonomous package/tier progression remain open. | PARTIAL |
| 11 Scheduler | Persistent legacy/linked owners share aggregate admission and target-grid policy. New zero-duration projectile flights retain their native identities and require all impact receipts. Combined owner/cancellation/runtime coverage remains incomplete. | PARTIAL |
| 12 State ownership | Overworld and per-dimension ledgers are separated; clients receive summaries. Full multiplayer and corrupt-save/provider matrix remains open. | PARTIAL |
| 13 Graceful failures | Several typed/degraded paths and corrupt-data holds exist. No blanket claim that every optional-provider failure has been tested. | PARTIAL |
| 14 Open decisions | Existing campaign classes retained; persistent explicitly enrolled CustomNPC crew; saved pending/active operations; graceful degradation; core-owned physical trenches and seismic policy. Exact provider pins are recorded in the implementation evidence. | RESOLVED for current work |
| 15 Invariants | Individual accepted scenarios support their own invariants only. The complete ten-invariant system has not passed end-to-end acceptance. | PARTIAL |

## Current verification boundary

`build/war-highway-radar-accepted-build-20261214.log`: Java 8 fullPack **PASS**, 364 tests,
zero failures/errors, one optional skip. Release bytecode verification and
release/fixture reobfuscation passed in
`build/highway-native-parking-build-20261214.log`. Final candidate SHA-256:
`7CF68C1AD3B3179D8E9D09A4F61DE57E216FF2EAF43F24824E842F5940BD43D8`.
The exact accepted archive is
`build/release-evidence/highway-continuation-20261214/highway-accepted-candidate.jar`.
The subsequent full build's ZIP container differs; all 756 entry contents are
identical. Both hashes and comparison evidence are recorded in the implementation
handoff.

Disposable dedicated-server initial/cold-reopen **PASS** for the native scheduler
missile, corrected lost-journal convoy, generated highway fleet and isolated
native radar spinup. Exact per-candidate evidence is
indexed in `FACTION_WAR_IMPLEMENTATION.md`. Live startup, client, two-player and
full-modpack gameplay acceptance were **NOT_RUN** in this continuation.

The native continuation runs use only disposable worlds below
`build/release-evidence`. Runtime outcomes are recorded in
`FACTION_WAR_IMPLEMENTATION.md` after the matching run completes. No active Lab
installation, existing user save, publication or commit is part of this work.
