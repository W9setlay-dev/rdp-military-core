# V4 mission authority checkpoint

Branch `codex/rdp-military-core-v4`. V3 checkpoint `70e29ac`. V4 code `8750b99`.

## Old Factory effect ledger

The repair persists stock and authority in `PREPARED`, fences the native call in `SUBMITTED`, observes the Rewriter receipt and iron block in `OBSERVED`, then updates the Military site in `SETTLED`. A resumed server reconciles the existing job. A missing job after the fence, provider conflict, or receipt mismatch holds stock for review. Work-order reservations bind to the exact mission UUID. Pre-ledger pending rows open as potentially submitted because V3 and early V4 could already have called Rewriter. A legacy repair receipt without a mission UUID requires review before it can support a still-open managed contract. Settled historic rewards remain in the saved ledgers.

Reduced Forge verified one native submission, one receipt, one stock debit, and preservation of the receipt and block after cold restart. The test used fixture-installed iron marker cells after the copied `HostileOutpost` template failed the unmodified marker precondition. See the repair ledger evidence under `build/v4-evidence/forge-repair-ledger`.

## Embargo checkpoint

The durable Military Core store checks RDUC political conflict independently of reputation. Missions pin issuer, sponsor, beneficiary, payout authority, objective type, and configuration revision. An active conflict rejects admission, objective work, progress, completion, and credit. Hostility suspends existing work and interrupts its outstanding factory repair reservation. An interrupted repair can reconcile an already submitted native outcome without dispatching another edit. Truce retains the suspension. An operator can close the held contract explicitly, without paying or reopening it.

The installed V3 data uses `rdp:rpuc` as a legacy RDUC alias. New independent RPUC definitions use `rdp:rpuc_industrial`, including a civilian industrial service and inspection. Existing saved identity, campaign IDs, and FTB Quests stage IDs keep their historical meaning. The bundled profile provides the new definitions via the active `rdp-military-core/v2` configuration loader.

CustomNPCs managed dialogue options use server-authored `rdp-military:` markers. For example, set an option command to `rdp-military:accept rpuc_site_inspection` on a dialogue of a verified, enrolled NPC at the player's site. Supported actions are `list`, `accept <definition>`, `inspect`, `report`, and `repair`. Configure that dialogue with empty native quest and command fields. The gateway validates the player, NPC, current site, option availability, and short-lived dialogue session. Progress options bind to the mission seen when that dialogue opened. Open the dialogue again for each action. Marked or attached native quests are denied at native admission, finish, and payout. FTB Quests remains a reward-free Military receipt projection.

The installed CustomNPCs JAR is `Custom NPCs 1.12.2 Unofficial-v.4.431-08Aug2025-Snapshot.jar` with SHA-256 `3CCA966C65B6B6F84593813864176A518CFA47DE7F5355EC4897ADEAD5416DF9`. The adapter targets the installed descriptors for `EventHooks.onNPCDialog`, `EventHooks.onNPCDialogOption`, `PlayerQuestController.addActiveQuest`, `PlayerQuestController.setQuestFinished`, and the three-argument `NoppesUtilPlayer.questCompletion`. The latter runs before the native script callback, native reward, and quest state changes. The hooks are capability-gated together.

The recorded entity-tick crash reached Military state when an ordinary parasite changed target away from the owning server thread. Ordinary entities skip the Military target policy. For site-managed targets the hook defers revalidation to the owning server and checks that the same target is still current. The original SRParasites incident has yet to be replayed.

## Commands and copied-save migration

- `/faction conflict status <player-uuid>` reports the current RDUC conflict and revision.
- `/faction conflict set <player-uuid> <state>` records a privileged political decision. An active conflict closes through `CEASEFIRE_PENDING` and then `TRUCE`.
- `/faction policy check <player-uuid> <mission-uuid>` reports the current eligibility decision.
- `/faction policy close-suspended <mission-uuid>` closes a suspended mission after review and preserves zero payout.
- In a disposable copy, run `/faction config migrate-save dry-run` and then `/faction config migrate-save apply` after inspecting the result. The V4 store writes a separate `rdp_military_core_v4.dat` alongside the previous file. For rollback after V4 gameplay, restore the entire before-test profile and world, including the old JAR and prior save snapshot.
- The isolated staged Lab copy contains the candidate JAR. Its original JAR backup and a separately verified 226-file save copy are under `build/v4-evidence`. The save hash manifest excludes the runtime session lock.

