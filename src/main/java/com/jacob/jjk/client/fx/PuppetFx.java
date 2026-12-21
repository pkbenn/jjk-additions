package com.jacob.jjk.client.fx;

import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.puppet.MechEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.awt.Color;

import static com.jacob.jjk.client.fx.ClientFx.*;

/** Puppet Manipulation: puppets unfolding and breaking, the cannon, and the mech. Cursed energy runs blue here. */
final class PuppetFx {
    static final Color CE = new Color(110, 190, 255), CE_CORE = new Color(230, 250, 255), CE_DEEP = new Color(30, 70, 200);
    static final Color WOOD = new Color(70, 40, 36), IRON = new Color(60, 62, 70), DUST = new Color(120, 112, 100), DUST_DARK = new Color(70, 64, 58);

    static void handle(ClientLevel level, FxType type, Vec3 pos, Vec3 dir, float param, Entity e) {
        switch (type) {
            case PUPPET_DEPLOY -> deploy(level, pos, param > 0);
            case PUPPET_SHOT -> shot(level, pos, dir, param);
            case PUPPET_BREAK -> shatter(level, pos);
            case CANNON_CHARGE -> { if (e != null) charge(e, param); }
            case CANNON_BEAM -> beam(level, pos, dir, param >= 1000 ? param - 1000 : param, param >= 1000);
            case MECH_ASSEMBLE -> {
                if (param < 0) apart(level, pos);
                else if (e != null) assemble(e, (int) param);
            }
            case MECH_PUNCH -> punch(level, pos, dir);
            case MECH_STOMP -> stomp(level, pos, param);
            case MECH_STEP -> step(level, pos);
            case MECH_WRECK -> wreck(level, pos);
            default -> {}
        }
    }

    /** Strings of cursed energy pulling it upright out of a heap, or letting it drop and fold away. */
    static void deploy(ClientLevel level, Vec3 p, boolean in) {
        for (int i = 0; i < 26; i++) {
            double a = i * Math.PI * 2 / 26;
            Vec3 o = new Vec3(Math.cos(a) * 0.9, 0.05, Math.sin(a) * 0.9);
            spark(CE_CORE, CE, 0.5f, 0.06f, 10).setMotion(new Vec3(-o.x * 0.08, in ? 0.25 : 0.05, -o.z * 0.08)).spawn(level, p.x + o.x, p.y + o.y, p.z + o.z);
        }
        for (int i = 0; i < 6; i++) {   // the strings: thin lines rising from the body
            double x = p.x + rand(-0.4, 0.4), z = p.z + rand(-0.4, 0.4);
            for (double y = 0; y < 3.5; y += 0.25)
                glow(CE, CE_DEEP, 0.08f, 0f, 10 + (int) (y * 3), 0.7f).spawn(level, x, p.y + 0.6 + y, z);
        }
        glow(CE_CORE, CE, 0.9f, 0f, 10, 0.5f).spawn(level, p.x, p.y + 0.9, p.z);
        if (!in) for (int i = 0; i < 8; i++) solid(WOOD, IRON, 0.25f, 0f, 14, 0.9f).setMotion(randDir().scale(0.08).add(0, 0.05, 0)).spawn(level, p.x, p.y + 0.8, p.z);
    }

    static void shot(ClientLevel level, Vec3 from, Vec3 dir, float len) {
        Vec3 d = dir.normalize();
        for (double s = 0; s <= len; s += 0.35) {
            Vec3 q = from.add(d.scale(s));
            glow(CE_CORE, CE, 0.22f, 0f, 6, 0.9f).spawn(level, q.x, q.y, q.z);
        }
        Vec3 end = from.add(d.scale(len));
        for (int i = 0; i < 10; i++) spark(CE_CORE, CE, 0.6f, 0.06f, 8).setMotion(randDir().scale(0.3)).spawn(level, end.x, end.y, end.z);
        glow(CE_CORE, CE, 0.8f, 0f, 6, 0.9f).spawn(level, from.x, from.y, from.z);
    }

