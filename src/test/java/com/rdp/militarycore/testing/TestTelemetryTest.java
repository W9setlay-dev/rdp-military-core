package com.rdp.militarycore.testing;

import org.junit.Test;
import static org.junit.Assert.*;

public class TestTelemetryTest {
    @Test public void overloadPausesAdmissionsAndRecoveryReopensThem() {
        TestTelemetry telemetry = new TestTelemetry();
        for (int i = 0; i < 200; i++) telemetry.record(60_000_000, 100_000);
        assertFalse(telemetry.permitsAdmission());
        assertTrue(telemetry.describe().contains("60.000"));
        for (int i = 0; i < 200; i++) telemetry.record(10_000_000, 200_000);
        assertTrue(telemetry.permitsAdmission());
        assertTrue(telemetry.describe().contains("0.200"));
    }

    @Test public void singleOutlierDoesNotPauseHealthyWindow() {
        TestTelemetry telemetry = new TestTelemetry();
        telemetry.record(1_000_000_000, 0);
        for (int i = 1; i < 200; i++) telemetry.record(50_000_000, 0);
        assertTrue(telemetry.permitsAdmission());
    }
}
