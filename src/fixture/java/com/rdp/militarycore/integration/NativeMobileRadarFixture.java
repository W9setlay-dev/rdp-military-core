package com.rdp.militarycore.integration;

import com.google.gson.JsonParser;
import com.rdp.militarycore.simulation.*;
import com.rdp.militarycore.warfare.MobileRadarState;
import com.wartec.wartecmod.port.entity.EntityWarTechBase;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import java.util.UUID;

/** Controlled native radar displacement and cold spin-up recovery, not autonomous convoy driving. */
final class NativeMobileRadarFixture {
    private static final UUID SITE = new UUID(20261214, 901);
    private static final String OWNER = "rdp:rduc";
    private EntityWarTechBase radar;
    private BlockPos origin;
    private int stage, started, storedPower;
    boolean step(SimulationRuntime runtime, WorldServer world, int tick) throws Exception {
        if (Boolean.getBoolean("rdp.airDefense.fixtureRadarResume")) return reopen(runtime, world, tick);
        if (origin == null) {
            if (tick < 40) return false;
            origin = new BlockPos(world.getSpawnPoint().getX() + 32, 64, world.getSpawnPoint().getZ() + 32);
            world.getGameRules().setOrCreateGameRule("doMobSpawning", "false");
            for (BlockPos p : BlockPos.getAllInBox(origin, origin.add(24, 0, 24))) world.setBlockState(p, Blocks.STONE.getDefaultState());
            runtime.data().registerSite(new SimulationData.Site(SITE, new SiteBounds(0, origin, origin.add(32, 24, 32)), "rpuc_forward_base", OWNER, 32));
            RcSiteConfig.Slot slot = new RcSiteConfig.Slot(new JsonParser().parse("{\"id\":\"radar\",\"type\":\"RADAR_TRUCK\",\"offset\":[8,1,8],\"facing\":\"south\",\"initialPower\":1000000}").getAsJsonObject(), true, false);
            check(SiteDeployment.Vehicle.available(slot), "verified native radar provider available");
            radar = (EntityWarTechBase)SiteDeployment.Vehicle.create(world, slot, OWNER); SiteDeployment.Vehicle.supply(radar, slot);
            radar.setPosition(origin.getX() + 8.5, 65, origin.getZ() + 8.5); radar.setDeployed(true); radar.setLegacyFireMode(0);
            check(WarTechProvider.mobileDefenseCoverage(radar, OWNER, 256, true) == 0, "unenrolled native radar receives no core coverage");
            runtime.data().bindAsset(radar.getUniqueID(), SITE, 0, String.valueOf(net.minecraft.entity.EntityList.getKey(radar)), "fixture_radar", SITE);
            radar.getEntityData().setUniqueId(SiteDeployment.VEHICLE_SITE, SITE);
            check(world.spawnEntity(radar), "original finite-power native radar spawned"); return false;
        }
        if (runtime.activeAsset(radar) == null) return false;
        int coverage = WarTechProvider.mobileDefenseCoverage(radar, OWNER, 256, true);
        if (stage == 0) {
            if (coverage != 256) return false;
            check(true, "stationary native radar gains full coverage after observed spinup");
            check(WarTechProvider.mobileDefenseCoverage(radar, "rdp:chaos_insurgency", 256, true) == 0, "wrong faction cannot use native radar coverage");
            storedPower = radar.getLegacyPower(); radar.setLegacyPower(0); started = tick; stage = 1; return false;
        }
        if (stage == 1) {
            if (tick - started < 20) return false;
            check(coverage == 0, "native power loss removes core radar coverage");
            radar.setLegacyPower(storedPower); started = tick; stage = 2; return false;
        }
        if (stage == 2) {
            if (tick - started < 20) return false;
            if (tick - started == 20) check(coverage == 64, "power restoration requires spinup instead of instant full coverage");
            if (coverage != 256) return false;
            check(coverage == 256, "continuous powered observations restore full coverage");
            radar.setPosition(radar.posX + 4, radar.posY, radar.posZ); started = tick; stage = 3; return false;
        }
        if (tick - started < 30) return false;
        check(coverage == 64, "controlled native displacement degrades coverage");
        NBTTagCompound state = radar.getEntityData().getCompoundTag(MobileRadarState.TAG);
        NBTTagCompound journal = RegisteredSites.Journal.get(world).operation(SITE, "radar-fixture", true);
        journal.setUniqueId("Radar", radar.getUniqueID()); journal.setLong("StoppedSince", state.getLong("StoppedSince")); journal.setInteger("Power", radar.getLegacyPower());
        ((net.minecraft.world.storage.WorldSavedData)RegisteredSites.Journal.get(world)).markDirty();
        world.getMinecraftServer().getCommandManager().executeCommand(world.getMinecraftServer(), "save-all flush");
        System.out.println("[mobile-radar-fixture] PASS native movement degradation, power gate and interrupted spinup"); return true;
    }
    private boolean reopen(SimulationRuntime runtime, WorldServer world, int tick) {
        if (tick < 40) return false;
        NBTTagCompound journal = RegisteredSites.Journal.get(world).operation(SITE, "radar-fixture", false);
        Entity original = world.getEntityFromUuid(journal.getUniqueId("Radar"));
        if (!(original instanceof EntityWarTechBase) || runtime.activeAsset(original) == null) return false;
        radar = (EntityWarTechBase)original;
        if (stage == 0) {
            check(radar.getLegacyPower() > 0 && radar.getLegacyPower() <= journal.getInteger("Power"), "original native UUID and finite power survive cold restart");
            check(radar.getEntityData().getCompoundTag(MobileRadarState.TAG).getLong("StoppedSince") == journal.getLong("StoppedSince"), "original spinup history survives cold restart");
            check(WarTechProvider.mobileDefenseCoverage(radar, OWNER, 256, true) == 64, "cold restart cannot bypass unfinished spinup"); stage = 1;
        }
        if (WarTechProvider.mobileDefenseCoverage(radar, OWNER, 256, true) != 256) return false;
        check(radar.getEntityData().getCompoundTag(MobileRadarState.TAG).getLong("StoppedSince") == journal.getLong("StoppedSince"), "same radar completes remaining observed spinup");
        System.out.println("[mobile-radar-fixture] PASS process-restart same radar, finite power and remaining spinup"); return true;
    }
    private static void check(boolean condition, String detail) { if (!condition) throw new AssertionError(detail); System.out.println("[mobile-radar-fixture] PASS " + detail); }
}
