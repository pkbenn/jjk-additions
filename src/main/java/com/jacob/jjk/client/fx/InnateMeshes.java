package com.jacob.jjk.client.fx;

import com.jacob.jjk.JJKMod;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import team.lodestar.lodestone.systems.rendering.rendeertype.RenderTypeToken;

import java.awt.Color;
import java.util.Random;

/**
 * Real 3D geometry for Cursed Speech, Boogie Woogie and Blood Manipulation, drawn through Orbs every frame:
 * travelling sound rings, clap shockwaves, swap gates, the mark diamond, a bead and beam of liquid blood,
 * Supernova's orbiting spheres and spikes, and the veins of Flowing Red Scale.
 */
final class InnateMeshes {
    static final RenderTypeToken BLOOD_TEX = RenderTypeToken.createToken(JJKMod.id("textures/fx/blood.png"));
    static final Color BLOOD = new Color(150, 8, 20), BLOOD_DEEP = new Color(80, 0, 10), BLOOD_GLOW = new Color(255, 60, 60);
    static final Color VOICE = new Color(205, 175, 255), VOICE_HEAVY = new Color(255, 70, 110), VOICE_DIE = new Color(60, 0, 14);
    static final Color CLAP = new Color(255, 236, 200), CLAP_GOLD = new Color(255, 196, 90);
    static final Random R = new Random();

    /** Age in ticks of a drawable, from Orbs' clock (in seconds) and the time it first drew. */
    static final class Clock {
        float start = -1;

        float age(float time) {
            if (start < 0) start = time;
            return (time - start) * 20f;
        }
    }

    static boolean firstPerson(Entity e) {
        Minecraft mc = Minecraft.getInstance();
        return e == mc.player && mc.options.getCameraType().isFirstPerson();
    }

    static Vec3 palms(Entity e, float pt) {
        return HandTracker.palms(e, pt);
    }

    // ================================================================ Cursed Speech

