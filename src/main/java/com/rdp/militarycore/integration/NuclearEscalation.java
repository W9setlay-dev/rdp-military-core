package com.rdp.militarycore.integration;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.ai.adapters.ProviderArchive;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.Entity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.items.IItemHandler;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Records an authored strategic order and hands one launch to the installed HBM silo. */
final class NuclearEscalation {
    private static final Logger LOG = LogManager.getLogger("rdp_military_nuclear");
    private static final String JOURNAL_KEY = "__nuclear";
    private static final String MISSILE = "com.hbm.entity.missile.EntityMissileTier4$EntityMissileNuclear";
    private static final String RECEIPT = "RdpNuclearOrder";
    private final SimulationRuntime runtime;
    private final Map<UUID, Endpoint> endpoints = new HashMap<>();
    private LaunchObservation observing;

    NuclearEscalation(SimulationRuntime runtime) {
        this.runtime = runtime;
    }

    static boolean providerAvailable() {
        return Hbm.BINDING != null;
    }

    void clear() {
        endpoints.clear();
    }

    void unload(WorldServer world) {
        endpoints.values().removeIf(endpoint -> endpoint.world == world);
    }

    void prune(WorldServer world) {
        if (world.getTotalWorldTime() % 100 == 0) {
            endpoints.values().removeIf(endpoint -> endpoint.world == world
                    && world.getTotalWorldTime() - endpoint.seen > 400);
            reconcile(world);
        }
    }

    private void reconcile(WorldServer world) {
        RegisteredSites.Journal journal = RegisteredSites.Journal.get(world);
        for (SimulationData.Site silo : runtime.data().getSites()) {
            if (silo.bounds.dimension != world.provider.getDimension()) continue;
            NBTTagCompound history = journal.operation(silo.id, JOURNAL_KEY, false);
            int count = history.getInteger("Count");
            if (count < 1) continue;
            NBTTagCompound order = history.getCompoundTag(Integer.toString(count));
            if (order.isEmpty()) continue;
            String phase = order.getString("Phase");
            if (!"OBSERVED".equals(phase) && !"IN_FLIGHT".equals(phase)
                    && !"ENDED_AMBIGUOUS".equals(phase)) continue;
            if (!order.hasUniqueId("Missile")) {
                long elapsed = world.getTotalWorldTime() - order.getLong("OrderedAt");
                if (elapsed > 7200 && "OBSERVED".equals(phase)) {
                    if (setOrderState(order, "RECONCILE_NEEDED", "MISSILE_RECEIPT_MISSING_AFTER_TIMEOUT")) {
                        journal.markDirty();
                    }
                }
                continue;
            }
            UUID missileId = order.getUniqueId("Missile");
            Entity missile = world.getEntityFromUuid(missileId);
            if (missile == null) {
                if ("IN_FLIGHT".equals(phase) || "OBSERVED".equals(phase)) {
                    if (setOrderState(order, "ENDED_AMBIGUOUS", "NATIVE_MISSILE_NO_LONGER_PRESENT")) {
                        journal.markDirty();
                    }
                }
                continue;
            }
            if (missile.isDead) {
                if (setOrderState(order, "ENDED_AMBIGUOUS", "NATIVE_MISSILE_REPORTED_DEAD")) {
                    journal.markDirty();
                }
                continue;
            }
            if (missile.getClass().getName().equals(MISSILE)) {
                try {
                    Hbm hbm = Hbm.BINDING;
                    if (hbm != null && hbm.missile.isInstance(missile)
                            && hbm.health.getInt(missile) <= 0) {
                        if (setOrderState(order, "ENDED_AMBIGUOUS", "NATIVE_MISSILE_HEALTH_ZERO")) {
                            journal.markDirty();
                        }
                        continue;
                    }
                } catch (IllegalAccessException failure) {
                    if (setOrderState(order, "RECONCILE_NEEDED", "NATIVE_MISSILE_HEALTH_UNAVAILABLE")) {
                        journal.markDirty();
                    }
                }
                if ("OBSERVED".equals(phase)) {
                    if (setOrderState(order, "IN_FLIGHT", "NATIVE_MISSILE_PRESENT"))
                        journal.markDirty();
                }
            }
        }
        try {
            journal.flush(world);
        } catch (IllegalStateException failure) {
            LOG.warn("Could not flush nuclear lifecycle reconciliation", failure);
        }
    }

