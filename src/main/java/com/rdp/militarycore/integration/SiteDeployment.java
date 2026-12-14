package com.rdp.militarycore.integration;

import com.rdp.militarycore.ai.actor.FactionActorRecord;
import com.rdp.militarycore.ai.actor.RoutineSchedule;
import com.rdp.militarycore.ai.squad.SquadRecord;
import com.rdp.militarycore.config.V3Profile.SiteSettings;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import com.rdp.militarycore.simulation.SiteBounds;
import com.rdp.militarycore.util.Vec3dCompat;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/** Spawns finite, explicitly enrolled entities from a committed site placement. */
final class SiteDeployment {
    static final String VEHICLE_SITE = "RdpParkedVehicleSite";
    static final String SLOT_SITE = "RdpRcSite";
    private static final org.apache.logging.log4j.Logger LOG =
            org.apache.logging.log4j.LogManager.getLogger("rdp_military_registered_sites");
    private static final UUID CONFIG_OPERATOR = RegisteredSites.uuid("rdp:registered_site_config");
    private final SimulationRuntime runtime;
    private final Supplier<SiteSettings> settings;
    private final Map<UUID, Entity> liveVehicles = new HashMap<>();
    private final Map<UUID, Radio> radios = new HashMap<>();
    private final Map<WorldServer, Map<UUID, Long>> attempts = new HashMap<>();
    private final Set<UUID> authorizedSpawns = new HashSet<>();
    private String lastStatus = "";

    SiteDeployment(SimulationRuntime runtime, Supplier<SiteSettings> settings) {
        this.runtime = runtime;
        this.settings = settings;
    }

    String status() { return lastStatus; }

    void clear() { attempts.clear(); radios.clear(); authorizedSpawns.clear(); }

    void unload(WorldServer world) {
        attempts.remove(world);
        liveVehicles.values().removeIf(vehicle -> {
            if (vehicle.world != world) return false;
            if (ParkedVehicleAccess.mcheliAssigned(vehicle)) McHeliAir.detach(vehicle);
            return true;
        });
        radios.values().removeIf(radio -> radio.dimension == world.provider.getDimension());
    }

    String diagnose(RcSiteConfig.Slot slot) {
        if (slot.duty != null) return net.minecraftforge.fml.common.Loader.isModLoaded("mcheli")
                ? McHeliGround.diagnose(slot) : "McHeliCE is unavailable";
        if (slot.vehicle) {
            return Vehicle.available(slot) ? null : "Unsupported or unavailable WarTech profile " + slot.type;
        }
        if ("wartecmod:garrison_npc".equals(slot.type) && !NativeSiteNpc.validGarrisonRole(slot.garrisonRole)) {
            return "Unsupported WarTech garrison provider or role " + slot.garrisonRole;
        }
        return ForgeRegistries.ENTITIES.containsKey(new ResourceLocation(slot.type))
                ? null : "Unknown native roster entity " + slot.type;
    }

    void tick(WorldServer world, RecurrentComplexProvider provider, RecurrentComplexProvider.Placement placement,
              RcSiteConfig.Site mapping, int[] size, SimulationData.Site site) throws ReflectiveOperationException {
        long tick = world.getTotalWorldTime();
        if (mapping.reportRange > 0 && mapping.reportTicks > 0) {
            BlockPos radio = mapping.link.isEmpty() ? null
                    : provider.position(placement, mapping.anchors.get("radio"), size);
            radios.put(site.id, new Radio(mapping, radio, site.bounds.dimension, tick));
        }
        if (runtime.isWritePending()) return;
        if (mapping.slots.stream().anyMatch(RcSiteConfig.Slot::fallbackNpc)) initiallySpawnerFree(world, site);
        for (RcSiteConfig.Slot slot : mapping.slots) {
            UUID id = RegisteredSites.uuid(provider == null ? "registered-slot:" + site.id + ":" + mapping.id + ":" + slot.id
                    : "rc-slot:" + site.id + ":" + slot.id);
            deploy(world, provider, placement, mapping, size, site, slot, id);
            if (runtime.isWritePending()) return;
        }
    }

