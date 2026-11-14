package com.rdp.militarycore.integration;

import com.rdp.militarycore.claims.ClaimRegistry;
import com.rdp.militarycore.config.ConfigSnapshot;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import com.rdp.militarycore.simulation.SiteBounds;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Reads committed placement receipts. The provider retains ownership of world writes. */
public final class StructurePlacementBridge {
    private static final Logger LOGGER = LogManager.getLogger("rdp_military_placement");
    private static final String FARMSTEAD = "rdp.site.nearby_farmstead";
    private static final String OLD_FACTORY = "rdp.site.old_factory";
    private static final int PAGE_SIZE = 2;
    private final Map<Integer, Integer> offsets = new HashMap<>();
    private Method replay;
    private String health;

    public StructurePlacementBridge() {
        try {
            Class<?> provider = Class.forName("com.rdp.chunkrewriter.api.AuthoredStructureAPI", false,
                    StructurePlacementBridge.class.getClassLoader());
            Method found = provider.getMethod("committedPlacements", World.class, int.class, int.class);
            if (found.getReturnType() != NBTTagCompound.class
                    || !java.lang.reflect.Modifier.isStatic(found.getModifiers())) {
                throw new NoSuchMethodException("Invalid placement receipt signature");
            }
            replay = found;
            health = "degraded: receipt API detected, awaiting runtime acceptance";
        } catch (ReflectiveOperationException | LinkageError failure) {
            health = "disabled: committed placement receipt API unavailable";
        }
        LOGGER.info("Structure placement bridge {}", health);
    }

    public String health() {
        return health;
    }

    public void tick(WorldServer world, SimulationRuntime runtime, ConfigSnapshot config) {
        SimulationData data = runtime.data();
        if (replay == null || config == null || data.getReadError() != null || data.requiresMigration()) {
            return;
        }
        int dimension = world.provider.getDimension();
        int offset = offsets.getOrDefault(dimension, 0);
        if (offset == 0 && world.getTotalWorldTime() % 200 != 0) {
            return;
        }
        try {
            NBTTagCompound page = (NBTTagCompound) replay.invoke(null, world, offset, PAGE_SIZE);
            if (!page.hasKey("version", 3) || page.getInteger("version") != 1
                    || !page.hasKey("next", 3) || !page.hasKey("receipts", 9)) {
                throw new IllegalArgumentException("Invalid committed placement page");
            }
            int next = page.getInteger("next");
            NBTTagList rows = page.getTagList("receipts", 10);
            if ((next != 0 && (next <= offset || next > 256)) || rows.tagCount() > PAGE_SIZE
                    || ((NBTTagList) page.getTag("receipts")).tagCount() != rows.tagCount()) {
                throw new IllegalArgumentException("Invalid committed placement replay bounds");
            }
            for (int i = 0; i < rows.tagCount(); i++) {
                NBTTagCompound receipt = rows.getCompoundTagAt(i);
                SimulationData.Site site = OLD_FACTORY.equals(receipt.getString("template"))
                        ? oldFactory(receipt, dimension, config) : farmstead(receipt, dimension, config);
                if (site == null || data.getSite(site.id) != null
                        || ClaimRegistry.get(world).intersects(site.bounds)) {
                    continue;
                }
                runtime.submit(() -> data.registerSite(site)).thenAccept(result -> {
                    LOGGER.info("Placement {} template {} dimension {} claim result {}", site.id,
                            receipt.getString("template"),
                            dimension, result);
                    if (result == SimulationData.Registration.CONFLICT) offsets.put(dimension, next);
                });
                return;
            }
            offsets.put(dimension, next);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            replay = null;
            health = "disabled: committed placement replay failed";
            LOGGER.error("Structure placement bridge disabled at dimension {} offset {}", dimension, offset, failure);
        }
    }

    static SimulationData.Site farmstead(NBTTagCompound tag, int dimension, ConfigSnapshot config) {
        if (!FARMSTEAD.equals(tag.getString("template"))) {
            return null;
        }
        if (tag.getInteger("version") != 1 || !tag.hasUniqueId("structure")
                || !tag.hasKey("dimension", 3) || tag.getInteger("dimension") != dimension) {
            throw new IllegalArgumentException("Invalid farmstead receipt identity");
        }
        ConfigSnapshot.Facility facility = config.facilities.get("civilian_shelter");
        if (facility == null || !"civilian_settlements".equals(facility.owner)) {
            return null;
        }
        SiteBounds bounds = new SiteBounds(dimension, position(tag, "min"), position(tag, "max"));
        NBTTagList markers = tag.getTagList("markers", 10);
        for (int i = 0; i < markers.tagCount(); i++) {
            NBTTagCompound marker = markers.getCompoundTagAt(i);
            if ("minecraft:bookshelf".equals(marker.getString("id")) && bounds.contains(position(marker, "pos"))) {
                UUID id = tag.getUniqueId("structure");
                return new SimulationData.Site(id, bounds, "civilian_shelter", "rdp:civilian_settlements", 0);
            }
        }
        return null;
    }

    private static SimulationData.Site oldFactory(NBTTagCompound tag, int dimension, ConfigSnapshot config) {
        if (tag.getInteger("version") != 1 || !tag.hasUniqueId("structure") || !tag.hasKey("dimension", 3)
                || tag.getInteger("dimension") != dimension) {
            throw new IllegalArgumentException("Invalid old factory receipt identity");
        }
        ConfigSnapshot.Facility facility = config.facilities.get("rpuc_manufacturing");
        if (facility == null || !"rpuc".equals(facility.owner)) return null;
        SiteBounds bounds = new SiteBounds(dimension, position(tag, "min"), position(tag, "max"));
        return new SimulationData.Site(tag.getUniqueId("structure"), bounds, "rpuc_manufacturing", "rdp:rpuc", 0);
    }

    private static BlockPos position(NBTTagCompound tag, String key) {
        int[] value = tag.getIntArray(key);
        if (value.length != 3) {
            throw new IllegalArgumentException("Invalid placement position " + key);
        }
        return new BlockPos(value[0], value[1], value[2]);
    }
}
