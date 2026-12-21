package com.jacob.jjk.client.fx;

import com.jacob.jjk.fx.FxType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.awt.Color;

import static com.jacob.jjk.client.fx.ClientFx.*;

/** Ten Shadows: ink pools that shikigami climb out of and sink back into, the Toad's tongue, ritual circles. */
final class ShadowFx {
    static final Color INK = new Color(10, 8, 16), INK_EDGE = new Color(40, 30, 64), SHADOW_GLINT = new Color(120, 90, 220);
    static final Color TONGUE_PINK = new Color(200, 80, 110), TONGUE_DEEP = new Color(130, 40, 70);

    static void handle(ClientLevel level, FxType type, Vec3 pos, Vec3 dir, float param, Entity e) {
        switch (type) {
            case SHADOW_SUMMON -> summon(level, pos, Math.max(0.5f, param));
            case SHADOW_DISMISS -> dismiss(level, pos, Math.max(0.5f, param));
            case TONGUE -> tongue(level, pos, dir, param > 0);
            case RITUAL -> { if (e != null) ritual(level, e, (int) param); }
            case TOTALITY -> totality(level, pos);
            case SHIKI_LOST -> lost(level, pos, Math.max(0.5f, param));
            case ADAPT -> adapt(level, pos, (int) param);
            case SLAM -> slam(level, pos, param);
            default -> {}
        }
    }

    /** A flat ink pool that spreads on the ground. */
    static void pool(ClientLevel level, Vec3 at, float r, int life) {
        for (int i = 0; i < 26 + r * 14; i++) {
            double a = R.nextDouble() * Math.PI * 2, d = Math.sqrt(R.nextDouble()) * r;
            solid(INK, INK_EDGE, (float) rand(0.25, 0.45), 0.05f, life + R.nextInt(10), 0.95f)
                    .setMotion(Math.cos(a) * 0.01, 0, Math.sin(a) * 0.01)
                    .spawn(level, at.x + Math.cos(a) * d, at.y + 0.04, at.z + Math.sin(a) * d);
        }
    }

    static void summon(ClientLevel level, Vec3 at, float w) {
        float r = 0.6f + w * 0.6f;
        pool(level, at, r, 30);
        for (int k = 0; k < 4; k++) {
            int kk = k;
            later(k * 2, () -> {
                for (int i = 0; i < 10 + w * 6; i++) {   // ink climbing up the shape as it rises
                    double a = R.nextDouble() * Math.PI * 2, d = R.nextDouble() * r * 0.8;
                    solid(INK, INK_EDGE, (float) rand(0.15, 0.3), 0f, 16 + R.nextInt(10), 0.9f)
                            .setMotion(0, rand(0.06, 0.16), 0)
                            .spawn(level, at.x + Math.cos(a) * d, at.y + 0.1 + kk * 0.15, at.z + Math.sin(a) * d);
                }
                if (kk == 0) dark(0.25f + w * 0.12f, 0.05f, 12, 0.35f).setMotion(0, 0.04, 0).spawn(level, at.x, at.y + 0.2, at.z);
            });
        }
        for (int i = 0; i < 8; i++) spark(SHADOW_GLINT, INK_EDGE, 0.4f, 0.04f, 8).setMotion(randDir().scale(0.05).add(0, 0.25, 0))
                .spawn(level, at.x + rand(-r, r) * 0.6, at.y + 0.1, at.z + rand(-r, r) * 0.6);
    }

    static void dismiss(ClientLevel level, Vec3 at, float w) {
        float r = 0.5f + w * 0.5f;
        pool(level, at, r, 22);
        for (int i = 0; i < 18 + w * 10; i++) {   // the body melts down into it
            double a = R.nextDouble() * Math.PI * 2, d = R.nextDouble() * r * 0.7;
            solid(INK, INK_EDGE, (float) rand(0.18, 0.32), 0f, 14 + R.nextInt(8), 0.9f)
                    .setMotion(-Math.cos(a) * 0.02, -rand(0.04, 0.1), -Math.sin(a) * 0.02)
                    .spawn(level, at.x + Math.cos(a) * d, at.y + rand(0.3, 1.0 + w * 0.6), at.z + Math.sin(a) * d);
        }
    }

