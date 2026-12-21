package com.jacob.jjk.client.fx;

import com.jacob.jjk.fx.FxType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.awt.Color;
import java.util.Random;

import static com.jacob.jjk.client.fx.ClientFx.*;

/** Shrine on screen: the cuts, the flame arrow, the shrine itself, his arrival, and the altar burning. */
public final class SukunaFx {
    static final Random RR = new Random();
    static final Color CUT = new Color(255, 245, 240), BLOOD = new Color(190, 20, 30), EMBER = new Color(255, 120, 40), FLAME = new Color(255, 200, 110),
            INK = new Color(30, 8, 12), SHRINE_RED = new Color(160, 18, 28);

    private SukunaFx() {}

    static void handle(ClientLevel level, FxType type, Vec3 pos, Vec3 dir, float param, Entity e) {
        switch (type) {
            case SHRINE_SLASH -> slash(level, pos, dir, param > 0);
            case SHRINE_CLEAVE -> { if (e != null) cleave(level, e, dir); }
            case FUGA_CHARGE -> { if (e != null) fugaCharge(level, e, (int) param); }
            case FUGA_ARROW -> fugaArrow(level, pos, dir, (int) param);
            case FUGA_BURST -> fugaBurst(level, pos, param);
            case MALEVOLENT_SHRINE -> shrine(level, pos, (float) dir.x, (int) param);
            case SUKUNA_EMERGE -> emerge(level, pos, (int) param);
            case ALTAR_RITUAL -> ritual(level, pos, (int) param);
            default -> {}
        }
    }

    /** A flat crescent cut, drawn as a fan of short tubes around a centre, facing along dir. */
    static void crescent(com.mojang.blaze3d.vertex.PoseStack ps, Vec3 cam, Vec3 at, Vec3 fwd, Vec3 up, float r, float w, Color c, float alpha) {
        Vec3 side = fwd.cross(up).normalize();
        Vec3 prev = null;
        for (int i = 0; i <= 10; i++) {
            double a = -1.1 + 2.2 * i / 10;
            Vec3 q = at.add(side.scale(Math.sin(a) * r)).add(fwd.scale((Math.cos(a) - 1) * r * 0.5));
            if (prev != null) {
                float th = w * (float) Math.sin(Math.PI * i / 10.0) + 0.01f;
                Orbs.tube(ps, cam, prev, q, th, th, c, alpha, true, Orbs.WHITE, 0);
            }
            prev = q;
        }
    }

    /** Dismantle: a pale crescent flies from the hand to the target and opens a cut there. */
    static void slash(ClientLevel level, Vec3 from, Vec3 d, boolean landed) {
        Vec3 to = from.add(d);
        Vec3 fwd = d.normalize();
        Vec3 up = new Vec3(RR.nextGaussian() * 0.6, 1, RR.nextGaussian() * 0.6).normalize();
        float flight = (float) Math.max(0.12, d.length() / 60.0);
        float[] t0 = {-1};
        Orbs.add((ps, cam, pt, time) -> {
            if (t0[0] < 0) t0[0] = time;
            float age = time - t0[0];
            if (age > flight + 0.25f) return false;
            if (age < flight) {
                Vec3 at = from.add(d.scale(age / flight));
                crescent(ps, cam, at, fwd, up, 0.9f, 0.07f, CUT, 0.95f);
                Orbs.tube(ps, cam, from.add(d.scale(Math.max(0, age / flight - 0.25))), at, 0.0f, 0.03f, CUT, 0.4f, true, Orbs.WHITE, 0);
            } else {
                float k = 1 - (age - flight) / 0.25f;
                crescent(ps, cam, to, fwd, up, 1.3f, 0.05f * k, CUT, k);
            }
            return true;
        });
        for (int i = 0; i < (landed ? 10 : 6); i++)
            spark(CUT, landed ? BLOOD : new Color(160, 150, 140), 1.2f, 0.06f, 7).setMotion(randDir().scale(rand(0.2, 0.5))).spawn(level, to.x, to.y, to.z);
    }

