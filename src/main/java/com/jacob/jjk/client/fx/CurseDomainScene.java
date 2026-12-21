package com.jacob.jjk.client.fx;

import com.jacob.jjk.domain.DomainType;
import com.jacob.jjk.fx.FxType;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.awt.Color;
import java.util.Random;

import static com.jacob.jjk.client.fx.ClientFx.*;

/**
 * The curses' own domains, as seen from inside: the scenery beyond the arena, what drifts in the air, and each one's
 * sure-hit landing on a victim. (The blocks underfoot are built by DomainArena.)
 */
public final class CurseDomainScene {
    static final Random RR = new Random();

    // ---------------------------------------------------------------- scenery, once on entering

    static void start(int type, DomainType t, Vec3 c) {
        switch (t) {
            case HORIZON_OF_THE_CAPTIVATING_SKANDHA -> shore(type, c);
            case CANOPY_OF_TEN_THOUSAND_ROOTS -> canopy(type, c);
            case MAW_OF_THE_CHARNEL_PIT -> pit(type, c);
            case CHAPEL_OF_THE_UNBROKEN_PROMISE -> chapel(type, c);
            default -> {}
        }
    }

    /** A calm sea running out to a bright horizon all round, a pale sun sitting on it, and schools of fish wheeling overhead. */
    static void shore(int type, Vec3 c) {
        Color sea = new Color(40, 150, 180), foam = new Color(210, 250, 255), sun = new Color(255, 250, 220), fish = new Color(150, 240, 255);
        Vec3 sunAt = c.add(0, 6, -90);
        int schools = 5;
        float[] r = new float[schools], y = new float[schools], ph = new float[schools];
        for (int i = 0; i < schools; i++) {
            r[i] = 8 + RR.nextFloat() * 10;
            y[i] = 7 + RR.nextFloat() * 8;
            ph[i] = RR.nextFloat() * Mth.TWO_PI;
        }
        Orbs.add((ps, cam, pt, time) -> {
            if (!DomainScene.showing(type)) return false;
            Orbs.disc(ps, cam, c.add(0, -0.6, 0), new Vec3(0, 1, 0), 24, 140, sea, 0.55f, false);   // the sea beyond the sand
            for (int k = 0; k < 4; k++) {   // swells rolling in
                float f = ((time * 0.08f + k * 0.25f) % 1f);
                Orbs.ring(ps, cam, c.add(0, -0.5, 0), new Vec3(0, 1, 0), 120 - f * 92, 0.25f, foam, 0.25f * Mth.sin(f * Mth.PI), 0, 0);
            }
            Orbs.sphere(ps, cam, sunAt, 14, sun, 0.5f, Orbs.CLOUD, time * 0.01f, 0);
            Orbs.sphere(ps, cam, sunAt, 24, sun, 0.12f, Orbs.WHITE, 0, 0);
            Orbs.tube(ps, cam, sunAt.add(0, -6, 0), c.add(0, -0.4, -26), 9, 2, sun, 0.1f, true, Orbs.CLOUD, time * 0.05f);   // its glitter path
            for (int i = 0; i < schools; i++)   // fish wheeling overhead, each school a loose ring of streaks
                for (int j = 0; j < 9; j++) {
                    double a = ph[i] + time * (0.5 + i * 0.07) * (i % 2 == 0 ? 1 : -1) + j * 0.22;
                    double rr = r[i] + Math.sin(j * 1.7 + time) * 0.8;
                    Vec3 head = c.add(Math.cos(a) * rr, y[i] + Math.sin(j * 2.3 + time * 2) * 0.6, Math.sin(a) * rr);
                    Vec3 tail = c.add(Math.cos(a - 0.08 * (i % 2 == 0 ? 1 : -1)) * rr, head.y - c.y, Math.sin(a - 0.08 * (i % 2 == 0 ? 1 : -1)) * rr);
                    Orbs.tube(ps, cam, tail, head, 0.0f, 0.16f, fish, 0.7f, true, Orbs.WHITE, 0);
                }
            return true;
        });
    }

