package com.rdp.militarycore.integration;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.claims.SiteAction;
import com.rdp.militarycore.config.V3Profile.SiteSettings;
import com.rdp.militarycore.event.EventSpawnException;
import com.rdp.militarycore.event.MinecraftEventSpawner;
import com.rdp.militarycore.player.FactionPlayerCapability;
import com.rdp.militarycore.player.IFactionData;
import com.rdp.militarycore.projectile.CoreGuidedProjectile;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import com.rdp.militarycore.util.Vec3dCompat;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;

import java.util.*;
import java.util.function.Supplier;

/** Runs finite launch events and authorizes native WarTech engagements for registered sites. */
final class SiteOperations {
    private final SimulationRuntime runtime;
    private final SiteDeployment deployment;
    private final Supplier<SiteSettings> settings;
    private final MinecraftEventSpawner spawner = new MinecraftEventSpawner();
    private final Map<UUID, ActiveSite> active = new HashMap<>();

    SiteOperations(SimulationRuntime runtime, SiteDeployment deployment, Supplier<SiteSettings> settings) {
        this.runtime = runtime;
        this.deployment = deployment;
        this.settings = settings;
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
        ActiveSite point = active.get(site.id);
        if (point != null && point.world == world && point.mapping != mapping && provider == null
                && current(point, world)) return;
        if (point == null || point.mapping != mapping || point.world != world || !point.site.owner.equals(site.owner)) {
            point = new ActiveSite(world, mapping, site);
            active.put(site.id, point);
        }
        point.seen = world.getTotalWorldTime();
        if (mapping.defense != null && shouldDeployDefense(settings.get().nativeDefense, mapping.autonomy,
                runtime.data().serviceAvailable(site.id)) && point.seen >= point.nextDefense) {
            point.nextDefense = point.seen + 20;
            configureDefense(point, provider, placement, size);
        }
        if (mapping.launches.isEmpty() || runtime.isWritePending()) return;
        RegisteredSites.Journal journal = RegisteredSites.Journal.get(world);
        long now = world.getTotalWorldTime();
        for (RcSiteConfig.Launch event : mapping.launches.values()) {
            NBTTagCompound entry = journal.operation(site.id, event.id, false);
            if (entry.getLong("Until") > now) {
                if (!settings.get().manualLaunches || !event.signature.equals(entry.getString("Config"))
                        || !stillAuthorized(point, entry)) {
                    entry.setLong("Until", 0);
                    journal.markDirty();
                    continue;
                }
                boolean finished = true;
                for (RcSiteConfig.Slot slot : event.slots) {
                    UUID id = RegisteredSites.uuid("rc-launch:" + site.id + ":" + event.id + ":"
                            + entry.getInteger("Wave") + ":" + slot.id);
                    finished &= deployment.deploy(world, provider, placement, point.mapping, size, site, slot, id);
                    if (runtime.isWritePending()) return;
                }
                if (finished) {
                    entry.setLong("Until", 0);
                    journal.markDirty();
                }
            }
        }
    }

