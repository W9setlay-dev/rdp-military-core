package com.rdp.militarycore.warfare;

import net.minecraft.nbt.*;
import net.minecraft.util.math.BlockPos;
import org.junit.Test;
import java.util.UUID;
import static org.junit.Assert.*;

public class PostureRegistryTest {
    private NBTTagCompound trench() {
        NBTTagCompound row = new NBTTagCompound(); row.setUniqueId("Id", UUID.randomUUID()); row.setUniqueId("Site", UUID.randomUUID());
        row.setString("Owner", "rdp:rduc"); row.setLong("Min", new BlockPos(0, 62, 0).toLong()); row.setLong("Max", new BlockPos(4, 63, 0).toLong());
        row.setInteger("Cost", 4); row.setString("State", "COMMITTED"); NBTTagList cells = new NBTTagList();
        for (BlockPos position : BlockPos.getAllInBox(new BlockPos(0, 62, 0), new BlockPos(4, 63, 0))) {
            NBTTagCompound cell = new NBTTagCompound(); cell.setLong("Pos", position.toLong()); cell.setInteger("Block", 16); cells.appendTag(cell);
        }
        row.setTag("Original", cells); return row;
    }
    @Test public void reopenPreservesCoverSnapshotAndPostureAndDamageRemovesCover() {
        PostureRegistry data = new PostureRegistry("test"); NBTTagCompound row = trench(); data.record(row);
        data.order(row.getUniqueId("Site"), PostureRegistry.Defense.YELLOW);
        PostureRegistry reopened = new PostureRegistry("test"); reopened.readFromNBT(data.writeToNBT(new NBTTagCompound()));
        assertNotNull(reopened.cover(new BlockPos(2, 62, 0))); assertNull(reopened.cover(new BlockPos(2, 64, 0)));
        assertEquals(PostureRegistry.Defense.YELLOW, reopened.defense(row.getUniqueId("Site"), true));
        assertTrue(reopened.overlaps(new BlockPos(0, 62, 0), new BlockPos(4, 63, 0)));
        row.setString("State", "DAMAGED"); reopened.record(row); assertNull(reopened.cover(new BlockPos(2, 62, 0)));
        assertThrows(IllegalArgumentException.class, () -> reopened.readFromNBT(new NBTTagCompound())); assertNotNull(reopened.find(row.getUniqueId("Id")));
    }
    @Test public void journalCannotOverwriteIdentityOrTerrainSnapshot() {
        PostureRegistry data = new PostureRegistry("test"); NBTTagCompound row = trench(); data.record(row);
        row.getTagList("Original", 10).getCompoundTagAt(0).setInteger("Block", 32);
        assertThrows(IllegalArgumentException.class, () -> data.record(row));
        assertEquals(16, data.find(row.getUniqueId("Id")).getTagList("Original", 10).getCompoundTagAt(0).getInteger("Block"));
    }
}