    /** Trunks like towers all round, a roof of leaves lit gold from above, and shafts of light falling through it. */
    static void canopy(int type, Vec3 c) {
        Color bark = new Color(60, 44, 30), leaf = new Color(110, 170, 60), light = new Color(240, 250, 170);
        int trunks = 10, shafts = 7;
        Vec3[] tAt = new Vec3[trunks];
        float[] tR = new float[trunks];
        for (int i = 0; i < trunks; i++) {
            double a = i * Mth.TWO_PI / trunks + RR.nextDouble() * 0.3;
            tAt[i] = c.add(Math.cos(a) * (32 + RR.nextDouble() * 10), -2, Math.sin(a) * (32 + RR.nextDouble() * 10));
            tR[i] = 3 + RR.nextFloat() * 3;
        }
        Vec3[] sAt = new Vec3[shafts];
        for (int i = 0; i < shafts; i++) sAt[i] = c.add(RR.nextGaussian() * 9, 0, RR.nextGaussian() * 9);
        Orbs.add((ps, cam, pt, time) -> {
            if (!DomainScene.showing(type)) return false;
            for (int i = 0; i < trunks; i++) {
                Orbs.tube(ps, cam, tAt[i], tAt[i].add(0, 46, 0), tR[i], tR[i] * 0.7f, bark, 1f, false, Orbs.CLOUD, 0);
                Orbs.sphere(ps, cam, tAt[i].add(0, 40, 0), tR[i] * 4, leaf, 0.35f, Orbs.CLOUD, time * 0.01f + i, 0);
            }
            Orbs.disc(ps, cam, c.add(0, 30, 0), new Vec3(0, 1, 0), 0, 80, leaf, 0.45f, false);   // the roof
            for (int i = 0; i < shafts; i++) {
                float flick = 0.08f + 0.04f * Mth.sin(time * 0.6f + i);
                Orbs.tube(ps, cam, sAt[i].add(3, 30, -2), sAt[i].add(0, -0.9, 0), 1.6f, 2.4f, light, flick, true, Orbs.CLOUD, time * 0.03f);
                Orbs.disc(ps, cam, sAt[i].add(0, -0.92, 0), new Vec3(0, 1, 0), 0, 2.4f, light, flick * 1.5f, true);
            }
            return true;
        });
    }

    /** A red dusk over a pit ringed with great curved teeth, and a slow pulse in the dark like breathing. */
    static void pit(int type, Vec3 c) {
        Color bone = new Color(226, 214, 186), red = new Color(170, 30, 36), ember = new Color(255, 90, 60);
        int teeth = 22;
        Orbs.add((ps, cam, pt, time) -> {
            if (!DomainScene.showing(type)) return false;
            float breath = 0.5f + 0.5f * Mth.sin(time * 0.7f);
            Orbs.sphere(ps, cam, c.add(0, -30, 0), 70, red, 0.12f + 0.06f * breath, Orbs.CLOUD, time * 0.005f, 0);
            for (int i = 0; i < teeth; i++) {   // the ring of teeth, leaning in over the pit
                double a = i * Mth.TWO_PI / teeth;
                double rr = 30 + (i % 3) * 2;
                Vec3 base = c.add(Math.cos(a) * rr, -1, Math.sin(a) * rr);
                Vec3 tip = c.add(Math.cos(a) * (rr - 7 - breath), 14 + (i % 2) * 5, Math.sin(a) * (rr - 7 - breath));
                Orbs.tube(ps, cam, base, tip, 2.2f, 0.05f, bone, 1f, false, Orbs.CLOUD, 0);
            }
            Orbs.ring(ps, cam, c.add(0, -0.9, 0), new Vec3(0, 1, 0), 20, 0.3f, ember, 0.25f * breath, 0, 0);
            return true;
        });
    }

