package com.jacob.jjk.client.fx;

import com.jacob.jjk.fx.FxType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.awt.Color;

import static com.jacob.jjk.client.fx.ClientFx.*;

/** Effects for Cursed Speech, Boogie Woogie and Blood Manipulation. */
final class InnateFx {
    static final Color VOICE = new Color(214, 190, 255), VOICE_DEEP = new Color(110, 60, 200), VOICE_RED = new Color(255, 80, 90);
    static final Color BLOOD = new Color(170, 12, 24), BLOOD_DARK = new Color(70, 0, 8), BLOOD_HI = new Color(255, 70, 70);

    static void handle(ClientLevel level, FxType type, Vec3 pos, Vec3 dir, float param, Entity e) {
        switch (type) {
            case SPEECH -> speech(level, pos, dir, (int) param, e);
            case COUGH -> { if (e != null) cough(level, e); }
            case TWIST -> twist(level, pos, param);
            case CLAP -> { if (e != null) clap(level, e); }
            case SWAP -> swap(level, pos, pos.add(dir));
            case BOOGIE_MARK -> mark(level, (int) param);
            case BLOOD_CHARGE -> { if (e != null) bloodCharge(level, e, (int) param); }
            case BLOOD_BEAM -> bloodBeam(level, pos, dir);
            case GRANITE_BEAM -> graniteBeam(level, pos, dir, param);
            case SUPERNOVA_ORBS -> { if (e != null) orbs(level, e, (int) param); }
            case SUPERNOVA_BURST -> burst(level, pos, param);
            case RED_SCALE -> { if (e != null) redScale(level, e, param > 0); }
            default -> {}
        }
    }

    /** The command rolls out as rings of sound; the heavier the word, the darker and bigger. */
    static void speech(ClientLevel level, Vec3 mouth, Vec3 dir, int cmd, Entity speaker) {
        Vec3 d = dir.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : dir.normalize();
        boolean self = speaker != null && speaker == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson();
        float heavy = Mth.clamp(cmd / 9f, 0f, 1f);
        Color c0 = cmd == 9 ? new Color(40, 0, 10) : heavy > 0.6f ? VOICE_RED : VOICE;
        Color c1 = cmd == 9 ? VOICE_RED : VOICE_DEEP;
        InnateMeshes.speech(mouth, d, cmd, self);
        if (!self) for (int i = 0; i < 6; i++) spark(WHITE, c0, 0.3f, 0.03f, 5).setMotion(d.scale(0.4).add(randDir().scale(0.1))).spawn(level, mouth.x, mouth.y, mouth.z);
        if (speaker == Minecraft.getInstance().player) shake(mouth, 0.08f + heavy * 0.25f, 6, 8);
    }

    static void cough(ClientLevel level, Entity e) {
        Vec3 m = e.getEyePosition().add(0, -0.2, 0).add(e.getLookAngle().scale(firstPersonSelf(e) ? 0.9 : 0.35));
        for (int i = 0; i < 5; i++) {
            var p = solid(new Color(150, 20, 30), BLOOD_DARK, 0.06f, 0f, 14, 0.9f);
            p.setGravity(0.5f);
            p.setMotion(e.getLookAngle().scale(0.08).add(randDir().scale(0.04))).spawn(level, m.x, m.y, m.z);
        }
        for (int i = 0; i < 3; i++) solid(new Color(220, 220, 225), new Color(160, 160, 170), 0.12f, 0.2f, 10, 0.35f)
                .setMotion(e.getLookAngle().scale(0.05).add(randDir().scale(0.02))).spawn(level, m.x, m.y, m.z);
    }

