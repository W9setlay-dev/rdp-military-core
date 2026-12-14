package com.rdp.militarycore.warfare;

import net.minecraft.nbt.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class SavedListsTest {
    @Test public void wrongElementTypesCannotEraseSavedRecords() {
        NBTTagCompound root = new NBTTagCompound(); root.setInteger("Version", 1);
        NBTTagList strings = new NBTTagList(); strings.appendTag(new NBTTagString("invalid"));
        root.setTag("People", strings); root.setTag("Operations", strings.copy()); root.setTag("Airframes", new NBTTagList());
        root.setTag("Trenches", strings.copy()); root.setTag("Sites", new NBTTagList()); root.setTag("Evidence", strings.copy());
        assertThrows(IllegalArgumentException.class, () -> new PersonnelSavedData("test").readFromNBT(root));
        assertThrows(IllegalArgumentException.class, () -> new StrikeLedgerSavedData("test").readFromNBT(root));
        assertThrows(IllegalArgumentException.class, () -> new PostureRegistry("test").readFromNBT(root));
        assertThrows(IllegalArgumentException.class, () -> FactionWarPolicy.read(root));
    }
}