    boolean deploy(WorldServer world, RecurrentComplexProvider provider, RecurrentComplexProvider.Placement placement,
                   RcSiteConfig.Site mapping, int[] size, SimulationData.Site site, RcSiteConfig.Slot slot, UUID id)
            throws ReflectiveOperationException {
        SimulationData data = runtime.data();
        if (!data.canUseSite(site.id) || (!slot.vehicle && !runtime.actorProvidersReady())) return false;
        SimulationData.Asset existing = data.getAsset(id);
        if (existing != null && existing.status == SimulationData.AssetState.RETIRED) return true;
        Entity entity = world.getEntityFromUuid(id);
        if (existing != null && existing.owner != null) {
            if (!site.id.equals(existing.siteId) || !site.owner.equals(existing.owner)) return false;
            if (slot.vehicle && entity != null) liveVehicles.put(id, entity);
            if (!slot.vehicle && existing.status == SimulationData.AssetState.ACTIVE && data.getActor(id) != null
                    && !data.getActor(id).siteSquadInitialized && data.getActorSquad(id) == null
                    && entity != null && runtime.activeAsset(entity) != null) {
                assignSquad(mapping, site, slot, id);
            }
            return slot.vehicle || data.getActor(id) != null;
        }
        RoutineSchedule schedule = null;
        String routineRevision = "";
        if (slot.routine != null) {
            if (!runtime.hasRoutineRole(slot.role)) {
                lastStatus = "Routine role unavailable for " + slot.id + ": " + slot.role;
                return false;
            }
            schedule = new RoutineSchedule(position(provider, placement, slot.routine.duty, size),
                    position(provider, placement, slot.routine.rest, size));
            if (!site.bounds.contains(schedule.duty) || !site.bounds.contains(schedule.rest)) {
                lastStatus = "Routine leaves site bounds for " + slot.id;
                return false;
            }
            routineRevision = "|" + schedule.duty.toLong() + "|" + schedule.rest.toLong();
        }
        BlockPos pos = position(provider, placement, slot.offset, size);
        String npcRevision = slot.fallbackNpc()
                ? "|" + slot.cloneName + "|" + slot.cloneTab + "|" + slot.garrisonRole + "|" + slot.existingName : "";
        UUID revision = RegisteredSites.uuid(site.id + "|" + site.owner + "|" + placement.id + "|" + slot.id
                + "|" + slot.type + "|" + slot.role + "|" + slot.offset + "|" + slot.facing
                + "|" + slot.waypoint + "|" + slot.initialPower + "|" + slot.interceptors
                + "|" + slot.ammunition + routineRevision + (slot.duty == null ? ""
                : "|" + slot.duty + "|" + slot.frontline + "|" + slot.texture + "|" + slot.gunnerSeat) + npcRevision);
        UUID recordedRevision = existing == null ? null : existing.deploymentRevision;
        if (recordedRevision != null && !revision.equals(recordedRevision)) {
            lastStatus = "Slot definition changed since deployment was prepared: " + slot.id;
            return false;
        }
        if (entity != null && (existing == null || existing.status == SimulationData.AssetState.PREPARED
                || (recordedRevision != null && !recordedRevision.equals(entity.getEntityData()
                .getUniqueId(SimulationRuntime.DEPLOYMENT_REVISION_TAG)))
                || !site.id.equals(entity.getEntityData().getUniqueId(SLOT_SITE))
                || !slot.type.equals(entity.getEntityData().getString("RdpRcSlotType")))) {
            lastStatus = "Entity UUID conflict for " + slot.id;
            return false;
        }
        boolean spawnedNow = false;
        if (entity == null) {
            long now = world.getTotalWorldTime();
            Map<UUID, Long> next = attempts.computeIfAbsent(world, ignored -> new HashMap<>());
            if (now < next.getOrDefault(id, 0L)) return false;
            next.put(id, now + settings.get().spawnRetryTicks);
            if (!world.isBlockLoaded(pos) || !site.bounds.contains(pos)) return false;
            String problem = diagnose(slot);
            if (problem != null) {
                lastStatus = problem;
                return false;
            }
            if (existing == null && bindAuthored(world, mapping, site, slot, pos, schedule)) return false;
            if (provider == null && !slot.fallbackNpc()) return true;
            if (slot.fallbackNpc() && ((slot.cloneName.isEmpty() && slot.garrisonRole.isEmpty())
                    || !initiallySpawnerFree(world, site))) return true;
            BlockPos post = slot.frontline == null ? null : position(provider, placement, slot.frontline, size);
            if (slot.duty == McHeliGround.Duty.AIR_PATROL || slot.duty == McHeliGround.Duty.FPV
                    || slot.duty == McHeliGround.Duty.INTERCEPTOR) {
                if (slot.duty == McHeliGround.Duty.AIR_PATROL) {
                    boolean runwayReady = McHeliGround.isFixedWing(slot)
                            ? McHeliAir.fixedWingParking(world, site, pos) != null
                            : McHeliAir.helipad(world, site, pos) != null;
                    if (!runwayReady) {
                        lastStatus = McHeliGround.isFixedWing(slot)
                                ? "Fixed-wing air patrol requires a native PARKING marker and loaded paired runway taxi route at " + pos.down()
                                : "Helicopter air patrol requires a native Wingman HELIPAD marker at " + pos.down();
                        return false;
                    }
                }
                if ((slot.duty == McHeliGround.Duty.FPV || slot.duty == McHeliGround.Duty.INTERCEPTOR)
                        && McHeliAir.helipad(world, site, pos) == null) {
                    lastStatus = "FPV deployment requires a registered Wingman HELIPAD marker at " + pos.down();
                    return false;
                }
                if (!McHeliAir.validRoute(world, site, pos, post)) {
                    lastStatus = slot.duty == McHeliGround.Duty.FPV
                            ? "FPV deployment requires a loaded route 8 to 32 blocks above the pad"
                            : "McHeliCE air patrol requires a loaded route 8 to 32 blocks above the pad";
                    return false;
                }
            } else if (post != null && (!site.bounds.contains(post) || !world.isBlockLoaded(post)
                    || Math.abs(post.getY() - pos.getY()) > 1 || post.distanceSq(pos) > 32 * 32)) {
                lastStatus = "McHeliCE frontline post must be loaded, inside the site and near the parking pad";
                return false;
            }
            if (existing == null) {
                runtime.submit(() -> data.prepareDeployment(id, site.id, site.bounds.dimension, revision));
                return false;
            }
            if (existing.status != SimulationData.AssetState.PREPARED
                    && (existing.status != SimulationData.AssetState.SUBMITTED || !authorizedSpawns.contains(id))) {
                if (existing.status == SimulationData.AssetState.SUBMITTED) {
                    runtime.submit(() -> data.advanceDeployment(id, revision,
                            SimulationData.AssetState.RECONCILE_NEEDED));
                }
                lastStatus = "RECONCILE_NEEDED for " + slot.id + " (" + id + "): no matching loaded entity";
                return false;
            }
            EnumFacing direction = provider == null ? slot.facing : provider.facing(placement, slot.facing);
            entity = slot.duty != null ? McHeliGround.create(world, slot, pos, post, direction)
                    : slot.vehicle ? Vehicle.create(world, slot, site.owner)
                    : "customnpcs:customnpc".equals(slot.type) ? NativeSiteNpc.createCustomNpc(world, slot)
                    : "wartecmod:garrison_npc".equals(slot.type)
                        ? NativeSiteNpc.createGarrison(world, slot, pos, site.owner, site.id)
                    : EntityList.createEntityByIDFromName(new ResourceLocation(slot.type), world);
            if (entity == null || (!slot.vehicle && (!(entity instanceof EntityLiving)
                    || runtime.verifiedActorHash(entity) == null))) {
                lastStatus = "Unverified native provider for " + slot.id;
                return false;
            }
            entity.setLocationAndAngles(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5,
                    direction.getHorizontalAngle(), 0);
            BlockPos waypoint = slot.waypoint == null ? null : position(provider, placement, slot.waypoint, size);
            if (!clear(world, entity, pos, waypoint == null) || (waypoint != null && !world.isBlockLoaded(waypoint))) {
                lastStatus = "Blocked slot " + slot.id + " at " + pos;
                return false;
            }
            if (existing.status == SimulationData.AssetState.PREPARED) {
                runtime.submit(() -> data.advanceDeployment(id, revision, SimulationData.AssetState.SUBMITTED))
                        .thenAccept(submitted -> {
                            if (submitted) authorizedSpawns.add(id);
                        });
                return false;
            }
            authorizedSpawns.remove(id);
            entity.setUniqueId(id);
            entity.getEntityData().setUniqueId(SLOT_SITE, site.id);
            entity.getEntityData().setUniqueId(SimulationRuntime.DEPLOYMENT_REVISION_TAG, revision);
            entity.getEntityData().setString("RdpRcSlotType", slot.type);
            if (slot.vehicle) entity.getEntityData().setUniqueId(VEHICLE_SITE, site.id);
            if (waypoint != null) Vehicle.configureRecon(entity, waypoint, site.owner);
            else if (slot.vehicle && slot.duty == null) Vehicle.supply(entity, slot);
            if (entity instanceof EntityLiving) {
                EntityLiving actor = (EntityLiving) entity;
                if (!slot.fallbackNpc()) actor.onInitialSpawn(world.getDifficultyForLocation(pos), null);
                actor.enablePersistence();
            }
            if (!world.spawnEntity(entity) || world.getEntityFromUuid(id) != entity || entity.isDead) {
                entity.setDead();
                lastStatus = "Native spawn declined for " + slot.id;
                return false;
            }
            if ("wartecmod:garrison_npc".equals(slot.type)) NativeSiteNpc.observeGarrison(entity);
            spawnedNow = true;
        }
        if (slot.waypoint != null && !entity.getEntityData().getBoolean("RdpRcFlightStarted")) {
            if (!spawnedNow) {
                lastStatus = "RECONCILE_NEEDED for " + slot.id + " (" + id + "): takeoff outcome is unknown";
                if (existing.status == SimulationData.AssetState.SUBMITTED) {
                    runtime.submit(() -> data.advanceDeployment(id, revision,
                            SimulationData.AssetState.RECONCILE_NEEDED));
                }
                return false;
            }
            if (!Vehicle.launchRecon(entity)) {
                lastStatus = "WarTech declined recon takeoff for " + slot.id;
                return false;
            }
            entity.getEntityData().setBoolean("RdpRcFlightStarted", true);
        }
        if (slot.vehicle) {
            liveVehicles.put(id, entity);
            if (slot.duty != null) runtime.enrollLoadedAircraft(entity, site.id, slot.role, CONFIG_OPERATOR);
            else runtime.bindLoadedAsset(entity, site.id, slot.role, CONFIG_OPERATOR);
        } else {
            enrollRosterActor(entity, mapping, site, slot, id, schedule);
        }
        lastStatus = "Deployed " + slot.id + " for " + site.owner + " " + id;
        LOG.info(lastStatus);
        return false;
    }

