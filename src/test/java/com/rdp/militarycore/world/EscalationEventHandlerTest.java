package com.rdp.militarycore.world;

import com.rdp.militarycore.FactionEventBus;
import com.rdp.militarycore.events.ArtilleryStrikeEvent;
import com.rdp.militarycore.events.CoordinatedContactEvent;
import com.rdp.militarycore.events.MilitaryEscalationAdvanceEvent;
import com.rdp.militarycore.events.PhaseAdvanceEvent;
import com.rdp.militarycore.events.ReputationChangeEvent;
import com.rdp.militarycore.events.TamperDetonationEvent;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class EscalationEventHandlerTest {
    @Test
    public void typedEventsUpdatePersistentStateAndGrantPhaseStageOnce() {
        EscalationTracker tracker = new EscalationTracker(EscalationTracker.DATA_NAME);
        List<String> factionGrants = new ArrayList<String>();
        EscalationEventHandler.StageGrantSink sink = new EscalationEventHandler.StageGrantSink() {
            @Override
            public void grantToFaction(String factionId, String stage) {
                factionGrants.add(factionId + ":" + stage);
            }

            @Override
            public void grantToPlayer(EntityPlayer player, String stage) {
            }
        };
        FactionEventBus bus = new FactionEventBus();
        List<MilitaryEscalationAdvanceEvent> escalationAdvances =
                new ArrayList<MilitaryEscalationAdvanceEvent>();
        bus.subscribe(MilitaryEscalationAdvanceEvent.class, escalationAdvances::add);
        EscalationEventHandler handler = new EscalationEventHandler(() -> tracker, sink);
        handler.start(bus);

        UUID operationId = UUID.randomUUID();
        PhaseAdvanceEvent phase = new PhaseAdvanceEvent(operationId,
                "phase_1", "phase_2", "rdp:remnant", "sat_basic");
        bus.post(phase);
        bus.post(phase);
        bus.post(new PhaseAdvanceEvent(operationId,
                "phase_2", "phase_3", "rdp:remnant", "sat_basic"));
        bus.post(new CoordinatedContactEvent(UUID.randomUUID(), UUID.randomUUID(), 0));
        bus.post(new ArtilleryStrikeEvent(UUID.randomUUID(), "rdp:remnant", 0,
                new BlockPos(12, 70, -4)));
        bus.post(TamperDetonationEvent.forBlock(UUID.randomUUID(), "rdp:remnant",
                "rdp:enemy", 0, new BlockPos(1, 64, 1), new Vec3d(1.5D, 64.5D, 1.5D),
                7.0F, 30.0F));
        bus.post(new ReputationChangeEvent("rdp:remnant", 5, "operation success"));

        assertEquals("phase_3", tracker.getCurrentPhase(operationId));
        assertEquals(2, tracker.getEscalation(operationId));
        assertEquals(2, escalationAdvances.size());
        assertEquals(1, escalationAdvances.get(0).getLevel());
        assertEquals(2, escalationAdvances.get(1).getLevel());
        assertEquals(operationId, escalationAdvances.get(0).getOperationId());
        assertEquals("rdp:remnant", escalationAdvances.get(0).getFactionId());
        assertEquals(1, tracker.getAssetOperationCount("rdp:remnant"));
        assertEquals(1, tracker.getTamperIncidentCount("rdp:remnant"));
        assertEquals(5, tracker.getReputation("rdp:remnant"));
        assertEquals(1L, tracker.getCoordinatedContactCount(0));
        assertEquals(1, factionGrants.size());
        assertEquals("rdp:remnant:sat_basic", factionGrants.get(0));

        handler.stop();
        bus.post(new CoordinatedContactEvent(UUID.randomUUID(), UUID.randomUUID(), 0));
        assertEquals(1L, tracker.getCoordinatedContactCount(0));
    }

    @Test
    public void startIsIdempotentAndCanRestartAfterStop() {
        EscalationTracker tracker = new EscalationTracker(EscalationTracker.DATA_NAME);
        EscalationEventHandler handler = new EscalationEventHandler(
                () -> tracker, new NoOpStageGrantSink());
        FactionEventBus bus = new FactionEventBus();

        handler.start(bus);
        handler.start(bus);
        bus.post(new CoordinatedContactEvent(UUID.randomUUID(), UUID.randomUUID(), 0));
        assertEquals(1L, tracker.getCoordinatedContactCount(0));

        handler.stop();
        handler.stop();
        bus.post(new CoordinatedContactEvent(UUID.randomUUID(), UUID.randomUUID(), 0));
        assertEquals(1L, tracker.getCoordinatedContactCount(0));

        handler.start(bus);
        bus.post(new CoordinatedContactEvent(UUID.randomUUID(), UUID.randomUUID(), 0));
        assertEquals(2L, tracker.getCoordinatedContactCount(0));
        handler.stop();
    }

    @Test
    public void startOnDifferentEventBusWhileActiveIsRejected() {
        EscalationEventHandler handler = new EscalationEventHandler(
                () -> new EscalationTracker(EscalationTracker.DATA_NAME),
                new NoOpStageGrantSink());
        handler.start(new FactionEventBus());

        try {
            handler.start(new FactionEventBus());
            fail("An active handler cannot silently switch event buses.");
        } catch (IllegalStateException expected) {
            assertTrue(expected.getMessage().contains("another event bus"));
        } finally {
            handler.stop();
        }
    }

    private static final class NoOpStageGrantSink implements EscalationEventHandler.StageGrantSink {
        @Override
        public void grantToFaction(String factionId, String stage) {
        }

        @Override
        public void grantToPlayer(EntityPlayer player, String stage) {
        }
    }
}
