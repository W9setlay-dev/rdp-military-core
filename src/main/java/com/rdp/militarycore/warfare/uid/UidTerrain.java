package com.rdp.militarycore.warfare.uid;

import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.claims.ClaimRegistry;
import com.rdp.militarycore.integration.StructureCombat;
import com.rdp.militarycore.simulation.*;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.BlockEvent;

/** Shared allowlist for excavation and the native mining blast; all reads are loaded-only. */
public final class UidTerrain {
    private UidTerrain() {}
    public static boolean natural(Block b) {
        return b == Blocks.STONE || b == Blocks.DIRT || b == Blocks.GRASS || b == Blocks.GRAVEL
                || b == Blocks.SAND || b == Blocks.SANDSTONE || b == Blocks.RED_SANDSTONE
                || b == Blocks.CLAY || b == Blocks.HARDENED_CLAY || b == Blocks.STAINED_HARDENED_CLAY;
    }
    public static boolean permits(WorldServer world, BlockPos pos) {
        FactionCore core = FactionCore.INSTANCE; SimulationRuntime runtime = core == null ? null : core.getSimulation();
        if (runtime == null || !runtime.isLoaded() || !runtime.belongsToServer(world) || world.isRemote
                || !world.isBlockLoaded(pos, false) || !world.getWorldBorder().contains(pos) || pos.getY() < 2 || pos.getY() > 253
                || world.getTileEntity(pos) != null || StructureCombat.protectedByRewriter(world, pos)) return false;
        int radius = world.getMinecraftServer().getSpawnProtectionSize(); BlockPos spawn = world.getSpawnPoint();
        if (world.provider.getDimension() == 0 && radius > 0 && Math.abs(pos.getX() - spawn.getX()) <= radius
                && Math.abs(pos.getZ() - spawn.getZ()) <= radius) return false;
        if (ClaimRegistry.get(world).getBlockOwner(world.provider.getDimension(), pos) != null) return false;
        // Underground soil below a site's structural bounds is eligible; its actual footprint remains protected.
        if (runtime.data().findSite(world.provider.getDimension(), pos) != null) return false;
        IBlockState state = world.getBlockState(pos);
        return natural(state.getBlock()) && state.getBlockHardness(world, pos) >= 0;
    }
    public static boolean eventPermits(WorldServer world, BlockPos pos) {
        return !MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(world, pos, world.getBlockState(pos), FakePlayerFactory.getMinecraft(world)));
    }
    public static boolean passable(WorldServer world, BlockPos pos) {
        return world.isBlockLoaded(pos, false) && world.getWorldBorder().contains(pos) && pos.getY() >= 2 && pos.getY() <= 253
                && world.getTileEntity(pos) == null && (world.isAirBlock(pos) || world.getBlockState(pos).getMaterial().isLiquid());
    }
}