    static BlockPos position(RecurrentComplexProvider provider, RecurrentComplexProvider.Placement placement,
                                     BlockPos offset, int[] size) throws ReflectiveOperationException {
        return provider == null ? placement.bounds.min.add(offset) : provider.position(placement, offset, size);
    }

    static UUID authoredSlotEntity(WorldServer world, SimulationData.Site site, RcSiteConfig.Site mapping,
                                   RcSiteConfig.Slot slot) {
        NBTTagCompound receipt = RegisteredSites.Journal.get(world).operation(site.id, authoredSlotKey(mapping, slot.id), false);
        return site.owner.equals(receipt.getString("Owner")) && slot.type.equals(receipt.getString("Type"))
                && receipt.hasUniqueId("Entity")
                ? receipt.getUniqueId("Entity") : null;
    }

    private static String authoredSlotKey(RcSiteConfig.Site mapping, String slot) {
        return "authored-slot:" + mapping.id + ":" + slot;
    }

    private boolean bindAuthored(WorldServer world, RcSiteConfig.Site mapping, SimulationData.Site site,
                                 RcSiteConfig.Slot slot, BlockPos pos, RoutineSchedule schedule)
            throws ReflectiveOperationException {
        boolean garrison = "wartecmod:garrison_npc".equals(slot.type);
        if (slot.existingName.isEmpty() && !garrison) return false;
        RegisteredSites.Journal journal = RegisteredSites.Journal.get(world);
        String key = authoredSlotKey(mapping, slot.id);
        NBTTagCompound receipt = journal.operation(site.id, key, false);
        Entity candidate;
        if (receipt.hasUniqueId("Entity")) {
            if (!site.owner.equals(receipt.getString("Owner")) || !slot.type.equals(receipt.getString("Type"))) return true;
            UUID id = receipt.getUniqueId("Entity");
            candidate = world.getEntityFromUuid(id);
            if (candidate == null || candidate.isDead) return true;
            SimulationData.Asset asset = runtime.data().getAsset(id);
            if (asset != null) {
                if (slot.vehicle && site.id.equals(asset.siteId) && site.owner.equals(asset.owner)) {
                    liveVehicles.put(id, candidate);
                    candidate.getEntityData().setUniqueId(VEHICLE_SITE, site.id);
                } else if (!slot.vehicle && site.id.equals(asset.siteId) && site.owner.equals(asset.owner)
                        && runtime.data().getActor(id) != null && runtime.data().getActorSquad(id) == null
                        && !runtime.data().getActor(id).siteSquadInitialized) {
                    assignSquad(mapping, site, slot, id);
                }
                return true;
            }
        } else {
            candidate = null;
            AxisAlignedBB search = new AxisAlignedBB(pos).grow(3);
            for (Entity match : world.getEntitiesWithinAABB(Entity.class, search)) {
                SimulationData.Asset asset = runtime.data().getAsset(match.getUniqueID());
                if (match.isDead || (asset != null && (!site.id.equals(asset.siteId) || !site.owner.equals(asset.owner)))
                        || !matchesAuthored(site, slot, match, garrison)) continue;
                if (candidate != null) {
                    lastStatus = "Ambiguous authored roster slot " + slot.id + " at " + pos;
                    return true;
                }
                candidate = match;
            }
            if (candidate == null) return false;
            UUID id = candidate.getUniqueID();
            if (journal.operations(site.id, "authored-slot:").stream().anyMatch(row -> id.equals(row.getUniqueId("Entity")))) {
                lastStatus = "Authored actor already assigned to another slot: " + id;
                return true;
            }
            receipt = journal.operation(site.id, key, true);
            receipt.setUniqueId("Entity", id);
            receipt.setString("Owner", site.owner);
            receipt.setString("Type", slot.type);
            journal.markDirty();
            journal.flush(world);
            if (runtime.data().getAsset(id) != null) return true;
        }
        if (!matchesAuthored(site, slot, candidate, garrison)) return true;
        if (slot.vehicle) runtime.bindLoadedAsset(candidate, site.id, slot.role, CONFIG_OPERATOR);
        else enrollRosterActor(candidate, mapping, site, slot, candidate.getUniqueID(), schedule);
        return true;
    }

