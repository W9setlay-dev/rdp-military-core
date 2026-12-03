package com.rdp.militarycore.integration;

import com.rdp.militarycore.simulation.SiteBounds;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.gen.structure.StructureBoundingBox;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/** Optional adapter for the installed Recurrent Complex Volts 1.12.2 placement journal. */
final class RecurrentComplexProvider {
    private final Object registry;
    private final Method lookup;
    private final Method structureSize;
    private final java.lang.reflect.Field generationId;
    private final Method generationType;
    private final Class<?> natural;
    private final Class<?> generator;
    private final Method journal;
    private final Method entries;
    private final Method byId;
    private final Method overlaps;
    private final Method checked;
    private final Class<?> entry;
    private final Method getId;
    private final Method getStructure;
    private final Method getSeed;
    private final Method getBounds;
    private final Method getTransform;
    private final Method completePlacement;
    private final Method chunks;
    private final Class<?> transform;
    private final Method position;
    private final Method facing;

    RecurrentComplexProvider() throws ReflectiveOperationException {
        Class<?> registryClass = rc("world.gen.feature.structure.StructureRegistry");
        registry = registryClass.getField("INSTANCE").get(null);
        lookup = registryClass.getMethod("get", String.class);
        generator = rc("world.gen.feature.StructureGenerator");
        Class<?> data = rc("world.gen.feature.WorldStructureGenerationData");
        journal = data.getMethod("get", World.class);
        entries = data.getMethod("structureEntriesIn", ChunkPos.class);
        byId = data.getMethod("getEntry", UUID.class);
        overlaps = data.getMethod("entriesAt", StructureBoundingBox.class);
        checked = data.getMethod("isChunkCheckedFinal", ChunkPos.class);
        entry = rc("world.gen.feature.WorldStructureGenerationData$StructureEntry");
        generationId = entry.getDeclaredField("generationInfoID");
        generationId.setAccessible(true);
        Class<?> structure = rc("world.gen.feature.structure.Structure");
        generationType = structure.getMethod("generationType", String.class);
        structureSize = structure.getMethod("size");
        natural = rc("world.gen.feature.structure.generic.generation.NaturalGeneration");
        getId = entry.getMethod("getUuid");
        getStructure = entry.getMethod("getStructureID");
        getSeed = entry.getMethod("getSeed");
        getBounds = entry.getMethod("getBoundingBox");
        getTransform = entry.getMethod("getTransform");
        completePlacement = entry.getMethod("preventComplementation");
        chunks = entry.getMethod("rasterize");
        transform = getTransform.getReturnType();
        position = transform.getMethod("apply", BlockPos.class, int[].class);
        facing = transform.getMethod("apply", EnumFacing.class);
    }

    boolean contains(String id) throws ReflectiveOperationException {
        return lookup.invoke(registry, id) != null;
    }

    int[] size(String id) throws ReflectiveOperationException {
        Object structure = lookup.invoke(registry, id);
        if (structure == null) throw new IllegalArgumentException("Unknown RC registry ID " + id);
        return (int[]) structureSize.invoke(structure);
    }

    boolean hasGlassWindow(String id, BlockPos local) throws ReflectiveOperationException {
        Object structure = lookup.invoke(registry, id);
        Class<?> generic = rc("world.gen.feature.structure.generic.GenericStructure");
        if (!generic.isInstance(structure)) return false;
        Method blocks = generic.getMethod("blockCollection");
        Method state = blocks.getReturnType().getMethod("getBlockState", BlockPos.class);
        return Blocks.GLASS.getDefaultState().equals(state.invoke(blocks.invoke(structure), local));
    }

    @SuppressWarnings("unchecked")
    Stream<Object> entries(WorldServer world, ChunkPos chunk) throws ReflectiveOperationException {
        return (Stream<Object>) entries.invoke(journal.invoke(null, world), chunk);
    }

    Placement lookup(WorldServer world, UUID id) throws ReflectiveOperationException {
        Object row = byId.invoke(journal.invoke(null, world), id);
        return entry.isInstance(row) ? read(world, row) : null;
    }

    Placement findPrepared(WorldServer world, String id, SiteBounds bounds, long seed)
            throws ReflectiveOperationException {
        StructureBoundingBox box = new StructureBoundingBox(bounds.min.getX(), bounds.min.getY(), bounds.min.getZ(),
                bounds.max.getX(), bounds.max.getY(), bounds.max.getZ());
        Placement receipt = find(world, id, box, seed);
        return receipt != null && receipt.complete ? receipt : null;
    }

    boolean hasPlacementIn(WorldServer world, SiteBounds bounds) throws ReflectiveOperationException {
        StructureBoundingBox box = new StructureBoundingBox(bounds.min.getX(), bounds.min.getY(), bounds.min.getZ(),
                bounds.max.getX(), bounds.max.getY(), bounds.max.getZ());
        try (Stream<?> touching = (Stream<?>) overlaps.invoke(journal.invoke(null, world), box)) {
            return touching.findAny().isPresent();
        }
    }

