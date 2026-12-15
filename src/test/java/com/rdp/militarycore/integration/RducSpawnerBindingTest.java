package com.rdp.militarycore.integration;

import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SiteBounds;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import org.junit.Test;
import java.util.UUID;
import static org.junit.Assert.*;

public final class RducSpawnerBindingTest {
    private static final BlockPos SOURCE = new BlockPos(3, 64, 3);
    private static final BlockPos SPAWN = new BlockPos(4, 64, 4);

    @Test public void acceptsAnyFactionStructureWithoutTemplateFacilityOrSizeRestrictions() {
        for (String faction : new String[]{"rdp:rduc", "rdp:chaos_insurgency", "rdp:local_military_group", "rdp:civilian_settlements"}) {
            assertTrue(RducSpawnerBinding.matchesSite(site(faction, 0), 0, SOURCE, SPAWN));
            assertTrue(RducSpawnerBinding.matchesSite(site(faction, -1), -1, SOURCE, SPAWN));
        }
    }

    @Test public void requiresBothSourceAndSpawnInsideTheSameOwnedStructureAndDimension() {
        SimulationData.Site site = site("rdp:rduc", 0);
        BlockPos outside = new BlockPos(40, 64, 3);
        assertFalse(RducSpawnerBinding.matchesSite(null, 0, SOURCE, SPAWN));
        assertFalse(RducSpawnerBinding.matchesSite(site, 1, SOURCE, SPAWN));
        assertFalse(RducSpawnerBinding.matchesSite(site, 0, outside, SPAWN));
        assertFalse(RducSpawnerBinding.matchesSite(site, 0, SOURCE, outside));
        assertFalse(RducSpawnerBinding.matchesSite(site, 0, SOURCE, null));
    }

    @Test public void acceptsAllNativeTechgunsTypesAndRejectsOtherNamespaces() {
        for (String type : new String[]{"armysoldier", "bandit", "commando", "stormtrooper", "attackhelicopter", "zombiesoldier"})
            assertTrue(RducSpawnerBinding.isTargetEntityType("techguns:" + type));
        assertFalse(RducSpawnerBinding.isTargetEntityType("minecraft:zombie"));
        assertFalse(RducSpawnerBinding.isTargetEntityType("other:techguns"));
        assertFalse(RducSpawnerBinding.isTargetEntityType("techguns_extra:bandit"));
        assertFalse(RducSpawnerBinding.isTargetEntityType("techguns:"));
        assertFalse(RducSpawnerBinding.isTargetEntityType(null));
    }

    @Test public void spawnerBindingPersistsAndRefreshesOwnerWithoutTouchingNativeData() {
        TileEntity spawner = new TileEntity() {};
        spawner.getTileData().setInteger("NativeSetting", 27);
        SimulationData.Site site = site("rdp:rduc", 0);
        RducSpawnerBinding.updateBinding(spawner, site);
        NBTTagCompound serialized = spawner.getTileData().copy();
        TileEntity restored = new TileEntity() {};
        restored.getTileData().merge(serialized);
        NBTTagCompound binding = restored.getTileData().getCompoundTag(RducSpawnerBinding.BINDING);
        assertEquals(site.id, binding.getUniqueId("Site"));
        assertEquals("rdp:rduc", binding.getString("Owner"));
        SimulationData.Site captured = new SimulationData.Site(site.id, site.bounds, site.archetype, "rdp:chaos_insurgency", 0);
        RducSpawnerBinding.updateBinding(restored, captured);
        assertEquals("rdp:chaos_insurgency", restored.getTileData().getCompoundTag(RducSpawnerBinding.BINDING).getString("Owner"));
        assertEquals(27, restored.getTileData().getInteger("NativeSetting"));
        RducSpawnerBinding.updateBinding(restored, null);
        assertFalse(restored.getTileData().hasKey(RducSpawnerBinding.BINDING));
        assertEquals(27, restored.getTileData().getInteger("NativeSetting"));
    }

    private static SimulationData.Site site(String faction, int dimension) {
        return new SimulationData.Site(UUID.randomUUID(), new SiteBounds(dimension,
                new BlockPos(0, 60, 0), new BlockPos(15, 70, 15)), "any_facility", faction, 0);
    }
}