    static boolean setOrderState(NBTTagCompound order, String phase, String outcome) {
        boolean changed = false;
        if (!phase.equals(order.getString("Phase"))) {
            order.setString("Phase", phase);
            changed = true;
        }
        if (!outcome.equals(order.getString("Outcome"))) {
            order.setString("Outcome", outcome);
            changed = true;
        }
        return changed;
    }

    void track(WorldServer world, RecurrentComplexProvider provider, RecurrentComplexProvider.Placement placement,
               RcSiteConfig.Site mapping, int[] size, SimulationData.Site site) throws ReflectiveOperationException {
        if (!mapping.anchors.containsKey("nuclear_silo") && !mapping.anchors.containsKey("nuclear_target")) return;
        Endpoint endpoint = endpoints.get(site.id);
        if (endpoint == null) {
            BlockPos silo = mapping.nuclear == null ? null
                    : provider.position(placement, mapping.anchors.get("nuclear_silo"), size);
            BlockPos target = mapping.anchors.containsKey("nuclear_target")
                    ? provider.position(placement, mapping.anchors.get("nuclear_target"), size) : null;
            endpoint = new Endpoint(world, mapping, silo, target);
            endpoints.put(site.id, endpoint);
        }
        endpoint.seen = world.getTotalWorldTime();
    }

    String status(WorldServer world, UUID source) {
        NBTTagCompound ledger = RegisteredSites.Journal.get(world).operation(source, JOURNAL_KEY, false);
        int count = ledger.getInteger("Count");
        NBTTagCompound last = ledger.getCompoundTag(Integer.toString(count));
        if (count == 0) return "No nuclear order recorded for " + source + ".";
        String phase = last.getString("Phase");
        return "Nuclear order " + last.getUniqueId("Order") + " " + ("SUBMITTED".equals(phase) ? "RECONCILE_NEEDED" : phase)
                + " attempts " + count + " target site " + last.getUniqueId("TargetSite")
                + (last.hasUniqueId("Missile") ? " missile " + last.getUniqueId("Missile") : "")
                + (!last.getString("Outcome").isEmpty() ? " outcome " + last.getString("Outcome") : "");
    }

