package com.rdp.militarycore.event;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import org.junit.Test;
import java.util.UUID;
import static org.junit.Assert.*;

public class ScheduledEventSavedDataTest {
    @Test public void nativeFlightRequiresEveryOriginalBodyImpactAcrossColdReopen() {
        ScheduledEventSavedData data = new ScheduledEventSavedData("test");
        UUID source = UUID.randomUUID(), operation = ScheduledEventSavedData.identity("missile", source);
        UUID first = UUID.randomUUID(), second = UUID.randomUUID();
        data.record(row("missile", source, 0, "DISPATCHING"));
        data.prepareNativeBody(operation, first); data.prepareNativeBody(operation, second);
        data.record(row("missile", source, 0, "ACTIVE"));
        assertFalse(ScheduledEventSavedData.nativeFlightComplete(data.find(operation)));
        assertFalse(data.observeNativeImpact(operation, UUID.randomUUID(), 0));
        assertFalse(data.observeNativeImpact(operation, first, 7));
        assertTrue(data.observeNativeImpact(operation, first, 0));
        assertFalse(data.observeNativeImpact(operation, first, 0));
        assertFalse(ScheduledEventSavedData.nativeFlightComplete(data.find(operation)));
        ScheduledEventSavedData reopened = new ScheduledEventSavedData("test");
        reopened.readFromNBT(data.writeToNBT(new NBTTagCompound()));
        assertEquals(1, reopened.reservations().size());
        assertFalse(ScheduledEventSavedData.nativeFlightComplete(reopened.find(operation)));
        assertTrue(reopened.observeNativeImpact(operation, second, 0));
        assertTrue(ScheduledEventSavedData.nativeFlightComplete(reopened.find(operation)));
        reopened.record(row("missile", source, 0, "COMPLETED"));
        assertTrue(reopened.reservations().isEmpty());
        assertEquals(2, reopened.find(operation).getTagList("NativeBodies", 10).tagCount());
        assertFalse(reopened.observeNativeImpact(operation, second, 0));
    }

    @Test public void missingNativeOutcomeHoldsReservationWithoutInventingImpact() {
        ScheduledEventSavedData data = new ScheduledEventSavedData("test"); UUID source = UUID.randomUUID();
        UUID operation = ScheduledEventSavedData.identity("missile", source), body = UUID.randomUUID();
        data.record(row("missile", source, 0, "DISPATCHING")); data.prepareNativeBody(operation, body);
        assertThrows(IllegalArgumentException.class, () -> data.prepareNativeBody(operation, body));
        data.record(row("missile", source, 0, "RECONCILE_NEEDED"));
        assertFalse(data.observeNativeImpact(operation, body, 0));
        assertFalse(ScheduledEventSavedData.nativeFlightComplete(data.find(operation)));
        assertEquals(1, data.reservations().size());
        assertThrows(IllegalStateException.class, () -> data.prepareNativeBody(operation, UUID.randomUUID()));
        assertFalse(ScheduledEventSavedData.nativeFlightComplete(row("empty", source, 0, "ACTIVE")));
    }

    @Test public void corruptNativeBodyHistoryCannotOverwriteSavedReceipts() {
        ScheduledEventSavedData data = new ScheduledEventSavedData("test"); UUID source = UUID.randomUUID();
        UUID operation = ScheduledEventSavedData.identity("missile", source);
        data.record(row("missile", source, 0, "DISPATCHING")); data.prepareNativeBody(operation, UUID.randomUUID());
        NBTTagCompound corrupt = data.writeToNBT(new NBTTagCompound());
        NBTTagList bodies = corrupt.getTagList("Records", 10).getCompoundTagAt(0).getTagList("NativeBodies", 10);
        bodies.appendTag(bodies.getCompoundTagAt(0).copy());
        assertThrows(IllegalArgumentException.class, () -> data.readFromNBT(corrupt));
        assertEquals(1, data.find(operation).getTagList("NativeBodies", 10).tagCount());
    }
    @Test public void terminalReceiptKeepsItsObservedTargetForCrossOwnerDeconfliction() {
        ScheduledEventSavedData data = new ScheduledEventSavedData("test"); UUID operation = UUID.randomUUID();
        NBTTagCompound initial = row("event", operation, 0, "ACTIVE"), target = new NBTTagCompound();
        target.setDouble("X", -10); target.setDouble("Y", 64); target.setDouble("Z", 10); initial.setTag("Target", target); data.record(initial);
        NBTTagCompound completed = row("event", operation, 0, "COMPLETED"); completed.setLong("ChangedAt", 100); data.record(completed);
        ScheduledEventSavedData reopened = new ScheduledEventSavedData("test"); reopened.readFromNBT(data.writeToNBT(new NBTTagCompound()));
        assertEquals(-10, reopened.records().get(0).getCompoundTag("Target").getDouble("X"), 0);
        assertEquals(100, reopened.records().get(0).getLong("ChangedAt"));
        completed.setLong("ChangedAt", -1); assertThrows(IllegalArgumentException.class, () -> data.record(completed));
    }
    private static NBTTagCompound row(String definition, UUID operation, int dimension, String state) {
        NBTTagCompound row = new NBTTagCompound();
        row.setString("Definition", definition);
        row.setUniqueId("Operation", operation);
        row.setInteger("Dimension", dimension);
        row.setInteger("Remaining", 37);
        row.setString("State", state);
        row.setString("Revision", "pinned");
        return row;
    }