    /** The tongue: shoots out (drawn tip-first over a few ticks) or snaps back in. */
    static void tongue(ClientLevel level, Vec3 from, Vec3 dir, boolean out) {
        double len = dir.length();
        if (len < 0.1) return;
        Vec3 d = dir.normalize();
        for (int k = 0; k < 4; k++) {
            double reach = len * (out ? (k + 1) / 4.0 : 1 - k / 4.0);
            later(k, () -> {
                for (double t = 0; t < reach; t += 0.18) {
                    Vec3 at = from.add(d.scale(t)).add(0, Math.sin(t / Math.max(reach, 0.1) * Math.PI) * 0.15, 0);
                    solid(TONGUE_PINK, TONGUE_DEEP, 0.16f, 0.12f, 3, 1f).spawn(level, at.x, at.y, at.z);
                }
                Vec3 tip = from.add(d.scale(reach));
                solid(TONGUE_PINK, TONGUE_DEEP, 0.3f, 0.1f, 4, 1f).spawn(level, tip.x, tip.y, tip.z);
            });
        }
        if (!out) {
            Vec3 tip = from.add(dir);
            for (int i = 0; i < 6; i++) solid(new Color(220, 200, 210), TONGUE_DEEP, 0.08f, 0f, 10, 0.8f).setMotion(randDir().scale(0.08)).spawn(level, tip.x, tip.y, tip.z);
        }
    }

