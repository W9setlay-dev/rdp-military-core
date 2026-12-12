package com.rdp.militarycore.projectile;

import com.rdp.militarycore.util.Vec3dCompat;
import com.norwood.mcheli.flare.MCH_EntityFlare;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import techguns.entities.npcs.AttackHelicopter;

import java.util.Objects;

public final class TechgunsCountermeasureProjectile {
    public static final int LIFETIME_TICKS = 60;
    private static final String NEXT_RELEASE = "RdpTechgunsFlareCooldown";
    private static final int RELEASE_COOLDOWN_TICKS = 100;
    private static final float SIZE = 1.0F;

    private TechgunsCountermeasureProjectile() {
    }

    public static boolean tryRelease(AttackHelicopter aircraft) {
        if (!(aircraft.world instanceof WorldServer) || !aircraft.isEntityAlive()) return false;
        long now = aircraft.world.getTotalWorldTime();
        if (now < aircraft.getEntityData().getLong(NEXT_RELEASE)) return false;
        Vec3d look = aircraft.getLookVec();
        Vec3d motion = new Vec3d(aircraft.motionX * 0.5D - Vec3dCompat.x(look) * 0.2D,
                Math.max(0.25D, aircraft.motionY * 0.5D),
                aircraft.motionZ * 0.5D - Vec3dCompat.z(look) * 0.2D);
        if (spawnFromHelicopter(aircraft, motion) == null) return false;
        aircraft.getEntityData().setLong(NEXT_RELEASE, now + RELEASE_COOLDOWN_TICKS);
        return true;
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
                Vec3dCompat.x(launchMotion),
                Vec3dCompat.y(launchMotion),
                Vec3dCompat.z(launchMotion),
                SIZE,
                LIFETIME_TICKS);
        flare.setOwnerUUID(aircraft.getUniqueID());

        if (!serverWorld.spawnEntity(flare)) {
            return null;
        }
        return flare;
    }
}
