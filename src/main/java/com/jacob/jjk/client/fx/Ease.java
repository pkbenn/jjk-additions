package com.jacob.jjk.client.fx;

import net.minecraft.util.Mth;

/** Easing curves for effect timing: t in [0,1] -> eased [0,1] (outBack/outElastic overshoot past 1 on the way). */
public final class Ease {
    public static float clamp(float t) {
        return Mth.clamp(t, 0, 1);
    }

    /** Progress through a window [from, from+len] of age, clamped. */
    public static float win(float age, float from, float len) {
        return clamp((age - from) / len);
    }

    public static float outCubic(float t) {
        t = clamp(t);
        float u = 1 - t;
        return 1 - u * u * u;
    }

    public static float inCubic(float t) {
        t = clamp(t);
        return t * t * t;
    }

    public static float inOutSine(float t) {
        return (float) (-(Math.cos(Math.PI * clamp(t)) - 1) / 2);
    }

    public static float outExpo(float t) {
        t = clamp(t);
        return t >= 1 ? 1 : 1 - (float) Math.pow(2, -10 * t);
    }

    /** Overshoots a little (snappy pop). */
    public static float outBack(float t) {
        t = clamp(t);
        float c1 = 1.70158f, c3 = c1 + 1, u = t - 1;
        return 1 + c3 * u * u * u + c1 * u * u;
    }

    /** Springs past and wobbles into place. */
    public static float outElastic(float t) {
        t = clamp(t);
        if (t == 0 || t == 1) return t;
        return (float) (Math.pow(2, -10 * t) * Math.sin((t * 10 - 0.75) * (2 * Math.PI / 3)) + 1);
    }

    /** Rises, holds, falls: 0 -> 1 over [0,in], 1 until (len-out), -> 0 by len. */
    public static float pulse(float age, float in, float len, float out) {
        if (age < 0 || age > len) return 0;
        if (age < in) return outCubic(age / in);
        if (age > len - out) return 1 - inCubic((age - (len - out)) / out);
        return 1;
    }

    private Ease() {}
}
