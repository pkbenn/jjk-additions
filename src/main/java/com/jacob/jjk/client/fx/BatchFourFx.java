package com.jacob.jjk.client.fx;

import com.jacob.jjk.fx.FxType;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.awt.Color;
import java.util.HashMap;
import java.util.Map;

/** Effects for the fourth batch of cursed objects. */
final class BatchFourFx {
    static final Color GOLD = new Color(255, 206, 90), GOLD_DEEP = new Color(170, 110, 20), VERDICT_RED = new Color(200, 20, 40);
    static final Color RIKA_WHITE = new Color(242, 236, 240), RIKA_PINK = new Color(255, 110, 190), RIFT = new Color(20, 8, 24);
    static final Color BLOOD = new Color(190, 10, 30), BLOOD_DARK = new Color(90, 0, 12);
    static final Color FLASH = new Color(255, 236, 180), CONSTRUCT = new Color(150, 210, 255), CONSTRUCT_DEEP = new Color(40, 90, 230);
    static final Color MIWA = new Color(150, 200, 255), KUSAKABE = new Color(235, 235, 245);
    static final Color ROT = new Color(110, 170, 60), ROT_DARK = new Color(30, 40, 16);

    static void handle(ClientLevel level, FxType type, Vec3 pos, Vec3 dir, float param, Entity e) {
        switch (type) {
            case CONFISCATE -> { if (e != null) confiscate(e, (int) param); }
            case RIKA_ARM -> { if (e != null) rikaArm(e, dir, (int) param); }
            case BLOOD_ARROW -> bloodArrow(level, pos, (int) dir.x, (int) dir.y, (int) dir.z);
            case REVOLVER_SHOT -> { if (e != null) shot(level, e, dir, param > 0.5f); }
            case STANCE_CIRCLE -> { if (e != null) stance(e, (int) param); }
            case VIBRASLAP -> { if (e != null) vibraslap(e); }
            case ROT_AURA -> { if (e != null) rotAura(level, e, (int) param); }
            case ROT -> { if (e != null) rot(level, e, (int) param); }
            default -> {}
        }
    }

    // ---------------------------------------------------------------- Confiscation: the verdict, and chains of gold