    /** Cleave: two cuts crossing through the body, a spray, and the air around it shivers. */
    static void cleave(ClientLevel level, Entity e, Vec3 dir) {
        Vec3 mid = e.position().add(0, e.getBbHeight() * 0.55, 0);
        Vec3 fwd = dir.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : dir.normalize();
        float h = e.getBbHeight();
        float[] t0 = {-1};
        Orbs.add((ps, cam, pt, time) -> {
            if (t0[0] < 0) t0[0] = time;
            float age = time - t0[0];
            if (age > 0.4f) return false;
            float k = 1 - age / 0.4f;
            for (int s = -1; s <= 1; s += 2) {
                Vec3 up = new Vec3(s * 0.8, 1, 0).normalize();
                Vec3 a = mid.add(up.scale(h * 0.7)), b = mid.subtract(up.scale(h * 0.7));
                Orbs.tube(ps, cam, a, b, 0.0f, 0.08f * k, CUT, k, true, Orbs.WHITE, 0);
                Orbs.tube(ps, cam, a, b, 0.0f, 0.16f * k, BLOOD, 0.4f * k, true, Orbs.WHITE, 0);
            }
            return true;
        });
        for (int i = 0; i < 16; i++)
            solid(BLOOD, new Color(90, 8, 14), 0.1f, 0.04f, 18, 1f).setGravity(0.7f).setMotion(fwd.scale(0.1).add(randDir().scale(0.15))).spawn(level, mid.x, mid.y, mid.z);
        for (int i = 0; i < 8; i++)
            spark(CUT, SHRINE_RED, 1.6f, 0.07f, 6).setMotion(randDir().scale(0.4)).spawn(level, mid.x, mid.y, mid.z);
    }

    /** The bow drawn: fire gathers in the hands and runs along a bow-shaped arc in front of him. */
    static void fugaCharge(ClientLevel level, Entity e, int ticks) {
        float[] t0 = {-1};
        float len = ticks / 20f;
        Orbs.add((ps, cam, pt, time) -> {
            if (t0[0] < 0) t0[0] = time;
            float age = time - t0[0];
            if (age > len || !e.isAlive()) return false;
            float k = age / len;
            Vec3 look = Vec3.directionFromRotation(0, e.getViewYRot(pt));
            Vec3 side = new Vec3(-look.z, 0, look.x);
            Vec3 c = e.getPosition(pt).add(0, e.getBbHeight() * 0.72, 0).add(look.scale(1.0));
            Vec3 prev = null;
            for (int i = 0; i <= 12; i++) {   // the bow
                double a = -1.2 + 2.4 * i / 12;
                Vec3 q = c.add(side.scale(Math.sin(a) * 1.3)).add(0, 0, 0).add(look.scale(Math.cos(a) * 0.45 - 0.45));
                if (prev != null) Orbs.tube(ps, cam, prev, q, 0.07f, 0.07f, FLAME, 0.5f + 0.5f * k, true, Orbs.CLOUD, time * 2);
                prev = q;
            }
            Vec3 nock = c.subtract(look.scale(0.6 + 0.6 * k));   // the arrow drawn back
            Orbs.tube(ps, cam, nock, c.add(look.scale(0.9)), 0.05f, 0.12f * k + 0.04f, FLAME, 0.9f, true, Orbs.CLOUD, time * 3);
            Orbs.sphere(ps, cam, nock, 0.3f + 0.4f * k, EMBER, 0.6f, Orbs.CLOUD, time, 0);
            return true;
        });
        for (int i = 0; i < 20; i++) {
            Vec3 p = e.position().add(rand(-1.5, 1.5), rand(0.2, e.getBbHeight()), rand(-1.5, 1.5));
            glow(FLAME, EMBER, (float) rand(0.15, 0.3), 0f, 20, 0.9f).setMotion(e.position().add(0, e.getBbHeight() * 0.7, 0).subtract(p).scale(0.06)).spawn(level, p.x, p.y, p.z);
        }
    }

    static void fugaArrow(ClientLevel level, Vec3 from, Vec3 d, int ticks) {
        float flight = ticks / 20f;
        Vec3 fwd = d.normalize();
        float[] t0 = {-1};
        Orbs.add((ps, cam, pt, time) -> {
            if (t0[0] < 0) t0[0] = time;
            float age = time - t0[0];
            if (age > flight) return false;
            Vec3 head = from.add(d.scale(age / flight));
            Orbs.tube(ps, cam, head.subtract(fwd.scale(3)), head, 0.05f, 0.3f, FLAME, 0.95f, true, Orbs.CLOUD, -time * 6);
            Orbs.tube(ps, cam, head.subtract(fwd.scale(6)), head, 0.1f, 0.6f, EMBER, 0.45f, true, Orbs.CLOUD, -time * 4);
            Orbs.sphere(ps, cam, head, 0.5f, FLAME, 0.8f, Orbs.CLOUD, time * 3, 0);
            return true;
        });
    }

