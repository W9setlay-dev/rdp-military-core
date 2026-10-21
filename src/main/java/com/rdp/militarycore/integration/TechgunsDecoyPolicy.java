package com.rdp.militarycore.integration;

public final class TechgunsDecoyPolicy {
    private TechgunsDecoyPolicy() {
    }

    public static boolean isEligible(boolean mcheliAircraft, boolean techgunsHelicopter) {
        return mcheliAircraft || techgunsHelicopter;
    }
}
