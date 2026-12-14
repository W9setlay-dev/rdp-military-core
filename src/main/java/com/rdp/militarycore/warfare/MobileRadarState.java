package com.rdp.militarycore.warfare;

import net.minecraft.nbt.NBTTagCompound;

/** Entity-owned observation history; a missing observation cannot grant full mobile radar coverage. */
public final class MobileRadarState {
    public static final String TAG = "RdpMobileRadar";
    private MobileRadarState() {}
    public static boolean observe(NBTTagCompound state, int dimension, double x, double z, boolean moving, long now, int freshness) {
        if (now < 0 || freshness < 1 || !Double.isFinite(x) || !Double.isFinite(z) || !valid(state)) return false;
        boolean first = state.isEmpty();
        boolean discontinuity = !first && (state.getInteger("Dimension") != dimension || now < state.getLong("Observed")
                || now - state.getLong("Observed") > freshness);
        boolean displaced = !first && (Math.abs(x - state.getDouble("X")) > .05 || Math.abs(z - state.getDouble("Z")) > .05);
        if (first || discontinuity || moving || displaced || state.getBoolean("Moving")) state.setLong("StoppedSince", now);
        state.setInteger("Version", 1); state.setInteger("Dimension", dimension);
        state.setDouble("X", x); state.setDouble("Z", z); state.setLong("Observed", now); state.setBoolean("Moving", moving || displaced);
        return true;
    }
    public static int coverage(NBTTagCompound state, int dimension, long now, int configured, int spinup, int movingPercent, int freshness) {
        if (configured < 0 || spinup < 1 || movingPercent < 0 || movingPercent > 100 || freshness < 1) throw new IllegalArgumentException("Invalid mobile radar policy");
        if (state.isEmpty() || !valid(state) || state.getInteger("Dimension") != dimension || now < state.getLong("Observed")
                || now - state.getLong("Observed") > freshness) return 0;
        if (state.getBoolean("Moving") || now - state.getLong("StoppedSince") < spinup) return (int)((long)configured * movingPercent / 100);
        return configured;
    }
    private static boolean valid(NBTTagCompound state) {
        return state.isEmpty() || state.hasKey("Version", 3) && state.getInteger("Version") == 1 && state.hasKey("Dimension", 3) && state.hasKey("X", 6) && state.hasKey("Z", 6)
                && Double.isFinite(state.getDouble("X")) && Double.isFinite(state.getDouble("Z")) && state.hasKey("Observed", 4) && state.hasKey("StoppedSince", 4)
                && state.hasKey("Moving", 1) && state.getLong("StoppedSince") >= 0 && state.getLong("Observed") >= state.getLong("StoppedSince");
    }
}
