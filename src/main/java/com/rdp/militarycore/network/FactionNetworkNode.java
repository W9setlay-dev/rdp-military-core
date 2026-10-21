package com.rdp.militarycore.network;

import net.minecraft.util.math.Vec3d;

import java.util.Objects;

public final class FactionNetworkNode {
    private final String id;
    private final FactionNetworkRole role;
    private final Vec3d offset;

    public FactionNetworkNode(String id, FactionNetworkRole role, Vec3d offset) {
        if (id == null || id.trim().isEmpty()) {
            throw new IllegalArgumentException("Network node ID must not be empty.");
        }
        this.id = id;
        this.role = Objects.requireNonNull(role, "role");
        this.offset = Objects.requireNonNull(offset, "offset");
    }

    public String getId() {
        return id;
    }

    public FactionNetworkRole getRole() {
        return role;
    }

    public Vec3d getOffset() {
        return offset;
    }
}
