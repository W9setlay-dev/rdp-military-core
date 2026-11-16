package com.rdp.militarycore.integration;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.claims.SiteAction;
import com.rdp.militarycore.player.FactionPlayerCapability;
import com.rdp.militarycore.player.IFactionData;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Runs finite launch events and authorizes native WarTech engagements for registered sites. */
final class SiteOperations {
    private final SimulationRuntime runtime;
    private final SiteDeployment deployment;
    private final Map<UUID, ActiveSite> active = new HashMap<>();

    SiteOperations(SimulationRuntime runtime, SiteDeployment deployment) {
        this.runtime = runtime;
        this.deployment = deployment;
    }

    void clear() { active.clear(); }

    void prune(WorldServer world) {
        if (world.getTotalWorldTime() % 100 == 0) {
            active.values().removeIf(point -> point.world == world && !current(point, world));
        }
    }

    void unload(WorldServer world) { active.values().removeIf(site -> site.world == world); }

    void tick(WorldServer world, RecurrentComplexProvider provider, RecurrentComplexProvider.Placement placement,
              RcSiteConfig.Site mapping, int[] size, SimulationData.Site site) throws ReflectiveOperationException {
        if (mapping.defense == null && mapping.launches.isEmpty()) return;
        ActiveSite point = active.get(site.id);
        if (point == null) {
            point = new ActiveSite(world, mapping, site);
            active.put(site.id, point);
        }
        point.seen = world.getTotalWorldTime();
        if (mapping.defense != null && point.seen >= point.nextDefense) {
            point.nextDefense = point.seen + 20;
            configureDefense(point, provider, placement, size);
        }
        if (mapping.launches.isEmpty() || runtime.isWritePending()) return;
        RegisteredSites.Journal journal = RegisteredSites.Journal.get(world);
        long now = world.getTotalWorldTime();
        for (RcSiteConfig.Launch event : mapping.launches.values()) {
            NBTTagCompound entry = journal.operation(site.id, event.id, false);
            if (entry.getLong("Until") > now) {
                if (!event.signature.equals(entry.getString("Config"))) continue;
                boolean finished = true;
                for (RcSiteConfig.Slot slot : event.slots) {
                    UUID id = RegisteredSites.uuid("rc-launch:" + site.id + ":" + event.id + ":"
                            + entry.getInteger("Wave") + ":" + slot.id);
                    finished &= deployment.deploy(world, provider, placement, size, site, slot, id);
                    if (runtime.isWritePending()) return;
                }
                if (finished) {
                    entry.setLong("Until", 0);
                    journal.markDirty();
                }
            } else if (event.intrusion && ready(entry, event, now)
                    && now - point.lastIntrusionCheck.getOrDefault(event.id, Long.MIN_VALUE / 2) >= 40) {
                point.lastIntrusionCheck.put(event.id, now);
                if (intruder(point, event.radius)) start(point, event, journal,
                        journal.operation(site.id, event.id, true));
            }
        }
    }

    String command(WorldServer world, String selector, String name, EntityPlayer player, boolean admin) {
        if (selector.matches("rdp:[a-z][a-z0-9_]{0,47}")) {
            List<ActiveSite> points = new ArrayList<>();
            for (ActiveSite point : active.values()) {
                if (current(point, world) && selector.equals(point.site.owner) && granted(point, player, admin)
                        && !point.mapping.launches.isEmpty()
                        && (name == null || point.mapping.launches.containsKey(name))) points.add(point);
            }
            if (points.isEmpty()) return "No accessible loaded site for " + selector;
            if (points.size() != 1) {
                points.sort(Comparator.comparing(point -> point.site.id));
                StringBuilder result = new StringBuilder("Choose a site UUID for ").append(selector);
                points.stream().limit(16).forEach(point -> result.append(" ").append(point.site.id));
                return result.toString();
            }
            return command(world, points.get(0).site.id, name, player, admin);
        }
        try {
            return command(world, UUID.fromString(selector), name, player, admin);
        } catch (IllegalArgumentException invalid) {
            return "Expected a faction ID or site UUID.";
        }
    }

    private boolean granted(ActiveSite point, EntityPlayer player, boolean admin) {
        return admin || (player != null && player.isEntityAlive() && !player.isSpectator()
                && runtime.data().hasSiteGrant(point.site.id, player.getUniqueID(), SiteAction.USE_NETWORK));
    }

