package com.rdp.militarycore.warfare;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import org.junit.Test;
import java.util.UUID;
import static org.junit.Assert.*;
import static com.rdp.militarycore.warfare.StrikeLedgerSavedData.*;

public class StrikeLedgerTest {
    @Test public void reconciliationDoesNotInventSuccessfulSortiesAndRetirementCannotFreeTheAirframe() {
        StrikeLedgerSavedData data = new StrikeLedgerSavedData("test"); UUID frame = UUID.randomUUID(), pilot = UUID.randomUUID();
        UUID id = plan(data, UUID.randomUUID(), frame, pilot, BlockPos.ORIGIN, 1).getUniqueId("Id");
        data.advance(id, Phase.RECONCILE_NEEDED, 2, "native_outcome_unknown");
        assertThrows(IllegalArgumentException.class, () -> plan(data, UUID.randomUUID(), frame, pilot, new BlockPos(100, 64, 100), 3));
        assertTrue(data.resolve(id, 3, false)); assertFalse(data.resolve(id, 3, false)); assertEquals(0, data.airframe(frame).getInteger("Missions"));
        UUID next = plan(data, UUID.randomUUID(), frame, pilot, new BlockPos(100, 64, 100), 204).getUniqueId("Id");
        data.advance(next, Phase.RECONCILE_NEEDED, 205, "unrecoverable"); data.resolve(next, 206, true);
        assertThrows(IllegalArgumentException.class, () -> plan(data, UUID.randomUUID(), frame, pilot, new BlockPos(200, 64, 200), 500));
        assertTrue(data.airframe(frame).getBoolean("Retired")); assertFalse(data.airframe(frame).getBoolean("Destroyed"));
    }
    @Test public void onStationCanCancelBeforeWeaponReleaseAndBadTimestampCannotMutate() {
        StrikeLedgerSavedData data = new StrikeLedgerSavedData("test");
        UUID id = plan(data, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), BlockPos.ORIGIN, 1).getUniqueId("Id");
        data.advance(id, Phase.ASSEMBLING, 2, "crew"); data.advance(id, Phase.STAGED, 3, "runway");
        data.advance(id, Phase.IN_FLIGHT, 4, "airborne"); data.advance(id, Phase.ON_STATION, 5, "orbit");
        NBTTagCompound before = data.find(id);
        assertThrows(IllegalArgumentException.class, () -> data.cancel(id, 1)); assertEquals(before, data.find(id));
        assertTrue(data.cancel(id, 6)); assertTrue(data.find(id).getBoolean("RecoveryPending"));
    }
    private NBTTagCompound plan(StrikeLedgerSavedData data, UUID operation, UUID aircraft, UUID pilot, BlockPos target, long now) {
        return data.plan("mcheli:cas", operation, "rdp:rduc", 0, new UUID(0, 1), aircraft, pilot, Profile.CAS, target, now, WarfareConfig.defaults());
    }
    @Test public void cancellationAndReopenKeepAirframeReservedUntilNativeRecovery() {
        StrikeLedgerSavedData data = new StrikeLedgerSavedData("test"); UUID aircraft = UUID.randomUUID(), pilot = UUID.randomUUID();
        UUID id = plan(data, UUID.randomUUID(), aircraft, pilot, BlockPos.ORIGIN, 1).getUniqueId("Id");
        data.advance(id, Phase.ASSEMBLING, 2, "crew_ready"); data.advance(id, Phase.STAGED, 3, "native_runway"); data.advance(id, Phase.IN_FLIGHT, 4, "native_takeoff");
        assertTrue(data.cancel(id, 5)); assertFalse(data.cancel(id, 5));
        StrikeLedgerSavedData reopened = new StrikeLedgerSavedData("test"); reopened.readFromNBT(data.writeToNBT(new NBTTagCompound()));
        assertTrue(reopened.find(id).getBoolean("RecoveryPending"));
        assertThrows(IllegalArgumentException.class, () -> plan(reopened, UUID.randomUUID(), aircraft, pilot, new BlockPos(100, 0, 0), 6));
        reopened.confirmCancelledRecovery(id, 7, false);
        assertThrows(IllegalArgumentException.class, () -> plan(reopened, UUID.randomUUID(), aircraft, pilot, new BlockPos(100, 0, 0), 8));
        assertNotNull(plan(reopened, UUID.randomUUID(), aircraft, pilot, new BlockPos(100, 0, 0), 208));
    }
    @Test public void deconflictionUsesNegativeGridCoordinatesAndVerifiedFailedAssessment() {
        StrikeLedgerSavedData data = new StrikeLedgerSavedData("test");
        UUID id = plan(data, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), new BlockPos(-1, 64, -1), 1).getUniqueId("Id");
        assertThrows(IllegalArgumentException.class, () -> plan(data, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), new BlockPos(-2, 64, -2), 2));
        data.assessFailure(id, "native_miss_receipt");
        assertNotNull(plan(data, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), new BlockPos(-2, 64, -2), 2));
        assertThrows(IllegalArgumentException.class, () -> plan(data, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), new BlockPos(200, 64, 200), 3));
    }
    @Test public void engagedCannotCancelAndDestroyedAirframeCannotReturnToPool() {
        StrikeLedgerSavedData data = new StrikeLedgerSavedData("test"); UUID aircraft = UUID.randomUUID(), pilot = UUID.randomUUID();
        UUID id = plan(data, UUID.randomUUID(), aircraft, pilot, BlockPos.ORIGIN, 1).getUniqueId("Id");
        data.advance(id, Phase.ASSEMBLING, 2, "crew"); data.advance(id, Phase.STAGED, 3, "runway"); data.advance(id, Phase.IN_FLIGHT, 4, "airborne");
        data.advance(id, Phase.ON_STATION, 5, "native_orbit"); data.advance(id, Phase.ENGAGED, 6, "native_release");
        assertThrows(IllegalArgumentException.class, () -> data.cancel(id, 7));
        data.advance(id, Phase.DESTROYED, 7, "native_destruction");
        assertThrows(IllegalArgumentException.class, () -> plan(data, UUID.randomUUID(), aircraft, pilot, new BlockPos(100, 0, 0), 2000));
        assertThrows(IllegalArgumentException.class, () -> data.readFromNBT(new NBTTagCompound())); assertEquals("DESTROYED", data.find(id).getString("Phase"));
    }
}