    /** "Get twisted" / "Die": the body wrenched around by an unseen force. */
    static void twist(ClientLevel level, Vec3 c, float h) {
        for (int k = 0; k < 6; k++) {
            int kk = k;
            later(k, () -> {
                for (int i = 0; i < 10; i++) {
                    double a = i * Math.PI * 2 / 10 + kk * 0.7;
                    double y = (i / 10.0 - 0.5) * h;
                    double r = 0.6 - kk * 0.07;
                    spark(VOICE, VOICE_DEEP, 0.35f, 0.04f, 5).setMotion(-Math.sin(a) * 0.25, 0.02, Math.cos(a) * 0.25)
                            .spawn(level, c.x + Math.cos(a) * r, c.y + y, c.z + Math.sin(a) * r);
                }
            });
        }
        for (int i = 0; i < 8; i++) {
            var p = solid(BLOOD, BLOOD_DARK, 0.1f, 0f, 16, 0.9f);
            p.setGravity(0.6f);
            p.setMotion(randDir().scale(0.15)).spawn(level, c.x, c.y, c.z);
        }
    }

    /** A clap: a ring of displaced cursed energy from the hands. */
    static void clap(ClientLevel level, Entity e) {
        boolean self = firstPersonSelf(e);
        Vec3 look = e.getLookAngle();
        Vec3 hands = e.getEyePosition().add(0, -0.45, 0).add(look.scale(self ? 1.0 : 0.55));
        Vec3[] b = basis(look);
        InnateMeshes.clap(e);
        later(2, () -> {   // lands with the hands meeting in the animation
            for (int i = 0; i < 6; i++) spark(WHITE, GOLD, 0.25f, 0.03f, 4).setMotion(randDir().scale(0.2)).spawn(level, hands.x, hands.y, hands.z);
            if (e == Minecraft.getInstance().player) shake(hands, 0.12f, 4, 6);
        });
    }

    /** Two flashes where two things just traded places. */
    static void swap(ClientLevel level, Vec3 a, Vec3 b) {
        InnateMeshes.swap(a, b);
        for (Vec3 at : new Vec3[]{a, b}) {
            glow(WHITE, new Color(255, 200, 120), 1.1f, 0f, 6, 0.5f).spawn(level, at.x, at.y, at.z);
            for (int i = 0; i < 16; i++) {
                double ang = i * Math.PI * 2 / 16;
                solid(new Color(255, 230, 190), new Color(200, 140, 60), 0.09f, 0f, 10, 0.8f)
                        .setMotion(Math.cos(ang) * 0.12, 0.02, Math.sin(ang) * 0.12).spawn(level, at.x, at.y - 0.6, at.z);
            }
            for (int i = 0; i < 8; i++) spark(WHITE, GOLD, 0.4f, 0.03f, 5).setMotion(randDir().scale(0.18)).spawn(level, at.x, at.y, at.z);
        }
    }

    /** Only the marker sees it: a small gold diamond above the marked thing. */
    static void mark(ClientLevel level, int id) {
        InnateMeshes.mark(id);
    }

    static Vec3 palms(Entity e) {
        return HandTracker.palms(e, 1f);
    }

    /** Blood drawn in from the body and pressed into a bead between the palms. */
    static void bloodCharge(ClientLevel level, Entity e, int ticks) {
        InnateMeshes.bead(e, ticks);
        for (int k = 0; k < ticks; k += 2) {
            int kk = k;
            later(k, () -> {
                if (!e.isAlive()) return;
                Vec3 c = palms(e);
                float f = (kk + 2f) / ticks;
                for (int i = 0; i < 6; i++) {
                    Vec3 from = c.add(randDir().scale(0.9 - f * 0.4));
                    solid(BLOOD_HI, BLOOD, 0.07f, 0.02f, 4, 0.95f).setMotion(c.subtract(from).scale(0.25)).spawn(level, from.x, from.y, from.z);
                }

            });
        }
    }

    /** Piercing Blood: a dense, fast line of blood, a mist along it, a splash where it ends. */
    /** JJK Additions: raw cursed energy, a white core in a rough blue-grey sheath. */
    static void graniteBeam(ClientLevel level, Vec3 from, Vec3 dir, float r) {
        double len = dir.length();
        if (len < 0.1) return;
        Vec3 d = dir.normalize();
        Color core = new Color(240, 248, 255), sheath = new Color(90, 150, 230), stone = new Color(130, 138, 150);
        for (double t = 0; t < len; t += 0.4) {
            Vec3 at = from.add(d.scale(t));
            glow(core, sheath, r * 1.6f, 0f, 7, 0.8f).spawn(level, at.x, at.y, at.z);
            Vec3 off = at.add(randDir().scale(r));
            if (Math.random() < 0.5) solid(stone, sheath, 0.08f, 0f, 14, 0.8f).setMotion(randDir().scale(0.05)).spawn(level, off.x, off.y, off.z);
        }
        Vec3 end = from.add(dir);
        glow(core, sheath, r * 4f, 0f, 9, 0.8f).spawn(level, end.x, end.y, end.z);
        shake(from, 0.2f + r * 0.3f, 7, 14);
    }