    private String command(WorldServer world, UUID id, String name, EntityPlayer player, boolean admin) {
        ActiveSite point = active.get(id);
        if (!current(point, world)) return "No loaded, active launch site with that ID.";
        if (!granted(point, player, admin)) {
            return "This site requires a USE_NETWORK grant.";
        }
        RegisteredSites.Journal journal = RegisteredSites.Journal.get(world);
        if (name == null) {
            StringBuilder result = new StringBuilder(point.site.owner).append(" launch events");
            point.mapping.launches.forEach((key, definition) -> {
                NBTTagCompound entry = journal.operation(id, key, false);
                result.append(" ").append(key).append(" ").append(entry.getInteger("Wave"))
                        .append("/").append(definition.maxWaves)
                        .append(entry.getLong("Until") > world.getTotalWorldTime() ? " (queued)" : "");
            });
            return result.toString();
        }
        RcSiteConfig.Launch event = point.mapping.launches.get(name);
        if (event == null || event.intrusion) return "Choose a configured manual launch event.";
        NBTTagCompound entry = journal.operation(id, event.id, false);
        if (!ready(entry, event, world.getTotalWorldTime())) {
            return "Launch unavailable. Check the wave limit, pending launch and cooldown.";
        }
        return start(point, event, journal, journal.operation(id, event.id, true));
    }

    private String start(ActiveSite point, RcSiteConfig.Launch event, RegisteredSites.Journal journal,
                         NBTTagCompound entry) {
        for (RcSiteConfig.Slot slot : event.slots) {
            String failure = deployment.diagnose(slot);
            if (failure != null) return failure;
        }
        long now = point.world.getTotalWorldTime();
        entry.setInteger("Wave", entry.getInteger("Wave") + 1);
        entry.setLong("Next", now + event.cooldown);
        entry.setLong("Until", now + 600);
        entry.setString("Config", event.signature);
        journal.markDirty();
        point.world.getMinecraftServer().getWorld(0).getPerWorldStorage().saveAllData();
        return "Queued " + point.site.owner + " " + event.id + " wave " + entry.getInteger("Wave");
    }

    private static boolean ready(NBTTagCompound entry, RcSiteConfig.Launch event, long now) {
        return entry.getInteger("Wave") < event.maxWaves && entry.getLong("Next") <= now
                && entry.getLong("Until") <= now;
    }

    private boolean intruder(ActiveSite point, int radius) {
        AxisAlignedBB area = box(point.site).grow(radius, 12, radius);
        return !point.world.getEntitiesWithinAABB(EntityLivingBase.class, area,
                entity -> entity != null && covers(point.site, entity.posX, entity.posZ, radius)
                        && hostile(point.site.owner, entity)).isEmpty();
    }

    private void configureDefense(ActiveSite point, RecurrentComplexProvider provider,
                                  RecurrentComplexProvider.Placement placement, int[] size)
            throws ReflectiveOperationException {
        RcSiteConfig.Defense defense = point.mapping.defense;
        if (defense == null) return;
        for (RcSiteConfig.Slot slot : point.mapping.slots) {
            if (!defense.pads.contains(slot.id)) continue;
            Entity vehicle = point.world.getEntityFromUuid(padId(point.site.id, slot.id));
            if (vehicle == null || runtime.activeAsset(vehicle) == null || vehicle.isBeingRidden()) continue;
            BlockPos pad = provider.position(placement, slot.offset, size);
            if (vehicle.getDistanceSqToCenter(pad) > 9) continue;
            vehicle.getEntityData().setLong("RdpDefensePad", pad.toLong());
            vehicle.getClass().getMethod("setOwnerTeam", String.class).invoke(vehicle, point.site.owner);
            vehicle.getClass().getMethod("setDeployed", boolean.class).invoke(vehicle, true);
            if (!"RADAR_9S18".equals(slot.type)) {
                vehicle.getClass().getMethod("setLegacyFireMode", int.class).invoke(vehicle, 1);
            }
        }
    }

    boolean permits(Entity vehicle, Entity target) {
        if (!(vehicle.world instanceof WorldServer) || target == null || target.world != vehicle.world
                || target.isDead || vehicle.isBeingRidden()) return false;
        WorldServer world = (WorldServer) vehicle.world;
        SimulationData.Asset asset = runtime.activeAsset(vehicle);
        ActiveSite point = asset == null ? null : active.get(asset.siteId);
        if (!current(point, world) || !point.site.owner.equals(asset.owner) || point.mapping.defense == null
                || !livePad(point, vehicle) || !hostile(point.site.owner, target)) return false;
        RcSiteConfig.Defense defense = point.mapping.defense;
        if (!configuredPad(point, vehicle) || !point.site.owner.equals(SiteDeployment.Vehicle.team(vehicle))) return false;
        boolean covered = false;
        boolean radar = false;
        for (ActiveSite other : active.values()) {
            if (!current(other, world) || !networkPeers(point, other)) continue;
            // A site's airspace extends the full height of the world over its protected footprint.
            covered |= covers(other.site, target.posX, target.posZ, other.mapping.defense.territoryRadius);
            if (!radar) radar = hasRadar(other, vehicle, defense.linkRange);
            if (covered && radar) return true;
        }
        return false;
    }

