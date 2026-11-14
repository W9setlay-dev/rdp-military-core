package com.rdp.militarycore.campaign;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Identity and accepted revision of the Foundation field station in this save. */
public final class FieldStationData extends WorldSavedData {
    public static final String NAME = "rdp_military_field_station";
    static final String SITE = "rdp.site.foundation_field_station";
    static final String ACTOR = "rdp.npc.dr_mireya_havel";
    static final String OWNER = "rdp.faction.foundation";
    private NBTTagCompound unsupported;
    private BlockPos origin;
    private int dimension;
    private UUID facility;
    private String planHash = "";
    private String receipt = "";
    private boolean actorEstablished;

    public FieldStationData(String name) {
        super(name);
    }

    static FieldStationData get(WorldServer world) {
        if (!world.getMinecraftServer().isCallingFromMinecraftThread()) {
            throw new IllegalStateException("Field station access requires the server thread");
        }
        MapStorage storage = world.getMinecraftServer().getWorld(0).getPerWorldStorage();
        FieldStationData data = (FieldStationData) storage.getOrLoadData(FieldStationData.class, NAME);
        if (data == null) {
            data = new FieldStationData(NAME);
            storage.setData(NAME, data);
        }
        return data;
    }

    boolean isReadable() { return unsupported == null; }
    boolean isProvisioned() { return isReadable() && facility != null; }
    boolean isComplete() { return isProvisioned() && !receipt.isEmpty(); }
    int dimension() { return dimension; }
    BlockPos origin() { return origin; }
    UUID facility() { return facility; }
    UUID job() { return jobId(facility); }
    UUID actor() { return id(facility + ":" + ACTOR); }
    String receipt() { return receipt; }
    boolean actorEstablished() { return actorEstablished; }

    static UUID facilityId(long seed, int dimension, BlockPos origin) {
        return id(SITE + ":" + seed + ":" + dimension + ":" + origin.toLong());
    }

    static UUID jobId(UUID facility) { return id(facility + ":1"); }

    private static UUID id(String value) {
        return UUID.nameUUIDFromBytes(value.getBytes(StandardCharsets.UTF_8));
    }

    void provision(int dimension, BlockPos origin, UUID facility, NBTTagCompound ownerStatus) {
        if (!isReadable() || isProvisioned() || !validHash(ownerStatus.getString("hash"))
                || !facility.toString().equals(ownerStatus.getString("facility"))
                || !jobId(facility).toString().equals(ownerStatus.getString("id"))
                || ownerStatus.getInteger("revision") != 1) {
            throw new IllegalStateException("Field station provisioning requires a matching Rewriter job");
        }
        this.origin = origin.toImmutable();
        this.dimension = dimension;
        this.facility = facility;
        planHash = ownerStatus.getString("hash");
        markDirty();
    }

    boolean confirm(NBTTagCompound status) {
        if (!isProvisioned() || !"COMPLETE".equals(status.getString("status"))
                || !job().toString().equals(status.getString("id"))
                || !facility.toString().equals(status.getString("facility"))
                || !planHash.equals(status.getString("hash"))
                || status.getInteger("revision") != 1
                || !validHash(status.getString("receipt"))) {
            return false;
        }
        String next = status.getString("receipt");
        if (receipt.isEmpty()) {
            receipt = next;
            markDirty();
        }
        return receipt.equals(next);
    }

    void establishActor() {
        if (!isComplete()) throw new IllegalStateException("Actor requires a completed station");
        if (!actorEstablished) {
            actorEstablished = true;
            markDirty();
        }
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        unsupported = null;
        facility = null;
        if (!tag.hasKey("Version", 3) || tag.getInteger("Version") != 1
                || !tag.hasKey("Dimension", 3) || !tag.hasKey("Origin", 4)
                || !tag.hasUniqueId("Facility") || !validHash(tag.getString("PlanHash"))
                || !tag.hasKey("Receipt", 8) || !tag.hasKey("ActorEstablished", 1)
                || !SITE.equals(tag.getString("Site")) || !OWNER.equals(tag.getString("Owner"))) {
            unsupported = tag.copy();
            return;
        }
        receipt = tag.getString("Receipt");
        actorEstablished = tag.getBoolean("ActorEstablished");
        if ((!receipt.isEmpty() && !validHash(receipt)) || (actorEstablished && receipt.isEmpty())) {
            unsupported = tag.copy();
            return;
        }
        facility = tag.getUniqueId("Facility");
        origin = BlockPos.fromLong(tag.getLong("Origin"));
        dimension = tag.getInteger("Dimension");
        planHash = tag.getString("PlanHash");
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        if (unsupported != null) return unsupported.copy();
        tag.setInteger("Version", 1);
        if (facility == null) return tag;
        tag.setString("Site", SITE);
        tag.setString("Owner", OWNER);
        tag.setUniqueId("Facility", facility);
        tag.setInteger("Dimension", dimension);
        tag.setLong("Origin", origin.toLong());
        tag.setString("PlanHash", planHash);
        tag.setString("Receipt", receipt);
        tag.setBoolean("ActorEstablished", actorEstablished);
        return tag;
    }

    private static boolean validHash(String value) {
        return value.matches("[0-9a-f]{64}");
    }
}
