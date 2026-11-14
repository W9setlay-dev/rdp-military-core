# Military Core V3 runtime audit

## Baseline

The overhaul worktree branches from `4682edd60ce6ff16761b48b642f5c6c50dcacb22`. The clean baseline passed 96 tests and reobfuscation using Temurin 8u502, Gradle 4.10.3, ForgeGradle 2.3, Forge 14.23.5.2847 and stable_39. The normal offline cache lacked Forge userdev. The existing military-campaign local Maven init script supplied the pinned artifact. The rebuilt baseline SHA-256 was `D88B60EFF51C55D81829CAF617B12780075670D9FE06BDEFF966CCF5888F1D52`.

Prism metadata selects Forge 14.23.5.2859. The November 14 Lab log reports Cleanroom 0.6.12-alpha, Forge API 14.23.5.2864 and Azul Java 25.0.5. The live Lab junction resolves to `D:\Forge Modding\RDP-V3\runtime\RDP-V3-Lab`. The preflight found 268 active archives, no disabled archives and no duplicate declared IDs across archives. Full archive hashes, FML observations and config inventory are in `D:\Forge Modding\RDP-V3\artifacts\military-v3-overhaul-evidence\preflight\inventory.json`. The live Military is `2F17D019E52312DA42EA0A54E44944F60D05AB624253A7E439003992ABB486D6`.

Original V2 evidence covers 90 tests, strict config rejection, legacy migration and existing placement/asset records. The installed binaries now provide both owner APIs absent from the historical Lab. FTB Quests remains the pack quest UI. Better Questing is a legacy compile-only input.

## Native capabilities

| Owner | Installed evidence | Current status |
| --- | --- | --- |
| RDP Core | `PhenomenonAPI.civilizationPhases(World): NBTTagCompound` and `IncidentCompletedEvent.getIncidentId(): UUID`. Existing log records DORMANT phase. | PARTIAL. Physical effects require a verified site-specific committed mutation. |
| Chunk Rewriter | `AuthoredStructureAPI.committedPlacements(World,int,int): NBTTagCompound`. Earlier matched fixture registered a single committed farmstead. | PARTIAL. Additional template mappings and acceptance replay are open. |
| Techguns CE | `techguns.entities.npcs.AttackHelicopter` plus existing Forge target and attack guard. Operator enrollment records exact live UUID and registry ID. | PARTIAL. Native paired-actor and restart proof open. |
| CustomNPCs | `noppes.npcs.entity.EntityCustomNpc` is present in the installed archive. | PARTIAL. Generic operator binding is available. Dialogue and service rights are unverified. |
| McHeliCE | `com.norwood.mcheli.aircraft.MCH_EntitySeat.getParent(): MCH_EntityAircraft`. Wingman has an in-memory UUID registry and native mission fields. | PARTIAL for Forge interaction. Native control packets and restart-safe bot receipts are unverified. |
| WarTech Reforged | `EntityTubeArtillery` and `TileEntityPlanningTerminal` exist in the exact archive. Installed FML ID is `wartecmod`. | DISABLED for V3 dispatch. Owning-mod acknowledgment, actual terminal actions and power effects require proof. |
| HBM NTM CE | The exact `NBTControlPacket$Handler` calls `ForgeHooks.onRightClickBlock` and checks cancellation immediately before `IControlReceiver.receiveControl`. | PARTIAL. Military's Forge hook covers that cancellation boundary in bytecode. Actual machine actions, transfers and capabilities still need gameplay acceptance. |
| SCP Controller | `com.w9setlay.scp001controller.SCPEncounterService` has the historical spawn/rollback surface. | DISABLED pending idempotent owner request and durable receipt. |
| SRP | Installed `srparasites` 1.10.7. | DISABLED for V3 COTH consequences pending an owner observation. |
| GameStages / FTB Quests | `GameStageHelper.hasStage(EntityPlayer,String)` and `addStage(EntityPlayer,String)`; active quest UI is FTB Quests. | PARTIAL. Existing stage bridge retained. V3 quest integration is open. |

The external evidence directory contains the raw `javap -public -s` captures. Archive metadata and public symbols establish what is present. Runtime gameplay status requires a real server action, negative control and persisted result.
