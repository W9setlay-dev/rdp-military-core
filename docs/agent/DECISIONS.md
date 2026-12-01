# Overhaul decisions

## GRD decisions

- Use the copied aviation working snapshot. The copied aircraft profile's package declaration required one compiler fix.
- Keep HBM oil in native tanks. An oil-site report distinguishes current machine prerequisites, physical stock and observed extraction. The faction resource ledger receives no credit from a stock sample.
- Use existing operation IDs as service provider links. A service request authorizes no native action on its own. Each provider operation can satisfy one request, and the existing provider remains responsible for dispatch, resource reservation and settlement.
- Use the existing dimension site index for the HBM pumping hook. The administrative report inspects only chunks already loaded inside the registered site.

## AVI decisions

- Keep aircraft definition evidence on the existing vehicle order and use the original organizational UUID throughout relocation. In-flight orders own their own durable operation and revision.
- A matched parked aircraft and the original enrolled pilot settle relocation together. A dispatch fence reopened without a native order leaves the vehicle in reconciliation instead of silently replaying or reallocating the aircraft.
- Independently enrolled aircraft can use the relocation workflow. Template-deployed aircraft retain their original authored-site ties and existing local sortie controller.
- The service requires a known airfield or transport service definition and loaded McHeliCE markers inside the registered sites. Author fixed-wing taxi routes in the native Wingman planner. The Core relocation request takes the two registered facilities, native marker or route IDs, a cruise height and optional passenger seat assignments.
- The native McHeli gunner despawns when left on the ground. An aircraft-bound pilot stays aboard after parking. Passenger manifests require actors that can survive disembarkation. Settlement verifies the original passenger UUIDs inside the destination.
- Physical orders use active entity ticks and the provider's loaded approach. Core bounds execution when ticking or chunk availability changes. After restart, a recorded PARKED leg can settle if the same loaded aircraft and crew still match the physical destination. Earlier ambiguous legs keep their dispatch fence for recovery.

| Decision | Reason and compatibility |
| --- | --- |
| Isolate the reviewed V4 snapshot | The checkout includes the prior working changes and agent notes. Its source baseline is `8170e9c`. Main and the original V4 worktree are separate working copies. |
| Qualify Rewriter repair and enumeration separately | A funded repair resolves a known job UUID and works with both pinned archives. Automatic authored placement enumeration requires the provider's additional API. Recurrent Complex placement receipts remain on their existing path. |
| Keep the settled debit and receipt when the repair block is lost | The receipt describes a historical outcome. A current loaded-world observation can suspend the service. The one-shot Old Factory revision remains settled and requires further construction work for another recovery. |
| Link each new repair attempt to its own operation | A released attempt remains queryable. Existing saves with no link can finish from their native evidence. Review closes the operation and holds the outstanding stock for reconciliation. |
| Pin the field station maintenance cell at placement | An opt-in campaign row must identify a separate vanilla-glass block in the RC template. The saved site pins the world cell. The funded operation owns its own one-cell Rewriter job and receipt. Older unconfigured placements retain their existing campaign capabilities. |
| Refund a repair when its dispatch was skipped in the same server run | The callback can release its hold using an acknowledgment bound to the owning simulation instance. Reopening preserves the fence for reconciliation because the prior native call is uncertain. |
| Notify facility listeners after the durable acknowledgment | Emit the availability edge once in a running server. Reopening a settled save reads the stored condition. The bus has no durable delivery guarantee. |
| Keep schema 1 for abstract account scheduling | The producer index rebuilds from saved account records. Passive or exhausted accounts retain balances and transaction history. Future scheduling still needs facility-change propagation and a work budget for productive accounts. |
| Reproduce the pinned Gradle build with JDK 8 | ForgeGradle needs `Pack200` while setting up uncached Forge inputs. The standard Gradle path now produces the candidate JAR. The early reduced test used a separate class overlay onto the prior V4 build. |
