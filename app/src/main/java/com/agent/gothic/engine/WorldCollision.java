package com.agent.gothic.engine;

/** Pure room collision geometry shared by runtime movement and JVM unit tests. */
public final class WorldCollision {
    private WorldCollision() { }

    public static boolean isBlocked(float x, float z, boolean secretOpen) {
        if (!Float.isFinite(x) || !Float.isFinite(z)) return true;
        if (x < .55f || x > 18.1f || z < .55f || z > 13.2f) return true;
        if (inside(x, z, 5.0f, 3.9f, 9.0f, 4.95f)) return true;
        if (inside(x, z, 3.1f, 7.0f, 4.25f, 8.15f)) return true;
        if (inside(x, z, 10.1f, 7.4f, 11.2f, 8.5f)) return true;
        return !secretOpen && Math.abs(x - 14.15f) < .42f
                && Math.abs(z - 6.8f) < 1.0f;
    }

    private static boolean inside(float x, float z,
                                  float x1, float z1, float x2, float z2) {
        return x > x1 && x < x2 && z > z1 && z < z2;
    }
}
