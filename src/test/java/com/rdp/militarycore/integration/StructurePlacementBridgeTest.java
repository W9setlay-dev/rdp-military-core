package com.rdp.militarycore.integration;

import com.rdp.militarycore.config.ConfigSnapshot;
import com.rdp.militarycore.config.V2ConfigLoader;
import com.rdp.militarycore.simulation.SimulationData;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.util.UUID;

import static org.junit.Assert.*;

public class StructurePlacementBridgeTest {
    @Rule public TemporaryFolder configuration = new TemporaryFolder();

    @Test
    public void mapsBothAuthoredLayoutsAndRejectsWrongMarkersAndTemplates() throws IOException {
        ConfigSnapshot config = new V2ConfigLoader(configuration.getRoot().toPath()).reload();
        UUID id = new UUID(7, 1);
        NBTTagCompound receipt = new NBTTagCompound();
        receipt.setInteger("version", 1);
        receipt.setInteger("dimension", -1);
        receipt.setUniqueId("structure", id);
        receipt.setString("template", "rdp.site.nearby_farmstead");
        receipt.setIntArray("min", new int[]{3, 64, 3});
        receipt.setIntArray("max", new int[]{15, 67, 7});
        NBTTagCompound marker = new NBTTagCompound();
        marker.setString("id", "minecraft:bookshelf");
        marker.setIntArray("pos", new int[]{13, 65, 6});
        NBTTagList markers = new NBTTagList();
        markers.appendTag(marker);
        receipt.setTag("markers", markers);

        StructurePlacementBridge.Placement farmstead = StructurePlacementBridge.read(receipt, -1, config);
        assertNotNull(farmstead);
        assertEquals(id, farmstead.site.id);
        assertEquals("rdp:civilian_settlements", farmstead.site.owner);
        assertEquals(SimulationData.ZoneKind.PUBLIC, farmstead.kind);
        marker.setIntArray("pos", new int[]{14, 65, 6});
        assertNull(StructurePlacementBridge.read(receipt, -1, config));
        receipt.setString("template", "rdp.site.foundation_field_station");
        assertNull(StructurePlacementBridge.read(receipt, -1, config));

        receipt.setString("template", "rdp.site.old_factory");
        receipt.setIntArray("max", new int[]{15, 69, 11});
        marker.setString("id", "minecraft:crafting_table");
        marker.setIntArray("pos", new int[]{12, 65, 5});
        StructurePlacementBridge.Placement factory = StructurePlacementBridge.read(receipt, -1, config);
        assertNotNull(factory);
        assertEquals("rdp:rduc", factory.site.owner);
        assertEquals(SimulationData.ZoneKind.STAFF, factory.kind);
        assertEquals(new BlockPos(12, 65, 5), factory.marker);
    }
}
