package com.rdp.militarycore.handler;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.claims.ClaimRegistry;
import com.rdp.militarycore.events.TamperDetonationEvent;
import com.rdp.militarycore.player.FactionPlayerCapability;
import com.rdp.militarycore.player.IFactionData;
import com.rdp.militarycore.simulation.SimulationData;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public final class TamperDetectionHandler {
    private static final int MIN_RADIUS = 5;
    private static final int MAX_RADIUS = 10;
    private static final int MIN_DAMAGE = 30;
    private static final int MAX_DAMAGE = 50;
    private static final long RETRIGGER_COOLDOWN_TICKS = 100L;

    private final FactionCore core;
    private final Map<TamperKey, Long> cooldowns = new HashMap<TamperKey, Long>();

    public TamperDetectionHandler(FactionCore core) {
        this.core = Objects.requireNonNull(core, "core");
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        handleBlockInteraction(event, event.getPos());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        handleBlockInteraction(event, event.getPos());
    }

    public void detonateForVehicle(EntityPlayer player, Entity vehicle, String ownerFactionId) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(vehicle, "vehicle");
        if (!(vehicle.world instanceof WorldServer) || vehicle.world.isRemote
                || player.world != vehicle.world) {
            return;
        }
        WorldServer world = (WorldServer) vehicle.world;
        Vec3d position = new Vec3d(vehicle.posX, vehicle.posY + vehicle.height * 0.5D,
                vehicle.posZ);
        if (!beginDetonation(world, TamperKey.forEntity(world, player, vehicle.getUniqueID()))) {
            return;
        }
        detonate(world, player, ownerFactionId, null, vehicle.getUniqueID(), position);
    }

    public synchronized void clearCooldowns() {
        cooldowns.clear();
    }

    private void handleBlockInteraction(PlayerInteractEvent event, BlockPos position) {
        if (event.isCanceled() || event.getWorld().isRemote
                || !(event.getWorld() instanceof WorldServer)) {
            return;
        }
        EntityPlayer player = event.getEntityPlayer();
        WorldServer world = (WorldServer) event.getWorld();
        if (core.getSimulation() != null && ClaimRegistry.get(world)
                .getBlockOwner(world.provider.getDimension(), position) == null) {
            SimulationData data = core.getSimulation().data();
            SimulationData.Site site = data.findSite(world.provider.getDimension(), position);
            if (site != null) {
                String faction = FactionPlayerCapability.get(player).getFactionId();
                boolean operating = data.canUseSite(site.id);
                if (!player.canUseCommand(4, "faction") && (!operating || !site.owner.equals(faction))) {
                    event.setCanceled(true);
                    player.sendStatusMessage(new TextComponentString(operating ? "Site access denied by " + site.owner
                            : "Site access suspended while the facility or its owner is inactive"), true);
                }
                return;
            }
        }
        String ownerFactionId = factionId(core.getFactionAt(world, position));
        if (ownerFactionId == null) {
            return;
        }
        String actorFactionId = FactionPlayerCapability.get(player).getFactionId();
        if (isFactionAuthorized(actorFactionId, ownerFactionId)) {
            return;
        }

        event.setCanceled(true);
        if (beginDetonation(world, TamperKey.forBlock(world, player, position))) {
            Vec3d center = new Vec3d(position.getX() + 0.5D, position.getY() + 0.5D,
                    position.getZ() + 0.5D);
            detonate(world, player, ownerFactionId, position, null, center);
        }
    }

    private boolean isFactionAuthorized(String actorFactionId, String ownerFactionId) {
        if (actorFactionId == null || actorFactionId.trim().isEmpty()) {
            return false;
        }
        return ClaimAccessPolicy.isAuthorized(actorFactionId, ownerFactionId,
                core.getRelation(actorFactionId, ownerFactionId));
    }

    private synchronized boolean beginDetonation(WorldServer world, TamperKey key) {
        long now = world.getTotalWorldTime();
        Long nextAllowed = cooldowns.get(key);
        if (nextAllowed != null && now < nextAllowed.longValue()) {
            return false;
        }
        cooldowns.put(key, now + RETRIGGER_COOLDOWN_TICKS);
        if (cooldowns.size() > 4096) {
            Iterator<Map.Entry<TamperKey, Long>> iterator = cooldowns.entrySet().iterator();
            while (iterator.hasNext()) {
                if (iterator.next().getValue().longValue() <= now) {
                    iterator.remove();
                }
            }
        }
        return true;
    }

    private void detonate(WorldServer world, EntityPlayer actor, String ownerFactionId,
                          BlockPos targetBlock, UUID targetEntityId, Vec3d position) {
        float radius = MIN_RADIUS + world.rand.nextInt(MAX_RADIUS - MIN_RADIUS + 1);
        float damage = MIN_DAMAGE + world.rand.nextInt(MAX_DAMAGE - MIN_DAMAGE + 1);
        DamageSource source = new DamageSource("rdp_tamper").setExplosion();
        AxisAlignedBB bounds = new AxisAlignedBB(position.x - radius, position.y - radius,
                position.z - radius, position.x + radius, position.y + radius,
                position.z + radius);
        List<Entity> affected = new ArrayList<Entity>(
                world.getEntitiesWithinAABB(Entity.class, bounds));
        double radiusSquared = radius * radius;
        for (Entity entity : affected) {
            if (!entity.isDead && entity.getDistanceSq(position.x, position.y, position.z)
                    <= radiusSquared) {
                entity.attackEntityFrom(source, damage);
            }
        }
        BlockPos soundPosition = new BlockPos(position);
        world.playSound(null, soundPosition, SoundEvents.ENTITY_GENERIC_EXPLODE,
                SoundCategory.BLOCKS, 1.0F, 1.0F);

        IFactionData actorData = FactionPlayerCapability.get(actor);
        String actorFactionId = actorData.getFactionId();
        int dimension = world.provider.getDimension();
        if (targetBlock != null) {
            core.getEventBus().post(TamperDetonationEvent.forBlock(actor.getUniqueID(),
                    actorFactionId, ownerFactionId, dimension, targetBlock, position,
                    radius, damage));
        } else {
            core.getEventBus().post(TamperDetonationEvent.forEntity(actor.getUniqueID(),
                    actorFactionId, ownerFactionId, dimension, targetEntityId, position,
                    radius, damage));
        }
        actor.sendStatusMessage(new TextComponentString("Unauthorized interaction. Your reputation with "
                + ownerFactionId + " is " + actorData.getReputation(ownerFactionId) + "."), true);
    }

    private static String factionId(net.minecraft.util.ResourceLocation id) {
        return id == null ? null : id.toString();
    }

    private static final class TamperKey {
        private final int dimension;
        private final UUID playerId;
        private final BlockPos block;
        private final UUID entityId;

        private TamperKey(int dimension, UUID playerId, BlockPos block, UUID entityId) {
            this.dimension = dimension;
            this.playerId = playerId;
            this.block = block == null ? null : block.toImmutable();
            this.entityId = entityId;
        }

        private static TamperKey forBlock(WorldServer world, EntityPlayer player, BlockPos block) {
            return new TamperKey(world.provider.getDimension(), player.getUniqueID(), block, null);
        }

        private static TamperKey forEntity(WorldServer world, EntityPlayer player, UUID entityId) {
            return new TamperKey(world.provider.getDimension(), player.getUniqueID(), null, entityId);
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof TamperKey)) {
                return false;
            }
            TamperKey key = (TamperKey) other;
            return dimension == key.dimension && playerId.equals(key.playerId)
                    && Objects.equals(block, key.block) && Objects.equals(entityId, key.entityId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(dimension, playerId, block, entityId);
        }
    }
}
