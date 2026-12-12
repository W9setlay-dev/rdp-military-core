package com.rdp.militarycore.integration;

import com.rdp.militarycore.events.ProjectileInterceptionEvent;
import com.rdp.militarycore.simulation.EventExecution;
import net.minecraft.nbt.NBTTagCompound;
import org.junit.Assert;
import org.junit.Test;

import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class HbmInterceptionReceiptTest {
    @Test
    public void groupsSupportedHighExplosiveAndClusterImpactVariants() {
        assertTrue(HbmMissileDefense.supportsImpactVariant("GENERIC"));
        assertTrue(HbmMissileDefense.supportsImpactVariant("STRONG"));
        assertTrue(HbmMissileDefense.supportsImpactVariant("BURST"));
        assertTrue(HbmMissileDefense.supportsImpactVariant("INCENDIARY"));
        assertTrue(HbmMissileDefense.supportsImpactVariant("INCENDIARY_STRONG"));
        assertTrue(HbmMissileDefense.supportsImpactVariant("INFERNO"));
        assertTrue(HbmMissileDefense.supportsImpactVariant("CLUSTER"));
        assertTrue(HbmMissileDefense.supportsImpactVariant("CLUSTER_STRONG"));
        assertTrue(HbmMissileDefense.supportsImpactVariant("RAIN"));
        assertTrue(HbmMissileDefense.supportsImpactVariant("BUSTER"));
        assertTrue(HbmMissileDefense.supportsImpactVariant("BUSTER_STRONG"));
        assertTrue(HbmMissileDefense.supportsImpactVariant("DRILL"));
        assertTrue(HbmMissileDefense.supportsImpactVariant("TAINT"));
        assertFalse(HbmMissileDefense.supportsImpactVariant("NUCLEAR"));
        assertFalse(HbmMissileDefense.supportsImpactVariant("DOOMSDAY"));
        assertFalse(HbmMissileDefense.supportsImpactVariant("EMP"));
    }

    @Test
    public void consumesLethalAttributionOnceAndRetainsBothExecutionIds() {
        UUID interceptor = UUID.randomUUID();
        UUID target = UUID.randomUUID();
        UUID interceptorExecution = UUID.randomUUID();
        UUID targetExecution = UUID.randomUUID();
        NBTTagCompound targetData = new NBTTagCompound();
        targetData.setUniqueId(EventExecution.NATIVE_TAG, targetExecution);
        assertNull(HbmMissileDefense.consumeDestruction(targetData, target, 7));
        assertFalse(HbmMissileDefense.hasLinkedLethalAttribution(targetData));

        NBTTagCompound cause = new NBTTagCompound();
        cause.setUniqueId("Interceptor", interceptor);
        cause.setString("Faction", "rdp:rduc");
        cause.setUniqueId("Execution", interceptorExecution);
        NBTTagCompound unlinked = new NBTTagCompound();
        unlinked.setTag("RdpHbmLethalIntercept", cause.copy());
        assertFalse(HbmMissileDefense.hasLinkedLethalAttribution(unlinked));
        targetData.setTag("RdpHbmLethalIntercept", cause);
        assertTrue(HbmMissileDefense.hasLinkedLethalAttribution(targetData));

        ProjectileInterceptionEvent receipt = HbmMissileDefense.consumeDestruction(targetData, target, 7);
        Assert.assertNotNull(receipt);
        assertEquals(ProjectileInterceptionEvent.Outcome.DESTROYED, receipt.outcome);
        assertEquals("hbm", receipt.provider);
        assertEquals("rdp:rduc", receipt.defendingFaction);
        assertEquals(7, receipt.dimension);
        assertEquals(interceptor, receipt.interceptor);
        assertEquals(target, receipt.target);
        assertEquals(interceptorExecution, receipt.interceptorExecution);
        assertEquals(targetExecution, receipt.targetExecution);
        assertNull(HbmMissileDefense.consumeDestruction(targetData, target, 7));
        assertFalse(HbmMissileDefense.hasLinkedLethalAttribution(targetData));
    }
}
