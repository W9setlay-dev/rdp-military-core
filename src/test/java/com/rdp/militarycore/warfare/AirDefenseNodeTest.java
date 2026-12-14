package com.rdp.militarycore.warfare;

import net.minecraft.nbt.NBTTagCompound;
import org.junit.Test;
import java.util.UUID;
import static org.junit.Assert.*;

public class AirDefenseNodeTest {
    @Test public void shootLookShootUsesNativeAssessmentAndTwoFlightCeilingSurvivesReopen() {
        NBTTagCompound node = new NBTTagCompound(); UUID first = UUID.randomUUID(), second = UUID.randomUUID(), target = UUID.randomUUID(), other = UUID.randomUUID();
        assertTrue(AirDefenseNode.canFire(node, target, 4)); AirDefenseNode.launched(node, first, target, 10);
        assertFalse(AirDefenseNode.canFire(node, target, 4)); assertTrue(AirDefenseNode.canFire(node, other, 4));
        AirDefenseNode.launched(node, second, other, 11); assertFalse(AirDefenseNode.canFire(node.copy(), UUID.randomUUID(), 4));
        AirDefenseNode.assessed(node, first, false, 20); assertFalse(AirDefenseNode.canFire(node, target, 1)); assertTrue(AirDefenseNode.canFire(node, target, 2));
        UUID retry = UUID.randomUUID(); AirDefenseNode.launched(node, retry, target, 21); AirDefenseNode.assessed(node, retry, false, 22);
        assertFalse(AirDefenseNode.canFire(node, target, 10)); AirDefenseNode.assessed(node, second, true, 23); assertFalse(AirDefenseNode.canFire(node, other, 10));
    }
    @Test public void absentAmmunitionAndCorruptFlightStateHold() {
        NBTTagCompound node = new NBTTagCompound(); assertFalse(AirDefenseNode.canFire(node, UUID.randomUUID(), null));
        node.setInteger("Version", 99); assertFalse(AirDefenseNode.canFire(node, UUID.randomUUID(), 10));
    }
}