    /** High windows letting in a rose light, a gold ring turning above the altar, and petals that never finish falling. */
    static void chapel(int type, Vec3 c) {
        Color rose = new Color(255, 170, 210), gold = new Color(255, 220, 140), white = new Color(255, 245, 250);
        Orbs.add((ps, cam, pt, time) -> {
            if (!DomainScene.showing(type)) return false;
            for (int k = 0; k < 6; k++) {   // light through the windows
                double a = k * Mth.TWO_PI / 6 + 0.3;
                Vec3 win = c.add(Math.cos(a) * 20, 16, Math.sin(a) * 20);
                Orbs.tube(ps, cam, win, c.add(Math.cos(a) * 6, -0.9, Math.sin(a) * 6), 1.2f, 3f, rose, 0.08f, true, Orbs.CLOUD, time * 0.02f);
                Orbs.disc(ps, cam, win, new Vec3(Math.cos(a), 0, Math.sin(a)), 0, 2.2f, white, 0.4f, true);
            }
            Orbs.ring(ps, cam, c.add(0, 9, 0), new Vec3(0.1, 1, 0.05).normalize(), 5, 0.18f, gold, 0.7f, time * 0.3f, 0);
            Orbs.ring(ps, cam, c.add(0, 9, 0), new Vec3(0.1, 1, 0.05).normalize(), 5.6f, 0.06f, gold, 0.35f, -time * 0.2f, 0);
            Orbs.sphere(ps, cam, c.add(0, 9, 0), 2.5f, rose, 0.15f, Orbs.CLOUD, time * 0.02f, 0);
            return true;
        });
    }

    // ---------------------------------------------------------------- the air, every tick while inside

    static void tick(ClientLevel level, Player me, DomainType t) {
        Vec3 p = me.position();
        switch (t) {
            case HORIZON_OF_THE_CAPTIVATING_SKANDHA -> {
                for (int i = 0; i < 2; i++)
                    glow(new Color(200, 250, 255), new Color(80, 180, 210), (float) rand(0.05, 0.12), 0f, 60, 0.7f).setMotion(rand(-0.01, 0.01), rand(0.01, 0.03), rand(-0.01, 0.01))
                            .spawn(level, p.x + rand(-14, 14), p.y + rand(0, 3), p.z + rand(-14, 14));
            }
            case CANOPY_OF_TEN_THOUSAND_ROOTS -> {
                for (int i = 0; i < 2; i++)
                    solid(new Color(170, 200, 80), new Color(120, 90, 40), 0.08f, 0.06f, 120, 0.9f).setMotion(rand(-0.02, 0.02), -rand(0.02, 0.04), rand(-0.02, 0.02))
                            .spawn(level, p.x + rand(-14, 14), p.y + rand(6, 14), p.z + rand(-14, 14));
                if (RR.nextFloat() < 0.3f)
                    glow(new Color(250, 255, 190), new Color(150, 200, 80), 0.1f, 0f, 70, 0.6f).setMotion(0, 0.01, 0).spawn(level, p.x + rand(-10, 10), p.y + rand(0, 4), p.z + rand(-10, 10));
            }
            case MAW_OF_THE_CHARNEL_PIT -> {
                for (int i = 0; i < 3; i++)
                    dark(0.15f, 0.1f, 80, 0.7f).setMotion(rand(-0.01, 0.01), -rand(0.02, 0.05), rand(-0.01, 0.01)).spawn(level, p.x + rand(-14, 14), p.y + rand(5, 12), p.z + rand(-14, 14));
                if (RR.nextFloat() < 0.4f)
                    glow(new Color(255, 110, 70), new Color(120, 20, 20), 0.08f, 0f, 50, 0.9f).setMotion(0, rand(0.02, 0.06), 0).spawn(level, p.x + rand(-14, 14), p.y + 0.1, p.z + rand(-14, 14));
            }
            case CHAPEL_OF_THE_UNBROKEN_PROMISE -> {
                for (int i = 0; i < 2; i++)
                    solid(new Color(255, 190, 220), new Color(255, 230, 240), 0.08f, 0.05f, 140, 0.95f).setMotion(rand(-0.02, 0.02), -rand(0.01, 0.03), rand(-0.02, 0.02))
                            .spawn(level, p.x + rand(-14, 14), p.y + rand(5, 12), p.z + rand(-14, 14));
            }
            default -> {}
        }
    }

