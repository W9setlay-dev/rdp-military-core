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

The installed Techguns JAR is `techguns-2.2.0.1.jar`. `javap -p` confirms `techguns.entities.npcs.AttackHelicopter` has protected method `func_184651_r()`. `javap -c -p` confirms that method adds `GenericFlyingMob$AIRandomFly`, `GenericFlyingMob$AILookAround`, `AttackHelicopter$AIHelicopterAttack`, and a nearest-player target task before returning. This verifies the concrete method for a future slice; this project does not inject into it yet.

## Forge APIs and remaining verification

Forge 14.23.5.2864 source/universal/userdev artifacts are present in the local Gradle Forge cache. Forge's exact runtime compilation and the API signatures used here are subject to the build/test validation recorded in `TESTING.md`; this document does not claim a runtime launch has been performed.

The cached 14.23.5.2864 distribution contains `forge-1.12.2-14.23.5.2864-userdev3.jar` and no `-userdev.jar`. A direct HTTP HEAD request to the Forge Maven `-userdev.jar` URL returned 404; the `-userdev3.jar` URL returned 200. ForgeGradle 2.3's `extractUserdev` configuration requests the missing `-userdev.jar`, while its extractor expects `devbinpatches.pack.lzma` (not present in `userdev3`, which contains `joined.lzma`). Re-labeling `userdev3` as `userdev` therefore does not make that toolchain usable for 2864. The working FG2.3 build/test validation used the explicit compatibility override 14.23.5.2847 and is not represented as a 2864 build.