    String command(WorldServer world, String selector, String name, EntityPlayer player, boolean admin) {
        if (!settings.get().manualLaunches) return "Manual launches disabled by the active profile.";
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

    List<String> complete(WorldServer world, EntityPlayer player, boolean admin,
                          boolean strike, String source, int argumentIndex) {
        List<String> values = new ArrayList<>();
        if (!settings.get().manualLaunches || (strike && !WarTechProvider.verified())) return values;
        if (argumentIndex == 1) {
            for (ActiveSite point : active.values()) {
                if (!current(point, world) || !granted(point, player, admin)) continue;
                if (strike && !point.mapping.strikes.isEmpty()) values.add(point.site.id.toString());
                if (!strike && !point.mapping.launches.isEmpty()) {
                    values.add(point.site.id.toString());
                    if (!values.contains(point.site.owner)) values.add(point.site.owner);
                }
            }
            return values;
        }
        for (ActiveSite point : active.values()) {
            if (!source.equals(point.site.id.toString()) && (strike || !source.equals(point.site.owner))) continue;
            if (!current(point, world) || !granted(point, player, admin)) continue;
            if (argumentIndex == 2) {
                for (String id : strike ? point.mapping.strikes.keySet() : point.mapping.launches.keySet()) {
                    if (!values.contains(id)) values.add(id);
                }
            } else if (strike && argumentIndex == 3 && FactionCore.INSTANCE != null) {
                for (ActiveSite target : active.values()) {
                    if (target != point && current(target, world)
                            && FactionCore.INSTANCE.areHostile(point.site.owner, target.site.owner)) {
                        values.add(target.site.id.toString());
                    }
                }
            }
        }
        return values;
    }

    private boolean granted(ActiveSite point, EntityPlayer player, boolean admin) {
        return admin || (player != null && player.isEntityAlive() && !player.isSpectator()
                && runtime.data().hasSiteGrant(point.site.id, player.getUniqueID(), SiteAction.USE_NETWORK));
    }

    private boolean stillAuthorized(ActiveSite point, NBTTagCompound launch) {
        if (launch.getBoolean("OperatorApproved")) return true;
        if (!launch.hasUniqueId("RequestedBy")) return false;
        EntityPlayer player = point.world.getPlayerEntityByUUID(Objects.requireNonNull(launch.getUniqueId("RequestedBy")));
        return granted(point, player, false);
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
                        .append(definition.intrusion ? " (automatic launch unavailable: no incident authority)" : "")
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
        return start(point, event, journal, journal.operation(id, event.id, true), player, admin);
    }

    String strike(WorldServer world, UUID sourceId, String name, UUID targetId,
                  EntityPlayer player, boolean admin) {
        if (!settings.get().manualLaunches) return "Manual site strikes are disabled by the active profile.";
        if (!WarTechProvider.verified()) return "Pinned WarTech provider hash does not match; strike blocked.";
        ActiveSite source = active.get(sourceId);
        ActiveSite target = active.get(targetId);
        if (!current(source, world) || !current(target, world)) {
            return "Strike requires loaded, operating registered source and target sites.";
        }
        if (!granted(source, player, admin)) return "Source site requires a USE_NETWORK grant.";
        if (source.site.id.equals(target.site.id) || source.site.bounds.dimension != target.site.bounds.dimension
                || target.site.owner == null || !target.site.owner.matches("rdp:[a-z][a-z0-9_]{0,47}")
                || FactionCore.INSTANCE == null
                || !FactionCore.INSTANCE.areHostile(source.site.owner, target.site.owner)) {
            return "Strike target must be a different hostile registered faction site in this dimension.";
        }
        RcSiteConfig.Strike definition = source.mapping.strikes.get(name);
        if (definition == null) return "No configured manual strike named " + name + " at the source site.";
        Vec3d origin = siteCenter(source.site, source.site.bounds.max.getY() + 2.5D);
        Vec3d destination = siteCenter(target.site, target.site.bounds.max.getY() + 1.0D);
        if (Vec3dCompat.y(origin) >= world.getActualHeight() - 3
                || Vec3dCompat.y(destination) >= world.getActualHeight()
                || horizontalDistanceSq(origin, destination) > (double) definition.maxRange * definition.maxRange) {
            return "Registered target is outside the configured strike envelope.";
        }
        try {
            if (!WarTechProvider.hasFlightCapacity(world)) {
                return "WarTech's bounded native flight-ticket capacity is unavailable.";
            }
        } catch (ReflectiveOperationException | LinkageError unavailable) {
            return "WarTech's native flight-admission API is unavailable: " + unavailable.getMessage();
        }

        RegisteredSites.Journal journal = RegisteredSites.Journal.get(world);
        NBTTagCompound ledger = journal.operation(sourceId, "site-strike-ledger:" + name, true);
        if (!initializeStrikeLedger(world, journal, ledger, definition)) {
            return "Strike ledger is incompatible or could not be persisted.";
        }
        long now = world.getTotalWorldTime();
        if (ledger.getInteger("Stock") <= 0 || ledger.getInteger("Launches") >= definition.maxLaunches
                || ledger.getLong("Next") > now) {
            return "Strike unavailable: finite stock, launch limit, or cooldown is exhausted.";
        }

        UUID operationId = UUID.randomUUID();
        UUID entityId = RegisteredSites.uuid("site-strike-entity:" + operationId);
        NBTTagCompound operation = journal.operation(sourceId, "site-strike:" + operationId, true);
        int previousStock = ledger.getInteger("Stock");
        int previousLaunches = ledger.getInteger("Launches");
        long previousNext = ledger.getLong("Next");
        ledger.setInteger("Stock", previousStock - 1);
        ledger.setInteger("Launches", previousLaunches + 1);
        ledger.setLong("Next", now + definition.cooldownTicks);
        ledger.setUniqueId("LatestOperation", operationId);
        ledger.setString("LastPhase", "RESERVED");
        operation.setString("Phase", "RESERVED");
        operation.setString("Strike", definition.id);
        operation.setString("Provider", "WARTECH_ISKANDER");
        operation.setString("ProviderSHA256", WarTechProvider.activeHash());
        operation.setUniqueId("Operation", operationId);
        operation.setUniqueId("Entity", entityId);
        operation.setUniqueId("OriginSite", source.site.id);
        operation.setUniqueId("TargetSite", target.site.id);
        operation.setString("Owner", source.site.owner);
        operation.setInteger("Dimension", source.site.bounds.dimension);
        operation.setLong("ReservedAt", now);
        operation.setString("Config", definition.signature);
        operation.setDouble("OriginX", Vec3dCompat.x(origin));
        operation.setDouble("OriginY", Vec3dCompat.y(origin));
        operation.setDouble("OriginZ", Vec3dCompat.z(origin));
        operation.setDouble("TargetX", Vec3dCompat.x(destination));
        operation.setDouble("TargetY", Vec3dCompat.y(destination));
        operation.setDouble("TargetZ", Vec3dCompat.z(destination));
        if (player != null) operation.setUniqueId("Operator", player.getUniqueID());
        journal.markDirty();
        try {
            journal.flush(world);
        } catch (IllegalStateException writeFailure) {
            ledger.setInteger("Stock", previousStock);
            ledger.setInteger("Launches", previousLaunches);
            ledger.setLong("Next", previousNext);
            ledger.setString("LastPhase", "PERSISTENCE_FAILED");
            operation.setString("Phase", "PERSISTENCE_FAILED");
            operation.setString("Reason", writeFailure.getMessage());
            journal.markDirty();
            return "Strike held before native launch: " + writeFailure.getMessage();
        }

        try {
            Entity missile = spawner.spawnSiteIskander(world, origin, destination, source.site.owner,
                    entityId, operationId, source.site.id);
            operation.setString("Phase", "NATIVE_ENTITY_PRESENT");
            operation.setLong("SpawnedAt", world.getTotalWorldTime());
            operation.setDouble("SpawnX", missile.posX);
            operation.setDouble("SpawnY", missile.posY);
            operation.setDouble("SpawnZ", missile.posZ);
            ledger.setString("LastPhase", "NATIVE_ENTITY_PRESENT");
            journal.markDirty();
            try {
                journal.flush(world);
            } catch (IllegalStateException writeFailure) {
                return "Native missile entity spawned; durable receipt requires reconciliation: "
                        + writeFailure.getMessage();
            }
            return "WarTech Iskander entity spawned for registered hostile site " + target.site.id
                    + "; impact is not yet verified.";
        } catch (EventSpawnException failure) {
            if (world.getEntityFromUuid(entityId) == null) {
                ledger.setInteger("Stock", previousStock);
                ledger.setInteger("Launches", previousLaunches);
                ledger.setLong("Next", previousNext);
                ledger.setString("LastPhase", "SPAWN_REJECTED");
                operation.setString("Phase", "SPAWN_REJECTED");
            } else {
                ledger.setString("LastPhase", "RECONCILE_NEEDED");
                operation.setString("Phase", "RECONCILE_NEEDED");
            }
            operation.setString("Reason", failure.getMessage());
            journal.markDirty();
            try {
                journal.flush(world);
            } catch (IllegalStateException writeFailure) {
                return "Native launch failed and the strike receipt needs reconciliation: "
                        + writeFailure.getMessage();
            }
            return "Native Iskander launch rejected: " + failure.getMessage();
        }
    }

    String strikeStatus(WorldServer world, UUID siteId) {
        ActiveSite point = active.get(siteId);
        if (!current(point, world)) return "No loaded, operating registered site with that ID.";
        RegisteredSites.Journal journal = RegisteredSites.Journal.get(world);
        if (point.mapping.strikes.isEmpty()) return "No site strikes configured.";
        StringBuilder result = new StringBuilder("Site strike status");
        point.mapping.strikes.values().forEach(definition -> {
            NBTTagCompound ledger = journal.operation(siteId, "site-strike-ledger:" + definition.id, false);
            result.append(" ").append(definition.id);
            if (!ledger.hasKey("Config", 8)) {
                result.append(" UNINITIALIZED");
            } else if (!definition.signature.equals(ledger.getString("Config"))
                    || !WarTechProvider.acceptsStoredHash(ledger.getString("ProviderSHA256"))) {
                result.append(" RECONCILE_NEEDED");
            } else {
                result.append(" ").append(ledger.getString("LastPhase"))
                        .append(" stock ").append(ledger.getInteger("Stock"))
                        .append(" launches ").append(ledger.getInteger("Launches"))
                        .append("/").append(definition.maxLaunches)
                        .append(" next ").append(ledger.getLong("Next"));
            }
        });
        return result.toString();
    }

    private static boolean initializeStrikeLedger(WorldServer world, RegisteredSites.Journal journal,
                                                  NBTTagCompound ledger, RcSiteConfig.Strike definition) {
        if (ledger.hasKey("Config", 8)) {
            return definition.signature.equals(ledger.getString("Config"))
                    && WarTechProvider.acceptsStoredHash(ledger.getString("ProviderSHA256"))
                    && ledger.hasKey("Stock", 3) && ledger.hasKey("Launches", 3) && ledger.hasKey("Next", 4);
        }
        ledger.setString("Config", definition.signature);
        ledger.setString("ProviderSHA256", WarTechProvider.activeHash());
        ledger.setInteger("Stock", definition.initialStock);
        ledger.setInteger("Launches", 0);
        ledger.setLong("Next", 0);
        ledger.setString("LastPhase", "READY");
        journal.markDirty();
        try {
            journal.flush(world);
            return true;
        } catch (IllegalStateException writeFailure) {
            return false;
        }
    }

    private static Vec3d siteCenter(SimulationData.Site site, double y) {
        return new Vec3d((site.bounds.min.getX() + site.bounds.max.getX() + 1.0D) / 2.0D,
                y, (site.bounds.min.getZ() + site.bounds.max.getZ() + 1.0D) / 2.0D);
    }

    private static double horizontalDistanceSq(Vec3d left, Vec3d right) {
        double dx = Vec3dCompat.x(left) - Vec3dCompat.x(right);
        double dz = Vec3dCompat.z(left) - Vec3dCompat.z(right);
        return dx * dx + dz * dz;
    }

    private String start(ActiveSite point, RcSiteConfig.Launch event, RegisteredSites.Journal journal,
                         NBTTagCompound entry, EntityPlayer player, boolean admin) {
        for (RcSiteConfig.Slot slot : event.slots) {
            String failure = deployment.diagnose(slot);
            if (failure != null) return failure;
        }
        long now = point.world.getTotalWorldTime();
        entry.setInteger("Wave", entry.getInteger("Wave") + 1);
        entry.setLong("Next", now + event.cooldown);
        int window = event.windowTicks == 0 ? settings.get().launchWindowTicks : event.windowTicks;
        entry.setLong("Until", now + window);
        entry.setString("Config", event.signature);
        entry.setBoolean("OperatorApproved", admin);
        if (!admin) entry.setUniqueId("RequestedBy", player.getUniqueID());
        journal.markDirty();
        try {
            journal.flush(point.world);
        } catch (IllegalStateException writeFailure) {
            entry.setLong("Until", 0);
            journal.markDirty();
            return "Launch held: " + writeFailure.getMessage();
        }
        return "Queued " + point.site.owner + " " + event.id + " wave " + entry.getInteger("Wave");
    }

    private static boolean ready(NBTTagCompound entry, RcSiteConfig.Launch event, long now) {
        return entry.getInteger("Wave") < event.maxWaves && entry.getLong("Next") <= now
                && entry.getLong("Until") <= now;
    }

    private void configureDefense(ActiveSite point, RecurrentComplexProvider provider,
                                  RecurrentComplexProvider.Placement placement, int[] size)
            throws ReflectiveOperationException {
        RcSiteConfig.Defense defense = point.mapping.defense;
        if (defense == null) return;
        for (RcSiteConfig.Slot slot : point.mapping.slots) {
            if (!defense.pads.contains(slot.id)) continue;
            Entity vehicle = point.world.getEntityFromUuid(padId(point, slot));
            SimulationData.Asset asset = vehicle == null ? null : runtime.activeAsset(vehicle);
            if (asset == null || !point.site.id.equals(asset.siteId) || !point.site.owner.equals(asset.owner)
                    || vehicle.isBeingRidden()) continue;
            BlockPos pad = SiteDeployment.position(provider, placement, slot.offset, size);
            if (vehicle.getDistanceSqToCenter(pad) > 9) continue;
            vehicle.getEntityData().setLong("RdpDefensePad", pad.toLong());
            vehicle.getClass().getMethod("setOwnerTeam", String.class).invoke(vehicle, point.site.owner);
            vehicle.getClass().getMethod("setDeployed", boolean.class).invoke(vehicle, true);
            if (!WarTechProvider.isRadarType(slot.type) && runtime.data().getSite(point.site.id).defenseArmed) {
                vehicle.getClass().getMethod("setLegacyFireMode", int.class).invoke(vehicle, 1);
            }
        }
    }

    String defenseHold(SimulationData.Site site, WorldServer world) {
        if (!settings.get().nativeDefense) return "disabled by profile";
        if (!runtime.data().serviceAvailable(site.id)) return "site service unavailable";
        ActiveSite point = active.get(site.id);
        if (world == null || !current(point, world)) return "site unavailable in loaded world";
        if (point.mapping.defense == null) return "defense pads not configured";
        if (!currentForDefense(point, world)) return "native defense held by site autonomy";
        if (!site.defenseArmed) return "HOLD: site defense disarmed";
        boolean crewAvailable = StationedDefenseCrew.authorizes(world, site, null);
        for (RcSiteConfig.Slot pad : point.mapping.slots) {
            if (!point.mapping.defense.pads.contains(pad.id) || WarTechProvider.isRadarType(pad.type)) continue;
            Entity launcher = world.getEntityFromUuid(padId(point, pad));
            if (launcher == null || !livePad(point, launcher) || !site.owner.equals(SiteDeployment.Vehicle.team(launcher))
                    || WarTechProvider.mobileDefenseReadiness(launcher, site.owner, Integer.MAX_VALUE, false).coverage <= 0) continue;
            boolean staffed = StationedDefenseCrew.authorizes(world, site, launcher);
            crewAvailable |= staffed;
            if (!staffed) continue;
            for (ActiveSite peer : active.values()) {
                if (currentForDefense(peer, world) && networkPeers(point, peer, world)
                        && hasRadar(peer, launcher, point.mapping.defense.linkRange)) return null;
            }
        }
        for (net.minecraft.tileentity.TileEntity tile : world.loadedTileEntityList) {
            if (site.bounds.contains(tile.getPos()) && WarTechProvider.blockDefenseReady(tile, site.owner)
                    && StationedDefenseCrew.authorizes(world, site, null)) return null;
        }
        return crewAvailable ? "operational launcher or linked radar unavailable" : "HOLD: live stationed crew required";
    }

    boolean permitsBlock(SimulationData.Site site, WorldServer world, String team, Entity target) {
        return !McHeliVehicleProvider.radarInvisible(target) && StationedDefenseCrew.authorizes(world, site, null)
                && permitsFlight(site, world, team, target) && !HbmMissileDefense.hasActiveInterceptor(world, target, site.owner)
                && !McHeliInterceptorCombat.reserved(target);
    }

    boolean permitsFlight(SimulationData.Site site, WorldServer world, String team, Entity target) {
        if (!settings.get().nativeDefense || target == null || target.world != world || target.isDead
                || !target.isAddedToWorld() || !site.owner.equals(team) || !hostile(site.owner, target)) return false;
        ActiveSite point = active.get(site.id);
        if (!currentForDefense(point, world) || point.mapping.defense == null) {
            return false;
        }
        if (!site.defenseArmed) return false;
        for (ActiveSite other : active.values()) {
            if (currentForDefense(other, world) && networkPeers(point, other, world)
                    && InterceptionAuthority.protects(runtime, world, other.site, target.getPosition())) return true;
        }
        return false;
    }

    static boolean shouldDeployDefense(boolean enabled, RcSiteConfig.Autonomy autonomy,
                                       boolean siteServiceAvailable) {
        return enabled && autonomy != null && autonomy != RcSiteConfig.Autonomy.MANUAL && siteServiceAvailable;
    }

    boolean permits(Entity vehicle, Entity target) {
        if (!settings.get().nativeDefense || !(vehicle.world instanceof WorldServer) || target == null || target.world != vehicle.world
                || target.isDead || vehicle.isBeingRidden() || !target.isAddedToWorld()) return false;
        WorldServer world = (WorldServer) vehicle.world;
        SimulationData.Asset asset = runtime.activeAsset(vehicle);
        ActiveSite point = asset == null ? null : active.get(asset.siteId);
        if (!currentForDefense(point, world) || !runtime.data().getSite(Objects.requireNonNull(point).site.id).defenseArmed
                || !point.site.owner.equals(Objects.requireNonNull(asset).owner) || point.mapping.defense == null
                || !livePad(point, vehicle) || !hostile(point.site.owner, target)) return false;
        if (!StationedDefenseCrew.authorizes(world, point.site, vehicle)
                || HbmMissileDefense.hasActiveInterceptor(world, target, point.site.owner)
                || McHeliInterceptorCombat.reserved(target)) return false;
        RcSiteConfig.Defense defense = point.mapping.defense;
        if (!configuredPad(point, vehicle) || !point.site.owner.equals(SiteDeployment.Vehicle.team(vehicle))) return false;
        boolean covered = false;
        boolean radar = visualContact(world, point.site, vehicle, target);
        if (McHeliVehicleProvider.radarInvisible(target) && !radar) return false;
        for (ActiveSite other : active.values()) {
            if (!currentForDefense(other, world) || !networkPeers(point, other, world)) continue;
            // A site's airspace extends the full height of the world over its protected footprint.
            covered |= InterceptionAuthority.protects(runtime, world, other.site, target.getPosition());
            if (!radar) radar = hasRadar(other, vehicle, defense.linkRange, target);
            if (covered && radar) return true;
        }
        return false;
    }

    private static boolean visualContact(WorldServer world, SimulationData.Site site, Entity vehicle, Entity target) {
        if (!McHeliVehicleProvider.radarInvisible(target)) return false;
        return WarTechProvider.defenseTier(vehicle) == 1
                && StationedDefenseCrew.visualAuthorizes(world, site, target, vehicle);
    }
    private boolean hasRadar(ActiveSite point, Entity launcher, int range) {
        return hasRadar(point, launcher, range, null);
    }
    private boolean hasRadar(ActiveSite point, Entity launcher, int range, Entity target) {
        FactionCore core = FactionCore.INSTANCE;
        if (target != null && core != null && core.warfare() != null
                && core.warfare().tracking().defenseContact(point.world, target, launcher.getPositionVector(), point.site.owner)) return true;
        int distance = Math.min(range, point.mapping.defense.linkRange);
        for (RcSiteConfig.Slot pad : point.mapping.slots) {
            if (!point.mapping.defense.pads.contains(pad.id) || !WarTechProvider.isRadarType(pad.type)) continue;
            Entity radar = point.world.getEntityFromUuid(padId(point, pad));
            if (radar == null || !livePad(point, radar) || radar.getDistanceSq(launcher) > distance * distance
                    || !point.site.owner.equals(SiteDeployment.Vehicle.team(radar))) continue;
            SimulationData.Asset shooter = runtime.activeAsset(launcher);
            boolean local = shooter != null && point.site.id.equals(shooter.siteId);
            int coverage = WarTechProvider.mobileDefenseCoverage(radar, point.site.owner, distance, true);
            if (coverage > 0 && (target == null || radar.getDistanceSq(target) <= (double)coverage * coverage) && (local
                    || InterceptionAuthority.linked(point.world, point.site.owner, radar, launcher))) return true;
        }
        return false;
    }

    private boolean current(ActiveSite point, WorldServer world) {
        return point != null && point.world == world && !runtime.data().requiresMigration()
                && runtime.data().getReadError() == null && runtime.data().canUseSite(point.site.id)
                && point.site.owner.equals(runtime.data().getSite(point.site.id).owner)
                && world.getTotalWorldTime() - point.seen <= 400 && RegisteredSites.loaded(world, point.site.bounds);
    }

    private boolean currentForDefense(ActiveSite point, WorldServer world) {
        return current(point, world) && shouldDeployDefense(settings.get().nativeDefense, point.mapping.autonomy,
                runtime.data().serviceAvailable(point.site.id))
                && (FactionCore.INSTANCE == null || FactionCore.INSTANCE.warfare() == null
                || FactionCore.INSTANCE.warfare().weaponsFree(world, point.site));
    }

    private boolean livePad(ActiveSite point, Entity vehicle) {
        SimulationData.Asset asset = runtime.activeAsset(vehicle);
        return asset != null && point.site.id.equals(asset.siteId) && point.site.owner.equals(asset.owner)
                && !vehicle.isDead && !vehicle.isBeingRidden() && vehicle.getEntityData().hasKey("RdpDefensePad", 4)
                && vehicle.getDistanceSqToCenter(BlockPos.fromLong(vehicle.getEntityData().getLong("RdpDefensePad"))) <= 9;
    }

    private static boolean configuredPad(ActiveSite point, Entity vehicle) {
        return point.mapping.slots.stream().anyMatch(slot -> point.mapping.defense.pads.contains(slot.id)
                && padId(point, slot).equals(vehicle.getUniqueID()));
    }

    private static UUID padId(ActiveSite site, RcSiteConfig.Slot slot) {
        UUID authored = SiteDeployment.authoredSlotEntity(site.world, site.site, site.mapping, slot);
        return authored != null ? authored : RegisteredSites.uuid("rc-slot:" + site.site.id + ":" + slot.id);
    }

    private boolean networkPeers(ActiveSite left, ActiveSite right, WorldServer world) {
        if (right.mapping.defense == null || !left.site.owner.equals(right.site.owner)
                || !left.mapping.defense.network.equals(right.mapping.defense.network)) return false;
        boolean sameSite = left.site.id.equals(right.site.id);
        boolean radioLinked = !sameSite && deployment.linksDefense(world, left.site, left.mapping,
                right.site, right.mapping);
        return canCoordinate(left.mapping.autonomy, right.mapping.autonomy, sameSite, radioLinked);
    }

    static boolean canCoordinate(RcSiteConfig.Autonomy left, RcSiteConfig.Autonomy right,
                                 boolean sameSite, boolean radioLinked) {
        if (sameSite) return left != RcSiteConfig.Autonomy.MANUAL;
        return left == RcSiteConfig.Autonomy.LINKED && right == RcSiteConfig.Autonomy.LINKED && radioLinked;
    }

    static boolean covers(SimulationData.Site site, double x, double z, int radius) {
        double dx = Math.max(0, Math.max(site.bounds.min.getX() - x, x - (site.bounds.max.getX() + 1.0)));
        double dz = Math.max(0, Math.max(site.bounds.min.getZ() - z, z - (site.bounds.max.getZ() + 1.0)));
        return dx * dx + dz * dz <= radius * radius;
    }

    boolean hostile(String owner, Entity target) {
        FactionCore core = FactionCore.INSTANCE;
        if (core == null) return false;
        TrackedProjectile projectile = TrackedProjectile.read(target);
        if (projectile != null) return projectile.hostile(owner);
        if (target instanceof CoreGuidedProjectile) return SiteCombat.hostileProjectile(owner, (CoreGuidedProjectile) target);
        Entity controller = target.getControllingPassenger();
        if (controller == null && net.minecraftforge.fml.common.Loader.isModLoaded("mcheli")) {
            controller = McHeliVehicleProvider.combatController(target);
        }
        if (controller == null) controller = HbmMissileDefense.thrower(target);
        if (controller != null && controller.world != target.world) return false;
        if (target instanceof EntityPlayer || controller instanceof EntityPlayer) {
            Entity player = target instanceof EntityPlayer ? target : controller;
            return runtime.isLoaded() && SiteCombat.hostile(core, runtime.data(), owner, player);
        }
        String id = faction(core, target);
        if (id == null && controller != null) id = faction(core, controller);
        if (id == null) id = HbmMissileDefense.originFaction(target);
        if (id == null) id = SiteDeployment.Vehicle.team(target);
        return id != null && id.matches("rdp:[a-z][a-z0-9_]{0,47}") && core.areHostile(owner, id);
    }

    static String faction(FactionCore core, Entity entity) {
        ResourceLocation known = core.getEntityFaction(entity);
        if (known != null) return known.toString();
        if (net.minecraftforge.fml.common.Loader.isModLoaded("techguns")
                && "techguns.entities.npcs.AttackHelicopter".equals(entity.getClass().getName())) {
            return TechgunsAirCombat.faction(entity);
        }
        if (net.minecraftforge.fml.common.Loader.isModLoaded("wartecmod")
                && entity.getClass().getName().startsWith("com.wartec.wartecmod.port.entity.")) {
            String owner = SiteDeployment.Vehicle.team(entity);
            if (owner != null && owner.matches("rdp:[a-z][a-z0-9_]{0,47}")) return owner;
        }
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
