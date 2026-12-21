package com.jacob.jjk.client.fx;

import com.jacob.jjk.fx.FxType;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.awt.Color;

import static com.jacob.jjk.client.fx.ClientFx.*;

/** Idle Death Gamble's effects: rough energy, the shutters, the steel balls, and the jackpot. */
final class GambleFx {
    /** Rough energy: a coarse, gritty green-grey, like sparks off a grinding wheel. */
    static final Color ROUGH = new Color(150, 235, 170), ROUGH_DEEP = new Color(40, 80, 55), GRIT = new Color(120, 130, 120),
            STEEL = new Color(215, 220, 230), GOLD = new Color(255, 214, 64), GREEN = new Color(92, 255, 176);

    static void handle(ClientLevel level, FxType type, Vec3 pos, Vec3 dir, float param, Entity e) {
        switch (type) {
            case ROUGH_HIT -> roughHit(level, pos, dir);
            case SHUTTER -> shutter(level, pos, dir, param);
            case BALL_RUSH -> ballRush(level, pos, dir, param);
            case JACKPOT_BURST -> { if (e != null) jackpotBurst(level, e); }
            case JACKPOT_AURA -> { if (e != null) jackpotAura(level, e, param); }
            case GAMBLE_REELS -> com.jacob.jjk.client.GambleClient.reels((int) dir.x, (int) dir.y, (int) dir.z, (int) param);
            case GAMBLE_RESULT -> com.jacob.jjk.client.GambleClient.result((int) dir.x, dir.y > 0.5, (int) param);
            case GAMBLE_QTE -> com.jacob.jjk.client.GambleClient.reach((int) param);
            default -> {}
        }
    }

