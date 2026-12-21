package com.jacob.jjk.client.fx;

import com.jacob.jjk.client.ClientDomain;
import com.jacob.jjk.domain.DomainArena;
import com.jacob.jjk.domain.DomainType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.awt.Color;
import java.util.Random;

import static com.jacob.jjk.client.fx.ClientFx.*;

/** What you see inside each domain beyond its blocks: the sky, the far scenery, and what drifts through the air. */
public final class DomainScene {
    static final Random RR = new Random();

    /** The centre of the arena the player is in (arenas sit on a 256-block grid per domain type). */
    public static Vec3 center(DomainType t, Vec3 near) {
        double base = t.ordinal() * 4096;
        int slot = Math.max(0, (int) Math.round((near.x - base) / 256));
        return DomainArena.spawn(t, slot);
    }

    static boolean showing(int type) {
        var mc = Minecraft.getInstance();
        return mc.level != null && mc.level.dimension() == com.jacob.jjk.domain.Domains.DIM && ClientDomain.type == type;
    }

    public static void start(int type) {
        DomainType t = DomainType.byId(type);
        if (t == null) return;
        Player me = Minecraft.getInstance().player;
        if (me == null) return;
        Vec3 c = center(t, me.position());
        switch (t) {
            case INFINITE_VOID -> voidSky(type, c);
            case COFFIN_OF_THE_IRON_MOUNTAIN -> volcanoes(type, c);
            case CHIMERA_SHADOW_GARDEN -> shadowPool(type, c);
            case SELF_EMBODIMENT_OF_PERFECTION -> flesh(type, c);
            case TIME_CELL_MOON_PALACE -> moon(type, c);
            case IDLE_DEATH_GAMBLE -> hall(type, c);
            default -> CurseDomainScene.start(type, t, c);
        }
    }

    /**
     * Endless space: nebulae glowing far off in every direction, great rings turning at every angle, a grid of light
     * where a floor should be, and streams of information pouring in toward the middle from all sides.
     */
    static void voidSky(int type, Vec3 c) {
        Color pale = new Color(190, 215, 255), deep = new Color(80, 110, 220), white = new Color(245, 248, 255);
        Color[] neb = {new Color(70, 90, 230), new Color(140, 70, 220), new Color(40, 170, 210), new Color(200, 120, 255)};
        int nn = 9;
        Vec3[] nAt = new Vec3[nn];
        float[] nR = new float[nn];
        for (int i = 0; i < nn; i++) {
            Vec3 d = new Vec3(RR.nextGaussian(), RR.nextGaussian() * 0.6 + 0.2, RR.nextGaussian()).normalize();
            nAt[i] = c.add(d.scale(55 + RR.nextDouble() * 25));
            nR[i] = 12 + RR.nextFloat() * 14;
        }
        Vec3[] axes = new Vec3[6];
        for (int i = 0; i < axes.length; i++) axes[i] = new Vec3(RR.nextGaussian(), RR.nextGaussian(), RR.nextGaussian()).normalize();
        int ns = 14;
        Vec3[] sDir = new Vec3[ns];
        float[] sPh = new float[ns];
        for (int i = 0; i < ns; i++) {
            sDir[i] = new Vec3(RR.nextGaussian(), RR.nextGaussian() * 0.5, RR.nextGaussian()).normalize();
            sPh[i] = RR.nextFloat();
        }
        Vec3 floor = c.add(0, -0.95, 0);
        Orbs.add((ps, cam, pt, time) -> {
            if (!showing(type)) return false;
            for (int i = 0; i < nn; i++) {
                Orbs.sphere(ps, cam, nAt[i], nR[i], neb[i % neb.length], 0.16f, Orbs.CLOUD, time * 0.01f + i, time * 0.007f);
                Orbs.sphere(ps, cam, nAt[i], nR[i] * 0.45f, white, 0.12f, Orbs.CLOUD, -time * 0.02f, i);
            }
            for (int i = 0; i < axes.length; i++)
                Orbs.ring(ps, cam, c.add(0, 4, 0), axes[i], 30 + i * 4, 0.12f, i % 2 == 0 ? pale : deep, 0.22f, time * (0.05f + i * 0.02f), 0);
            // the floor that isn't there: rings and spokes of light
            for (int k = 1; k <= 7; k++) Orbs.ring(ps, cam, floor, new Vec3(0, 1, 0), k * 3f, 0.025f, pale, 0.28f - k * 0.025f, 0, 0);
            for (int k = 0; k < 12; k++) {
                double ang = k * Mth.TWO_PI / 12;
                Orbs.tube(ps, cam, floor, floor.add(Math.cos(ang) * 21, 0, Math.sin(ang) * 21), 0.02f, 0.01f, pale, 0.25f, true, Orbs.WHITE, 0);
            }
            float pulse = (time * 0.5f) % 1f;
            Orbs.ring(ps, cam, floor, new Vec3(0, 1, 0), 1 + pulse * 21, 0.05f, white, (1 - pulse) * 0.5f, 0, 0);
            // information streaming in
            for (int i = 0; i < ns; i++) {
                float ph = (time * 0.35f + sPh[i]) % 1f;
                Vec3 head = c.add(0, 1.5, 0).add(sDir[i].scale(48 * (1 - ph)));
                Vec3 tail = head.add(sDir[i].scale(9));
                Orbs.tube(ps, cam, head, tail, 0.07f, 0.0f, white, 0.8f * Mth.sin(ph * Mth.PI), true, Orbs.WHITE, 0);
            }
            return true;
        });
    }

