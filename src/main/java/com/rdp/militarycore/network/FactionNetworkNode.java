package com.rdp.militarycore.network;

import net.minecraft.util.math.Vec3d;

import java.util.Objects;

public final class FactionNetworkNode {
    private final String id;
    private final FactionNetworkRole role;
    private final Vec3d offset;
    private final int coverageBlocks;

    public FactionNetworkNode(String id, FactionNetworkRole role, Vec3d offset) {
        this(id, role, offset, 0);
    }

    public FactionNetworkNode(String id, FactionNetworkRole role, Vec3d offset, int coverageBlocks) {
        if (id == null || id.trim().isEmpty()) {
            throw new IllegalArgumentException("Network node ID must not be empty.");
        }
        this.id = id;
        this.role = Objects.requireNonNull(role, "role");
        this.offset = Objects.requireNonNull(offset, "offset");
        if (coverageBlocks < 0 || coverageBlocks > 4096) throw new IllegalArgumentException("Invalid coverageBlocks " + coverageBlocks);
        this.coverageBlocks = coverageBlocks;
    }

    public String getId() {
        return id;
    }

    public FactionNetworkRole getRole() {
        return role;
    }

    public int getCoverageBlocks() {
        return coverageBlocks;
    }

    public Vec3d getOffset() {
        return offset;
    }
}
