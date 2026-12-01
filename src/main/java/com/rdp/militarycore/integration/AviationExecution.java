package com.rdp.militarycore.integration;

import com.rdp.militarycore.simulation.AviationRelocation;
import com.rdp.militarycore.simulation.SimulationData;
import net.minecraft.entity.Entity;

/** A loaded native flight controller held by the server runtime. */
public interface AviationExecution {
    String observe(Entity current, long now, SimulationData.Site destination);
    AviationRelocation.Leg observed();
    String flightState();
    void relinquishToPlayer(Entity mount);
    void stop(String reason);
    void release();
}
