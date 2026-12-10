package com.rdp.militarycore.integration;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.ai.adapters.ProviderArchive;
import com.rdp.militarycore.events.ProjectileInterceptionEvent;
import com.rdp.militarycore.simulation.EventExecution;
import com.rdp.militarycore.simulation.SimulationData;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.event.world.ExplosionEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Authorizes HBMCE engagements while leaving launcher and projectile effects
 * with HBMCE.
 */
public final class HbmMissileDefense {
    public static final String LAUNCH_PAD = "com.hbm.tileentity.bomb.TileEntityLaunchPadBase";
    public static final String INTERCEPTOR = "com.hbm.entity.missile.EntityMissileAntiBallistic";
    public static final String BALLISTIC = "com.hbm.entity.missile.EntityMissileBaseNT";
    public static final String SHA256 = "43b0a3f71e58cca548d3ff1aa01faf45ad2eaa5477adfcaa9d161300b589266d";
    private static final ResourceLocation ROUND = new ResourceLocation("hbm", "missile_anti_ballistic");
    private static final ResourceLocation GENERIC_ROUND = new ResourceLocation("hbm", "missile_generic");
    private static final String GENERIC_MISSILE = "com.hbm.entity.missile.EntityMissileTier1$EntityMissileGeneric";
    private static final String ENGAGEMENT = "RdpHbmDefense";
    private static final String RESERVATION = "RdpHbmDefenseReservation";
    private static final String ORIGIN = "RdpHbmMissileOrigin";
    private static final String LETHAL_INTERCEPT = "RdpHbmLethalIntercept";
    private static final String ENGAGEMENT_REPORTED = "RdpHbmEngagementReported";
    private static final String RADAR = "com.hbm.tileentity.machine.TileEntityMachineRadarNT";
    private static final ThreadLocal<Entity> EXPLODING = new ThreadLocal<>();
    private static final Logger LOGGER = LogManager.getLogger("rdp-military-core-hbm-defense");

    private HbmMissileDefense() {
    }

    public static boolean verified() {
        return Archive.VERIFIED;
    }

    /** Native ammo and launch readiness for a loaded HBM pad in a registered faction site. */
    public static final class PadReadiness {
        public final UUID site;
        public final String faction;
        public final BlockPos position;
        public final int loadedRounds;
        public final boolean ready;

        private PadReadiness(SimulationData.Site site, BlockPos position, int loadedRounds, boolean ready) {
            this.site = site.id;
            this.faction = site.owner;
            this.position = position.toImmutable();
            this.loadedRounds = loadedRounds;
            this.ready = ready;
        }
    }

    /** Reads currently loaded ABM pads and applies the same site and radar checks as native launch. */
    public static List<PadReadiness> readPads(WorldServer world, SimulationData.Site site) {
        RegisteredSites sites = sites();
        if (!verified() || Archive.PAD == null || sites == null || world == null || site == null
                || site.bounds.dimension != world.provider.getDimension()
                || !RegisteredSites.loaded(world, site.bounds)) return Collections.emptyList();
        boolean siteReady = sites.permitsNativeMissileDefense(world, site) && hold(world, site) == null;
        List<PadReadiness> rows = new ArrayList<>();
        for (TileEntity tile : world.loadedTileEntityList) {
            if (tile.isInvalid() || !site.bounds.contains(tile.getPos()) || !Archive.PAD.isInstance(tile)) continue;
            try {
                net.minecraft.item.ItemStack stack = loadedRound(tile);
                if (!ROUND.equals(stack.getItem().getRegistryName())) continue;
                boolean ready = siteReady && Boolean.TRUE.equals(Archive.PAD.getMethod("canLaunch").invoke(tile));
                rows.add(new PadReadiness(site, tile.getPos(), stack.getCount(), ready));
            } catch (ReflectiveOperationException unavailable) {
                LOGGER.debug("Native ABM pad readiness unavailable at {}", tile.getPos(), unavailable);
            }
        }
        rows.sort(Comparator.comparing(row -> row.position));
        return Collections.unmodifiableList(rows);
    }

