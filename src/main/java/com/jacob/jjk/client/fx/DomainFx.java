package com.jacob.jjk.client.fx;

import com.jacob.jjk.domain.DomainType;
import com.jacob.jjk.fx.FxType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.awt.Color;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import static com.jacob.jjk.client.fx.ClientFx.*;

/** Domain Expansion and Simple Domain, as seen from the world: the sign, the dome closing, the barrier breaking. */
public final class DomainFx {
    static final Random RR = new Random();
    static final Color WHITE = new Color(240, 244, 255), DARK = new Color(14, 12, 20), SIMPLE = new Color(170, 225, 255);
    /** Casts in progress and raised Simple Domains, by entity id: flip to false to end their drawing. */
    static final Map<Integer, boolean[]> CASTS = new HashMap<>(), SIMPLES = new HashMap<>();

    static Color wall(int t) {
        DomainType d = DomainType.byId(t);
        return new Color(d == null ? 0x101018 : d.wall);
    }

    static Color accent(int t) {
        DomainType d = DomainType.byId(t);
        return new Color(d == null ? 0xFFFFFF : d.accent);
    }

    static void handle(ClientLevel level, FxType type, Vec3 pos, Vec3 dir, float param, Entity e) {
        switch (type) {
            case DOMAIN_CAST -> { if (e != null) cast(level, e, (int) dir.x, (int) param); }
            case DOMAIN_CLOSE -> close(level, pos, (int) dir.x, param);
            case DOMAIN_SHATTER -> shatter(level, pos, (int) dir.x, param);
            case DOMAIN_ENTER -> {
                com.jacob.jjk.client.ClientDomain.fade((int) dir.x);
                if (dir.x >= 0) com.jacob.jjk.client.cine.CineClient.entered();
            }
            case DOMAIN_CLASH -> clash(level, pos, (int) dir.x, (int) dir.y);
            case BARRIER_HIT -> barrierHit(level, pos, dir, param);
            case VOID_OVERLOAD -> { if (e != null) overload(level, e); }
            case SHADOW_GRAB -> { if (e != null) shadowGrab(level, e, (int) param); }
            case SIMPLE_DOMAIN -> { if (e != null) simple(level, e, param > 0); }
            case SIMPLE_CUT -> { if (e != null) simpleCut(level, e, dir); }
            case DOMAIN_TREMOR -> {
                com.jacob.jjk.client.ClientDomain.tremor(param);
                var me = Minecraft.getInstance().player;
                if (me != null) shake(me.position(), 0.35f + (1 - param) * 0.5f, 12, 8);
            }
            case DOMAIN_STANDING -> close(level, pos, (int) dir.x, param, (int) dir.y);
            default -> {}
        }
    }