    static void shatter(ClientLevel level, Vec3 c) {
        for (int i = 0; i < 22; i++)
            solid(i % 3 == 0 ? IRON : WOOD, DUST_DARK, (float) rand(0.15, 0.35), 0f, 18 + R.nextInt(10), 0.95f)
                    .setMotion(randDir().scale(rand(0.15, 0.35)).add(0, 0.15, 0)).spawn(level, c.x, c.y, c.z);
        for (int i = 0; i < 14; i++) spark(CE_CORE, CE_DEEP, 0.8f, 0.07f, 10).setMotion(randDir().scale(0.4)).spawn(level, c.x, c.y, c.z);
        glow(CE_CORE, CE_DEEP, 1.6f, 0f, 12, 0.8f).spawn(level, c.x, c.y, c.z);
    }

    /** Cursed energy drawn in to a point in front of the caster (a puppet's barrel, the mech's muzzle). */
    static void charge(Entity e, float param) {
        boolean mech = param >= 100;
        int ticks = (int) (mech ? param - 100 : param);
        for (int t = 0; t < ticks; t += 2) {
            float k = t / (float) Math.max(1, ticks);
            ClientFx.later(t, () -> {
                ClientLevel lv = Minecraft.getInstance().level;
                if (lv == null || e.isRemoved()) return;
                boolean self = e == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson();
                Vec3 at = mech && e instanceof MechEntity m ? m.muzzle()
                        : e instanceof net.minecraft.world.entity.player.Player pl ? pl.getEyePosition().add(pl.getLookAngle().scale(self ? 1.8 : 0.9)).add(0, self ? -0.5 : -0.25, 0)
                        : e.position().add(0, e.getBbHeight() * 0.62, 0).add(e.getLookAngle().scale(0.5));
                double r = mech ? 3.0 : 1.4;
                for (int i = 0; i < (mech ? 6 : 3); i++) {
                    Vec3 o = randDir().scale(r * (1 - k * 0.5));
                    spark(CE_CORE, CE, mech ? 0.9f : 0.4f, 0.06f, 8).setMotion(o.scale(-0.12)).spawn(lv, at.x + o.x, at.y + o.y, at.z + o.z);
                }
                glow(CE_CORE, CE, (mech ? 0.6f : 0.3f) * (0.4f + k), 0f, 4, 0.6f).spawn(lv, at.x, at.y, at.z);
                if (mech) shake(at, 0.15f * k, 3, 14);
            });
        }
    }

    /** The cannon's beam: a white-hot core in a sheath of blue, rings peeling off along it; a burst where it ends. */
    static void beam(ClientLevel level, Vec3 from, Vec3 dir, float len, boolean big) {
        Vec3 d = dir.normalize();
        Vec3[] b = basis(d);
        float w = big ? 1.0f : 0.4f;
        var cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        for (double s = 0; s <= len; s += big ? 0.4 : 0.3) {
            if (from.add(d.scale(s)).distanceTo(cam) < 1.5) continue;   // don't fill the caster's own view
            Vec3 q = from.add(d.scale(s));
            glow(CE_CORE, CE, w, w * 0.3f, big ? 14 : 9, 0.95f).spawn(level, q.x, q.y, q.z);
            glow(CE, CE_DEEP, w * 2.2f, 0f, big ? 12 : 7, 0.45f).spawn(level, q.x, q.y, q.z);
            if (R.nextInt(big ? 2 : 4) == 0) {
                Vec3 o = ring(b, R.nextDouble() * Math.PI * 2, w * 1.4);
                spark(CE_CORE, CE, big ? 1.4f : 0.7f, 0.06f, 8).setMotion(d.scale(big ? 1.2 : 0.7).add(o.scale(0.1))).spawn(level, q.x + o.x, q.y + o.y, q.z + o.z);
            }
        }
        for (double s = 2; s < len; s += big ? 6 : 8) {   // rings along it
            Vec3 q = from.add(d.scale(s));
            for (int i = 0; i < 16; i++) {
                Vec3 o = ring(b, i * Math.PI / 8, w * 1.6);
                glow(CE, CE_DEEP, 0.25f, 0f, 10, 0.7f).setMotion(o.scale(0.08)).spawn(level, q.x + o.x, q.y + o.y, q.z + o.z);
            }
        }
        Vec3 end = from.add(d.scale(len));
        int n = big ? 60 : 24;
        for (int i = 0; i < n; i++) {
            spark(CE_CORE, CE, big ? 2.2f : 1.0f, 0.1f, 14).setMotion(randDir().scale(rand(0.4, big ? 1.4 : 0.8))).spawn(level, end.x, end.y, end.z);
            if (i % 3 == 0) solid(DUST, DUST_DARK, (float) rand(0.5, big ? 1.6 : 0.8), 0f, 30, 0.6f).setMotion(randDir().scale(0.12).add(0, 0.06, 0)).spawn(level, end.x, end.y, end.z);
        }
        glow(CE_CORE, CE, big ? 4f : 1.8f, 0f, 12, 0.8f).spawn(level, end.x, end.y, end.z);
        if (from.distanceTo(cam) > 2) glow(CE_CORE, CE, big ? 1.8f : 0.6f, 0f, 8, 0.8f).spawn(level, from.x, from.y, from.z);
        shake(end, big ? 1.1f : 0.35f, big ? 18 : 8, big ? 40 : 16);
        if (big) shake(from, 0.6f, 10, 20);
    }