    private boolean matchesAuthored(SimulationData.Site site, RcSiteConfig.Slot slot, Entity entity, boolean garrison)
            throws ReflectiveOperationException {
        String authoredName = "customnpcs:customnpc".equals(slot.type) ? entity.getName() : entity.getCustomNameTag();
        if (!site.bounds.contains(entity.getPosition())
                || (!slot.existingName.isEmpty() && !slot.existingName.equals(authoredName))) return false;
        if (slot.vehicle) {
            if (slot.duty != null || !WarTechProvider.verified()) return false;
            String legacy = WarTechProvider.legacyDefenseType(entity);
            if (legacy != null) return slot.type.equals(legacy)
                    && entity instanceof ParkedVehicleAccess.DefenseGuarded
                    && site.owner.equals(Vehicle.team(entity))
                    && entity.getClass().getMethod("getOwnerUuid").invoke(entity) == null;
            if (!"com.wartec.wartecmod.port.entity.EntityModernVehicle".equals(entity.getClass().getName())) return false;
            Object profile = entity.getClass().getMethod("modernProfile").invoke(entity);
            return profile instanceof Enum && slot.type.equals(((Enum<?>) profile).name())
                    && site.owner.equals(Vehicle.team(entity))
                    && entity.getClass().getMethod("getOwnerUuid").invoke(entity) == null;
        }
        return new ResourceLocation(slot.type).equals(EntityList.getKey(entity))
                && runtime.verifiedActorHash(entity) != null
            && (!garrison || NativeSiteNpc.matchesGarrison(entity, site.id, site.owner, slot.garrisonRole));
    }

