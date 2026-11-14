package com.rdp.militarycore.integration;

import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/** Reads the optional Core campaign contract on the overworld server thread. */
public final class CivilizationPhaseBridge {
    private static final Logger LOGGER = LogManager.getLogger("rdp_military_civilization");
    private final Method phases;
    private String health = "MISSING: Core civilization API unavailable";

    public CivilizationPhaseBridge() {
        Method found = null;
        try {
            Class<?> owner = Class.forName("net.vas.rdpcore.api.PhenomenonAPI", false,
                    CivilizationPhaseBridge.class.getClassLoader());
            Method method = owner.getMethod("civilizationPhases", World.class);
            if (method.getReturnType() == NBTTagCompound.class && Modifier.isStatic(method.getModifiers())) {
                found = method;
                health = "LIMITED: awaiting Core campaign phase view";
            } else {
                health = "INCOMPATIBLE: unexpected Core civilization API descriptor";
            }
        } catch (ClassNotFoundException | NoSuchMethodException | LinkageError missing) {
            LOGGER.debug("Core civilization API unavailable", missing);
        }
        phases = found;
    }

    public String health() {
        return health;
    }

    public void tick(WorldServer world, SimulationRuntime runtime) {
        SimulationData data = runtime.data();
        if (phases == null || data.getReadError() != null || data.requiresMigration()
                || world.provider.getDimension() != 0 || world.getTotalWorldTime() % 200 != 0) {
            return;
        }
        try {
            NBTTagCompound phase = (NBTTagCompound) phases.invoke(null, world);
            if (phase == null || phase.getInteger("version") != 1 || !phase.hasKey("enabled", 1)) {
                throw new IllegalArgumentException("Unsupported Core civilization API response");
            }
            if (!phase.getBoolean("enabled")) {
                health = "DISABLED: Core campaign is disabled";
                return;
            }
            if (!phase.hasKey("harvestPhaseStartedAt", 4) || !phase.hasKey("floodRevision", 4)) {
                throw new IllegalArgumentException("Core civilization phase is missing its revision");
            }
            runtime.submit(() -> {
                data.recordCivilizationPhases(phase.getString("harvest"), phase.getLong("harvestPhaseStartedAt"),
                        phase.getString("flood"), phase.getLong("floodRevision"));
                return null;
            }).thenRun(() -> health = "LIMITED: phase view recorded; physical consequences require owner receipts");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            String nextHealth = "INCOMPATIBLE: Core phase replay failed (" + failure.getClass().getSimpleName() + ")";
            if (!nextHealth.equals(health)) {
                LOGGER.warn("Could not reconcile Core civilization phases", failure);
            }
            health = nextHealth;
        }
    }
}
