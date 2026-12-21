package com.jacob.jjk.client.fx;

import com.jacob.jjk.fx.FxType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.awt.Color;
import java.util.Random;

import static com.jacob.jjk.client.fx.ClientFx.*;

/** Idle Transfiguration, Projection Sorcery, Disaster Flames and Ice Formation, mostly as real 3D geometry. */
final class ElementFx {
    static final Color SOUL = new Color(110, 220, 200), SOUL_DEEP = new Color(30, 90, 100), FLESH = new Color(176, 150, 160), FLESH_DARK = new Color(90, 60, 80);
    static final Color FILM = new Color(230, 240, 255), FILM_EDGE = new Color(40, 50, 70), CYAN_F = new Color(150, 220, 255);
    static final Color MAGMA = new Color(255, 120, 30), MAGMA_HOT = new Color(255, 230, 140), ROCK = new Color(50, 34, 30), SMOKE = new Color(40, 36, 36);
    static final Color ICE = new Color(190, 230, 255), ICE_DEEP = new Color(90, 150, 220), FROST = new Color(235, 248, 255);
    static final Random RR = new Random();

    static void handle(ClientLevel level, FxType type, Vec3 pos, Vec3 dir, float param, Entity e) {
        switch (type) {
            case SOUL_TOUCH -> { if (e != null) soulTouch(level, e, dir, (int) param); }
            case SOUL_HEAL -> { if (e != null) soulHeal(level, e); }
            case BODY_REPEL -> { if (e != null) bodyRepel(level, e); }
            case RESHAPE -> reshape(level, pos, param);
            case PROJ_DASH -> { if (e != null) projDash(level, e, dir, (int) param); }
            case PROJ_TRAIL -> { if (e instanceof AbstractClientPlayer p) Ghosts.spawn(p, p.position(), p.yBodyRot, Ghosts.Pose.CURRENT, 0, 0xBFE6FF, 0.35f, 8); }
            case PROJ_MARK -> { if (e != null) projMark(e); }
            case FRAME -> { if (e != null) frame(e, (int) param); }
            case EMBER_INSECT -> emberInsect(level, pos, (int) dir.x, (int) dir.y, (int) dir.z);
            case EMBER_POP -> emberPop(level, pos);
            case ERUPTION_WARN -> eruptionWarn(level, pos, (int) param);
            case MAGMA_ERUPTION -> magmaEruption(level, pos, param);
            case FLAME_WAVE -> flameWave(level, pos, dir, param);
            case METEOR -> meteor(level, pos, (int) param);
            case METEOR_IMPACT -> meteorImpact(level, pos, param);
            case FROST_WAVE -> frostWave(level, pos, dir, param);
            case ICE_SPIKE -> iceSpike(level, pos, param);
            case ENCASE -> { if (e != null) encase(level, e, (int) param); }
            default -> {}
        }
    }

    // ================================================================ Idle Transfiguration

    static void soulTouch(ClientLevel level, Entity t, Vec3 away, int ticks) {
        Deform.warp(t.getId(), ticks, away);
        Vec3 c = t.getBoundingBox().getCenter();
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Orbs.add((ps, cam, pt, time) -> {   // a handprint of soul-light sinking into the body, rippling outward
            float a = clk.age(time);
            if (a > 12 || !t.isAlive()) return false;
            if (firstPersonSelf(t)) return true;   // drawn round your own body it would sit right on the camera
            Vec3 at = t.getPosition(pt).add(0, t.getBbHeight() * 0.55, 0);
            float f = a / 12f, g = Ease.outExpo(f);
            Orbs.sphere(ps, cam, at, 0.2f + g * t.getBbWidth(), SOUL, (1 - Ease.inCubic(f)) * 0.5f, Orbs.SWIRL, time, time);
            Orbs.ring(ps, cam, at, away, 0.3f + g * 1.3f, 0.035f, SOUL, (1 - f) * 0.85f, time * 4, 0);
            if (a > 2) Orbs.ring(ps, cam, at, away, 0.2f + Ease.outExpo((a - 2) / 10f) * 0.9f, 0.025f, SOUL_DEEP, (1 - f) * 0.7f, -time * 3, 0);
            return true;
        });
        for (int i = 0; i < 12; i++) spark(SOUL, SOUL_DEEP, 0.35f, 0.03f, 8).setMotion(randDir().scale(0.15)).spawn(level, c.x, c.y, c.z);
    }

