package com.rdp.militarycore.event;

import com.rdp.militarycore.events.ProjectileInterceptionEvent;
import com.rdp.militarycore.simulation.EventExecution;
import com.rdp.militarycore.simulation.TransportAssignment;
import net.minecraft.util.math.BlockPos;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class CounterstrikeInterceptionTest {
    private EventExecution flying() throws Exception {
        EventExecution queued = new EventExecution(UUID.randomUUID(), "counterstrike-test", String.join("", Collections.nCopies(64, "a")),
                "rdp:rduc", 0, BlockPos.ORIGIN, null, 0, 1, 1200, 2, "respond");
        java.lang.reflect.Method fence = EventExecution.class.getDeclaredMethod("fence", int.class, UUID.class, int.class, String.class, TransportAssignment.class);
        fence.setAccessible(true);
        return ((EventExecution)fence.invoke(queued, 1, UUID.randomUUID(), 1, "tile/0/0", null)).observe();
    }
    private ProjectileInterceptionEvent receipt(EventExecution event, ProjectileInterceptionEvent.Outcome outcome, String provider,
                                                 int dimension, UUID target, UUID operation) {
        return new ProjectileInterceptionEvent(outcome, provider, "rdp:chaos_insurgency", dimension, UUID.randomUUID(), target, null, operation);
    }
    @Test public void confirmedOwnedBodyDestructionCanSettleFailureWithoutInventingImpact() throws Exception {
        EventExecution event = flying();
        assertTrue(LinkedEventRunner.interceptionMatches(event, receipt(event, ProjectileInterceptionEvent.Outcome.DESTROYED, "hbm", 0, event.nativeId(0), event.id)));
        EventExecution failed = event.close(EventExecution.Phase.FAILED, "native_intercepted", 3);
        assertTrue(failed.phase.terminal()); assertFalse(failed.allReceipts()); assertTrue(failed.receipts.isEmpty());
        assertFalse(LinkedEventRunner.interceptionMatches(failed, receipt(failed, ProjectileInterceptionEvent.Outcome.DESTROYED, "hbm", 0, event.nativeId(0), event.id)));
    }
    @Test public void engagementNotificationsUnrelatedBodiesAndConflictingReceiptsCannotTerminateFlight() throws Exception {
        EventExecution event = flying();
        assertFalse(LinkedEventRunner.interceptionMatches(event, receipt(event, ProjectileInterceptionEvent.Outcome.ENGAGED, "hbm", 0, event.nativeId(0), event.id)));
        assertFalse(LinkedEventRunner.interceptionMatches(event, receipt(event, ProjectileInterceptionEvent.Outcome.DESTROYED, "unknown", 0, event.nativeId(0), event.id)));
        assertFalse(LinkedEventRunner.interceptionMatches(event, receipt(event, ProjectileInterceptionEvent.Outcome.DESTROYED, "wartech", 1, event.nativeId(0), event.id)));
        assertFalse(LinkedEventRunner.interceptionMatches(event, receipt(event, ProjectileInterceptionEvent.Outcome.DESTROYED, "mcheli", 0, UUID.randomUUID(), event.id)));
        assertFalse(LinkedEventRunner.interceptionMatches(event, receipt(event, ProjectileInterceptionEvent.Outcome.DESTROYED, "hbm", 0, event.nativeId(0), UUID.randomUUID())));
        assertTrue(LinkedEventRunner.interceptionMatches(event, receipt(event, ProjectileInterceptionEvent.Outcome.DESTROYED, "wartech", 0, event.nativeId(0), null)));
    }
}
