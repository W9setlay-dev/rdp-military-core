package com.rdp.militarycore.projectile;

final class ProjectileSpawnPolicy {
    private ProjectileSpawnPolicy() {
    }

    static boolean isAllowed(boolean serverWorld, boolean remoteWorld) {
        return serverWorld && !remoteWorld;
    }
}
