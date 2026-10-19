package com.rdp.militarycore.events;

import com.rdp.militarycore.FactionEvent;
import com.rdp.militarycore.faction.FactionIds;
import net.minecraft.util.math.BlockPos;
import java.util.Objects;
import java.util.UUID;

public final class ArtilleryStrikeEvent implements FactionEvent {
    private final UUID strikeId;
    private final String factionId;
    private final int dimension;
    private final BlockPos targetPosition;

    public ArtilleryStrikeEvent(UUID strikeId, String factionId, int dimension, BlockPos targetPosition) {
        this.strikeId = Objects.requireNonNull(strikeId, "strikeId");
        this.factionId = FactionIds.requireValid(factionId);
        this.dimension = dimension;
        this.targetPosition = Objects.requireNonNull(targetPosition, "targetPosition");
    }

    public UUID getStrikeId() {
        return strikeId;
    }

    public String getFactionId() {
        return factionId;
    }

    public int getDimension() {
        return dimension;
    }

    public BlockPos getTargetPosition() {
        return targetPosition;
    }
}
