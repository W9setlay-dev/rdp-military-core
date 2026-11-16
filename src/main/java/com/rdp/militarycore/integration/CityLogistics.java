package com.rdp.militarycore.integration;

import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SiteBounds;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.Loader;

public final class CityLogistics {
    private CityLogistics() { }

    public static SimulationData.Site discover(WorldServer world, int x, int z, String archetype, String owner) {
        NBTTagCompound facility = facility(world, x, z);
        if (facility.getInteger("Version") != 1) {
            throw new IllegalArgumentException("A provisioned city facility must be loaded at those coordinates");
        }
        return new SimulationData.Site(identity(facility),
                new SiteBounds(world.provider.getDimension(), point(facility, "Min"), point(facility, "Max")),
                archetype, owner, 0);
    }

    public static String route(WorldServer world, SimulationData.Site depot, SimulationData.Site shelter) {
        int dimension = world.provider.getDimension();
        if (depot.bounds.dimension != dimension || shelter.bounds.dimension != dimension) {
            return "DIMENSION_MISMATCH";
        }
        NBTTagCompound source = facility(world, depot.bounds.min.getX() >> 4, depot.bounds.min.getZ() >> 4);
        NBTTagCompound destination = facility(world, shelter.bounds.min.getX() >> 4, shelter.bounds.min.getZ() >> 4);
        if (source.getInteger("Version") != 1 || destination.getInteger("Version") != 1) return "FACILITY_UNLOADED";
        if (!depot.id.equals(identity(source)) || !shelter.id.equals(identity(destination))
                || !"rdp:urban_supply_depot".equals(source.getString("Role"))
                || !"rdp:civil_defense_shelter".equals(destination.getString("Role"))) {
            return "FACILITY_ROLE_MISMATCH";
        }
        if (!world.isBlockPowered(point(source, "Service"))) return "DEPOT_UNPOWERED";
        int[] start = source.getIntArray("Road");
        int[] end = destination.getIntArray("Road");
        if (start.length != 2 || end.length != 2) return "ROAD_ENTRANCE_UNAVAILABLE";
        NBTTagCompound result = invoke("loadedRoadRoute",
                new Class<?>[] {World.class, int.class, int.class, int.class, int.class},
                world, start[0], start[1], end[0], end[1]);
        return result.getString("Status");
    }

    private static NBTTagCompound facility(WorldServer world, int x, int z) {
        if (!Loader.isModLoaded("rdp_lost_cities")) return new NBTTagCompound();
        return invoke("describeLoadedFacility", new Class<?>[] {World.class, int.class, int.class}, world, x, z);
    }

    private static NBTTagCompound invoke(String name, Class<?>[] signature, Object... arguments) {
        try {
            Class<?> owner = Class.forName("rdp.city.CitySites");
            Method method = owner.getMethod(name, signature);
            return (NBTTagCompound) method.invoke(null, arguments);
        } catch (ReflectiveOperationException | LinkageError failure) {
            throw new IllegalArgumentException("The city logistics API is unavailable", failure);
        }
    }

    private static UUID identity(NBTTagCompound site) {
        return UUID.nameUUIDFromBytes(site.getString("Key").getBytes(StandardCharsets.UTF_8));
    }

    private static BlockPos point(NBTTagCompound site, String field) {
        int[] position = site.getIntArray(field);
        if (position.length != 3) throw new IllegalArgumentException("Invalid city facility " + field);
        return new BlockPos(position[0], position[1], position[2]);
    }
}