    // ---------------------------------------------------------------- the sure-hits

    static void handle(ClientLevel level, FxType type, Vec3 pos, Vec3 dir, float param, Entity e) {
        if (e == null) return;
        switch (type) {
            case DOMAIN_SWARM -> swarm(level, e);
            case DOMAIN_ROOTS -> roots(level, e, (int) param);
            case DOMAIN_MAW -> maw(level, e);
            case DOMAIN_EMBRACE -> embrace(level, e);
            default -> {}
        }
    }

    /** Fish streak in from every side and through the body, then a burst of spray. */
    static void swarm(ClientLevel level, Entity e) {
        Vec3 mid = e.position().add(0, e.getBbHeight() * 0.55, 0);
        Color fish = new Color(160, 245, 255), deep = new Color(40, 140, 190);
        for (int i = 0; i < 18; i++) {
            Vec3 d = randDir();
            Vec3 from = mid.add(d.scale(rand(3.5, 5.5)));
            spark(fish, deep, 1.4f, 0.12f, 9).setMotion(mid.subtract(from).scale(0.13)).spawn(level, from.x, from.y, from.z);
        }
        for (int i = 0; i < 12; i++)
            glow(new Color(230, 255, 255), new Color(100, 200, 230), (float) rand(0.1, 0.25), 0f, 16, 0.9f).setMotion(randDir().scale(0.15))
                    .spawn(level, mid.x, mid.y, mid.z);
    }

    /** Roots tear up out of the floor around the victim and close over them. */
    static void roots(ClientLevel level, Entity e, int ticks) {
        Vec3 feet = e.position();
        Color bark = new Color(92, 66, 40), moss = new Color(120, 170, 70);
        int n = 6;
        double[] ang = new double[n];
        for (int i = 0; i < n; i++) ang[i] = i * Mth.TWO_PI / n + RR.nextDouble() * 0.4;
        float[] start = {-1};
        float hold = Math.max(0.6f, ticks / 20f);
        Orbs.add((ps, cam, pt, time) -> {
            if (start[0] < 0) start[0] = time;
            float age = time - start[0];
            if (age > hold + 0.4f || !e.isAlive()) return false;
            float grow = Math.min(1, age / 0.18f), fade = age > hold ? 1 - (age - hold) / 0.4f : 1;
            Vec3 at = e.getPosition(pt);
            for (int i = 0; i < n; i++) {
                Vec3 base = at.add(Math.cos(ang[i]) * 1.4, -0.3, Math.sin(ang[i]) * 1.4);
                Vec3 knee = at.add(Math.cos(ang[i]) * 1.0, 0.7 * grow, Math.sin(ang[i]) * 1.0);
                Vec3 tip = at.add(Math.cos(ang[i] + 0.9) * 0.45, (0.4 + 0.9 * (i % 3) / 2.0) * e.getBbHeight() * grow, Math.sin(ang[i] + 0.9) * 0.45);
                Orbs.tube(ps, cam, base, knee, 0.22f, 0.16f, bark, fade, false, Orbs.CLOUD, 0);
                Orbs.tube(ps, cam, knee, tip, 0.16f, 0.03f, bark, fade, false, Orbs.CLOUD, 0);
            }
            return true;
        });
        for (int i = 0; i < 14; i++)
            solid(bark, moss, 0.12f, 0.06f, 20, 1f).setGravity(0.6f).setMotion(rand(-0.15, 0.15), rand(0.15, 0.35), rand(-0.15, 0.15))
                    .spawn(level, feet.x + rand(-1, 1), feet.y + 0.1, feet.z + rand(-1, 1));
    }

