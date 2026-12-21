package com.jacob.jjk.client.fx;

import com.jacob.jjk.fx.FxType;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.awt.Color;
import java.util.Random;

/**
 * Infinity. Mostly invisible, as it should be: what you see is what it does to things. A blow stopped short leaves
 * ripples spreading over the empty space just in front of the body, as if space itself had been struck. Raising it
 * sends one clear ring of distortion out; while it's up there's the faintest shimmer around the body; when it's
 * shattered, the space cracks and scatters.
 */
public final class InfinityFx {
    static final Color PALE = new Color(205, 230, 255), BLUE = new Color(120, 170, 255), WHITE = new Color(255, 255, 255);
    static final Random R = new Random();

    private InfinityFx() {}

    static void handle(ClientLevel level, FxType type, Vec3 pos, Vec3 dir, float param, Entity e) {
        switch (type) {
            case INFINITY_BLOCK -> block(pos, dir, param);
            case INFINITY_TOGGLE -> { if (e != null) toggle(e, (int) param); }
            default -> {}
        }
    }

    /** A blow that never lands: rings spreading out from where it stopped, on the plane facing the attacker. */
    static void block(Vec3 at, Vec3 dir, float strength) {
        Vec3 n = dir.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : dir.normalize();
        float s = 0.6f + strength;
        float[] t0 = {-1};
        Orbs.add((ps, cam, pt, time) -> {
            if (t0[0] < 0) t0[0] = time;
            float age = time - t0[0];
            if (age > 0.9f) return false;
            for (int k = 0; k < 3; k++) {
                float a = age - k * 0.09f;
                if (a < 0) continue;
                float f = a / 0.7f;
                if (f > 1) continue;
                float r = (0.15f + 0.9f * (float) Math.sqrt(f)) * s;
                Orbs.ring(ps, cam, at, n, r, 0.035f * s, k == 0 ? WHITE : PALE, (1 - f) * (0.75f - k * 0.18f), 0, 0);
            }
            if (age < 0.25f) Orbs.sphere(ps, cam, at, 0.12f * s, WHITE, (1 - age / 0.25f) * 0.9f, Orbs.WHITE, 0, 0);   // the point where it stopped
            Orbs.disc(ps, cam, at, n, 0, 0.55f * s, BLUE, Math.max(0, 0.18f - age * 0.25f), true);   // the struck space, faintly lit
            return true;
        });
    }

    /** 1 raised, 0 lowered, -1 shattered, 2 the faint shimmer while it's up. */
    static void toggle(Entity e, int what) {
        float[] t0 = {-1};
        float len = switch (what) { case 1 -> 0.9f; case 0 -> 0.6f; case -1 -> 1.1f; default -> 0.9f; };
        Vec3[] shards = new Vec3[what == -1 ? 18 : 0];
        for (int i = 0; i < shards.length; i++) shards[i] = ClientFx.randDir();
        Orbs.add((ps, cam, pt, time) -> {
            if (t0[0] < 0) t0[0] = time;
            float age = time - t0[0], f = age / len;
            if (f > 1 || e.isRemoved()) return false;
            Vec3 c = e.getPosition(pt).add(0, e.getBbHeight() * 0.55, 0);
            switch (what) {
                case 1 -> {   // a clear ring of distortion goes out, and a shell settles around the body
                    Orbs.ring(ps, cam, c.add(0, -0.4, 0), new Vec3(0, 1, 0), 0.6f + 3.5f * f, 0.06f, PALE, (1 - f) * 0.8f, 0, 0);
                    Orbs.sphere(ps, cam, c, 1.4f - 0.2f * f, PALE, 0.16f * (1 - f), Orbs.CLOUD, time * 0.3f, 0);
                }
                case 0 -> Orbs.sphere(ps, cam, c, 1.2f - 0.6f * f, PALE, 0.12f * (1 - f), Orbs.CLOUD, time * 0.3f, 0);
                case -1 -> {   // cracked space scattering
                    Orbs.sphere(ps, cam, c, 1.3f + f, WHITE, 0.35f * (1 - f) * (1 - f), Orbs.CLOUD, 0, 0);
                    for (Vec3 d : shards) {
                        Vec3 p0 = c.add(d.scale(1.3 + f * 2.2));
                        Orbs.tube(ps, cam, p0, p0.add(d.scale(0.35)), 0.06f, 0.0f, PALE, 0.9f * (1 - f), true, Orbs.WHITE, 0);
                    }
                }
                default -> Orbs.sphere(ps, cam, c, 1.35f, PALE, 0.05f * Mth.sin(f * Mth.PI), Orbs.CLOUD, time * 0.4f, 0);
            }
            return true;
        });
    }
}
