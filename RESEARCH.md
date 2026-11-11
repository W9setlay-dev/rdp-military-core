# Repository and modpack research

## Local modpack

The current profile at `D:\ElyPrismLauncher\instances\RDP - V2 Edition` has a
version mismatch: `mmc-pack.json` selects Minecraft 1.12.2 Forge 14.23.5.2859,
but the latest launch reports Forge 14.23.5.2864 and Cleanroom
0.6.12-alpha. The instance configuration points to Temurin Java 8.0.492, while
the latest crash report identifies Azul Java 25.0.5. The latest launch did
complete mod loading (272 mods loaded, 271 active), enter a world, and then
crash in TickDynamic's entity-tick iterator. Do not treat the older
Cleanroom 0.7.11-alpha `NoSuchFileException` report as the current run.

The verified development build targets Forge 14.23.5.2847. Forge 14.23.5.2864
still cannot be built with this ForgeGradle 2.3 configuration because its
expected `userdev` artifact is unavailable and the published `userdev3` layout
is incompatible. Installed integration JARs include:

- `D:\ElyPrismLauncher\instances\RDP - V2 Edition\minecraft\mods\-mixinbooter-11.18.jar`
- `D:\ElyPrismLauncher\instances\RDP - V2 Edition\minecraft\mods\techguns-2.2.0.1.jar`
- `D:\ElyPrismLauncher\instances\RDP - V2 Edition\minecraft\mods\mcheli-ce-1.5.1.jar`
- `D:\ElyPrismLauncher\instances\RDP - V2 Edition\minecraft\mods\WarTech-Reforged-1.12.2-NTM-CE-2.0.0-optimized.jar`

No WarTech JSON event API is assumed or referenced.