    /** Cursed energy pouring into the frame as it rises: streams spiralling in, the core catching light last. */
    static void assemble(Entity m, int ticks) {
        for (int t = 0; t < ticks; t += 2) {
            float k = t / (float) ticks;
            ClientFx.later(t, () -> {
                ClientLevel lv = Minecraft.getInstance().level;
                if (lv == null || m.isRemoved()) return;
                Vec3 c = m.position();
                for (int i = 0; i < 5; i++) {
                    double a = R.nextDouble() * Math.PI * 2, h = rand(0, 6);
                    Vec3 o = new Vec3(Math.cos(a) * 4.5, h, Math.sin(a) * 4.5);
                    Vec3 to = new Vec3(0, 3.2, 0).subtract(o);
                    spark(CE_CORE, CE, 1.0f, 0.07f, 12).setMotion(to.scale(0.08)).spawn(lv, c.x + o.x, c.y + o.y, c.z + o.z);
                }
                if (R.nextInt(3) == 0) solid(IRON, DUST_DARK, 0.4f, 0f, 16, 0.8f).setMotion(0, 0.08, 0).spawn(lv, c.x + rand(-1.5, 1.5), c.y + 0.3, c.z + rand(-1.5, 1.5));
                if (k > 0.85) glow(CE_CORE, CE, 2.0f, 0f, 6, 0.8f).spawn(lv, c.x, c.y + 3.4, c.z);
            });
        }
        ClientFx.later(ticks, () -> {
            ClientLevel lv = Minecraft.getInstance().level;
            if (lv == null || m.isRemoved()) return;
            Vec3 c = m.position();
            glow(CE_CORE, CE, 7f, 0f, 14, 0.7f).spawn(lv, c.x, c.y + 3.4, c.z);
            ringOut(lv, c.add(0, 0.2, 0), 5, DUST, 32);
            shake(c, 0.6f, 12, 24);
        });
    }

    /** Out of power, it comes apart: plates dropping, the last of the energy drifting off. */
    static void apart(ClientLevel level, Vec3 c) {
        for (int i = 0; i < 40; i++) {
            Vec3 o = new Vec3(rand(-1.5, 1.5), rand(0, 5), rand(-1.5, 1.5));
            solid(IRON, DUST_DARK, (float) rand(0.3, 0.7), 0f, 24, 0.9f).setMotion(randDir().scale(0.05).add(0, -0.05, 0)).spawn(level, c.x + o.x, c.y + o.y, c.z + o.z);
            if (i % 2 == 0) glow(CE, CE_DEEP, 0.5f, 0f, 30, 0.6f).setMotion(0, 0.06, 0).spawn(level, c.x + o.x, c.y + o.y, c.z + o.z);
        }
    }

