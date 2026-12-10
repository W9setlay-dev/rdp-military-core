# Tor, Pantsir and Patriot air defence continuation

2026-12-10. Scope: finish the legacy native air defence integration in the
user-selected `RDP-Military-Core-Release` checkout on `codex/rdp-military-core-release`.
The pre-existing dirty source, fixtures, configuration and documentation are preserved.
No live instance promotion is authorized by this task.

Native provider: WarTech dev148 SHA-256
`72F2B2E7E9694D70B70EB663F600F56A8166429C11E936596F80626B00CF963E`.
Initial source site configuration SHA-256
`3C3B75D04FFC36B43D30B2641FCE57C9B207D8BE81B8FD4CE318615A20AD4C8C`.
At intake the only Java process was a Gradle daemon; no Minecraft process ran.

Route: extend the existing provider and site authority with a pinned legacy
ground-vehicle mixin. Keep native selection, deployment animation, tier,
fire control, power, ammunition and reservations. Tor has eight native launch
slots; Pantsir has twelve, plus a separate native gun route. Patriot uses
`TileEntityWarTechMachine.engageTarget`, already intercepted by the block mixin.
Bytecode receipts are under the ignored `.gradle/layered-air-defense` directory.

Initial focused full-pack `RcSiteConfigTest` plus `reobfJar`: PASS (Java 8,
Gradle exit 0). Further native and regression validation is in progress.
