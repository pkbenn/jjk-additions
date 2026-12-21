package com.jacob.jjk.client.fx;

/** A short punch-in of the field of view: the camera "leans in" on an impact, then eases back. */
public final class CameraKick {
    private static long start = -1, durationMs;
    private static float amount;

    /** amount: fraction of FOV to zoom in (0.06 = 6%). */
    public static void kick(float amt, long ms) {
        long now = System.currentTimeMillis();
        if (start >= 0 && now - start < durationMs && current(now) > amt) return;   // don't cut off a bigger kick
        start = now;
        durationMs = ms;
        amount = amt;
    }

    private static float current(long now) {
        if (start < 0) return 0;
        float t = (now - start) / (float) durationMs;
        if (t >= 1) return 0;
        // snap in over the first 15%, ease out over the rest
        return t < 0.15f ? amount * (t / 0.15f) : amount * (1 - (t - 0.15f) / 0.85f) * (1 - (t - 0.15f) / 0.85f);
    }

    public static double apply(double fov) {
        return fov * (1 - current(System.currentTimeMillis()));
    }

    private CameraKick() {}
}
