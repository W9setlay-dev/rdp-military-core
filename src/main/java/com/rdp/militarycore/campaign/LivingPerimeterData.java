package com.rdp.militarycore.campaign;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Personal evidence and the farmstead evacuation record. */
public final class LivingPerimeterData extends WorldSavedData {
    static final String NAME = "rdp_military_living_perimeter";
    static final String QUEST = "rdp.event.srp_outbreak";
    static final String MONITOR = "monitor:rdp:native_srp_colony_source";
    static final String EVACUATE = "evacuate:rdp:nearby_farmstead";
    static final String SITE = "rdp.site.nearby_farmstead";
    private static final Set<String> SRPSOURCE =
            new HashSet<>(Arrays.asList(
            "srparasites:beckon_si",
            "srparasites:beckon_sii",
            "srparasites:beckon_siii",
            "srparasites:beckon_siv",
            "srparasites:dispatcher_si",
            "srparasites:dispatcher_sii",
            "srparasites:dispatcher_siii",
            "srparasites:dispatcher_siv")
    );

    private NBTTagCompound unreadable;
    private NBTTagCompound farm = new NBTTagCompound();
    private final Map<UUID, NBTTagCompound> proofs = new LinkedHashMap<>();

    public LivingPerimeterData(String name) { super(name); }

    static LivingPerimeterData get(WorldServer world) {
        if (!world.getMinecraftServer().isCallingFromMinecraftThread())
            throw new IllegalStateException("Perimeter access requires the server thread");
        MapStorage storage = world.getMinecraftServer().getWorld(0).getPerWorldStorage();
        LivingPerimeterData data = (LivingPerimeterData) storage.getOrLoadData(LivingPerimeterData.class, NAME);
        if (data == null) {
            data = new LivingPerimeterData(NAME);
            storage.setData(NAME, data);
        }
        return data;
    }

    static boolean colony(String id) { return SRPSOURCE.contains(id); }
    static UUID facilityId(long seed, int dimension, BlockPos origin) {
        return UUID.nameUUIDFromBytes((SITE + ":" + seed + ":" + dimension + ":" + origin.toLong())
                .getBytes(StandardCharsets.UTF_8));
    }

    boolean readable() { return unreadable == null; }
    boolean provisioned() { return readable() && farm.hasUniqueId("Facility"); }
    boolean complete() { return provisioned() && !receipt().isEmpty(); }
    String receipt() { return farm.getString("Receipt"); }
    UUID facility() { return farm.getUniqueId("Facility"); }
    UUID resident() {
        return UUID.nameUUIDFromBytes((facility() + ":resident").getBytes(StandardCharsets.UTF_8));
    }
    int dimension() { return farm.getInteger("Dimension"); }
    BlockPos origin() { return BlockPos.fromLong(farm.getLong("Origin")); }
    boolean spawned() { return farm.getBoolean("ResidentEstablished"); }
    boolean dispatched() { return farm.getBoolean("Dispatched"); }
    boolean evacuated() { return farm.getBoolean("Evacuated"); }

    boolean accept(int dimension, BlockPos origin, UUID facility, NBTTagCompound job) {
        String status = job.getString("status");
        String plan = job.getString("hash");
        String receipt = job.getString("receipt");
        boolean done = "COMPLETE".equals(status);
        if (!readable() || (!done && !"CHECKING".equals(status) && !"WRITING".equals(status)
                && !"VERIFYING".equals(status)) || job.getInteger("revision") != 1
                || !facility.toString().equals(job.getString("facility"))
                || !OldFactoryData.job(facility, 1).toString().equals(job.getString("id"))
                || !hash(plan) || (done && !hash(receipt))
                || (provisioned() && (!facility().equals(facility) || dimension() != dimension
                    || !origin().equals(origin) || !plan.equals(farm.getString("PlanHash"))))
                || (complete() && (!done || !receipt().equals(receipt)))) return false;
        if (!provisioned()) {
            farm.setString("Site", SITE);
            farm.setUniqueId("Facility", facility);
            farm.setInteger("Dimension", dimension);
            farm.setLong("Origin", origin.toLong());
            farm.setString("PlanHash", plan);
            markDirty();
        }
        if (done && !complete()) {
            farm.setString("Receipt", receipt);
            markDirty();
        }
        return true;
    }

    void establishResident() {
        if (!spawned()) {
            farm.setBoolean("ResidentEstablished", true);
            markDirty();
        }
    }

    void dispatch() {
        if (spawned() && !dispatched()) {
            farm.setBoolean("Dispatched", true);
            markDirty();
        }
    }

