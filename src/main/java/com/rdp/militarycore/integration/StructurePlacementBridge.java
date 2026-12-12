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
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Reads committed placement receipts. The provider retains ownership of world writes. */
public final class StructurePlacementBridge {
    private static final Logger LOGGER = LogManager.getLogger("rdp_military_placement");
    private static final int PAGE_SIZE = 1;
    private final Map<Integer, Integer> offsets = new HashMap<>();
    private Method replay;
    private String health;

    public StructurePlacementBridge() {
        try {
            Class<?> provider = Class.forName("com.rdp.chunkrewriter.api.AuthoredStructureAPI", false,
                    StructurePlacementBridge.class.getClassLoader());
            Method found = provider.getMethod("committedPlacements", World.class, int.class, int.class);
            if (found.getReturnType() != NBTTagCompound.class || !Modifier.isStatic(found.getModifiers())) {
                throw new NoSuchMethodException("Invalid placement receipt signature");
            }
            replay = found;
            health = "degraded: receipt API detected, awaiting runtime acceptance";
        } catch (ReflectiveOperationException | LinkageError failure) {
            try {
                Class<?> rcData = Class.forName(
                        "ivorius.reccomplex.world.gen.feature.WorldStructureGenerationData",
                        false, StructurePlacementBridge.class.getClassLoader());
                rcData.getMethod("get", World.class);
                rcData.getMethod("structureEntriesIn", net.minecraft.util.math.ChunkPos.class);
                health = "degraded: Recurrent Complex Volts journal detected; Rewriter replay API unavailable";
            } catch (ReflectiveOperationException | LinkageError rcFailure) {
                health = "disabled: committed placement and Recurrent Complex receipt APIs unavailable";
            }
        }
        LOGGER.info("Structure placement bridge {}", health);
    }

    public String health() {
        return health;
    }

    public void tick(WorldServer world, SimulationRuntime runtime, ConfigSnapshot config) {
        SimulationData data = runtime.data();
        if (replay == null || config == null || data.getReadError() != null || data.requiresMigration()) return;

        int dimension = world.provider.getDimension();
        int offset = offsets.getOrDefault(dimension, 0);
        if (offset == 0 && world.getTotalWorldTime() % 200 != 0) return;

        try {
            NBTTagCompound page = (NBTTagCompound) replay.invoke(null, world, offset, PAGE_SIZE);
            if (!page.hasKey("version", 3) || page.getInteger("version") != 1
                    || !page.hasKey("next", 3) || !page.hasKey("receipts", 9)) {
                throw new IllegalArgumentException("Invalid committed placement page");
            }
            int next = page.getInteger("next");
            NBTTagList rows = page.getTagList("receipts", 10);
            if ((next != 0 && (next != offset + PAGE_SIZE || next > 256)) || rows.tagCount() > PAGE_SIZE
                    || ((NBTTagList) page.getTag("receipts")).tagCount() != rows.tagCount()) {
                throw new IllegalArgumentException("Invalid committed placement replay bounds");
            }
            if (rows.isEmpty()) {
                offsets.put(dimension, next);
                return;
            }
            Placement placement = read(rows.getCompoundTagAt(0), dimension, config);
            if (placement == null) {
                offsets.put(dimension, next);
                return;
            }
            SimulationData.Site prior = data.getSite(placement.site.id);
            if (prior == null ? ClaimRegistry.get(world).intersects(placement.site.bounds)
                    : !prior.authoredTemplate.isEmpty()) {
                offsets.put(dimension, next);
                return;
            }
            runtime.submit(() -> data.registerAuthoredSite(placement.site, placement.template,
                    placement.kind, placement.marker)).thenAccept(result -> {
                offsets.put(dimension, next);
                if (result != SimulationData.Registration.CONFLICT) health = "active: reconciled owner placement";
                LOGGER.info("Placement {} template {} dimension {} marker {} claim result {}",
                        placement.site.id, placement.template, dimension, placement.marker, result);
            });
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            replay = null;
            health = "disabled: committed placement replay failed";
            LOGGER.error("Structure placement bridge disabled at dimension {} offset {}", dimension, offset, failure);
        }
    }

    static Placement read(NBTTagCompound tag, int dimension, ConfigSnapshot config) {
        String template = tag.getString("template");
        switch (template) {
            case "rdp.site.nearby_farmstead":
                return read(tag, dimension, config, template, "civilian_shelter", "civilian_settlements",
                        "minecraft:bookshelf", SimulationData.ZoneKind.PUBLIC, new BlockPos(12, 3, 4),
                        new BlockPos(10, 1, 3));
            case "rdp.site.old_factory":
                return read(tag, dimension, config, template, "rpuc_manufacturing", "rduc",
                        "minecraft:crafting_table", SimulationData.ZoneKind.STAFF, new BlockPos(12, 5, 8),
                        new BlockPos(9, 1, 2));
            default:
                return null;
        }
    }

    private static Placement read(NBTTagCompound tag, int dimension, ConfigSnapshot config, String template,
                                  String archetype, String owner, String markerId, SimulationData.ZoneKind kind,
                                  BlockPos extent, BlockPos markerOffset) {
        if (tag.getInteger("version") != 1 || !tag.hasUniqueId("structure")
                || !tag.hasKey("dimension", 3) || tag.getInteger("dimension") != dimension) {
            throw new IllegalArgumentException("Invalid committed placement identity for " + template);
        }
        ConfigSnapshot.Facility facility = config.facilities.get(archetype);
        if (facility == null || !owner.equals(facility.owner)) return null;
        BlockPos min = position(tag, "min");
        BlockPos max = position(tag, "max");
        if (!min.add(extent).equals(max)) return null;
        SiteBounds bounds = new SiteBounds(dimension, min, max);
        BlockPos marker = min.add(markerOffset);
        NBTTagList markers = tag.getTagList("markers", 10);
        for (int i = 0; i < markers.tagCount(); i++) {
            NBTTagCompound row = markers.getCompoundTagAt(i);
            if (markerId.equals(row.getString("id")) && marker.equals(position(row, "pos"))) {
                UUID id = tag.getUniqueId("structure");
                return new Placement(new SimulationData.Site(id, bounds, archetype, "rdp:" + owner, 0),
                        template, kind, marker);
            }
        }
        return null;
    }

    private static BlockPos position(NBTTagCompound tag, String key) {
        int[] value = tag.getIntArray(key);
        if (value.length != 3) throw new IllegalArgumentException("Invalid placement position " + key);
        return new BlockPos(value[0], value[1], value[2]);
    }

    static final class Placement {
        final SimulationData.Site site;
        final String template;
        final SimulationData.ZoneKind kind;
        final BlockPos marker;

        private Placement(SimulationData.Site site, String template, SimulationData.ZoneKind kind, BlockPos marker) {
            this.site = site;
            this.template = template;
            this.kind = kind;
            this.marker = marker;
        }
    }
}