    static String hold(WorldServer world, SimulationData.Site site) {
        if (!verified())
            return "pinned HBMCE provider unavailable";
        if (world == null || !RegisteredSites.loaded(world, site.bounds))
            return "site unavailable in loaded world";
        if (!StationedDefenseCrew.authorizes(world, site, null)) return "HOLD: live stationed crew required";
        boolean radar = false;
        boolean launcher = false;
        for (TileEntity tile : world.loadedTileEntityList) {
            if (tile.isInvalid() || !site.bounds.contains(tile.getPos()))
                continue;
            try {
                if (!radar && RADAR.equals(tile.getClass().getName())) {
                    Class<?> type = tile.getClass();
                    radar = type.getField("scanMissiles").getBoolean(tile)
                            && !type.getField("jammed").getBoolean(tile)
                            && type.getField("power").getLong(tile) >= type.getField("consumption").getInt(null);
                }
                if (!launcher) {
                    assert Archive.PAD != null;
                    if (Archive.PAD.isInstance(tile) && hasInterceptor(tile)) {
                        launcher = Boolean.TRUE.equals(Archive.PAD.getMethod("canLaunch").invoke(tile));
                    }
                }
            } catch (ReflectiveOperationException unavailable) {
                return "pinned HBMCE readiness unavailable";
            }
            if (radar && launcher && Archive.BALLISTIC != null)
                return null;
        }
        return "operational HBMCE radar or loaded ABM pad unavailable";
    }

    public static boolean permitsLaunch(TileEntity pad, Entity target) {
        if (!(pad.getWorld() instanceof WorldServer) || !verified())
            return true;
        RegisteredSites sites = sites();
        if (sites == null)
            return true;
        WorldServer world = (WorldServer) pad.getWorld();
        SimulationData.Site site = sites.nativeMissileSite(world, pad.getPos());
        if (site == null || !hasInterceptor(pad))
            return true;
        return targetAllowed(world, sites, site, target) && hold(world, site) == null
                && !hasActiveInterceptor(world, target, site.owner)
                && !WarTechProvider.hasDefenseReservation(target) && !McHeliInterceptorCombat.reserved(target);
    }

    public static void recordLaunch(TileEntity pad, Entity missile) {
        if (!(pad.getWorld() instanceof WorldServer) || !verified())
            return;
        RegisteredSites sites = sites();
        if (sites == null)
            return;
        SimulationData.Site site = sites.nativeMissileSite((WorldServer) pad.getWorld(), pad.getPos());
        if (site == null)
            return;
        if (interceptor(missile)) {
            Entity target = tracking(missile);
            NBTTagCompound engagement = new NBTTagCompound();
            engagement.setLong("Pad", pad.getPos().toLong());
            engagement.setUniqueId("Site", site.id);
            engagement.setString("Faction", site.owner);
            if (target != null) {
                engagement.setUniqueId("Target", target.getUniqueID());
                NBTTagCompound reservation = new NBTTagCompound();
                reservation.setUniqueId("Interceptor", missile.getUniqueID());
                reservation.setString("Faction", site.owner);
                target.getEntityData().setTag(RESERVATION, reservation);
            }
            missile.getEntityData().setTag(ENGAGEMENT, engagement);
        } else if (isBallistic(missile)) {
            recordOrigin(missile, site.owner);
        }
    }

    public static void recordOrigin(Entity missile, String owner) {
        missile.getEntityData().setString(ORIGIN, owner);
    }

    static boolean hasActiveInterceptor(WorldServer world, Entity target, String faction) {
        if (!isBallistic(target)) return false;
        NBTTagCompound reservation = target.getEntityData().getCompoundTag(RESERVATION);
        if (reservation.getString("Faction").isEmpty() || !reservation.hasUniqueId("Interceptor")) return false;
        Entity interceptor = world.getEntityFromUuid(reservation.getUniqueId("Interceptor"));
        return interceptor != null && !interceptor.isDead && authorizedTarget(interceptor) == target;
    }

    static String originFaction(Entity missile) {
        if (!isBallistic(missile)) return null;
        String owner = missile.getEntityData().getString(ORIGIN);
        return owner.isEmpty() ? null : owner;
    }

