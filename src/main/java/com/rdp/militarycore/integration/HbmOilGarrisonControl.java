package com.rdp.militarycore.integration;

import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTankNTM;
import com.hbm.tileentity.machine.oil.TileEntityOilDrillBase;
import com.rdp.militarycore.ai.adapters.ProviderArchive;
import com.rdp.militarycore.simulation.SimulationData;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fml.common.Loader;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class HbmOilGarrisonControl {
    private static final String OIL_DRILL_BASE = "com.hbm.tileentity.machine.oil.TileEntityOilDrillBase";
    private static final String HBM_FLUIDS = "com.hbm.inventory.fluid.Fluids";
    private static final String VERIFIED_HBM = "43b0a3f71e58cca548d3ff1aa01faf45ad2eaa5477adfcaa9d161300b589266d";

    private HbmOilGarrisonControl() {}

    static String providerProblem() {
        if (!Loader.isModLoaded("hbm")) return "HBM CE is unavailable";
        try {
            ClassLoader loader = HbmOilGarrisonControl.class.getClassLoader();
            Method canPump = Class.forName(OIL_DRILL_BASE, false, loader).getMethod("canPump");
            if (canPump.getReturnType() != boolean.class) {
                return "HBM oil-well canPump provider has an incompatible signature";
            }

            Class<?> fluids = Class.forName(HBM_FLUIDS, true, loader);
            Object oil = fluids.getField("OIL").get(null);
            if (oil == null || !"OIL".equals(oil.getClass().getMethod("getName").invoke(oil))) {
                return "HBM Fluids.OIL is unavailable or has an unexpected identity";
            }
            Object forgeFluid = oil.getClass().getMethod("getFF").invoke(oil);
            if (!(forgeFluid instanceof Fluid)
                    || FluidRegistry.getFluidName((Fluid) forgeFluid) == null) {
                return "HBM Fluids.OIL is not registered as a Forge fluid";
            }
            return null;
        } catch (ReflectiveOperationException | LinkageError failure) {
            return "Could not resolve HBM native OIL provider: " + failure;
        }
    }

    static boolean isPersistentlyDeployed(SimulationData.AssetState state) {
        return state == SimulationData.AssetState.ACTIVE || state == SimulationData.AssetState.UNLOADED;
    }

    static List<String> inspect(WorldServer world, SimulationData.Site site, boolean eligible) {
        if (!ProviderArchive.matches(ProviderArchive.sourceOf("hbm"), VERIFIED_HBM)) {
            return Collections.singletonList("HBM oil UNKNOWN provider archive unverified");
        }
        List<String> machines = new ArrayList<>();
        int count = 0;
        boolean complete = true;
        for (int x = site.bounds.min.getX() >> 4; x <= site.bounds.max.getX() >> 4; x++) {
            for (int z = site.bounds.min.getZ() >> 4; z <= site.bounds.max.getZ() >> 4; z++) {
                Chunk chunk = world.getChunkProvider().getLoadedChunk(x, z);
                if (chunk == null) {
                    complete = false;
                    continue;
                }
                for (TileEntity tile : chunk.getTileEntityMap().values()) {
                    if (tile instanceof TileEntityOilDrillBase && !tile.isInvalid()
                            && site.bounds.contains(tile.getPos())) {
                        if (count++ == 16) {
                            machines.add("HBM oil report limited to 16 loaded machines");
                            return machines;
                        }
                        describePump((TileEntityOilDrillBase) tile, eligible, machines);
                    }
                }
            }
        }
        if (!complete) machines.add("HBM oil UNKNOWN some facility chunks are unloaded");
        if (machines.isEmpty()) machines.add("HBM oil UNAVAILABLE no native machine in the loaded facility");
        return machines;
    }

    private static void describePump(TileEntityOilDrillBase pump, boolean eligible, List<String> rows) {
        long power = pump.getPower();
        int required = pump.getPowerReqEff();
        String reference = "HBM oil " + pump.getPos();
        boolean allowed = pump.canPump();
        for (FluidTankNTM tank : pump.getSendingTanks()) {
            if (tank == null || tank.getTankType() != Fluids.OIL) continue;
            int amount = tank.getFill();
            int capacity = tank.getMaxFill();
            String reason = !eligible ? "SUSPENDED facility services unavailable"
                    : !allowed ? "SUSPENDED native pumping disabled"
                    : power < required ? "DEGRADED insufficient native power"
                    : amount >= capacity ? "DEGRADED native oil tank full"
                    : "DEGRADED machine ready; live extraction rate unverified";
            rows.add(reference + " " + reason + " power " + power + "/" + required);
            rows.add(reference + " storage " + (amount > 0 ? "OPERATIONAL" : "DEGRADED")
                    + " physical oil " + amount + "/" + capacity + " mB");
            return;
        }
        rows.add(reference + " UNAVAILABLE native oil output tank missing");
    }
}