    /** Rings of sound rolling out from the mouth along the line of the word. Heavier words: bigger, redder; "Die": black. */
    static void speech(Vec3 mouth, Vec3 dir, int cmd, boolean self) {
        Vec3 d = dir.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : dir.normalize();
        float heavy = Mth.clamp(cmd / 9f, 0f, 1f);
        Color c = cmd == 9 ? VOICE_DIE : heavy >= 0.6f ? VOICE_HEAVY : VOICE;
        int rings = 5 + (int) (heavy * 3);
        float start = self ? 1.6f : 0.4f;
        Clock clk = new Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float age = clk.age(time);
            boolean any = false;
            for (int k = 0; k < rings; k++) {
                float a = age - k * 1.6f;
                if (a < 0 || a > 10) continue;
                any = true;
                float f = a / 10f, g = Ease.outCubic(f);
                Vec3 at = mouth.add(d.scale(start + g * 9f + k * 0.15f));
                float r = 0.25f + g * 10 * (0.18f + heavy * 0.12f);
                float alpha = (1 - f) * (self ? 0.45f : 0.75f);
                Orbs.ring(ps, cam, at, d, r, 0.035f + heavy * 0.03f, c, alpha, a * 0.3f, 0);
            }
            return any || age < 2;
        });
    }

    // ================================================================ Boogie Woogie

    /** The clap: a thin disc of displaced air bursting outward from the hands, edge-on to the clapper. */
    static void clap(Entity e) {
        Clock clk = new Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time) - 2;   // lands as the hands meet in the animation
            if (a < 0) return true;
            if (a > 7 || !e.isAlive()) return false;
            float f = a / 7f;
            Vec3 at = palms(e, pt);
            Vec3 look = e.getViewVector(pt);
            float outer = 0.15f + Ease.outExpo(f) * 2.6f;
            if (a < 2) Orbs.sphere(ps, cam, at, 0.18f * (1 - a / 2), CLAP, 0.9f, Orbs.WHITE, 0, 0);   // the flash of the hands meeting
            Orbs.disc(ps, cam, at, look, outer * 0.72f, outer, CLAP, (1 - f) * (firstPerson(e) ? 0.25f : 0.55f), true);
            Orbs.ring(ps, cam, at, look, outer, 0.02f, CLAP_GOLD, (1 - f) * 0.7f, 0, 0);
            return true;
        });
    }

    /** Two spinning gates that snap shut where the swapped things now stand, and a bright thread between them. */
    static void swap(Vec3 a, Vec3 b) {
        Clock clk = new Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float t = clk.age(time);
            if (t > 9) return false;
            float f = t / 9f;
            for (Vec3 at : new Vec3[]{a, b}) {
                float r = 1.2f * (t < 1.5f ? Ease.outBack(t / 1.5f) : 1 - Ease.inCubic((t - 1.5f) / 7.5f));
                Orbs.ring(ps, cam, at, new Vec3(1, 0, 0), r, 0.03f, CLAP_GOLD, 1 - f, t * 0.6f, 0);
                Orbs.ring(ps, cam, at, new Vec3(0, 0, 1), r * 0.85f, 0.025f, CLAP, 1 - f, -t * 0.6f, 0);
                if (t < 3) Orbs.diamond(ps, cam, at, 0.22f * (1 - t / 3), 0.45f * (1 - t / 3), t, CLAP, 0.9f, true);
            }
            if (t < 4) Orbs.tube(ps, cam, a, b, 0.03f, 0.03f, CLAP, (1 - t / 4) * 0.8f, true, Orbs.WHITE, 0);
            return true;
        });
    }

    /** Marked by Boogie Woogie: a small gold diamond spinning above it. Only the marker is sent these. */
    static int markId = -1;
    static float markUntil;
    static boolean markDrawing;

    static void mark(int id) {
        markId = id;
        markRefresh = true;   // keeps it up for another ~15 ticks (the server re-sends every 10)
        if (markDrawing) return;
        markDrawing = true;
        Orbs.add((ps, cam, pt, time) -> {
            if (markRefresh) {
                markUntil = time + 0.75f;
                markRefresh = false;
            }
            var level = Minecraft.getInstance().level;
            Entity t = level == null ? null : level.getEntity(markId);
            if (t == null || time > markUntil) {
                markDrawing = false;
                return false;
            }
            Vec3 p = t.getPosition(pt).add(0, t.getBbHeight() + 0.55 + Math.sin(time * 3) * 0.06, 0);
            Orbs.diamond(ps, cam, p, 0.13f, 0.24f, time * 2.2f, CLAP_GOLD, 0.95f, false);
            Orbs.diamond(ps, cam, p, 0.18f, 0.32f, time * 2.2f, CLAP_GOLD, 0.35f, true);
            Orbs.ring(ps, cam, t.getPosition(pt).add(0, 0.05, 0), new Vec3(0, 1, 0), t.getBbWidth() * 0.7f + 0.2f, 0.015f, CLAP_GOLD, 0.5f, time, 0);
            return true;
        });
    }

    static boolean markRefresh;

    // ================================================================ Blood Manipulation

    /** A bead of liquid blood pressed between the palms, growing until it fires; droplets drawn into it. */
    static void bead(Entity e, int ticks) {
        Clock clk = new Clock();
        float[] seeds = {R.nextFloat() * 6, R.nextFloat() * 6, R.nextFloat() * 6, R.nextFloat() * 6, R.nextFloat() * 6};
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > ticks + 1 || !e.isAlive()) return false;
            float f = Mth.clamp(a / ticks, 0, 1);
            Vec3 c = palms(e, pt);
            float r = 0.05f + f * 0.17f;
            float wob = 1 + Mth.sin(time * 40) * 0.06f * f;
            Orbs.darkSphere(ps, cam, c, r * wob, BLOOD, 0.97f, BLOOD_TEX, time * 0.6f, time * 1.5f);
            Orbs.sphere(ps, cam, c, r * 1.35f, BLOOD_GLOW, 0.18f + f * 0.2f, Orbs.WHITE, 0, 0);
            for (int i = 0; i < seeds.length; i++) {   // droplets spiral in from around the body
                float ph = (seeds[i] + a * 0.25f) % 1f;
                double ang = seeds[i] + a * 0.35;
                double dist = 0.9 * (1 - ph);
                Vec3 at = c.add(Math.cos(ang) * dist, Math.sin(ang * 1.3) * dist * 0.6, Math.sin(ang) * dist);
                Orbs.darkSphere(ps, cam, at, 0.035f + 0.02f * ph, BLOOD, 0.95f, BLOOD_TEX, 0, time);
            }
            return true;
        });
    }

    /** Piercing Blood: a solid rod of blood shot out to its end, then thinning and breaking up; spikes splash at the end. */
    static void beam(Vec3 from, Vec3 dir) {
        double len = dir.length();
        if (len < 0.1) return;
        Vec3 d = dir.normalize();
        Debris.spray(from.add(dir), d.scale(-1), 8, Debris.Kind.BLOOD, 0.35f, 0.6f, 0.16f);
        Vec3 end = from.add(dir);
        Vec3[] splash = new Vec3[7];
        for (int i = 0; i < splash.length; i++) {
            Vec3 r = new Vec3(R.nextGaussian(), R.nextGaussian(), R.nextGaussian()).normalize();
            if (r.dot(d) > 0) r = r.subtract(d.scale(2 * r.dot(d)));   // back toward the shooter, off the surface
            splash[i] = r.scale(0.35 + R.nextDouble() * 0.5);
        }
        Clock clk = new Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > 12) return false;
            float reach = (float) (len * Ease.outExpo(a / 2.5f));
            float thin = (a < 3 ? Ease.outBack(a / 1.5f) : 1 - Ease.inCubic((a - 3) / 9f)) * (1 + 0.12f * Mth.sin(a * 2.3f));
            Vec3 tip = from.add(d.scale(reach));
            Orbs.tube(ps, cam, from, tip, 0.11f * thin, 0.07f * thin, BLOOD, 0.98f, false, BLOOD_TEX, -time * 6);
            Orbs.tube(ps, cam, from, tip, 0.2f * thin, 0.14f * thin, BLOOD_GLOW, 0.35f * thin, true, Orbs.WHITE, 0);
            if (a < 3) Orbs.darkSphere(ps, cam, tip, 0.14f, BLOOD, 0.98f, BLOOD_TEX, time, time);
            if (a >= 2) {   // splashes where it hit
                float s = Mth.clamp((a - 2) / 2f, 0, 1) * thin;
                for (Vec3 sp : splash) Orbs.tube(ps, cam, end, end.add(sp.scale(s)), 0.06f * thin, 0, BLOOD, 0.95f, false, BLOOD_TEX, 0);
                Orbs.ring(ps, cam, end, d, 0.2f + (a - 2) * 0.12f, 0.03f, BLOOD_GLOW, Math.max(0, 1 - (a - 2) / 6f) * 0.6f, 0, 0);
            }
            return true;
        });
    }

    /** Supernova, gathering: eight spheres of blood orbit the body, swelling until they burst. */
    static void orbs(Entity e, int ticks) {
        Clock clk = new Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > ticks || !e.isAlive()) return false;
            float f = a / ticks;
            Vec3 c = e.getPosition(pt).add(0, 1.15, 0);
            for (int i = 0; i < 8; i++) {
                double ang = i * Math.PI / 4 + a * 0.18;
                double r = 1.7 - f * 0.3;
                Vec3 at = c.add(Math.cos(ang) * r, Math.sin(ang * 2 + a * 0.2) * 0.25, Math.sin(ang) * r);
                float beat = (float) Math.exp(-((a % 6) / 6f) * 6);
                float sr = (0.08f + Ease.inCubic(f) * 0.2f) * (1 + 0.15f * beat);
                Orbs.darkSphere(ps, cam, at, sr, BLOOD, 0.97f, BLOOD_TEX, time * 0.5f, time);
                Orbs.sphere(ps, cam, at, sr * 1.4f, BLOOD_GLOW, 0.15f + f * 0.25f, Orbs.WHITE, 0, 0);
            }
            return true;
        });
    }

    /** Supernova, bursting: every orb becomes a spike that shoots outward, and a red shockwave rolls across the ground. */
    static void burst(Vec3 c, float radius) {
        Debris.burst(c, 16, Debris.Kind.BLOOD, 0.4f, 0.35f, 0.22f);
        Clock clk = new Clock();
        double rot = R.nextDouble() * Math.PI;
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > 14) return false;
            float out = Ease.outBack(a / 4f);
            float fade = a < 6 ? 1 : 1 - Ease.inCubic((a - 6) / 8f);
            for (int i = 0; i < 8; i++) {
                double ang = rot + i * Math.PI / 4;
                Vec3 dd = new Vec3(Math.cos(ang), (i % 2 == 0 ? 0.08 : -0.04), Math.sin(ang)).normalize();
                Vec3 tail = c.add(dd.scale(0.6 + out * (radius - 1.8)));
                Vec3 head = tail.add(dd.scale(1.3));
                Orbs.tube(ps, cam, tail, head, 0.26f * fade, 0, BLOOD, 0.98f * fade, false, BLOOD_TEX, -time * 4);
                Orbs.tube(ps, cam, c.add(dd.scale(0.6)), tail, 0.03f * fade, 0.05f * fade, BLOOD_DEEP, 0.8f * fade, false, BLOOD_TEX, 0);
            }
            float w = 0.4f + out * radius;
            Orbs.disc(ps, cam, c.add(0, -1.05, 0), new Vec3(0, 1, 0), w * 0.8f, w, BLOOD_GLOW, (1 - Mth.clamp(a / 10f, 0, 1)) * 0.45f, true);
            return true;
        });
    }

    /** Flowing Red Scale: two veins of blood spiral around the body, pulsing with the heartbeat, for as long as it lasts. */
    static void redScale(Entity e, int ticks) {
        Clock clk = new Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > ticks || !e.isAlive() || e.isRemoved()) return false;
            if (firstPerson(e)) return true;   // drawn around your own camera it would just be in the way
            float beat = (a % 14) / 14f;
            float pulse = 0.55f + 0.45f * (float) Math.exp(-beat * 8) + 0.25f * (float) Math.exp(-Math.abs(beat - 0.25f) * 20);
            float in = Mth.clamp(a / 8f, 0, 1) * Mth.clamp((ticks - a) / 10f, 0, 1);
            Vec3 base = e.getPosition(pt);
            float h = e.getBbHeight();
            for (int v = 0; v < 2; v++) {
                Vec3 prev = null;
                for (int k = 0; k <= 18; k++) {
                    float y = h * k / 18f;
                    double ang = v * Math.PI + k * 0.55 + time * 2.5;
                    double r = 0.42 + 0.04 * Math.sin(k * 0.9 + time * 5);
                    Vec3 p = base.add(Math.cos(ang) * r, y, Math.sin(ang) * r);
                    if (prev != null) {
                        Orbs.tube(ps, cam, prev, p, 0.035f * in, 0.035f * in, BLOOD, 0.9f * in, false, BLOOD_TEX, -time * 3);
                        Orbs.tube(ps, cam, prev, p, 0.07f * in, 0.07f * in, BLOOD_GLOW, 0.22f * pulse * in, true, Orbs.WHITE, 0);
                    }
                    prev = p;
                }
            }
            return true;
        });
    }

    private InnateMeshes() {}
}