    @Test public void survivesRepeatedReopenAndIsolatesDimensionsAndDefinitions() {
        ScheduledEventSavedData data = new ScheduledEventSavedData("test");
        UUID operation = UUID.randomUUID();
        data.record(row("first", operation, 0, "PENDING"));
        data.record(row("second", operation, 7, "ACTIVE"));
        for (int reopen = 0; reopen < 3; reopen++) {
            ScheduledEventSavedData loaded = new ScheduledEventSavedData("test");
            loaded.readFromNBT(data.writeToNBT(new NBTTagCompound()));
            data = loaded;
        }
        assertEquals(1, data.records(0).size());
        assertEquals(1, data.records(7).size());
        assertEquals(37, data.records(0).get(0).getInteger("Remaining"));
        assertEquals("ACTIVE", data.records(7).get(0).getString("State"));
    }

    @Test public void snapshotsCannotMutateAuthoritativeState() {
        ScheduledEventSavedData data = new ScheduledEventSavedData("test");
        UUID operation = UUID.randomUUID();
        NBTTagCompound source = row("event", operation, 0, "DISPATCHING");
        data.record(source);
        source.setString("State", "COMPLETED");
        data.records(0).get(0).setString("State", "COMPLETED");
        assertEquals("DISPATCHING", data.find(ScheduledEventSavedData.identity("event", operation)).getString("State"));
        source.setString("State", "RECONCILE_NEEDED");
        data.record(source);
        assertEquals(1, data.records(0).size());
        assertEquals("RECONCILE_NEEDED", data.records(0).get(0).getString("State"));
    }

    @Test public void corruptReadDoesNotReplaceExistingRecords() {
        ScheduledEventSavedData data = new ScheduledEventSavedData("test");
        UUID operation = UUID.randomUUID();
        data.record(row("event", operation, 0, "PENDING"));
        NBTTagCompound bad = data.writeToNBT(new NBTTagCompound());
        NBTTagList rows = bad.getTagList("Records", 10);
        rows.appendTag(rows.getCompoundTagAt(0).copy());
        try { data.readFromNBT(bad); fail("Duplicate receipt accepted"); }
        catch (IllegalArgumentException expected) { assertEquals(1, data.records(0).size()); }
    }

    @Test public void rejectsUnknownStatesVersionsAndNonFiniteTargets() {
        ScheduledEventSavedData data = new ScheduledEventSavedData("test");
        NBTTagCompound row = row("event", UUID.randomUUID(), 0, "invented");
        try { data.record(row); fail("Unknown state accepted"); }
        catch (IllegalArgumentException expected) { assertTrue(data.records(0).isEmpty()); }
        row.setString("State", "PENDING");
        NBTTagCompound position = new NBTTagCompound();
        position.setDouble("X", Double.NaN);
        position.setDouble("Y", 64);
        position.setDouble("Z", 0);
        row.setTag("Target", position);
        try { data.record(row); fail("NaN target accepted"); }
        catch (IllegalArgumentException expected) { assertTrue(data.records(0).isEmpty()); }
        NBTTagCompound bad = data.writeToNBT(new NBTTagCompound());
        bad.setInteger("SchemaVersion", 99);
        try { data.readFromNBT(bad); fail("Future schema accepted"); }
        catch (IllegalArgumentException expected) { assertTrue(data.records(0).isEmpty()); }
    }
}
