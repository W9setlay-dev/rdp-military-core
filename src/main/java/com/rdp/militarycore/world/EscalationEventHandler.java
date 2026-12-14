package com.rdp.militarycore.world;

import com.rdp.militarycore.FactionEventBus;
import com.rdp.militarycore.events.ArtilleryStrikeEvent;
import com.rdp.militarycore.events.CoordinatedContactEvent;
import com.rdp.militarycore.events.MilitaryEscalationAdvanceEvent;
import com.rdp.militarycore.events.PhaseAdvanceEvent;
import com.rdp.militarycore.events.ReputationChangeEvent;
import com.rdp.militarycore.events.TamperDetonationEvent;
import com.rdp.militarycore.player.FactionPlayerCapability;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

public final class EscalationEventHandler {
    private static final Logger LOGGER = LogManager.getLogger("rdp-military-core-escalation");
    private final Supplier<EscalationTracker> trackerSupplier;
    private final StageGrantSink stageGrantSink;
    private final List<FactionEventBus.Subscription> subscriptions =
            new ArrayList<>();
    private FactionEventBus startedEventBus;

    public EscalationEventHandler(Supplier<EscalationTracker> trackerSupplier,
                                  StageGrantSink stageGrantSink) {
        this.trackerSupplier = Objects.requireNonNull(trackerSupplier, "trackerSupplier");
        this.stageGrantSink = Objects.requireNonNull(stageGrantSink, "stageGrantSink");
    }

    public synchronized void start(FactionEventBus eventBus) {
        Objects.requireNonNull(eventBus, "eventBus");
        if (startedEventBus != null) {
            if (startedEventBus == eventBus) {
                return;
            }
            throw new IllegalStateException(
                    "Escalation event handler is already started on another event bus.");
        }
        subscriptions.add(eventBus.subscribe(PhaseAdvanceEvent.class, this::onPhaseAdvance));
        subscriptions.add(eventBus.subscribe(CoordinatedContactEvent.class, this::onContact));
        subscriptions.add(eventBus.subscribe(ArtilleryStrikeEvent.class, this::onArtilleryStrike));
        subscriptions.add(eventBus.subscribe(TamperDetonationEvent.class, this::onTamper));
        subscriptions.add(eventBus.subscribe(ReputationChangeEvent.class, this::onReputationChange));
        startedEventBus = eventBus;
    }

    public synchronized void stop() {
        for (FactionEventBus.Subscription subscription : subscriptions) {
            subscription.close();
        }
        subscriptions.clear();
        startedEventBus = null;
    }

    @SubscribeEvent
    public void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        EntityPlayer player = event.player;
        if (player.world.isRemote) {
            return;
        }
        String factionId = FactionPlayerCapability.get(player).getFactionId();
        if (factionId == null) {
            return;
        }
        for (String stage : trackerSupplier.get().getUnlockedStages(factionId)) {
            stageGrantSink.grantToPlayer(player, stage);
        }
    }

    private void onPhaseAdvance(PhaseAdvanceEvent event) {
        EscalationTracker tracker = trackerSupplier.get();
        if (!tracker.advanceOperation(event.getOperationId(), event.getPreviousPhase(),
                event.getNextPhase())) {
            return;
        }
        if (event.getFactionId() != null) {
            MilitaryEscalationAdvanceEvent escalationAdvance = new MilitaryEscalationAdvanceEvent(
                    event.getOperationId(), event.getFactionId(),
                    tracker.getEscalation(event.getOperationId()));
            startedEventBus.postObservation(escalationAdvance, failure ->
                    LOGGER.error("Failed to process accepted military escalation for operation {}.",
                            event.getOperationId(), failure));
            if (tracker.unlockStage(event.getFactionId(), event.getStageToGrant())) {
                java.util.UUID receipt = java.util.UUID.nameUUIDFromBytes((event.getFactionId() + "/research/" + event.getStageToGrant())
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8));
                tracker.recordFactionAction(event.getFactionId(), receipt, com.rdp.militarycore.warfare.FactionWarPolicy.Action.RESEARCH, 0);
                stageGrantSink.grantToFaction(event.getFactionId(), event.getStageToGrant());
            }
        }
    }

    private void onContact(CoordinatedContactEvent event) {
        trackerSupplier.get().recordCoordinatedContact(event.getDimension());
    }

    private void onArtilleryStrike(ArtilleryStrikeEvent event) {
        EscalationTracker tracker = trackerSupplier.get();
        if (tracker.recordFactionAction(event.getFactionId(), event.getStrikeId(),
                com.rdp.militarycore.warfare.FactionWarPolicy.Action.STRIKE, 0)) tracker.recordAssetOperation(event.getFactionId());
    }

    private void onTamper(TamperDetonationEvent event) {
        trackerSupplier.get().recordTamperIncident(event.getActorFactionId());
    }

    private void onReputationChange(ReputationChangeEvent event) {
        trackerSupplier.get().adjustReputation(event.getFactionId(), event.getDelta());
    }

    public interface StageGrantSink {
        void grantToFaction(String factionId, String stage);

        void grantToPlayer(EntityPlayer player, String stage);
    }
}