    /** The hand sign: the ground darkens in a ring that draws in tight, power wells up - and each domain shows its own colours. */
    static void cast(ClientLevel level, Entity e, int t, int ticks) {
        boolean[] live = CASTS.remove(e.getId());
        if (live != null) live[0] = false;
        if (ticks <= 0) return;
        boolean[] on = {true};
        CASTS.put(e.getId(), on);
        Color acc = accent(t), wall = wall(t);
        double[] seed = new double[8];
        for (int k = 0; k < seed.length; k++) seed[k] = RR.nextDouble() * Mth.TWO_PI;
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (!on[0] || a > ticks + 2 || e.isRemoved()) return false;
            float f = a / ticks;
            Vec3 feet = e.getPosition(pt).add(0, 0.05, 0);
            Vec3 chest = feet.add(0, e.getBbHeight() * 0.6, 0);
            Orbs.disc(ps, cam, feet, new Vec3(0, 1, 0), 0, 4.5f - 3f * Ease.inCubic(f), wall, 0.55f * Ease.outCubic(a / 6f), false);
            Orbs.ring(ps, cam, feet.add(0, 0.02, 0), new Vec3(0, 1, 0), 4.5f - 3.6f * Ease.inCubic(f), 0.06f, acc, 0.9f, time * 2, 0);
            Vec3 hands = e.getPosition(pt).add(e.getViewVector(pt).multiply(1, 0, 1).normalize().scale(0.45)).add(0, e.getBbHeight() * 0.72, 0);
            Orbs.darkSphere(ps, cam, hands, 0.08f + 0.22f * Ease.inCubic(f), wall, 0.9f, Orbs.SWIRL, time * 2, time);
            Orbs.sphere(ps, cam, hands, 0.12f + 0.3f * Ease.inCubic(f), acc, 0.35f * f, Orbs.CLOUD, -time, time);
            switch (t) {
                case 0 -> {   // Void: rings of light spinning round the sign, tighter and faster
                    for (int k = 0; k < 3; k++) {
                        Vec3 ax = k == 0 ? new Vec3(1, 0, 0) : k == 1 ? new Vec3(0, 1, 0) : new Vec3(0, 0, 1);
                        Orbs.ring(ps, cam, hands, ax, 0.9f - 0.45f * f, 0.02f, acc, 0.4f + 0.5f * f, time * (3 + 6 * f) * (k + 1), 0);
                    }
                }
                case 1 -> {   // Shadows: a pool spreads from the feet and dark shapes rise out of it
                    Orbs.disc(ps, cam, feet.add(0, 0.01, 0), new Vec3(0, 1, 0), 0, 0.5f + 3f * Ease.outCubic(f), new Color(8, 3, 14), 0.85f, false);
                    for (int k = 0; k < 6; k++) {
                        double ang = seed[k] + Math.sin(a * 0.1 + k) * 0.2;
                        Vec3 base = feet.add(Math.cos(ang) * 2.4, 0, Math.sin(ang) * 2.4);
                        float hh = (1.2f + (k % 3) * 0.5f) * Ease.outBack(Math.min(1, a / 14f + k * 0.05f));
                        Vec3 top = base.add(Math.sin(a * 0.15 + k) * 0.3, hh, Math.cos(a * 0.13 + k) * 0.3);
                        Orbs.tube(ps, cam, base, top, 0.18f, 0.02f, new Color(10, 4, 18), 0.95f, false, Orbs.CLOUD, time);
                        Orbs.sphere(ps, cam, top.add(0, -0.12, 0), 0.05f, acc, 0.9f, Orbs.WHITE, 0, 0);
                    }
                }
                case 2 -> {   // Flames: the ground splits in glowing cracks running out from them
                    for (int k = 0; k < 8; k++) {
                        double ang = seed[k % seed.length] + k * 0.8;
                        float len = 4.5f * Ease.outCubic(Math.min(1, f * 1.4f));
                        Orbs.tube(ps, cam, feet.add(0, 0.03, 0), feet.add(Math.cos(ang) * len, 0.03, Math.sin(ang) * len), 0.09f, 0.02f, acc, 0.9f, true, Orbs.WHITE, 0);
                    }
                    Orbs.disc(ps, cam, feet.add(0, 0.02, 0), new Vec3(0, 1, 0), 0, 1.4f, acc, 0.35f * f, true);
                }
                case 3 -> {   // Transfiguration: souls drawn out, circling, threaded to the hands
                    for (int k = 0; k < 5; k++) {
                        double ang = time * 2 + k * Mth.TWO_PI / 5;
                        Vec3 w = chest.add(Math.cos(ang) * (1.6 - f * 0.6), Math.sin(time * 3 + k) * 0.3, Math.sin(ang) * (1.6 - f * 0.6));
                        Orbs.sphere(ps, cam, w, 0.1f, acc, 0.8f, Orbs.CLOUD, time, 0);
                        Orbs.tube(ps, cam, w, hands, 0.012f, 0.012f, acc, 0.35f * f, true, Orbs.WHITE, 0);
                    }
                }
                case 4 -> {   // Moon Palace: frames of film wheel round them, flickering
                    for (int k = 0; k < 4; k++) {
                        double ang = time * 1.3 + k * Mth.HALF_PI;
                        Vec3 out = new Vec3(Math.cos(ang), 0, Math.sin(ang)), side = new Vec3(-out.z, 0, out.x);
                        Vec3 mid = chest.add(out.scale(1.7));
                        float flick = 0.6f + 0.4f * Mth.sin(a * 2.7f + k);
                        frame(ps, cam, mid, side, 0.55f, 0.4f, acc, flick * Ease.outCubic(a / 8f));
                    }
                }
                case 5 -> {   // the Gamble: three neon wheels spinning up round the hands, marquee lights chasing round the feet
                    for (int k = 0; k < 3; k++) {
                        Vec3 at = hands.add(Math.cos(time * 2 + k * 2.1) * (1.1 - 0.4 * f), 0.35 * (k - 1), Math.sin(time * 2 + k * 2.1) * (1.1 - 0.4 * f));
                        Orbs.ring(ps, cam, at, new Vec3(Math.cos(k), 0.2, Math.sin(k)), 0.28f, 0.035f, NEON[k], 0.85f, time * (6 + 10 * f), 0);
                        Orbs.sphere(ps, cam, at, 0.07f, NEON[k], 0.9f, Orbs.WHITE, 0, 0);
                    }
                    for (int k = 0; k < 16; k++) {
                        if (((int) (a * 0.8f) + k) % 4 != 0) continue;
                        double ang = k * Mth.TWO_PI / 16;
                        Orbs.sphere(ps, cam, feet.add(Math.cos(ang) * 2.2, 0.1, Math.sin(ang) * 2.2), 0.09f, NEON[k % 4], 0.9f, Orbs.WHITE, 0, 0);
                    }
                }
                default -> {}
            }
            return true;
        });
        for (int k = 0; k < ticks; k += 2) later(k, () -> {
            if (!on[0] || e.isRemoved()) return;
            Vec3 hands = e.position().add(e.getLookAngle().multiply(1, 0, 1).normalize().scale(0.45)).add(0, e.getBbHeight() * 0.72, 0);
            for (int i = 0; i < 3; i++) {
                double ang = RR.nextDouble() * Mth.TWO_PI, r = rand(1.0, 3.5);
                dark(0.35f, 0.1f, 22, 0.7f).setMotion(-Math.cos(ang) * 0.04, rand(0.06, 0.14), -Math.sin(ang) * 0.04)
                        .spawn(level, e.getX() + Math.cos(ang) * r, e.getY() + 0.1, e.getZ() + Math.sin(ang) * r);
            }
            switch (t) {
                case 0 -> {   // light streaming in to the sign
                    for (int i = 0; i < 3; i++) {
                        Vec3 d = randDir(), from = hands.add(d.scale(rand(3, 5)));
                        spark(WHITE, acc, 0.6f, 0.03f, 12).setMotion(d.scale(-0.33)).spawn(level, from.x, from.y, from.z);
                    }
                }
                case 2 -> {
                    for (int i = 0; i < 3; i++) glow(new Color(255, 170, 60), new Color(150, 40, 10), 0.12f, 0f, 24, 0.9f).setMotion(rand(-0.02, 0.02), rand(0.05, 0.1), rand(-0.02, 0.02))
                            .spawn(level, e.getX() + rand(-2.5, 2.5), e.getY() + 0.1, e.getZ() + rand(-2.5, 2.5));
                }
                default -> glow(acc, wall, 0.18f, 0f, 16, 0.8f).setMotion(randDir().scale(0.02).add(0, 0.05, 0)).spawn(level, e.getX() + rand(-0.8, 0.8), e.getY() + rand(0, 2), e.getZ() + rand(-0.8, 0.8));
            }
        });
    }

    /** A frame of film: a faint pale pane with a bright border. */
    public static void frame(com.mojang.blaze3d.vertex.PoseStack ps, Vec3 cam, Vec3 mid, Vec3 side, float hw, float hh, Color c, float alpha) {
        Vec3 up = new Vec3(0, 1, 0);
        Vec3 a = mid.add(side.scale(-hw)).add(up.scale(-hh)), b = mid.add(side.scale(hw)).add(up.scale(-hh));
        Vec3 cc = mid.add(side.scale(hw)).add(up.scale(hh)), d = mid.add(side.scale(-hw)).add(up.scale(hh));
        Orbs.panel(ps, cam, a, b, cc, d, c, 0.12f * alpha, true, Orbs.WHITE);
        float w = 0.02f;
        Orbs.tube(ps, cam, a, b, w, w, c, alpha, true, Orbs.WHITE, 0);
        Orbs.tube(ps, cam, b, cc, w, w, c, alpha, true, Orbs.WHITE, 0);
        Orbs.tube(ps, cam, cc, d, w, w, c, alpha, true, Orbs.WHITE, 0);
        Orbs.tube(ps, cam, d, a, w, w, c, alpha, true, Orbs.WHITE, 0);
    }

    static Vector3f[][] dome(float r, float upTo, int rings, int around) {
        Vector3f[][] g = new Vector3f[rings + 1][around];
        for (int k = 0; k <= rings; k++) {
            float phi = upTo * k / rings;
            for (int i = 0; i < around; i++) {
                float th = Mth.TWO_PI * i / around;
                g[k][i] = new Vector3f(Mth.cos(th) * Mth.cos(phi) * r, Mth.sin(phi) * r, Mth.sin(th) * Mth.cos(phi) * r);
            }
        }
        return g;
    }

    /** A dome standing in the world, so its surface can be drawn alive while it lasts. */
    static final class Dome {
        Vec3 c;
        int type;
        float r;
        boolean alive = true;
        int age;
        /** How broken the barrier is (0 whole .. 1 about to shatter), and when it was last struck. */
        float damage;
        long hitAt = -1;
    }

    static final java.util.List<Dome> DOMES = new java.util.ArrayList<>();

    /**
     * The domain opens: a flash and a pillar of light at the caster, a shockwave across the ground, and the barrier rises
     * all round and seals over the top. Then it stays alive while it stands - each domain's pattern crawling over it.
     */
    static void close(ClientLevel level, Vec3 c, int t, float r) {
        close(level, c, t, r, 0);
    }

    /** skip: how many ticks old the dome already is (someone arriving after it closed sees it standing). */
    static void close(ClientLevel level, Vec3 c, int t, float r, int skip) {
        for (Dome d : DOMES) if (d.c.distanceTo(c) < 1) return;   // already drawing this one
        Color acc = accent(t), wall = wall(t);
        int close = com.jacob.jjk.domain.Domains.CLOSE, life = close + com.jacob.jjk.domain.Domains.DURATION + 60;
        float[] heat = new float[13];
        Dome dome = new Dome();
        dome.c = c;
        dome.type = t;
        dome.r = r;
        dome.age = skip;
        DOMES.add(dome);
        Color lit = new Color(Math.min(255, wall.getRed() * 2 + 10), Math.min(255, wall.getGreen() * 2 + 10), Math.min(255, wall.getBlue() * 2 + 14));
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time) + skip;
            if (!dome.alive || a > life) {
                dome.alive = false;
                return false;
            }
            // the moment it opens
            if (a < 14) {
                float f = a / 14f;
                Orbs.sphere(ps, cam, c.add(0, 1, 0), 0.5f + 4f * Ease.outExpo(f), WHITE, (1 - f) * 0.8f, Orbs.CLOUD, 0, 0);
                Orbs.tube(ps, cam, c, c.add(0, 40 * Ease.outExpo(a / 5f), 0), 0.9f * (1 - f), 0.2f * (1 - f), acc, (1 - f), true, Orbs.WHITE, 0);
                Orbs.ring(ps, cam, c.add(0, 1, 0), new Vec3(0, 1, 0), 1 + r * 1.6f * Ease.outExpo(f), 0.25f, acc, (1 - f), 0, 0);
            }
            if (a < close + 14) {   // the wall rising and sealing
                float p = Ease.inOutSine(a / close);
                float fade = a < close ? 1 : 1 - (a - close) / 14f;
                Vector3f[][] g = dome(r + 0.6f, Mth.HALF_PI * Math.max(0.02f, p), 12, 36);
                java.util.Arrays.fill(heat, 0);
                if (p < 1) { heat[12] = 1; heat[11] = 0.5f; }
                Orbs.mesh(ps, cam, c, g, lit, acc, heat, 0.97f * fade, Orbs.WHITE);
                float w = Ease.outExpo(a / 12f);
                Orbs.disc(ps, cam, c.add(0, 0.1, 0), new Vec3(0, 1, 0), r * (1 + w * 0.6f), r * (1.1f + w * 0.8f), acc, Math.max(0, 1 - a / 12f) * 0.7f, true);
            }
            float on = Ease.outCubic((a - close + 4) / 16f);   // the living surface, fading up as the shell fades out
            if (on > 0) surface(ps, cam, dome, a, time, on);
            return true;
        });
        if (skip > 0) return;
        for (int i = 0; i < 60; i++) {
            double ang = RR.nextDouble() * Mth.TWO_PI;
            dark(0.8f, 0.3f, 30, 0.6f).setMotion(Math.cos(ang) * 0.05, rand(0.05, 0.15), Math.sin(ang) * 0.05).spawn(level, c.x + Math.cos(ang) * r, c.y + 0.3, c.z + Math.sin(ang) * r);
        }
        for (int i = 0; i < 30; i++) glow(acc, WHITE, 0.4f, 0f, 20, 0.9f).setMotion(randDir().scale(0.35)).spawn(level, c.x, c.y + 1, c.z);
        shake(c, 0.6f, 20, r * 2.5f);
    }

    /** The gambling hall's neon: green, pink, gold, blue. */
    static final Color[] NEON = {new Color(92, 255, 176), new Color(255, 90, 200), new Color(255, 214, 64), new Color(110, 200, 255)};

    /** The barrier's surface while it stands: each domain's own pattern, alive on the outside of the dome. */
    static void surface(com.mojang.blaze3d.vertex.PoseStack ps, Vec3 cam, Dome d, float a, float time, float on) {
        Color acc = accent(d.type);
        float R = d.r + 0.56f;
        var tex = Orbs.DOMAIN_TEX[Math.min(d.type, Orbs.DOMAIN_TEX.length - 1)];
        Vec3 c = d.c, apex = c.add(0, R, 0);
        switch (d.type) {
            case 0 -> {   // the Void: a lattice of starlight drifting slowly round, and rings orbiting the dome
                Orbs.shell(ps, cam, c, R, 0, Mth.HALF_PI, acc, 0.55f * on, true, tex, 10, 4, time * 0.01f, 0);
                for (int k = 0; k < 2; k++)
                    Orbs.ring(ps, cam, c.add(0, R * 0.35, 0), new Vec3(Math.sin(k * 1.3 + 0.4), 1, Math.cos(k * 1.3 + 0.4)), R * 1.18f, 0.08f, acc, 0.55f * on, time * (0.15f + k * 0.1f), 0);
                Orbs.sphere(ps, cam, apex, 1.2f + 0.2f * Mth.sin(time * 2), WHITE, 0.35f * on, Orbs.CLOUD, time, 0);
            }
            case 1 -> {   // Shadows: ink running down the dome and pooling round its foot
                Orbs.shell(ps, cam, c, R, 0, Mth.HALF_PI, acc, 0.5f * on, true, tex, 8, 3, 0, time * 0.06f);
                Orbs.disc(ps, cam, c.add(0, 0.04, 0), new Vec3(0, 1, 0), R - 0.4f, R + 1.5f + 1.5f * on + 0.3f * Mth.sin(time), new Color(8, 3, 14), 0.8f * on, false);
                Orbs.ring(ps, cam, c.add(0, 0.06, 0), new Vec3(0, 1, 0), R + 2.8f * on, 0.05f, acc, 0.5f * on, 0, 0);
            }
            case 2 -> {   // the Iron Mountain: cracks glowing through black rock, throbbing, and a burning crown on top
                float throb = 0.45f + 0.25f * Mth.sin(time * 1.6f);
                Orbs.shell(ps, cam, c, R, 0, Mth.HALF_PI, acc, throb * on, true, tex, 7, 3, 0, 0);
                Orbs.sphere(ps, cam, apex, 2.4f + 0.4f * Mth.sin(time * 3), acc, 0.4f * on, Orbs.CLOUD, time, -time);
                Orbs.disc(ps, cam, c.add(0, 0.05, 0), new Vec3(0, 1, 0), R - 0.2f, R + 2.2f, acc, 0.25f * on, true);
            }
            case 3 -> {   // Self-Embodiment: veins pulsing with a heartbeat; the whole dome breathes
                float beat = (float) Math.pow(Math.max(0, Mth.sin(time * 2.4f)), 8);
                float br = R + 0.25f * beat;
                Orbs.shell(ps, cam, c, br, 0, Mth.HALF_PI, new Color(255, 70, 80), (0.35f + 0.45f * beat) * on, true, tex, 6, 3, 0, 0);
                Orbs.shell(ps, cam, c, br + 0.05f, 0, Mth.HALF_PI, acc, 0.15f * beat * on, true, tex, 6, 3, 0.5f, 0.5f);
            }
            case 4 -> {   // Moon Palace: silver filigree turning, a halo crowning it, frames of film wheeling round
                Orbs.shell(ps, cam, c, R, 0, Mth.HALF_PI, acc, 0.5f * on, true, tex, 9, 3, time * 0.02f, 0);
                Orbs.ring(ps, cam, apex.add(0, 2.5, 0), new Vec3(0, 1, 0), 3.2f, 0.08f, acc, 0.8f * on, time * 0.3f, 0);
                Orbs.ring(ps, cam, apex.add(0, 2.5, 0), new Vec3(0.3, 1, 0), 4.0f, 0.04f, acc, 0.5f * on, -time * 0.2f, 0);
                for (int k = 0; k < 8; k++) {
                    double ang = time * 0.25 + k * Mth.TWO_PI / 8;
                    Vec3 out = new Vec3(Math.cos(ang), 0, Math.sin(ang));
                    frame(ps, cam, c.add(out.scale(R + 3)).add(0, 3 + Math.sin(time + k) * 0.8, 0), new Vec3(-out.z, 0, out.x), 1.4f, 1.0f, acc, 0.6f * on);
                }
            }
            case 5 -> {   // the Gamble: a pin field washed in cycling neon, chasing lights round the foot, reels turning on top
                int ci = (int) (time * 1.5f) % 4;
                Orbs.shell(ps, cam, c, R, 0, Mth.HALF_PI, NEON[ci], 0.5f * on, true, tex, 10, 4, 0, -time * 0.05f);
                Orbs.shell(ps, cam, c, R + 0.04f, 0, Mth.HALF_PI, acc, 0.2f * on, true, tex, 6, 3, 0.5f, time * 0.03f);
                for (int k = 0; k < 48; k++) {
                    if (((int) (time * 12) + k) % 3 != 0) continue;
                    double ang = k * Mth.TWO_PI / 48;
                    Orbs.sphere(ps, cam, c.add(Math.cos(ang) * (R + 0.6), 0.3, Math.sin(ang) * (R + 0.6)), 0.22f, NEON[k % 4], 0.85f * on, Orbs.WHITE, 0, 0);
                }
                for (int k = 0; k < 3; k++) {
                    Vec3 at = apex.add((k - 1) * 3.2, 2.2, 0);
                    Orbs.ring(ps, cam, at, new Vec3(1, 0, 0), 1.3f, 0.12f, NEON[k], 0.8f * on, time * 5, 0);
                    Orbs.disc(ps, cam, at, new Vec3(1, 0, 0), 0, 1.2f, new Color(12, 6, 20), 0.85f * on, false);
                }
            }
            default -> {}
        }
        Orbs.ring(ps, cam, c.add(0, 0.08, 0), new Vec3(0, 1, 0), R + 0.1f, 0.12f, acc, 0.8f * on, 0, 0);
        if (d.damage > 0.03f) {   // fractures spreading over it as it's broken down, flaring where it was just struck
            long since = d.hitAt < 0 ? 9999 : System.currentTimeMillis() - d.hitAt;
            float flare = Math.max(0, 1 - since / 500f);
            boolean failing = d.damage > 0.6f && Mth.sin(time * 37) > 0.55f;
            float al = (0.25f + 0.6f * d.damage + 0.5f * flare) * on * (failing ? 0.35f : 1);
            Orbs.shell(ps, cam, c, R + 0.06f, 0, Mth.HALF_PI, WHITE, Math.min(1, al), true, Orbs.DOMAIN_TEX[2], 5, 2, 0.37f, 0.11f);
            if (d.damage > 0.45f) Orbs.shell(ps, cam, c, R + 0.08f, 0, Mth.HALF_PI, acc, Math.min(1, al * 0.6f), true, Orbs.DOMAIN_TEX[2], 9, 4, 0.71f, 0.53f);
        }
    }

    /** Every client tick: what drifts off the domes standing nearby. */
    public static void tickDomes(ClientLevel level) {
        DOMES.removeIf(d -> !d.alive);
        for (Dome d : DOMES) {
            d.age++;
            if (d.age < com.jacob.jjk.domain.Domains.CLOSE) continue;
            float R = d.r + 0.6f;
            Vec3 apex = d.c.add(0, R, 0);
            Color acc = accent(d.type);
            switch (d.type) {
                case 0 -> {
                    Vec3 p = onDome(d, R);
                    glow(WHITE, acc, 0.15f, 0f, 30, 0.9f).setMotion(randDir().scale(0.01)).spawn(level, p.x, p.y, p.z);
                }
                case 1 -> {   // ink sliding down the outside
                    Vec3 p = onDome(d, R + 0.1f);
                    dark(0.3f, 0.15f, 30, 0.85f).setMotion(0, -0.06, 0).spawn(level, p.x, p.y, p.z);
                }
                case 2 -> {   // smoke and embers pouring off the top
                    for (int i = 0; i < 2; i++)
                        dark((float) rand(1.0, 2.0), 1.2f, 70, 0.6f).setMotion(rand(-0.02, 0.02), rand(0.12, 0.2), rand(-0.02, 0.02)).spawn(level, apex.x + rand(-1, 1), apex.y, apex.z + rand(-1, 1));
                    glow(new Color(255, 170, 60), new Color(150, 40, 10), 0.15f, 0f, 40, 0.9f).setMotion(rand(-0.05, 0.05), rand(0.1, 0.25), rand(-0.05, 0.05)).spawn(level, apex.x, apex.y, apex.z);
                }
                case 3 -> {
                    if (d.age % 4 == 0) {
                        Vec3 p = onDome(d, R + 0.2f);
                        glow(acc, new Color(60, 120, 130), 0.25f, 0f, 50, 0.6f).setMotion(0, 0.02, 0).spawn(level, p.x, p.y, p.z);
                    }
                }
                case 4 -> {
                    Vec3 p = d.c.add(rand(-R - 4, R + 4), rand(R, R + 8), rand(-R - 4, R + 4));
                    glow(WHITE, acc, 0.1f, 0f, 80, 0.8f).setMotion(0, -0.02, 0).spawn(level, p.x, p.y, p.z);
                }
                case 5 -> {   // confetti tumbling off the dome
                    for (int i = 0; i < 2; i++) {
                        Vec3 p = onDome(d, R + 0.2f);
                        solid(NEON[RR.nextInt(4)], NEON[RR.nextInt(4)], 0.09f, 0.07f, 60, 0.95f).setMotion(rand(-0.03, 0.03), -0.04, rand(-0.03, 0.03)).spawn(level, p.x, p.y, p.z);
                    }
                }
                default -> {}
            }
        }
    }

    static Vec3 onDome(Dome d, float R) {
        double th = RR.nextDouble() * Mth.TWO_PI, lat = Math.asin(RR.nextDouble());
        return d.c.add(Math.cos(th) * Math.cos(lat) * R, Math.sin(lat) * R, Math.sin(th) * Math.cos(lat) * R);
    }

    /** The barrier comes apart: dark glass shards blown outward, a flash, a ring. */
    static void shatter(ClientLevel level, Vec3 c, int t, float r) {
        Color acc = accent(t), wall = wall(t);
        for (Dome d : DOMES) if (d.c.distanceTo(c) < 1) d.alive = false;
        Color shard = new Color(Math.min(255, wall.getRed() * 3 + 20), Math.min(255, wall.getGreen() * 3 + 20), Math.min(255, wall.getBlue() * 3 + 26));
        for (int i = 0; i < 30; i++) {
            double th = RR.nextDouble() * Mth.TWO_PI, phi = RR.nextDouble() * Mth.HALF_PI * 0.9;
            Vec3 n = new Vec3(Math.cos(th) * Math.cos(phi), Math.sin(phi), Math.sin(th) * Math.cos(phi));
            Debris.spray(c.add(n.scale(r)), n, 3, Debris.Kind.SHARD, 0.35f, 0.4f, 0.45f, i % 4 == 0 ? acc : shard);
        }
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > 16) return false;
            float f = a / 16f;
            Orbs.sphere(ps, cam, c.add(0, r * 0.3, 0), r * (0.9f + 0.4f * Ease.outExpo(f)), acc, (1 - f) * 0.25f, Orbs.CLOUD, time, -time);
            Orbs.ring(ps, cam, c.add(0, 0.2, 0), new Vec3(0, 1, 0), r * (1 + Ease.outExpo(f) * 0.8f), 0.2f, acc, (1 - f) * 0.9f, 0, 0);
            return true;
        });
        for (int i = 0; i < 40; i++) glow(acc, WHITE, 0.3f, 0f, 20, 0.9f).setMotion(randDir().scale(0.3)).spawn(level, c.x, c.y + r * 0.5, c.z);
        shake(c, 0.8f, 14, r * 3);
    }

    static void clash(ClientLevel level, Vec3 at, int t1, int t2) {
        Color a1 = accent(t1), a2 = accent(t2);
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > 24) return false;
            float f = a / 24f;
            Orbs.ring(ps, cam, at, new Vec3(0, 1, 0), 1 + Ease.outExpo(f) * 20, 0.3f, a1, (1 - f), time, 0);
            Orbs.ring(ps, cam, at, new Vec3(0, 1, 0), 0.5f + Ease.outExpo(f) * 16, 0.3f, a2, (1 - f), -time, 0);
            Orbs.sphere(ps, cam, at, 1.5f * (1 - f), WHITE, (1 - f), Orbs.WHITE, 0, 0);
            return true;
        });
        shake(at, 1f, 20, 40);
    }

    /** A ripple across the barrier where it was struck, and chips of it flying. */
    static void barrierHit(ClientLevel level, Vec3 at, Vec3 n, float left) {
        for (Dome d : DOMES)
            if (Math.abs(at.distanceTo(d.c) - d.r) < 3) {
                d.damage = 1 - left;
                d.hitAt = System.currentTimeMillis();
            }
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Color c = left < 0.3f ? new Color(255, 120, 90) : WHITE;
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > 12) return false;
            float f = a / 12f;
            Orbs.ring(ps, cam, at.add(n.scale(0.55)), n, 0.3f + Ease.outExpo(f) * 3.5f, 0.06f, c, (1 - f) * 0.9f, 0, 0);
            Orbs.ring(ps, cam, at.add(n.scale(0.56)), n, 0.2f + Ease.outExpo(f) * 2f, 0.04f, c, (1 - f) * 0.6f, 0, 0);
            return true;
        });
        Debris.spray(at.add(n.scale(0.6)), n, 4, Debris.Kind.SHARD, 0.2f, 0.5f, 0.15f);
        for (int i = 0; i < 10; i++) spark(WHITE, c, 0.3f, 0.04f, 8).setMotion(n.add(randDir().scale(0.6)).scale(0.25)).spawn(level, at.x + n.x * 0.6, at.y + n.y * 0.6, at.z + n.z * 0.6);
    }

    static void overload(ClientLevel level, Entity e) {
        if (e == Minecraft.getInstance().player) com.jacob.jjk.client.ClientDomain.overload();
        if (firstPersonSelf(e)) return;
        Vec3 h = e.position().add(0, e.getBbHeight() * 0.9, 0);
        for (int i = 0; i < 16; i++) spark(WHITE, new Color(150, 190, 255), 0.4f, 0.03f, 10).setMotion(randDir().scale(0.2)).spawn(level, h.x, h.y, h.z);
    }

    /** Shadow hands of the floor itself: dark tendrils rise around them, coil in, and drag. */
    static void shadowGrab(ClientLevel level, Entity e, int ticks) {
        int n = 5;
        double[] ang = new double[n];
        for (int i = 0; i < n; i++) ang[i] = i * Mth.TWO_PI / n + RR.nextDouble() * 0.5;
        Color ink = new Color(18, 8, 30), edge = new Color(120, 70, 200);
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > ticks + 8 || e.isRemoved()) return false;
            float up = Ease.outBack(a / 5f), down = a > ticks ? 1 - (a - ticks) / 8f : 1;
            Vec3 feet = e.getPosition(pt);
            float h = e.getBbHeight();
            Orbs.disc(ps, cam, feet.add(0, 0.03, 0), new Vec3(0, 1, 0), 0, 1.4f * down, ink, 0.8f * down, false);
            for (int i = 0; i < n; i++) {
                double a0 = ang[i] + a * 0.05;
                Vec3 base = feet.add(Math.cos(a0) * 1.1, 0, Math.sin(a0) * 1.1);
                Vec3 mid = feet.add(Math.cos(a0 + 0.8) * 0.7, h * 0.45 * up * down, Math.sin(a0 + 0.8) * 0.7);
                Vec3 tip = feet.add(Math.cos(a0 + 1.6) * 0.35, h * 0.8 * up * down, Math.sin(a0 + 1.6) * 0.35);
                Orbs.tube(ps, cam, base, mid, 0.16f, 0.11f, ink, 0.95f * down, false, Orbs.CLOUD, time);
                Orbs.tube(ps, cam, mid, tip, 0.11f, 0.02f, ink, 0.95f * down, false, Orbs.CLOUD, time);
                Orbs.tube(ps, cam, mid, tip, 0.13f, 0.03f, edge, 0.25f * down, true, Orbs.WHITE, 0);
            }
            return true;
        });
    }

    /** A circle drawn round the user's feet, and a faint bubble over them while it's held. */
    static void simple(ClientLevel level, Entity e, boolean on) {
        boolean[] live = SIMPLES.remove(e.getId());
        if (live != null) live[0] = false;
        if (!on) return;
        boolean[] flag = {true};
        SIMPLES.put(e.getId(), flag);
        float r = (float) com.jacob.jjk.domain.SimpleDomain.RADIUS;
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (!flag[0] || e.isRemoved()) return false;
            float in = Ease.outBack(a / 6f);
            Vec3 feet = e.getPosition(pt).add(0, 0.04, 0);
            Orbs.ring(ps, cam, feet, new Vec3(0, 1, 0), r * in, 0.05f, SIMPLE, 0.85f, time, 0);
            Orbs.ring(ps, cam, feet.add(0, 0.01, 0), new Vec3(0, 1, 0), r * 0.92f * in, 0.02f, SIMPLE, 0.45f, -time, 0);
            Orbs.disc(ps, cam, feet, new Vec3(0, 1, 0), r * 0.2f * in, r * in, SIMPLE, 0.08f, true);
            Orbs.sphere(ps, cam, feet, r * in, SIMPLE, 0.05f + 0.02f * Mth.sin(a * 0.3f), Orbs.CLOUD, time * 0.2f, 0);
            return true;
        });
    }

    static void simpleCut(ClientLevel level, Entity e, Vec3 away) {
        Vec3 at = e.position().add(0, e.getBbHeight() * 0.55, 0);
        Vec3 axis = away.cross(new Vec3(0, 1, 0)).normalize();
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > 6) return false;
            float f = a / 6f;
            Orbs.ring(ps, cam, at, axis, 0.4f + Ease.outExpo(f) * 0.9f, 0.04f, WHITE, 1 - f, 0, 0);
            return true;
        });
        for (int i = 0; i < 8; i++) spark(WHITE, SIMPLE, 0.35f, 0.04f, 7).setMotion(away.add(randDir().scale(0.4)).scale(0.3)).spawn(level, at.x, at.y, at.z);
    }

    private DomainFx() {}
}
