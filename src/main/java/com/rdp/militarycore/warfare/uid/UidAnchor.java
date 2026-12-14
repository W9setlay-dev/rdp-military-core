package com.rdp.militarycore.warfare.uid;

import com.google.gson.*;
import net.minecraft.util.math.BlockPos;
import java.util.*;

/** Offsets are relative to registered site bounds.min, including restored native sites. */
public final class UidAnchor {
    public final String id;
    public final BlockPos offset;
    public final int stock;
    private UidAnchor(JsonObject json) {
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) if (!Arrays.asList("id", "offset", "initialStock").contains(entry.getKey()))
            throw new IllegalArgumentException("Unknown UID anchor " + entry.getKey());
        id = json.get("id").getAsString();
        if (!id.matches("[a-z][a-z0-9_]{0,47}")) throw new IllegalArgumentException("Invalid UID anchor id");
        JsonArray xyz = json.getAsJsonArray("offset");
        if (xyz.size() != 3) throw new IllegalArgumentException("UID offset requires three integers");
        int[] p = new int[3];
        for (int i = 0; i < 3; i++) {
            if (!xyz.get(i).isJsonPrimitive() || !xyz.get(i).getAsJsonPrimitive().isNumber()
                    || !xyz.get(i).getAsString().matches("-?[0-9]+")) throw new IllegalArgumentException("Invalid UID offset");
            p[i] = xyz.get(i).getAsInt();
            if (Math.abs((long)p[i]) > 512) throw new IllegalArgumentException("UID offset too large");
        }
        offset = new BlockPos(p[0], p[1], p[2]); stock = UidPolicy.number(json, "initialStock", 2, 0, 8);
    }
    public static List<UidAnchor> parse(JsonArray list) {
        if (list == null) return Collections.emptyList();
        if (list.size() > 8) throw new IllegalArgumentException("At most eight UID anchors per site");
        List<UidAnchor> result = new ArrayList<>(); Set<String> ids = new HashSet<>(); Set<BlockPos> positions = new HashSet<>();
        for (JsonElement element : list) {
            UidAnchor anchor = new UidAnchor(element.getAsJsonObject());
            if (!ids.add(anchor.id) || !positions.add(anchor.offset)) throw new IllegalArgumentException("Duplicate UID anchor");
            result.add(anchor);
        }
        return Collections.unmodifiableList(result);
    }
}