    /** A circle of ink around the summoner: opens for a ritual, crumbles when it ends, flares gold-white when tamed. */
    static void ritual(ClientLevel level, Entity e, int phase) {
        Vec3 c = e.position();
        int n = 48;
        double r = 4.0;
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n;
            Vec3 at = c.add(Math.cos(a) * r, 0.05, Math.sin(a) * r);
            switch (phase) {
                case 1 -> {
                    int ii = i;
                    later(ii / 3, () -> {
                        solid(INK, INK_EDGE, 0.35f, 0.25f, 60, 0.95f).spawn(level, at.x, at.y, at.z);
                        if (ii % 4 == 0) glow(SHADOW_GLINT, INK_EDGE, 0.25f, 0f, 30, 0.6f).setMotion(0, 0.03, 0).spawn(level, at.x, at.y + 0.1, at.z);
                    });
                }
                case 2 -> {
                    glow(new Color(255, 240, 200), SHADOW_GLINT, 0.35f, 0f, 25, 0.8f).setMotion(0, 0.12, 0).spawn(level, at.x, at.y + 0.1, at.z);
                    if (i % 3 == 0) spark(WHITE, GOLD, 0.6f, 0.05f, 10).setMotion(-Math.cos(a) * 0.2, 0.15, -Math.sin(a) * 0.2).spawn(level, at.x, at.y + 0.2, at.z);
                }
                default -> solid(new Color(60, 56, 70), INK, 0.25f, 0f, 20, 0.8f).setMotion(randDir().scale(0.03).add(0, -0.01, 0)).spawn(level, at.x, at.y + 0.1, at.z);
            }
        }
        if (phase == 1 && e == Minecraft.getInstance().player) shake(c, 0.25f, 20, 12);
    }

    /** A Divine Dog swells into Totality: an ink column, a white flare, the ground shakes. */
    static void totality(ClientLevel level, Vec3 at) {
        pool(level, at, 2.2f, 40);
        for (int k = 0; k < 8; k++) {
            int kk = k;
            later(k, () -> {
                for (int i = 0; i < 14; i++) {
                    double a = R.nextDouble() * Math.PI * 2, d = rand(0.3, 1.1);
                    solid(INK, INK_EDGE, (float) rand(0.3, 0.5), 0f, 20, 0.95f).setMotion(0, rand(0.15, 0.3), 0)
                            .spawn(level, at.x + Math.cos(a) * d, at.y + kk * 0.2, at.z + Math.sin(a) * d);
                }
            });
        }
        later(6, () -> {
            glow(WHITE, SHADOW_GLINT, 2.2f, 0f, 14, 0.7f).spawn(level, at.x, at.y + 1, at.z);
            for (int i = 0; i < 30; i++) spark(WHITE, new Color(200, 200, 220), 0.9f, 0.06f, 12).setMotion(randDir().scale(0.45)).spawn(level, at.x, at.y + 1, at.z);
            shake(at, 0.6f, 20, 20);
        });
    }

    /** Destroyed for good: the shape cracks apart into ink that scatters and fades. */
    static void lost(ClientLevel level, Vec3 at, float h) {
        for (int i = 0; i < 40; i++) {
            Vec3 o = at.add(rand(-0.5, 0.5), rand(0.1, h), rand(-0.5, 0.5));
            solid(INK, new Color(80, 70, 90), (float) rand(0.12, 0.28), 0f, 30 + R.nextInt(20), 0.95f)
                    .setMotion(randDir().scale(rand(0.05, 0.2)).add(0, 0.05, 0)).spawn(level, o.x, o.y, o.z);
        }
        for (int i = 0; i < 6; i++) dark(1.0f, 0.4f, 30, 0.5f).setMotion(randDir().scale(0.03).add(0, 0.04, 0)).spawn(level, at.x, at.y + h * 0.5, at.z);
    }

    static final Color SEAL = new Color(255, 226, 150), SEAL_DEEP = new Color(200, 120, 40);

    /**
     * Mahoraga adapts: a flash at the chest where the new seal burns in, gold sparks thrown out, a short heavy shake.
     * seals == 0: it shrugged off a hit it's already immune to (just a few dull sparks).
     */
    static void adapt(ClientLevel level, Vec3 c, int seals) {
        if (seals == 0) {
            for (int i = 0; i < 6; i++) spark(new Color(200, 200, 210), new Color(90, 90, 100), 0.4f, 0.04f, 5).setMotion(randDir().scale(0.25)).spawn(level, c.x, c.y, c.z);
            return;
        }
        glow(SEAL, SEAL_DEEP, 1.6f, 0f, 12, 0.8f).spawn(level, c.x, c.y, c.z);
        for (int i = 0; i < 28; i++) spark(WHITE, SEAL, 0.9f, 0.06f, 10).setMotion(randDir().scale(0.45)).spawn(level, c.x, c.y, c.z);
        for (int k = 0; k < 3; k++) {   // plates grinding: dark flakes shed from the body
            int kk = k;
            later(k * 3, () -> {
                for (int i = 0; i < 8; i++) solid(INK, new Color(200, 196, 186), 0.12f, 0f, 20, 0.9f)
                        .setMotion(randDir().scale(0.12).add(0, 0.05, 0)).spawn(level, c.x + rand(-0.8, 0.8), c.y - 0.6 + kk * 0.4, c.z + rand(-0.8, 0.8));
            });
        }
        shake(c, 0.35f + seals * 0.04f, 14, 24);
    }

    /** Both fists into the ground: a shock ring, rock and ink thrown up. */
    static void slam(ClientLevel level, Vec3 at, float r) {
        Debris.burst(at.add(0, 0.3, 0), (int) (6 + r * 3), Debris.Kind.ROCK, 0.2f + r * 0.04f, 0.5f, 0.3f);
        for (int k = 0; k < 6; k++) {
            int kk = k;
            later(k, () -> {
                double rr = r * (kk + 1) / 6.0;
                for (int i = 0; i < 28; i++) {
                    double a = i * Math.PI * 2 / 28 + kk * 0.1;
                    solid(new Color(90, 80, 70), INK, 0.35f, 0.1f, 14, 0.9f).setMotion(Math.cos(a) * 0.05, 0.06, Math.sin(a) * 0.05)
                            .spawn(level, at.x + Math.cos(a) * rr, at.y + 0.1, at.z + Math.sin(a) * rr);
                }
            });
        }
        for (int i = 0; i < 30; i++) solid(new Color(110, 100, 90), new Color(60, 54, 48), (float) rand(0.08, 0.2), 0f, 30, 1f)
                .setMotion(randDir().scale(0.2).add(0, 0.35, 0)).spawn(level, at.x, at.y + 0.2, at.z);
        dark(2.0f, 0.6f, 24, 0.5f).spawn(level, at.x, at.y + 0.5, at.z);
        shake(at, 0.8f, 18, 28);
    }

    private ShadowFx() {}
}
