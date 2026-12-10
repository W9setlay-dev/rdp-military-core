package com.rdp.militarycore.simulation;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import org.junit.Test;
import java.util.UUID;
import static org.junit.Assert.*;

public class DefenseTerritoryTest {
    @Test
    public void foreignOverlapVetoSurvivesSerializationEvenWhenOwnerIsAmbiguous() {
        TerritoryRegistry registry = claims("rdp:rduc", "rdp:chaos_insurgency");
        BlockPos position = new BlockPos(-1, 240, -1);
        assertNull(registry.ownerAt(0, position));
        assertFalse(registry.allowsAirspace(0, position, "rdp:rduc"::equals));
        TerritoryRegistry reopened = new TerritoryRegistry(TerritoryRegistry.DATA_NAME);
        reopened.readFromNBT(registry.writeToNBT(new NBTTagCompound()));
        assertFalse(reopened.allowsAirspace(0, position, "rdp:rduc"::equals));
        assertTrue(reopened.allowsAirspace(0, new BlockPos(0, 240, -1), "rdp:rduc"::equals));
        assertTrue(reopened.allowsAirspace(1, position, "rdp:rduc"::equals));
    }

    @Test
    public void alliedOverlapPermitsDefenseWithoutChangingTerritorialOwner() {
        TerritoryRegistry registry = claims("rdp:rduc", "rdp:local_military_group");
        BlockPos position = new BlockPos(-16, 1, -16);
        assertTrue(registry.allowsAirspace(0, position,
                owner -> owner.equals("rdp:rduc") || owner.equals("rdp:local_military_group")));
        assertNull(registry.ownerAt(0, position));
        assertFalse(registry.allowsAirspace(0, position, "rdp:chaos_insurgency"::equals));
    }

    private static TerritoryRegistry claims(String... owners) {
        NBTTagCompound root = new NBTTagCompound();
        root.setInteger("SchemaVersion", 1);
        NBTTagList rows = new NBTTagList();
        for (String owner : owners) {
            NBTTagCompound row = new NBTTagCompound();
            row.setUniqueId("Site", UUID.randomUUID());
            row.setUniqueId("Receipt", UUID.randomUUID());
            row.setInteger("Dimension", 0);
            row.setInteger("ChunkX", -1);
            row.setInteger("ChunkZ", -1);
            row.setString("Owner", owner);
            rows.appendTag(row);
        }
        root.setTag("ChunkClaims", rows);
        TerritoryRegistry registry = new TerritoryRegistry(TerritoryRegistry.DATA_NAME);
        registry.readFromNBT(root);
        return registry;
    }
}
