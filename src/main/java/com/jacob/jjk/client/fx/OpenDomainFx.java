package com.jacob.jjk.client.fx;

import com.jacob.jjk.domain.DomainType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.awt.Color;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * A Perfected domain opened without a barrier: no dome, just the domain spilling out over the real world. A glowing
 * boundary ring in the domain's colours, a low shimmering band where the domain's edge meets the ground, a tinted pool
 * of light across its whole area and motes drifting up through it. The server re-sends it every couple of seconds with
 * the ticks left, so people who walk up late see it too; ticks &lt; 0 ends it.
 */
public final class OpenDomainFx {
    static final Random R = new Random();

    static final class Field {
        Vec3 c;
        float r, endAt, startAt;
        Color wall, accent;
        boolean ending;
    }

    static final Map<Long, Field> FIELDS = new HashMap<>();

    private OpenDomainFx() {}

    static long key(Vec3 c) {
        return (Math.round(c.x) * 31_000_003L) ^ (Math.round(c.z) * 7919L) ^ Math.round(c.y);
    }

    /** pos = centre, dir.x = radius, dir.y = DomainType ordinal, param = ticks left (negative: it collapses). */
    public static void field(ClientLevel level, Vec3 c, float r, int typeOrdinal, int ticksLeft) {
        long k = key(c);
        Field f = FIELDS.get(k);
        float now = (float) (System.nanoTime() / 1e9);
        if (ticksLeft < 0) {
            if (f != null) { f.ending = true; f.endAt = now + 0.8f; }
            return;
        }
        if (f != null) {
            f.endAt = now + ticksLeft / 20f;
            return;
        }
        DomainType t = DomainType.values()[Mth.clamp(typeOrdinal, 0, DomainType.values().length - 1)];
        Field n = new Field();
        n.c = c;
        n.r = r;
        n.startAt = now;
        n.endAt = now + ticksLeft / 20f;
        n.wall = new Color(t.wall);
        n.accent = new Color(t.accent);
        FIELDS.put(k, n);
        Orbs.add((ps, cam, pt, time) -> {
            float wall = (float) (System.nanoTime() / 1e9);
            float age = wall - n.startAt, left = n.endAt - wall;
            if (left < -1) {
                FIELDS.remove(k, n);
                return false;
            }
            float in = Math.min(1, age / 1.5f), fade = Math.min(in, Math.min(1, left + 1));
            float spread = n.r * (0.25f + 0.75f * Mth.clamp(age / 1.2f, 0, 1));   // it washes outward from the caster
            Vec3 g = n.c.add(0, 0.08, 0);
            Orbs.disc(ps, cam, g, new Vec3(0, 1, 0), 0, spread, n.wall, 0.18f * fade, true);   // the ground, tinted
            Orbs.ring(ps, cam, g.add(0, 0.05, 0), new Vec3(0, 1, 0), spread, 0.45f, n.accent, 0.85f * fade, time * 0.2f, 0);
            Orbs.ring(ps, cam, g.add(0, 0.05, 0), new Vec3(0, 1, 0), spread * 0.62f, 0.2f, n.accent, 0.45f * fade, -time * 0.3f, 0);
            for (int i = 0; i < 3; i++) {   // the edge: a low band that breathes
                float h = 1.2f + 0.6f * Mth.sin(time * 1.3f + i * 2.1f);
                Orbs.tube(ps, cam, g.add(0, i * 0.7, 0), g.add(0, i * 0.7 + h, 0), spread, spread, n.accent, 0.08f * fade, true, Orbs.CLOUD, time * 0.15f + i);
            }
            if (age < 1.6f) Orbs.sphere(ps, cam, n.c.add(0, 1, 0), 1.5f + age * 6, n.accent, (1 - age / 1.6f) * 0.35f, Orbs.CLOUD, time, 0);   // the first pulse
            return true;
        });
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.position().distanceTo(c) < r + 8) ClientFx.shake(c, 0.6f, 25, r + 8);
    }

    /** Called each client tick: motes rising through every open field nearby. */
    public static void tick(ClientLevel level) {
        if (FIELDS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        for (Field f : FIELDS.values()) {
            if (f.ending || mc.player.position().distanceTo(f.c) > f.r + 48) continue;
            for (int i = 0; i < 6; i++) {
                double a = R.nextDouble() * Mth.TWO_PI, d = Math.sqrt(R.nextDouble()) * f.r;
                Color c = R.nextBoolean() ? f.accent : f.wall;
                level.addParticle(new DustParticleOptions(new Vector3f(c.getRed() / 255f, c.getGreen() / 255f, c.getBlue() / 255f), 1.2f),
                        f.c.x + Math.cos(a) * d, f.c.y + 0.2 + R.nextDouble() * 0.5, f.c.z + Math.sin(a) * d, 0, 0.05, 0);
            }
        }
    }
}
