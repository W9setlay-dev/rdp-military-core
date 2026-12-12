package com.rdp.militarycore.testing;

import java.util.Arrays;
import java.util.Locale;

/** Bounded, allocation-free sampling on the tick path; sorting happens only for UI snapshots. */
final class TestTelemetry {
    static final int WINDOW = 200;
    private final long[] ticks = new long[WINDOW];
    private final long[] observer = new long[WINDOW];
    private int size, next;

    void record(long tickNanos, long observerNanos) {
        ticks[next] = Math.max(0, tickNanos);
        observer[next] = Math.max(0, observerNanos);
        next = (next + 1) % WINDOW;
        size = Math.min(WINDOW, size + 1);
    }

    boolean permitsAdmission() {
        // A full window prevents warm-up noise from being reported as a measured workload.
        return size < WINDOW || percentile(ticks) <= 50_000_000L;
    }

    String describe() {
        return "Window: " + size + "/" + WINDOW + " ticks\nServer tick p95: " + millis(percentile(ticks))
                + " ms\nTest observer p95: " + millis(percentile(observer))
                + " ms\nAdmission: " + (permitsAdmission() ? "OPEN" : "PAUSED: server tick p95 exceeds 50 ms")
                + "\nThis measures tick duration, not client FPS or whole-pack acceptance.";
    }

    private long percentile(long[] source) {
        if (size == 0) return 0;
        long[] sorted = Arrays.copyOf(source, size);
        Arrays.sort(sorted);
        return sorted[(int) Math.ceil(size * .95) - 1];
    }

    private static String millis(long value) { return String.format(Locale.ROOT, "%.3f", value / 1_000_000.0); }
}
