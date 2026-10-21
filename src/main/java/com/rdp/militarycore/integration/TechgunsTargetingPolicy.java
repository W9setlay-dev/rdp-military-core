package com.rdp.militarycore.integration;

public final class TechgunsTargetingPolicy {
    private TechgunsTargetingPolicy() {
    }

    public static boolean isValid(boolean hostile, double angle, double maximumAngle) {
        return hostile && Double.isFinite(angle) && Double.isFinite(maximumAngle)
                && angle >= 0.0D && maximumAngle >= 0.0D && angle <= maximumAngle;
    }
}