    String launch(WorldServer world, UUID source, UUID targetId, ICommandSender issuer) {
        if (observing != null || runtime.isWritePending() || runtime.data().requiresMigration()
                || runtime.data().getReadError() != null)
            return "Military authority is busy or requires recovery.";
        Endpoint silo = endpoints.get(source);
        Endpoint target = endpoints.get(targetId);
        SimulationData.Site originSite = runtime.data().getSite(source);
        SimulationData.Site targetSite = runtime.data().getSite(targetId);
        if (!current(world, silo, originSite, silo == null ? null : silo.silo)
                || !current(world, target, targetSite, target == null ? null : target.target)
                || !silo.mapping.nuclear.targetTemplate.equals(target.mapping.id)) {
            return "A loaded, authored silo and its configured target site are required.";
        }
        if (!runtime.data().serviceAvailable(source)
                || runtime.data().getFactionStatus(originSite.owner) != SimulationData.FactionStatus.ACTIVE
                || !FactionCore.INSTANCE.areHostile(originSite.owner, targetSite.owner)) {
            return "An operational silo faction and a currently hostile target are required.";
        }

        RegisteredSites.Journal journal = RegisteredSites.Journal.get(world);
        NBTTagCompound history = journal.operation(source, JOURNAL_KEY, false);
        int count = history.getInteger("Count");
        if (count > 0) {
            String previous = history.getCompoundTag(Integer.toString(count)).getString("Phase");
            if (!allowsNextOrder(previous)) {
                return "Previous nuclear order requires reconciliation.";
            }
        }
        long now = world.getTotalWorldTime();
        RcSiteConfig.Nuclear policy = silo.mapping.nuclear;
        if (count >= policy.maxLaunches || now < history.getLong("Next")) {
            return "Nuclear launch limit or cooldown is active.";
        }

        Hbm hbm = Hbm.BINDING;
        TileEntity tile = world.getTileEntity(silo.silo);
        if (hbm == null || tile == null || tile.isInvalid() || tile.getClass() != hbm.pad) {
            return "Verified HBM large launch pad is required at the silo anchor.";
        }
        IItemHandler inventory;
        ItemStack before;
        try {
            inventory = (IItemHandler) hbm.inventory.get(tile);
            before = inventory.getStackInSlot(0).copy();
            if (before.isEmpty() || before.getItem() != hbm.round || hbm.power.getLong(tile) < 75_000
                    || !Boolean.TRUE.equals(hbm.ready.invoke(tile))) {
                return "HBM silo needs a loaded nuclear missile, fuel, power and an erected launcher.";
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            LOG.error("Could not confirm HBM silo readiness", error);
            return "HBM silo readiness unavailable.";
        }

        UUID orderId = RegisteredSites.uuid("nuclear:" + source + ":" + (count + 1));
        NBTTagCompound order = new NBTTagCompound();
        order.setUniqueId("Order", orderId);
        order.setUniqueId("TargetSite", targetId);
        order.setString("OriginFaction", originSite.owner);
        order.setString("TargetFaction", targetSite.owner);
        order.setString("Issuer", issuer.getName());
        if (issuer.getCommandSenderEntity() != null) {
            order.setUniqueId("IssuerId", issuer.getCommandSenderEntity().getUniqueID());
        }
        order.setInteger("Dimension", world.provider.getDimension());
        order.setLong("Pad", silo.silo.toLong());
        order.setLong("Target", target.target.toLong());
        order.setLong("OrderedAt", now);
        order.setInteger("RoundsBefore", before.getCount());
        order.setInteger("LaunchLimit", policy.maxLaunches);
        order.setInteger("CooldownTicks", policy.cooldownTicks);
        order.setString("Phase", "SUBMITTED");
        history = journal.operation(source, JOURNAL_KEY, true);
        history.setTag(Integer.toString(count + 1), order);
        history.setInteger("Count", count + 1);
        history.setLong("Next", now + policy.cooldownTicks);
        journal.markDirty();
        try {
            journal.flush(world);
        } catch (IllegalStateException failure) {
            LOG.error("Could not confirm nuclear operation journal {}", orderId, failure);
            return "Nuclear submission held because the journal could not be confirmed.";
        }

        LaunchObservation attempt = new LaunchObservation(world, silo.silo.up(2), target.target, orderId, originSite.owner);
        observing = attempt;
        try {
            Object reply = hbm.launch.invoke(tile, target.target.getX(), target.target.getZ());
            order.setString("ProviderReply", ((Enum<?>) reply).name());
            Entity missile = attempt.missile;
            ItemStack after = inventory.getStackInSlot(0);
            order.setInteger("RoundsAfter", after.getCount());
            if ("LAUNCHED".equals(order.getString("ProviderReply")) && missile != null
                    && !attempt.ambiguous && !missile.isDead && world.getEntityFromUuid(missile.getUniqueID()) == missile
                    && after.getCount() == before.getCount() - 1 && (after.isEmpty() || after.getItem() == hbm.round)) {
                order.setString("Phase", "OBSERVED");
                order.setUniqueId("Missile", missile.getUniqueID());
                order.setString("Outcome", "NATIVE_MISSILE_OBSERVED_AT_LAUNCH");
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            LOG.error("HBM nuclear outcome is uncertain for {}", orderId, error);
        } finally {
            observing = null;
        }
        if (!"OBSERVED".equals(order.getString("Phase"))) order.setString("Phase", "RECONCILE_NEEDED");
        tile.markDirty();
        journal.markDirty();
        try {
            journal.flush(world);
        } catch (IllegalStateException failure) {
            order.setString("Phase", "RECONCILE_NEEDED");
            journal.markDirty();
            LOG.error("Nuclear outcome journal requires reconciliation for {}", orderId, failure);
        }
        String result = status(world, source);
        LOG.info("{}", result);
        return result;
    }

    void observe(Entity entity) {
        LaunchObservation attempt = observing;
        if (attempt == null || entity.world != attempt.world || !MISSILE.equals(entity.getClass().getName())
                || entity.getDistanceSq(attempt.spawn.getX() + 0.5, attempt.spawn.getY(),
                        attempt.spawn.getZ() + 0.5) > 1.0) return;
        try {
            Hbm hbm = Hbm.BINDING;
            if (hbm.targetX.getInt(entity) != attempt.target.getX() || hbm.targetZ.getInt(entity) != attempt.target.getZ()) {
                return;
            }
            if (attempt.missile != null && attempt.missile != entity) {
                attempt.ambiguous = true;
                return;
            }
            attempt.missile = entity;
            entity.getEntityData().setUniqueId(RECEIPT, attempt.id);
            HbmMissileDefense.recordOrigin(entity, attempt.faction);
        } catch (IllegalAccessException error) {
            LOG.error("Could not verify HBM missile target for {}", attempt.id, error);
        }
    }

    private static boolean current(WorldServer world, Endpoint point, SimulationData.Site site, BlockPos anchor) {
        return point != null && site != null && anchor != null && point.world == world
                && world.getTotalWorldTime() - point.seen <= 400 && point.mapping.faction.equals(site.owner)
                && site.bounds.contains(anchor) && world.getWorldBorder().contains(anchor)
                && RegisteredSites.loaded(world, site.bounds);
    }

    static boolean allowsNextOrder(String phase) {
        return "ENDED_AMBIGUOUS".equals(phase);
    }

    private static final class Endpoint {
        final WorldServer world;
        final RcSiteConfig.Site mapping;
        final BlockPos silo;
        final BlockPos target;
        long seen;

        Endpoint(WorldServer world, RcSiteConfig.Site mapping, BlockPos silo, BlockPos target) {
            this.world = world;
            this.mapping = mapping;
            this.silo = silo;
            this.target = target;
        }
    }

    private static final class LaunchObservation {
        final WorldServer world;
        final BlockPos spawn;
        final BlockPos target;
        final UUID id;
        final String faction;
        Entity missile;
        boolean ambiguous;

        LaunchObservation(WorldServer world, BlockPos spawn, BlockPos target, UUID id, String faction) {
            this.world = world;
            this.spawn = spawn;
            this.target = target;
            this.id = id;
            this.faction = faction;
        }
    }

    private static final class Hbm {
        private static final Hbm BINDING = bind();
        final Class<?> pad = Class.forName("com.hbm.tileentity.bomb.TileEntityLaunchPadLarge");
        final Field inventory = pad.getField("inventory");
        final Field power = pad.getField("power");
        final Method ready = pad.getMethod("canLaunch");
        final Method launch = pad.getMethod("launchToCoordinate", int.class, int.class);
        final Class<?> missile = Class.forName(MISSILE);
        final Field targetX = missile.getField("targetX");
        final Field targetZ = missile.getField("targetZ");
        final Field health = missile.getField("health");
        final Item round = ForgeRegistries.ITEMS.getValue(new ResourceLocation("hbm", "missile_nuclear"));

        private Hbm() throws ReflectiveOperationException {
        }

        private static Hbm bind() {
            if (!ProviderArchive.matches(ProviderArchive.sourceOf("hbm"),
                    "43b0a3f71e58cca548d3ff1aa01faf45ad2eaa5477adfcaa9d161300b589266d")) return null;
            try {
                Hbm binding = new Hbm();
                return binding.round == null ? null : binding;
            } catch (ReflectiveOperationException | LinkageError error) {
                LOG.warn("HBM nuclear provider signatures unavailable", error);
                return null;
            }
        }
    }
}
