package com.rdp.militarycore.campaign;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** The district relay and the two linked reports retained in its local archive. */
public final class RducRelayData extends WorldSavedData {
    static final String NAME = "rdp_military_rduc_relay";
    static final String SITE = "rdp.site.rduc_relay";
    static final String OWNER = com.rdp.militarycore.faction.FactionIds.CAMPAIGN_RDUC;
    static final String FOUNDATION_MESSAGE = "rdp.comm.foundation_field.02";
    static final String RDUC_MESSAGE = "rdp.comm.rduc_operations.02";
    private NBTTagCompound unreadable;
    private BlockPos origin;
    private int dimension;
    private UUID facility;
    private String plan = "";
    private String receipt = "";
    private NBTTagCompound reports;

    public RducRelayData(String name) { super(name); }

    static RducRelayData get(WorldServer world) {
        assert world.getMinecraftServer() != null;
        if (!world.getMinecraftServer().isCallingFromMinecraftThread())
            throw new IllegalStateException("Relay access requires the server thread");
        MapStorage storage = world.getMinecraftServer().getWorld(0).getPerWorldStorage();
        RducRelayData data = (RducRelayData) storage.getOrLoadData(RducRelayData.class, NAME);
        if (data == null) {
            data = new RducRelayData(NAME);
            storage.setData(NAME, data);
        }
        return data;
    }

    boolean readable() { return unreadable == null; }
    boolean provisioned() { return readable() && facility != null; }
    boolean complete() { return provisioned() && !receipt.isEmpty(); }
    boolean hasReports() { return readable() && reports != null; }
    int dimension() { return dimension; }
    BlockPos origin() { return origin; }
    UUID facility() { return facility; }

    static UUID facilityId(long seed, int dimension, BlockPos origin) {
        return UUID.nameUUIDFromBytes((SITE + ":" + seed + ":" + dimension + ":" + origin.toLong())
                .getBytes(StandardCharsets.UTF_8));
    }

    boolean accept(int dimension, BlockPos origin, UUID facility, NBTTagCompound status) {
        String state = status.getString("status");
        String nextPlan = status.getString("hash");
        String nextReceipt = status.getString("receipt");
        boolean done = "COMPLETE".equals(state);
        if (!readable() || (!done && !"CHECKING".equals(state) && !"WRITING".equals(state) && !"VERIFYING".equals(state))
                || status.getInteger("revision") != 1
                || !facility.toString().equals(status.getString("facility"))
                || !OldFactoryData.job(facility, 1).toString().equals(status.getString("id"))
                || !hash(nextPlan) || (done && !hash(nextReceipt))
                || (provisioned() && (!this.facility.equals(facility) || this.dimension != dimension
                    || !this.origin.equals(origin) || !plan.equals(nextPlan)))
                || (complete() && !receipt.equals(nextReceipt))) return false;
        boolean changed = !provisioned() || (done && !complete());
        this.facility = facility;
        this.origin = origin.toImmutable();
        this.dimension = dimension;
        plan = nextPlan;
        if (done) receipt = nextReceipt;
        if (changed) markDirty();
        return true;
    }

    boolean capture(OldFactoryData factory, long worldTime) {
        if (!complete() || !factory.complete(3) || factory.dimension() != dimension
                || factory.origin().distanceSq(origin) > 256 * 256) return false;
        if (reports != null) {
            return factory.facility().equals(reports.getUniqueId("Factory"))
                    && factory.receipt(2).equals(reports.getString("SourceReceipt"));
        }
        reports = new NBTTagCompound();
        reports.setUniqueId("Factory", factory.facility());
        reports.setString("SourceReceipt", factory.receipt(2));
        reports.setString("Foundation", FOUNDATION_MESSAGE);
        reports.setString("Rduc", RDUC_MESSAGE);
        reports.setLong("ReceivedAt", worldTime);
        markDirty();
        return true;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        unreadable = null;
        facility = null;
        reports = null;
        if (!tag.hasKey("Version", 3) || tag.getInteger("Version") != 1
                || !SITE.equals(tag.getString("Site")) || !OWNER.equals(tag.getString("Owner"))
                || !tag.hasUniqueId("Facility") || !tag.hasKey("Dimension", 3) || !tag.hasKey("Origin", 4)
                || !hash(tag.getString("PlanHash")) || !tag.hasKey("Receipt", 8)) {
            unreadable = tag.copy();
            return;
        }
        dimension = tag.getInteger("Dimension");
        origin = BlockPos.fromLong(tag.getLong("Origin"));
        plan = tag.getString("PlanHash");
        receipt = tag.getString("Receipt");
        if ((!receipt.isEmpty() && !hash(receipt)) || (tag.hasKey("Reports") && !validReports(tag))) {
            unreadable = tag.copy();
            return;
        }
        facility = tag.getUniqueId("Facility");
        if (tag.hasKey("Reports", 10)) reports = tag.getCompoundTag("Reports").copy();
    }

    private boolean validReports(NBTTagCompound tag) {
        NBTTagCompound saved = tag.getCompoundTag("Reports");
        return !receipt.isEmpty() && saved.hasUniqueId("Factory") && hash(saved.getString("SourceReceipt"))
                && FOUNDATION_MESSAGE.equals(saved.getString("Foundation"))
                && RDUC_MESSAGE.equals(saved.getString("Rduc")) && saved.hasKey("ReceivedAt", 4);
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        if (!readable()) return unreadable.copy();
        tag.setInteger("Version", 1);
        if (!provisioned()) return tag;
        tag.setString("Site", SITE);
        tag.setString("Owner", OWNER);
        tag.setUniqueId("Facility", facility);
        tag.setInteger("Dimension", dimension);
        tag.setLong("Origin", origin.toLong());
        tag.setString("PlanHash", plan);
        tag.setString("Receipt", receipt);
        if (reports != null) tag.setTag("Reports", reports.copy());
        return tag;
    }

    private static boolean hash(String value) { return value.matches("[0-9a-f]{64}"); }
}
