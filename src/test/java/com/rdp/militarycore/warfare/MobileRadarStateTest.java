package com.rdp.militarycore.warfare;

import net.minecraft.nbt.NBTTagCompound;
import org.junit.Test;
import static org.junit.Assert.*;

public class MobileRadarStateTest {
    private int coverage(NBTTagCompound state, long now) { return MobileRadarState.coverage(state, 0, now, 256, 100, 25, 20); }
    @Test public void stopRequiresContinuouslyObservedSpinupAndMovementDegradesAgain() {
        NBTTagCompound state = new NBTTagCompound();
        assertEquals(0, coverage(state, 0));
        assertTrue(MobileRadarState.observe(state, 0, 0, 0, true, 0, 20)); assertEquals(64, coverage(state, 0));
        for (long now = 10; now <= 110; now += 10) MobileRadarState.observe(state, 0, 0, 0, false, now, 20);
        assertEquals(256, coverage(state, 110));
        MobileRadarState.observe(state, 0, 1, 0, false, 120, 20); assertEquals(64, coverage(state, 120));
        assertEquals(0, coverage(state, 141));
    }
    @Test public void reloadPreservesIdentityButUnobservedTimeAndDimensionChangesRestartSpinup() {
        NBTTagCompound state = new NBTTagCompound();
        for (long now = 0; now <= 100; now += 10) MobileRadarState.observe(state, 0, 0, 0, false, now, 20);
        NBTTagCompound reopened = state.copy(); assertEquals(256, coverage(reopened, 100));
        MobileRadarState.observe(reopened, 0, 0, 0, false, 1000, 20); assertEquals(64, coverage(reopened, 1000));
        assertEquals(0, MobileRadarState.coverage(state, 1, 100, 256, 100, 25, 20));
        MobileRadarState.observe(reopened, 1, 0, 0, false, 1010, 20);
        assertEquals(64, MobileRadarState.coverage(reopened, 1, 1010, 256, 100, 25, 20));
    }
    @Test public void corruptHistoryCannotBeOverwrittenOrGrantCoverage() {
        NBTTagCompound corrupt = new NBTTagCompound(); corrupt.setInteger("Version", 2);
        NBTTagCompound before = corrupt.copy();
        assertFalse(MobileRadarState.observe(corrupt, 0, 0, 0, false, 100, 20)); assertEquals(before, corrupt); assertEquals(0, coverage(corrupt, 100));
        assertThrows(IllegalArgumentException.class, () -> MobileRadarState.coverage(corrupt, 0, 0, 256, 100, 101, 20));
    }
}
