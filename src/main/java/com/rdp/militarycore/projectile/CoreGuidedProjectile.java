package com.rdp.militarycore.projectile;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.faction.FactionIds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import java.util.UUID;

public final class CoreGuidedProjectile extends EntityThrowable {
    private static final String TARGET_UUID_MOST_KEY = "RdpTargetUuidMost";
    private static final String TARGET_UUID_LEAST_KEY = "RdpTargetUuidLeast";
    private static final String OWNER_UUID_MOST_KEY = "RdpOwnerUuidMost";
    private static final String OWNER_UUID_LEAST_KEY = "RdpOwnerUuidLeast";
    private static final String FACTION_KEY = "RdpOwnerFaction";

    private UUID targetUuid;
    private UUID ownerUuid;
    private String ownerFactionId;

    public CoreGuidedProjectile(World world) {
        super(world);
        setSize(0.35F, 0.35F);
    }

    public CoreGuidedProjectile(World world, EntityLivingBase thrower, EntityLivingBase target,
                                String ownerFactionId) {
        super(world, thrower);
        setSize(0.35F, 0.35F);
        if (target == null) {
            throw new IllegalArgumentException("A guided projectile requires a target.");
        }
        if (thrower == null) {
            throw new IllegalArgumentException("A guided projectile requires an owner.");
        }
        this.ownerUuid = thrower.getUniqueID();
        this.targetUuid = target.getUniqueID();
        this.ownerFactionId = FactionIds.requireValid(ownerFactionId);

        setPosition(thrower.posX, thrower.posY + thrower.height * 0.5D, thrower.posZ);
        Vec3d targetPoint = targetPoint(target);
        Vec3d displacement = targetPoint.subtract(posX, posY, posZ);
        Vec3d initialMotion = ProjectileGuidancePolicy.steer(new Vec3d(0.0D, 0.0D, 0.0D),
                displacement, ProjectileGuidancePolicy.PROJECTILE_SPEED, 1.0D);
        motionX = initialMotion.x;
        motionY = initialMotion.y;
        motionZ = initialMotion.z;
    }

    @Override
    public void onUpdate() {
        if (world.isRemote) {
            super.onUpdate();
            return;
        }
        if (ticksExisted >= ProjectileGuidancePolicy.MAX_LIFETIME_TICKS) {
            setDead();
            return;
        }

        EntityLivingBase target = resolveTarget();
        if (!isValidTarget(target)) {
            setDead();
            return;
        }

        Vec3d displacement = targetPoint(target).subtract(posX, posY, posZ);
        Vec3d guidedMotion = ProjectileGuidancePolicy.steer(
                new Vec3d(motionX, motionY, motionZ), displacement,
                ProjectileGuidancePolicy.PROJECTILE_SPEED,
                ProjectileGuidancePolicy.STEERING_FACTOR);
        motionX = guidedMotion.x;
        motionY = guidedMotion.y;
        motionZ = guidedMotion.z;
        super.onUpdate();
    }

    @Override
    protected float getGravityVelocity() {
        return 0.0F;
    }

    @Override
    protected void onImpact(RayTraceResult result) {
        if (world.isRemote) {
            setDead();
            return;
        }
        try {
            if (result.entityHit instanceof EntityLivingBase) {
                EntityLivingBase hit = (EntityLivingBase) result.entityHit;
                EntityLivingBase expectedTarget = resolveTarget();
                if (expectedTarget != null && expectedTarget == hit && canApplyImpact(hit)) {
                    Entity owner = resolveOwner();
                    hit.attackEntityFrom(DamageSource.causeThrownDamage(this,
                            owner == null ? this : owner),
                            ProjectileGuidancePolicy.IMPACT_DAMAGE);
                }
            }
        } finally {
            setDead();
        }
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound compound) {
        super.writeEntityToNBT(compound);
        writeUuid(compound, TARGET_UUID_MOST_KEY, TARGET_UUID_LEAST_KEY, targetUuid);
        writeUuid(compound, OWNER_UUID_MOST_KEY, OWNER_UUID_LEAST_KEY, ownerUuid);
        if (ownerFactionId != null) {
            compound.setString(FACTION_KEY, ownerFactionId);
        }
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound compound) {
        super.readEntityFromNBT(compound);
        targetUuid = readUuid(compound, TARGET_UUID_MOST_KEY, TARGET_UUID_LEAST_KEY);
        ownerUuid = readUuid(compound, OWNER_UUID_MOST_KEY, OWNER_UUID_LEAST_KEY);
        if (compound.hasKey(FACTION_KEY, 8)) {
            ownerFactionId = FactionIds.requireValid(compound.getString(FACTION_KEY));
        }
    }

    static void writeUuid(NBTTagCompound compound, String mostKey, String leastKey, UUID uuid) {
        if (uuid != null) {
            compound.setLong(mostKey, uuid.getMostSignificantBits());
            compound.setLong(leastKey, uuid.getLeastSignificantBits());
        }
    }

    static UUID readUuid(NBTTagCompound compound, String mostKey, String leastKey) {
        if (!compound.hasKey(mostKey, 4) || !compound.hasKey(leastKey, 4)) {
            return null;
        }
        return new UUID(compound.getLong(mostKey), compound.getLong(leastKey));
    }

    private EntityLivingBase resolveTarget() {
        if (targetUuid == null || !(world instanceof WorldServer)) {
            return null;
        }
        Entity target = ((WorldServer) world).getEntityFromUuid(targetUuid);
        return target instanceof EntityLivingBase ? (EntityLivingBase) target : null;
    }

    private Entity resolveOwner() {
        if (ownerUuid != null && world instanceof WorldServer) {
            Entity owner = ((WorldServer) world).getEntityFromUuid(ownerUuid);
            if (owner != null && owner.world == world && owner.isEntityAlive()) {
                return owner;
            }
        }
        EntityLivingBase thrower = getThrower();
        return thrower != null && thrower.world == world && thrower.isEntityAlive() ? thrower : null;
    }

    private boolean isValidTarget(EntityLivingBase target) {
        if (target == null || FactionCore.INSTANCE == null || ownerFactionId == null) {
            return false;
        }
        ResourceLocation targetFaction = FactionCore.INSTANCE.getEntityFaction(target);
        return ProjectileGuidancePolicy.isValidTarget(target.world == world, target.isEntityAlive(),
                target instanceof EntityPlayer, targetFaction != null
                        && FactionCore.INSTANCE.areHostile(ownerFactionId, targetFaction.toString()),
                getDistanceSq(target));
    }

    private boolean canApplyImpact(EntityLivingBase target) {
        if (FactionCore.INSTANCE == null || ownerFactionId == null) {
            return false;
        }
        ResourceLocation targetFaction = FactionCore.INSTANCE.getEntityFaction(target);
        return ProjectileGuidancePolicy.isImpactAllowed(target.world == world, target.isEntityAlive(),
                target instanceof EntityPlayer, targetUuid.equals(target.getUniqueID()),
                targetFaction != null && FactionCore.INSTANCE.areHostile(ownerFactionId,
                        targetFaction.toString()), getDistanceSq(target));
    }

    private Vec3d targetPoint(EntityLivingBase target) {
        return new Vec3d(target.posX, target.posY + target.height * 0.5D, target.posZ);
    }
}