The current local WarTech JAR metadata identifies WarTech Reforged 2.0.0 and
declares `hbm` as a dependency; its description names HBM NTM Community Edition
2.6.1.0, matching the installed `NTM-CE-1.12.2-2.6.1.0.jar`. This metadata and
compile-time API inspection do not establish runtime binary compatibility.
MixinBooter 11.18 is installed (not the specification's 10.7). Its exact JAR
contains `IEarlyMixinLoader`; the current build instead uses MixinBooter 11.x's
documented `MixinConfigs` manifest mechanism, and mod metadata requires
`mixinbooter`. The November 1 CleanMix audit confirms all seven configured
RDP Military Core mixins applied; gameplay behavior remains unverified.

The proposed CurseMaven coordinate
`curse.maven:techguns-ce-1417575:7409099` was fetched and inspected. Its
`mcmod.info` reports Techguns CE 2.1.1.0, not the installed 2.2.0.1. It is not
used for compilation; the project continues to accept the exact installed
Techguns JAR as a local compile-only input.

## MixinBooter registration evidence

Earlier inspection of MixinBooter 11.11 confirmed
`IEarlyMixinLoader.getMixinConfigs(): List<String>` and the default config
queue callbacks. The current local pack instead contains MixinBooter 11.18;
direct `javap` inspection confirms the same method and callbacks. In both
versions, `MixinBooterPlugin.gatherEarlyLoaders` accepts Forge coremod instances
implementing `IEarlyMixinLoader`, and `loadEarlyLoaders` passes returned config
names to `Mixins.addConfiguration`. MixinBooter 11.18's published README
documents the `MixinConfigs` manifest attribute as registration without a
loader class; the current build uses that route. The class
`zone.rong.mixinbooter.MixinLoader` is a deprecated marker annotation, not the
loader contract. The project's `mcmod.info` and `@Mod` metadata now declare
MixinBooter as a required runtime dependency. The November 1 build generated
the JAR and the profile's CleanMix audit records all seven configured mixins
applied from the older installed JAR; application of the newly built JAR and
gameplay behavior remain unverified.

## Techguns helicopter

The installed Techguns JAR is `techguns-2.2.0.1.jar`. `javap -p` confirms `techguns.entities.npcs.AttackHelicopter` has protected method `func_184651_r()`. `javap -c -p` confirms that method adds `GenericFlyingMob$AIRandomFly`, `GenericFlyingMob$AILookAround`, `AttackHelicopter$AIHelicopterAttack`, and a nearest-player target task before returning.

### Slice 1 verification (2026-10-21)

- `javap -p` and `javap -c -p` on the current `techguns-2.2.0.1.jar` confirm `AttackHelicopter.func_184651_r()` is protected and adds the native attack task and `techguns.entities.ai.TGEntityAIFindEntityNearestPlayer` to separate `EntityAITasks` fields (`field_70714_bg` and `field_70715_bh`). The method returns immediately after registration, so a RETURN injection can add the air-to-air task and remove the player-only target task before entity AI begins ticking.
- `javap -p` confirms `AttackHelicopter` extends Techguns `GenericFlyingMob`, which extends Minecraft `EntityFlying`; the two task fields are inherited, not declared by the mixin target. The mapped Forge 14.23.5.2847 `forgeBin` artifact declares public final `EntityAITasks tasks` and `targetTasks` on `EntityLiving`. The mixin reads these mapped public parent fields directly rather than declaring invalid subclass `@Shadow` fields. A fresh compile after this change had no unresolved-shadow warning, and the current CleanMix audit records the mixin applying. This does not verify its AI behavior.
- The verified native attack task reads `AttackHelicopter.getAttackTarget()`, fires its volley on its own timer, and resets its cycle after the timer exceeds 65 ticks. The faction AI sets the authoritative living-entity attack target; it does not duplicate Techguns projectile code.
- `javap` on the installed MixinBooter 11.18 JAR confirms `IEarlyMixinLoader.getMixinConfigs(): List<String>`; the existing early loader contract remains compatible with the installed version. The Mixin annotation API is present in that same jar.
- The exact Techguns `mcmod.info` identifies mod ID `techguns`; Slice 1 declares it as a required dependency because its mixin target and player-target task must be present.
- No flare deployment class is added in Slice 1: Slice 4 depends on the Slice 2 flare entity and missile detection contract.

### Slice 2 projectile integration (2026-10-21)

- The installed `mcheli-ce-1.5.1.jar` identifies its Forge mod ID as `mcheli`.
- `javap -p` confirms `com.norwood.mcheli.flare.MCH_EntityFlare` is an `Entity` with the constructor `(World, x, y, z, motionX, motionY, motionZ, size, fuseCount)`, `setOwnerUUID(UUID)`, and Forge `IEntityAdditionalSpawnData` support. The exact jar's `func_70071_h_()` checks the fuse, performs block/world validity checks and collision handling on the server, advances the entity using its motion, and emits smoke particles on the client.
- `MCH_EntityAAMissile.findSeekerDecoy` searches for `MCH_EntityFlare` and uses the flare owner UUID in its decoy-candidate checks. Slice 2 reuses that existing in-game countermeasure entity and assigns the Techguns helicopter UUID as owner. It does not add missile guidance, damage, or deployment AI.
- `TechgunsCountermeasureProjectile.spawnFromHelicopter` accepts the exact Techguns `AttackHelicopter` class and rejects remote/non-`WorldServer` spawn contexts. The local API signature was verified with `javap` against `techguns-2.2.0.1.jar`.
- In this exact McHeliCE jar, `MCH_EntityBaseBullet.isValidAATarget(Entity, Vec3d, double)` accepts only `MCH_EntityAircraft` before checking chaff, ground status, and guidance angle. The narrow `MixinMCHAirTargeting` intercept returns a value only for Techguns `AttackHelicopter` targets; it requires server world, same world, alive target, registered hostile factions, airborne status, and the original MCH guidance-angle calculation. Native MCH targets continue through the original method unchanged.
- `MCH_EntityAAMissile.findSeekerDecoy(Entity)` returns early unless the MCH flare-disruption option is enabled and the target is an `MCH_EntityAircraft`. `MixinMCHAAMissileDecoys` extends only that entity-type check to Techguns `AttackHelicopter`, leaving the original decoy search and owner UUID check intact.
- The installed `MCH_EntityAAMissile` extends `MCH_EntityBaseBullet`, whose `targetEntity` field is public. Slice 4's server AI filters only live `MCH_EntityAAMissile` instances whose target reference is the exact Techguns helicopter and which are within its configured search radius; the projectile adapter handles the server spawn.

## Forge APIs and remaining verification

Forge 14.23.5.2864 source and universal artifacts are present in the local
Gradle Forge cache, along with `userdev3`; the `userdev` artifact required by
ForgeGradle 2.3 is absent. Exact 2864 setup therefore cannot proceed with this
legacy plugin. That is separate from the current pack's 14.23.5.2859 runtime,
which presently fails during Cleanroom relaunch. Forge 14.23.5.2847 remains
the verified development build target.

An isolated, non-repository ForgeGradle 3.0.197 probe recognized the
14.23.5.2860 mapped dependency coordinate, but did not build. Its setup needed
Minecraft/Maven artifacts unavailable in the local cache; Java DNS resolution
for `launchermeta.mojang.com` and `repo.maven.apache.org` failed. This is not
evidence that ForgeGradle 3 supports this project's exact setup, so the project
build was not migrated based on the probe.

### Slice 5 event adapter evidence (2026-10-21)

- The exact local WarTech Reforged optimized JAR exposes public `(World)` constructors for `LegacyEntityTypes$MobileArtillery`, `$TomahawkMissile`, `$KalibrMissile`, `$Mq9Drone`, `$CommandTruck`, `$MobileAirDefense`, `$RadarTruck`, and `$S400Radar`. `EntityWarTechBase` exposes public `setOwnerTeam(String)`, `setGuidanceTarget(double,double,double)`, `setArmed(boolean)`, and `setVisual(String,int)`. The adapter calls those methods reflectively and spawns only into `WorldServer`.
- `EntityWarTechGroundVehicle.installArtilleryModule` calls `setVisual(getVisualId(), variant)`. The local `GuiLegacyMobileArtillery` selects its `GREG` artillery presentation unless `getVisualVariant() == 2`, in which case it selects `HENRY`; the event adapter maps `GREG`/`HENRY` to visual variants 1/2 respectively.
- The exact local `NTM-CE-1.12.2-2.6.1.0.jar` exposes `EntityMissileTier1$EntityMissileGeneric(World,float,float,float,int,int)` and a no-argument-coordinate `(World)` overload. The adapter uses the XYZ + target X/Z constructor.
- Java 8 / ForgeGradle 2.3 validation uses Forge 14.23.5.2847. This development
  target is not asserted to match either the actual pack's 2859 runtime or the
  earlier requested 2864 target. Runtime integration with WarTech/HBM has not
  been tested.

### Slice 6 faction network graph

- The scheduler preserves the configured node order when spawning a WarTech network. The core then registers the resulting entity UUIDs, declared roles, faction ID, dimension, and undirected edge list in a per-dimension `WorldSavedData` registry.
- The installed WarTech `EntityWarTechBase` exposes ownership and guidance setters, but the inspected entity base API did not expose a native graph/link mutation method. The core registry therefore records association metadata only and does not claim native WarTech communication or target-sharing behavior.
- Network registration requires a `WorldServer`, matching definition/entity counts, live entities in the supplied world, unique entity UUIDs and node IDs, and links whose endpoints are declared. Failed registration cleans up the newly spawned group rather than leaving untracked nodes.

### Slice 7 tamper detection and vehicle access

- The installed `GameStages-1.12.2-2.0.123.jar` declares mod ID `gamestages`. `javap -p` confirms `net.darkhax.gamestages.GameStageHelper.hasStage(EntityPlayer,String)` and `addStage(EntityPlayer,String)`; bytecode for `hasStage` retrieves `IStageData` and posts `GameStageEvent.Check`. The project requires GameStages and uses the server-side `hasStage` method for the `vehicle_access` gate.
- The installed McHeliCE `MCH_EntityAircraft` exposes `processInitialInteract(EntityPlayer,boolean,EnumHand)`, and its implementation delegates to the aircraft interaction method. Bytecode confirms its native `notOnSameTeam(EntityPlayer)` check considers occupants on scoreboard teams; the core's faction/stage gate is an additional policy, not a replacement for those native checks.
- McHeliCE `MCH_EntitySeat.getParent()` and the public `MCH_EntityHitBox.parent` field both expose the owning `MCH_EntityAircraft`; the seat and hitbox classes override the SRG-mapped initial-interaction method. The access handler resolves those proxy targets to the aircraft before looking up its claim, closing the seat/hitbox interaction path.
- The installed Techguns `AttackHelicopter` extends `GenericFlyingMob` and has no custom interaction/mount method in its public API. It is covered only at Forge's entity-interaction boundary; this does not invent a Techguns seat or mounting capability.
- `javap -p -c` on Forge 14.23.5.2847's mapped `EntityPlayer.interactOn` and `ForgeHooks.onInteractEntity` confirms that Forge posts `PlayerInteractEvent.EntityInteract` and returns its cancellation result before calling `Entity.processInitialInteract`. Thus cancellation prevents the native mount/access method from running.
- Forge interaction handlers compile against the 1.12.2 `PlayerInteractEvent.LeftClickBlock`, `RightClickBlock`, and `EntityInteract` APIs. No client-originated state mutation is performed.

### Slice 8 escalation and GameStages phase grants

- `javap -p -c` on GameStages 2.0.123 confirms `GameStageHelper.addStage(EntityPlayer,String)` posts cancellable `GameStageEvent.Add`, adds to the player's `IStageData` only when not canceled, then posts `GameStageEvent.Added`. Production code checks `hasStage` first and verifies the result after `addStage`; a veto is surfaced rather than represented as success.
- The same installed Forge/GameStages API confirms `MinecraftServer.getWorld(int)`, `MinecraftServer.getPlayerList().getPlayers()`, and `FMLCommonHandler.getMinecraftServerInstance()`. The event handler uses the overworld's per-world storage for global progression and filters online grant recipients by their server-side faction capability.
- Forge 14.23.5.2847's `FMLCommonHandler.firePlayerLoggedIn` bytecode posts `PlayerEvent.PlayerLoggedInEvent` to `FMLCommonHandler.bus()`. The handler is registered/unregistered on that bus (not `MinecraftForge.EVENT_BUS`). Persisted faction stage unlocks are re-applied at login, covering players who were offline when a phase advanced.
- `PhaseAdvanceEvent` retains its original constructor and adds an optional faction/stage pair. No automatic phase-name mapping was inferred; the authoritative event publisher must specify both values when a phase transition should unlock a GameStages key.

### Slice 9 UAV recon report integration

- The installed WarTech Reforged optimized JAR contains both `EntityCustomUav` and `LegacyEntityTypes$Mq9Drone`; they are distinct classes. `Mq9Drone` is a `FixedAircraft` with only a `(World)` constructor. `javap -p` confirms it does not declare a recon-report API.
- The same JAR exposes `EntityCustomUav.configure(UavBuild,UavMission,UavReconReport,EntityPlayer)`, `getReconReport()`, and private `finishMission()`. The configure overloads delegate to this full overload. `javap -p -c` confirms it calls `setOwner(EntityPlayer)` and `setOwnerTeam(NetworkTeamHelper.getPlayerTeam(player))`; the core therefore stores its own faction/research snapshot in Forge persistent entity data rather than reusing WarTech's unrelated owner-team field.
- `UavReconReport` exposes bounded `SurveyCell` and `ReconContact` collections plus `getDimension()` and `getUpdatedAt()`. The adapter converts those into the core's bounded immutable typed model. The installed report supports NBT serialization, but core persistence remains in the core-owned overworld `FactionReconSavedData`.
- Forge's `WorldServer` exposes overworld `MapStorage`/`WorldSavedData`; the report store is attached to dimension 0 so faction records are not split by the UAV's dimension. Report expiry uses the overworld total-world-time clock.
- Forge `PlayerLoggedInEvent` delivery is registered on `FMLCommonHandler.bus()`, matching the verified Slice 8 login handler. Per-player delivery cursors are persisted in the existing faction capability, while report contents are faction-owned.
- The HBM gates currently cover `ItemSatInterface` at `sat_basic` and `ItemSatDesignator` at `sat_targeting`; recon-contact precision/detail is gated by `sat_recon`/`sat_deep` captured at UAV configuration. This is not a verified full HBM spy-satellite command/feature matrix, and no broader interception is claimed.
- The scheduler still spawns `LegacyEntityTypes$Mq9Drone` for `WARTECH_UAV`; the report mixin targets `EntityCustomUav`. This deliberate boundary means the scheduler's legacy MQ-9 path does not produce a core recon report.

### Techguns guided projectile

- The installed Techguns 2.2.0.1 `AttackHelicopter.func_184651_r()` bytecode registers the package-private nested `AttackHelicopter$AIHelicopterAttack` in `field_70714_bg` and `TGEntityAIFindEntityNearestPlayer` in `field_70715_bh`. The mixin matches the native task by its exact verified class name, removes it, and fails loudly if it is absent; the player-target task is also removed. No source-level reference to the inaccessible nested task is required.
- The verified native attack task is removed so its volley does not run alongside the core projectile. The core AI invokes the Techguns-only launcher adapter after rechecking faction hostility, and its cadence state enforces a 60-tick minimum between launch attempts. It resets its animation and cooldown on task cleanup/reacquisition.
- Forge 14.23.5.2847's mapped `EntityThrowable` constructors and public NBT override signatures, `WorldServer.getEntityFromUuid`, `EntityRegistry.registerModEntity`, and `RenderingRegistry.registerEntityRenderingHandler`/`RenderSnowball` signatures were checked against cached Forge and installed mod artifacts during implementation. `SoundEvents.ENTITY_ARROW_SHOOT` and the `World.playSound` overload were verified in the mapped Forge jar.
- The launch constructor places the entity at the helicopter midpoint before calculating initial target displacement and motion, preventing origin-based initial guidance. The projectile resolves target and owner UUIDs server-side; hostility is checked again at impact. Its registered client renderer uses the vanilla arrow item model rather than the snowball default. Dedicated-server loading of the client proxy is protected by Forge `@SidedProxy` and the client-only annotation; this still requires in-game confirmation.

### Slice 10 faction commands

- Forge 14.23.5.2847's mapped `FMLServerStartingEvent` exposes `registerServerCommand(ICommand)`; the command uses the verified 1.12.2 `CommandBase` execution and completion APIs. Registration occurs during server startup, with no client-side state mutation.
- GameStages 2.0.123 exposes `GameStageHelper.getPlayerData(EntityPlayer)` and `IStageData.getStages()`. The status subcommand reads these to report stages actually held by the player, separately from faction unlocks persisted by `EscalationTracker`.
- `JsonEventScheduler` already exposes configured definition IDs and current pending/active event IDs. The events subcommand derives counts directly from those getters instead of persisting duplicate UI state.
- Claim display uses dimension-filtered, read-only counts added to `ClaimRegistry`; ownership remains stored and mutated through the existing registry/facade. The status command reports the current dimension only.
- No anomaly-specific interaction handler or API was found in the current source. Tamper feedback now reports a player's personal reputation with the owning faction only when the existing server cooldown allows the response; no anomaly behavior is inferred.

## Reconciliation and build migration evidence (2026-11-01)

- `mmc-pack.json` selects Forge 14.23.5.2859, while the current launch reports
  14.23.5.2864 / Cleanroom 0.6.12-alpha. It reaches gameplay but crashes in
  TickDynamic. Resolve the launcher/runtime version and Java-path discrepancy
  before claiming an exact reproducible baseline.
- The current local `-mixinbooter-11.18.jar` is present and has mod ID
  `mixinbooter`. The coordinate `zone.rong:mixinbooter:11.18` resolves through
  Cleanroom Maven. The project declares it required and uses the
  `MixinConfigs` manifest mechanism; the current launch audit confirms
  discovery and application of all seven configured RDP Military Core mixins.
- CurseMaven Techguns artifact 7409099 identifies as Techguns CE 2.1.1.0,
  while the installed API is 2.2.0.1. The older artifact was not added as a
  substitute.
- The exact installed WarTech metadata identifies version 2.0.0, `hbm` as a
  dependency, and HBM CE 2.6.1.0 in its description. Runtime compatibility is
  not proven by that declaration or by the compatibility build.
- The feature coverage and blocked validation gates are summarized in
  `RECONCILIATION.md`.
