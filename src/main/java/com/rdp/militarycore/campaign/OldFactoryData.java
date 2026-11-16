package com.rdp.militarycore.campaign;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Factory history and the first Military-owned quest receipts. */
public final class OldFactoryData extends WorldSavedData {
    static final String NAME = "rdp_military_old_factory";
    static final String SITE = "rdp.site.old_factory";
    private static final String FACTION = "rdp.faction.rduc";
    static final String QUEST = "rdp.event.site_unstable";
    static final String SURVEY = "map:rdp:unstable_facility_revision";
    static final String ARCHIVE = "recover:rdp:site_architect_manifest";
    private NBTTagCompound unreadable;
    private BlockPos origin;
    private int dimension;
    private UUID facility;
    private final String[] plans = new String[3];
    private final String[] revisions = new String[3];
    private final Map<UUID, NBTTagCompound> proofs = new LinkedHashMap<>();

    public OldFactoryData(String name) { super(name); }

    static OldFactoryData get(WorldServer world) {
        if (!world.getMinecraftServer().isCallingFromMinecraftThread()) {
            throw new IllegalStateException("Factory access requires the server thread");
        }
        MapStorage storage = world.getMinecraftServer().getWorld(0).getPerWorldStorage();
        OldFactoryData data = (OldFactoryData) storage.getOrLoadData(OldFactoryData.class, NAME);
        if (data == null) {
            data = new OldFactoryData(NAME);
            storage.setData(NAME, data);
        }
        return data;
    }

    boolean readable() { return unreadable == null; }
    boolean provisioned() { return readable() && facility != null; }
    int dimension() { return dimension; }
    BlockPos origin() { return origin; }
    UUID facility() { return facility; }
    boolean complete(int revision) { return provisioned() && revisions[revision - 1] != null; }
    String receipt(int revision) { return complete(revision) ? revisions[revision - 1] : ""; }
    static UUID facilityId(long seed, int dimension, BlockPos origin) {
        return id(SITE + ":" + seed + ":" + dimension + ":" + origin.toLong());
    }
    static UUID job(UUID facility, int revision) { return id(facility + ":" + revision); }

    private static UUID id(String value) {
        return UUID.nameUUIDFromBytes(value.getBytes(StandardCharsets.UTF_8));
    }

    boolean accept(int dimension, BlockPos origin, UUID facility, int revision, NBTTagCompound status) {
        int index = revision - 1;
        String plan = status.getString("hash");
        String receipt = status.getString("receipt");
        boolean done = "COMPLETE".equals(status.getString("status"));
        if (!readable() || (!done && !active(status.getString("status")))
                || (revision > 1 && !complete(revision - 1)) || !hash(plan)
                || !facility.toString().equals(status.getString("facility"))
                || !job(facility, revision).toString().equals(status.getString("id"))
                || revision != status.getInteger("revision")
                || (done && !hash(receipt))
                || (provisioned() && (!this.facility.equals(facility)
                    || this.dimension != dimension || !this.origin.equals(origin)))
                || (plans[index] != null && !plans[index].equals(plan))
                || (revisions[index] != null && (!done || !revisions[index].equals(receipt)))) return false;
        boolean changed = plans[index] == null || (done && revisions[index] == null);
        this.facility = facility;
        this.dimension = dimension;
        this.origin = origin.toImmutable();
        plans[index] = plan;
        if (done) revisions[index] = receipt;
        if (changed) markDirty();
        return true;
    }

    boolean submitted(int revision) { return provisioned() && plans[revision - 1] != null; }
    boolean completedQuest(UUID player) { return readable() && proofs.containsKey(player); }
    String path(UUID player) { return completedQuest(player) ? proofs.get(player).getString("Path") : ""; }

    boolean survey(UUID player, int dimension, BlockPos target, String ownerReceipt) {
        return survey(player, dimension, target, ownerReceipt, origin == null ? null : OldFactoryLayout.survey(origin));
    }

    boolean survey(UUID player, int dimension, BlockPos target, String ownerReceipt, BlockPos anchor) {
        return complete(2) && this.dimension == dimension && target.equals(anchor)
                && receipt(2).equals(ownerReceipt) && prove(player, SURVEY, facility, 2, ownerReceipt);
    }

    boolean archive(UUID player, FieldStationData station) {
        return station.isComplete() && prove(player, ARCHIVE, station.facility(), 1, station.receipt());
    }