    static void fugaBurst(ClientLevel level, Vec3 at, float r) {
        float[] t0 = {-1};
        Orbs.add((ps, cam, pt, time) -> {
            if (t0[0] < 0) t0[0] = time;
            float age = time - t0[0];
            if (age > 1.2f) return false;
            float k = Math.min(1, age / 0.25f), fade = 1 - age / 1.2f;
            Orbs.sphere(ps, cam, at, r * (0.4f + 0.8f * k), FLAME, 0.7f * fade, Orbs.CLOUD, time, 0);
            Orbs.sphere(ps, cam, at, r * (0.6f + 1.0f * k), EMBER, 0.35f * fade, Orbs.CLOUD, -time, 0);
            Orbs.ring(ps, cam, at.add(0, 0.2, 0), new Vec3(0, 1, 0), r * 2.2f * k, 0.3f, FLAME, 0.6f * fade, 0, 0);
            return true;
        });
        for (int i = 0; i < 40; i++) {
            Vec3 v = randDir().scale(rand(0.2, 0.6));
            glow(FLAME, EMBER, (float) rand(0.3, 0.7), 0f, 30, 0.9f).setMotion(v.x, Math.abs(v.y), v.z).spawn(level, at.x, at.y + 0.5, at.z);
        }
        for (int i = 0; i < 16; i++) dark(1.2f, 2.4f, 60, 0.5f).setMotion(randDir().scale(0.06).add(0, 0.08, 0)).spawn(level, at.x, at.y + 1, at.z);
        shake(at, 1.1f, 18, 40);
    }

