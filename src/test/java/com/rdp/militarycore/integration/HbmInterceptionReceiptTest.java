package com.rdp.militarycore.integration;

import com.rdp.militarycore.events.ProjectileInterceptionEvent;
import com.rdp.militarycore.simulation.EventExecution;
import net.minecraft.nbt.NBTTagCompound;
import org.junit.Test;

import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class HbmInterceptionReceiptTest {
    @Test
    public void consumesLethalAttributionOnceAndRetainsBothExecutionIds() {
        UUID interceptor = UUID.randomUUID();
        UUID target = UUID.randomUUID();
        UUID interceptorExecution = UUID.randomUUID();
        UUID targetExecution = UUID.randomUUID();
        NBTTagCompound targetData = new NBTTagCompound();
        targetData.setUniqueId(EventExecution.NATIVE_TAG, targetExecution);
        assertNull(HbmMissileDefense.consumeDestruction(targetData, target, 7));

        NBTTagCompound cause = new NBTTagCompound();
        cause.setUniqueId("Interceptor", interceptor);
        cause.setString("Faction", "rdp:rduc");
        cause.setUniqueId("Execution", interceptorExecution);
        targetData.setTag("RdpHbmLethalIntercept", cause);

        ProjectileInterceptionEvent receipt = HbmMissileDefense.consumeDestruction(targetData, target, 7);
        assertEquals(ProjectileInterceptionEvent.Outcome.DESTROYED, receipt.outcome);
        assertEquals("hbm", receipt.provider);
        assertEquals("rdp:rduc", receipt.defendingFaction);
        assertEquals(7, receipt.dimension);
        assertEquals(interceptor, receipt.interceptor);
        assertEquals(target, receipt.target);
        assertEquals(interceptorExecution, receipt.interceptorExecution);
        assertEquals(targetExecution, receipt.targetExecution);
        assertNull(HbmMissileDefense.consumeDestruction(targetData, target, 7));
    }
}