    private boolean prove(UUID player, String path, UUID site, int revision, String receipt) {
        if (!readable() || proofs.containsKey(player)) return false;
        NBTTagCompound proof = new NBTTagCompound();
        proof.setString("Quest", QUEST);
        proof.setUniqueId("Player", player);
        proof.setString("Path", path);
        proof.setUniqueId("Site", site);
        proof.setInteger("Revision", revision);
        proof.setString("Receipt", receipt);
        proofs.put(player, proof);
        markDirty();
        return true;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        unreadable = null;
        facility = null;
        proofs.clear();
        for (int i = 0; i < plans.length; i++) {
            plans[i] = null;
            revisions[i] = null;
        }
        if (!load(tag)) unreadable = tag.copy();
    }

    private boolean load(NBTTagCompound tag) {
        if (!tag.hasKey("Version", 3) || tag.getInteger("Version") != 1 || !tag.hasKey("Proofs", 9)) return false;
        if (tag.hasKey("Factory")) {
            NBTTagCompound site = tag.getCompoundTag("Factory");
            if (!SITE.equals(site.getString("Archetype")) || !"RDUC industrial survey".equals(site.getString("Owner"))
                    || (site.hasKey("Faction") && !FACTION.equals(site.getString("Faction")))
                    || !QUEST.equals(site.getString("IncidentQuest"))
                    || !site.hasUniqueId("Facility") || !site.hasKey("Dimension", 3)
                    || !site.hasKey("Origin", 4)) return false;
            origin = BlockPos.fromLong(site.getLong("Origin"));
            dimension = site.getInteger("Dimension");
            facility = site.getUniqueId("Facility");
            for (int i = 0; i < plans.length; i++) {
                String plan = site.getString("Plan" + (i + 1));
                String receipt = site.getString("Receipt" + (i + 1));
                if (plan.isEmpty() && receipt.isEmpty() && i > 0) continue;
                if (!hash(plan) || (!receipt.isEmpty() && !hash(receipt))
                        || (i > 0 && revisions[i - 1] == null)) return false;
                plans[i] = plan;
                revisions[i] = receipt.isEmpty() ? null : receipt;
            }
        }
        NBTTagList list = (NBTTagList) tag.getTag("Proofs");
        if (list.tagCount() > 0 && list.getTagType() != 10) return false;
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound proof = list.getCompoundTagAt(i);
            String path = proof.getString("Path");
            int revision = proof.getInteger("Revision");
            if (!QUEST.equals(proof.getString("Quest")) || !proof.hasUniqueId("Player") || !proof.hasUniqueId("Site")
                    || !hash(proof.getString("Receipt")) || proofs.containsKey(proof.getUniqueId("Player"))) return false;
            if (SURVEY.equals(path)) {
                if (revision != 2 || !complete(2) || !facility.equals(proof.getUniqueId("Site"))
                        || !receipt(2).equals(proof.getString("Receipt"))) return false;
            } else if (!ARCHIVE.equals(path) || revision != 1) return false;
            proofs.put(proof.getUniqueId("Player"), proof.copy());
        }
        return true;
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        if (!readable()) return unreadable.copy();
        tag.setInteger("Version", 1);
        if (provisioned()) {
            NBTTagCompound site = new NBTTagCompound();
            site.setString("Archetype", SITE);
            site.setString("Owner", "RDUC industrial survey");
            site.setString("Faction", FACTION);
            site.setString("IncidentQuest", QUEST);
            site.setUniqueId("Facility", facility);
            site.setInteger("Dimension", dimension);
            site.setLong("Origin", origin.toLong());
            for (int i = 0; i < plans.length; i++) {
                if (plans[i] != null) site.setString("Plan" + (i + 1), plans[i]);
                if (revisions[i] != null) site.setString("Receipt" + (i + 1), revisions[i]);
            }
            tag.setTag("Factory", site);
        }
        NBTTagList list = new NBTTagList();
        for (NBTTagCompound proof : proofs.values()) list.appendTag(proof.copy());
        tag.setTag("Proofs", list);
        return tag;
    }

    private static boolean active(String state) {
        return "CHECKING".equals(state) || "WRITING".equals(state) || "VERIFYING".equals(state);
    }

    private static boolean hash(String value) { return value.matches("[0-9a-f]{64}"); }
}
