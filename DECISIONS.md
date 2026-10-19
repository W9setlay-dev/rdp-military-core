# Slice 0 decisions

- **Target:** Minecraft 1.12.2, Java 8, ForgeGradle 2.3, Forge 14.23.5.2864. The local modpack log identifies Forge 14.23.5.2864 and Cleanroom 0.6.12-alpha; the pasted older Forge/MixinBooter assumptions are not used.
- **Scope:** This project delivers only the faction foundation. It does not implement guided missiles, AI behavior, weapon selection, or a JSON event scheduler.
- **Ownership:** Claims distinguish block coordinates from entity identity. Block claims use dimension plus `BlockPos`; entity claims use dimension plus stable entity UUID. Registry mutation requires a registry loaded from `WorldServer`, and player capability setters reject client-world mutations.
- **Claim persistence:** `ClaimRegistry` is `WorldSavedData`, loaded through the supplied server world's per-world `MapStorage`. Claim keys retain their dimension even though the store is attached to a dimension's storage.
- **Player faction data:** The Forge player capability stores an optional namespaced faction ID and reputation scores keyed by faction ID. Clone events copy its serialized state. No client synchronization protocol is introduced in this slice.
- **Faction relationships:** Relations are symmetric. A faction is allied with itself; distinct factions default to neutral. Mutating relations requires a non-remote `World`.
- **Core facade:** `FactionCore` exposes server-world-safe block/entity claim, lookup, and clear operations. Lookups return `null` when no ownership is registered; mutation/lookup through the facade rejects client or non-server worlds. `isHostile(ResourceLocation, ResourceLocation)` provides the Minecraft-native ID API.
- **Events:** `FactionEventBus` is a synchronous, typed in-process event dispatcher. It calls listeners on the publisher's thread; server gameplay must publish authoritative events from the server thread. It does not schedule or persist events.
- **Mixin boundary:** A coremod loader implementing the exact MixinBooter `IEarlyMixinLoader` API registers an empty Mixin config. The verified Techguns AI initialization target is documented for later work, but Slice 0 has no helicopter mixin or task injection.
- **Build dependency:** MixinBooter is supplied at build time via `-PmixinbooterJar=...`; no machine-specific modpack path or redistributable third-party JAR is embedded in the project.
