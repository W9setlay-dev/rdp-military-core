package com.rdp.militarycore.world;

import com.rdp.militarycore.FactionEventBus;
import com.rdp.militarycore.events.ArtilleryStrikeEvent;
import com.rdp.militarycore.events.CoordinatedContactEvent;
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
        EscalationEventHandler handler = new EscalationEventHandler(() -> tracker, sink);
        handler.start(bus);

        UUID operationId = UUID.randomUUID();
        PhaseAdvanceEvent phase = new PhaseAdvanceEvent(operationId,
                "phase_1", "phase_2", "rdp:remnant", "sat_basic");
        bus.post(phase);
        bus.post(phase);
        bus.post(new CoordinatedContactEvent(UUID.randomUUID(), UUID.randomUUID(), 0));
        bus.post(new ArtilleryStrikeEvent(UUID.randomUUID(), "rdp:remnant", 0,
                new BlockPos(12, 70, -4)));
        bus.post(TamperDetonationEvent.forBlock(UUID.randomUUID(), "rdp:remnant",
                "rdp:enemy", 0, new BlockPos(1, 64, 1), new Vec3d(1.5D, 64.5D, 1.5D),
                7.0F, 30.0F));
        bus.post(new ReputationChangeEvent("rdp:remnant", 5, "operation success"));

        assertEquals("phase_2", tracker.getCurrentPhase(operationId));
        assertEquals(1, tracker.getEscalation(operationId));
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
}