    private boolean hasRadar(ActiveSite point, Entity launcher, int range) {
        int distance = Math.min(range, point.mapping.defense.linkRange);
        for (RcSiteConfig.Slot pad : point.mapping.slots) {
            if (!point.mapping.defense.pads.contains(pad.id) || !"RADAR_9S18".equals(pad.type)) continue;
            Entity radar = point.world.getEntityFromUuid(padId(point.site.id, pad.id));
            if (radar == null || !livePad(point, radar) || radar.getDistanceSq(launcher) > distance * distance
                    || !point.site.owner.equals(SiteDeployment.Vehicle.team(radar))) continue;
            try {
                if ((Boolean) radar.getClass().getMethod("isLegacyOperational").invoke(radar)) return true;
            } catch (ReflectiveOperationException unavailable) {
                return false;
            }
        }
        return false;
    }

    private boolean current(ActiveSite point, WorldServer world) {
        return point != null && point.world == world && !runtime.data().requiresMigration()
                && runtime.data().getReadError() == null && runtime.data().canUseSite(point.site.id)
                && point.site.owner.equals(runtime.data().getSite(point.site.id).owner)
                && world.getTotalWorldTime() - point.seen <= 400 && RegisteredSites.loaded(world, point.site.bounds);
    }

    private boolean livePad(ActiveSite point, Entity vehicle) {
        SimulationData.Asset asset = runtime.activeAsset(vehicle);
        return asset != null && point.site.id.equals(asset.siteId) && point.site.owner.equals(asset.owner)
                && !vehicle.isDead && !vehicle.isBeingRidden() && vehicle.getEntityData().hasKey("RdpDefensePad", 4)
                && vehicle.getDistanceSqToCenter(BlockPos.fromLong(vehicle.getEntityData().getLong("RdpDefensePad"))) <= 9;
    }

    private static boolean configuredPad(ActiveSite point, Entity vehicle) {
        return point.mapping.defense.pads.stream().anyMatch(id -> padId(point.site.id, id).equals(vehicle.getUniqueID()));
    }

    private static UUID padId(UUID site, String id) { return RegisteredSites.uuid("rc-slot:" + site + ":" + id); }

    private static boolean networkPeers(ActiveSite left, ActiveSite right) {
        return right.mapping.defense != null && left.site.owner.equals(right.site.owner)
                && left.mapping.defense.network.equals(right.mapping.defense.network);
    }

    static boolean covers(SimulationData.Site site, double x, double z, int radius) {
        double dx = Math.max(0, Math.max(site.bounds.min.getX() - x, x - (site.bounds.max.getX() + 1.0)));
        double dz = Math.max(0, Math.max(site.bounds.min.getZ() - z, z - (site.bounds.max.getZ() + 1.0)));
        return dx * dx + dz * dz <= radius * radius;
    }

    private static AxisAlignedBB box(SimulationData.Site site) {
        return new AxisAlignedBB(site.bounds.min, site.bounds.max.add(1, 1, 1));
    }

    static boolean hostile(String owner, Entity target) {
        if (target instanceof EntityPlayer && (((EntityPlayer) target).isSpectator()
                || ((EntityPlayer) target).capabilities.isCreativeMode)) return false;
        FactionCore core = FactionCore.INSTANCE;
        String id = faction(core, target);
        if (id == null && target.getControllingPassenger() != null) {
            id = faction(core, target.getControllingPassenger());
        }
        if (id == null) id = SiteDeployment.Vehicle.team(target);
        return id != null && id.matches("rdp:[a-z][a-z0-9_]{0,47}") && core.areHostile(owner, id);
    }

    static String faction(FactionCore core, Entity entity) {
        ResourceLocation known = core.getEntityFaction(entity);
        if (known != null) return known.toString();
        if (entity instanceof EntityPlayer && FactionPlayerCapability.CAPABILITY != null) {
            IFactionData affiliation = entity.getCapability(FactionPlayerCapability.CAPABILITY, null);
            if (affiliation != null) return affiliation.getFactionId();
        }
        return null;
    }

    private static final class ActiveSite {
        final WorldServer world;
        final RcSiteConfig.Site mapping;
        final SimulationData.Site site;
        final Map<String, Long> lastIntrusionCheck = new HashMap<>();
        long nextDefense;
        long seen;

        ActiveSite(WorldServer world, RcSiteConfig.Site mapping, SimulationData.Site site) {
            this.world = world;
            this.mapping = mapping;
            this.site = site;
            seen = world.getTotalWorldTime();
        }
    }
}