    static EntityLivingBase thrower(Entity missile) {
        if (!isBallistic(missile)) return null;
        try {
            return (EntityLivingBase) Archive.BALLISTIC.getMethod("getThrower").invoke(missile);
        } catch (ReflectiveOperationException unavailable) {
            return null;
        }
    }

    public static boolean managed(Entity missile) {
        return missile.getEntityData().hasKey(ENGAGEMENT, 10);
    }

    public static Entity beginExplosion(Entity interceptor) {
        Entity previous = EXPLODING.get();
        if (managed(interceptor))
            EXPLODING.set(interceptor);
        return previous;
    }

    public static void endExplosion(Entity previous) {
        if (previous == null)
            EXPLODING.remove();
        else
            EXPLODING.set(previous);
    }

    public static void observeInterception(Entity interceptor, Entity target) {
        if (target == null || !(interceptor.world instanceof WorldServer) || !managed(interceptor)
                || !isBallistic(target) || FactionCore.INSTANCE == null
                || FactionCore.INSTANCE.getEventScheduler() == null) return;
        try {
            if (Archive.BALLISTIC.getField("health").getInt(target) > 0
                    || target.getEntityData().getBoolean("RdpHbmIntercepted")) return;
            target.getEntityData().setBoolean("RdpHbmIntercepted", true);
            FactionCore.INSTANCE.getEventScheduler().observeHbmInterception((WorldServer) interceptor.world,
                    interceptor.getEntityData().getCompoundTag(ENGAGEMENT).getString("Faction"), target);
        } catch (ReflectiveOperationException unavailable) {
            // A provider without the pinned health observation cannot report a verified interception.
        }
    }

    /** Saves the managed interceptor responsible for reducing its assigned ballistic target to zero health. */
    public static void recordLethalDamage(Entity interceptor, Entity target, int before, int after) {
        if (!(interceptor.world instanceof WorldServer) || interceptor.world != target.world
                || before <= 0 || after > 0 || !managed(interceptor)) return;
        NBTTagCompound engagement = interceptor.getEntityData().getCompoundTag(ENGAGEMENT);
        if (!engagement.hasUniqueId("Target") || !target.getUniqueID().equals(engagement.getUniqueId("Target"))) return;
        NBTTagCompound cause = new NBTTagCompound();
        cause.setUniqueId("Interceptor", interceptor.getUniqueID());
        cause.setString("Faction", engagement.getString("Faction"));
        UUID execution = executionId(interceptor.getEntityData());
        if (execution != null) cause.setUniqueId("Execution", execution);
        target.getEntityData().setTag(LETHAL_INTERCEPT, cause);
    }

    /** Reports the first authorized guidance tick for this native engagement. */
    public static void observeEngagement(Entity interceptor, Entity target) {
        if (!(interceptor.world instanceof WorldServer) || target.world != interceptor.world
                || FactionCore.INSTANCE == null || !managed(interceptor)) return;
        NBTTagCompound data = interceptor.getEntityData();
        if (data.getBoolean(ENGAGEMENT_REPORTED)) return;
        data.setBoolean(ENGAGEMENT_REPORTED, true);
        publish(new ProjectileInterceptionEvent(ProjectileInterceptionEvent.Outcome.ENGAGED, "hbm",
                data.getCompoundTag(ENGAGEMENT).getString("Faction"), interceptor.world.provider.getDimension(),
                interceptor.getUniqueID(), target.getUniqueID(), executionId(data), executionId(target.getEntityData())));
    }

    /** Publishes a destruction receipt only after the native target has died. */
    public static void observeDestruction(Entity target) {
        if (!(target.world instanceof WorldServer) || FactionCore.INSTANCE == null || !target.isDead) return;
        ProjectileInterceptionEvent receipt = consumeDestruction(target.getEntityData(), target.getUniqueID(),
                target.world.provider.getDimension());
        if (receipt != null) publish(receipt);
    }

