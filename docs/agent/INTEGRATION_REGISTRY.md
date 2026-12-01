# Integration registry

## AFA loaded equipment observation — 2026-12-01

`McHeliVehicleObservation` reads `MCH_EntityAircraft.getFuel()`, `getMaxFuel()`,
`getInventory()`, `getWeaponNum()` and `getWeapon(int)`; equipment rows use
`MCH_WeaponSet.getName()`, `getAmmo()`, `getMagSize()`, `getRestAllAmmoNum()`,
`getMaxAmmo()`, `cooldown` and `reloadCooldown`. The command resolves one UUID
through an already loaded `DimensionManager.getWorld(int)` and
`WorldServer.getEntityFromUuid(UUID)`. It does not invoke native firing, reload,
inventory insertion/extraction or movement methods.

These getter signatures exist in both pinned McHeliCE archives. The reduced
Cleanroom replay on Lab archive SHA-256
`EAA3BE682F1FD2961709EDF87CC239BBA05A031B04E55FFDB65139826EC91CAB`
read the native AH-1Z's seeded ten rounds and fuel 80/1200 without changing them.
Observation is independent of the movement/crew pin. Native equipment operation,
payload availability and organizational cargo receipts remain unqualified.

## Build profiles and quest boundary

| Area | Current evidence | Status and limit |
| --- | --- | --- |
| IDE/core profile | The default Gradle profile compiles faction, configuration, actor-record and simulation-model sources without local mod API JARs. Java 8 `build` and 76 selected tests pass (0 failures, errors or skips). | `TEST_VERIFIED`; this is intentionally a partial source profile, not a deployable mod. `jar`, `reobfJar`, `sourceJar` and annotation extraction are disabled. |
| Full-pack profile | `-PrdpBuildProfile=fullPack` requires existing local RDP Core, CustomNPCs, Techguns, McHeliCE, ModularUI, GameStages, WarTech and HBM API JARs. With the verified current Lab APIs, Java 8 `test build` passes all 207 tests (0 failures, errors or skips). Candidate SHA-256: `122C1D029EA8ECF9C2A5280DEA64AF2C4B6EDC967BA54AB1620BBEF218EA9994`. | `TEST_VERIFIED`; no compatibility stubs or missing-file fallback. This is build evidence only, not runtime acceptance or active-profile promotion. |
| Current quest mirror | FTB Quests 1202.9.0.15 (SHA-256 `3F6A674AC0D8678FD0B127E6930199F32848FE47D1689E44C72976BFB24C7385`); the maintained source mirror uses its built-in `gamestage` task and an empty reward list. Military Core/GameStages own mission receipts and stage grants. | Static configuration evidence only; quest UI does not own mission completion or rewards. |
| Legacy BetterQuesting source | The 4.3.2 task and smoke fixtures are isolated under `src/legacyBetterQuesting` and are not compiled or packaged in either current profile. | Not part of current integration; no `betterQuestingJar` is required. |

## GRD ground readiness evidence

| Subsystem | Owning state and observed capability | Open verification |
| --- | --- | --- |
| Territorial authority | `SimulationData` owns the indexed registered site, owner, site condition, claims and services. The reduced Cleanroom world reported the saved airfield and a newly registered oil site. Prior checkpoint fixtures observed capture and guarded service activation. | Ownership transfer and simultaneous faction activity against the ground candidate. |
| Personnel and native mobility | Enrolled Techguns and CustomNPCs use the existing actor and squad records. Earlier disposable worlds observed Techguns arrival and the duty-shift transition. The CustomNPCs provider stores its movement type. | Native reload, casualty, player handoff and CustomNPCs flight on the ground candidate. The Techguns jetpack API examined is driven by player ticks. |
| Equipment | The readiness command associates loaded native entities with saved asset UUIDs. The reduced Cleanroom world confirmed the enrolled CH-47's persisted native definition and inventory capacity. | Native parking, fueling, inventory custody and service results for additional ground models. |
| HBM oil | Pinned NTM CE 2.6.1.0 SHA-256 `43B0A3F71E58CCA548D3FF1AA01FAF45AD2EAA5477ADFCAA9D161300B589266D`. The readiness adapter reads the loaded `TileEntityOilDrillBase` through `canPump()`, `getPower()`, `getPowerReqEff()` and `getSendingTanks()`. A loaded block with no native machine tile gives an unavailable report. A powered native pumpjack extracted 750 mB from a fixture deposit and held it in the `Fluids.OIL` tank. | Sustained throughput, reserve depletion, outage recovery and handover with native plumbing. |
| Resources and recovery | The existing strategic ledger preserves transaction IDs. Older facility profiles use short resource labels, which display as unknown until a namespaced ID is configured. The new service journal can use the existing funded repair operation. A unit replay closed a timely repair after the request deadline elapsed during the observation gap, with one stock debit. | Physical cargo custody, destination settlement, and generalized funded construction. |
| Anomaly and exceptional state | The exact SRP potion identity is shared with the aviation admission adapter. The existing RDP phase view and SCP encounter path have separately identified provider boundaries. | Native transformation, facility-scoped SCP and Reality Defense availability, and dispatcher outcomes. |

