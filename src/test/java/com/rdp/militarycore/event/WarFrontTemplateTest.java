package com.rdp.militarycore.event;

import org.junit.Test;

import java.io.File;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class WarFrontTemplateTest {
    @Test
    public void validateWarFrontTemplatesAgainstBundledOrStagedActions() throws Exception {
        String staged = System.getenv("RDP_MILITARY_WAR_EVENT_CONFIG");
        File directory = new File(staged == null ? "config/rdp-military-core/events" : staged);
        JsonEventScheduler.Configuration catalog = new JsonEventScheduler(directory).readConfiguration();
        assertTrue(catalog.hasWarFront("rdp-war-rduc-front", "rdp:rduc", "rdp:chaos_insurgency", 0));
        assertTrue(catalog.hasWarFront("rdp-war-chaos-front", "rdp:chaos_insurgency", "rdp:rduc", 0));
        assertFalse(catalog.hasWarFront("rdp-war-chaos-front", "rdp:rduc", "rdp:chaos_insurgency", 0));
        assertFalse(catalog.hasWarFront("rdp-war-rduc-front", "rdp:rduc", "rdp:chaos_insurgency", 1));
    }
}
