package com.jacob.jjk.client.fx;

import com.jacob.jjk.fx.FxType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.awt.Color;

import static com.jacob.jjk.client.fx.ClientFx.*;

/** Cursed Spirit Manipulation: curses pressed into orbs and swallowed, spiral rifts they climb out of, and Uzumaki. */
final class SpiritFx {
    static final Color VOID = new Color(18, 8, 26), RIM = new Color(150, 70, 230), RIM_HOT = new Color(220, 160, 255);

    static void handle(ClientLevel level, FxType type, Vec3 pos, Vec3 dir, float param, Entity e) {
        switch (type) {
            case SPIRIT_ABSORB -> { if (e != null) absorb(level, e, dir, (int) param); }
            case SPIRIT_SWALLOW -> { if (e != null) swallow(level, e); }
            case SPIRIT_RELEASE -> rift(pos, dir, param);
            case SPIRIT_EMERGE -> { if (e != null) Deform.shrink(e.getId(), (int) param, Vec3.ZERO, true); }
            case UZUMAKI_CHARGE -> { if (e != null) uzumakiCharge(e, (int) param); }
            case UZUMAKI_FIRE -> uzumakiFire(pos, dir, param);
            default -> {}
        }
    }

    /** The curse shrinks and spins down into a dark orb that's pulled along threads of energy to the absorber's hand. */
    static void absorb(ClientLevel level, Entity curse, Vec3 toEyes, int ticks) {
        Deform.shrink(curse.getId(), ticks, toEyes, false);
        Vec3 base = curse.position();
        float h = curse.getBbHeight();
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > ticks + 2) return false;
            float f = Mth.clamp(a / ticks, 0, 1), g = f * f;
            Vec3 c = base.add(0, h * 0.5 * (1 - g), 0).add(toEyes.scale(g * 0.9)).add(0, -0.45 * g, 0);   // from its middle to the hand
            float r = 0.12f + 0.25f * Mth.sin(f * Mth.PI) + 0.05f;
            Orbs.darkSphere(ps, cam, c, r, VOID, 0.9f, Orbs.SWIRL, time * 2, time);
            Orbs.sphere(ps, cam, c, r * 1.5f, RIM, 0.35f, Orbs.WHITE, 0, 0);
            Orbs.ring(ps, cam, c, new Vec3(Mth.sin(time * 3), 1, Mth.cos(time * 3)), r * 1.8f, 0.02f, RIM_HOT, 0.6f * (1 - f * 0.5f), time * 5, 0);
            Vec3 hand = base.add(toEyes).add(0, -0.45, 0);
            for (int k = 0; k < 3; k++) {   // threads of cursed energy reeling it in
                double ang = k * Math.PI * 2 / 3 + time * 4;
                Vec3 off = new Vec3(Math.cos(ang), Math.sin(ang * 0.7), Math.sin(ang)).scale(0.25 * (1 - f));
                Orbs.tube(ps, cam, c.add(off), hand, 0.012f, 0.006f, RIM, 0.55f * (1 - f * 0.6f), true, Orbs.WHITE, 0);
            }
            return true;
        });
        for (int i = 0; i < 16; i++) {
            Vec3 at = base.add(rand(-0.6, 0.6), rand(0, h), rand(-0.6, 0.6));
            dark(0.25f, 0.05f, 14, 0.6f).setMotion(base.add(0, h * 0.5, 0).subtract(at).scale(0.12)).spawn(level, at.x, at.y, at.z);
        }
    }

    /** The orb at the lips, gone in a gulp. */
    static void swallow(ClientLevel level, Entity e) {
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > 6 || !e.isAlive()) return false;
            if (InnateMeshes.firstPerson(e)) return true;
            Vec3 mouth = e.getEyePosition(pt).add(0, -0.18, 0).add(e.getViewVector(pt).scale(0.3));
            float r = 0.13f * (1 - a / 6f);
            Orbs.darkSphere(ps, cam, mouth, r, VOID, 0.95f, Orbs.SWIRL, time, time);
            return true;
        });
        Vec3 m = e.getEyePosition().add(0, -0.2, 0).add(e.getLookAngle().scale(firstPersonSelf(e) ? 0.8 : 0.35));
        for (int i = 0; i < 6; i++) dark(0.12f, 0f, 12, 0.6f).setMotion(randDir().scale(0.03)).spawn(level, m.x, m.y, m.z);
        if (e == Minecraft.getInstance().player) shake(m, 0.15f, 6, 4);
    }

    /** A spiral rift tears open in the air facing the master, black at the heart, and the curse climbs out. */
    static void rift(Vec3 at, Vec3 look, float height) {
        Vec3 n = look.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : look.normalize();
        Vec3 c = at.add(0, Math.max(0.6, height * 0.5), 0);
        float size = Math.max(0.8f, height * 0.6f);
        Vec3[] b = basis(n);
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > 26) return false;
            float open = a < 18 ? Ease.outBack(a / 6f) : 1 - Ease.inCubic((a - 18) / 8f);
            float r = size * open;
            Orbs.disc(ps, cam, c, n, 0, r, VOID, 0.92f * open, false);
            Orbs.ring(ps, cam, c, n, r, 0.04f, RIM, 0.9f * open, time * 3, 0);
            Orbs.ring(ps, cam, c, n, r * 0.7f, 0.025f, RIM_HOT, 0.6f * open, -time * 4, 0);
            for (int k = 0; k < 4; k++) {   // spiral arms winding into the centre
                Vec3 prev = null;
                for (int j = 0; j <= 10; j++) {
                    float t = j / 10f;
                    double ang = k * Math.PI / 2 + t * 4.2 - time * 3;
                    double rr = r * (1.3 - t * 1.2);
                    Vec3 p = c.add(b[1].scale(Math.cos(ang) * rr)).add(b[2].scale(Math.sin(ang) * rr));
                    if (prev != null) Orbs.tube(ps, cam, prev, p, 0.03f * open, 0.03f * open, RIM, 0.7f * open, true, Orbs.WHITE, 0);
                    prev = p;
                }
            }
            return true;
        });
    }

    /** Uzumaki gathering: dark orbs (the curses) spiral in from all around and crush together into one churning sphere. */
    static void uzumakiCharge(Entity e, int ticks) {
        int n = 10;
        float[] seeds = new float[n];
        for (int i = 0; i < n; i++) seeds[i] = (float) Math.random() * 6.28f;
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > ticks || !e.isAlive()) return false;
            float f = a / ticks;
            Vec3 c = InnateMeshes.palms(e, pt).add(e.getViewVector(pt).scale(0.4));
            for (int i = 0; i < n; i++) {
                float start = i / (float) n * 0.6f;
                float k = Mth.clamp((f - start) / 0.4f, 0, 1);
                if (k >= 1) continue;
                double ang = seeds[i] + k * 9;
                double rr = 3.0 * (1 - k);
                Vec3 p = c.add(Math.cos(ang) * rr, Math.sin(ang * 1.3) * rr * 0.5, Math.sin(ang) * rr);
                Orbs.darkSphere(ps, cam, p, 0.18f * (1 - k * 0.5f), VOID, 0.95f, Orbs.SWIRL, time, time);
                Orbs.sphere(ps, cam, p, 0.26f, RIM, 0.25f, Orbs.WHITE, 0, 0);
            }
            float r = 0.15f + f * 0.55f;
            Orbs.darkSphere(ps, cam, c, r, VOID, 0.95f, Orbs.SWIRL, time * 4, time * 2);
            Orbs.sphere(ps, cam, c, r * 1.35f, RIM, 0.3f + f * 0.3f, Orbs.WHITE, 0, 0);
            Vec3 look = e.getViewVector(pt);
            Orbs.ring(ps, cam, c, look, r * 1.6f, 0.03f, RIM_HOT, 0.8f, time * 8, 0);
            Orbs.ring(ps, cam, c, look, r * 2.2f, 0.02f, RIM, 0.5f, -time * 6, 0);
            return true;
        });
    }

    /** Uzumaki: a churning black spiral driven down the line, threads of violet winding around it, rings flung off. */
    static void uzumakiFire(Vec3 from, Vec3 dir, float power) {
        double len = dir.length();
        if (len < 0.5) return;
        Vec3 d = dir.normalize();
        Vec3[] b = basis(d);
        float w = 0.6f + power / 90f * 1.0f;
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > 22) return false;
            float reach = (float) (len * Ease.outExpo(a / 4f));
            float fade = a < 8 ? 1 : 1 - Ease.inCubic((a - 8) / 14f);
            Vec3 tip = from.add(d.scale(reach));
            Orbs.tube(ps, cam, from, tip, w * 0.5f * fade, w * 0.7f * fade, VOID, 0.95f * fade, false, Orbs.WHITE, 0);
            Orbs.tube(ps, cam, from, tip, w * 0.58f * fade, w * 0.78f * fade, new Color(70, 30, 110), 0.55f * fade, false, Orbs.SWIRL, -time * 8);
            Orbs.tube(ps, cam, from, tip, w * 0.95f * fade, w * 1.15f * fade, RIM, 0.3f * fade, true, Orbs.SWIRL, -time * 6);
            for (int k = 0; k < 2; k++) {   // two threads winding round the core
                Vec3 prev = null;
                int segs = Math.max(24, (int) (reach * 5));
                for (int j = 0; j <= segs; j++) {
                    double t = reach * j / (double) segs;
                    double ang = k * Math.PI + t * 0.9 - time * 12;
                    double rr = w * (0.85 + 0.2 * t / Math.max(1, len));
                    Vec3 p = from.add(d.scale(t)).add(b[1].scale(Math.cos(ang) * rr)).add(b[2].scale(Math.sin(ang) * rr));
                    if (prev != null) Orbs.tube(ps, cam, prev, p, 0.06f * fade, 0.06f * fade, RIM_HOT, 0.8f * fade, true, Orbs.WHITE, 0);
                    prev = p;
                }
            }
            for (int k = 0; k < 6; k++) {   // rings racing down the spiral
                float t = ((a * 0.12f + k / 6f) % 1f) * reach;
                Orbs.ring(ps, cam, from.add(d.scale(t)), d, w * 1.4f, 0.04f, RIM, 0.6f * fade, time * 6 + k, 0);
            }
            if (a > 2) {
                float s = Mth.clamp((a - 2) / 6f, 0, 1);
                Orbs.sphere(ps, cam, from.add(dir), w * (1 + s * 2.5f), RIM, (1 - s) * 0.6f, Orbs.WHITE, 0, 0);
            }
            return true;
        });
        shake(from, 0.9f, 20, 40);
        Debris.burst(from.add(dir), 12, Debris.Kind.ROCK, 0.4f, 0.6f, 0.35f);
    }

    private SpiritFx() {}
}
