package com.rdp.militarycore.events;

import com.rdp.militarycore.FactionEvent;

import java.util.UUID;

/** Availability observed after a durable factory repair or a subsequent physical loss. */
public final class FacilityServiceChangedEvent implements FactionEvent {
    public final UUID site;
    public final int dimension;
    public final String owner;
    public final String receipt;
    public final boolean available;

    public FacilityServiceChangedEvent(UUID site, int dimension, String owner, String receipt, boolean available) {
        this.site = site;
        this.dimension = dimension;
        this.owner = owner;
        this.receipt = receipt;
        this.available = available;
    }
}
