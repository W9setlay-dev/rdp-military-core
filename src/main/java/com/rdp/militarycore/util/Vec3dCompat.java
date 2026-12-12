package com.rdp.militarycore.util;

import net.minecraft.util.math.Vec3d;

public final class Vec3dCompat {
    private Vec3dCompat() {}

    public static double x(Vec3d vector) {
        return requireVector(vector).x;
    }

    public static double y(Vec3d vector) {
        return requireVector(vector).y;
    }

    public static double z(Vec3d vector) {
        return requireVector(vector).z;
    }

    private static Vec3d requireVector(Vec3d vector) {
        if (vector == null) throw new IllegalArgumentException("Vec3d must not be null");
        return vector;
    }
}