### WarTech registry and provider boundaries

The copied Cleanroom world enumerated Forge registrations from the installed WarTech Reforged optimized archive with SHA-256 `6BBE1A31BB3EFCE6AF35E4501E38C4CBAD31CF137F70EF0173950658BECDA4E0`. Registry evidence is in `build/ground-evidence/cleanroom/ground-readiness-replay.log` under `GRD_ENTITY` and `GRD_BLOCK`.

| Provider family | Registry evidence | Organization boundary |
| --- | --- | --- |
| Ground vehicles | `wartecmod:ground_vehicle` is `GenericGroundVehicle`. `wartecmod:strategic_tel` is `EntityStrategicTel`. | Existing parked-vehicle bridges retain provider control. Loaded registry presence establishes identity. A ground service delivery has no confirmed outcome receipt. |
| Artillery | `wartecmod:tube_artillery` is `EntityTubeArtillery`. | Inherited site-assignment boundary. Its native call does not supply a persisted result receipt. |
| UAV | `wartecmod:custom_uav` is `EntityCustomUav`. | A provider planning-task method exists. Admission, custody, termination and durable result ownership remain unverified. |
| Site equipment | `wartecmod:s400launcher` is `LegacyLauncherBlock`. `wartecmod:ballisticmissilelauncher` is `BallisticLauncherBlock`. | Registry evidence establishes block identity only. Loaded availability and organizational outcomes need provider evidence. |
| Industry | `wartecmod:uavfabricator` and `wartecmod:cruisefabricator` registered their corresponding native fabricator blocks. | Industrial power, input custody, output and ownership require an observed transaction. |
| Planning | Archive inspection found persisted `PlanningWorldData` and `AttackOperation` UUID, author and state. | A Military Core outcome callback and a compatible replay contract remain unverified. |

## AVI native evidence

The Lab McHeliCE archive SHA-256 is `7e5cc5864763450c956325460c273726ef82c99f6a2c925d190ead1e3de1c703`. The archive exposes `MCH_EntityHeli`, `MCH_EntityPlane`, `MCH_EntityAircraft.getAcInfo()`, `getTypeName()`, `getMaxFuel()`, `getRiddenByEntity()` and the inherited `W_EntityContainer.getInventory()`. `MCH_AircraftInfo.getNumSeat()`, `getNumRack()` and `inventorySize` provide definition evidence. Native per-model logistics and racks require a load/unload replay.

Wingman exposes `WingmanRegistry.get/put/remove(UUID,...)`, `MissionType.FERRY`, `MissionOrder.baseId`, `arrivalRouteId`, and distinct VTOL and taxi/runway phases. `MarkerRegistry` and `TaxiRouteRegistry` expose saved facilities and routes. The adapter compares marker IDs, loaded marker tiles and facility bounds before submission and settlement. Core binds the native return phase to the verified destination after observing transit. The CH-47 used the provider's native takeoff, transit and land phases and settled after physical parking. The tested CH-47 reports 17 seats, zero racks, 54 inventory slots and 2,400 native fuel capacity. The Cessna 172 reports four seats, zero racks, zero inventory slots and 1,200 native fuel capacity.

Forge 1.12.2 `WorldServer.updateEntities()` pauses after 300 ticks if the world has no player or persistent chunk ticket. Wingman's world-tick events can still advance. Disposable replays use a fixture observer to keep normal entity ticks active. Core leaves the provider's chunk forcing disabled and ends execution when aircraft ticks or a loaded flight segment become unavailable.

SRParasites 1.10.9 archive SHA-256 `91051446401D0A7F346F53FC5F3F07658D4B8B36D22F19F4DFEFAE511A52F37B` registers `srparasites:coth` as `PotionCOTH` through `SRPPotions.COTH_E`. Core reads that Forge registry effect on a candidate pilot before departure. The reduced SRP fixture denied an affected pilot, accepted the same pilot when the native effect cleared, and cancelled the accepted operation. Transformation and dispatcher integration retain separate acceptance gates.

