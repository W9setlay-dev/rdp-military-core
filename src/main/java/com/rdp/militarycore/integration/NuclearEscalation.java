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
import net.minecraftforge.items.ItemStackHandler;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Records an authored strategic order and hands one launch to the installed HBM silo. */
final class NuclearEscalation {
    private static final Logger LOG = LogManager.getLogger("rdp_military_nuclear");
    private static final String JOURNAL_KEY = "__nuclear";
    private static final String MISSILE = "com.hbm.entity.missile.EntityMissileTier4$EntityMissileNuclear";
    private static final String DOOMSDAY = "com.hbm.entity.missile.EntityMissileTier4$EntityMissileDoomsday";
    static final String MANAGED_PAD = "RdpStrategicSilo";
    private static final String COMMISSIONED = "RdpStrategicSiloCommissioned";
    static final String OWNED_SILO_SITE = "RdpHbmNuclearSiloSite";
    static final String OWNED_SILO_OWNER = "RdpHbmNuclearSiloOwner";
    private static final String RECON = "__nuclear_recon";
    private static final long CONTACT_AGE = 1200;
    private static final String RECEIPT = "RdpNuclearOrder";
    private final SimulationRuntime runtime;
    private final Map<UUID, Endpoint> endpoints = new HashMap<>();
    private final Map<UUID, Recon> contacts = new LinkedHashMap<>();
    private LaunchObservation observing;

    NuclearEscalation(SimulationRuntime runtime) {
        this.runtime = runtime;
    }

    static boolean providerAvailable() {
        return Hbm.BINDING != null;
    }

    void clear() {
        endpoints.clear();
        contacts.clear();
    }

    static boolean ownsRducSilo(SimulationData.Site site) {
        return site != null && "rdp:rduc".equals(site.owner);
    }

    void reconcileLoadedSiloPads(WorldServer world) {
        Hbm hbm = Hbm.BINDING;
        if (hbm == null || world == null || world.isRemote
                || !net.minecraftforge.fml.common.Loader.isModLoaded("hbm")
                || runtime == null || !runtime.isLoaded() || !runtime.belongsToServer(world)
                || runtime.data().requiresMigration() || runtime.data().getReadError() != null) return;
        net.minecraft.server.MinecraftServer server = world.getMinecraftServer();
        if (server == null || !server.isCallingFromMinecraftThread()) return;
        for (TileEntity tile : world.loadedTileEntityList) {
            if (tile == null || tile.isInvalid() || tile.getWorld() != world) continue;
            if (tile.getClass() != hbm.pad && tile.getClass() != hbm.standardPad) continue;
            SimulationData.Site site = runtime.data().findSite(world.provider.getDimension(), tile.getPos());
            if (!ownsRducSilo(site)) continue;
            UUID existing = tile.getTileData().hasUniqueId(OWNED_SILO_SITE)
                    ? tile.getTileData().getUniqueId(OWNED_SILO_SITE) : null;
            if (existing != null && !existing.equals(site.id)) continue;
            tile.getTileData().setUniqueId(OWNED_SILO_SITE, site.id);
            tile.getTileData().setString(OWNED_SILO_OWNER, site.owner);
            tile.markDirty();
        }
    }

