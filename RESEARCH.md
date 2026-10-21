# Slice 0 research and evidence

## Local modpack

The current local `latest.log` reports Minecraft 1.12.2 Forge 14.23.5.2864 and Cleanroom 0.6.12-alpha. The installed files include:

- `D:\ElyPrismLauncher\instances\RDP - (Reality Distortion Phenomen-v1)\minecraft\mods\-mixinbooter-11.11.jar`
- `D:\ElyPrismLauncher\instances\RDP - (Reality Distortion Phenomen-v1)\minecraft\mods\techguns-2.2.0.1.jar`
- `D:\ElyPrismLauncher\instances\RDP - (Reality Distortion Phenomen-v1)\minecraft\mods\mcheli-ce-1.5.1.jar`
- `D:\ElyPrismLauncher\instances\RDP - (Reality Distortion Phenomen-v1)\minecraft\mods\WarTech-Reforged-1.12.2-NTM-CE-2.0.0-optimized.jar`

No WarTech JSON event API is assumed or referenced.

## MixinBooter 11.11

`javap -p` on `zone.rong.mixinbooter.IEarlyMixinLoader` in the installed 11.11 JAR confirms `getMixinConfigs(): List<String>` and the default config queue callbacks. `MixinBooterPlugin.gatherEarlyLoaders` inspects each Forge coremod wrapper's `coreModInstance` field and accepts instances of `IEarlyMixinLoader`; `loadEarlyLoaders` passes each returned config name to `Mixins.addConfiguration`. The class `zone.rong.mixinbooter.MixinLoader` is a deprecated marker annotation, not the loader contract. Accordingly, this project registers an `IFMLLoadingPlugin` coremod that also implements `IEarlyMixinLoader`, through the `FMLCorePlugin` manifest attribute.

## Techguns helicopter

The installed Techguns JAR is `techguns-2.2.0.1.jar`. `javap -p` confirms `techguns.entities.npcs.AttackHelicopter` has protected method `func_184651_r()`. `javap -c -p` confirms that method adds `GenericFlyingMob$AIRandomFly`, `GenericFlyingMob$AILookAround`, `AttackHelicopter$AIHelicopterAttack`, and a nearest-player target task before returning.

### Slice 1 verification (2026-10-21)

- `javap -p` and `javap -c -p` on the current `techguns-2.2.0.1.jar` confirm `AttackHelicopter.func_184651_r()` is protected and adds the native attack task and `techguns.entities.ai.TGEntityAIFindEntityNearestPlayer` to separate `EntityAITasks` fields (`field_70714_bg` and `field_70715_bh`). The method returns immediately after registration, so a RETURN injection can add the air-to-air task and remove the player-only target task before entity AI begins ticking.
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

Forge 14.23.5.2864 source/universal/userdev artifacts are present in the local Gradle Forge cache. Forge's exact runtime compilation and the API signatures used here are subject to the build/test validation recorded in `TESTING.md`; this document does not claim a runtime launch has been performed.

The cached 14.23.5.2864 distribution contains `forge-1.12.2-14.23.5.2864-userdev3.jar` and no `-userdev.jar`. A direct HTTP HEAD request to the Forge Maven `-userdev.jar` URL returned 404; the `-userdev3.jar` URL returned 200. ForgeGradle 2.3's `extractUserdev` configuration requests the missing `-userdev.jar`, while its extractor expects `devbinpatches.pack.lzma` (not present in `userdev3`, which contains `joined.lzma`). Re-labeling `userdev3` as `userdev` therefore does not make that toolchain usable for 2864. The working FG2.3 build/test validation used the explicit compatibility override 14.23.5.2847 and is not represented as a 2864 build.

### Slice 5 event adapter evidence (2026-10-21)

- The exact local WarTech Reforged optimized JAR exposes public `(World)` constructors for `LegacyEntityTypes$MobileArtillery`, `$TomahawkMissile`, `$KalibrMissile`, `$Mq9Drone`, `$CommandTruck`, `$MobileAirDefense`, `$RadarTruck`, and `$S400Radar`. `EntityWarTechBase` exposes public `setOwnerTeam(String)`, `setGuidanceTarget(double,double,double)`, `setArmed(boolean)`, and `setVisual(String,int)`. The adapter calls those methods reflectively and spawns only into `WorldServer`.
- `EntityWarTechGroundVehicle.installArtilleryModule` calls `setVisual(getVisualId(), variant)`. The local `GuiLegacyMobileArtillery` selects its `GREG` artillery presentation unless `getVisualVariant() == 2`, in which case it selects `HENRY`; the event adapter maps `GREG`/`HENRY` to visual variants 1/2 respectively.
- The exact local `NTM-CE-1.12.2-2.6.1.0.jar` exposes `EntityMissileTier1$EntityMissileGeneric(World,float,float,float,int,int)` and a no-argument-coordinate `(World)` overload. The adapter uses the XYZ + target X/Z constructor.
- ForgeGradle 2.3 compatibility validation uses Forge 14.23.5.2847 and Java 8. The supplied Forge 14.23.5.2864 modpack runtime target remains separately blocked by its unavailable FG2.3 `userdev` artifact described above. Runtime integration with WarTech/HBM has not been tested in-game.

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
