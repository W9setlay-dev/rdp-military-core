package com.rdp.militarycore.event;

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
    private final List<NetworkNode> networkNodes;
    private final List<NetworkLink> networkLinks;

    public ScheduledEventDefinition(String id, boolean enabled, String triggerPhase, int dimension,
                                    int delayTicks, int durationTicks, EventSpawnType spawnType,
                                    Vec3d spawnOrigin, String factionId, String module,
                                    String variant, TargetSelector.Query targetQuery,
                                    List<NetworkNode> networkNodes,
                                    List<NetworkLink> networkLinks) {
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
                new ArrayList<NetworkNode>(networkNodes));
        this.networkLinks = Collections.unmodifiableList(
                new ArrayList<NetworkLink>(networkLinks));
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

    public List<NetworkNode> getNetworkNodes() {
        return networkNodes;
    }

    public List<NetworkLink> getNetworkLinks() {
        return networkLinks;
    }

    public enum NetworkRole {
        COMMAND_TRUCK,
        MOBILE_AIR_DEFENSE,
        RADAR_TRUCK,
        S400_RADAR
    }

    public static final class NetworkNode {
        private final String id;
        private final NetworkRole role;
        private final Vec3d offset;

        public NetworkNode(String id, NetworkRole role, Vec3d offset) {
            this.id = requireText(id, "node.id");
            this.role = Objects.requireNonNull(role, "node.role");
            this.offset = Objects.requireNonNull(offset, "node.offset");
        }

        public String getId() {
            return id;
        }

        public NetworkRole getRole() {
            return role;
        }

        public Vec3d getOffset() {
            return offset;
        }
    }

    public static final class NetworkLink {
        private final String from;
        private final String to;

        public NetworkLink(String from, String to) {
            this.from = requireText(from, "link.from");
            this.to = requireText(to, "link.to");
            if (from.equals(to)) {
                throw new IllegalArgumentException("A network link cannot point to itself.");
            }
        }

        public String getFrom() {
            return from;
        }

        public String getTo() {
            return to;
        }
    }
}
