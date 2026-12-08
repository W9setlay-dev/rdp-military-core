package com.rdp.militarycore;

import com.rdp.militarycore.events.PhaseAdvanceEvent;
import com.rdp.militarycore.events.EventExecutionChangedEvent;
import com.rdp.militarycore.simulation.EventExecution;
import org.junit.Test;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

public class FactionEventBusTest {
    @Test
    public void deliversTypedEventsAndStopsAfterSubscriptionCloses() {
        FactionEventBus bus = new FactionEventBus();
        AtomicInteger received = new AtomicInteger();
        FactionEventBus.Subscription subscription = bus.subscribe(
                PhaseAdvanceEvent.class, event -> received.incrementAndGet());
        PhaseAdvanceEvent event = new PhaseAdvanceEvent(UUID.randomUUID(), "SEARCH", "TRACK");

        bus.post(event);
        subscription.close();
        bus.post(event);

        assertEquals(1, received.get());
    }

    @Test
    public void observerFailureDoesNotPreventDeliveryOfTheExecutionSnapshot() {
        FactionEventBus bus = new FactionEventBus();
        List<RuntimeException> reported = new ArrayList<>();
        List<EventExecution> received = new ArrayList<>();
        RuntimeException failure = new IllegalStateException("observer failed");
        bus.subscribe(EventExecutionChangedEvent.class, event -> { throw failure; });
        bus.subscribe(EventExecutionChangedEvent.class, event -> received.add(event.getExecution()));
        EventExecution execution = new EventExecution(UUID.randomUUID(), "test", String.join("", java.util.Collections.nCopies(64, "a")),
                "rdp:rduc", 0, null, null, 0, 10, 20, 10, "launch");

        bus.postObservation(new EventExecutionChangedEvent(execution), reported::add);

        assertEquals(1, reported.size());
        assertSame(failure, reported.get(0));
        assertEquals(1, received.size());
        assertSame(execution, received.get(0));
    }
}