    void unload(WorldServer world) {
        endpoints.values().removeIf(endpoint -> endpoint.world == world);
        contacts.values().removeIf(contact -> contact.world == world);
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
            assert missileId != null;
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
            String expected = order.hasKey("MissileClass", 8) ? order.getString("MissileClass") : MISSILE;
            if (expected.equals(missile.getClass().getName())) {
                try {
                    Hbm hbm = Hbm.BINDING;
                    if (hbm != null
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
        if (endpoint.silo != null) bindSiloPad(world, endpoint.silo, site);
        if (endpoint.silo != null && mapping.nuclear.doomsday) commission(world, endpoint.silo);
    }

    private void bindSiloPad(WorldServer world, BlockPos pos, SimulationData.Site site) {
        if (!ownsRducSilo(site)) return;
        Hbm hbm = Hbm.BINDING;
        TileEntity tile = world.getTileEntity(pos);
        if (hbm == null || tile == null || tile.isInvalid()
                || tile.getClass() != hbm.pad && tile.getClass() != hbm.standardPad) return;
        UUID existing = tile.getTileData().hasUniqueId(OWNED_SILO_SITE)
                ? tile.getTileData().getUniqueId(OWNED_SILO_SITE) : null;
        if (existing != null && !existing.equals(site.id)) return;
        tile.getTileData().setUniqueId(OWNED_SILO_SITE, site.id);
        tile.getTileData().setString(OWNED_SILO_OWNER, site.owner);
        tile.markDirty();
    }

    String status(WorldServer world, UUID source) {
        NBTTagCompound ledger = RegisteredSites.Journal.get(world).operation(source, JOURNAL_KEY, false);
        int count = ledger.getInteger("Count");
        NBTTagCompound last = ledger.getCompoundTag(Integer.toString(count));
        if (count == 0) return "No nuclear order recorded for " + source + "." + readiness(world, source);
        String phase = last.getString("Phase");
        return "Nuclear order " + last.getUniqueId("Order") + " " + ("SUBMITTED".equals(phase) ? "RECONCILE_NEEDED" : phase)
                + " attempts " + count + " target site " + last.getUniqueId("TargetSite")
                + (last.hasUniqueId("Missile") ? " missile " + last.getUniqueId("Missile") : "")
                + (!last.getString("Outcome").isEmpty() ? " outcome " + last.getString("Outcome") : "");
    }

    String launch(WorldServer world, UUID source, UUID targetId, ICommandSender issuer) {
        return launch(world, source, targetId, issuer, null);
    }

    private String launch(WorldServer world, UUID source, UUID targetId, ICommandSender issuer, Recon recon) {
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

        if (recon != null && (!policy.hostileRecon || !validContact(recon, targetSite)
                || journal.operation(recon.id, RECON, false).hasUniqueId("Order"))) return "Recon authorization is no longer valid.";
        Hbm hbm = Hbm.BINDING;
        Pad pad = readyPad(world, silo);
        if (pad == null) return "HBM silo needs its native pad, missile, power, fuel and launch readiness"
                + (policy.doomsday ? ", including the manual designator." : ".");
        TileEntity tile = pad.tile;
        ItemStackHandler inventory = pad.inventory;
        ItemStack before = inventory.getStackInSlot(0).copy();
        String missileClass = policy.doomsday ? DOOMSDAY : MISSILE;

        UUID orderId = RegisteredSites.uuid("nuclear:" + source + ":" + (count + 1));
        NBTTagCompound order = new NBTTagCompound();
        order.setUniqueId("Order", orderId);
        order.setUniqueId("TargetSite", targetId);
        order.setString("OriginFaction", originSite.owner);
        order.setString("TargetFaction", targetSite.owner);
        order.setString("Issuer", issuer == null ? "HOSTILE_RECON" : issuer.getName());
        order.setString("MissileClass", missileClass);
        if (recon != null) {
            order.setUniqueId("Recon", recon.id);
            journal.operation(recon.id, RECON, true).setUniqueId("Order", orderId);
        }
        if (issuer != null && issuer.getCommandSenderEntity() != null) {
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

        LaunchObservation attempt = new LaunchObservation(world, tile, silo.silo.up(policy.doomsday ? 1 : 2),
                target.target, orderId, originSite.owner, missileClass);
        ItemStack originalDesignator = policy.doomsday ? inventory.getStackInSlot(1).copy() : ItemStack.EMPTY;
        observing = attempt;
        try {
            Object reply;
            if (policy.doomsday) {
                ItemStack programmed = originalDesignator.copy();
                NBTTagCompound coordinates = programmed.getTagCompound();
                if (coordinates == null) coordinates = new NBTTagCompound();
                coordinates.setInteger("xCoord", target.target.getX());
                coordinates.setInteger("zCoord", target.target.getZ());
                programmed.setTagCompound(coordinates);
                inventory.setStackInSlot(1, programmed);
                reply = hbm.launchFromDesignator.invoke(tile);
            } else {
                reply = hbm.launch.invoke(tile, target.target.getX(), target.target.getZ());
            }
            order.setString("ProviderReply", ((Enum<?>) reply).name());
            Entity missile = attempt.missile;
            ItemStack after = inventory.getStackInSlot(0);
            order.setInteger("RoundsAfter", after.getCount());
            if ("LAUNCHED".equals(order.getString("ProviderReply")) && missile != null
                    && !attempt.ambiguous && !missile.isDead && world.getEntityFromUuid(missile.getUniqueID()) == missile
                    && after.getCount() == before.getCount() - 1 && (after.isEmpty() || after.getItem() == before.getItem())) {
                order.setString("Phase", "OBSERVED");
                order.setUniqueId("Missile", missile.getUniqueID());
                order.setString("Outcome", "NATIVE_MISSILE_OBSERVED_AT_LAUNCH");
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            LOG.error("HBM nuclear outcome is uncertain for {}", orderId, error);
        } finally {
            observing = null;
            if (policy.doomsday) inventory.setStackInSlot(1, originalDesignator);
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
        if (attempt == null || entity.world != attempt.world || !attempt.missileClass.equals(entity.getClass().getName())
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

    boolean permitsDesignatorLaunch(TileEntity tile) {
        if (observing == null || observing.tile != tile || observing.designatorCalled) return false;
        observing.designatorCalled = true;
        return true;
    }

    boolean permitsCoordinateLaunch(TileEntity tile, int x, int z) {
        if (observing == null || observing.tile != tile || !observing.designatorCalled || observing.coordinateCalled
                || x != observing.target.getX() || z != observing.target.getZ()) return false;
        observing.coordinateCalled = true;
        return true;
    }

    void offerRecon(WorldServer world, UUID id, String faction, String enemy, UUID actor, BlockPos position, long seen) {
        if (contacts.size() >= 128) return;
        SimulationData.Site target = runtime.data().findSite(world.provider.getDimension(), position);
        if (target == null || !target.owner.equals(enemy)) return;
        Recon evidence = new Recon(world, id, faction, enemy, actor, target.id, seen);
        if (validContact(evidence, target)) contacts.putIfAbsent(id, evidence);
    }

    void tickRecon(WorldServer world) {
        if (contacts.isEmpty() || runtime.isWritePending()) return;
        java.util.Iterator<Recon> pending = contacts.values().iterator();
        while (pending.hasNext()) {
            Recon recon = pending.next();
            if (recon.world != world) continue;
            SimulationData.Site target = runtime.data().getSite(recon.target);
            Endpoint objective = endpoints.get(recon.target);
            RegisteredSites.Journal journal = RegisteredSites.Journal.get(world);
            if (!validContact(recon, target) || journal.operation(recon.id, RECON, false).hasUniqueId("Order")) {
                pending.remove();
                continue;
            }
            if (!current(world, objective, target, objective == null ? null : objective.target)) continue;
            UUID selected = endpoints.entrySet().stream().filter(row -> {
                UUID id = row.getKey();
                Endpoint pad = row.getValue();
                SimulationData.Site site = runtime.data().getSite(id);
                return current(world, pad, site, pad.silo)
                        && pad.mapping.nuclear.hostileRecon
                        && pad.mapping.nuclear.targetTemplate.equals(objective.mapping.id)
                        && recon.faction.equals(site.owner) && runtime.data().serviceAvailable(id)
                        && orderAvailable(journal.operation(id, JOURNAL_KEY, false), pad.mapping.nuclear, world)
                        && readyPad(world, pad) != null;
            }).min(Comparator.<Map.Entry<UUID, Endpoint>>comparingDouble(
                    row -> row.getValue().silo.distanceSq(objective.target)).thenComparing(Map.Entry::getKey))
                    .map(Map.Entry::getKey).orElse(null);
            if (selected != null) {
                launch(world, selected, target.id, null, recon);
                return;
            }
        }
    }

    private static boolean orderAvailable(NBTTagCompound history, RcSiteConfig.Nuclear policy, WorldServer world) {
        int count = history.getInteger("Count");
        return count < policy.maxLaunches && world.getTotalWorldTime() >= history.getLong("Next")
                && (count == 0 || allowsNextOrder(history.getCompoundTag(Integer.toString(count)).getString("Phase")));
    }

    private boolean validContact(Recon recon, SimulationData.Site target) {
        long age = recon.world.getTotalWorldTime() - recon.seen;
        if (age < 0 || age > CONTACT_AGE || target == null || !target.owner.equals(recon.enemy)
                || !FactionCore.INSTANCE.areHostile(recon.faction, recon.enemy)
                || runtime.data().getFactionStatus(recon.faction) != SimulationData.FactionStatus.ACTIVE) return false;
        Entity actor = recon.world.getEntityFromUuid(recon.actor);
        if (actor == null || actor.isDead || actor instanceof net.minecraft.entity.player.EntityPlayer
                || !target.bounds.contains(actor.getPosition())) return false;
        ResourceLocation owner = FactionCore.INSTANCE.getEntityFaction(actor);
        return owner != null && recon.enemy.equals(owner.toString());
    }

    private static void commission(WorldServer world, BlockPos pos) {
        Hbm hbm = Hbm.BINDING;
        TileEntity tile = world.getTileEntity(pos);
        if (hbm == null || tile == null || tile.isInvalid() || tile.getClass() != hbm.standardPad
                || tile.getTileData().getBoolean(COMMISSIONED)) return;
        try {
            ItemStackHandler inventory = (ItemStackHandler) hbm.inventory.get(tile);
            if (inventory.getStackInSlot(1).isEmpty()) inventory.setStackInSlot(1, new ItemStack(hbm.designator));
            tile.getTileData().setBoolean(MANAGED_PAD, true);
            tile.getTileData().setBoolean(COMMISSIONED, true);
            tile.markDirty();
        } catch (IllegalAccessException error) {
            LOG.error("Could not commission the HBM strategic pad at {}", pos, error);
        }
    }

    private String readiness(WorldServer world, UUID id) {
        Endpoint endpoint = endpoints.get(id);
        if (endpoint == null || endpoint.silo == null || endpoint.world != world || !world.isBlockLoaded(endpoint.silo)) {
            return " Silo anchor is unavailable.";
        }
        return readyPad(world, endpoint) == null ? " HBM pad is not ready." : " HBM pad is ready.";
    }

    private static Pad readyPad(WorldServer world, Endpoint silo) {
        Hbm hbm = Hbm.BINDING;
        TileEntity tile = world.getTileEntity(silo.silo);
        boolean doomsday = silo.mapping.nuclear.doomsday;
        if (hbm == null || tile == null || tile.isInvalid() || tile.getClass() != (doomsday ? hbm.standardPad : hbm.pad)
                || doomsday && !tile.getTileData().getBoolean(MANAGED_PAD)) return null;
        UUID ownedSite = tile.getTileData().hasUniqueId(OWNED_SILO_SITE)
                ? tile.getTileData().getUniqueId(OWNED_SILO_SITE) : null;
        String ownedFaction = tile.getTileData().getString(OWNED_SILO_OWNER);
        FactionCore core = FactionCore.INSTANCE;
        SimulationRuntime simulation = core == null ? null : core.getSimulation();
        SimulationData.Site site = ownedSite == null || simulation == null
                ? null : simulation.data().getSite(ownedSite);
        if (ownedSite == null || !silo.mapping.faction.equals(ownedFaction)
                || site == null || !silo.mapping.faction.equals(site.owner)
                || !site.bounds.contains(silo.silo)) return null;
        try {
            ItemStackHandler inventory = (ItemStackHandler) hbm.inventory.get(tile);
            if (inventory.getStackInSlot(0).getItem() != (doomsday ? hbm.doomsday : hbm.round)
                    || doomsday && inventory.getStackInSlot(1).getItem() != hbm.designator
                    || !Boolean.TRUE.equals(hbm.ready.invoke(tile))) return null;
            return new Pad(tile, inventory);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            LOG.error("Could not confirm HBM silo readiness", error);
            return null;
        }
    }

    private static final class Pad {
        final TileEntity tile;
        final ItemStackHandler inventory;

        Pad(TileEntity tile, ItemStackHandler inventory) {
            this.tile = tile;
            this.inventory = inventory;
        }
    }

    private static final class Recon {
        final WorldServer world;
        final UUID id;
        final String faction;
        final String enemy;
        final UUID actor;
        final UUID target;
        final long seen;

        Recon(WorldServer world, UUID id, String faction, String enemy, UUID actor, UUID target, long seen) {
            this.world = world;
            this.id = id;
            this.faction = faction;
            this.enemy = enemy;
            this.actor = actor;
            this.target = target;
            this.seen = seen;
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
        final TileEntity tile;
        final BlockPos spawn;
        final BlockPos target;
        final UUID id;
        final String faction;
        final String missileClass;
        Entity missile;
        boolean ambiguous;
        boolean designatorCalled;
        boolean coordinateCalled;

        LaunchObservation(WorldServer world, TileEntity tile, BlockPos spawn, BlockPos target, UUID id,
                          String faction, String missileClass) {
            this.world = world;
            this.tile = tile;
            this.missileClass = missileClass;
            this.spawn = spawn;
            this.target = target;
            this.id = id;
            this.faction = faction;
        }
    }

    private static final class Hbm {
        private static final Hbm BINDING = bind();
        final Class<?> pad = Class.forName("com.hbm.tileentity.bomb.TileEntityLaunchPadLarge");
        final Class<?> standardPad = Class.forName("com.hbm.tileentity.bomb.TileEntityLaunchPad");
        final Field inventory = pad.getField("inventory");
        final Method launchFromDesignator = standardPad.getMethod("launchFromDesignator");
        final Method ready = pad.getSuperclass().getMethod("canLaunch");
        final Method launch = pad.getMethod("launchToCoordinate", int.class, int.class);
        final Class<?> missile = Class.forName(MISSILE);
        final Field targetX = missile.getField("targetX");
        final Field targetZ = missile.getField("targetZ");
        final Field health = missile.getField("health");
        final Item round = ForgeRegistries.ITEMS.getValue(new ResourceLocation("hbm", "missile_nuclear"));
        final Item doomsday = ForgeRegistries.ITEMS.getValue(new ResourceLocation("hbm", "missile_doomsday"));
        final Item designator = ForgeRegistries.ITEMS.getValue(new ResourceLocation("hbm", "designator_manual"));

        private Hbm() throws ReflectiveOperationException {
        }

        private static Hbm bind() {
            if (!ProviderArchive.matches(ProviderArchive.sourceOf("hbm"),
                    "43b0a3f71e58cca548d3ff1aa01faf45ad2eaa5477adfcaa9d161300b589266d")) return null;
            try {
                Hbm binding = new Hbm();
                return binding.round == null || binding.doomsday == null || binding.designator == null ? null : binding;
            } catch (ReflectiveOperationException | LinkageError error) {
                LOG.warn("HBM nuclear provider signatures unavailable", error);
                return null;
            }
        }
    }
}
