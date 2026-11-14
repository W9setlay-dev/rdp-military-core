# Known limitations

1. This is not a compiled Java mod or drop-in runtime configuration. Version 2 parser and contracts remain to be implemented in the actual codebase.
2. Every external native entity/vehicle/structure ID in examples is disabled or explicitly unverified; no fictitious registry IDs are passed off as valid.
3. Structure spawning callbacks, NPC roles, vehicle seats/control interception, native industry transactions and multiplayer support require local JAR/source examination and functional tests.
4. WarTech Reforged CE 2.0.0 targets Forge 2860 and NTM CE 2.6.1.0. Actual installed Forge/NTM/MixinBooter compatibility is not established by public metadata.
5. Existing user-described v1 artillery, cruise-missile and defense-network event files are not removed, converted or replaced by this pack.
6. Forge 2864 userdev artifact is not presumed available. Never silently change the launch profile or Java target to bypass unresolved build failures.
7. All mission counts, thresholds, resource budgets and fairness radii are design defaults to tune during actual gameplay tests.