    /**
     * Malevolent Shrine: a black shrine with tiered roofs and bone posts rises behind him, a red ring marks how far it
     * reaches, and for as long as it stands, pale cuts flash across everything inside.
     */
    static void shrine(ClientLevel level, Vec3 c, float r, int ticks) {
        float len = ticks / 20f;
        Color wood = new Color(26, 18, 20), bone = new Color(226, 214, 190);
        float[] t0 = {-1};
        Orbs.add((ps, cam, pt, time) -> {
            if (t0[0] < 0) t0[0] = time;
            float age = time - t0[0];
            if (age > len + 1) return false;
            float rise = Math.min(1, age / 1.2f), fade = age > len ? 1 - (age - len) : 1;
            Vec3 base = c.add(0, -8 + 8 * rise, 0).add(0, 0, 8);   // just behind where he cast it
            for (int k = 0; k < 4; k++) {   // bone posts
                double a = Mth.PI / 4 + k * Mth.HALF_PI;
                Vec3 p = base.add(Math.cos(a) * 4.2, 0, Math.sin(a) * 4.2);
                Orbs.tube(ps, cam, p, p.add(0, 11, 0), 0.8f, 0.6f, bone, fade, false, Orbs.CLOUD, 0);
            }
            Orbs.tube(ps, cam, base.add(0, 0, 0), base.add(0, 8, 0), 3.2f, 3.0f, wood, fade, false, Orbs.CLOUD, 0);   // the dark body between them
            for (int tier = 0; tier < 3; tier++) {   // tiered roofs: a solid dark slab (both faces) with an up-turned red rim
                Vec3 at = base.add(0, 11 + tier * 3.2, 0);
                float w = 8.5f - tier * 2.2f;
                Orbs.disc(ps, cam, at, new Vec3(0, 1, 0), 0, w, wood, fade, false);
                Orbs.disc(ps, cam, at.add(0, -0.05, 0), new Vec3(0, -1, 0), 0, w, wood, fade, false);
                Orbs.tube(ps, cam, at.add(0, -0.6, 0), at, w * 0.92f, w, wood, fade, false, Orbs.CLOUD, 0);
                Orbs.ring(ps, cam, at.add(0, 0.3, 0), new Vec3(0, 1, 0), w, 0.35f, SHRINE_RED, 0.9f * fade, 0, 0);
                if (tier < 2) Orbs.tube(ps, cam, at, at.add(0, 3.2, 0), w * 0.35f, w * 0.3f, wood, fade, false, Orbs.CLOUD, 0);
            }
            Orbs.tube(ps, cam, base.add(0, 20.6, 0), base.add(0, 24, 0), 0.6f, 0.05f, bone, fade, false, Orbs.CLOUD, 0);   // the spire
            Orbs.sphere(ps, cam, base.add(0, 4.5, -3.2), 2.4f, SHRINE_RED, 0.45f * fade, Orbs.CLOUD, time * 0.5f, 0);   // the red glow in its mouth
            Orbs.ring(ps, cam, c.add(0, 0.15, 0), new Vec3(0, 1, 0), r, 0.2f, SHRINE_RED, 0.6f * fade, 0, 0);
            if (age < len) for (int i = 0; i < 5; i++) {   // the rain of cuts
                double a = RR.nextDouble() * Mth.TWO_PI, d = Math.sqrt(RR.nextDouble()) * r;
                Vec3 p = c.add(Math.cos(a) * d, 0.3 + RR.nextDouble() * 3, Math.sin(a) * d);
                Vec3 s = randDir().scale(0.8 + RR.nextDouble());
                Orbs.tube(ps, cam, p.subtract(s), p.add(s), 0.0f, 0.04f, CUT, 0.8f, true, Orbs.WHITE, 0);
            }
            return true;
        });
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.position().distanceTo(c) < r + 6) shake(c, 0.8f, 30, r + 6);
    }

    /** He tears into the world: the ground splits in a ring, darkness pours up, then a burst of red. (ticks < 0: he leaves.) */
    static void emerge(ClientLevel level, Vec3 at, int ticks) {
        if (ticks < 0) {
            for (int i = 0; i < 40; i++) dark((float) rand(0.6, 1.2), 2f, 40, 0.6f).setMotion(randDir().scale(0.08).add(0, 0.1, 0)).spawn(level, at.x, at.y + rand(0, 3), at.z);
            return;
        }
        float len = ticks / 20f;
        float[] t0 = {-1};
        Orbs.add((ps, cam, pt, time) -> {
            if (t0[0] < 0) t0[0] = time;
            float age = time - t0[0];
            if (age > len + 0.6f) return false;
            float k = Math.min(1, age / len);
            Orbs.ring(ps, cam, at.add(0, 0.1, 0), new Vec3(0, 1, 0), 1 + 5 * k, 0.2f, SHRINE_RED, 0.8f * (1 - Math.max(0, age - len) / 0.6f), time, 0);
            Orbs.tube(ps, cam, at, at.add(0, 10 * k, 0), 1.6f, 0.2f, INK, 0.5f * (1 - Math.max(0, age - len) / 0.6f), false, Orbs.CLOUD, -time);
            if (age > len - 0.2f && age < len + 0.4f) Orbs.sphere(ps, cam, at.add(0, 1.5, 0), 3 + (age - len) * 10, SHRINE_RED, 0.5f, Orbs.CLOUD, time, 0);
            return true;
        });
        for (int i = 0; i < 30; i++) dark((float) rand(0.5, 1.0), 1.6f, 50, 0.55f).setMotion(randDir().scale(0.03).add(0, rand(0.05, 0.15), 0))
                .spawn(level, at.x + rand(-2, 2), at.y + 0.2, at.z + rand(-2, 2));
        shake(at, 0.7f, ticks, 30);
    }

    /** The altar burning through its offering: a red pillar, the fingers' smoke spiralling up into it. */
    static void ritual(ClientLevel level, Vec3 at, int ticks) {
        float len = ticks / 20f;
        float[] t0 = {-1};
        Orbs.add((ps, cam, pt, time) -> {
            if (t0[0] < 0) t0[0] = time;
            float age = time - t0[0];
            if (age > len) return false;
            float k = age / len;
            Orbs.tube(ps, cam, at, at.add(0, 6 + 20 * k, 0), 0.3f + 0.6f * k, 0.1f, SHRINE_RED, 0.5f + 0.3f * k, true, Orbs.CLOUD, -time * 2);
            for (int r = 1; r <= 3; r++)
                Orbs.ring(ps, cam, at.add(0, 0.05, 3), new Vec3(0, 1, 0), r * 1.2f * k, 0.08f, SHRINE_RED, 0.6f, time * r, 0);
            return true;
        });
        for (int i = 0; i < 24; i++) {
            double a = i * 0.5;
            Vec3 p = at.add(Math.cos(a) * 2.5, i * 0.1, Math.sin(a) * 2.5);
            dark(0.5f, 1.0f, 50, 0.5f).setMotion(at.add(0, 3, 0).subtract(p).scale(0.03)).spawn(level, p.x, p.y, p.z);
        }
    }
}
