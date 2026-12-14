package com.rdp.militarycore.warfare;

import net.minecraft.nbt.*;

/** NBT's typed getter silently returns an empty list for a wrong element type. */
final class SavedLists {
    private SavedLists() {}
    static NBTTagList require(NBTTagCompound root, String name, int elementType) {
        if (!root.hasKey(name, 9)) throw new IllegalArgumentException("Missing list " + name);
        NBTTagList raw = (NBTTagList) root.getTag(name);
        if (raw.tagCount() > 0 && raw.getTagType() != elementType) throw new IllegalArgumentException("Wrong element type for " + name);
        return raw;
    }
}
