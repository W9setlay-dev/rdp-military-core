package com.rdp.militarycore.warfare;

/** Session-local creation receipt. NBT restoration must never masquerade as a newly observed launch. */
public interface ProjectileSpawnState {
    void rdpRecordProjectileSpawn(long tick);
    long rdpProjectileSpawnTick();
}