    /** A ring of teeth rises round the victim's feet and snaps shut. */
    static void maw(ClientLevel level, Entity e) {
        Color bone = new Color(232, 220, 196), gum = new Color(120, 20, 30);
        int n = 10;
        float[] start = {-1};
        Vec3 at = e.position();
        Orbs.add((ps, cam, pt, time) -> {
            if (start[0] < 0) start[0] = time;
            float age = time - start[0];
            if (age > 0.7f) return false;
            float open = age < 0.22f ? age / 0.22f : 1, shut = age < 0.22f ? 0 : Math.min(1, (age - 0.22f) / 0.08f);
            float fade = age > 0.45f ? 1 - (age - 0.45f) / 0.25f : 1;
            Orbs.disc(ps, cam, at.add(0, 0.03, 0), new Vec3(0, 1, 0), 0, 1.9f, gum, 0.8f * fade, false);
            for (int i = 0; i < n; i++) {
                double a = i * Mth.TWO_PI / n;
                Vec3 base = at.add(Math.cos(a) * 1.8, 0, Math.sin(a) * 1.8);
                double lean = 1.8 - 1.5 * shut;
                Vec3 tip = at.add(Math.cos(a) * lean * 0.6, (1.6 + (i % 2) * 0.5) * open, Math.sin(a) * lean * 0.6);
                Orbs.tube(ps, cam, base, tip, 0.28f, 0.02f, bone, fade, false, Orbs.CLOUD, 0);
            }
            return true;
        });
        for (int i = 0; i < 16; i++)
            solid(new Color(150, 20, 30), new Color(80, 10, 14), 0.1f, 0.06f, 18, 1f).setGravity(0.8f).setMotion(rand(-0.15, 0.15), rand(0.1, 0.3), rand(-0.15, 0.15))
                    .spawn(level, at.x, at.y + 0.6, at.z);
    }

    /** Long pale arms come round the victim from behind and close. */
    static void embrace(ClientLevel level, Entity e) {
        Color skin = new Color(255, 225, 238), rose = new Color(255, 140, 190);
        float[] start = {-1};
        float yaw0 = RR.nextFloat() * Mth.TWO_PI;
        Orbs.add((ps, cam, pt, time) -> {
            if (start[0] < 0) start[0] = time;
            float age = time - start[0];
            if (age > 0.9f || !e.isAlive()) return false;
            float close = Math.min(1, age / 0.3f), fade = age > 0.6f ? 1 - (age - 0.6f) / 0.3f : 1;
            Vec3 at = e.getPosition(pt);
            for (int k = 0; k < 2; k++) {   // two arms, at chest and at waist
                double h = e.getBbHeight() * (k == 0 ? 0.7 : 0.4);
                double sweep = (1 - close) * 1.4 + 0.2;
                Vec3 prev = null;
                for (int s = 0; s <= 8; s++) {
                    double a = yaw0 + k * 0.6 + (s / 8.0) * (Mth.TWO_PI - sweep);
                    double r = 0.75 + (1 - close) * 0.8 + (s == 8 ? -0.1 : 0);
                    Vec3 q = at.add(Math.cos(a) * r, h + Math.sin(s * 0.7) * 0.05, Math.sin(a) * r);
                    if (prev != null) Orbs.tube(ps, cam, prev, q, 0.11f, 0.11f, skin, 0.85f * fade, false, Orbs.CLOUD, 0);
                    prev = q;
                }
            }
            Orbs.sphere(ps, cam, at.add(0, e.getBbHeight() * 0.55, 0), 1.2f, rose, 0.25f * fade, Orbs.CLOUD, time, 0);
            return true;
        });
        Vec3 mid = e.position().add(0, e.getBbHeight() * 0.55, 0);
        for (int i = 0; i < 10; i++)
            glow(rose, new Color(255, 220, 235), (float) rand(0.1, 0.2), 0f, 20, 0.8f).setMotion(randDir().scale(0.06)).spawn(level, mid.x, mid.y, mid.z);
    }

    private CurseDomainScene() {}
}