    static void bloodBeam(ClientLevel level, Vec3 from, Vec3 dir) {
        double len = dir.length();
        if (len < 0.1) return;
        Vec3 d = dir.normalize();
        InnateMeshes.beam(from, dir);
        for (double t = 0; t < len; t += 0.3) {
            Vec3 at = from.add(d.scale(t));
            if (Math.random() < 0.3) solid(BLOOD, BLOOD_DARK, 0.06f, 0f, 16, 0.6f).setMotion(randDir().scale(0.02)).spawn(level, at.x, at.y, at.z);
        }
        Vec3 end = from.add(dir);
        for (int i = 0; i < 14; i++) {
            var p = solid(BLOOD, BLOOD_DARK, (float) rand(0.06, 0.13), 0f, 20, 0.95f);
            p.setGravity(0.6f);
            p.setMotion(randDir().scale(0.18).subtract(d.scale(0.1))).spawn(level, end.x, end.y, end.z);
        }
        glow(BLOOD_HI, BLOOD, 0.5f, 0f, 4, 0.5f).spawn(level, from.x, from.y, from.z);
        shake(from, 0.15f, 5, 10);
    }

    /** Supernova: eight beads of blood circling the body, growing until they burst. */
    static void orbs(ClientLevel level, Entity e, int ticks) {
        InnateMeshes.orbs(e, ticks);
    }

    static void burst(ClientLevel level, Vec3 c, float r) {
        InnateMeshes.burst(c, r);
        for (int i = 0; i < 40; i++) {
            var p = solid(BLOOD, BLOOD_DARK, (float) rand(0.05, 0.12), 0f, 24, 0.95f);
            p.setGravity(0.5f);
            p.setMotion(randDir().scale(0.3).add(0, 0.1, 0)).spawn(level, c.x, c.y, c.z);
        }
        glow(BLOOD_HI, BLOOD, 2.0f, 0f, 6, 0.5f).spawn(level, c.x, c.y, c.z);
        shake(c, 0.35f, 10, 14);
    }

    /** Flowing Red Scale: a red flush, and veins of red light flickering over the body while it lasts. */
    static void redScale(ClientLevel level, Entity e, boolean start) {
        Vec3 c = e.position().add(0, e.getBbHeight() * 0.55, 0);
        if (start) {
            InnateMeshes.redScale(e, com.jacob.jjk.innate.BloodManipulation.SCALE_TICKS);
            glow(BLOOD_HI, BLOOD, 1.4f, 0f, 10, 0.6f).spawn(level, c.x, c.y, c.z);
            for (int i = 0; i < 20; i++) spark(BLOOD_HI, BLOOD, 0.5f, 0.04f, 8).setMotion(randDir().scale(0.3)).spawn(level, c.x, c.y, c.z);
            if (e == Minecraft.getInstance().player) shake(c, 0.3f, 10, 8);
            return;
        }
        if (firstPersonSelf(e)) return;
        for (int i = 0; i < 3; i++) {
            Vec3 at = e.position().add(rand(-0.3, 0.3), rand(0.2, e.getBbHeight() - 0.2), rand(-0.3, 0.3));
            spark(BLOOD_HI, BLOOD, 0.25f, 0.025f, 5).setMotion(0, 0.06, 0).spawn(level, at.x, at.y, at.z);
        }
        glow(BLOOD_HI, BLOOD, 0.5f, 0f, 6, 0.18f).spawn(level, c.x, c.y, c.z);
    }

    private InnateFx() {}
}