    /** Where the far volcanoes stand (for the lava bombs they throw), while inside. */
    static Vec3[] volcanoTops = new Vec3[0];

    /** Volcanoes standing round the crater in the haze, smoking, spitting fountains and lobbing lava at the arena. */
    static void volcanoes(int type, Vec3 c) {
        int count = 5;
        Vector3f[][][] grids = new Vector3f[count][][];
        Vec3[] at = new Vec3[count];
        float[] hs = new float[count];
        float[][] heat = new float[count][];
        volcanoTops = new Vec3[count];
        for (int k = 0; k < count; k++) {
            double a = k * Mth.TWO_PI / count + RR.nextDouble() * 0.5;
            double d = 40 + RR.nextDouble() * 12;
            at[k] = c.add(Math.cos(a) * d, -2, Math.sin(a) * d);
            float R = 9 + RR.nextFloat() * 6, H = R * (1.0f + RR.nextFloat() * 0.5f);
            hs[k] = H;
            volcanoTops[k] = at[k].add(0, H * 0.92, 0);
            float[][] prof = {{0f, 1f}, {0.3f, 0.66f}, {0.6f, 0.42f}, {0.85f, 0.3f}, {1f, 0.24f}, {0.9f, 0.16f}};
            Vector3f[][] g = new Vector3f[prof.length][20];
            for (int i = 0; i < 20; i++) {
                double th = Mth.TWO_PI * i / 20;
                for (int j = 0; j < prof.length; j++) {
                    float jag = 1 + (RR.nextFloat() - 0.5f) * 0.25f;
                    g[j][i] = new Vector3f((float) Math.cos(th) * prof[j][1] * R * jag, prof[j][0] * H + (j == 4 ? (RR.nextFloat() - 0.5f) * 1.5f : 0), (float) Math.sin(th) * prof[j][1] * R * jag);
                }
            }
            grids[k] = g;
            heat[k] = new float[]{0, 0, 0, 0.1f, 0.5f, 1f};
        }
        Color rock = new Color(48, 36, 32), hot = new Color(255, 120, 30), lava = new Color(255, 200, 110);
        Orbs.add((ps, cam, pt, time) -> {
            if (!showing(type)) return false;
            for (int k = 0; k < count; k++) {
                Orbs.mesh(ps, cam, at[k], grids[k], rock, hot, heat[k], 1f);
                for (int i = 0; i < 20; i += 5) {   // lava running down the flanks
                    Vector3f p0 = grids[k][4][i], p1 = grids[k][2][i], p2 = grids[k][0][i];
                    Vec3 q0 = at[k].add(p0.x * 1.02, p0.y, p0.z * 1.02), q1 = at[k].add(p1.x * 1.02, p1.y, p1.z * 1.02), q2 = at[k].add(p2.x * 1.02, p2.y, p2.z * 1.02);
                    Orbs.tube(ps, cam, q0, q1, 0.5f, 0.7f, lava, 0.8f, true, Orbs.CLOUD, -time * 0.5f);
                    Orbs.tube(ps, cam, q1, q2, 0.7f, 1.0f, hot, 0.6f, true, Orbs.CLOUD, -time * 0.5f);
                }
                Vec3 top = at[k].add(0, hs[k] * 0.92, 0);
                float pulse = 0.5f + 0.5f * Mth.sin(time * 1.5f + k);
                Orbs.sphere(ps, cam, top, 2.5f + pulse, hot, 0.25f + 0.2f * pulse, Orbs.CLOUD, time, -time);
                float jet = (time * 0.4f + k * 0.37f) % 1f;   // now and then each one throws up a fountain
                if (jet < 0.35f) {
                    float j = jet / 0.35f, f = 1 - j;
                    Orbs.tube(ps, cam, top, top.add(0, 18 * Ease.outCubic(j), 0), 1.6f * f, 2.6f * f, hot, 0.8f * f, true, Orbs.SWIRL, -time * 5);
                    Orbs.tube(ps, cam, top, top.add(0, 12 * Ease.outCubic(j), 0), 0.8f * f, 0.5f * f, lava, f, true, Orbs.CLOUD, -time * 6);
                }
            }
            return true;
        });
    }