    private static boolean initiallySpawnerFree(WorldServer world, SimulationData.Site site) {
        RegisteredSites.Journal journal = RegisteredSites.Journal.get(world);
        NBTTagCompound receipt = journal.operation(site.id, "initial-npc-spawners", true);
        if (!receipt.hasKey("Present", 1)) {
            receipt.setBoolean("Present", NativeSiteNpc.hasSpawner(world, site.bounds));
            journal.markDirty();
            journal.flush(world);
        }
        return !receipt.getBoolean("Present");
    }

    private void enrollRosterActor(Entity entity, RcSiteConfig.Site mapping, SimulationData.Site site,
                                   RcSiteConfig.Slot slot, UUID actorId, RoutineSchedule schedule) {
        runtime.enrollRosterActor(entity, site.id, site.owner, slot.role, actorId, CONFIG_OPERATOR, schedule)
                .whenComplete((ignored, failure) -> {
                    if (failure != null) {
                        LOG.error("Failed to enroll RC actor {} at site {}", actorId, site.id, failure);
                    } else {
                        assignSquad(mapping, site, slot, actorId);
                    }
                });
    }

    private void assignSquad(RcSiteConfig.Site mapping, SimulationData.Site site, RcSiteConfig.Slot slot, UUID actorId) {
        for (RcSiteConfig.Squad squad : mapping.squads) {
            if (!squad.members.contains(slot.id)) continue;
            UUID squadId = RegisteredSites.siteSquadId(site.id, squad.id);
            SquadRecord current = runtime.data().getActorSquad(actorId);
            if (current != null) {
                if (!current.id.equals(squadId)) {
                    LOG.error("Configured RC squad {} conflicts with existing squad {} for actor {}",
                            squadId, current.id, actorId);
                }
            } else if (!runtime.data().groundTransportReserved(squadId)) {
                runtime.submit(() -> runtime.data().enrollSiteSquadMember(squadId, site.id, actorId))
                        .whenComplete((joined, failure) -> {
                            if (failure != null) {
                                LOG.error("Failed to enroll RC actor {} into its configured squad at site {}",
                                        actorId, site.id, failure);
                            } else if (Boolean.TRUE.equals(joined)) {
                                LOG.info("Assigned RC actor {} to squad {} at site {}", actorId, squad.id, site.id);
                            }
                        });
            }
            return;
        }
    }

    void reconcile(WorldServer world) {
        long now = world.getTotalWorldTime();
        int dimension = world.provider.getDimension();
        Map<UUID, Long> next = attempts.get(world);
        if (next != null && now % 100 == 0) next.values().removeIf(until -> until <= now);
        radios.values().removeIf(radio -> radio.dimension == dimension && now - radio.seen > 400);
        Iterator<Map.Entry<UUID, Entity>> rows = liveVehicles.entrySet().iterator();
        while (rows.hasNext()) {
            Map.Entry<UUID, Entity> row = rows.next();
            Entity entity = row.getValue();
            if (entity.world != world) continue;
            if (entity.isDead && world.isBlockLoaded(entity.getPosition())
                    && (world.getEntityFromUuid(row.getKey()) == null || world.getEntityFromUuid(row.getKey()) == entity)
                    && runtime.data().getAsset(row.getKey()) != null) {
                UUID id = row.getKey();
                runtime.submit(() -> runtime.data().observeAsset(id, dimension, SimulationData.AssetState.RETIRED));
                if (ParkedVehicleAccess.mcheliAssigned(entity)) McHeliAir.detach(entity);
                rows.remove();
                return;
            }
            if (world.getEntityFromUuid(row.getKey()) != entity) {
                if (ParkedVehicleAccess.mcheliAssigned(entity)) McHeliAir.detach(entity);
                rows.remove();
            }
            else if (ParkedVehicleAccess.mcheliAssigned(entity)) McHeliGround.tick(entity);
        }
    }