    /** A gritty blow: a jagged ring of coarse energy, grit sprayed out the far side, a few chips of it tumbling. */
    static void roughHit(ClientLevel level, Vec3 at, Vec3 dir) {
        Vec3 d = dir.normalize();
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        float[] jag = new float[12];
        for (int i = 0; i < jag.length; i++) jag[i] = 0.6f + RR().nextFloat() * 0.7f;
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > 9) return false;
            float f = Ease.outCubic(a / 9f), fade = 1 - a / 9f;
            Orbs.ring(ps, cam, at, d, 0.3f + 1.1f * f, 0.12f * fade, ROUGH, 0.8f * fade, time * 9, 0);
            for (int i = 0; i < jag.length; i++) {   // the burst is ragged, not round: spikes of energy of every length
                double ang = i * Mth.TWO_PI / jag.length;
                Vec3 side = Math.abs(d.y) > 0.9 ? new Vec3(1, 0, 0) : d.cross(new Vec3(0, 1, 0)).normalize(), up = side.cross(d).normalize();
                Vec3 out = side.scale(Math.cos(ang)).add(up.scale(Math.sin(ang)));
                Orbs.tube(ps, cam, at, at.add(out.scale((0.4 + 1.2 * f) * jag[i])).add(d.scale(0.3 * f)), 0.07f * fade, 0, ROUGH, 0.9f * fade, true, Orbs.WHITE, 0);
            }
            Orbs.sphere(ps, cam, at, 0.5f * (1 - f) + 0.1f, ROUGH, 0.6f * fade, Orbs.CLOUD, time * 4, 0);
            return true;
        });
        for (int i = 0; i < 26; i++) {
            Vec3 v = d.add(randDir().scale(0.7)).normalize().scale(rand(0.15, 0.45));
            solid(GRIT, ROUGH_DEEP, (float) rand(0.05, 0.12), 0f, 10 + RR().nextInt(8), 0.95f).setMotion(v).spawn(level, at.x, at.y, at.z);
        }
        for (int i = 0; i < 8; i++) spark(ROUGH, ROUGH_DEEP, 0.4f, 0.04f, 7).setMotion(d.add(randDir().scale(0.5)).normalize().scale(0.6)).spawn(level, at.x, at.y, at.z);
        Debris.spray(at, d, 4, Debris.Kind.SHARD, 0.25f, 0.6f, 0.08f, GRIT);
        shake(at, 0.15f, 5, 8);
    }

    /**
     * Two metal shutters rattle down out of the air on either side of the target and slam together on it; sparks
     * where they meet, then they lift away and fade.
     */
    static void shutter(ClientLevel level, Vec3 feet, Vec3 side, float gap) {
        Vec3 s = side.normalize(), fwd = new Vec3(-s.z, 0, s.x);
        float half = Math.max(0.9f, gap * 0.75f), height = 2.2f + gap * 0.4f;
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        int slamAt = 7;
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > 26) return false;
            float drop = Ease.outCubic(Math.min(1, a / 3f));   // they fall into place first...
            float close = a < 3 ? 0 : Ease.inCubic(Math.min(1, (a - 3) / (slamAt - 3)));   // ...then slam inward
            float lift = a < 18 ? 0 : Ease.inCubic((a - 18) / 8f);
            float alpha = (a < 18 ? 1 : 1 - lift) * drop;
            for (int sgn = -1; sgn <= 1; sgn += 2) {
                double off = sgn * (half + 2.2 - 2.2 * close - half * 0.85 * close);
                Vec3 base = feet.add(s.scale(off)).add(0, -0.1 + (1 - drop) * 3 + lift * 2, 0);
                Vec3 p0 = base.add(fwd.scale(-half)), p1 = base.add(fwd.scale(half));
                Orbs.panel(ps, cam, p0, p1, p1.add(0, height, 0), p0.add(0, height, 0), new Color(205, 210, 220), alpha, false, Orbs.SHUTTER);
                Orbs.tube(ps, cam, p0.add(0, height, 0), p1.add(0, height, 0), 0.09f, 0.09f, new Color(70, 72, 82), alpha, false, Orbs.WHITE, 0);   // the roller box
            }
            return true;
        });
        later(slamAt, () -> {
            Vec3 c = feet.add(0, height * 0.5, 0);
            for (int i = 0; i < 30; i++) {
                Vec3 v = fwd.scale(rand(-1, 1)).add(0, rand(-0.6, 1), 0).add(s.scale(rand(-0.2, 0.2))).normalize().scale(rand(0.2, 0.5));
                spark(new Color(255, 230, 170), new Color(255, 120, 40), 0.5f, 0.04f, 8).setMotion(v).spawn(level, c.x + rand(-0.2, 0.2), c.y + rand(-height * 0.4, height * 0.4), c.z + rand(-0.2, 0.2));
            }
            for (int i = 0; i < 10; i++) solid(GRIT, new Color(60, 60, 66), 0.25f, 0.1f, 18, 0.6f).setMotion(fwd.scale(rand(-0.15, 0.15)).add(0, rand(0, 0.06), 0))
                    .spawn(level, feet.x, feet.y + 0.2, feet.z);
            shake(c, 0.35f, 8, 14);
        });
    }

    /** A spray of steel balls: chrome beads with short streaks behind them, pinging off whatever they hit. */
    static void ballRush(ClientLevel level, Vec3 eye, Vec3 look, float range) {
        Entity caster = CastWindups.casterNear(eye.add(0, 0.25, 0));
        int wait = CastWindups.releaseDelay(caster);
        if (wait > 0) {   // thrown on the punch, from the fist
            ClientFx.later(wait, () -> ballRushFrom(level, caster != null ? HandTracker.hand(caster, true, 1f) : eye, look, range));
            return;
        }
        ballRushFrom(level, caster != null ? HandTracker.hand(caster, true, 1f) : eye, look, range);
    }

    static void ballRushFrom(ClientLevel level, Vec3 hand, Vec3 look, float range) {
        Vec3 d = look.normalize();
        Vec3 right = Math.abs(d.y) > 0.95 ? new Vec3(1, 0, 0) : d.cross(new Vec3(0, 1, 0)).normalize(), up = right.cross(d).normalize();
        int n = com.jacob.jjk.innate.IdleDeathGamble.BALLS;
        Vec3[] dirs = new Vec3[n];
        float[] len = new float[n];
        for (int i = 0; i < n; i++) {
            double a = i == 0 ? 0 : (i - 1) * Mth.TWO_PI / (n - 1);
            double sp = i == 0 ? 0 : Math.toRadians(com.jacob.jjk.innate.IdleDeathGamble.BALL_SPREAD) * (0.55 + 0.45 * ((i % 2) == 0 ? 1 : 0.6));
            dirs[i] = d.add(right.scale(Math.cos(a) * Math.tan(sp))).add(up.scale(Math.sin(a) * Math.tan(sp))).normalize();
            var hit = level.clip(new net.minecraft.world.level.ClipContext(hand, hand.add(dirs[i].scale(range)), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
            len[i] = hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? range : (float) hit.getLocation().distanceTo(hand);
        }
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > 12) return false;
            for (int i = 0; i < n; i++) {
                float travel = Math.min(len[i], a * 2.6f);
                if (travel >= len[i] && a * 2.6f > len[i] + 3) continue;
                Vec3 at = hand.add(dirs[i].scale(travel));
                Orbs.darkSphere(ps, cam, at, 0.11f, STEEL, 1f, Orbs.WHITE, 0, 0);
                Orbs.sphere(ps, cam, at.add(-0.03, 0.04, 0), 0.05f, Color.WHITE, 0.8f, Orbs.WHITE, 0, 0);   // the glint
                Orbs.tube(ps, cam, hand.add(dirs[i].scale(Math.max(0, travel - 1.2f))), at, 0.01f, 0.05f, STEEL, 0.35f, true, Orbs.WHITE, 0);
            }
            return true;
        });
        for (int i = 0; i < n; i++) {
            int idx = i;
            later(Math.max(1, (int) (len[i] / 2.6f)), () -> {
                Vec3 at = hand.add(dirs[idx].scale(len[idx]));
                for (int k = 0; k < 5; k++) spark(Color.WHITE, STEEL, 0.25f, 0.03f, 5).setMotion(randDir().scale(0.3)).spawn(level, at.x, at.y, at.z);
            });
        }
        for (int i = 0; i < 8; i++) solid(STEEL, GRIT, 0.08f, 0f, 8, 0.8f).setMotion(d.add(randDir().scale(0.4)).normalize().scale(0.2)).spawn(level, hand.x, hand.y, hand.z);
    }

    /** The jackpot: a gold ring blasting out, confetti and coins showering down, a column of green light. */
    static void jackpotBurst(ClientLevel level, Entity e) {
        Vec3 c = e.position().add(0, e.getBbHeight() * 0.5, 0);
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > 40 || e.isRemoved()) return false;
            Vec3 at = e.getPosition(pt).add(0, e.getBbHeight() * 0.5, 0);
            float f = Ease.outExpo(a / 20f), fade = 1 - a / 40f;
            Orbs.disc(ps, cam, at.add(0, -0.8, 0), new Vec3(0, 1, 0), 9 * f - 0.6f, 9 * f, GOLD, 0.7f * fade, true);
            Orbs.ring(ps, cam, at, new Vec3(0, 1, 0), 6 * f, 0.15f, GOLD, 0.9f * fade, time * 3, 0);
            Orbs.tube(ps, cam, at.add(0, -1, 0), at.add(0, 18 * f, 0), 0.9f * fade, 0.2f * fade, GREEN, 0.4f * fade, true, Orbs.CLOUD, -time * 3);
            Orbs.sphere(ps, cam, at, 1.6f * (1 - f) + 0.6f, GOLD, 0.6f * fade, Orbs.CLOUD, time * 2, 0);
            return true;
        });
        Color[] neon = DomainFx.NEON;
        for (int i = 0; i < 120; i++) {
            Color col = neon[i % 4];
            Vec3 v = new Vec3(rand(-0.4, 0.4), rand(0.4, 0.9), rand(-0.4, 0.4));
            solid(col, col, 0.1f, 0.08f, 50 + RR().nextInt(30), 1f).setGravity(0.6f).setMotion(v).spawn(level, c.x, c.y, c.z);
        }
        for (int i = 0; i < 30; i++) star(GOLD, new Color(255, 160, 40), 0.25f, 30).setMotion(randDir().scale(0.3).add(0, 0.2, 0)).spawn(level, c.x, c.y, c.z);
        shake(c, 0.6f, 20, 24);
    }

    /** While the jackpot runs: gold and green motes spiralling up round the body. */
    static void jackpotAura(ClientLevel level, Entity e, float left) {
        if (InnateMeshes.firstPerson(e) && RR().nextFloat() < 0.6f) return;   // keep your own view mostly clear
        for (int i = 0; i < 4; i++) {
            double a = RR().nextDouble() * Mth.TWO_PI, r = rand(0.5, 0.9);
            Color col = i % 2 == 0 ? GOLD : GREEN;
            glow(col, new Color(40, 90, 50), (float) rand(0.08, 0.16), 0f, 24, 0.9f).setMotion(-Math.sin(a) * 0.05, rand(0.05, 0.1), Math.cos(a) * 0.05)
                    .spawn(level, e.getX() + Math.cos(a) * r, e.getY() + rand(0, 0.6), e.getZ() + Math.sin(a) * r);
        }
        if (RR().nextFloat() < 0.3f) star(GOLD, GOLD, 0.15f, 16).setMotion(0, 0.08, 0).spawn(level, e.getX() + rand(-0.5, 0.5), e.getY() + rand(1, 2), e.getZ() + rand(-0.5, 0.5));
    }

    static java.util.Random RR() {
        return ElementFx.RR;
    }

    private GambleFx() {}
}