    /**
     * The floor is a pool of shadow with ripples spreading across it. Out past its edge, tall dark shapes stand in the
     * pool, swaying, with eyes that glow; and a violet aurora hangs overhead.
     */
    static void shadowPool(int type, Vec3 c) {
        Color ink = new Color(10, 4, 18), glint = new Color(140, 90, 230), eye = new Color(200, 150, 255);
        int nw = 7;
        double[] wa = new double[nw];
        float[] wh = new float[nw], wd = new float[nw];
        for (int i = 0; i < nw; i++) {
            wa[i] = i * Mth.TWO_PI / nw + RR.nextDouble() * 0.4;
            wh[i] = 9 + RR.nextFloat() * 8;
            wd[i] = 27 + RR.nextFloat() * 6;
        }
        Orbs.add((ps, cam, pt, time) -> {
            if (!showing(type)) return false;
            Orbs.disc(ps, cam, c.add(0, 0.03, 0), new Vec3(0, 1, 0), 0, 40, ink, 0.6f, false);
            for (int i = 0; i < 4; i++) {
                float ph = (time * 0.35f + i * 0.25f) % 1f;
                Orbs.ring(ps, cam, c.add(0, 0.06, 0), new Vec3(0, 1, 0), 2 + ph * 30, 0.06f, glint, (1 - ph) * 0.35f, 0, 0);
            }
            for (int i = 0; i < nw; i++) {   // the watchers in the dark
                double ang = wa[i] + Math.sin(time * 0.2 + i) * 0.02;
                Vec3 base = c.add(Math.cos(ang) * wd[i], -1, Math.sin(ang) * wd[i]);
                float sway = (float) Math.sin(time * 0.6 + i * 1.7) * 0.8f;
                Vec3 mid = base.add(sway * 0.3, wh[i] * 0.55, 0), top = base.add(sway, wh[i], sway * 0.5);
                Orbs.tube(ps, cam, base, mid, 2.2f, 1.5f, ink, 0.95f, false, Orbs.CLOUD, time * 0.2f);
                Orbs.tube(ps, cam, mid, top, 1.5f, 0.4f, ink, 0.95f, false, Orbs.CLOUD, time * 0.2f);
                Vec3 face = top.add(0, -1.2, 0).add(c.subtract(top).multiply(1, 0, 1).normalize().scale(0.9));
                Vec3 side = new Vec3(-(c.z - top.z), 0, c.x - top.x).normalize().scale(0.35);
                float blink = ((time * 0.7f + i * 0.37f) % 1f) < 0.04f ? 0 : 1;
                Orbs.sphere(ps, cam, face.add(side), 0.13f, eye, 0.95f * blink, Orbs.WHITE, 0, 0);
                Orbs.sphere(ps, cam, face.subtract(side), 0.13f, eye, 0.95f * blink, Orbs.WHITE, 0, 0);
                Orbs.sphere(ps, cam, face, 0.8f, glint, 0.12f * blink, Orbs.CLOUD, 0, 0);
            }
            Orbs.shell(ps, cam, c, 38, 0.6f, 1.25f, glint, 0.14f, true, Orbs.SWIRL, 3, 1, time * 0.01f, time * 0.03f);   // the aurora
            return true;
        });
    }