    void arrive() {
        if (dispatched() && !evacuated()) {
            farm.setBoolean("Evacuated", true);
            markDirty();
        }
    }

    boolean completedQuest(UUID player) { return readable() && proofs.containsKey(player); }
    String path(UUID player) { return completedQuest(player) ? proofs.get(player).getString("Path") : ""; }

    boolean monitor(UUID player, UUID source, String colony, int dimension, BlockPos position, long time) {
        if (!colony(colony)) return false;
        NBTTagCompound proof = proof(player, MONITOR, source, dimension, position, time);
        proof.setString("NativeId", colony);
        return file(player, proof);
    }

    boolean muster(UUID player, long time) {
        if (!complete() || !evacuated()) return false;
        NBTTagCompound proof = proof(player, EVACUATE, resident(), dimension(),
                LivingPerimeter.shelter(origin()), time);
        proof.setUniqueId("Site", facility());
        proof.setInteger("Revision", 1);
        proof.setString("Receipt", receipt());
        return file(player, proof);
    }

    private static NBTTagCompound proof(UUID player, String path, UUID source, int dimension, BlockPos pos, long time) {
        NBTTagCompound proof = new NBTTagCompound();
        proof.setString("Quest", QUEST);
        proof.setString("Path", path);
        proof.setUniqueId("Player", player);
        proof.setUniqueId("Source", source);
        proof.setInteger("Dimension", dimension);
        proof.setLong("Position", pos.toLong());
        proof.setLong("Time", time);
        proof.setString("Reward", "ecology_data");
        proof.setString("Consequence", "parasite_front_mapped");
        return proof;
    }

    private boolean file(UUID player, NBTTagCompound proof) {
        if (!readable() || proofs.putIfAbsent(player, proof) != null) return false;
        markDirty();
        return true;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        unreadable = null;
        farm = tag.getCompoundTag("Farm").copy();
        proofs.clear();
        if (!load(tag)) unreadable = tag.copy();
    }

    private boolean load(NBTTagCompound tag) {
        if (!tag.hasKey("Version", 3) || tag.getInteger("Version") != 1 || !tag.hasKey("Proofs", 9)
                || (tag.hasKey("Farm") && !validFarm())) return false;
        NBTTagList list = (NBTTagList) tag.getTag("Proofs");
        if (list.tagCount() > 0 && list.getTagType() != 10) return false;
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound proof = list.getCompoundTagAt(i);
            if (!validProof(proof) || proofs.putIfAbsent(proof.getUniqueId("Player"), proof.copy()) != null) return false;
        }
        return true;
    }

    private boolean validFarm() {
        return SITE.equals(farm.getString("Site")) && farm.hasUniqueId("Facility")
                && farm.hasKey("Dimension", 3) && farm.hasKey("Origin", 4) && hash(farm.getString("PlanHash"))
                && (!farm.hasKey("Receipt") || hash(receipt())) && (!spawned() || complete())
                && (!dispatched() || spawned()) && (!evacuated() || dispatched());
    }

    private boolean validProof(NBTTagCompound proof) {
        if (!QUEST.equals(proof.getString("Quest")) || !proof.hasUniqueId("Player")
                || !proof.hasUniqueId("Source") || !proof.hasKey("Dimension", 3)
                || !proof.hasKey("Position", 4) || !proof.hasKey("Time", 4)
                || !"ecology_data".equals(proof.getString("Reward"))
                || !"parasite_front_mapped".equals(proof.getString("Consequence"))) return false;
        String path = proof.getString("Path");
        if (MONITOR.equals(path)) return colony(proof.getString("NativeId"));
        return EVACUATE.equals(path) && complete() && evacuated() && proof.getInteger("Revision") == 1
                && dimension() == proof.getInteger("Dimension")
                && LivingPerimeter.shelter(origin()).toLong() == proof.getLong("Position")
                && facility().equals(proof.getUniqueId("Site")) && resident().equals(proof.getUniqueId("Source"))
                && receipt().equals(proof.getString("Receipt"));
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        if (!readable()) return unreadable.copy();
        tag.setInteger("Version", 1);
        if (provisioned()) tag.setTag("Farm", farm.copy());
        NBTTagList list = new NBTTagList();
        for (NBTTagCompound proof : proofs.values()) list.appendTag(proof.copy());
        tag.setTag("Proofs", list);
        return tag;
    }

    private static boolean hash(String value) { return value.matches("[0-9a-f]{64}"); }
}
