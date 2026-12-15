package com.rdp.militarycore.integration;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.projectile.CoreGuidedProjectile;
import com.rdp.militarycore.warfare.ProjectileTrack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import java.lang.reflect.*;
import java.util.*;

/** Explicit provider families. A class name containing "bullet" never grants a tracking capability. */
public final class TrackedProjectile {
    public final ProjectileTrack.Weapon weapon;
    public final Entity shooter;
    public final String faction;
    public final boolean playerOwned;
    private TrackedProjectile(ProjectileTrack.Weapon weapon, Entity shooter, String faction, boolean playerOwned) {
        this.weapon = weapon; this.shooter = shooter; this.faction = faction; this.playerOwned = playerOwned;
    }
    public static ProjectileTrack.Weapon weapon(Class<?> type) {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            String name = current.getName();
            if (name.equals("com.rdp.militarycore.projectile.CoreGuidedProjectile")) return ProjectileTrack.Weapon.MISSILE;
            if (name.equals("com.wartec.wartecmod.port.entity.EntityWarTechArtilleryProjectile")
                    || name.equals("com.hbm.entity.projectile.EntityArtilleryShell")) return ProjectileTrack.Weapon.SHELL;
            if (name.equals("com.wartec.wartecmod.port.entity.EntityWarTechMissile") || name.equals("com.wartec.wartecmod.port.entity.EntityStrategicMissile")) {
                String concrete = type.getName();
                return concrete.endsWith("$GeranMissile") || concrete.endsWith("$Geran5Missile")
                        ? ProjectileTrack.Weapon.ATTACK_DRONE : ProjectileTrack.Weapon.MISSILE;
            }
            if (name.equals("com.hbm.entity.missile.EntityMissileBaseNT")) return ProjectileTrack.Weapon.MISSILE;
            if (name.equals("com.hbm.entity.projectile.EntityRocket") || name.equals("techguns.entities.projectiles.RocketProjectile")
                    || name.equals("com.norwood.mcheli.weapon.MCH_EntityRocket")) return ProjectileTrack.Weapon.ROCKET;
            if (Arrays.asList("com.norwood.mcheli.weapon.MCH_EntityAAMissile", "com.norwood.mcheli.weapon.MCH_EntityATMissile",
                    "com.norwood.mcheli.weapon.MCH_EntityASMissile", "com.norwood.mcheli.weapon.MCH_EntityARMissile",
                    "com.norwood.mcheli.weapon.MCH_EntityTvMissile").contains(name)) return ProjectileTrack.Weapon.MISSILE;
        }
        return null;
    }
    public static TrackedProjectile read(Entity entity) {
        ProjectileTrack.Weapon weapon = weapon(entity.getClass());
        if (weapon == null) return null;
        FactionCore core = FactionCore.INSTANCE;
        Entity shooter = null; String faction = null; boolean player = false;
        if (entity instanceof CoreGuidedProjectile) {
            shooter = ((CoreGuidedProjectile)entity).getLaunchOwner(); faction = ((CoreGuidedProjectile)entity).getOwnerFactionId();
            if (shooter == null) faction = null;
        } else {
            Object owner = call(entity, "getOwnerUuid");
            if (owner instanceof UUID) {
                // WarTech's owner UUID is a player identity, even when that player is offline.
                player = true; shooter = entity.world.getPlayerEntityByUUID((UUID)owner);
            }
            if (shooter == null && !player) {
                for (String field : Arrays.asList("shootingAircraft", "shootingEntity", "shooter")) {
                    Object value = field(entity, field);
                    if (value instanceof EntityPlayer) { shooter = (Entity)value; player = true; break; }
                    if (shooter == null && value instanceof Entity) shooter = (Entity)value;
                }
                Object thrower = call(entity, "getThrower");
                if (shooter == null && thrower instanceof Entity) shooter = (Entity)thrower;
                Object origin = call(entity, "getTelLaunchOrigin");
                Object launcherId = origin == null ? null : field(origin, "launcherId");
                if (shooter == null && launcherId instanceof Integer) shooter = entity.world.getEntityByID((Integer)launcherId);
            }
            Object team = call(entity, "getOwnerTeam");
            if (team instanceof String) faction = (String)team;
            if (faction == null) faction = HbmMissileDefense.originFaction(entity);
        }
        if (shooter != null && shooter.world != entity.world) shooter = null;
        if (shooter != null && net.minecraftforge.fml.common.Loader.isModLoaded("mcheli")) {
            Entity controller = McHeliVehicleProvider.combatController(shooter);
            if (controller instanceof EntityPlayer) { shooter = controller; player = true; }
        }
        player |= shooter instanceof EntityPlayer;
        if (faction == null && core != null && shooter != null) faction = SiteOperations.faction(core, shooter);
        if (faction != null && !faction.matches("rdp:[a-z][a-z0-9_]{0,47}")) faction = null;
        return new TrackedProjectile(weapon, shooter, faction, player);
    }
    public boolean hostile(String defender) {
        FactionCore core = FactionCore.INSTANCE;
        if (core == null || core.getSimulation() == null || !core.getSimulation().isLoaded()) return false;
        if (playerOwned) return shooter instanceof EntityPlayer && SiteCombat.hostile(core, core.getSimulation().data(), defender, shooter);
        return faction != null && !"rdp:civilian_settlements".equals(faction) && core.areHostile(defender, faction);
    }
    public com.rdp.militarycore.warfare.ThreatBoard.Iff iff(String defender) {
        if (hostile(defender)) return com.rdp.militarycore.warfare.ThreatBoard.Iff.HOSTILE;
        FactionCore core = FactionCore.INSTANCE;
        return faction != null && core != null && (defender.equals(faction)
                || core.getRelation(defender, faction) == com.rdp.militarycore.faction.FactionRelation.ALLIED)
                ? com.rdp.militarycore.warfare.ThreatBoard.Iff.FRIENDLY : com.rdp.militarycore.warfare.ThreatBoard.Iff.UNKNOWN;
    }
    private static Object call(Object value, String name) {
        try { return value.getClass().getMethod(name).invoke(value); }
        catch (ReflectiveOperationException | LinkageError unavailable) { return null; }
    }
    private static Object field(Object value, String name) {
        for (Class<?> type = value.getClass(); type != null && type != Entity.class; type = type.getSuperclass()) {
            try { Field field = type.getDeclaredField(name); field.setAccessible(true); return field.get(value); }
            catch (NoSuchFieldException missing) { /* Try the provider's superclass. */ }
            catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) { return null; }
        }
        return null;
    }
}