    boolean fireAssignedArtillery(WorldServer world, String faction, String variant,
                                  net.minecraft.util.math.Vec3d target, UUID requiredSite)
            throws ReflectiveOperationException {
        if (world == null || world.isRemote || !runtime.isLoaded()
                || runtime.data().getReadError() != null || runtime.data().requiresMigration()
                || target == null || !Double.isFinite(Vec3dCompat.x(target))
                || !Double.isFinite(Vec3dCompat.y(target))
                || !Double.isFinite(Vec3dCompat.z(target))) {
            return false;
        }
        String modernVehicleClass = "com.wartec.wartecmod.port.entity.EntityModernVehicle";
        for (SimulationData.Asset asset : runtime.data().getAssets()) {
            if (asset.status != SimulationData.AssetState.ACTIVE || !faction.equals(asset.owner)
                    || (requiredSite != null && !requiredSite.equals(asset.siteId))
                    || asset.dimension != world.provider.getDimension()
                    || !"parked_vehicle".equals(asset.role)) {
                continue;
            }
            SimulationData.Site site = runtime.data().getSite(asset.siteId);
            Entity entity = world.getEntityFromUuid(asset.id);
            if (site == null || !site.owner.equals(faction) || !runtime.data().canUseSite(site.id)
                    || entity == null || entity.isDead || !modernVehicleClass.equals(entity.getClass().getName())
                    || runtime.activeAsset(entity) == null
                    || !faction.equals(Vehicle.team(entity))) {
                continue;
            }
            if (!StationedDefenseCrew.missileCrewReady(world, site)) continue;
            Object profile = entity.getClass().getMethod("modernProfile").invoke(entity);
            if (!variant.equals(String.valueOf(profile))
                    || (Integer) entity.getClass().getMethod("loadedCount").invoke(entity) <= 0) {
                continue;
            }
            entity.getClass().getMethod("setDeployed", boolean.class).invoke(entity, true);
            entity.getClass().getMethod("setGuidanceTarget", double.class, double.class, double.class)
                    .invoke(entity, Vec3dCompat.x(target), Vec3dCompat.y(target),
                            Vec3dCompat.z(target));
            entity.getClass().getMethod("setLegacyFireMode", int.class).invoke(entity, 1);
            entity.getClass().getMethod("setLegacyState", int.class).invoke(entity, 2);
            lastStatus = "Assigned " + variant + " artillery " + asset.id
                    + " received a target in dimension " + asset.dimension;
            LOG.info(lastStatus);
            return true;
        }
        return false;
    }

    Entity findAssignedMlrs(WorldServer world, SimulationData.Site site, String variant, BlockPos target)
            throws ReflectiveOperationException {
        if (!WarTechProvider.verified() || !runtime.data().canUseSite(site.id)
                || !StationedDefenseCrew.missileCrewReady(world, site)) return null;
        Entity selected = null;
        for (Entity entity : liveVehicles.values()) {
            if (entity.world != world || entity.isDead || entity.isBeingRidden() || !entity.isAddedToWorld()
                    || !site.bounds.contains(entity.getPosition())
                    || !(entity instanceof WarTechProvider.LinkedMlrs)) continue;
            SimulationData.Asset asset = runtime.activeAsset(entity);
            if (asset == null || !site.id.equals(asset.siteId) || !site.owner.equals(asset.owner)
                    || !site.owner.equals(Vehicle.team(entity))) continue;
            Class<?> type = entity.getClass();
            if (!variant.equals(String.valueOf(type.getMethod("modernProfile").invoke(entity)))
                    || (Integer) type.getMethod("loadedCount").invoke(entity) <= 0
                    || (Integer) type.getMethod("getQueuedShots").invoke(entity) != 0
                    || ((com.wartec.wartecmod.port.entity.EntityModernVehicle) entity).getLegacySelectedPayload() != 0
                    || !WarTechProvider.acceptsMlrsTarget(entity, target)) continue;
            if (selected == null || entity.getUniqueID().compareTo(selected.getUniqueID()) < 0) selected = entity;
        }
        return selected;
    }

    void report(WorldServer world, EntityLiving witness, Entity source) {
        SiteSettings policy = settings.get();
        if (policy.reportRecipientLimit == 0) return;
        SimulationData.Asset actor = activeTechguns(witness);
        Radio radio = actor == null ? null : radios.get(actor.siteId);
        if (radio == null || source == null || source.world != world || !witness.canEntityBeSeen(source)) return;
        SimulationData.Asset sourceAsset = runtime.activeAsset(source);
        if (sourceAsset != null && actor.owner.equals(sourceAsset.owner)) return;
        long now = world.getTotalWorldTime();
        int range = radio.mapping.reportRange;
        boolean linked = policy.crossSiteReports && radio.powered(world);
        int delivered = 0;
        for (EntityLiving other : world.getEntities(EntityLiving.class, entity -> entity != null && entity != witness
                && entity.isEntityAlive() && entity.getClass().getName().startsWith("techguns.entities.npcs."))) {
            SimulationData.Asset recipient = activeTechguns(other);
            if (recipient == null || !actor.owner.equals(recipient.owner)) continue;
            Radio destination = radios.get(recipient.siteId);
            if (destination == null) continue;
            if (actor.siteId.equals(recipient.siteId)) {
                if (other.getDistanceSq(witness) > range * range) continue;
            } else if (!linked || radio.mapping.autonomy != RcSiteConfig.Autonomy.LINKED
                    || destination.mapping.autonomy != RcSiteConfig.Autonomy.LINKED
                    || !radio.mapping.link.equals(destination.mapping.link) || !destination.powered(world)
                    || !withinRadioRange(radio.dimension, radio.anchor, range, destination.dimension,
                    destination.anchor, destination.mapping.reportRange)
                    || !withinRadioCoverage(witness.posX, witness.posY, witness.posZ, radio.anchor, range)
                    || !withinRadioCoverage(other.posX, other.posY, other.posZ, destination.anchor,
                    destination.mapping.reportRange)) {
                continue;
            }
            runtime.receiveActorReport(other.getUniqueID(), source.getUniqueID(), source.getPosition(),
                    now + Math.min(radio.mapping.reportTicks, destination.mapping.reportTicks));
            if (++delivered >= policy.reportRecipientLimit) break;
        }
    }