    /**
     * Inside a body: a membrane of a sky veined in red, breathing with a heartbeat, and threads of soul-light running up
     * from everyone the caster can reach.
     */
    static void flesh(int type, Vec3 c) {
        Color skin = new Color(150, 36, 46), vein = new Color(255, 80, 90), soul = new Color(150, 235, 225);
        var tex = Orbs.DOMAIN_TEX[3];
        Orbs.add((ps, cam, pt, time) -> {
            if (!showing(type)) return false;
            float beat = (float) Math.pow(Math.max(0, Mth.sin(time * 2.4f)), 8);
            float r = 27 + beat * 0.8f;
            Orbs.shell(ps, cam, c.add(0, -4, 0), r, 0.25f, Mth.HALF_PI, skin, 0.9f, false, tex, 5, 2, 0, 0);
            Orbs.shell(ps, cam, c.add(0, -4, 0), r - 0.3f, 0.25f, Mth.HALF_PI, vein, 0.25f + 0.5f * beat, true, tex, 5, 2, 0, 0);
            var mc = Minecraft.getInstance();
            if (mc.level != null) for (Player pl : mc.level.players()) {
                if (pl.getGameProfile().getName().equals(ClientDomain.owner) || pl.position().distanceTo(c) > 30) continue;
                if (firstPersonSelf(pl)) continue;   // your own threads would start right on the camera
                Vec3 chest = pl.getPosition(pt).add(0, pl.getBbHeight() * 0.6, 0);
                for (int k = 0; k < 3; k++) {   // strings on the soul
                    double ang = k * Mth.TWO_PI / 3 + time * 0.2;
                    Vec3 top = chest.add(Math.cos(ang) * 5, 14, Math.sin(ang) * 5);
                    Vec3 mid = chest.add(Math.cos(ang) * 2 + Math.sin(time + k) * 0.5, 6, Math.sin(ang) * 2);
                    Orbs.tube(ps, cam, chest, mid, 0.03f, 0.03f, soul, 0.45f + 0.3f * beat, true, Orbs.WHITE, 0);
                    Orbs.tube(ps, cam, mid, top, 0.03f, 0.02f, soul, 0.3f, true, Orbs.WHITE, 0);
                }
            }
            return true;
        });
    }

    /** A vast moon hanging low over the palace, its light falling in a shaft across the floor, and frames of film wheeling slowly round the hall. */
    static void moon(int type, Vec3 c) {
        Vec3 at = c.add(-38, 34, -52);
        Color face = new Color(236, 240, 255), glow = new Color(150, 175, 255), film = new Color(230, 238, 255);
        int nf = 12;
        float[] fr = new float[nf], fy = new float[nf], fa = new float[nf];
        for (int i = 0; i < nf; i++) {
            fr[i] = 13 + RR.nextFloat() * 6;
            fy[i] = 3 + RR.nextFloat() * 8;
            fa[i] = RR.nextFloat() * Mth.TWO_PI;
        }
        Orbs.add((ps, cam, pt, time) -> {
            if (!showing(type)) return false;
            Orbs.darkSphere(ps, cam, at, 15, face, 1f, Orbs.CLOUD, 0.02f, 0);
            Orbs.sphere(ps, cam, at, 17, glow, 0.25f, Orbs.CLOUD, time * 0.01f, 0);
            Orbs.sphere(ps, cam, at, 22, glow, 0.08f, Orbs.WHITE, 0, 0);
            Orbs.tube(ps, cam, at, c.add(0, -0.9, 0), 9, 5, glow, 0.07f, true, Orbs.CLOUD, time * 0.02f);   // moonlight on the floor
            Orbs.disc(ps, cam, c.add(0, 0.02, 0), new Vec3(0, 1, 0), 0, 6, face, 0.12f, true);
            for (int i = 0; i < nf; i++) {
                double ang = fa[i] + time * 0.06 * (i % 2 == 0 ? 1 : -1);
                Vec3 out = new Vec3(Math.cos(ang), 0, Math.sin(ang));
                float flick = ((time * 3 + i * 0.7f) % 1f) < 0.08f ? 0.3f : 1f;
                DomainFx.frame(ps, cam, c.add(out.scale(fr[i])).add(0, fy[i] + Math.sin(time * 0.5 + i) * 0.4, 0), new Vec3(-out.z, 0, out.x), 1.6f, 1.15f, film, 0.55f * flick);
            }
            return true;
        });
    }

