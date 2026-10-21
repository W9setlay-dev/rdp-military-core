package com.rdp.militarycore.projectile;

import com.norwood.mcheli.flare.MCH_EntityFlare;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import techguns.entities.npcs.AttackHelicopter;

import java.util.Objects;

public final class TechgunsCountermeasureProjectile {
    public static final int LIFETIME_TICKS = 60;
    private static final float SIZE = 1.0F;

    private TechgunsCountermeasureProjectile() {
    }

    public static MCH_EntityFlare spawnFromHelicopter(AttackHelicopter aircraft, Vec3d launchMotion) {
        Objects.requireNonNull(aircraft, "aircraft");
        Objects.requireNonNull(launchMotion, "launchMotion");

        World sourceWorld = aircraft.world;
        if (!ProjectileSpawnPolicy.isAllowed(sourceWorld instanceof WorldServer, sourceWorld.isRemote)) {
            throw new IllegalStateException("Countermeasure projectiles may only be spawned by a server-side Techguns helicopter.");
        }
        if (!aircraft.isEntityAlive()) {
            throw new IllegalStateException("A destroyed Techguns helicopter cannot spawn a countermeasure projectile.");
        }

        WorldServer serverWorld = (WorldServer) sourceWorld;
        MCH_EntityFlare flare = new MCH_EntityFlare(
                serverWorld,
                aircraft.posX,
                aircraft.posY + aircraft.height * 0.5D,
                aircraft.posZ,
                launchMotion.x,
                launchMotion.y,
                launchMotion.z,
                SIZE,
                LIFETIME_TICKS);
        flare.setOwnerUUID(aircraft.getUniqueID());

        if (!serverWorld.spawnEntity(flare)) {
            throw new IllegalStateException("The server rejected the Techguns countermeasure projectile.");
        }
        return flare;
    }
}