The native aircraft cargo handle is `W_EntityContainer.getInventory()`. The pinned archive serializes its Forge item handler under the entity's `items` NBT. The handler owns item movement and persistence. An organizational cargo delivery still needs a durable tie between native inventory observations and the migrated resource ledger.

The selected Lab mods directory established no active RDP UAV Addon, Cubic Chunks or moving-multiblock provider. Existing McHeli UAV controls remain provider-owned. Keep missing provider workflows distinct from unsupported individual aircraft definitions.

The primary Lab is `D:\ElyPrismLauncher\instances\RDP-V3-Lab\minecraft`. Its parent junction resolves to the RDP V3 runtime. The build targets Java 8 and Forge 1.12.2, uses stable_39 mappings, and reobfuscates the candidate. Consult the [provider capability audit](../AI_CAPABILITY_MATRIX.md) for archive fingerprints and detailed inspected signatures and recheck the installed archive before using a provider in a new role.

| Installed provider | Existing boundary | Evidence and gaps |
| --- | --- | --- |
| McHeliCE 1.5.1 | `McHeliGround` and `McHeliAir`. Native seats, fuel, finite ammunition and Wingman helicopter orders. | Local tanks, turrets and helicopter test sorties verified in disposable Cleanroom. Fixed-wing autonomy and airborne restart recovery lack acceptance. |
| Techguns 2.2.0.1 | `techguns:armysoldier` through actor enrollment and the checkpoint damage hooks. | Native bilateral contact and withdrawal verified in the prior Meridian fixture. |
| CustomNPCs Unofficial 4.431 snapshot | `noppes.npcs.entity.EntityCustomNpc` through actor enrollment and the existing native mission gateway. | Officers and engineers took checkpoint orders in a disposable fixture. Additional trades and mission roles need provider evidence. |
| WarTech Reforged 2.0.0 optimized | `RegisteredSites.fireAssignedArtillery(WorldServer, String, String, Vec3d)` delegates to assigned vehicles. | A provider call alone supplies no proof of mission completion. No generic durable UAV order or execution receipt is established. |
| NTM CE 2.6.1.0 | Existing site probes and protected block interaction. | Industrial production and native inventories need separate observed transactions. |
| RDP Core and Chunk Rewriter 1.0.0 | `AuthoredStructureAPI.submit(World, NBTTagCompound)` and `status(World, UUID)`, both returning `NBTTagCompound`. The placement receipt enumerator is a separate capability. | The installed Lab Rewriter archive passed the funded Old Factory repair and interrupted receipt-observation replay in disposable Forge and Cleanroom. General prefab construction and Lab placement enumeration remain open. |
| SRP and SCP mod identity for M10 | The same recorded client join includes `srparasites@1.10.9`, `scp@2.4.2`, `scp001controller@1.0.0` and `scp_project_anomalous@1.2.7`. | Native transformation attribution, actor reconciliation and service suspension during an SCP event still need a gameplay replay. |
| Runtime mod roster for M8 | The primary Lab client join logged 279 mod entries in `logs/latest.log` at line 20762. The captured entries are in `build/overhaul-evidence/lab-join-mod-roster.txt`. | The join includes `movingelevators@1.4.12` and `mcheli@1.5`. Moving Elevators describes elevator transport in its archive metadata. The roster contains no `movingworld`, `davincisvessels`, `valkyrienskies` or `rdpuav` mod ID. Dynamic vessel support remains unverified. |
| GameStages 2.0.123 and RecurrentComplexVolts 2.0.1.4 | `GameStagesBridge`, the RC placement journal, `GenericStructure.blockCollection()` and `IvBlockCollection.getBlockState(BlockPos)`. | The station configuration validates the raw vanilla-glass anchor before it can be pinned in a campaign placement. The exact fixture and Lab `Outpost` payload hash is `D0F8E851C3028D02C2771489BE4E17ACD5A016DB665D4AA5C175C8DAEC99B3F0`. Existing Lab runtime configuration still needs a copied-profile acceptance pass. |

The installed McHeliCE, Techguns, CustomNPCs, WarTech, HBM CE, and RDP Core hashes match the corresponding Lab entries in the capability audit. The installed Chunk Rewriter SHA-256 is `433DFB684563B633B99D935B53E7C6758E491610E351804FA04BC1ED4E362B91`. Its public API exposes `submit` and `status`. The fixture archive `0012990E0A9F27059012259718005CF3328AF68CF4599A3F1F728421A5A2317D` also exposes `committedPlacements(World, int, int)`, which Military's placement discovery requires. GameStages is `B37FCEC582A97DD65A0B795B135886EFCD1D59A39F2CD7CB3B17029ECB5FDA45`. RecurrentComplexVolts is `6E6B4AEF94F7FD86EEBED8D4F7B5C82DABE00B77E3289EBDB1FE7AECBF237257`.