    /**
     * The gambling hall, overhead: a great slot machine set into the north wall, three real reel drums turning in a
     * gold frame ringed with chasing bulbs, playing cards and chips drifting through the air, and spotlights sweeping
     * the floor. The whole room answers the machine: a reach turns every light that colour and swings them onto the
     * stage; a jackpot strobes gold.
     */
    static void hall(int type, Vec3 c) {
        Color[] neon = DomainFx.NEON;
        Color gold = new Color(255, 205, 70), dark = new Color(12, 6, 20), cream = new Color(255, 250, 238);
        Color[] reach = {new Color(92, 255, 176), new Color(255, 64, 96), new Color(255, 208, 64), new Color(255, 128, 255)};
        Vec3 frame = c.add(0, 9.5, -19);   // the machine's face, centred over the north wall
        int nCards = 14, nChips = 12;
        float[] cr = new float[nCards], cy = new float[nCards], ca = new float[nCards], cs = new float[nCards];
        for (int i = 0; i < nCards; i++) {
            cr[i] = 8 + RR.nextFloat() * 8;
            cy[i] = 6 + RR.nextFloat() * 8;
            ca[i] = RR.nextFloat() * Mth.TWO_PI;
            cs[i] = (RR.nextBoolean() ? 1 : -1) * (0.05f + RR.nextFloat() * 0.08f);
        }
        float[] hr = new float[nChips], hy = new float[nChips], ha = new float[nChips];
        for (int i = 0; i < nChips; i++) {
            hr[i] = 6 + RR.nextFloat() * 10;
            hy[i] = 4 + RR.nextFloat() * 9;
            ha[i] = RR.nextFloat() * Mth.TWO_PI;
        }
        Orbs.add((ps, cam, pt, time) -> {
            if (!showing(type)) return false;
            int mood = com.jacob.jjk.client.GambleClient.mood();
            boolean strobe = mood == 4 && ((int) (time * 10) % 2 == 0);
            Color moodCol = mood == 4 ? gold : mood >= 0 ? reach[mood] : null;

            // ---- the machine: backing, gold frame, three drums, the pay line, chasing bulbs
            float fw = 7.4f, fh = 3.6f;
            Vec3 bl = frame.add(-fw, -fh, -1.4), br = frame.add(fw, -fh, -1.4), tr = frame.add(fw, fh + 1.6, -1.4), tl = frame.add(-fw, fh + 1.6, -1.4);
            Orbs.panel(ps, cam, bl, br, tr, tl, dark, 1f, false, Orbs.WHITE);
            Vec3[] corners = {frame.add(-fw, -fh, -0.2), frame.add(fw, -fh, -0.2), frame.add(fw, fh, -0.2), frame.add(-fw, fh, -0.2)};
            for (int k = 0; k < 4; k++) Orbs.tube(ps, cam, corners[k], corners[(k + 1) % 4], 0.22f, 0.22f, strobe ? cream : gold, 1f, false, Orbs.WHITE, 0);
            for (int k = 0; k < 3; k++) {
                Vec3 at = frame.add((k - 1) * 4.6, 0, 0);
                float pos = com.jacob.jjk.client.GambleClient.drumPos(k);
                float around = (pos + 0.5f) / 7f - 0.25f;
                Orbs.drum(ps, cam, at, new Vec3(1, 0, 0), 3.0f, 3.6f, Color.WHITE, 1f, false, Orbs.REEL, around);
                for (int sgn = -1; sgn <= 1; sgn += 2) {   // the drum's rims, gold, and its hub
                    Orbs.disc(ps, cam, at.add(sgn * 1.82, 0, 0), new Vec3(1, 0, 0), 0, 3.08f, dark, 1f, false);
                    Orbs.ring(ps, cam, at.add(sgn * 1.85, 0, 0), new Vec3(1, 0, 0), 3.05f, 0.1f, gold, 1f, 0, 0);
                }
                if (mood >= 0) Orbs.sphere(ps, cam, at.add(0, 0, 2.6), 2.2f, moodCol, (mood == 4 ? 0.25f : 0.14f) + 0.1f * Mth.sin(time * 9), Orbs.CLOUD, time, 0);
            }
            Orbs.tube(ps, cam, frame.add(-fw + 0.3, 0, 3.1), frame.add(fw - 0.3, 0, 3.1), 0.05f, 0.05f, new Color(255, 40, 60), 0.9f, true, Orbs.WHITE, 0);   // the pay line
            int bulbs = 44;
            for (int k = 0; k < bulbs; k++) {   // bulbs chasing round the frame
                float f = k / (float) bulbs, per = 2 * (2 * fw + 2 * fh);
                float d = f * per;
                Vec3 p = d < 2 * fw ? corners[0].add(d, 0, 0.2) : d < 2 * fw + 2 * fh ? corners[1].add(0, d - 2 * fw, 0.2)
                        : d < 4 * fw + 2 * fh ? corners[2].add(-(d - 2 * fw - 2 * fh), 0, 0.2) : corners[3].add(0, -(d - 4 * fw - 2 * fh), 0.2);
                boolean on = mood == 4 ? strobe : ((int) (time * 14) + k) % 4 == 0;
                Orbs.sphere(ps, cam, p, on ? 0.26f : 0.16f, moodCol != null ? moodCol : neon[k % 4], on ? 1f : 0.35f, Orbs.WHITE, 0, 0);
            }
            for (int k = 0; k < 3; k++) {   // three lamps crowning it, the middle one biggest
                Vec3 lamp = frame.add((k - 1) * 4.6, fh + 0.9, -0.4);
                Orbs.sphere(ps, cam, lamp, k == 1 ? 0.9f : 0.6f, moodCol != null ? moodCol : neon[(k * 2 + (int) time) % 4], 0.85f, Orbs.CLOUD, time, 0);
            }

            // ---- spotlights sweeping the floor (swinging onto the stage for a reach or a jackpot)
            for (int k = 0; k < 4; k++) {
                double a = k * Mth.HALF_PI + time * 0.35;
                Vec3 top = c.add(Math.cos(a + 0.7) * 13, 19, Math.sin(a + 0.7) * 13);
                Vec3 floor = moodCol != null ? c.add(Math.cos(a) * 1.5, 0.05, Math.sin(a) * 1.5)
                        : c.add(Math.cos(a * 1.7 + k) * (6 + 5 * Math.sin(time * 0.5 + k)), 0.05, Math.sin(a * 1.3 + k * 2) * (6 + 5 * Math.cos(time * 0.4 + k)));
                Color col = moodCol != null ? moodCol : neon[k];
                float al = strobe ? 0.3f : 0.13f;
                Orbs.tube(ps, cam, top, floor, 0.25f, 2.6f, col, al, true, Orbs.CLOUD, time * 0.3f);
                Orbs.disc(ps, cam, floor, new Vec3(0, 1, 0), 0, 2.7f, col, al * 1.4f, true);
                Orbs.sphere(ps, cam, top, 0.5f, col, 0.7f, Orbs.WHITE, 0, 0);
            }

            // ---- cards and chips drifting through the air
            for (int i = 0; i < nCards; i++) {
                double a = ca[i] + time * cs[i];
                Vec3 at = c.add(Math.cos(a) * cr[i], cy[i] + Math.sin(time * 0.7 + i) * 0.6, Math.sin(a) * cr[i]);
                float spin = time * (0.6f + (i % 3) * 0.3f) + i;
                Vec3 u = new Vec3(Math.cos(spin) * 0.35, 0, Math.sin(spin) * 0.35), v = new Vec3(0, 0.52, 0).add(u.scale(0.25 * Mth.sin(time + i)));
                Orbs.panel(ps, cam, at.subtract(u).subtract(v), at.add(u).subtract(v), at.add(u).add(v), at.subtract(u).add(v), cream, 1f, false, Orbs.CARD);
            }
            for (int i = 0; i < nChips; i++) {
                double a = ha[i] - time * 0.08;
                Vec3 at = c.add(Math.cos(a) * hr[i], hy[i] + Math.sin(time * 1.1 + i * 2) * 0.5, Math.sin(a) * hr[i]);
                float t = time * 1.5f + i;
                Vec3 u = new Vec3(Math.cos(t) * 0.3, Math.sin(t) * 0.12, Math.sin(t) * 0.3), v = new Vec3(-Math.sin(t) * 0.3, 0.25, Math.cos(t) * 0.3).normalize().scale(0.3);
                Orbs.panel(ps, cam, at.subtract(u).subtract(v), at.add(u).subtract(v), at.add(u).add(v), at.subtract(u).add(v), neon[i % 4], 1f, false, Orbs.CHIP);
            }

            // ---- the chandelier's glow, and the roulette wheel turning slowly underfoot
            Orbs.sphere(ps, cam, c.add(0, 16, 0), 2.6f + 0.2f * Mth.sin(time * 2), moodCol != null ? moodCol : gold, strobe ? 0.5f : 0.22f, Orbs.CLOUD, time * 0.2f, 0);
            Orbs.ring(ps, cam, c.add(0, 0.04, 0), new Vec3(0, 1, 0), 7.6f, 0.08f, moodCol != null ? moodCol : gold, 0.7f, time * 0.4f, 0);
            for (int k = 0; k < 8; k++) {   // the ball running round the wheel's rim
                double a = -time * 2.2 - k * 0.09;
                Orbs.sphere(ps, cam, c.add(Math.cos(a) * 7.1, 0.25, Math.sin(a) * 7.1), k == 0 ? 0.22f : 0.18f - k * 0.02f, cream, k == 0 ? 1f : 0.4f / k, Orbs.WHITE, 0, 0);
            }
            return true;
        });
    }

