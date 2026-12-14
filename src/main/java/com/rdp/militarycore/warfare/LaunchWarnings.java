package com.rdp.militarycore.warfare;

import net.minecraft.entity.Entity;
import net.minecraft.world.WorldServer;

/** Keeps optional aircraft classes out of the core runtime's field signatures. */
public interface LaunchWarnings {
    void launched(Entity actor);
    void tick(WorldServer world);
    void unload(WorldServer world);
    LaunchWarnings NONE = new LaunchWarnings() {
        public void launched(Entity actor) {}
        public void tick(WorldServer world) {}
        public void unload(WorldServer world) {}
    };
}