    /** Linked interceptions may destroy the assigned projectile without emitting a secondary payload. */
    public static boolean suppressLinkedInterceptorEffects(Entity interceptor, Entity target) {
        if (target == null || interceptor.world != target.world || !StructureCombat.isLinkedImpact(target)
                || !managed(interceptor)) return false;
        NBTTagCompound engagement = interceptor.getEntityData().getCompoundTag(ENGAGEMENT);
        return engagement.hasUniqueId("Target") && target.getUniqueID().equals(engagement.getUniqueId("Target"));
    }

    /** Secondary effects produced by the intercepted native target use the same containment rule. */
    public static boolean suppressLinkedTargetEffects(Entity target) {
        return StructureCombat.isLinkedImpact(target) && hasLinkedLethalAttribution(target.getEntityData());
    }

    static boolean hasLinkedLethalAttribution(NBTTagCompound targetData) {
        return targetData.hasUniqueId(EventExecution.NATIVE_TAG)
                && targetData.getCompoundTag(LETHAL_INTERCEPT).hasUniqueId("Interceptor");
    }

    private static void publish(ProjectileInterceptionEvent receipt) {
        FactionCore.INSTANCE.getEventBus().postObservation(receipt,
                failure -> LOGGER.warn("HBM interception observer failed for {}", receipt.target, failure));
    }

    static ProjectileInterceptionEvent consumeDestruction(NBTTagCompound targetData, UUID target, int dimension) {
        NBTTagCompound cause = targetData.getCompoundTag(LETHAL_INTERCEPT);
        if (!cause.hasUniqueId("Interceptor") || cause.getString("Faction").isEmpty()) return null;
        targetData.removeTag(LETHAL_INTERCEPT);
        return new ProjectileInterceptionEvent(ProjectileInterceptionEvent.Outcome.DESTROYED, "hbm",
                cause.getString("Faction"), dimension, cause.getUniqueId("Interceptor"), target,
                cause.hasUniqueId("Execution") ? cause.getUniqueId("Execution") : null, executionId(targetData));
    }

    private static UUID executionId(NBTTagCompound entityData) {
        return entityData.hasUniqueId(EventExecution.NATIVE_TAG) ? entityData.getUniqueId(EventExecution.NATIVE_TAG) : null;
    }

    static void filterExplosion(ExplosionEvent.Detonate event) {
        Entity interceptor = EXPLODING.get();
        if (interceptor == null || interceptor.world != event.getWorld())
            return;
        event.getAffectedBlocks().clear();
        Entity target = tracking(interceptor);
        event.getAffectedEntities().removeIf(entity -> entity != target && isBallistic(entity));
    }

    public static Entity authorizedTarget(Entity missile) {
        if (!(missile.world instanceof WorldServer))
            return null;
        RegisteredSites sites = sites();
        if (sites == null)
            return null;
        WorldServer world = (WorldServer) missile.world;
        NBTTagCompound launch = missile.getEntityData().getCompoundTag(ENGAGEMENT);
        if (!launch.hasUniqueId("Target") || !launch.hasUniqueId("Site"))
            return null;
        BlockPos pad = BlockPos.fromLong(launch.getLong("Pad"));
        SimulationData.Site site = sites.nativeMissileSite(world, pad);
        if (site == null || !site.id.equals(launch.getUniqueId("Site"))
                || !site.owner.equals(launch.getString("Faction")))
            return null;
        return InterceptionAuthority.resolve(world, launch.getUniqueId("Target"), tracking(missile),
                target -> targetAllowed(world, sites, site, target)).target;
    }

