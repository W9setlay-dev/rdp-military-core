package com.rdp.militarycore.events;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.junit.Test;

import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.fail;

public class TamperDetonationEventTest {
    @Test
    public void blockDetonationCarriesStableTargetAndBoundedParameters() {
        BlockPos target = new BlockPos(4, 65, 9);
        TamperDetonationEvent event = TamperDetonationEvent.forBlock(
                UUID.randomUUID(), null, "rdp:remnant", 0, target,
                new Vec3d(4.5D, 65.5D, 9.5D), 7.0F, 41.0F);

        assertEquals(target, event.getTargetBlock());
        assertNull(event.getTargetEntityId());
        assertEquals(7.0F, event.getRadius(), 0.0F);
        assertEquals(41.0F, event.getDamage(), 0.0F);
    }

    @Test
    public void rejectsOutOfRangeDetonationParameters() {
        try {
            TamperDetonationEvent.forEntity(UUID.randomUUID(), null, "rdp:remnant", 0,
                    UUID.randomUUID(), new Vec3d(0.0D, 64.0D, 0.0D), 11.0F, 51.0F);
            fail("The typed tamper event must enforce the gameplay bounds.");
        } catch (IllegalArgumentException expected) {
            assertEquals("Tamper detonation values are outside their allowed range.",
                    expected.getMessage());
        }
    }
}