    boolean linksDefense(WorldServer world, SimulationData.Site leftSite, RcSiteConfig.Site leftMapping,
                         SimulationData.Site rightSite, RcSiteConfig.Site rightMapping) {
        if (!settings.get().crossSiteReports || leftMapping.autonomy != RcSiteConfig.Autonomy.LINKED
                || rightMapping.autonomy != RcSiteConfig.Autonomy.LINKED || leftMapping.link.isEmpty()
                || !leftMapping.link.equals(rightMapping.link)) return false;
        Radio left = radios.get(leftSite.id);
        Radio right = radios.get(rightSite.id);
        return left != null && right != null && left.powered(world) && right.powered(world)
                && withinRadioRange(left.dimension, left.anchor, left.mapping.reportRange,
                right.dimension, right.anchor, right.mapping.reportRange);
    }

    boolean canRelayContact(WorldServer world, String faction, BlockPos source, BlockPos recipient) {
        SimulationData.Site left = runtime.data().findSite(world.provider.getDimension(), source);
        SimulationData.Site right = runtime.data().findSite(world.provider.getDimension(), recipient);
        if (left == null || right == null || !faction.equals(left.owner) || !faction.equals(right.owner)
                || !runtime.data().canUseSite(left.id) || !runtime.data().canUseSite(right.id)
                || !runtime.data().serviceAvailable(left.id) || !runtime.data().serviceAvailable(right.id)) return false;
        Radio from = radios.get(left.id), to = radios.get(right.id);
        return from != null && to != null && linksDefense(world, left, from.mapping, right, to.mapping)
                && withinRadioCoverage(source.getX() + .5, source.getY() + .5, source.getZ() + .5, from.anchor, from.mapping.reportRange)
                && withinRadioCoverage(recipient.getX() + .5, recipient.getY() + .5, recipient.getZ() + .5, to.anchor, to.mapping.reportRange);
    }

    private SimulationData.Asset activeTechguns(Entity entity) {
        SimulationData.Asset asset = runtime.activeAsset(entity);
        if (asset == null || asset.registryId == null || !asset.registryId.startsWith("techguns:")) return null;
        FactionActorRecord actor = runtime.data().getActor(asset.id);
        SimulationData.Site site = runtime.data().getSite(asset.siteId);
        return actor != null && site != null && site.owner.equals(asset.owner)
                && runtime.data().canUseSite(site.id) ? asset : null;
    }

    private static boolean clear(WorldServer world, Entity entity, BlockPos pos, boolean ground) {
        AxisAlignedBB box = entity.getEntityBoundingBox();
        int minX = (int) Math.floor(box.minX), minZ = (int) Math.floor(box.minZ);
        int maxX = (int) Math.floor(box.maxX), maxZ = (int) Math.floor(box.maxZ);
        SiteBounds area = new SiteBounds(world.provider.getDimension(),
                new BlockPos(minX, box.minY, minZ), new BlockPos(maxX, box.maxY, maxZ));
        return RegisteredSites.loaded(world, area)
                && (!ground || world.getBlockState(pos.down()).isSideSolid(world, pos.down(), EnumFacing.UP))
                && world.getCollisionBoxes(entity, box).isEmpty()
                && world.getEntitiesWithinAABBExcludingEntity(entity, box).isEmpty()
                && !world.containsAnyLiquid(box);
    }

    private static final class Radio {
        final RcSiteConfig.Site mapping;
        final BlockPos anchor;
        final int dimension;
        final long seen;

        Radio(RcSiteConfig.Site mapping, BlockPos anchor, int dimension, long seen) {
            this.mapping = mapping;
            this.anchor = anchor;
            this.dimension = dimension;
            this.seen = seen;
        }

        boolean powered(WorldServer world) {
            return anchor != null && world.provider.getDimension() == dimension
                    && world.isBlockLoaded(anchor) && !world.isAirBlock(anchor) && world.isBlockPowered(anchor);
        }
    }

    static boolean withinRadioRange(int leftDimension, BlockPos left, int leftRange,
                                    int rightDimension, BlockPos right, int rightRange) {
        if (left == null || right == null || leftDimension != rightDimension || leftRange <= 0 || rightRange <= 0) {
            return false;
        }
        long range = Math.min(leftRange, rightRange);
        return left.distanceSq(right) <= range * range;
    }

    static boolean withinRadioCoverage(double x, double y, double z, BlockPos anchor, int range) {
        if (anchor == null || range <= 0) return false;
        double dx = x - (anchor.getX() + 0.5);
        double dy = y - (anchor.getY() + 0.5);
        double dz = z - (anchor.getZ() + 0.5);
        return dx * dx + dy * dy + dz * dz <= (double) range * range;
    }

    static final class Vehicle {
        private static final String PREFIX = "com.wartec.wartecmod.port.entity.";
        private static final boolean VERIFIED = WarTechProvider.verified();

