package com.rdp.militarycore.integration;

import com.hbm.blocks.ModBlocks;
import com.rdp.militarycore.FactionCore;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import com.rdp.militarycore.simulation.SiteBounds;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import java.util.UUID;

/** Opt-in regression checks; only packaged in the disposable fixture artifact. */
@Mod(modid="rdpstructureregression", version="1.0", dependencies="required-after:rdp-military-core")
public final class StructureRegressionFixture {
    private final BlockPos origin = new BlockPos(2048, 80, 2048);
    private int ticks, stage, queuedAt;
    private boolean done;
    private UUID siteId, rcSite;

    @Mod.EventHandler public void init(FMLInitializationEvent event) {
        if (Boolean.getBoolean("rdp.structure.fixture"))
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent public void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || done) return;
        MinecraftServer server = net.minecraftforge.fml.common.FMLCommonHandler.instance().getMinecraftServerInstance();
        try {
            SimulationRuntime runtime = FactionCore.INSTANCE.getSimulation();
            if (runtime == null || !runtime.isLoaded() || runtime.isWritePending()) return;
            if (++ticks > 600) throw new AssertionError("timeout at stage " + stage);
            WorldServer world = server.getWorld(0);
            SiteBounds bounds = TechgunsStructurePlacement.bounds(0, origin.getX(), origin.getY(), origin.getZ(), 5, 4, 5, 0);
            siteId = TechgunsPlacementJournal.identity("PoliceStation", bounds);
            if (Boolean.getBoolean("rdp.structure.fixtureResume")) {
                if (ticks < 40) return;
                require(runtime.data().getSite(siteId) != null, "assignment survives restart");
                require(TechgunsPlacementJournal.get(world).receipts().stream().anyMatch(row -> row.id.equals(siteId)),
                        "receipt survives restart");
                require(runtime.data().getSites().stream().anyMatch(site -> site.bounds.min.equals(origin.add(64, 0, 0))),
                        "RC assignment survives restart");
                System.out.println("[structure-regression] PASS restart preserves assignment and placement receipt");
                finish(server); return;
            }
            if (stage == 0) {
                if (ticks < 60) return;
                require(!RegisteredSites.loaded(world, bounds), "test footprint starts unloaded");
                TechgunsStructurePlacement.completed(world, "PoliceStation", origin.getX(), origin.getY(), origin.getZ(), 5, 4, 5, 0);
                queuedAt = ticks;
                stage++; return;
            }
            if (stage == 1) {
                require(runtime.data().getSite(siteId) == null, "queued unloaded footprint must not be assigned");
                if (ticks - queuedAt < 40) return;
                require(!RegisteredSites.loaded(world, bounds), "assignment must not generate chunks");
                world.getChunkProvider().provideChunk(origin.getX() >> 4, origin.getZ() >> 4);
                stage++; return;
            }
            if (stage == 2) {
                if (runtime.data().getSite(siteId) == null) return;
                require("rdp:rduc".equals(runtime.data().getSite(siteId).owner), "configured native owner");
                System.out.println("[structure-regression] PASS unloaded Techguns placement waits and assigns after loading");
                world.setBlockState(origin, ModBlocks.turret_sentry.getDefaultState());
                TileEntity tile = world.getTileEntity(origin);
                require(tile instanceof com.hbm.tileentity.turret.TileEntityTurretBaseNT, "native HBM turret tile");
                HbmStructureTurrets.enroll(world, origin, siteId);
                require(siteId.equals(tile.getTileData().getUniqueId("RdpHbmTurretSite")), "first binding accepted");
                HbmStructureTurrets.enroll(world, origin, UUID.randomUUID());
                require(siteId.equals(tile.getTileData().getUniqueId("RdpHbmTurretSite")), "anchor cannot steal another site's turret");
                tile.getTileData().removeTag("RdpHbmTurretSiteMost");
                tile.getTileData().removeTag("RdpHbmTurretSiteLeast");
                tile.getTileData().setUniqueId(GroundTurretDeployment.TAG, UUID.randomUUID());
                HbmStructureTurrets.enroll(world, origin, siteId);
                require(!tile.getTileData().hasUniqueId("RdpHbmTurretSite"), "ground deployment retains authority");
                HbmStructureTurrets.enrollLoadedFactionTurrets(world);
                require(!tile.getTileData().hasUniqueId("RdpHbmTurretSite"), "footprint scan preserves ground deployment");
                tile.getTileData().removeTag(GroundTurretDeployment.TAG + "Most");
                tile.getTileData().removeTag(GroundTurretDeployment.TAG + "Least");
                tile.invalidate();
                HbmStructureTurrets.enroll(world, origin, siteId);
                require(!tile.getTileData().hasUniqueId("RdpHbmTurretSite"), "invalid tile not enrolled");
                world.setBlockToAir(origin);
                System.out.println("[structure-regression] PASS native HBM bindings preserve ownership and ground deployment authority");
                RecurrentComplexProvider rc = new RecurrentComplexProvider();
                BlockPos rcOrigin = origin.add(64, 0, 0);
                int[] size = rc.size("rduc_balistic_interceptor_01");
                for (int x = rcOrigin.getX() >> 4; x <= (rcOrigin.getX() + size[0] - 1) >> 4; x++)
                    for (int z = rcOrigin.getZ() >> 4; z <= (rcOrigin.getZ() + size[2] - 1) >> 4; z++)
                        world.getChunkProvider().provideChunk(x, z);
                RecurrentComplexProvider.Placement placement = rc.generate(world, "rduc_balistic_interceptor_01", rcOrigin, 1234567L);
                require(placement.complete && rc.matchesManual(world, placement.id, placement.template), "committed manual RC receipt");
                BlockPos guard = rcOrigin.add(1, 1, 1);
                world.setBlockState(guard.down(), net.minecraft.init.Blocks.STONE.getDefaultState());
                world.setBlockToAir(guard); world.setBlockToAir(guard.up());
                rcSite = RegisteredSites.uuid("rc:0:" + placement.id);
                runtime.registeredSites().rescanAssignments(world, rcOrigin);
                stage++; return;
            }
            if (stage == 3) {
                SimulationData.Site assigned = runtime.data().getSite(rcSite);
                if (assigned == null || runtime.data().getAssets().stream().noneMatch(asset -> rcSite.equals(asset.siteId)
                        && asset.status == SimulationData.AssetState.ACTIVE)) return;
                require("rdp:rduc".equals(assigned.owner), "RC owner");
                System.out.println("[structure-regression] PASS manual RC receipt assigns faction and deploys configured roster");
                finish(server);
            }
        } catch (Throwable failure) {
            System.err.println("[structure-regression] FAIL stage=" + stage);
            failure.printStackTrace();
            finish(server);
        }
    }
    private void finish(MinecraftServer server) { done = true; server.initiateShutdown(); }
    private static void require(boolean value, String message) { if (!value) throw new AssertionError(message); }
}
