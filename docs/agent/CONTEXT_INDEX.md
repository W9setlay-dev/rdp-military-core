# Persistent faction confrontation context

Ground work is isolated in `D:\Forge Modding\RDP-Military-Core-Ground` on `codex/rdp-military-core-ground`, based on aviation commit `8801cba` and its 14 working edits. Start with the GRD checkpoint, integration registry and requirements matrix. Facility readiness is assembled from the existing store by `SiteReadiness`. Ground service requests are entries in the `OperationRecord` journal and can reference the existing funded repair or aircraft relocation operation.

For the current source/profile status, config drift, provider fingerprint changes, and project-owner workflow, read the [source and modpack integration audit](SOURCE_AND_MODPACK_INTEGRATION_AUDIT.md) before treating older runtime evidence as current.

The isolated aviation implementation is in `D:\Forge Modding\RDP-Military-Core-Aviation` on `codex/rdp-military-core-aviation`. It starts from the Overhaul checkout's staged, working and untracked files at `8170e9c`. Read the AVI checkpoint below before changing flight code. The existing Overhaul notes describe the inherited faction baseline.

The inherited faction work lives in `D:\Forge Modding\RDP-Military-Core-Overhaul` on `codex/rdp-military-core-overhaul` at baseline `8170e9c`. For AVI work in the isolated aviation checkout, open the [implementation state](IMPLEMENTATION_STATE.md), [integration registry](INTEGRATION_REGISTRY.md), [requirements matrix](REQUIREMENTS_MATRIX.md), and [decisions](DECISIONS.md).

| Responsibility | Owning source |
| --- | --- |
| World state and durable mutations | `simulation/SimulationData.java`, `DurableSimulationFile.java`, and `SimulationRuntime.java` under `src/main/java/com/rdp/militarycore`. Use the runtime's mutation queue for server actions and wait for acknowledgment before dispatch. |
| Confrontation | `simulation/DecisionDirector.java`, `CheckpointRecord.java`, `CheckpointOrder.java`, and `TerritoryRegistry.java`. The director owns orders and observes native combat and occupation. Site ownership and permits settle through SimulationData. |
| Mission state and authority | `simulation/OperationRecord.java` owns durable operations. `simulation/MissionContract.java` owns player quest progress. `faction/MissionEligibility.java` enforces the current RDUC party embargo. `handler/SiteAuthorization.java` authorizes protected site actions. |
| Site assets and native providers | `integration/RegisteredSites.java`, `SiteDeployment.java`, `SiteOperations.java`, and `SiteCombat.java`. Keep provider-specific physics, navigation and firing with the installed mods. |
| Aviation relocation | `integration/McHeliRelocation.java` owns the pinned Wingman adapter. `simulation/AviationRelocation.java` and `OperationRecord.java` persist activities, crew and terminal outcomes. `SimulationData.java` owns exclusive reservations and atomic home reassignment. `SimulationRuntime.java` owns provider dispatch and observation. Use `/faction ai aviation` for operator actions. |
| Native events and quest gateways | `event/JsonEventScheduler.java` dispatches existing event definitions. `integration/CustomNpcMissionGateway.java` and `GameStagesBridge.java` connect provider actions to faction policy. |
| Player and operator entry points | `command/FactionAiCommand.java` and `CheckpointCommand.java`. See [Meridian setup](../MERIDIAN_CHECKPOINT.md). |
| Site maintenance | `campaign/FundedSiteRepair.java` handles the Rewriter dispatch, loaded-block check and confirmed pre-call skip for Old Factory and Field Station. `simulation/SimulationData.java` owns the stock debit, linked repair operation, settlement and service condition. `integration/RegisteredSites.java` records the verified optional station window at placement. Acknowledged availability changes use `events/FacilityServiceChangedEvent.java`. The campaign data classes own their original placement and quest proofs. |
| Strategic resource production | `simulation/MilitaryResourceData.java` owns finite abstract stock and replay-safe account transfers. Site stock for legacy scenarios remains in `SimulationData`. |

One active record per checkpoint site supports durable recurrence after terminal settlement. Older V4 snapshots have no recurrence flag or archive and retain their original behavior. Existing V2 and V3 migrations use the explicit dry-run and apply command.

- AFA continuation: [baseline evidence and next action](AFA_BASELINE.md), [AFA requirements and acceptance](AFA_REQUIREMENTS.md).
