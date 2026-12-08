package com.rdp.militarycore.events;

import com.rdp.militarycore.FactionEvent;
import com.rdp.militarycore.simulation.EventExecution;

import java.util.Objects;

/** A server-side notification that the linked scheduler committed an execution snapshot. */
public final class EventExecutionChangedEvent implements FactionEvent {
    private final EventExecution execution;

    public EventExecutionChangedEvent(EventExecution execution) {
        this.execution = Objects.requireNonNull(execution, "execution");
    }

    /**
     * Returns the persisted execution, including its source correlation ID and verified native receipts.
     * Observers can query the save for the latest snapshot if they miss a notification.
     */
    public EventExecution getExecution() {
        return execution;
    }
}
