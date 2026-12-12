package com.rdp.militarycore.util;

import net.minecraft.util.math.Vec3d;

import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.lang.reflect.Field;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public final class Vec3dCompat {
    private Vec3dCompat() {}

    public static double x(Vec3d vector) {
        return coordinate(vector, "x", "xCoord", "field_186680_a");
    }

    public static double y(Vec3d vector) {
        return coordinate(vector, "y", "yCoord", "field_186681_b");
    }

    public static double z(Vec3d vector) {
        return coordinate(vector, "z", "zCoord", "field_186682_c");
    }

    private static double coordinate(Vec3d vector, String... names) {
        if (vector == null) throw new IllegalArgumentException("Vec3d must not be null");
        for (String name : names) {
            try {
                Field field = Vec3d.class.getField(name);
                if (field.getType() == double.class) return field.getDouble(vector);
            } catch (ReflectiveOperationException ignored) {
                try {
                    Field field = Vec3d.class.getDeclaredField(name);
                    field.setAccessible(true);
                    if (field.getType() == double.class) return field.getDouble(vector);
                } catch (ReflectiveOperationException ignoredAgain) {
                }
            }
        }
        List<Field> doubles = new ArrayList<Field>();
        for (Field field : Vec3d.class.getDeclaredFields()) {
            if (!Modifier.isStatic(field.getModifiers()) && field.getType() == double.class) {
                doubles.add(field);
            }
        }
        Collections.sort(doubles, Comparator.comparing(Field::getName));
        if (doubles.size() >= 3) {
            int index = "x".equals(names[0]) ? 0 : "y".equals(names[0]) ? 1 : 2;
            try {
                Field field = doubles.get(index);
                field.setAccessible(true);
                return field.getDouble(vector);
            } catch (ReflectiveOperationException ignored) {
            }
        }
        try {
            String suffix = names[0].toUpperCase();
            java.lang.reflect.Method getter = Vec3d.class.getMethod("get" + suffix);
            return ((Number) getter.invoke(vector)).doubleValue();
        } catch (ReflectiveOperationException unavailable) {
            try {
                java.lang.reflect.Method getter = Vec3d.class.getMethod("func_186679_a");
                if ("z".equals(names[0])) getter = Vec3d.class.getMethod("func_186681_c");
                if ("y".equals(names[0])) getter = Vec3d.class.getMethod("func_186680_b");
                return ((Number) getter.invoke(vector)).doubleValue();
            } catch (ReflectiveOperationException finalFailure) {
                throw new IllegalStateException("Unable to read Vec3d coordinate " + names[0], finalFailure);
            }
        }
    }
}
