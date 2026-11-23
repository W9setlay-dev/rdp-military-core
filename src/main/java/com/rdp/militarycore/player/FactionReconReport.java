package com.rdp.militarycore.player;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public final class FactionReconReport {
    public static final int MAX_CELLS = 256;
    public static final int MAX_CONTACTS = 64;

    private final int dimension;
    private final long capturedAt;
    private final List<Cell> cells;
    private final List<Contact> contacts;
    private final boolean targetingUnlocked;

    public FactionReconReport(int dimension, long capturedAt, List<Cell> cells, List<Contact> contacts,
                              boolean targetingUnlocked) {
        if (cells.size() > MAX_CELLS || contacts.size() > MAX_CONTACTS) {
            throw new IllegalArgumentException("Recon report exceeds its bounded cell/contact limits.");
        }
        this.dimension = dimension;
        this.capturedAt = capturedAt;
        this.cells = Collections.unmodifiableList(new ArrayList<Cell>(cells));
        this.contacts = Collections.unmodifiableList(new ArrayList<Contact>(contacts));
        this.targetingUnlocked = targetingUnlocked;
    }

    public int getDimension() {
        return dimension;
    }

    public long getCapturedAt() {
        return capturedAt;
    }

    public List<Cell> getCells() {
        return cells;
    }

    public List<Contact> getContacts() {
        return contacts;
    }

    public boolean isTargetingUnlocked() {
        return targetingUnlocked;
    }

    public NBTTagCompound writeToNbt() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("Dimension", dimension);
        tag.setLong("CapturedAt", capturedAt);
        tag.setBoolean("TargetingUnlocked", targetingUnlocked);

        NBTTagList cellTags = new NBTTagList();
        for (Cell cell : cells) {
            cellTags.appendTag(cell.writeToNbt());
        }
        tag.setTag("Cells", cellTags);

        NBTTagList contactTags = new NBTTagList();
        for (Contact contact : contacts) {
            contactTags.appendTag(contact.writeToNbt());
        }
        tag.setTag("Contacts", contactTags);
        return tag;
    }

    public static FactionReconReport readFromNbt(NBTTagCompound tag) {
        Objects.requireNonNull(tag, "tag");
        if (!tag.hasKey("Dimension", 3) || !tag.hasKey("CapturedAt", 4)
                || !tag.hasKey("Cells", 9) || !tag.hasKey("Contacts", 9)) {
            throw new IllegalArgumentException("Invalid faction recon report NBT.");
        }
        NBTTagList cellTags = tag.getTagList("Cells", 10);
        NBTTagList contactTags = tag.getTagList("Contacts", 10);
        if (cellTags.tagCount() > MAX_CELLS || contactTags.tagCount() > MAX_CONTACTS) {
            throw new IllegalArgumentException("Recon report exceeds its bounded cell/contact limits.");
        }

        List<Cell> cells = new ArrayList<Cell>(cellTags.tagCount());
        for (int index = 0; index < cellTags.tagCount(); index++) {
            cells.add(Cell.readFromNbt(cellTags.getCompoundTagAt(index)));
        }
        List<Contact> contacts = new ArrayList<Contact>(contactTags.tagCount());
        for (int index = 0; index < contactTags.tagCount(); index++) {
            contacts.add(Contact.readFromNbt(contactTags.getCompoundTagAt(index)));
        }
        return new FactionReconReport(tag.getInteger("Dimension"), tag.getLong("CapturedAt"), cells, contacts,
                tag.getBoolean("TargetingUnlocked"));
    }

    public static final class Cell {
        private final int x;
        private final int z;
        private final int height;
        private final int color;

        public Cell(int x, int z, int height, int color) {
            this.x = x;
            this.z = z;
            this.height = height;
            this.color = color;
        }

        public int getX() {
            return x;
        }

        public int getZ() {
            return z;
        }

        public int getHeight() {
            return height;
        }

        public int getColor() {
            return color;
        }

        private NBTTagCompound writeToNbt() {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setInteger("X", x);
            tag.setInteger("Z", z);
            tag.setInteger("Height", height);
            tag.setInteger("Color", color);
            return tag;
        }

        private static Cell readFromNbt(NBTTagCompound tag) {
            if (!tag.hasKey("X", 3) || !tag.hasKey("Z", 3)
                    || !tag.hasKey("Height", 3) || !tag.hasKey("Color", 3)) {
                throw new IllegalArgumentException("Invalid recon survey cell NBT.");
            }
            return new Cell(tag.getInteger("X"), tag.getInteger("Z"), tag.getInteger("Height"),
                    tag.getInteger("Color"));
        }
    }

    public static final class Contact {
        public static final int TYPE_PLAYER = 5;
        public static final int RELATION_HOSTILE = 2;

        private final String uuid;
        private final String name;
        private final int type;
        private final int x;
        private final int y;
        private final int z;
        private final boolean friendly;
        private final int relation;
        private final float quality;
        private final long lastSeen;

        public Contact(String uuid, String name, int type, int x, int y, int z, boolean friendly, int relation,
                       float quality, long lastSeen) {
            if (name == null || name.length() > 64 || (uuid != null && uuid.length() > 36)
                    || Float.isNaN(quality) || Float.isInfinite(quality)) {
                throw new IllegalArgumentException("Invalid recon contact.");
            }
            this.uuid = uuid;
            this.name = name;
            this.type = type;
            this.x = x;
            this.y = y;
            this.z = z;
            this.friendly = friendly;
            this.relation = relation;
            this.quality = quality;
            this.lastSeen = lastSeen;
        }

        public String getUuid() {
            return uuid;
        }

        public String getName() {
            return name;
        }

        public int getType() {
            return type;
        }

        public int getX() {
            return x;
        }

        public int getY() {
            return y;
        }

        public int getZ() {
            return z;
        }

        public boolean isFriendly() {
            return friendly;
        }

        public int getRelation() {
            return relation;
        }

        public float getQuality() {
            return quality;
        }

        public long getLastSeen() {
            return lastSeen;
        }

        private NBTTagCompound writeToNbt() {
            NBTTagCompound tag = new NBTTagCompound();
            if (uuid != null) {
                tag.setString("Uuid", uuid);
            }
            tag.setString("Name", name);
            tag.setInteger("Type", type);
            tag.setInteger("X", x);
            tag.setInteger("Y", y);
            tag.setInteger("Z", z);
            tag.setBoolean("Friendly", friendly);
            tag.setInteger("Relation", relation);
            tag.setFloat("Quality", quality);
            tag.setLong("LastSeen", lastSeen);
            return tag;
        }

        private static Contact readFromNbt(NBTTagCompound tag) {
            if (!tag.hasKey("Name", 8) || !tag.hasKey("Type", 3) || !tag.hasKey("X", 3)
                    || !tag.hasKey("Y", 3) || !tag.hasKey("Z", 3) || !tag.hasKey("Quality", 5)
                    || !tag.hasKey("LastSeen", 4)) {
                throw new IllegalArgumentException("Invalid recon contact NBT.");
            }
            String uuid = null;
            if (tag.hasKey("Uuid")) {
                if (!tag.hasKey("Uuid", 8)) {
                    throw new IllegalArgumentException("Recon contact UUID must be an NBT string.");
                }
                uuid = tag.getString("Uuid");
            }
            return new Contact(uuid, tag.getString("Name"), tag.getInteger("Type"), tag.getInteger("X"),
                    tag.getInteger("Y"), tag.getInteger("Z"), tag.getBoolean("Friendly"),
                    tag.getInteger("Relation"), tag.getFloat("Quality"), tag.getLong("LastSeen"));
        }
    }
}
