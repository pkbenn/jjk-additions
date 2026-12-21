package com.jacob.jjk.client.fx;

import com.jacob.jjk.fx.FxType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.awt.Color;
import java.util.HashMap;
import java.util.Map;

import static com.jacob.jjk.client.fx.ClientFx.*;

/**
 * Reverse Cursed Technique: negative energy turned over into positive. A dark ring and a bright one wheel round the
 * body in opposite directions and fold into each other in pulses of warm light; motes of it rise off the skin.
 * Put out, it's a soft stream of light from the hand; into a curse, it burns white.
 */
public final class RctFx {
    static final Color GOLD = new Color(255, 214, 140), WARM = new Color(255, 240, 210), NEG = new Color(30, 34, 70), WHITE = new Color(255, 252, 244);

    static final class Channel {
        boolean on = true;
        int mode;      // 1 heal, 2 burn
        int target = -1;
    }

    static final Map<Integer, Channel> ACTIVE = new HashMap<>();

    public static void handle(ClientLevel level, FxType type, Vec3 dir, float param, Entity e) {
        if (e == null) return;
        if (type == FxType.RCT_AWAKEN) {
            awaken(level, e);
            return;
        }
        Channel c = ACTIVE.get(e.getId());
        if (param <= 0) {
            if (c != null) c.on = false;
            ACTIVE.remove(e.getId());
            return;
        }
        if (c != null) {   // just a change of target
            c.mode = (int) param;
            c.target = (int) dir.x;
            return;
        }
        c = new Channel();
        c.mode = (int) param;
        c.target = (int) dir.x;
        ACTIVE.put(e.getId(), c);
        draw(level, e, c);
        for (int i = 0; i < 18; i++) glow(GOLD, WARM, 0.2f, 0f, 20, 0.9f).setMotion(randDir().scale(0.12)).spawn(level, e.getX(), e.getY() + 1, e.getZ());
    }

    static void draw(ClientLevel level, Entity e, Channel c) {
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Orbs.add((ps, cam, pt, time) -> {
            if (!c.on || e.isRemoved()) return false;
            float a = clk.age(time);
            float in = Ease.outBack(a / 8f);
            Vec3 feet = e.getPosition(pt);
            boolean self = firstPersonSelf(e);
            float beat = (a % 20) / 20f;   // a pulse of light every second
            Entity t = c.target >= 0 ? level.getEntity(c.target) : null;
            if (!self) {
                Vec3 waist = feet.add(0, e.getBbHeight() * 0.5, 0);
                float r = (0.75f + 0.12f * Mth.sin(a * 0.3f)) * in;
                Orbs.ring(ps, cam, waist.add(0, 0.25 * Mth.sin(a * 0.15f), 0), new Vec3(0.15, 1, 0), r, 0.035f, NEG, 0.9f, -time * 4, 0);
                Orbs.ring(ps, cam, waist.add(0, -0.25 * Mth.sin(a * 0.15f), 0), new Vec3(-0.15, 1, 0), r, 0.04f, GOLD, 0.95f, time * 4, 0);
                Orbs.halo(ps, cam, waist.add(0, 0.2, 0), 0.45f * in, GOLD, 0.05f + 0.07f * (1 - beat), 2);
            }
            Orbs.ring(ps, cam, feet.add(0, 0.04, 0), new Vec3(0, 1, 0), 0.4f + Ease.outExpo(beat) * 1.8f, 0.04f, GOLD, (1 - beat) * 0.8f, 0, 0);
            if (t != null && t.isAlive()) {   // put out: a stream of light into them
                Vec3 hand = e.getPosition(pt).add(e.getViewVector(pt).scale(0.5)).add(0, e.getBbHeight() * 0.7, 0);
                Vec3 into = t.getPosition(pt).add(0, t.getBbHeight() * 0.55, 0);
                boolean burn = c.mode == 2;
                Color col = burn ? WHITE : GOLD;
                Orbs.tube(ps, cam, hand, into, 0.06f, 0.14f, col, 0.75f, true, Orbs.CLOUD, -time * 6);
                Orbs.tube(ps, cam, hand, into, 0.02f, 0.05f, WHITE, 0.9f, true, Orbs.WHITE, 0);
                Orbs.halo(ps, cam, into, t.getBbWidth() * 0.5f + 0.2f, col, burn ? 0.12f : 0.08f, 2);
                if (burn) Orbs.sphere(ps, cam, into, t.getBbWidth() * 0.45f * (1 + 0.15f * Mth.sin(a * 1.7f)), WHITE, 0.12f, Orbs.SWIRL, time * 3, time);
            }
            return true;
        });
    }

