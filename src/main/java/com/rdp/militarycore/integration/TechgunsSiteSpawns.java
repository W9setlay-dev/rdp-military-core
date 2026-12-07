package com.rdp.militarycore.integration;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class TechgunsSiteSpawns extends WorldSavedData {
    private static final String DATA_NAME = "rdp_military_techguns_site_spawns";
    private static final int HELICOPTER_LIMIT = 2;
    private final Map<UUID, Integer> counts = new HashMap<>();

    public TechgunsSiteSpawns(String name) {
        super(name);
    }

    public static SimulationData.Site at(World world, BlockPos spawner) {
        if (!(world instanceof WorldServer) || spawner == null || FactionCore.INSTANCE == null) return null;
        SimulationRuntime runtime = FactionCore.INSTANCE.getSimulation();
        if (runtime == null) return null;
        SimulationData.Site site = runtime.data().findSite(world.provider.getDimension(), spawner);
        return site != null && site.authoredTemplate.startsWith("rdp.site.techguns_") ? site : null;
    }

    public static TechgunsSiteSpawns get(WorldServer world) {
        MapStorage storage = world.getPerWorldStorage();
        TechgunsSiteSpawns data = (TechgunsSiteSpawns) storage.getOrLoadData(TechgunsSiteSpawns.class, DATA_NAME);
        if (data == null) {
            data = new TechgunsSiteSpawns(DATA_NAME);
            storage.setData(DATA_NAME, data);
        }
        return data;
    }

    public boolean atLimit(UUID site) {
        return counts.getOrDefault(site, 0) >= HELICOPTER_LIMIT;
    }

    public void recordSpawn(UUID site) {
        if (atLimit(site)) return;
        counts.merge(site, 1, Integer::sum);
        markDirty();
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        counts.clear();
        NBTTagList rows = tag.getTagList("Sites", 10);
        for (int i = 0; i < rows.tagCount(); i++) {
            NBTTagCompound row = rows.getCompoundTagAt(i);
            int count = row.getInteger("Count");
            if (row.hasUniqueId("Site") && count > 0) {
                counts.merge(row.getUniqueId("Site"), Math.min(count, HELICOPTER_LIMIT), Math::max);
            }
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        NBTTagList rows = new NBTTagList();
        counts.forEach((site, count) -> {
            NBTTagCompound row = new NBTTagCompound();
            row.setUniqueId("Site", site);
            row.setInteger("Count", count);
            rows.appendTag(row);
        });
        tag.setTag("Sites", rows);
        return tag;
    }
}