    /** Every tick inside: what floats in the air. */
    public static void tick(ClientLevel level, Player me, DomainType t) {
        Vec3 p = me.position();
        switch (t) {
            case INFINITE_VOID -> {
                for (int i = 0; i < 6; i++) {
                    Vec3 d = randDir();
                    Vec3 at = p.add(d.scale(rand(12, 30)));
                    glow(new Color(220, 235, 255), new Color(120, 150, 255), (float) rand(0.06, 0.18), 0f, 60, 0.9f).setMotion(d.scale(-0.02)).spawn(level, at.x, at.y, at.z);
                }
                if (RR.nextFloat() < 0.4f) {   // streams of information streaking past
                    Vec3 d = randDir(), at = p.add(d.scale(rand(6, 16)));
                    spark(new Color(255, 255, 255), new Color(140, 180, 255), 2.5f, 0.03f, 10).setMotion(d.cross(new Vec3(0, 1, 0)).normalize().scale(1.2)).spawn(level, at.x, at.y, at.z);
                }
            }
            case COFFIN_OF_THE_IRON_MOUNTAIN -> {
                if (volcanoTops.length > 0 && RR.nextFloat() < 0.08f) {   // a lava bomb arcing in from a far volcano
                    Vec3 top = volcanoTops[RR.nextInt(volcanoTops.length)];
                    Vec3 to = center(DomainType.COFFIN_OF_THE_IRON_MOUNTAIN, p).add(rand(-14, 14), 0, rand(-14, 14));
                    Vec3 flat = to.subtract(top).multiply(1, 0, 1);
                    double dist = flat.length(), flight = 34;
                    Vec3 v = flat.normalize().scale(dist / flight).add(0, 0.06 * flight / 2 - (top.y - to.y) / flight, 0);
                    Debris.spray(top, v.normalize(), 1, Debris.Kind.MAGMA, (float) v.length(), 0.02f, 0.9f);
                }
                for (int i = 0; i < 4; i++) {
                    glow(new Color(255, 160, 60), new Color(120, 30, 10), (float) rand(0.06, 0.14), 0f, 50, 0.9f).setMotion(rand(-0.01, 0.01), rand(0.03, 0.08), rand(-0.01, 0.01))
                            .spawn(level, p.x + rand(-16, 16), p.y + rand(-1, 2), p.z + rand(-16, 16));
                    dark(0.12f, 0.08f, 80, 0.7f).setMotion(rand(-0.01, 0.01), -rand(0.02, 0.05), rand(-0.01, 0.01)).spawn(level, p.x + rand(-16, 16), p.y + rand(6, 14), p.z + rand(-16, 16));
                }
            }
            case CHIMERA_SHADOW_GARDEN -> {
                for (int i = 0; i < 3; i++)
                    dark((float) rand(0.3, 0.7), 0.1f, 40, 0.8f).setMotion(0, rand(0.02, 0.05), 0).spawn(level, p.x + rand(-14, 14), p.y + 0.1, p.z + rand(-14, 14));
                if (RR.nextFloat() < 0.3f)
                    glow(new Color(150, 100, 255), new Color(40, 10, 80), 0.12f, 0f, 30, 0.8f).setMotion(0, 0.02, 0).spawn(level, p.x + rand(-12, 12), p.y + 0.2, p.z + rand(-12, 12));
            }
            case SELF_EMBODIMENT_OF_PERFECTION -> {
                for (int i = 0; i < 2; i++)
                    glow(new Color(170, 240, 230), new Color(60, 120, 130), (float) rand(0.15, 0.3), 0f, 70, 0.6f).setMotion(rand(-0.01, 0.01), rand(0.01, 0.03), rand(-0.01, 0.01))
                            .spawn(level, p.x + rand(-12, 12), p.y + rand(0, 6), p.z + rand(-12, 12));
            }
            case IDLE_DEATH_GAMBLE -> {
                Vec3 c = center(t, p);
                if (com.jacob.jjk.client.GambleClient.mood() == 4) {   // the jackpot: coins pour out of the machine and rain on everything
                    for (int i = 0; i < 10; i++) star(new Color(255, 214, 64), new Color(255, 150, 30), (float) rand(0.15, 0.3), 40).setGravity(0.5f)
                            .setMotion(rand(-0.15, 0.15), rand(0.1, 0.4), rand(0.1, 0.4)).spawn(level, c.x + rand(-6, 6), c.y + 8, c.z - 17);
                    for (int i = 0; i < 6; i++) solid(DomainFx.NEON[RR.nextInt(4)], DomainFx.NEON[RR.nextInt(4)], 0.1f, 0.08f, 60, 1f).setGravity(0.4f)
                            .setMotion(rand(-0.05, 0.05), -0.05, rand(-0.05, 0.05)).spawn(level, c.x + rand(-16, 16), c.y + 15, c.z + rand(-16, 16));
                }
                if (RR.nextFloat() < 0.6f) {
                    Color col = DomainFx.NEON[RR.nextInt(4)];
                    solid(col, col, 0.08f, 0.06f, 80, 0.9f).setMotion(rand(-0.01, 0.01), -rand(0.03, 0.06), rand(-0.01, 0.01))
                            .spawn(level, p.x + rand(-14, 14), p.y + rand(6, 14), p.z + rand(-14, 14));
                }
                glow(new Color(180, 150, 220), new Color(60, 40, 90), (float) rand(0.3, 0.6), 0.2f, 90, 0.18f).setMotion(rand(-0.01, 0.01), 0.01, rand(-0.01, 0.01))
                        .spawn(level, p.x + rand(-12, 12), p.y + rand(0, 3), p.z + rand(-12, 12));
            }
            case TIME_CELL_MOON_PALACE -> {
                for (int i = 0; i < 2; i++)
                    glow(new Color(230, 236, 255), new Color(140, 160, 230), (float) rand(0.05, 0.12), 0f, 90, 0.8f).setMotion(0, -rand(0.01, 0.03), 0)
                            .spawn(level, p.x + rand(-14, 14), p.y + rand(4, 12), p.z + rand(-14, 14));
            }
            default -> CurseDomainScene.tick(level, me, t);
        }
    }

    private DomainScene() {}
}