    private static boolean targetAllowed(WorldServer world, RegisteredSites sites, SimulationData.Site site,
            Entity target) {
        if (!sites.permitsNativeMissileDefense(world, site) || !isBallistic(target) || target.isDead
                || target.world != world || !target.isAddedToWorld())
            return false;
        String faction = originFaction(target);
        EntityLivingBase thrower = thrower(target);
        FactionCore core = FactionCore.INSTANCE;
        boolean hostile;
        if (thrower instanceof EntityPlayer && thrower.world == world) {
            hostile = SiteCombat.hostile(core, core.getSimulation().data(), site.owner, thrower);
        } else {
            if (faction == null && thrower != null && thrower.world == world) {
                faction = SiteOperations.faction(core, thrower);
            }
            hostile = faction != null && faction.matches("rdp:[a-z][a-z0-9_]{0,47}")
                    && core.areHostile(site.owner, faction);
        }
        if (!hostile) return false;
        try {
            int x = Archive.BALLISTIC.getField("targetX").getInt(target);
            int z = Archive.BALLISTIC.getField("targetZ").getInt(target);
            return InterceptionAuthority.protects(core.getSimulation(), world, site, new BlockPos(x, 0, z));
        } catch (ReflectiveOperationException unavailable) {
            return false;
        }
    }

    private static RegisteredSites sites() {
        FactionCore core = FactionCore.INSTANCE;
        return core == null || core.getSimulation() == null ? null : core.getSimulation().registeredSites();
    }

    public static boolean genericPadReady(TileEntity pad) {
        if (pad == null || pad.isInvalid() || !verified() || !Archive.PAD.isInstance(pad)) return false;
        try {
            return GENERIC_ROUND.equals(loadedRound(pad).getItem().getRegistryName())
                    && Boolean.TRUE.equals(Archive.PAD.getMethod("canLaunch").invoke(pad));
        } catch (ReflectiveOperationException unavailable) {
            return false;
        }
    }

    public static BlockPos findGenericPad(WorldServer world, SimulationData.Site site) {
        if (!verified()) return null;
        return world.loadedTileEntityList.stream()
                .filter(pad -> site.bounds.contains(pad.getPos()) && genericPadReady(pad))
                .map(TileEntity::getPos).sorted().findFirst().orElse(null);
    }

    public static boolean launchGeneric(TileEntity pad, BlockPos destination,
                                        java.util.function.Consumer<Entity> prepare) throws ReflectiveOperationException {
        if (!genericPadReady(pad) || !(pad.getWorld() instanceof WorldServer)) return false;
        Entity missile = (Entity) Archive.PAD.getMethod("instantiateMissile", int.class, int.class)
                .invoke(pad, destination.getX(), destination.getZ());
        if (missile == null || !GENERIC_MISSILE.equals(missile.getClass().getName())) return false;
        int before = loadedRound(pad).getCount();
        prepare.accept(missile);
        Archive.PAD.getMethod("finalizeLaunch", Entity.class).invoke(pad, missile);
        return ((WorldServer) pad.getWorld()).getEntityFromUuid(missile.getUniqueID()) == missile
                && loadedRound(pad).getCount() == before - 1;
    }

    private static net.minecraft.item.ItemStack loadedRound(TileEntity pad) throws ReflectiveOperationException {
        IItemHandler inventory = (IItemHandler) pad.getClass().getField("inventory").get(pad);
        return inventory.getStackInSlot(0);
    }

    private static boolean hasInterceptor(TileEntity pad) {
        try {
            return ROUND.equals(loadedRound(pad).getItem().getRegistryName());
        } catch (ReflectiveOperationException unavailable) {
            return false;
        }
    }

    private static boolean isBallistic(Entity missile) {
        return Archive.BALLISTIC != null && Archive.BALLISTIC.isInstance(missile);
    }

    private static boolean interceptor(Entity missile) {
        return INTERCEPTOR.equals(missile.getClass().getName());
    }

    private static Entity tracking(Entity missile) {
        try {
            return (Entity) missile.getClass().getField("tracking").get(missile);
        } catch (ReflectiveOperationException unavailable) {
            return null;
        }
    }

    private static final class Archive {
        static final boolean VERIFIED = ProviderArchive.matches(ProviderArchive.sourceOf("hbm"), SHA256);
        static final Class<?> BALLISTIC = providerClass(HbmMissileDefense.BALLISTIC);
        static final Class<?> PAD = providerClass(LAUNCH_PAD);

        private static Class<?> providerClass(String name) {
            if (!VERIFIED)
                return null;
            try {
                return Class.forName(name);
            } catch (ClassNotFoundException | LinkageError unavailable) {
                return null;
            }
        }
    }
}
