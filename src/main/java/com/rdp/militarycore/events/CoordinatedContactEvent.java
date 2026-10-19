package com.rdp.militarycore.events;

import com.rdp.militarycore.FactionEvent;
import java.util.Objects;
import java.util.UUID;

public final class CoordinatedContactEvent implements FactionEvent {
    private final UUID sourceEntityId;
    private final UUID targetEntityId;
    private final int dimension;

    public CoordinatedContactEvent(UUID sourceEntityId, UUID targetEntityId, int dimension) {
        this.sourceEntityId = Objects.requireNonNull(sourceEntityId, "sourceEntityId");
        this.targetEntityId = Objects.requireNonNull(targetEntityId, "targetEntityId");
        this.dimension = dimension;
    }

    public UUID getSourceEntityId() {
        return sourceEntityId;
    }

    public UUID getTargetEntityId() {
        return targetEntityId;
    }

    public int getDimension() {
        return dimension;
    }
}