    static void punch(ClientLevel level, Vec3 at, Vec3 dir) {
        Vec3 d = dir.normalize();
        Vec3[] b = basis(d);
        for (int i = 0; i < 28; i++) {   // the shockwave ring the fist punches through
            Vec3 o = ring(b, i * Math.PI * 2 / 28, 1.0);
            glow(CE_CORE, CE, 0.5f, 0f, 10, 0.8f).setMotion(o.scale(0.45).add(d.scale(0.2))).spawn(level, at.x, at.y, at.z);
        }
        for (int i = 0; i < 30; i++) spark(CE_CORE, CE, 1.4f, 0.09f, 10).setMotion(d.scale(0.8).add(randDir().scale(0.6))).spawn(level, at.x, at.y, at.z);
        for (int i = 0; i < 14; i++) solid(DUST, DUST_DARK, (float) rand(0.6, 1.2), 0f, 28, 0.6f).setMotion(randDir().scale(0.12)).spawn(level, at.x, at.y - 1.5, at.z);
        glow(CE_CORE, CE, 1.6f, 0f, 7, 0.6f).spawn(level, at.x, at.y, at.z);
        shake(at, 0.9f, 12, 24);
    }

    static void stomp(ClientLevel level, Vec3 c, float radius) {
        ringOut(level, c.add(0, 0.15, 0), radius, DUST, 56);
        for (int i = 0; i < 40; i++) {
            double a = R.nextDouble() * Math.PI * 2, r = rand(0.5, radius);
            solid(DUST, DUST_DARK, (float) rand(0.5, 1.2), 0f, 30, 0.7f).setMotion(Math.cos(a) * 0.08, rand(0.08, 0.25), Math.sin(a) * 0.08)
                    .spawn(level, c.x + Math.cos(a) * r, c.y + 0.2, c.z + Math.sin(a) * r);
        }
        for (int i = 0; i < 36; i++) {
            double a = i * Math.PI * 2 / 36;
            glow(CE, CE_DEEP, 0.6f, 0f, 14, 0.7f).setMotion(Math.cos(a) * 0.55, 0.02, Math.sin(a) * 0.55).spawn(level, c.x, c.y + 0.3, c.z);
        }
        shake(c, 1.2f, 16, radius * 5);
    }

    static void step(ClientLevel level, Vec3 c) {
        for (int i = 0; i < 6; i++)
            solid(DUST, DUST_DARK, (float) rand(0.4, 0.8), 0f, 20, 0.5f).setMotion(randDir().multiply(0.08, 0, 0.08).add(0, 0.03, 0)).spawn(level, c.x + rand(-1.4, 1.4), c.y + 0.1, c.z + rand(-1.4, 1.4));
        shake(c, 0.25f, 5, 14);
    }

    static void wreck(ClientLevel level, Vec3 c) {
        for (int i = 0; i < 70; i++) {
            spark(CE_CORE, CE, 2.0f, 0.12f, 16).setMotion(randDir().scale(rand(0.5, 1.5))).spawn(level, c.x, c.y, c.z);
            if (i % 2 == 0) solid(IRON, DUST_DARK, (float) rand(0.4, 1.0), 0f, 40, 0.95f).setMotion(randDir().scale(rand(0.2, 0.6)).add(0, 0.25, 0)).spawn(level, c.x, c.y, c.z);
            if (i % 3 == 0) dark((float) rand(1.5, 3.0), 0.5f, 50, 0.7f).setMotion(randDir().scale(0.05).add(0, 0.08, 0)).spawn(level, c.x, c.y, c.z);
        }
        glow(CE_CORE, CE, 9f, 0f, 16, 0.9f).spawn(level, c.x, c.y, c.z);
        shake(c, 1.6f, 24, 48);
    }

    static void ringOut(ClientLevel level, Vec3 c, double radius, Color col, int n) {
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n;
            solid(col, DUST_DARK, 0.9f, 0f, 22, 0.7f).setMotion(Math.cos(a) * radius * 0.09, 0.04, Math.sin(a) * radius * 0.09).spawn(level, c.x, c.y, c.z);
        }
    }

    private PuppetFx() {}
}