        static boolean verified() { return VERIFIED; }

        static boolean available(RcSiteConfig.Slot slot) {
            if (!VERIFIED) return false;
            try {
                if (slot.waypoint != null) return ParkedVehicleAccess.Guarded.class.isAssignableFrom(drone());
                Class<?> vehicle;
                if (WarTechProvider.isLegacyDefenseType(slot.type)) {
                    vehicle = legacyClass(slot.type);
                } else {
                    Class.forName(PREFIX + "ModernVehicleProfile").getField(slot.type);
                    vehicle = Class.forName(PREFIX + "EntityModernVehicle");
                }
                return ParkedVehicleAccess.Guarded.class.isAssignableFrom(vehicle)
                        && ParkedVehicleAccess.DefenseGuarded.class.isAssignableFrom(vehicle);
            } catch (ReflectiveOperationException | LinkageError unavailable) {
                return false;
            }
        }

        static Entity create(WorldServer world, RcSiteConfig.Slot slot, String faction)
                throws ReflectiveOperationException {
            Entity entity;
            if (slot.waypoint != null) {
                entity = (Entity) drone().getConstructor(World.class).newInstance(world);
            } else if (WarTechProvider.isLegacyDefenseType(slot.type)) {
                entity = (Entity) legacyClass(slot.type).getConstructor(World.class).newInstance(world);
                String visual = "RADAR_TRUCK".equals(slot.type) ? "mobile_radar_truck"
                        : "S400_RADAR".equals(slot.type) ? "s400_long_range_radar" : "mobile_air_defense";
                entity.getClass().getMethod("setVisual", String.class, int.class).invoke(entity,
                        "deployment/" + visual, "PANTSIR_S2".equals(slot.type) ? 1 : 0);
            } else {
                Class<?> profiles = Class.forName(PREFIX + "ModernVehicleProfile");
                entity = (Entity) Class.forName(PREFIX + "EntityModernVehicle")
                        .getConstructor(World.class, profiles).newInstance(world, profiles.getField(slot.type).get(null));
            }
            entity.getClass().getMethod("setOwnerTeam", String.class).invoke(entity, faction);
            return entity;
        }

        static void configureRecon(Entity entity, BlockPos waypoint, String faction) throws ReflectiveOperationException {
            WarTechProvider.configureRecon(entity, waypoint, faction);
        }

        static boolean launchRecon(Entity entity) throws ReflectiveOperationException {
            // This faction-owned aircraft has no player pilot. Use the pinned server takeoff
            // path, which prepares its native chunk ticket and validates the configured mission.
            return WarTechProvider.launchRecon(entity);
        }

        static void supply(Entity entity, RcSiteConfig.Slot slot) throws ReflectiveOperationException {
            if (slot.initialPower > 0) {
                int capacity = (Integer) entity.getClass().getMethod("getEnergyCapacity").invoke(entity);
                entity.getClass().getMethod("setLegacyPower", int.class).invoke(entity, Math.min(slot.initialPower, capacity));
            }
            if (slot.interceptors == 0 && slot.ammunition == 0) return;
            Item ammo;
            if (WarTechProvider.legacyDefenseType(entity) != null) {
                ammo = "TOR_M1".equals(slot.type)
                        ? com.wartec.wartecmod.port.content.WarTechContent.ITEM_MISSILE_ANTI_AIR_TIER_2
                        : com.wartec.wartecmod.port.content.WarTechContent.ITEM_MISSILE_ANTI_AIR_TIER_1;
            } else {
                Object profile = entity.getClass().getMethod("modernProfile").invoke(entity);
                ammo = (Item) profile.getClass().getMethod("ammunition").invoke(profile);
            }
            IInventory inventory = (IInventory) entity;
            if (slot.interceptors > 0 || slot.ammunition > 0) {
                if (ammo == null) throw new IllegalStateException("WarTech profile has no registered ammunition");
                int count = 0;
                int required = slot.interceptors + slot.ammunition;
                for (int i = 0; i < inventory.getSizeInventory() && count < required; i++) {
                    ItemStack stack = new ItemStack(ammo);
                    if (inventory.getStackInSlot(i).isEmpty() && inventory.isItemValidForSlot(i, stack)) {
                        inventory.setInventorySlotContents(i, stack);
                        count++;
                    }
                }
                if (count < required) {
                    throw new IllegalStateException("WarTech profile cannot accept its configured ammunition load");
                }
            }
        }

        static String team(Entity entity) {
            if (!VERIFIED || !entity.getClass().getName().startsWith(PREFIX)) return "";
            try {
                return (String) entity.getClass().getMethod("getOwnerTeam").invoke(entity);
            } catch (ReflectiveOperationException unavailable) {
                return "";
            }
        }

        private static Class<?> drone() throws ClassNotFoundException {
            return Class.forName(PREFIX + "EntityCustomUav");
        }

        private static Class<?> legacyClass(String type) throws ClassNotFoundException {
            return Class.forName(PREFIX + "LegacyEntityTypes$" + ("RADAR_TRUCK".equals(type) ? "RadarTruck"
                    : "S400_RADAR".equals(type) ? "S400Radar" : "MobileAirDefense"));
        }
    }
}

