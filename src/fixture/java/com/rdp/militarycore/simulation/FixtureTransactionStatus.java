package com.rdp.militarycore.simulation;
/** Keeps fixture writes off an outstanding production transaction. */
public final class FixtureTransactionStatus {
    private FixtureTransactionStatus() {}
    public static boolean pending(SimulationData data) { return data.isWritePending(); }
}
