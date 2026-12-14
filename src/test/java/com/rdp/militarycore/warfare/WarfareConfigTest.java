package com.rdp.militarycore.warfare;

import org.junit.Test;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import static org.junit.Assert.*;

public class WarfareConfigTest {
    @Test public void policyRejectsUnknownFieldsFractionalAndOversizedLimits() throws Exception {
        Path path = Files.createTempFile("war-policy", ".json");
        try {
            for (String json : new String[]{"{\"fusionTicks\":1.5}", "{\"factionLimit\":129}", "{\"sensorBduget\":2}", "{\"version\":2}", "{\"movingRadarPercent\":101}"}) {
                Files.write(path, json.getBytes(StandardCharsets.UTF_8)); assertThrows(IllegalArgumentException.class, () -> WarfareConfig.read(path));
            }
            Files.write(path, "{\"factionLimit\":3,\"dimensionLimit\":8}".getBytes(StandardCharsets.UTF_8));
            WarfareConfig config = WarfareConfig.read(path); assertEquals(3, config.factionLimit); assertEquals(8, config.dimensionLimit); assertEquals(1200, config.deconflictionTicks);
            assertEquals(25, config.movingRadarPercent); assertEquals(100, config.convoySpinupTicks);
        } finally { Files.delete(path); }
    }
}
