package com.rdp.militarycore.warfare.uid;

import com.hbm.blocks.ModBlocks;
import com.hbm.blocks.bomb.BlockChargeMiner;
import com.hbm.interfaces.IBomb;
import com.rdp.militarycore.ai.adapters.ProviderArchive;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import java.util.Collection;

/** The NOHURT charge skips Forge's detonation event, so filter at ExplosionNT's block phase. */
public final class HbmUidCharge {
    public static final String SHA256 = "43b0a3f71e58cca548d3ff1aa01faf45ad2eaa5477adfcaa9d161300b589266d";
    private static final ThreadLocal<Context> CURRENT = new ThreadLocal<>();
    private static boolean hookAvailable;
    private HbmUidCharge() {}
    public static void transformed() { hookAvailable = true; }
    public static boolean ready() {
        try { Class.forName("com.hbm.explosion.ExplosionNT", false, HbmUidCharge.class.getClassLoader()); }
        catch (ClassNotFoundException | LinkageError unavailable) { return false; }
        return hookAvailable && ProviderArchive.matches(ProviderArchive.sourceOf("hbm"), SHA256)
                && ModBlocks.charge_miner instanceof BlockChargeMiner;
    }
    public static boolean explode(WorldServer world, EntityUidDrill drill) {
        if (!ready() || CURRENT.get() != null) return false;
        BlockPos origin = drill.getPosition();
        // BlockChargeMiner removes its origin before exploding. Never let that bypass the terrain allowlist.
        if (!UidTerrain.passable(world, origin)) return false;
        CURRENT.set(new Context(world, origin));
        try { return ((BlockChargeMiner)ModBlocks.charge_miner).explode(world, origin, drill) == IBomb.BombReturnCode.DETONATED; }
        finally { CURRENT.remove(); }
    }
    public static void filter(Collection<BlockPos> blocks) {
        Context context = CURRENT.get(); if (context == null) return;
        blocks.removeIf(pos -> pos.distanceSq(context.origin) > 9 || !UidTerrain.permits(context.world, pos)
                || !UidTerrain.eventPermits(context.world, pos));
    }
    private static final class Context {
        final WorldServer world; final BlockPos origin;
        Context(WorldServer world, BlockPos origin) { this.world = world; this.origin = origin; }
    }
}
