# Living World AI — Acceptance Matrix (AI-01 to AI-22)

**Release standard:** all mandatory tests require an exact-profile in-world receipt or a dedicated authoritative server test. Mocking only = `BUILT_ONLY`. Optional capabilities are documented `VERIFIED` or explicitly `DISABLED` without preventing independent features from working.

| ID | Test | Proof required |
|---|---|---|
| AI-01 | Read-only instance audit | Physical path, installed JAR hashes, actual mod IDs, Java/Forge/Cleanroom evidence |
| AI-02 | Native Techguns actor enrolled | Exact entity UUID, approved provenance, persisted faction, correct native class |
| AI-03 | Nearby unrelated Techguns actor unaffected | Same class remains independently neutral/hostile according to native state; no blanket membership |
| AI-04 | CustomNPCs enrolled | Genuine native NPC with faction role while existing dialogue/shop/quest behavior remains functional |
| AI-05 | Spawn/reload/death/transfer | Stable records, no duplicate actor; a dead actor does not respawn from old receipt |
| AI-06 | Group AI | Two squads exist with separate tasks, member IDs, supplies, site context and reasoned observations |
| AI-07 | Chunk unload | No forced load, no disappearance counted as death, no duplication on restart |
| AI-08 | Scheduled shifts | At least two different roles visibly perform different routines with time-appropriate changes |
| AI-09 | Trusted vs untrusted player | Exact site access outcomes; reputation alone does not unlock restricted machine/vehicle control |
| AI-10 | Restricted tile entity | Actually denied state-mutating interaction through server/native hook, not only GUI close |
| AI-11 | Conflict and cooperation | Faction relations alter site/game events, permits and available tasks with evidence |
| AI-12 | Faction intel | Isolated site cannot learn uncommunicated incident; expired info no longer current |
| AI-13 | Bounded memory | Multiple verified outcomes change only permitted game-policy weights, with min/max and audit trail |
| AI-14 | Site construction | Actual preexisting template, after-commit receipt, finite materials, no overlapping/duplicate placement |
| AI-15 | Catastrophe | RDP/SRP incoming native event changes facility services, faction fallback and real site status |
| AI-16 | Medical support | Limited stock, staff and service; no unsupported universal parasite cure or infection hijack |
| AI-17 | McHeliCE | Native entity, owner and seat verified; NPC flight task requires real native controller and complete callback |
| AI-18 | WarTech | Native scenario status/receipt, ownership, resource reservation, stable lifecycle or disabled with reason |
| AI-19 | Operation restart | Restart at each phase, no duplicate vehicles/NPCs, compensating rollback after partial failure |
| AI-20 | Faction extinction | No resurrection of extinct organization, no deleting unrelated human survivors |
| AI-21 | Dedicated two-player session | Server authority, individual permissions, no client desync, no fabricated AI outcomes |
| AI-22 | Stress/release | 100 sites + 1000 abstract actors, bounded materialized actors, 30+ min run, measured tick/memory, install & rollback |

## Mandatory negative-control scenarios
1. Register RDUC-owned `techguns:armysoldier`; spawn unrelated natural Techguns soldier; verify faction query and native behavior independently.
2. Reopen world while a squad is `SUSPENDED_UNLOADED`; demonstrate no duplicate native spawn or free supply replenishment.
3. Remove site power link; a guard should not continue to cite an unverified functioning communications network.
4. Invalid JSON reload must preserve last good revision and all active operation snapshots.
5. Unsupported native flight controller must visibly produce `LIMITED`, not a successful AI aviation mission.
6. A disabled WarTech API must not materialize a fake launcher/projectile or complete a native operation.
7. Remove all active RDUC sites; show faction degraded/remnant/extinct per explicit successor policy and no forced resurrection.
8. Trigger SRP native infection pressure with exhausted med supplies; no automatic universal cure, and unrelated Techguns actors are not converted by registry name.
9. Unauthorized interaction with HBM/WarTech/native tiles denied on server, including altered inventories/energy state where corresponding native hook verified.
10. Remote faction conflict must advance conservatively as abstract state; no arbitrary physical destruction to unloaded chunks and no fictional native receipts.

## Logging & evidence naming
Store `test-evidence/<scenario>/<YYYY-MM-DD>/`: installed-mods.csv, SHA256SUMS, git-status.txt, config-revision.txt, actor-ledger-before/after, squad-ledger-before/after, operations.json, site-receipts.json, server.log, client.log, save-reopen.log, screenshot/video where appropriate. Log line must contain stable correlation UUID, tick, dimension, faction, site/operation IDs, phase and adapter status, without player private data.
