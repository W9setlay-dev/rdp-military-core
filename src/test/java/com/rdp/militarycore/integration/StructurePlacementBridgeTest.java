package com.rdp.militarycore.integration;

import com.rdp.militarycore.config.ConfigSnapshot;
import com.rdp.militarycore.config.V2ConfigLoader;
import com.rdp.militarycore.simulation.SimulationData;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.util.UUID;

import static org.junit.Assert.*;

public class StructurePlacementBridgeTest {
    @Rule public TemporaryFolder configuration = new TemporaryFolder();

    @Test
    public void recognizesOnlyTheAuthoredFarmsteadWithAValidMarker() throws IOException {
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
        SimulationData.Site site = StructurePlacementBridge.farmstead(receipt, -1, config);
        assertEquals(id, site.id);
        assertEquals("rdp:civilian_settlements", site.owner);
        marker.setIntArray("pos", new int[]{16, 65, 6});
        assertNull(StructurePlacementBridge.farmstead(receipt, -1, config));
        receipt.setString("template", "rdp.site.foundation_field_station");
        assertNull(StructurePlacementBridge.farmstead(receipt, -1, config));
    }
}
