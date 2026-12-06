package com.rdp.militarycore.integration;

import com.norwood.mcheli.aircraft.MCH_AircraftInfo;
import com.norwood.mcheli.helper.info.ContentRegistries;
import com.norwood.mcheli.helper.info.ContentRegistry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Read-only definition evidence. Registry entries do not prove an available service. */
public final class McHeliVehicleCatalog {
    private static final int PAGE_SIZE = 12;

    private McHeliVehicleCatalog() {}

    public static List<String> describe(String category, String selection) {
        if (!McHeliVehicleProvider.canReadRegistry()) {
            return Collections.singletonList("McHeliCE registry unavailable for this provider archive");
        }
        if (category.isEmpty()) {
            return Collections.singletonList("McHeliCE definitions: helicopter=" + ContentRegistries.heli().size()
                    + " plane=" + ContentRegistries.plane().size() + " ship=" + ContentRegistries.ship().size()
                    + " tank=" + ContentRegistries.tank().size() + " vehicle=" + ContentRegistries.vehicle().size());
        }
        ContentRegistry<? extends MCH_AircraftInfo> registry = registry(category);
        if (selection.startsWith("id:")) {
            String key = selection.substring(3);
            if (key.isEmpty() || key.length() > 192) throw new IllegalArgumentException("Invalid registry key");
            MCH_AircraftInfo info = registry.get(key);
            if (info == null) return Collections.singletonList("McHeliCE " + category + " definition unavailable: " + key);
            return Collections.singletonList(describeDefinition(category, key, info));
        }
        int page;
        try {
            page = Integer.parseInt(selection);
        } catch (NumberFormatException invalid) {
            throw new IllegalArgumentException("Expected a positive page or id:<registry-key>");
        }
        int total = registry.size();
        int pages = total == 0 ? 1 : (total - 1) / PAGE_SIZE + 1;
        if (page < 1 || page > pages) throw new IllegalArgumentException("Choose page 1 through " + pages);
        List<String> output = new ArrayList<>();
        output.add("McHeliCE " + category + " definitions " + total + ", page " + page + "/" + pages
                + "; capability declarations only");
        Map<String, MCH_AircraftInfo> sorted = new TreeMap<>();
        registry.entries().forEach(row -> sorted.put(row.getKey(), row.getValue()));
        sorted.entrySet().stream().skip((long) (page - 1) * PAGE_SIZE).limit(PAGE_SIZE)
                .forEach(row -> output.add(describeDefinition(category, row.getKey(), row.getValue())));
        return output;
    }

    public static List<String> completions(String category) {
        if (!McHeliVehicleProvider.canReadRegistry()) return Collections.emptyList();
        ContentRegistry<? extends MCH_AircraftInfo> registry;
        try {
            registry = registry(category);
        } catch (IllegalArgumentException invalid) {
            return Collections.emptyList();
        }
        List<String> values = new ArrayList<>();
        int pages = Math.max(1, (registry.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        for (int page = 1; page <= pages; page++) values.add(Integer.toString(page));
        registry.entries().stream().map(row -> "id:" + row.getKey()).sorted().forEach(values::add);
        return values;
    }

    private static ContentRegistry<? extends MCH_AircraftInfo> registry(String category) {
        switch (category) {
            case "helicopter": return ContentRegistries.heli();
            case "plane": return ContentRegistries.plane();
            case "ship": return ContentRegistries.ship();
            case "tank": return ContentRegistries.tank();
            case "vehicle": return ContentRegistries.vehicle();
            default: throw new IllegalArgumentException("Expected helicopter, plane, ship, tank or vehicle");
        }
    }

    private static String describeDefinition(String category, String key, MCH_AircraftInfo info) {
        return category + " key=" + key + " definition=" + info.getLocation()
                + " seats=" + info.getNumSeat() + " racks=" + info.getNumRack() + " cargoSlots=" + info.inventorySize
                + " fuelCapacity=" + info.maxFuel + " uav=" + info.isUAV + " floats=" + info.isFloat
                + " equipmentSets=" + info.weaponSetList.size();
    }
}
