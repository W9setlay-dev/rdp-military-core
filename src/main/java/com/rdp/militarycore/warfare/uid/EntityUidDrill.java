package com.rdp.militarycore.warfare.uid;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.simulation.SimulationData;
import net.minecraft.entity.Entity;
import net.minecraft.entity.MoverType;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.*;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.world.*;
import java.util.*;

/** Physical expendable burrower. Ledger identity authorizes every move and effect. */
public final class EntityUidDrill extends Entity {
    private static final DataParameter<Integer> FUSE = EntityDataManager.createKey(EntityUidDrill.class, DataSerializers.VARINT);
    private UUID operation;
    private List<BlockPos> route = Collections.emptyList();
    private BlockPos plannedGoal;
    private int routeCursor, health = 6;
    public EntityUidDrill(World world) { super(world); setSize(.55f, .55f); setNoGravity(true); }
    public void bind(UUID id) { operation = id; setUniqueId(id); }
    public UUID operationId() { return operation; }
    public int fuse() { return dataManager.get(FUSE); }
    @Override protected void entityInit() { dataManager.register(FUSE, -1); }
    @Override public boolean canBeCollidedWith() { return !isDead; }
    @Override public boolean canBeAttackedWithItem() { return true; }
    @Override public boolean attackEntityFrom(DamageSource source, float amount) {
        if (world.isRemote || isEntityInvulnerable(source) || amount <= 0 || !Float.isFinite(amount)) return false;
        int previousHealth = health;
        health -= Math.max(1, (int)Math.ceil(amount));
        if (health <= 0) {
            if (operation != null && world instanceof WorldServer) {
                try {
                    UidLedger ledger = UidLedger.get((WorldServer)world); NBTTagCompound op = ledger.operation(operation);
                    if (op != null && UidLedger.holds(op) && !UidLedger.State.RECONCILE_NEEDED.name().equals(op.getString("State"))) {
                        ledger.state(operation, UidLedger.State.FAILED, "physical drill destroyed; charge disarmed"); UidLedger.flush((WorldServer)world);
                    }
                } catch (com.rdp.militarycore.persistence.ValidatedSavedData.Unavailable invalid) {
                    health = previousHealth; return false;
                }
            }
            setDead();
        }
        return true;
    }
    @Override public void onUpdate() {
        super.onUpdate();
        if (world.isRemote) { rotationYaw += fuse() >= 0 ? 25 : 12; return; }
        if (!(world instanceof WorldServer)) { setDead(); return; }
        WorldServer server = (WorldServer)world; FactionCore core = FactionCore.INSTANCE;
        UidRuntime uid = core == null ? null : core.uid();
        if (uid == null || !uid.ready(server)) return;
        try { tickDrill(server, core, uid); }
        catch (com.rdp.militarycore.persistence.ValidatedSavedData.Unavailable invalid) { /* Preserve entity, timers and unknown stock. */ }
    }
    private void tickDrill(WorldServer world, FactionCore core, UidRuntime uid) {
        UidLedger ledger = UidLedger.get(world); NBTTagCompound op = operation == null ? null : ledger.operation(operation);
        if (op == null || !getUniqueID().equals(operation) || op.getInteger("Dimension") != dimension || !UidLedger.holds(op)) { setDead(); return; }
        UidLedger.State state = UidLedger.State.valueOf(op.getString("State"));
        if (state == UidLedger.State.RESERVED || state == UidLedger.State.DETONATING || state == UidLedger.State.RECONCILE_NEEDED) return;
        op.setLong("Position", getPosition().toLong()); ledger.update(op);
        SimulationData.Site site = core.getSimulation().data().getSite(op.getUniqueId("Site"));
        NBTTagCompound sensor = ledger.sensor(op.getUniqueId("Sensor"));
        if (site == null || !site.owner.equals(op.getString("Owner")) || sensor == null) { cancel(world, ledger, "site authority changed"); return; }
        String hold = uid.hold(world, sensor);
        if (hold != null) {
            if (hold.contains("unloaded")) return;
            cancel(world, ledger, hold); return;
        }
        Entity target = world.getEntityFromUuid(op.getUniqueId("Target"));
        if (target != null && !uid.eligible(world, site, target)) { cancel(world, ledger, "target authorization changed"); return; }
        long age = UidRuntime.now(world) - op.getLong("ContactAt");
        if (age < 0 || age > uid.policy().contactLifetime) { cancel(world, ledger, "seismic contact expired"); return; }
        if (target == null || !target.isAddedToWorld()) return;
        BlockPos goal = BlockPos.fromLong(op.getLong("Goal"));
        if (!world.isAreaLoaded(getPosition().add(-1, -1, -1), getPosition().add(1, 1, 1), false)) return;
        if (state == UidLedger.State.ARMED) {
            int remaining = op.getInteger("Fuse"); dataManager.set(FUSE, remaining);
            if (remaining == 0) {
                ledger.state(operation, UidLedger.State.DETONATING, "intent persisted before HBM native charge"); UidLedger.flush(world);
                try {
                    if (!HbmUidCharge.explode(world, this)) { ledger.state(operation, UidLedger.State.RECONCILE_NEEDED, "HBM charge outcome unavailable"); UidLedger.flush(world); return; }
                    for (Entity entity : world.getEntitiesWithinAABB(Entity.class, getEntityBoundingBox().grow(3),
                            candidate -> candidate != this && candidate.isEntityAlive())) {
                        double distance = getDistance(entity);
                        if (distance < 3 && uid.eligible(world, site, entity) && world.rayTraceBlocks(getPositionVector(),
                                entity.getPositionVector().add(0, entity.height * .5, 0), false, true, false) == null)
                            entity.attackEntityFrom(new EntityDamageSource("uid", this).setExplosion(), (float)(6 * (1 - distance / 3)));
                    }
                    ledger.state(operation, UidLedger.State.DETONATED, "HBM native mining charge and attributed interception complete");
                } catch (RuntimeException | LinkageError failure) {
                    ledger.state(operation, UidLedger.State.RECONCILE_NEEDED, "native effect interrupted; no replay");
                    org.apache.logging.log4j.LogManager.getLogger("rdp_military_uid").error("UID charge requires reconciliation", failure);
                }
                UidLedger.flush(world); setDead(); return;
            }
            op.setInteger("Fuse", remaining - 1); ledger.update(op);
            if (remaining % 5 == 0) { world.spawnParticle(EnumParticleTypes.FLAME, posX, posY + .5, posZ, 2, .1, .1, .1, 0);
                world.playSound(null, posX, posY, posZ, net.minecraft.init.SoundEvents.BLOCK_NOTE_HAT, SoundCategory.BLOCKS, .5f, 1.5f); }
            return;
        }
        if (op.getInteger("Travel") == 0) { cancel(world, ledger, "maximum loaded travel time expired"); return; }
        op.setInteger("Travel", op.getInteger("Travel") - 1); ledger.update(op);
        double distance = getDistanceSqToCenter(goal);
        boolean opening = UidTerrain.passable(world, getPosition()) && (world.getBlockState(getPosition()).getMaterial().isLiquid()
                || world.isAirBlock(getPosition().up()) && world.isAirBlock(getPosition().offset(EnumFacing.NORTH)));
        if (distance <= 9 || distance <= 36 && opening) {
            ledger.state(operation, UidLedger.State.ARMED, "intrusion opening reached; visible timed fuse"); UidLedger.flush(world);
            dataManager.set(FUSE, op.getInteger("Fuse")); return;
        }
        if (!goal.equals(plannedGoal) || routeCursor >= route.size() || ticksExisted % 20 == 0) {
            route = UidRoute.find(world, getPosition(), goal); routeCursor = 0; plannedGoal = goal;
            if (route.isEmpty()) return; // Bounded hold; travel expiry eventually disarms.
        }
        BlockPos next = route.get(routeCursor);
        if (!world.isBlockLoaded(next, false)) return;
        if (!UidTerrain.passable(world, next)) {
            if (ticksExisted % 5 != 0) return;
            if (!UidTerrain.permits(world, next) || !UidTerrain.eventPermits(world, next) || !world.destroyBlock(next, false)) {
                route = Collections.emptyList(); return;
            }
        }
        Vec3d destination = new Vec3d(next).add(.5, .25, .5), delta = destination.subtract(getPositionVector());
        if (delta.lengthSquared() < .02) { routeCursor++; return; }
        Vec3d step = delta.scale(Math.min(.2 / Math.sqrt(delta.lengthSquared()), 1));
        move(MoverType.SELF, step.x, step.y, step.z); rotationYaw += 20;
        if (ticksExisted % 5 == 0) world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, posX, posY, posZ, 2, .1, .1, .1, 0);
    }
    private void cancel(WorldServer world, UidLedger ledger, String reason) {
        ledger.state(operation, UidLedger.State.CANCELLED, reason); UidLedger.flush(world); setDead();
    }
    @Override protected void readEntityFromNBT(NBTTagCompound tag) {
        if (!tag.hasUniqueId("Operation") || !tag.hasKey("Health", 3) || tag.getInteger("Health") < 1 || tag.getInteger("Health") > 6) { setDead(); return; }
        operation = tag.getUniqueId("Operation"); health = tag.getInteger("Health");
    }
    @Override protected void writeEntityToNBT(NBTTagCompound tag) {
        if (operation != null) tag.setUniqueId("Operation", operation); tag.setInteger("Health", health);
    }
}