    static void confiscate(Entity e, int ticks) {
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > ticks || !e.isAlive()) return false;
            float in = Ease.outBack(Math.min(1f, a / 6f)), out = Math.min(1f, (ticks - a) / 10f);
            Vec3 c = e.getPosition(pt).add(0, e.getBbHeight() * 0.55, 0);
            float r = (e.getBbWidth() * 0.5f + 0.45f) * in;
            Vec3 up = new Vec3(0, 1, 0);
            // two tilted rings of gold binding the body, turning against each other
            Orbs.ring(ps, cam, c, new Vec3(0.25, 1, 0.1).normalize(), r, 0.05f, GOLD, 0.9f * out, time * 2.2f, 0);
            Orbs.ring(ps, cam, c.add(0, -0.25, 0), new Vec3(-0.2, 1, 0.3).normalize(), r * 1.1f, 0.04f, GOLD_DEEP, 0.8f * out, -time * 1.7f, 0);
            for (int k = 0; k < 6; k++) {   // links riding the rings
                double ang = time * 2.2 + k * Math.PI / 3;
                Vec3 m = c.add(Math.cos(ang) * r, Math.sin(ang * 2) * 0.12, Math.sin(ang) * r);
                Orbs.diamond(ps, cam, m, 0.09f, 0.14f, (float) ang, GOLD, 0.9f * out, true);
            }
            // the seal of the verdict at their feet
            Vec3 feet = e.getPosition(pt).add(0, 0.05, 0);
            Orbs.ring(ps, cam, feet, up, 1.1f * in, 0.06f, VERDICT_RED, 0.75f * out, time * 0.6f, 0);
            Orbs.ring(ps, cam, feet, up, 0.75f * in, 0.03f, GOLD, 0.7f * out, -time * 0.9f, 0);
            if (a < 6) Orbs.halo(ps, cam, c, 1.2f * (1 - a / 6f) + 0.4f, GOLD, 0.5f * (1 - a / 6f), 3);   // the gavel's flash
            return true;
        });
    }

    // ---------------------------------------------------------------- Rika's arm: out of a rift, down on the target

    static void rikaArm(Entity target, Vec3 toRift, int windup) {
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Vec3 rift0 = target.position().add(toRift);
        int total = windup + 14;
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > total) return false;
            Vec3 tgt = target.isAlive() ? target.getPosition(pt).add(0, target.getBbHeight() * 0.6, 0) : rift0.subtract(toRift);
            float open = Math.min(1f, a / 4f) * Math.min(1f, (total - a) / 5f);
            // the rift: a dark tear rimmed in pink
            Orbs.diamond(ps, cam, rift0, 0.8f * open, 1.5f * open, 0.3f, RIFT, 0.95f, false);
            Orbs.diamond(ps, cam, rift0, 0.95f * open, 1.7f * open, 0.3f, RIKA_PINK, 0.45f * open, true);
            // the arm: reaches out over the wind-up, strikes, then draws back in
            float reach = a < windup ? Ease.inCubic(a / windup) : a < windup + 4 ? 1f : Math.max(0f, 1f - (a - windup - 4) / 10f);
            if (reach > 0.02f) {
                Vec3 tip = rift0.add(tgt.subtract(rift0).scale(reach * 0.94));
                Vec3 elbow = rift0.add(tip.subtract(rift0).scale(0.5)).add(0, 0.8 * reach, 0);
                Orbs.tube(ps, cam, rift0, elbow, 0.42f, 0.36f, RIKA_WHITE, 0.95f, false, Orbs.WHITE, 0);
                Orbs.tube(ps, cam, elbow, tip, 0.36f, 0.3f, RIKA_WHITE, 0.95f, false, Orbs.WHITE, 0);
                Orbs.tube(ps, cam, rift0, tip, 0.5f, 0.42f, RIKA_PINK, 0.18f, true, Orbs.SWIRL, time);   // the glow along it
                Vec3 d = tip.subtract(elbow).normalize();
                Vec3 side = d.cross(new Vec3(0, 1, 0));
                side = side.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : side.normalize();
                for (int f = -2; f <= 2; f++) {   // five long dark-tipped fingers splayed out
                    Vec3 base = tip.add(side.scale(f * 0.14));
                    Vec3 end = base.add(d.scale(0.75)).add(side.scale(f * 0.12)).add(0, -0.15 * Math.abs(f), 0);
                    Orbs.tube(ps, cam, base, end, 0.07f, 0.03f, RIKA_WHITE, 0.95f, false, Orbs.WHITE, 0);
                    Orbs.sphere(ps, cam, end, 0.04f, RIFT, 0.9f, Orbs.WHITE, 0, 0);
                }
            }
            if (a >= windup && a < windup + 6) {   // the blow
                float f = (a - windup) / 6f;
                Orbs.sphere(ps, cam, tgt, 0.8f + 1.4f * f, RIKA_PINK, 0.6f * (1 - f), Orbs.WHITE, 0, 0);
                Orbs.ring(ps, cam, tgt.add(0, -0.6, 0), new Vec3(0, 1, 0), 1f + 3f * f, 0.08f, RIKA_WHITE, 0.8f * (1 - f), 0, 0);
            }
            return true;
        });
    }

    // ---------------------------------------------------------------- Kamo's blood arrows

    static void bloodArrow(ClientLevel level, Vec3 from0, int targetId, int ticks0, int index) {
        Entity caster = CastWindups.casterNear(from0);
        Vec3 from = caster != null ? HandTracker.hand(caster, false, 1f) : from0;   // drawn off the bow hand
        Entity t0 = targetId >= 0 ? level.getEntity(targetId) : null;
        Vec3 fixed = from0.add((caster != null ? caster.getLookAngle() : new Vec3(0, 0, 1)).scale(30));
        double ph = index * 2.3;
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Vec3[] last = {from};
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > ticks0 + 6) return false;
            Entity t = t0 != null && t0.isAlive() ? t0 : null;
            Vec3 to = t != null ? t.getPosition(pt).add(0, t.getBbHeight() * 0.5, 0) : fixed;
            float f = Math.min(1f, a / ticks0);
            Vec3 d = to.subtract(from).normalize();
            Vec3 side = new Vec3(-d.z, 0, d.x);
            double sgn = index % 2 == 0 ? 1 : -1, bendAmt = 1.6 + index * 0.4;
            java.util.function.DoubleFunction<Vec3> path = ff -> from.add(to.subtract(from).scale(ff))
                    .add(side.scale(Math.sin(ff * Math.PI) * bendAmt * sgn)).add(0, Math.sin(ff * Math.PI) * 0.8 + Math.cos(ph) * 0.1 * ff, 0);
            Vec3 p = path.apply(f);
            if (a <= ticks0) {
                Vec3 hd = path.apply(Math.min(1, f + 0.03)).subtract(path.apply(Math.max(0, f - 0.03)));   // the arrow points along its curve
                hd = hd.lengthSqr() < 1e-6 ? d : hd.normalize();
                Vec3 tail = p.subtract(hd.scale(0.9));
                Orbs.tube(ps, cam, tail, p, 0.02f, 0.06f, BLOOD, 0.95f, false, Orbs.WHITE, 0);
                Orbs.tube(ps, cam, tail.subtract(hd.scale(1.2)), tail, 0.01f, 0.04f, BLOOD_DARK, 0.5f, false, Orbs.WHITE, 0);
                Orbs.sphere(ps, cam, p, 0.07f, BLOOD, 0.9f, Orbs.WHITE, 0, 0);
                last[0] = p;
            } else {   // a burst of blood where it struck
                float g = (a - ticks0) / 6f;
                Orbs.darkSphere(ps, cam, to, 0.2f + 0.5f * g, BLOOD, 0.8f * (1 - g), Orbs.WHITE, 0, 0);
            }
            return true;
        });
    }

    // ---------------------------------------------------------------- Mai's revolver

    static void shot(ClientLevel level, Entity shooter, Vec3 toEnd, boolean construct) {
        Vec3 muzzle = HandTracker.hand(shooter, true, 1f).add(shooter.getLookAngle().scale(0.35));
        Vec3 end = shooter.getEyePosition().add(toEnd);
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        float life = construct ? 12 : 4;
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > life) return false;
            float f = a / life;
            if (construct) {   // a round made of cursed energy: a thick bright line, a ring off the muzzle, a burst where it ends
                Orbs.tube(ps, cam, muzzle, end, 0.12f * (1 - f) + 0.02f, 0.08f * (1 - f) + 0.02f, CONSTRUCT, 0.9f * (1 - f), true, Orbs.WHITE, 0);
                Orbs.tube(ps, cam, muzzle, end, 0.3f * (1 - f), 0.2f * (1 - f), CONSTRUCT_DEEP, 0.35f * (1 - f), true, Orbs.SWIRL, time * 3);
                Orbs.ring(ps, cam, muzzle, shooter.getLookAngle(), 0.25f + 1.2f * f, 0.04f, CONSTRUCT, 0.8f * (1 - f), 0, 0);
                Orbs.sphere(ps, cam, end, 0.3f + 0.9f * f, CONSTRUCT, 0.7f * (1 - f), Orbs.WHITE, 0, 0);
            } else {   // a plain round: a hot streak and a muzzle flash
                Orbs.tube(ps, cam, muzzle.add(end.subtract(muzzle).scale(f * 0.5)), end, 0.015f, 0.015f, FLASH, 0.8f * (1 - f), true, Orbs.WHITE, 0);
                Orbs.sphere(ps, cam, end, 0.08f, FLASH, 0.6f * (1 - f), Orbs.WHITE, 0, 0);
            }
            if (a < 2) {
                Orbs.sphere(ps, cam, muzzle, construct ? 0.32f : 0.18f, FLASH, 0.9f, Orbs.WHITE, 0, 0);
                Orbs.halo(ps, cam, muzzle, construct ? 0.8f : 0.4f, construct ? CONSTRUCT : FLASH, 0.4f, 3);
            }
            return true;
        });
        if (construct) GroundMarks.add(GroundMarks.Kind.CRACK, end.add(0, -0.3, 0), 1.0);
    }

    // ---------------------------------------------------------------- Simple Domain / Batto: the circle on the ground

    static final Map<Integer, InnateMeshes.Clock> STANCES = new HashMap<>();

    static void stance(Entity e, int param) {
        if (param < 0) {
            STANCES.remove(e.getId());
            return;
        }
        int kind = param / 1000, max = param % 1000;
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        STANCES.put(e.getId(), clk);
        float radius = kind == 0 ? 2.8f : 4.5f;
        Color col = kind == 0 ? MIWA : KUSAKABE;
        Orbs.add((ps, cam, pt, time) -> {
            if (STANCES.get(e.getId()) != clk || !e.isAlive()) return false;
            float a = clk.age(time);
            if (a > max + 10) return false;
            float in = Ease.outBack(Math.min(1f, a / 5f));
            Vec3 c = e.getPosition(pt).add(0, 0.06, 0);
            Vec3 up = new Vec3(0, 1, 0);
            Orbs.ring(ps, cam, c, up, radius * in, 0.035f, col, 0.85f, 0, 0);
            Orbs.ring(ps, cam, c, up, radius * in * 0.96f, 0.012f, col, 0.45f, 0, 0);
            int ticks = kind == 0 ? 24 : 36;   // tick marks round the circle: Kusakabe's finer, a watch face
            for (int k = 0; k < ticks; k++) {
                double ang = k * Math.PI * 2 / ticks + (kind == 0 ? time * 0.2 : 0);
                Vec3 o = new Vec3(Math.cos(ang), 0, Math.sin(ang));
                Orbs.tube(ps, cam, c.add(o.scale(radius * in * 0.88)), c.add(o.scale(radius * in)), 0.012f, 0.012f, col, 0.6f, true, Orbs.WHITE, 0);
            }
            if (kind == 1) {   // the drawn line toward where it's looking: the blade waits there
                Vec3 look = e.getViewVector(pt).multiply(1, 0, 1);
                if (look.lengthSqr() > 1e-4) {
                    look = look.normalize();
                    Orbs.tube(ps, cam, c, c.add(look.scale(radius * in)), 0.015f, 0.015f, col, 0.5f + 0.3f * Mth.sin(time * 6), true, Orbs.WHITE, 0);
                }
            }
            return true;
        });
    }

    // ---------------------------------------------------------------- the vibraslap's rattle

    static void vibraslap(Entity e) {
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > 14) return false;
            Vec3 h = HandTracker.hand(e, true, pt);
            for (int k = 0; k < 3; k++) {   // three quick rings of sound, one after another
                float f = (a - k * 2.5f) / 9f;
                if (f <= 0 || f >= 1) continue;
                Orbs.ring(ps, cam, h, cam.subtract(h).normalize(), 0.2f + 1.2f * f, 0.025f, GOLD, 0.8f * (1 - f), 0, 0);
            }
            if (a < 3) Orbs.sphere(ps, cam, h, 0.12f, GOLD, 0.9f, Orbs.WHITE, 0, 0);
            return true;
        });
    }

    // ---------------------------------------------------------------- Rot

    static void rotAura(ClientLevel level, Entity e, int ticks) {
        for (int k = 0; k < ticks; k += 4) {
            ClientFx.later(k, () -> {
                if (!e.isAlive()) return;
                for (boolean right : new boolean[]{true, false}) {
                    Vec3 h = HandTracker.hand(e, right, 1f);
                    ClientFx.solid(ROT, ROT_DARK, 0.06f, 0.0f, 14, 0.5f).spawn(level, h.x, h.y, h.z);
                }
            });
        }
    }

    static void rot(ClientLevel level, Entity e, int stacks) {
        Vec3 c = e.position().add(0, e.getBbHeight() * 0.5, 0);
        for (int i = 0; i < 6 + stacks * 4; i++) {
            double ox = (Math.random() - 0.5) * e.getBbWidth() * 1.4, oy = (Math.random() - 0.5) * e.getBbHeight(), oz = (Math.random() - 0.5) * e.getBbWidth() * 1.4;
            ClientFx.solid(ROT, ROT_DARK, 0.08f, 0.0f, 20, 0.6f).spawn(level, c.x + ox, c.y + oy, c.z + oz);
        }
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > 10 || !e.isAlive()) return false;
            Vec3 cc = e.getPosition(pt).add(0, e.getBbHeight() * 0.5, 0);
            Orbs.darkSphere(ps, cam, cc, (e.getBbWidth() * 0.6f + 0.2f) * (0.8f + a / 25f), ROT_DARK, 0.35f * (1 - a / 10f), Orbs.CLOUD, time, 0);
            return true;
        });
    }

    private BatchFourFx() {}
}
