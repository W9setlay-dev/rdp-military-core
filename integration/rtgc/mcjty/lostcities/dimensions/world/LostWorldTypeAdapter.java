package mcjty.lostcities.dimensions.world;

import java.lang.reflect.Constructor;
import mcjty.lostcities.api.IChunkPrimerFactory;
import net.minecraft.world.World;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.BiomeProvider;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraft.world.storage.WorldInfo;
import rtg.world.gen.ChunkGeneratorRTG;

/** Compatibility replacement for the pinned Lab Lost Cities Reanimated binary. */
public class LostWorldTypeAdapter extends LostWorldType {
    private final String otherWorldtype;

    public LostWorldTypeAdapter(String otherWorldtype) {
        super("lc_" + otherWorldtype);
        this.otherWorldtype = otherWorldtype;
    }

    @Override
    public IChunkGenerator getChunkGenerator(World world, String options) {
        WorldInfo info = world.func_72912_H();
        WorldType original = info.func_76067_t();
        WorldType adapted = target();
        IChunkGenerator generator;
        try {
            info.func_76085_a(adapted);
            generator = adapted.getChunkGenerator(world, options);
        } finally {
            info.func_76085_a(original);
        }
        if (generator instanceof IChunkPrimerFactory) {
            return new LostCityChunkGenerator(world, (IChunkPrimerFactory) generator);
        }
        if ("rtgc".equals(otherWorldtype) && generator instanceof ChunkGeneratorRTG) {
            return new LostCityChunkGenerator(world, existingRtgcPrimer(world, (ChunkGeneratorRTG) generator));
        }
        throw new IllegalArgumentException("Adapted world type " + otherWorldtype + " must implement IChunkPrimerFactory");
    }

    private static IChunkPrimerFactory existingRtgcPrimer(World world, ChunkGeneratorRTG rtgc) {
        try {
            Class<?> adapter = Class.forName("mcjty.lostcities.compat.RtgcTerrain$Adapter");
            Constructor<?> constructor = adapter.getDeclaredConstructor(World.class, ChunkGeneratorRTG.class);
            constructor.setAccessible(true);
            return (IChunkPrimerFactory) constructor.newInstance(world, rtgc);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("The installed Lost Cities RTGC primer adapter could not be initialized", error);
        }
    }

    @Override
    protected BiomeProvider getInternalBiomeProvider(World world) {
        WorldInfo info = world.func_72912_H();
        WorldType original = info.func_76067_t();
        WorldType adapted = target();
        try {
            info.func_76085_a(adapted);
            return adapted.getBiomeProvider(world);
        } finally {
            info.func_76085_a(original);
        }
    }

    private WorldType target() {
        for (WorldType type : WorldType.field_77139_a) {
            if (type != null && otherWorldtype.equals(type.func_77127_a())) return type;
        }
        throw new IllegalArgumentException("Missing adapted world type " + otherWorldtype);
    }
}
