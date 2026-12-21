package com.jacob.jjk.client.fx;

import com.jacob.jjk.fx.AnimIds;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.awt.Color;
import java.util.HashMap;
import java.util.Map;

/**
 * The same anticipation for every technique: while the cast animation winds up, energy gathers in the hand that will
 * throw it (motes spiral in, a core swells), and on the animation's strike frame it flashes and a ring snaps outward.
 * Timed and placed from the animation itself (HandTracker), so the release lines up with the arm on every client.
 */
final class CastWindups {
    enum Hand { RIGHT, LEFT, BOTH }

    /** windup: ticks from the cast to the strike frame. hold: ticks the glow lingers in the hand after it. */
    record Spec(Hand hand, Color core, Color glow, int windup, int hold, float size) {}

    static final Color RED_C = new Color(255, 80, 70), RED_G = new Color(200, 20, 30);
    static final Color BLUE_C = new Color(170, 225, 255), BLUE_G = new Color(50, 110, 255);
    static final Color SHADOW_C = new Color(150, 120, 255), SHADOW_G = new Color(40, 20, 90);
    static final Color GOLD_C = new Color(255, 236, 150), GOLD_G = new Color(240, 170, 30);
    static final Color SPIRIT_C = new Color(220, 160, 255), SPIRIT_G = new Color(110, 30, 170);
    static final Color SOUL_C = new Color(170, 255, 225), SOUL_G = new Color(30, 170, 140);
    static final Color FIRE_C = new Color(255, 225, 140), FIRE_G = new Color(255, 100, 20);
    static final Color ICE_C = new Color(235, 248, 255), ICE_G = new Color(90, 170, 255);

    static final Map<Integer, Spec> SPECS = new HashMap<>();

    static {
        SPECS.put(1, new Spec(Hand.RIGHT, RED_C, RED_G, 2, 2, 0.2f));                     // Red
        SPECS.put(2, new Spec(Hand.LEFT, BLUE_C, BLUE_G, 3, 8, 0.22f));                   // Blue
        SPECS.put(AnimIds.SHADOW_SIGN, new Spec(Hand.BOTH, SHADOW_C, SHADOW_G, 3, 5, 0.2f));
        SPECS.put(AnimIds.CLAP, new Spec(Hand.BOTH, GOLD_C, GOLD_G, 2, 0, 0.16f));
        SPECS.put(AnimIds.SPIRIT_ABSORB, new Spec(Hand.RIGHT, SPIRIT_C, SPIRIT_G, 2, 6, 0.2f));
        SPECS.put(AnimIds.SPIRIT_RELEASE, new Spec(Hand.BOTH, SPIRIT_C, SPIRIT_G, 3, 0, 0.22f));
        SPECS.put(AnimIds.SOUL_TOUCH, new Spec(Hand.RIGHT, SOUL_C, SOUL_G, 3, 2, 0.18f));
        SPECS.put(AnimIds.BODY_REPEL, new Spec(Hand.BOTH, SOUL_C, SOUL_G, 3, 0, 0.18f));
        SPECS.put(AnimIds.EMBER_FLICK, new Spec(Hand.RIGHT, FIRE_C, FIRE_G, 4, 0, 0.18f));
        SPECS.put(AnimIds.ERUPTION, new Spec(Hand.RIGHT, FIRE_C, FIRE_G, 4, 6, 0.24f));
        SPECS.put(AnimIds.FLAME_WAVE, new Spec(Hand.BOTH, FIRE_C, FIRE_G, 2, 4, 0.2f));
        SPECS.put(AnimIds.METEOR, new Spec(Hand.RIGHT, FIRE_C, FIRE_G, 5, 26, 0.3f));
        SPECS.put(AnimIds.FROST_WAVE, new Spec(Hand.RIGHT, ICE_C, ICE_G, 3, 2, 0.2f));
        SPECS.put(AnimIds.ICE_SPIKES, new Spec(Hand.RIGHT, ICE_C, ICE_G, 5, 2, 0.22f));
        SPECS.put(AnimIds.ENCASE, new Spec(Hand.RIGHT, ICE_C, ICE_G, 2, 4, 0.2f));
        SPECS.put(AnimIds.ROUGH_PUNCH, new Spec(Hand.RIGHT, GOLD_C, GOLD_G, 2, 0, 0.18f));
        SPECS.put(AnimIds.SHUTTER_CALL, new Spec(Hand.BOTH, GOLD_C, GOLD_G, 2, 4, 0.18f));
        SPECS.put(AnimIds.JUDGEMENT, new Spec(Hand.RIGHT, GOLD_C, GOLD_G, 3, 0, 0.2f));
        SPECS.put(AnimIds.RING_RAISE, new Spec(Hand.LEFT, new Color(255, 200, 235), new Color(255, 90, 180), 2, 10, 0.22f));
        SPECS.put(AnimIds.BALL_RUSH, new Spec(Hand.RIGHT, GOLD_C, GOLD_G, 4, 0, 0.2f));
    }

