package com.rdp.militarycore.testing;

import net.minecraft.nbt.NBTTagCompound;

/** An observed transition, never a substitute for a provider outcome receipt. */
final class TestObservation {
    final long tick;
    final String state, step, detail;

    TestObservation(long tick, String state, String step, String detail) {
        this.tick = tick;
        this.state = state;
        this.step = step;
        this.detail = detail;
    }

    TestObservation(NBTTagCompound nbt) {
        this(nbt.getLong("Tick"), nbt.getString("State"), nbt.getString("Step"), nbt.getString("Detail"));
    }

    boolean matches(String state, String step, String detail) {
        return this.state.equals(state) && this.step.equals(step) && this.detail.equals(detail);
    }

    NBTTagCompound write() {
        NBTTagCompound nbt = new NBTTagCompound();
        nbt.setLong("Tick", tick);
        nbt.setString("State", state);
        nbt.setString("Step", step);
        nbt.setString("Detail", detail);
        return nbt;
    }

    @Override public String toString() { return tick + " | " + state + " | " + step + " | " + detail; }
}