    /** Every client tick: light coming off whoever's channelling, and off what they're pouring it into. */
    public static void tick(ClientLevel level) {
        ACTIVE.entrySet().removeIf(en -> !en.getValue().on || level.getEntity(en.getKey()) == null);
        for (var en : ACTIVE.entrySet()) {
            Entity e = level.getEntity(en.getKey());
            Channel c = en.getValue();
            if (e == null) continue;
            boolean self = firstPersonSelf(e);
            for (int i = 0; i < 2; i++) {   // (round your own body in first person, only low and out to the sides, clear of the camera)
                double ang = rand(0, Math.PI * 2), r = self ? rand(0.7, 1.2) : rand(0, 0.45);
                glow(GOLD, WARM, (float) rand(0.08, 0.16), 0f, self ? 16 : 30, 0.85f).setMotion(rand(-0.01, 0.01), rand(0.03, 0.07), rand(-0.01, 0.01))
                        .spawn(level, e.getX() + Math.cos(ang) * r, e.getY() + (self ? rand(0.1, 0.6) : rand(0.1, e.getBbHeight())), e.getZ() + Math.sin(ang) * r);
            }
            Entity t = c.target >= 0 ? level.getEntity(c.target) : null;
            if (t != null) {
                if (c.mode == 2) {   // the curse burning away
                    for (int i = 0; i < 3; i++) glow(WHITE, new Color(255, 200, 120), (float) rand(0.15, 0.3), 0f, 14, 0.9f).setMotion(rand(-0.03, 0.03), rand(0.05, 0.12), rand(-0.03, 0.03))
                            .spawn(level, t.getX() + rand(-0.5, 0.5) * t.getBbWidth(), t.getY() + rand(0, t.getBbHeight()), t.getZ() + rand(-0.5, 0.5) * t.getBbWidth());
                    dark(0.3f, 0.6f, 25, 0.5f).setMotion(0, 0.06, 0).spawn(level, t.getX(), t.getY() + t.getBbHeight(), t.getZ());
                } else glow(GOLD, WARM, 0.12f, 0f, 24, 0.8f).setMotion(0, 0.05, 0).spawn(level, t.getX() + rand(-0.4, 0.4), t.getY() + rand(0, t.getBbHeight()), t.getZ() + rand(-0.4, 0.4));
            }
        }
    }

    /** It clicks: a flash, rings of light, the dark ring and the bright one meeting for the first time. */
    static void awaken(ClientLevel level, Entity e) {
        Vec3 c = e.position().add(0, e.getBbHeight() * 0.5, 0);
        if (e == Minecraft.getInstance().player) com.jacob.jjk.client.ClientDomain.awakenFlash();
        InnateMeshes.Clock clk = new InnateMeshes.Clock();
        Orbs.add((ps, cam, pt, time) -> {
            float a = clk.age(time);
            if (a > 40) return false;
            float f = a / 40f;
            float meet = Ease.inOutSine(Math.min(1, a / 14f));
            if (a < 16) {
                Orbs.ring(ps, cam, c.add(0, 1.2 * (1 - meet), 0), new Vec3(0, 1, 0), 1.6f - meet, 0.06f, NEG, 0.95f, -time * 6, 0);
                Orbs.ring(ps, cam, c.add(0, -1.2 * (1 - meet), 0), new Vec3(0, 1, 0), 1.6f - meet, 0.07f, GOLD, 0.95f, time * 6, 0);
            }
            if (a >= 14) {
                float g = (a - 14) / 26f;
                Orbs.sphere(ps, cam, c, 0.3f + 3.5f * Ease.outExpo(g), WARM, (1 - g) * 0.7f, Orbs.CLOUD, time, 0);
                Orbs.ring(ps, cam, e.position().add(0, 0.1, 0), new Vec3(0, 1, 0), 0.5f + Ease.outExpo(g) * 9, 0.12f, GOLD, (1 - g), 0, 0);
                Orbs.tube(ps, cam, e.position(), e.position().add(0, 24 * Ease.outExpo(g), 0), 0.5f * (1 - g), 0.1f * (1 - g), GOLD, (1 - g), true, Orbs.WHITE, 0);
            }
            return true;
        });
        later(14, () -> {
            for (int i = 0; i < 50; i++) glow(GOLD, WARM, 0.3f, 0f, 30, 0.9f).setMotion(randDir().scale(0.3)).spawn(level, c.x, c.y, c.z);
            shake(c, 0.5f, 14, 16);
        });
    }

    private RctFx() {}
}