    private record Cast(int index, long nanos) {}

    private static final Map<Integer, Cast> CASTS = new HashMap<>();

    /** Ticks until this entity's current cast reaches its strike frame (0 if it's past it, or isn't casting). */
    static int releaseDelay(Entity e) {
        if (e == null) return 0;
        Cast c = CASTS.get(e.getId());
        if (c == null) return 0;
        Spec s = SPECS.get(c.index);
        float ticks = (System.nanoTime() - c.nanos) / 50_000_000f;
        return s == null || ticks > 20 ? 0 : Math.max(0, Math.round(s.windup - ticks));
    }

    /** The player an effect sent "from the eyes" belongs to: the one whose eyes are right there. */
    static Entity casterNear(Vec3 pos) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.level == null) return null;
        Entity best = null;
        double bd = 1.6 * 1.6;
        for (var p : mc.level.players()) {
            double dd = p.getEyePosition().distanceToSqr(pos);
            if (dd < bd) {
                bd = dd;
                best = p;
            }
        }
        return best;
    }

    static boolean has(int index) {
        return SPECS.containsKey(index);
    }

    static void play(Entity e, int index) {
        Spec s = SPECS.get(index);
        if (s == null) return;
        CASTS.put(e.getId(), new Cast(index, System.nanoTime()));
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        float total = s.windup + s.hold + 5;
        float seed = (e.getId() * 0.37f) % 6.28f;
        Vec3[] struck = {null};   // where the hand was on the strike frame: the flash stays there as the arm moves on
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > total || !e.isAlive()) return false;
            Vec3 h = s.hand == Hand.BOTH ? HandTracker.palms(e, pt) : HandTracker.hand(e, s.hand == Hand.RIGHT, pt);
            if (a >= s.windup && struck[0] == null) struck[0] = h;
            draw(ps, cam, s, h, struck[0] == null ? h : struck[0], a, time, seed);
            return true;
        });
    }

    private static void draw(com.mojang.blaze3d.vertex.PoseStack ps, Vec3 cam, Spec s, Vec3 h, Vec3 hit, float a, float time, float seed) {
        float w = s.windup, hold = s.hold;
        if (a < w) {   // gathering: the core swells, motes spiral in from a shrinking orbit
            float f = Mth.clamp(a / w, 0, 1);
            float r = s.size * (0.3f + 0.7f * f);
            Orbs.sphere(ps, cam, h, r * 0.55f, s.core, 0.9f, Orbs.WHITE, 0, 0);
            Orbs.halo(ps, cam, h, r * 1.4f, s.glow, 0.35f * f, 3);
            for (int k = 0; k < 5; k++) {
                double ang = seed + k * 1.2566 + f * 4.0;
                double rad = (1 - f) * 0.55 + 0.05;
                Vec3 m = h.add(Math.cos(ang) * rad, Math.sin(ang * 1.3) * rad * 0.6, Math.sin(ang) * rad);
                Orbs.sphere(ps, cam, m, 0.035f + 0.02f * f, s.core, 0.9f, Orbs.WHITE, 0, 0);
            }
        } else if (a < w + 4) {   // the strike: a hard flash and a ring snapping outward
            float f = (a - w) / 4f;
            Orbs.sphere(ps, cam, hit, s.size * (0.75f + 0.4f * f), s.core, 0.75f * (1 - f), Orbs.WHITE, 0, 0);
            Orbs.halo(ps, cam, hit, s.size * (1.5f + 0.8f * f), s.glow, 0.3f * (1 - f), 3);
            Vec3 axis = cam.subtract(hit).normalize();
            Orbs.ring(ps, cam, hit, axis, s.size * (1.0f + 2.2f * f), 0.018f, s.core, 0.7f * (1 - f), time * 2, 0);
        }
        if (hold > 0 && a >= w && a < w + hold + 5) {   // held: a steady, flickering glow in the hand until it fades
            float out = Mth.clamp((w + hold + 5 - a) / 5f, 0, 1);
            float flick = 0.85f + 0.15f * Mth.sin(time * 40 + seed);
            Orbs.sphere(ps, cam, h, s.size * 0.45f * flick, s.core, 0.75f * out, Orbs.WHITE, 0, 0);
            Orbs.halo(ps, cam, h, s.size * 1.1f, s.glow, 0.2f * out, 3);
        }
    }

    private CastWindups() {}
}
