package com.rdp.militarycore.warfare;

import net.minecraft.nbt.NBTTagCompound;
import org.junit.Test;
import java.util.UUID;
import static org.junit.Assert.*;

public class FactionWarPolicyTest {
    @Test public void continuedObservationRefreshesOneForceWithoutManufacturingMoreEvidence() {
        FactionWarPolicy policy = new FactionWarPolicy(); UUID id = UUID.randomUUID();
        assertTrue(policy.force("rdp:rduc", id, FactionWarPolicy.Force.CONVOY, 0));
        assertFalse(policy.force("rdp:rduc", id, FactionWarPolicy.Force.CONVOY, 100));
        assertTrue(policy.force("rdp:rduc", id, FactionWarPolicy.Force.CONVOY, 24000));
        FactionWarPolicy reopened = FactionWarPolicy.read(policy.write());
        assertTrue(reopened.responses("rdp:rduc", 24001).get(FactionWarPolicy.Force.CONVOY) > reopened.responses("rdp:rduc", 24001).get(FactionWarPolicy.Force.INFANTRY));
        assertEquals(1, reopened.write().getTagList("Evidence", 10).tagCount()); assertEquals(0, reopened.points("rdp:rduc"));
    }
    @Test public void actionReceiptsEscalateFactionOnceAndObservationNeverEscalates() {
        FactionWarPolicy policy = new FactionWarPolicy(); UUID receipt = UUID.randomUUID();
        assertTrue(policy.action("rdp:rduc", receipt, FactionWarPolicy.Action.CAPTURE, 10));
        assertFalse(policy.action("rdp:rduc", receipt, FactionWarPolicy.Action.CAPTURE, 20));
        policy.force("rdp:rduc", UUID.randomUUID(), FactionWarPolicy.Force.HELICOPTER, 20);
        assertEquals(0, policy.tier("rdp:rduc")); assertEquals(3, policy.points("rdp:rduc"));
        policy.action("rdp:rduc", UUID.randomUUID(), FactionWarPolicy.Action.RESEARCH, 30);
        FactionWarPolicy reopened = FactionWarPolicy.read(policy.write()); assertEquals(1, reopened.tier("rdp:rduc")); assertEquals(0, reopened.tier("rdp:chaos_insurgency"));
        assertTrue(reopened.responses("rdp:rduc", 30).get(FactionWarPolicy.Force.HELICOPTER) > reopened.responses("rdp:rduc", 30).get(FactionWarPolicy.Force.TUNNEL));
        assertEquals(reopened.responses("rdp:rduc", 25000).get(FactionWarPolicy.Force.HELICOPTER), reopened.responses("rdp:rduc", 25000).get(FactionWarPolicy.Force.TUNNEL));
        assertThrows(IllegalArgumentException.class, () -> reopened.action("rdp:rduc", receipt, FactionWarPolicy.Action.STRIKE, 40));
        assertThrows(IllegalArgumentException.class, () -> FactionWarPolicy.read(new NBTTagCompound()));
    }
}
