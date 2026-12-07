package com.rdp.militarycore.integration;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.WorldSavedData;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;

public final class RducSpawnerBinding {
    private static final Logger LOG = LogManager.getLogger("rdp-military-core");
    private static final String TEMPLATE = "rdp_military_base_v1";
    private static final String FACTION = "rdp:rduc";
    private static final String FACILITY = "rpuc_forward_base";
    private static final String ENTITY_TYPE = "techguns:armysoldier";
    private static final String JOURNAL_ID = "rdp_military_rc_sites";
    private static final UUID OPERATOR = UUID.nameUUIDFromBytes(
            "rdp:spawner-bridge:rdp_military_base_v1".getBytes(StandardCharsets.UTF_8));
    private static final int MAX_WARNINGS = 128;
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    private RducSpawnerBinding() {
    }

    public static void onSpawn(World world, Entity entity, TileEntity spawner) {
        if (!(world instanceof WorldServer) || entity == null || spawner == null) return;
        ResourceLocation type = EntityList.getKey(entity);
        if (type == null || !ENTITY_TYPE.equals(type.toString())) return;

        WorldServer server = (WorldServer) world;
        if (server.getEntityFromUuid(entity.getUniqueID()) != entity) return;

        FactionCore core = FactionCore.INSTANCE;
        SimulationRuntime runtime = core == null ? null : core.getSimulation();
        if (runtime == null || !runtime.isLoaded() || !runtime.belongsToServer(server)) return;

        BlockPos source = spawner.getPos();
        int dimension = server.provider.getDimension();
        SimulationData.Site site = runtime.data().findSite(dimension, source);
        if (!isCandidateSite(site, dimension, source, entity.getPosition())) return;
        if (!runtime.registeredSites().manualTemplates(dimension).contains(TEMPLATE)) {
            warnOnce(site.id, "manual-template-disabled",
                    "RDUC base template is not enabled as a manual-only mapping; spawned actor was not enrolled.");
            return;
        }

        WorldServer overworld = server.getMinecraftServer().getWorld(0);
        if (overworld == null) {
            warnOnce(site.id, "overworld-storage",
                    "RDUC base has no overworld storage; spawned actor was not enrolled.");
            return;
        }
        WorldSavedData saved = overworld.getPerWorldStorage()
                .getOrLoadData(RegisteredSites.Journal.class, JOURNAL_ID);
        if (!(saved instanceof RegisteredSites.Journal)) {
            warnOnce(site.id, "missing-journal",
                    "RDUC base has no saved manual-placement receipt; spawned actor was not enrolled.");
            return;
        }

        String key = "manual/" + TEMPLATE + "/" + dimension + "/" + site.bounds.min.toLong();
        NBTTagCompound binding = ((RegisteredSites.Journal) saved).binding(key);
        if (!matchesBinding(site, binding, dimension, type, source, entity.getPosition())) {
            warnOnce(site.id, "invalid-binding",
                    "RDUC base manual-placement receipt did not match; spawned actor was not enrolled.");
            return;
        }

        if (runtime.activeAsset(entity) != null) return;
        try {
            runtime.enrollLoadedActor(entity, site.id, FACTION, "guard", OPERATOR)
                    .whenComplete((actor, failure) -> {
                        if (failure != null) {
                            LOG.error("Could not enroll Techguns spawner actor {} at RDUC site {}.",
                                    entity.getUniqueID(), site.id, unwrap(failure));
                        } else {
                            LOG.info("Enrolled Techguns Army Soldier {} at RDUC site {} with receipt {}.",
                                    entity.getUniqueID(), site.id, actor);
                        }
                    });
        } catch (RuntimeException failure) {
            LOG.error("Could not enroll Techguns spawner actor {} at RDUC site {}.",
                    entity.getUniqueID(), site.id, failure);
        }
    }

    static boolean isCandidateSite(SimulationData.Site site, int dimension,
                                   BlockPos source, BlockPos spawned) {
        if (site == null || source == null || spawned == null) return false;
        int width = site.bounds.max.getX() - site.bounds.min.getX() + 1;
        int height = site.bounds.max.getY() - site.bounds.min.getY() + 1;
        int depth = site.bounds.max.getZ() - site.bounds.min.getZ() + 1;
        return matchesSite(site.owner, site.archetype, site.bounds.dimension, dimension,
                width, height, depth, site.bounds.contains(source), site.bounds.contains(spawned));
    }

    static boolean matchesBinding(SimulationData.Site site, NBTTagCompound binding, int dimension,
                                  ResourceLocation entityType, BlockPos source, BlockPos spawned) {
        if (site == null || binding == null || entityType == null
                || !isCandidateSite(site, dimension, source, spawned)) {
            return false;
        }
        return isTargetEntityType(entityType.toString())
                && binding.hasKey("Manual", 1)
                && binding.hasKey("Dimension", 3)
                && binding.hasKey("Origin", 4)
                && binding.hasUniqueId("Facility")
                && binding.hasUniqueId("Placement")
                && binding.hasKey("Template", 8)
                && binding.hasKey("Faction", 8)
                && binding.hasKey("Archetype", 8)
                && matchesReceipt(binding.getBoolean("Manual"), binding.getInteger("Dimension"), dimension,
                binding.getLong("Origin"), site.bounds.min.toLong(),
                binding.hasUniqueId("Facility") && site.id.equals(binding.getUniqueId("Facility")),
                binding.hasUniqueId("Placement"), binding.getString("Template"),
                binding.getString("Faction"), binding.getString("Archetype"));
    }

    static boolean matchesSite(String owner, String archetype, int siteDimension, int dimension,
                               int width, int height, int depth, boolean sourceInside, boolean spawnedInside) {
        return FACTION.equals(owner) && FACILITY.equals(archetype)
                && siteDimension == dimension && sourceInside && spawnedInside
                && width == 88 && height == 38 && depth == 114;
    }

    static boolean matchesReceipt(boolean manual, int bindingDimension, int dimension,
                                  long bindingOrigin, long siteOrigin,
                                  boolean sameFacility, boolean hasPlacement, String template,
                                  String faction, String archetype) {
        return manual && bindingDimension == dimension && bindingOrigin == siteOrigin && sameFacility && hasPlacement
                && TEMPLATE.equals(template) && FACTION.equals(faction) && FACILITY.equals(archetype);
    }

    static boolean isTargetEntityType(String entityType) {
        return ENTITY_TYPE.equals(entityType);
    }

    private static void warnOnce(UUID site, String reason, String message) {
        String key = site + "/" + reason;
        if (WARNED.size() < MAX_WARNINGS && WARNED.add(key)) LOG.warn("{} Site {}.", message, site);
    }

    private static Throwable unwrap(Throwable failure) {
        return failure instanceof CompletionException && failure.getCause() != null
                ? failure.getCause() : failure;
    }
}
