package com.rdp.militarycore.testing;

import com.rdp.militarycore.simulation.AviationRelocation;
import com.rdp.militarycore.simulation.OperationRecord;
import com.rdp.militarycore.simulation.SimulationData;
import com.rdp.militarycore.simulation.SimulationRuntime;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

final class FactionTestFlight {
    static final String SCENARIO = "mcheli-relocation";
    private final UUID aircraft, pilot, destination;
    private final String originBase, originParking, originRoute, destinationBase, destinationParking, destinationRoute;
    private final int cruiseY;

    private FactionTestFlight(Properties row) {
        aircraft = uuid(row, "aircraft");
        pilot = uuid(row, "pilot");
        destination = uuid(row, "destinationSite");
        originBase = value(row, "originBase");
        originParking = value(row, "originParking");
        originRoute = route(row, "originRoute");
        destinationBase = value(row, "destinationBase");
        destinationParking = value(row, "destinationParking");
        destinationRoute = route(row, "destinationRoute");
        cruiseY = Integer.parseInt(value(row, "cruiseY"));
    }

    static FactionTestFlight read(Path world) {
        Properties rows = new Properties();
        try (Reader input = Files.newBufferedReader(world.resolve("rdp-faction-test-aviation.properties"), StandardCharsets.UTF_8)) {
            rows.load(input);
            return new FactionTestFlight(rows);
        } catch (IOException unavailable) {
            throw new IllegalArgumentException("The disposable save has no readable rdp-faction-test-aviation.properties.");
        }
    }

    UUID origin(SimulationRuntime runtime) {
        SimulationData.Asset asset = runtime.data().getAsset(aircraft);
        if (asset == null) throw new IllegalArgumentException("The preset aircraft is not enrolled.");
        return asset.siteId;
    }

    UUID destination() { return destination; }

    String preview(SimulationRuntime runtime) {
        AviationRelocation flight = runtime.previewAviationRelocation(aircraft, pilot, destination, originBase,
                originParking, originRoute, destinationBase, destinationParking, destinationRoute, cruiseY,
                Collections.emptyMap());
        return "Aircraft present " + aircraft + " at " + flight.takeoff.position.toString()
                + ". Assigned pilot " + pilot + ". Destination " + destination + ". Watch for takeoff, transit, landing and parking.";
    }

    CompletableFuture<OperationRecord> run(SimulationRuntime runtime, UUID request) {
        return runtime.requestAviationRelocation(request, aircraft, pilot, destination, originBase, originParking, originRoute,
                destinationBase, destinationParking, destinationRoute, cruiseY, Collections.emptyMap());
    }

    private static String route(Properties row, String key) {
        String route = value(row, key);
        return "-".equals(route) ? "" : route;
    }

    private static String value(Properties row, String key) {
        String value = row.getProperty(key, "").trim();
        if (value.isEmpty()) throw new IllegalArgumentException("Missing aviation preset field " + key + ".");
        return value;
    }

    private static UUID uuid(Properties row, String key) {
        String value = value(row, key);
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException invalid) {
            throw new IllegalArgumentException("The aviation preset field " + key + " must contain a UUID.");
        }
    }
}
