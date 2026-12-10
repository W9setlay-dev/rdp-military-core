package com.rdp.militarycore.event;

import com.rdp.militarycore.network.FactionNetworkLink;
import com.rdp.militarycore.network.FactionNetworkNode;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public final class ScheduledEventDefinition {
    public enum SpawnOriginMode {
        STATIC,
        NEAREST_CONFIGURED_RDUC_DEFENSE_SITE
    }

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
    private final EscalationTrigger escalationTrigger;
    private final MilitaryEscalationTrigger militaryEscalationTrigger;
    private final SpawnOriginMode spawnOriginMode;

    public ScheduledEventDefinition(String id, boolean enabled, String triggerPhase, int dimension,
                                    int delayTicks, int durationTicks, EventSpawnType spawnType,
                                    Vec3d spawnOrigin, String factionId, String module,
                                    String variant, TargetSelector.Query targetQuery,
                                    List<FactionNetworkNode> networkNodes,
                                    List<FactionNetworkLink> networkLinks) {
        this(id, enabled, triggerPhase, dimension, delayTicks, durationTicks, spawnType,
                spawnOrigin, factionId, module, variant, targetQuery, networkNodes, networkLinks, null,
                SpawnOriginMode.STATIC);
    }

    public ScheduledEventDefinition(String id, boolean enabled, String triggerPhase, int dimension,
                                    int delayTicks, int durationTicks, EventSpawnType spawnType,
                                    Vec3d spawnOrigin, String factionId, String module,
                                    String variant, TargetSelector.Query targetQuery,
                                    List<FactionNetworkNode> networkNodes,
                                    List<FactionNetworkLink> networkLinks,
                                    EscalationTrigger escalationTrigger) {
        this(id, enabled, triggerPhase, dimension, delayTicks, durationTicks, spawnType,
                spawnOrigin, factionId, module, variant, targetQuery, networkNodes, networkLinks,
                escalationTrigger, SpawnOriginMode.STATIC);
    }

    public ScheduledEventDefinition(String id, boolean enabled, String triggerPhase, int dimension,
                                    int delayTicks, int durationTicks, EventSpawnType spawnType,
                                    Vec3d spawnOrigin, String factionId, String module,
                                    String variant, TargetSelector.Query targetQuery,
                                    List<FactionNetworkNode> networkNodes,
                                    List<FactionNetworkLink> networkLinks,
                                    EscalationTrigger escalationTrigger,
                                    SpawnOriginMode spawnOriginMode) {
        this(id, enabled, triggerPhase, dimension, delayTicks, durationTicks, spawnType,
                spawnOrigin, factionId, module, variant, targetQuery, networkNodes, networkLinks,
                escalationTrigger, spawnOriginMode, null);
    }

    public ScheduledEventDefinition(String id, boolean enabled, String triggerPhase, int dimension,
                                    int delayTicks, int durationTicks, EventSpawnType spawnType,
                                    Vec3d spawnOrigin, String factionId, String module,
                                    String variant, TargetSelector.Query targetQuery,
                                    List<FactionNetworkNode> networkNodes,
                                    List<FactionNetworkLink> networkLinks,
                                    EscalationTrigger escalationTrigger,
                                    SpawnOriginMode spawnOriginMode,
                                    MilitaryEscalationTrigger militaryEscalationTrigger) {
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
        this.escalationTrigger = escalationTrigger;
        this.militaryEscalationTrigger = militaryEscalationTrigger;
        this.spawnOriginMode = Objects.requireNonNull(spawnOriginMode, "spawnOriginMode");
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

    public EscalationTrigger getEscalationTrigger() {
        return escalationTrigger;
    }

    public MilitaryEscalationTrigger getMilitaryEscalationTrigger() {
        return militaryEscalationTrigger;
    }

    public SpawnOriginMode getSpawnOriginMode() {
        return spawnOriginMode;
    }

    public static final class EscalationTrigger {
        public enum Mode {
            HOSTILE_PLAYER_INCIDENT,
            HOSTILE_FACTION_RECON
        }

        private final Mode mode;
        private final String sourceFaction;
        private final int minimumReputation;
        private final long maxContactAgeTicks;

        public EscalationTrigger(Mode mode, String sourceFaction, int minimumReputation,
                                 long maxContactAgeTicks) {
            this.mode = Objects.requireNonNull(mode, "mode");
            this.sourceFaction = requireText(sourceFaction, "sourceFaction");
            if (minimumReputation < -100 || minimumReputation > -1
                    || maxContactAgeTicks < 1L || maxContactAgeTicks > 72000L) {
                throw new IllegalArgumentException("Invalid escalation trigger limits.");
            }
            this.minimumReputation = minimumReputation;
            this.maxContactAgeTicks = maxContactAgeTicks;
        }

        public Mode getMode() {
            return mode;
        }

        public String getSourceFaction() {
            return sourceFaction;
        }

        public int getMinimumReputation() {
            return minimumReputation;
        }

        public long getMaxContactAgeTicks() {
            return maxContactAgeTicks;
        }
    }

    public static final class MilitaryEscalationTrigger {
        private final int level;

        public MilitaryEscalationTrigger(int level) {
            if (level < 1 || level > 100) {
                throw new IllegalArgumentException("Invalid military escalation level.");
            }
            this.level = level;
        }

        public int getLevel() {
            return level;
        }
    }
}
