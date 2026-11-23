package com.rdp.militarycore.integration;

import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;
import com.rdp.militarycore.events.CivilizationPhaseAdvanceEvent;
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
    private final LegacyPhaseAccess legacyPhases;
    private String health = "MISSING: Core civilization API unavailable";

    public CivilizationPhaseBridge() {
        Method found = null;
        LegacyPhaseAccess legacy = null;
        Class<?> owner = null;
        try {
            owner = Class.forName("net.vas.rdpcore.api.PhenomenonAPI", false,
                    CivilizationPhaseBridge.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError missing) {
            LOGGER.debug("Core civilization API unavailable", missing);
        }
        if (owner != null) {
            try {
                Method method = owner.getMethod("civilizationPhases", World.class);
                if (method.getReturnType() == NBTTagCompound.class && Modifier.isStatic(method.getModifiers())) {
                    found = method;
                    health = "LIMITED: awaiting Core campaign phase view";
                }
            } catch (NoSuchMethodException missingPhaseView) {
                LOGGER.debug("Core phase snapshot API unavailable; checking public campaign state accessors",
                        missingPhaseView);
            }
            if (found == null) {
                try {
                    legacy = LegacyPhaseAccess.discover(owner);
                } catch (NoSuchMethodException missingLegacyView) {
                    LOGGER.debug("Core civilization phase accessors unavailable", missingLegacyView);
                }
                if (legacy != null) {
                    health = legacy.supportsHarvest()
                            ? "LIMITED: using Core campaign state accessors"
                            : "LIMITED: using Core Flood-only campaign accessor";
                } else {
                    health = "INCOMPATIBLE: Core civilization API descriptor unsupported";
                }
            }
        }
        phases = found;
        legacyPhases = legacy;
    }

    private static final class LegacyPhaseAccess {
        private final Method getCampaignData;
        private final Method getCampaign;
        private final Method getHarvest;
        private final Method getFlood;
        private final Method harvestPhase;
        private final Method harvestRevision;
        private final Method floodPhase;
        private final Method floodRevision;

        private LegacyPhaseAccess(Method getCampaignData, Method getCampaign, Method getHarvest, Method getFlood,
                                  Method harvestPhase, Method harvestRevision, Method floodPhase,
                                  Method floodRevision) {
            this.getCampaignData = getCampaignData;
            this.getCampaign = getCampaign;
            this.getHarvest = getHarvest;
            this.getFlood = getFlood;
            this.harvestPhase = harvestPhase;
            this.harvestRevision = harvestRevision;
            this.floodPhase = floodPhase;
            this.floodRevision = floodRevision;
        }

        private boolean supportsHarvest() {
            return getHarvest != null;
        }

        private static LegacyPhaseAccess discover(Class<?> owner) throws NoSuchMethodException {
            Method getCampaignData = owner.getMethod("getCampaignData", World.class);
            if (!Modifier.isStatic(getCampaignData.getModifiers())
                    || getCampaignData.getReturnType() == Void.TYPE) {
                return null;
            }
            Method getCampaign = instanceMethod(getCampaignData.getReturnType(), "getCampaign");
            Method getHarvest = optionalInstanceMethod(getCampaign.getReturnType(), "getHarvest");
            Method getFlood = instanceMethod(getCampaign.getReturnType(), "getFlood");
            Method harvestPhase = getHarvest == null ? null
                    : accessor(getHarvest.getReturnType(), Enum.class, "phase", "getPhase");
            Method harvestRevision = getHarvest == null ? null
                    : accessor(getHarvest.getReturnType(), Long.TYPE, "startedAt", "getRevision");
            Method floodPhase = accessor(getFlood.getReturnType(), Enum.class, "getPhase");
            Method floodRevision = accessor(getFlood.getReturnType(), Long.TYPE, "getRevision");
            return new LegacyPhaseAccess(getCampaignData, getCampaign, getHarvest, getFlood,
                    harvestPhase, harvestRevision, floodPhase, floodRevision);
        }

        private static Method instanceMethod(Class<?> owner, String name) throws NoSuchMethodException {
            Method method = owner.getMethod(name);
            if (Modifier.isStatic(method.getModifiers())) {
                throw new NoSuchMethodException(owner.getName() + "." + name + " is static");
            }
            return method;
        }

        private static Method optionalInstanceMethod(Class<?> owner, String name) throws NoSuchMethodException {
            Method method;
            try {
                method = owner.getMethod(name);
            } catch (NoSuchMethodException absent) {
                return null;
            }
            if (Modifier.isStatic(method.getModifiers())) {
                throw new NoSuchMethodException(owner.getName() + "." + name + " is static");
            }
            return method;
        }

        private static Method accessor(Class<?> owner, Class<?> returnType, String... names)
                throws NoSuchMethodException {
            for (String name : names) {
                try {
                    Method method = owner.getMethod(name);
                    boolean matches = returnType == Enum.class
                            ? Enum.class.isAssignableFrom(method.getReturnType())
                            : returnType == method.getReturnType();
                    if (!Modifier.isStatic(method.getModifiers()) && matches) {
                        return method;
                    }
                } catch (NoSuchMethodException ignored) {
                    // Try the next versioned accessor name.
                }
            }
            throw new NoSuchMethodException(owner.getName() + " has no compatible accessor");
        }

        private NBTTagCompound read(World world) throws ReflectiveOperationException {
            Object data = getCampaignData.invoke(null, world);
            NBTTagCompound response = new NBTTagCompound();
            response.setInteger("version", 1);
            response.setBoolean("enabled", data != null);
            if (data == null) {
                return response;
            }
            Object campaign = getCampaign.invoke(data);
            Object flood = getFlood.invoke(campaign);
            Object floodValue = floodPhase.invoke(flood);
            if (!(floodValue instanceof Enum)) {
                throw new IllegalStateException("Core returned an invalid civilization phase");
            }
            if (getHarvest == null) {
                response.setString("harvest", "UNAVAILABLE");
                response.setLong("harvestPhaseStartedAt", 0);
            } else {
                Object harvest = getHarvest.invoke(campaign);
                Object harvestValue = harvestPhase.invoke(harvest);
                if (!(harvestValue instanceof Enum)) {
                    throw new IllegalStateException("Core returned an invalid Harvest phase");
                }
                response.setString("harvest", ((Enum<?>) harvestValue).name());
                response.setLong("harvestPhaseStartedAt",
                        ((Number) harvestRevision.invoke(harvest)).longValue());
            }
            response.setString("flood", ((Enum<?>) floodValue).name());
            response.setLong("floodRevision", ((Number) floodRevision.invoke(flood)).longValue());
            return response;
        }
    }

    public String health() {
        return health;
    }

    public void tick(WorldServer world, SimulationRuntime runtime) {
        SimulationData data = runtime.data();
        if ((phases == null && legacyPhases == null) || data.getReadError() != null || data.requiresMigration()
                || world.provider.getDimension() != 0 || world.getTotalWorldTime() % 200 != 0) {
            return;
        }
        try {
            NBTTagCompound phase = phases != null
                    ? (NBTTagCompound) phases.invoke(null, world)
                    : legacyPhases.read(world);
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
            boolean harvestAvailable = phases != null || legacyPhases.supportsHarvest();
            String previousHarvest = data.civilizationPhase("harvest");
            String previousFlood = data.civilizationPhase("flood");
            String harvest = phase.getString("harvest");
            String flood = phase.getString("flood");
            long harvestRevision = phase.getLong("harvestPhaseStartedAt");
            long floodRevision = phase.getLong("floodRevision");
            runtime.submit(() -> {
                if (harvestAvailable) {
                    data.recordCivilizationPhases(harvest, harvestRevision, flood, floodRevision);
                } else {
                    data.recordFloodPhase(flood, floodRevision);
                }
                return null;
            }).whenComplete((ignored, failure) -> {
                if (failure != null) {
                    String nextHealth = "LIMITED: Core phase record write failed ("
                            + failure.getClass().getSimpleName() + ")";
                    if (!nextHealth.equals(health)) {
                        LOGGER.warn("Could not persist Core civilization phases", failure);
                    }
                    health = nextHealth;
                    return;
                }
                try {
                    if (harvestAvailable && !"UNDETERMINED".equals(previousHarvest)
                            && !previousHarvest.equals(harvest)) {
                        runtime.publishCivilizationPhaseAdvance(CivilizationPhaseAdvanceEvent.fromRevision(
                                "harvest", previousHarvest, harvest, harvestRevision));
                    }
                    if (!"UNDETERMINED".equals(previousFlood) && !previousFlood.equals(flood)) {
                        runtime.publishCivilizationPhaseAdvance(CivilizationPhaseAdvanceEvent.fromRevision(
                                "flood", previousFlood, flood, floodRevision));
                    }
                } catch (RuntimeException | LinkageError dispatchFailure) {
                    String nextHealth = "LIMITED: Core phase event dispatch failed ("
                            + dispatchFailure.getClass().getSimpleName() + ")";
                    if (!nextHealth.equals(health)) {
                        LOGGER.error("Could not publish Core civilization phase transition", dispatchFailure);
                    }
                    health = nextHealth;
                    return;
                }
                health = harvestAvailable
                        ? "LIMITED: phase view recorded; physical consequences require owner receipts"
                        : "LIMITED: Flood phase recorded; Core does not expose a Harvest phase view";
            });
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            String nextHealth = "INCOMPATIBLE: Core phase replay failed (" + failure.getClass().getSimpleName() + ")";
            if (!nextHealth.equals(health)) {
                LOGGER.warn("Could not reconcile Core civilization phases", failure);
            }
            health = nextHealth;
        }
    }
}
