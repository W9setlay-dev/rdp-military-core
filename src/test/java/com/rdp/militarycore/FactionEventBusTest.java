package com.rdp.militarycore;

import com.rdp.militarycore.events.PhaseAdvanceEvent;
import org.junit.Test;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.assertEquals;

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
}