    static void soulHeal(ClientLevel level, Entity e) {
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > 20 || !e.isAlive()) return false;
            float f = a / 20f;
            Vec3 b = e.getPosition(pt);
            for (int k = 0; k < 3; k++) {
                float y = (f * 1.4f + k * 0.33f) % 1f * e.getBbHeight();
                Orbs.ring(ps, cam, b.add(0, y, 0), new Vec3(0, 1, 0), 0.55f, 0.025f, SOUL, (1 - f) * 0.8f, time * 3, 0);
            }
            return true;
        });
        Vec3 c = e.getBoundingBox().getCenter();
        for (int i = 0; i < 20; i++) glow(SOUL, SOUL_DEEP, 0.18f, 0f, 20, 0.6f).setMotion(0, 0.05, 0)
                .spawn(level, c.x + rand(-0.4, 0.4), c.y + rand(-0.8, 0.8), c.z + rand(-0.4, 0.4));
    }

    /** Body Repel: flesh-coloured spikes stab out of the body in every direction, then sink back in. */
    static void bodyRepel(ClientLevel level, Entity e) {
        int n = 18;
        Vec3[] dirs = new Vec3[n];
        float[] len = new float[n];
        for (int i = 0; i < n; i++) {
            double yaw = i * Math.PI * 2 / n + RR.nextDouble() * 0.2, pitch = (RR.nextDouble() - 0.35) * 0.9;
            dirs[i] = new Vec3(Math.cos(yaw) * Math.cos(pitch), Math.sin(pitch), Math.sin(yaw) * Math.cos(pitch));
            len[i] = 2.4f + RR.nextFloat() * 1.8f;
        }
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > 14 || !e.isAlive()) return false;
            float out = a < 7 ? Ease.outBack(a / 2.5f) : 1 - Ease.inCubic((a - 7) / 7f);
            Vec3 c = e.getPosition(pt).add(0, e.getBbHeight() * 0.55, 0);
            for (int i = 0; i < n; i++) {
                Vec3 base = c.add(dirs[i].scale(0.3));
                Orbs.tube(ps, cam, base, base.add(dirs[i].scale(len[i] * out)), 0.14f, 0, FLESH, 0.98f, false, Orbs.BODY, 0);
            }
            return true;
        });
        shake(e.position(), 0.3f, 8, 10);
        Debris.burst(e.position().add(0, e.getBbHeight() * 0.55, 0), 6, Debris.Kind.FLESH, 0.18f, 0.25f, 0.18f);
    }

    static void reshape(ClientLevel level, Vec3 at, float h) {
        Debris.burst(at.add(0, h * 0.5, 0), 14, Debris.Kind.FLESH, 0.22f, 0.35f, 0.26f);
        for (int i = 0; i < 40; i++) {
            var p = solid(FLESH, FLESH_DARK, (float) rand(0.1, 0.25), 0f, 30 + RR.nextInt(20), 1f);
            p.setGravity(0.7f);
            p.setMotion(randDir().scale(rand(0.1, 0.3)).add(0, 0.15, 0)).spawn(level, at.x, at.y + rand(0.2, h), at.z);
        }
        for (int i = 0; i < 16; i++) glow(SOUL, SOUL_DEEP, 0.3f, 0f, 16, 0.6f).setMotion(randDir().scale(0.12)).spawn(level, at.x, at.y + h * 0.5, at.z);
    }

    // ================================================================ Projection Sorcery

    /** The dash: afterimages at each of the 24 "frames" of the planned path, and film-strip frames left hanging in the air. */
    static void projDash(ClientLevel level, Entity e, Vec3 path, int ticks) {
        Vec3 start = e.position();
        float yaw = (float) (Math.atan2(-path.x, path.z) * Mth.RAD_TO_DEG);
        if (e instanceof AbstractClientPlayer p) {
            for (int k = 0; k < 6; k++) Ghosts.spawn(p, start.add(path.scale(k / 6.0)), yaw, Ghosts.Pose.DASH, 22, 0xBFE6FF, 0.55f - k * 0.05f, 8 + k * 3);
        }
        Vec3 d = path.normalize();
        Vec3 side = new Vec3(-d.z, 0, d.x);
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > 18) return false;
            float fade = Math.max(0, 1 - a / 18f);
            for (int k = 0; k <= 4; k++) {
                Vec3 c = start.add(path.scale(k / 4.0)).add(0, 1.0, 0);
                rect(ps, cam, c, side, new Vec3(0, 1, 0), 0.55f, 1.0f, FILM, 0.7f * fade, 0.02f);
            }
            return true;
        });
    }

    /** Four thin bars: a rectangle with the given half-width and half-height. */
    static void rect(com.mojang.blaze3d.vertex.PoseStack ps, Vec3 cam, Vec3 c, Vec3 right, Vec3 up, float hw, float hh, Color col, float alpha, float thick) {
        Vec3 r = right.normalize().scale(hw), u = up.normalize().scale(hh);
        Vec3 a = c.subtract(r).subtract(u), b = c.add(r).subtract(u), cc = c.add(r).add(u), d = c.subtract(r).add(u);
        Orbs.tube(ps, cam, a, b, thick, thick, col, alpha, true, Orbs.WHITE, 0);
        Orbs.tube(ps, cam, b, cc, thick, thick, col, alpha, true, Orbs.WHITE, 0);
        Orbs.tube(ps, cam, cc, d, thick, thick, col, alpha, true, Orbs.WHITE, 0);
        Orbs.tube(ps, cam, d, a, thick, thick, col, alpha, true, Orbs.WHITE, 0);
    }

    static void projMark(Entity e) {
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > 14 || !e.isAlive()) return false;
            if (InnateMeshes.firstPerson(e)) return true;
            Vec3 h = InnateMeshes.palms(e, pt);
            Vec3 look = e.getViewVector(pt);
            Vec3 side = new Vec3(-look.z, 0, look.x);
            float s = 0.15f + 0.1f * Mth.sin(a * 0.6f);
            rect(ps, cam, h, side, new Vec3(0, 1, 0), s * 1.4f, s, CYAN_F, 0.9f * (1 - a / 14f), 0.012f);
            return true;
        });
    }

    /** Frozen in a frame: a sheet of film around the body, sprocket holes down its edges, flickering like a stopped reel. */
    static void frame(Entity e, int ticks) {
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > ticks || !e.isAlive()) return false;
            Vec3 c = e.getPosition(pt).add(0, e.getBbHeight() * 0.5, 0);
            Vec3 toCam = cam.subtract(c).multiply(1, 0, 1);
            toCam = toCam.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : toCam.normalize();
            Vec3 right = new Vec3(-toCam.z, 0, toCam.x);
            float hw = e.getBbWidth() * 0.5f + 0.35f, hh = e.getBbHeight() * 0.5f + 0.3f;
            float flick = (int) (a / 2) % 2 == 0 ? 1f : 0.75f;
            float in = Math.min(1, a / 2f), out = Math.min(1, (ticks - a) / 4f);
            float al = in * out * flick;
            float pop = Ease.outBack(a / 4f);
            hw *= pop;
            hh *= pop;
            Vec3 front = c.add(toCam.scale(e.getBbWidth() * 0.5 + 0.2));
            rect(ps, cam, front, right, new Vec3(0, 1, 0), hw, hh, FILM, 0.95f * al, 0.035f);
            rect(ps, cam, front, right, new Vec3(0, 1, 0), hw - 0.12f, hh - 0.08f, CYAN_F, 0.5f * al, 0.012f);
            for (int s = -1; s <= 1; s += 2) {   // sprocket holes
                for (int k = 0; k < 5; k++) {
                    Vec3 hp = front.add(right.scale((hw + 0.12f) * s)).add(0, -hh + (k + 0.5) * hh * 2 / 5, 0);
                    rect(ps, cam, hp, right, new Vec3(0, 1, 0), 0.05f, 0.07f, FILM, 0.8f * al, 0.012f);
                }
            }
            return true;
        });
    }

    // ================================================================ Disaster Flames

    /** A burning insect: a glowing body with flickering wings, weaving its way to the target. */
    static void emberInsect(ClientLevel level, Vec3 from0, int targetId, int ticks0, int index) {
        Entity caster = CastWindups.casterNear(from0);
        int wait = CastWindups.releaseDelay(caster);
        Vec3 fixed = Minecraft.getInstance().player == null ? from0 : from0.add(Minecraft.getInstance().player.getLookAngle().scale(16));
        if (wait > 0) {   // the insects leave the hand on the flick, and still land when the server says they do
            later(wait, () -> emberInsect(level, caster == null ? from0 : HandTracker.hand(caster, true, 1f), targetId, Math.max(3, ticks0 - wait), index, fixed));
            return;
        }
        emberInsect(level, caster == null ? from0 : HandTracker.hand(caster, true, 1f), targetId, ticks0, index, fixed);
    }

    static void emberInsect(ClientLevel level, Vec3 from, int targetId, int ticks, int index, Vec3 fixed) {
        double ph = index * 2.1;
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > ticks) return false;
            Entity t = targetId >= 0 ? level.getEntity(targetId) : null;
            Vec3 to = t != null ? t.getPosition(pt).add(0, t.getBbHeight() * 0.5, 0) : fixed;
            float f = a / ticks;
            Vec3 straight = from.add(to.subtract(from).scale(f));
            Vec3 d = to.subtract(from).normalize();
            Vec3 side = new Vec3(-d.z, 0, d.x);
            double wob = Math.sin(f * Math.PI) * 1.4;
            Vec3 p = straight.add(side.scale(Math.sin(f * 7 + ph) * wob)).add(0, Math.cos(f * 5 + ph) * wob * 0.6, 0);
            Orbs.sphere(ps, cam, p, 0.13f, MAGMA_HOT, 0.95f, Orbs.WHITE, 0, 0);
            Orbs.sphere(ps, cam, p, 0.24f, MAGMA, 0.45f, Orbs.WHITE, 0, 0);
            float flap = Mth.sin(time * 90) * 0.18f;
            Orbs.diamond(ps, cam, p.add(side.scale(0.2)).add(0, flap * 0.5, 0), 0.14f, 0.05f, 0, MAGMA_HOT, 0.6f, true);
            Orbs.diamond(ps, cam, p.subtract(side.scale(0.2)).add(0, flap * 0.5, 0), 0.14f, 0.05f, 0, MAGMA_HOT, 0.6f, true);
            if (((int) (a * 2)) % 2 == 0) solid(MAGMA, SMOKE, 0.08f, 0f, 10, 0.8f).spawn(level, p.x, p.y, p.z);
            return true;
        });
    }

    static void emberPop(ClientLevel level, Vec3 c) {
        Debris.burst(c, 4, Debris.Kind.MAGMA, 0.16f, 0.25f, 0.14f);
        glow(MAGMA_HOT, MAGMA, 1.0f, 0f, 6, 0.7f).spawn(level, c.x, c.y, c.z);
        for (int i = 0; i < 14; i++) spark(MAGMA_HOT, MAGMA, 0.5f, 0.05f, 8).setMotion(randDir().scale(0.3)).spawn(level, c.x, c.y, c.z);
        for (int i = 0; i < 6; i++) dark(0.4f, 0.2f, 20, 0.4f).setMotion(randDir().scale(0.04).add(0, 0.04, 0)).spawn(level, c.x, c.y, c.z);
    }

    /** The ground glows and cracks in a widening ring before it goes. */
    static void eruptionWarn(ClientLevel level, Vec3 at, int ticks) {
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > ticks) return false;
            float f = a / ticks;
            Orbs.disc(ps, cam, at.add(0, 0.05, 0), new Vec3(0, 1, 0), 0, 2.8f * (0.4f + 0.6f * f), MAGMA, 0.3f + 0.4f * f, true);
            Orbs.ring(ps, cam, at.add(0, 0.08, 0), new Vec3(0, 1, 0), 2.8f, 0.05f, MAGMA_HOT, 0.45f + 0.35f * Mth.sin(a * (0.8f + f * 2.4f)), 0, 0);
            for (int k = 0; k < 6; k++) {   // cracks glowing outward from the centre
                double ang = k * Math.PI / 3 + 0.3;
                Vec3 tip = at.add(Math.cos(ang) * 2.8 * Ease.outCubic(f), 0.06, Math.sin(ang) * 2.8 * Ease.outCubic(f));
                Orbs.tube(ps, cam, at.add(0, 0.06, 0), tip, 0.06f, 0.02f, MAGMA_HOT, 0.8f, true, Orbs.WHITE, 0);
            }
            return true;
        });
        for (int i = 0; i < 20; i++) solid(ROCK, SMOKE, 0.12f, 0f, 20, 1f).setMotion(0, rand(0.02, 0.08), 0).spawn(level, at.x + rand(-2.5, 2.5), at.y + 0.1, at.z + rand(-2.5, 2.5));
    }

    /**
     * A volcano heaves up out of the ground: a jagged rock cone pushes up (overshoots and settles), its crater blows a
     * lava fountain with lava bombs and a smoke plume, lava runs down its flanks, then it cools dark and sinks back.
     */
    static void magmaEruption(ClientLevel level, Vec3 at, float r) {
        final int N = 18, LIFE = 64;
        final float R = r * 1.1f, H = r * 1.5f;
        float[][] prof = {{-0.35f, 1.08f}, {0f, 1f}, {0.25f, 0.72f}, {0.5f, 0.5f}, {0.78f, 0.36f}, {1f, 0.3f}, {0.88f, 0.22f}, {0.74f, 0.1f}};
        Vector3f[][] grid = new Vector3f[prof.length][N];
        for (int i = 0; i < N; i++) {
            double ang = Mth.TWO_PI * (i + RR.nextFloat() * 0.4f) / N;
            for (int k = 0; k < prof.length; k++) {
                float jag = (k >= 2 && k <= 5) ? 1 + (RR.nextFloat() - 0.5f) * 0.3f : 1 + (RR.nextFloat() - 0.5f) * 0.1f;
                float y = prof[k][0] * H + ((k == 5) ? (RR.nextFloat() - 0.3f) * 0.35f * H * 0.3f : (k >= 2 && k <= 4 ? (RR.nextFloat() - 0.5f) * 0.12f : 0));
                float rad = prof[k][1] * R * jag;
                grid[k][i] = new Vector3f((float) Math.cos(ang) * rad, y, (float) Math.sin(ang) * rad);
            }
        }
        int[] streaks = new int[6];
        for (int k = 0; k < streaks.length; k++) streaks[k] = (k * 3 + RR.nextInt(2)) % N;
        float[] heat = new float[prof.length];
        Color crust = new Color(70, 58, 52);
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > LIFE) return false;
            float rise = a < 48 ? Ease.outBack(a / 8f) : 1 - Ease.inCubic((a - 48) / (LIFE - 48f));
            float cool = a < 36 ? 1 : Math.max(0, 1 - (a - 36) / 18f);
            Vec3 o = at.add(0, -(1 - rise) * H * 1.1, 0);
            heat[5] = 0.55f * cool;
            heat[6] = heat[7] = cool;
            heat[4] = 0.15f * cool;
            Orbs.mesh(ps, cam, o, grid, crust, MAGMA_HOT, heat, 1f);
            // the ground shockwave as it bursts through
            float w = Ease.outExpo(a / 10f);
            Orbs.disc(ps, cam, at.add(0, 0.08, 0), new Vec3(0, 1, 0), R * (0.9f + w * 1.4f), R * (1.05f + w * 1.6f), MAGMA_HOT, Math.max(0, 1 - a / 10f) * 0.6f, true);
            Orbs.disc(ps, cam, at.add(0, 0.05, 0), new Vec3(0, 1, 0), R * 0.95f, R * 1.3f, MAGMA, 0.25f * cool * Math.min(1, a / 4f), true);
            Vec3 crater = o.add(0, prof[7][0] * H, 0);
            Orbs.disc(ps, cam, crater.add(0, 0.05, 0), new Vec3(0, 1, 0), 0, prof[6][1] * R * 1.05f, MAGMA_HOT, 0.9f * cool, true);
            // the fountain out of the crater
            if (a > 2 && a < 34) {
                float f = (a - 2) / 32f, up = Ease.outBack((a - 2) / 6f), fade = f < 0.55f ? 1 : 1 - Ease.inCubic((f - 0.55f) / 0.45f);
                float jet = H * 1.9f * up * (0.75f + 0.25f * fade) * (1 + 0.06f * Mth.sin(a * 2.1f));
                Vec3 top = crater.add(0, jet, 0);
                float rr = prof[6][1] * R;
                Orbs.tube(ps, cam, crater, top, rr * 0.95f * fade, rr * 1.3f * fade, MAGMA, 0.75f * fade, true, Orbs.SWIRL, -time * 7);
                Orbs.tube(ps, cam, top, top.add(0, rr * 1.2f, 0), rr * 1.3f * fade, 0, MAGMA, 0.5f * fade, true, Orbs.SWIRL, -time * 7);   // the jet tapers off
                Orbs.tube(ps, cam, crater, top.add(0, -0.8, 0), rr * 0.5f * fade, rr * 0.25f * fade, MAGMA_HOT, 0.8f * fade, true, Orbs.CLOUD, -time * 9);
            }
            // lava running down the flanks, rim to base, then crusting over
            float run = Ease.outCubic((a - 5) / 26f);
            if (run > 0) for (int c : streaks) {
                float seg = run * 4;   // rings 5 -> 1
                for (int k = 5; k > 1 && seg > 0; k--, seg--) {
                    Vector3f p0 = grid[k][c], p1 = grid[k - 1][c];
                    float t = Math.min(1, seg);
                    Vec3 q0 = o.add(p0.x * 1.03, p0.y + 0.02, p0.z * 1.03);
                    Vec3 q1 = q0.add((p1.x * 1.03 - p0.x * 1.03) * t, (p1.y - p0.y) * t, (p1.z * 1.03 - p0.z * 1.03) * t);
                    float thick = 0.08f + 0.04f * (5 - k);
                    Orbs.tube(ps, cam, q0, q1, thick, thick * 1.1f, MAGMA_HOT, 0.9f * cool, true, Orbs.CLOUD, -time * 2);
                    Orbs.tube(ps, cam, q0, q1, thick * 1.5f, thick * 1.6f, MAGMA, 0.2f * cool, true, Orbs.WHITE, 0);
                }
            }
            return true;
        });
        // rock thrown aside as it breaks the surface
        Debris.burst(at.add(0, 0.3, 0), 14, Debris.Kind.ROCK, 0.32f, 0.5f, 0.28f);
        for (int i = 0; i < 16; i++) solid(ROCK, SMOKE, (float) rand(0.3, 0.6), 0.1f, 30, 0.8f)
                .setMotion(randDir().multiply(0.15, 0, 0.15).add(0, 0.03, 0)).spawn(level, at.x + rand(-R, R), at.y + 0.3, at.z + rand(-R, R));
        // lava bombs in three volleys, and a plume of smoke climbing out of the crater
        Vec3 crater = at.add(0, H * 0.8, 0);
        for (int v = 0; v < 3; v++) later(3 + v * 8, () -> {
            Debris.spray(crater, new Vec3(0, 1, 0), 7, Debris.Kind.MAGMA, 0.75f, 0.45f, 0.26f);
            for (int i = 0; i < 12; i++) spark(MAGMA_HOT, MAGMA, 0.5f, 0.06f, 14).setMotion(randDir().scale(0.15).add(0, rand(0.4, 0.8), 0)).spawn(level, crater.x, crater.y, crater.z);
        });
        for (int t = 2; t < 40; t += 3) later(t, () -> {
            for (int i = 0; i < 3; i++) dark((float) rand(1.2, 2.0), 0.9f, 60, 0.55f).setMotion(randDir().scale(0.03).add(0, rand(0.12, 0.22), 0))
                    .spawn(level, crater.x + rand(-0.4, 0.4), crater.y + 1, crater.z + rand(-0.4, 0.4));
        });
        later(48, () -> Debris.burst(at.add(0, H * 0.4, 0), 10, Debris.Kind.ROCK, 0.2f, 0.3f, 0.3f));   // crumbling as it sinks
        shake(at, 0.7f, 20, 18);
    }

    /** A cone of flame rolling outward: layered fire cones that lengthen, with embers carried in it. */
    static void flameWave(ClientLevel level, Vec3 mouth, Vec3 dir, float range) {
        Vec3 d = dir.normalize();
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > 16) return false;
            float reach = range * Ease.outExpo(a / 6f), fade = a < 7 ? 1 : 1 - Ease.inCubic((a - 7) / 9f);
            Vec3 start = mouth.add(d.scale(0.8));
            Orbs.tube(ps, cam, start, start.add(d.scale(reach)), 0.25f * fade, reach * 0.42f * fade, MAGMA, 0.55f * fade, true, Orbs.SWIRL, -time * 8);
            Orbs.tube(ps, cam, start, start.add(d.scale(reach * 0.75)), 0.15f * fade, reach * 0.25f * fade, MAGMA_HOT, 0.7f * fade, true, Orbs.CLOUD, -time * 10);
            return true;
        });
        for (int i = 0; i < 30; i++) {
            Vec3 v = d.add(randDir().scale(0.35)).normalize().scale(rand(0.4, 0.8));
            solid(MAGMA_HOT, SMOKE, (float) rand(0.12, 0.3), 0.05f, 14 + RR.nextInt(8), 0.9f).setMotion(v).spawn(level, mouth.x, mouth.y, mouth.z);
        }
    }

    /** Maximum: Meteor: a burning boulder drops from high above, its shadow and a ring warning where it'll land. */
    static void meteor(ClientLevel level, Vec3 at, int ticks) {
        Vec3 sky = at.add(14, 42, -10);
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > ticks) return false;
            float f = a / ticks, g = f * f;
            Vec3 p = sky.add(at.subtract(sky).scale(g));
            float r = 4.2f;
            Orbs.darkSphere(ps, cam, p, r, ROCK, 1f, Orbs.CLOUD, time * 0.3f, time * 0.2f);
            Orbs.darkSphere(ps, cam, p, r * 1.02f, new Color(200, 60, 10), 0.55f, Orbs.SWIRL, time * 0.8f, time * 0.5f);   // molten cracks over the rock
            Orbs.sphere(ps, cam, p, r * 1.25f, MAGMA, 0.12f, Orbs.WHITE, 0, 0);
            Vec3 back = sky.subtract(at).normalize();
            Orbs.tube(ps, cam, p.add(back.scale(r * 0.6)), p.add(back.scale(10 + 10 * g)), r * 0.85f, 0, MAGMA, 0.35f, true, Orbs.SWIRL, -time * 6);
            Orbs.tube(ps, cam, p.add(back.scale(r * 0.6)), p.add(back.scale(14 + 12 * g)), r * 1.1f, r * 0.4f, SMOKE, 0.5f, false, Orbs.CLOUD, -time * 2);
            Orbs.ring(ps, cam, at.add(0, 0.08, 0), new Vec3(0, 1, 0), 7, 0.08f, MAGMA_HOT, 0.4f + 0.4f * f, time, 0);
            Orbs.disc(ps, cam, at.add(0, 0.05, 0), new Vec3(0, 1, 0), 0, 7 * (0.3f + 0.7f * f), new Color(30, 10, 5), 0.35f * f, false);
            return true;
        });
    }

    static void meteorImpact(ClientLevel level, Vec3 at, float r) {
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > 30) return false;
            float f = a / 30f;
            for (int k = 0; k < 3; k++) {   // three shockwave rings racing out
                float w = Ease.outExpo((a - k * 3) / 18f);
                if (a >= k * 3) Orbs.ring(ps, cam, at.add(0, 0.2 + k * 0.4, 0), new Vec3(0, 1, 0), r * 0.4f + w * r * 2.2f, 0.12f, MAGMA_HOT, (1 - w) * 0.9f, 0, 0);
            }
            Orbs.sphere(ps, cam, at.add(0, 1, 0), r * (0.3f + f * 1.4f), MAGMA, (1 - f) * 0.5f, Orbs.SWIRL, time, time);
            Orbs.darkSphere(ps, cam, at.add(0, 1, 0), r * (0.2f + f * 1.0f), new Color(230, 90, 20), (1 - f) * 0.7f, Orbs.SWIRL, time, time);
            Orbs.disc(ps, cam, at.add(0, 0.1, 0), new Vec3(0, 1, 0), r * f * 1.6f, r * f * 1.6f + 1.2f, MAGMA_HOT, (1 - f) * 0.7f, true);
            Orbs.tube(ps, cam, at, at.add(0, 18 * Math.min(1, a / 5f), 0), r * 0.6f * (1 - f), r * 1.4f * (1 - f), SMOKE, 0.6f * (1 - f), false, Orbs.CLOUD, -time);
            return true;
        });
        Debris.burst(at.add(0, 1, 0), 26, Debris.Kind.ROCK, 0.4f, 0.9f, 0.32f);
        Debris.burst(at.add(0, 1, 0), 16, Debris.Kind.MAGMA, 0.32f, 1.0f, 0.26f);
        for (int i = 0; i < 50; i++) {
            var p = solid(MAGMA_HOT, ROCK, (float) rand(0.2, 0.5), 0f, 40 + RR.nextInt(30), 1f);
            p.setGravity(0.7f);
            p.setMotion(randDir().multiply(0.8, 0, 0.8).add(0, rand(0.4, 1.3), 0)).spawn(level, at.x, at.y + 1, at.z);
        }
        for (int i = 0; i < 20; i++) dark(2.5f, 1.2f, 60, 0.55f).setMotion(randDir().scale(0.15).add(0, 0.12, 0)).spawn(level, at.x, at.y + 2, at.z);
        shake(at, 1.4f, 30, 60);
    }

    // ================================================================ Ice Formation

    /** A cone of freezing air rolling out, rimed with frost; snow and ice glitter carried in it. */
    static void frostWave(ClientLevel level, Vec3 mouth, Vec3 dir, float range) {
        Vec3 d = dir.normalize();
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > 18) return false;
            float reach = range * Ease.outExpo(a / 7f), fade = a < 8 ? 1 : 1 - Ease.inCubic((a - 8) / 10f);
            Vec3 start = mouth.add(d.scale(0.8));
            Orbs.tube(ps, cam, start, start.add(d.scale(reach)), 0.2f * fade, reach * 0.4f * fade, ICE, 0.45f * fade, true, Orbs.CLOUD, -time * 5);
            Orbs.tube(ps, cam, start, start.add(d.scale(reach * 0.85)), 0.12f * fade, reach * 0.28f * fade, FROST, 0.5f * fade, true, Orbs.SWIRL, -time * 7);
            for (int k = 1; k <= 3; k++) Orbs.ring(ps, cam, start.add(d.scale(reach * k / 3f)), d, reach * 0.4f * k / 3f, 0.02f, FROST, 0.6f * fade, time * 2, 0);
            return true;
        });
        for (int i = 0; i < 40; i++) {
            Vec3 v = d.add(randDir().scale(0.35)).normalize().scale(rand(0.3, 0.7));
            solid(FROST, ICE_DEEP, (float) rand(0.06, 0.16), 0f, 18 + RR.nextInt(10), 0.9f).setMotion(v).spawn(level, mouth.x, mouth.y, mouth.z);
        }
    }

    /** One spike of ice punching up out of the ground (a cluster: one big shard, two smaller ones), then shattering. */
    static void iceSpike(ClientLevel level, Vec3 at, float h) {
        Vec3[] tilt = new Vec3[3];
        float[] sz = {1f, 0.6f, 0.5f};
        for (int i = 0; i < 3; i++) tilt[i] = new Vec3(RR.nextGaussian() * 0.25 * (i > 0 ? 1.6 : 1), 1, RR.nextGaussian() * 0.25 * (i > 0 ? 1.6 : 1)).normalize();
        Vec3[] off = {Vec3.ZERO, new Vec3(RR.nextGaussian() * 0.4, 0, RR.nextGaussian() * 0.4), new Vec3(RR.nextGaussian() * 0.4, 0, RR.nextGaussian() * 0.4)};
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > 36) return false;
            float up = Ease.outBack(a / 3.5f), sink = a < 26 ? 1 : 1 - Ease.inCubic((a - 26) / 6f);
            for (int i = 0; i < 3; i++) {
                Vec3 base = at.add(off[i]).add(0, -0.2, 0);
                float hh = h * sz[i] * up * sink;
                Orbs.tube(ps, cam, base, base.add(tilt[i].scale(hh)), 0.32f * sz[i] * sink, 0, ICE, 0.85f, false, Orbs.WHITE, 0);
                Orbs.tube(ps, cam, base, base.add(tilt[i].scale(hh * 1.02)), 0.38f * sz[i] * sink, 0, FROST, 0.3f, true, Orbs.WHITE, 0);
            }
            return true;
        });
        for (int i = 0; i < 10; i++) solid(FROST, ICE_DEEP, (float) rand(0.06, 0.14), 0f, 16, 0.9f).setMotion(randDir().multiply(0.1, 0, 0.1).add(0, rand(0.1, 0.3), 0))
                .spawn(level, at.x, at.y + 0.2, at.z);
        later(26, () -> Debris.burst(at.add(0, h * 0.5, 0), 6, Debris.Kind.ICE, 0.14f, 0.3f, 0.22f));
    }

    /** Encased: a block of ice closes over the body (a crystal shell of shards), frosts over, then shatters. */
    static void encase(ClientLevel level, Entity e, int ticks) {
        int n = 10;
        double[] ang = new double[n];
        float[] lean = new float[n];
        for (int i = 0; i < n; i++) {
            ang[i] = i * Math.PI * 2 / n + RR.nextDouble() * 0.3;
            lean[i] = 0.15f + RR.nextFloat() * 0.2f;
        }
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > ticks || !e.isAlive()) return false;
            float grow = Ease.outBack(a / 5f);
            Vec3 b = e.getPosition(pt);
            float w = e.getBbWidth() * 0.5f + 0.35f, h = e.getBbHeight() + 0.4f;
            for (int i = 0; i < n; i++) {
                Vec3 foot = b.add(Math.cos(ang[i]) * w, -0.1, Math.sin(ang[i]) * w);
                Vec3 tip = b.add(Math.cos(ang[i]) * w * (1 - lean[i]), h * grow * (0.75 + 0.25 * Math.sin(i * 1.7)), Math.sin(ang[i]) * w * (1 - lean[i]));
                Orbs.tube(ps, cam, foot, tip, 0.34f, 0.08f, ICE, 0.75f, false, Orbs.WHITE, 0);
            }
            Orbs.sphere(ps, cam, b.add(0, e.getBbHeight() * 0.5, 0), Math.max(w, e.getBbHeight() * 0.55f) * grow, FROST, 0.22f, Orbs.CLOUD, 0, 0);
            return true;
        });
        later(ticks, () -> {
            Vec3 c = e.getBoundingBox().getCenter();
            Debris.burst(c, 14, Debris.Kind.ICE, 0.25f, 0.4f, 0.3f);
            for (int i = 0; i < 12; i++) {
                var p = solid(ICE, ICE_DEEP, (float) rand(0.08, 0.2), 0f, 24, 0.95f);
                p.setGravity(0.6f);
                p.setMotion(randDir().scale(0.2).add(0, 0.12, 0)).spawn(level, c.x, c.y, c.z);
            }
        });
    }

    private ElementFx() {}
}
