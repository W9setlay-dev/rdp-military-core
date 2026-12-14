package com.rdp.militarycore.warfare;

import com.rdp.militarycore.claims.ClaimRegistry;
import com.rdp.militarycore.simulation.*;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/** Bounded excavation of natural terrain. Journal first, then debit, write, validate and settle. */
public final class TerrainTrenches {
    private TerrainTrenches() {}
    public static CompletableFuture<String> dig(WorldServer world, SimulationRuntime runtime, UUID request,
                                                SimulationData.Site site, BlockPos min, BlockPos max, int cost) {
        require(world, runtime, site);
        PostureRegistry registry = PostureRegistry.get(world);
        NBTTagCompound prior = registry.find(request);
        if (prior != null) {
            if (!prior.getUniqueId("Site").equals(site.id) || prior.getLong("Min") != min.toLong()
                    || prior.getLong("Max") != max.toLong()) throw new IllegalArgumentException("Trench request conflicts with previous receipt");
            return CompletableFuture.completedFuture("Existing trench " + request + " " + prior.getString("State") + "; use reconcile after interruption");
        }
        if (!site.bounds.contains(min.add(-1, -1, -1)) || !site.bounds.contains(max.add(1, 1, 1))
                || registry.overlaps(min, max)) throw new IllegalArgumentException("Trench needs an unoccupied footprint inside its home site");
        NBTTagCompound row = new NBTTagCompound();
        row.setUniqueId("Id", request); row.setUniqueId("Site", site.id); row.setString("Owner", site.owner);
        row.setLong("Min", min.toLong()); row.setLong("Max", max.toLong()); row.setInteger("Cost", cost);
        row.setString("State", PostureRegistry.State.PREPARED.name());
        NBTTagList original = new NBTTagList();
        // Reject excessive geometry before enumerating any blocks.
        int width = max.getX() - min.getX() + 1, length = max.getZ() - min.getZ() + 1;
        if (min.getY() < 2 || max.getY() > 253 || max.getY() - min.getY() != 1 || width < 1 || length < 1
                || Math.min(width, length) > 3 || Math.max(width, length) < 5 || Math.max(width, length) > 24) throw new IllegalArgumentException("Trench must be 5–24 long, 1–3 wide and exactly 2 blocks deep");
        for (BlockPos p : BlockPos.getAllInBox(min.add(-1, -1, -1), max.add(1, 1, 1))) {
            if (!world.isBlockLoaded(p) || !world.getWorldBorder().contains(p)) throw new IllegalArgumentException("Trench footprint must be loaded and inside world border");
            String owner = ClaimRegistry.get(world).getBlockOwner(world.provider.getDimension(), p);
            if (owner != null && !site.owner.equals(owner)) throw new IllegalArgumentException("Trench overlaps another faction's claim");
            if (world.getTileEntity(p) != null) throw new IllegalArgumentException("Trench cannot alter or surround a tile entity");
            if (p.getY() < min.getY() && !world.getBlockState(p).isFullBlock()) throw new IllegalArgumentException("Trench needs a solid supporting floor");
        }
        for (BlockPos p : BlockPos.getAllInBox(min, max)) {
            IBlockState state = world.getBlockState(p);
            if (!natural(state.getBlock())) throw new IllegalArgumentException("Only natural terrain may be excavated");
            NBTTagCompound cell = new NBTTagCompound(); cell.setLong("Pos", p.toLong());
            cell.setString("BlockName", Objects.requireNonNull(state.getBlock().getRegistryName()).toString());
            cell.setInteger("Meta", state.getBlock().getMetaFromState(state)); original.appendTag(cell);
        }
        row.setTag("Original", original);
        if (!sides(world, row)) throw new IllegalArgumentException("Trench needs intact side cover and end walls");
        registry.record(row); flush(world);
        String revision = digest(site.id + "/" + min.toLong() + "/" + max.toLong() + "/" + cost);
        long now = world.getMinecraftServer().getWorld(0).getTotalWorldTime();
        return runtime.submit(() -> runtime.data().reserveTerrainWork(request, site.id, revision, cost, now)).thenCompose(operation -> {
            if (operation.phase != OperationRecord.Phase.RESERVED) return CompletableFuture.completedFuture("Construction already settled: " + operation.phase);
            row.setUniqueId("Operation", operation.id); row.setString("State", PostureRegistry.State.DIGGING.name());
            registry.record(row); flush(world);
            boolean written = true;
            try {
                require(world, runtime, runtime.data().getSite(site.id));
                if (!site.owner.equals(runtime.data().getSite(site.id).owner)) throw new IllegalArgumentException("Construction owner changed");
                for (int i = 0; i < original.tagCount(); i++) {
                    NBTTagCompound cell = original.getCompoundTagAt(i); BlockPos p = BlockPos.fromLong(cell.getLong("Pos"));
                    if (!world.isBlockLoaded(p) || !world.getBlockState(p).equals(originalState(cell))) { written = false; break; }
                }
                if (written) for (int i = 0; i < original.tagCount(); i++) {
                    BlockPos p = BlockPos.fromLong(original.getCompoundTagAt(i).getLong("Pos"));
                    if (!world.setBlockState(p, Blocks.AIR.getDefaultState(), 2)) { written = false; break; }
                }
                written &= intact(world, row);
            } catch (RuntimeException failure) { written = false; row.setString("Reason", failure.getClass().getSimpleName()); }
            boolean compensated = !written && rollback(world, row);
            row.setString("State", written ? "COMMITTED" : compensated ? "ROLLED_BACK" : "RECONCILE_NEEDED");
            registry.record(row); flush(world);
            if (!written && !compensated) return CompletableFuture.completedFuture("RECONCILE_NEEDED " + request + "; stock remains reserved");
            boolean committed = written;
            return runtime.submit(() -> runtime.data().settleTerrainWork(operation.id, committed, cost,
                    world.getMinecraftServer().getWorld(0).getTotalWorldTime(), row.getString("Owner"))).thenApply(settled -> row.getString("State") + " " + request);
        });
    }
    /** A crash never blindly replays edits. Inspect existing blocks and settle only a proven outcome. */
    public static CompletableFuture<String> reconcile(WorldServer world, SimulationRuntime runtime, UUID id) {
        PostureRegistry registry = PostureRegistry.get(world); NBTTagCompound row = registry.find(id);
        if (row == null) throw new IllegalArgumentException("Unknown trench");
        require(world, runtime, runtime.data().getSite(row.getUniqueId("Site")));
        if (!row.getString("Owner").equals(runtime.data().getSite(row.getUniqueId("Site")).owner)) throw new IllegalArgumentException("Construction owner changed; stock and terrain require review");
        if ("COMMITTED".equals(row.getString("State")) || "DAMAGED".equals(row.getString("State"))) {
            UUID operationId = row.hasUniqueId("Operation") ? row.getUniqueId("Operation") : null;
            OperationRecord settled = operationId == null ? null : runtime.data().getOperation(operationId);
            if (settled != null && settled.phase.isTerminal()) return CompletableFuture.completedFuture("Construction already settled; damaged terrain requires a new repair work order");
        }
        boolean committed = intact(world, row);
        if (!committed && !rollback(world, row)) {
            row.setString("State", "RECONCILE_NEEDED"); registry.record(row); flush(world);
            return CompletableFuture.completedFuture("RECONCILE_NEEDED: terrain changed or footprint unloaded");
        }
        row.setString("State", committed ? "COMMITTED" : "ROLLED_BACK"); registry.record(row); flush(world);
        UUID operation = row.hasUniqueId("Operation") ? row.getUniqueId("Operation")
                : UUID.nameUUIDFromBytes(("terrain/" + id + "/infantry_trench").getBytes(StandardCharsets.UTF_8));
        return runtime.submit(() -> runtime.data().settleTerrainWork(operation, committed, row.getInteger("Cost"),
                world.getMinecraftServer().getWorld(0).getTotalWorldTime(), row.getString("Owner"))).thenApply(result -> row.getString("State"));
    }
    private static void require(WorldServer world, SimulationRuntime runtime, SimulationData.Site site) {
        if (world.isRemote || !world.getMinecraftServer().isCallingFromMinecraftThread() || !runtime.belongsToServer(world)
                || site == null || site.bounds.dimension != world.provider.getDimension() || !runtime.data().canUseSite(site.id)
                || runtime.isWritePending()) throw new IllegalArgumentException("Loaded operating site and idle server writer required");
    }
    private static boolean natural(Block block) {
        return block == Blocks.DIRT || block == Blocks.GRASS || block == Blocks.STONE || block == Blocks.SANDSTONE
                || block == Blocks.RED_SANDSTONE || block == Blocks.CLAY || block == Blocks.HARDENED_CLAY;
    }
    public static boolean intact(WorldServer world, NBTTagCompound row) {
        NBTTagList original = row.getTagList("Original", 10);
        for (int i = 0; i < original.tagCount(); i++) {
            BlockPos p = BlockPos.fromLong(original.getCompoundTagAt(i).getLong("Pos"));
            if (!world.isBlockLoaded(p) || !world.isAirBlock(p) || world.getTileEntity(p) != null
                    || !world.getBlockState(p.down(p.getY() - BlockPos.fromLong(row.getLong("Min")).getY() + 1)).isFullBlock()) return false;
        }
        return sides(world, row);
    }
    private static boolean sides(WorldServer world, NBTTagCompound row) {
        BlockPos min = BlockPos.fromLong(row.getLong("Min")), max = BlockPos.fromLong(row.getLong("Max"));
        for (BlockPos p : BlockPos.getAllInBox(min.add(-1, 0, -1), max.add(1, 0, 1))) {
            boolean edge = p.getX() < min.getX() || p.getX() > max.getX() || p.getZ() < min.getZ() || p.getZ() > max.getZ();
            if (edge && (!world.isBlockLoaded(p) || !world.getBlockState(p).isFullBlock())) return false;
        }
        return true;
    }
    private static boolean rollback(WorldServer world, NBTTagCompound row) {
        NBTTagList original = row.getTagList("Original", 10);
        for (int i = 0; i < original.tagCount(); i++) {
            NBTTagCompound cell = original.getCompoundTagAt(i); BlockPos p = BlockPos.fromLong(cell.getLong("Pos"));
            if (!world.isBlockLoaded(p) || world.getTileEntity(p) != null
                    || originalState(cell) == null || !world.isAirBlock(p) && !world.getBlockState(p).equals(originalState(cell))) return false;
        }
        for (int i = 0; i < original.tagCount(); i++) {
            NBTTagCompound cell = original.getCompoundTagAt(i); BlockPos p = BlockPos.fromLong(cell.getLong("Pos"));
            if (world.isAirBlock(p) && !world.setBlockState(p, originalState(cell), 2)) return false;
        }
        return true;
    }
    private static IBlockState originalState(NBTTagCompound cell) {
        // Old experimental numeric snapshots cannot safely compensate after registry remapping.
        if (!cell.hasKey("BlockName", 8)) return null;
        net.minecraft.util.ResourceLocation name = new net.minecraft.util.ResourceLocation(cell.getString("BlockName"));
        Block block = Block.REGISTRY.getObject(name);
        return block == null || !name.equals(block.getRegistryName()) || !natural(block) ? null : block.getStateFromMeta(cell.getInteger("Meta"));
    }
    public static void flush(WorldServer world) { world.getPerWorldStorage().saveAllData(); }
    private static String digest(String value) {
        try {
            StringBuilder hex = new StringBuilder();
            for (byte b : MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))) hex.append(String.format("%02x", b));
            return hex.toString();
        } catch (java.security.NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
}