## Verification boundaries

The reobfuscated build passed 182 tests. The original installed JAR and rebuilt V3 source baseline each contain 270 class files. Their class entry hashes match. Gradle 4.10.3 used Java 17 for the legacy build wrapper and emitted Java 8 bytecode. The matching RDP Core development API came from the Catastrophe Terminal artifact. The current RDP Core main-tree development JAR lacks the incident API used by V3 Military Core.

The candidate JAR SHA-256 is `2EBC6B77EB32F818EDE111F36CFB78208D4B7A0CB2F2BCE5B31E18C50D33A7E9`. Both reduced dedicated runs used the copied fixture with overworld seed `1523181029481015885`. Forge 14.23.5.2864 on Temurin 8u492 and Cleanroom 0.6.12-alpha on Java 25.0.5 both verified the same three stages: explicit migration, hostility plus native payout denial, and restart. Forge reported 1.110 ms mean overworld tick time and Cleanroom reported 0.420 ms at idle immediately after startup. Both reported 20 TPS. These are startup samples. Scheduler percentiles and full-load performance remain open.

The dedicated probe under `integration/v4` is a separate test-only mod. It tests actual server-loaded Military state and the installed CustomNPCs call chain with a Forge fixture player. It records a high-standing player, applies conflict, and verifies zero additional credit and unchanged stock. A seeded native quest offers XP and money and is rejected at the native payout entry point. The restart probe reads the suspended mission and zero credit from the saved snapshot. It has no client login, GUI, or packet test.

The unchanged full copied Lab fails Cleanroom dedicated startup when `hotbarlock` references client-only `IntegratedServer`. The client Relauncher also emits an initialization error on dedicated startup. A diagnostic candidate run omitted those two JARs from its server copy and reached a second failure in Forge's object-holder scan when another class referenced client-only `TileEntitySpecialRenderer`. The staged client copy retains both mods. The full Lab copied save has yet to load under V4. Keep the staged profile experimental.

| Plan phase | Status |
| --- | --- |
| 0. Recon and baseline | Class-by-class source parity, build, mod hashes and exact loader logs collected. Native registry, NPC template and structure marker inventory is incomplete. |
| 1. Identity and permissions | RDUC mission embargo, independent RPUC config, diagnostics and native guards implemented. Real client dialogue and reconnect still open. |
| 2. Mission and effect ledgers | The Old Factory repair has a durable stock reservation, exclusive mission or operator lease, submission fence, native receipt and settlement. Snapshot tests reopen each phase. Reduced Forge verified actual repair and post-settlement replay. Generic ledgers and target-runtime crash-at-each-phase coverage remain open. |
| 3. Native industrial sites | Existing V3 claims and placement paths retained. Native power, extraction, oil, refining, storage and service dependency work remains open. |
| 4. Logistics, communications and organization | Existing V3 pieces retained. V4 physical transport receipts, radio degradation, shift coverage and native logistics remain open. |
| 5. Territory and dynamic missions | Independent RPUC service/inspection configuration added. Full faction campaign, parasite objectives, objective outcomes and relocation proof remain open. |
| 6. Construction and defensive services | Existing Rewriter-backed factory repair retained and hardened. V4 construction templates, usability and native readiness evidence remain open. |
| 7. Integrated release | Reduced dedicated probes and copied Lab staging only. Full target multiplayer, full demonstration world, profiler and release acceptance remain open. |

The embargo checkpoint logs, original and candidate JAR fingerprints, configuration validation, copied-save manifest, and contract matrix checkpoint live in `build/v4-evidence`. The acceptance checkpoint records 16 partial cases, 1 blocked case, and 56 cases without target-runtime coverage.
