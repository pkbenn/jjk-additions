package com.jacob.jjk.sorcery;

import net.minecraft.util.Mth;

/** How big Hollow Purple gets for a given charge time. Shared by the server (damage, erasure) and client (visuals). */
public final class PurpleScale {
    /** 10 seconds. */
    public static final int MAX_CHARGE = 200;
    public static final float MIN_RADIUS = 3.5f;   // instant: about a house
    public static final float MAX_RADIUS = 30f;    // full charge: a tunnel through a mountain
    public static final float MIN_RANGE = 48f;
    public static final float MAX_RANGE = 220f;

    public static float fraction(int chargeTicks) {
        return Mth.clamp(chargeTicks / (float) MAX_CHARGE, 0f, 1f);
    }

    public static float radius(int chargeTicks) {
        return MIN_RADIUS + (MAX_RADIUS - MIN_RADIUS) * (float) Math.pow(fraction(chargeTicks), 1.3);
    }

    public static float range(float radius) {
        float k = (radius - MIN_RADIUS) / (MAX_RADIUS - MIN_RADIUS);
        return MIN_RANGE + (MAX_RANGE - MIN_RANGE) * Mth.clamp(k, 0f, 1f);
    }

    public static float damage(int chargeTicks) {
        return 40f + 260f * fraction(chargeTicks);
    }

    /**
     * Where it detonates: a sphere 2.2x the beam's own radius, so a house-level Purple leaves a house-sized crater and a
     * full 10-second one (66 blocks) takes the top off a mountain.
     */
    public static float blastRadius(float radius) {
        return radius * 2.2f;
    }

    public static String tier(int chargeTicks) {
        float f = fraction(chargeTicks);
        if (f < 0.12f) return "House";
        if (f < 0.35f) return "Building";
        if (f < 0.6f) return "City Block";
        if (f < 0.9f) return "Hill";
        return "Mountain";
    }

    private PurpleScale() {}
}