Lab archive names checked for M0 include RDPMixins 1.0.0, SCP Controller 1.0.0, SRParasites 1.10.9, `swparasites-v5`, and `lostcities-reanimated-1.0.0-rdp-statefix`. Their required organizational hooks still need targeted verification. The UAV add-on source declares `rdpuav`, and related configuration is present. The installed listing did not establish an active `rdpuav` or moving-multiblock provider. Verify loaded mod IDs and signatures before assigning either capability.

### Strike integration phase

The source adds `WARTECH_ISKANDER_MISSILE` and seven bundled event definitions for RDUC Iskander, Chaos Geran-2/Geran-5, and Chaos artillery. The Iskander spawner resolves the `LegacyEntityTypes$IskanderMissile` class and invokes its public world constructor, owner, guidance-target, and armed APIs from WarTech Reforged 2.0.0 optimized (SHA-256 `6BBE1A31BB3EFCE6AF35E4501E38C4CBAD31CF137F70EF0173950658BECDA4E0`). This is static API evidence only; launch motion, resource use, impact, and restart/replay are **NOT_RUN**.

Chaos Geran-2/Geran-5 and RDUC Iskander event defaults use the existing shared coordinates from the active event set. Incident and recon scheduling now resolve each definition's configured target rather than silently substituting the incident or observed-contact position. Unit tests cover the target positions and faction/reputation event selection. No runtime strike acceptance is claimed.

`wartech-chaos-artillery-recon.json` is deliberately disabled: the inspected `MobileArtillery` path constructs and styles an entity but provides no verified fire/target API or native result receipt. Existing Grad/Smerch requests use `RegisteredSites.fireAssignedArtillery`, which restricts selection to active, faction-owned, lifecycle-managed loaded vehicles with matching variants and nonzero loaded inventory. The method then submits deployment/target/fire-mode state and returns provider-command acceptance; it does not prove a fired volley, persisted ammunition settlement, or impact.

The scheduler no longer emits `ArtilleryStrikeEvent` on entity insertion or provider-command acceptance. The player-incident response journal is durable, but autonomous recon scheduling remains in-memory; scoped-contract player cooperation and exactly-once native strike reconciliation across restart are **NOT_STARTED**. Full source build/tests pass. The candidate is now statically integrated into the active profile; post-integration runtime testing remains **NOT_RUN**.

## Current profile refresh (2026-11-30)

The prior Rewriter fingerprint above is stale for the active profile. The current `mods/rdpchunkrewriter-1.0.0.jar` SHA-256 is `F6A4FF9AC14A8642628DA022228807FB3B1A97C2956F999658AF0396F4EF3084` (embedded mod version `0.1.0`). Public signature inspection confirms `AuthoredStructureAPI.submit(World,NBTTagCompound)` and `status(World,UUID)`, but this archive does **not** expose `committedPlacements(World,int,int)`. `StructurePlacementBridge` requires that exact method and will disable placement discovery. Old placement-enumeration runtime evidence belongs to the prior archive and does not verify this one. Repair submit/status behavior on the current archive remains untested.

The current active profile also has a site-map hash `9937DB7C01DE8CC479E85C250BFA13D9AA7443A823B4C2FCF80A8D804923C666`, different from the source/package hash `A7108EC36484C8362D087CCCD0BF7B6D0065D827325BF75B329765B7BF561F71`. Its latest startup log rejects the mapping for the oil reserve/rate mismatch and unknown `RDP_Snow_Airbase` RC ID. The source map fixes the oil definition but still includes the unknown RC ID. The profile’s event JSON overrides also differ from eight of the eleven packaged definitions. See the [current source/profile audit](./SOURCE_AND_MODPACK_INTEGRATION_AUDIT.md) before reusing prior profile evidence.

### Active profile strike integration update

After explicit user authorization, the current stopped profile now has the
rebuilt `rdp-military-core-1.0.0.jar` (SHA-256
`DF436A375E04B0F3730816E615D9E22FAAB2CD8381EE17295F92A8E5E69B542B`) and
seven additive strike event JSON files. The existing 11 profile event files
were not overwritten; the merged 18-file set has 18 unique IDs. The prior JAR
is backed up under the session
`files/strike-integration-active-20261201` directory. This is static
file-level integration, not startup or native strike acceptance. No player
world was opened or modified. Keep the known site configuration and Forge
version mismatch visible as release blockers; do not copy the rejected site map
or claim launch, flight, impact, or ammunition settlement.