    Placement generate(WorldServer world, String id, BlockPos origin, long seed)
            throws ReflectiveOperationException {
        Object request = generator.getConstructor().newInstance();
        generator.getMethod("world", WorldServer.class).invoke(request, world);
        generator.getMethod("structureID", String.class).invoke(request, id);
        generator.getMethod("lowerCoord", BlockPos.class).invoke(request, origin);
        generator.getMethod("seed", Long.class).invoke(request, seed);
        generator.getMethod("transform", transform).invoke(request, transform.getField("ORIGINAL").get(null));
        generator.getMethod("memorize", boolean.class).invoke(request, true);
        generator.getMethod("allowOverlaps", boolean.class).invoke(request, false);
        StructureBoundingBox box = (StructureBoundingBox)
                ((Optional<?>) generator.getMethod("boundingBox").invoke(request))
                        .orElseThrow(() -> new IllegalArgumentException("RC could not resolve the footprint"));
        Placement prior = find(world, id, box, seed);
        if (prior != null) return prior;
        try (Stream<?> touching = (Stream<?>) overlaps.invoke(journal.invoke(null, world), box)) {
            if (touching.findAny().isPresent()) throw new IllegalArgumentException("RC footprint overlaps a saved placement");
        }
        Object result = generator.getMethod("generate").invoke(request);
        Method succeeded = rc("world.gen.feature.StructureGenerator$GenerationResult").getMethod("succeeded");
        if (!(Boolean) succeeded.invoke(result)) throw new IllegalArgumentException("RC declined placement: " + result);
        Placement created = find(world, id, box, seed);
        if (created == null || !created.complete) throw new IllegalStateException("RC placement lacks a completed journal entry");
        return created;
    }

    private Placement find(WorldServer world, String id, StructureBoundingBox box, long seed)
            throws ReflectiveOperationException {
        try (Stream<?> touching = (Stream<?>) overlaps.invoke(journal.invoke(null, world), box)) {
            for (Object row : touching.toArray()) {
                if (entry.isInstance(row) && id.equals(getStructure.invoke(row))
                        && seed == (Long) getSeed.invoke(row)
                        && Arrays.equals(box.toNBTTagIntArray().getIntArray(),
                        ((StructureBoundingBox) getBounds.invoke(row)).toNBTTagIntArray().getIntArray())) {
                    return read(world, row);
                }
            }
        }
        return null;
    }

    boolean matchesNatural(Object row, String id) throws ReflectiveOperationException {
        if (!id.equals(getStructure.invoke(row))) return false;
        String key = (String) generationId.get(row);
        return key != null && !key.isEmpty()
                && natural.isInstance(generationType.invoke(lookup.invoke(registry, id), key));
    }

    boolean matchesManual(Object row, String id) throws ReflectiveOperationException {
        return matchesManual((String) getStructure.invoke(row), (String) generationId.get(row), id);
    }

    boolean matchesManual(WorldServer world, UUID id, String expectedStructureId)
            throws ReflectiveOperationException {
        Object row = byId.invoke(journal.invoke(null, world), id);
        return entry.isInstance(row) && matchesManual(row, expectedStructureId);
    }

    static boolean matchesManual(String structureId, String generationInfoId, String expectedStructureId) {
        return expectedStructureId.equals(structureId)
                && (generationInfoId == null || generationInfoId.isEmpty());
    }

    Placement read(WorldServer world, Object row) throws ReflectiveOperationException {
        StructureBoundingBox box = (StructureBoundingBox) getBounds.invoke(row);
        SiteBounds bounds = new SiteBounds(world.provider.getDimension(),
                new BlockPos(box.minX, box.minY, box.minZ), new BlockPos(box.maxX, box.maxY, box.maxZ));
        boolean complete = (Boolean) completePlacement.invoke(row);
        if (!complete) {
            Object data = journal.invoke(null, world);
            complete = true;
            for (Object chunk : (Set<?>) chunks.invoke(row)) {
                if (!(Boolean) checked.invoke(data, chunk)) {
                    complete = false;
                    break;
                }
            }
        }
        return new Placement((UUID) getId.invoke(row), (String) getStructure.invoke(row), bounds,
                getTransform.invoke(row), complete);
    }

    BlockPos position(Placement placement, BlockPos local, int[] size) throws ReflectiveOperationException {
        return placement.bounds.min.add((BlockPos) position.invoke(placement.transform, local, size));
    }

    EnumFacing facing(Placement placement, EnumFacing local) throws ReflectiveOperationException {
        return (EnumFacing) facing.invoke(placement.transform, local);
    }

    private static Class<?> rc(String type) throws ClassNotFoundException {
        return Class.forName("ivorius.reccomplex." + type);
    }

    static final class Placement {
        final UUID id;
        final String template;
        final SiteBounds bounds;
        final Object transform;
        final boolean complete;

        Placement(UUID id, String template, SiteBounds bounds, Object transform, boolean complete) {
            this.id = id;
            this.template = template;
            this.bounds = bounds;
            this.transform = transform;
            this.complete = complete;
        }
    }
}

