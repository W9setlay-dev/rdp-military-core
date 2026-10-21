package com.rdp.militarycore.ai;

final class CountermeasureThreatPolicy {
    private CountermeasureThreatPolicy() {
    }

    static boolean isValid(boolean sameWorld, boolean alive, boolean targetsAircraft,
                           double distanceSquared, double maximumDistanceSquared) {
        return sameWorld && alive && targetsAircraft
                && distanceSquared >= 0.0D
                && distanceSquared <= maximumDistanceSquared;
    }
}
