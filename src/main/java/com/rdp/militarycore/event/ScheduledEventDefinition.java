package com.rdp.militarycore.event;

import com.rdp.militarycore.network.FactionNetworkLink;
import com.rdp.militarycore.network.FactionNetworkNode;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public final class ScheduledEventDefinition {
    private final String id;
    private final boolean enabled;
    private final String triggerPhase;
    private final int dimension;
    private final int delayTicks;
    private final int durationTicks;
    private final EventSpawnType spawnType;
    private final Vec3d spawnOrigin;
    private final String factionId;
    private final String module;
    private final String variant;
    private final TargetSelector.Query targetQuery;
    private final List<FactionNetworkNode> networkNodes;
    private final List<FactionNetworkLink> networkLinks;

    public ScheduledEventDefinition(String id, boolean enabled, String triggerPhase, int dimension,
                                    int delayTicks, int durationTicks, EventSpawnType spawnType,
                                    Vec3d spawnOrigin, String factionId, String module,
                                    String variant, TargetSelector.Query targetQuery,
                                    List<FactionNetworkNode> networkNodes,
                                    List<FactionNetworkLink> networkLinks) {
        this.id = requireText(id, "id");
        this.enabled = enabled;
        this.triggerPhase = requireText(triggerPhase, "triggerPhase");
        this.dimension = dimension;
        this.delayTicks = delayTicks;
        this.durationTicks = durationTicks;
        this.spawnType = Objects.requireNonNull(spawnType, "spawnType");
        this.spawnOrigin = Objects.requireNonNull(spawnOrigin, "spawnOrigin");
        this.factionId = requireText(factionId, "factionId");
        this.module = module;
        this.variant = variant;
        this.targetQuery = Objects.requireNonNull(targetQuery, "targetQuery");
        this.networkNodes = Collections.unmodifiableList(
                new ArrayList<FactionNetworkNode>(networkNodes));
        this.networkLinks = Collections.unmodifiableList(
                new ArrayList<FactionNetworkLink>(networkLinks));
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.trim().isEmpty()) {
            throw new IllegalArgumentException(name + " must not be empty.");
        }
        return value;
    }

    public String getId() {
        return id;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public String getTriggerPhase() {
        return triggerPhase;
    }

    public int getDimension() {
        return dimension;
    }

    public int getDelayTicks() {
        return delayTicks;
    }

    public int getDurationTicks() {
        return durationTicks;
    }

    public EventSpawnType getSpawnType() {
        return spawnType;
    }

    public Vec3d getSpawnOrigin() {
        return spawnOrigin;
    }

    public String getFactionId() {
        return factionId;
    }

    public String getModule() {
        return module;
    }

    public String getVariant() {
        return variant;
    }

    public TargetSelector.Query getTargetQuery() {
        return targetQuery;
    }

    public List<FactionNetworkNode> getNetworkNodes() {
        return networkNodes;
    }

    public List<FactionNetworkLink> getNetworkLinks() {
        return networkLinks;
    }
}
