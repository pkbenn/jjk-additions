package com.jacob.jjk.client.fx;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Real 3D chunks thrown by impacts: rock, ice, blood, flesh. Each tumbles along a ballistic arc, bounces once off the
 * ground with a scrape, rests a moment, and shrinks away. Drawn as solid faceted shapes through Orbs.
 */
public final class Debris {
    public enum Kind { ROCK, MAGMA, ICE, BLOOD, FLESH, SHARD }

    static final class Chunk {
        Vec3 pos, vel;
        float size, spin, spinRate, life, age;
        Kind kind;
        boolean bounced;
        Color color;
    }

    static final List<Chunk> CHUNKS = new ArrayList<>();
    static final Random R = new Random();
    public static boolean drawing;

    /** Throw n chunks from c: speed sets how far, up how high, size their scale. */
    public static void burst(Vec3 c, int n, Kind kind, float speed, float up, float size) {
        for (int i = 0; i < n; i++) {
            Chunk k = new Chunk();
            double a = R.nextDouble() * Math.PI * 2;
            double s = speed * (0.4 + R.nextDouble() * 0.8);
            k.pos = c;
            k.vel = new Vec3(Math.cos(a) * s, up * (0.6 + R.nextDouble() * 0.8), Math.sin(a) * s);
            k.size = size * (0.5f + R.nextFloat() * 0.8f);
            k.spin = R.nextFloat() * 6;
            k.spinRate = (R.nextFloat() - 0.5f) * 0.9f;
            k.life = 40 + R.nextInt(25);
            k.kind = kind;
            k.color = shade(kind);
            CHUNKS.add(k);
        }
        start();
    }

    /** A cone of chunks in a colour of your own. */
    public static void spray(Vec3 c, Vec3 dir, int n, Kind kind, float speed, float spread, float size, Color tint) {
        int from = CHUNKS.size();
        spray(c, dir, n, kind, speed, spread, size);
        for (int i = from; i < CHUNKS.size(); i++) {
            float j = 0.8f + R.nextFloat() * 0.4f;
            CHUNKS.get(i).color = new Color(Mth.clamp((int) (tint.getRed() * j), 0, 255), Mth.clamp((int) (tint.getGreen() * j), 0, 255), Mth.clamp((int) (tint.getBlue() * j), 0, 255));
        }
    }

    /** A cone of chunks thrown along dir. */
    public static void spray(Vec3 c, Vec3 dir, int n, Kind kind, float speed, float spread, float size) {
        Vec3 d = dir.normalize();
        for (int i = 0; i < n; i++) {
            Chunk k = new Chunk();
            Vec3 v = d.add(new Vec3(R.nextGaussian(), R.nextGaussian(), R.nextGaussian()).scale(spread)).normalize();
            k.pos = c;
            k.vel = v.scale(speed * (0.5 + R.nextDouble() * 0.7)).add(0, 0.12, 0);
            k.size = size * (0.5f + R.nextFloat() * 0.8f);
            k.spin = R.nextFloat() * 6;
            k.spinRate = (R.nextFloat() - 0.5f) * 0.9f;
            k.life = 30 + R.nextInt(20);
            k.kind = kind;
            k.color = shade(kind);
            CHUNKS.add(k);
        }
        start();
    }

    static Color shade(Kind kind) {
        float j = 0.8f + R.nextFloat() * 0.4f;
        Color b = switch (kind) {
            case ROCK -> new Color(92, 80, 70);
            case MAGMA -> new Color(70, 40, 30);
            case ICE -> new Color(190, 228, 255);
            case BLOOD -> new Color(150, 10, 22);
            case FLESH -> new Color(176, 140, 150);
            case SHARD -> new Color(34, 34, 46);
        };
        return new Color(Mth.clamp((int) (b.getRed() * j), 0, 255), Mth.clamp((int) (b.getGreen() * j), 0, 255), Mth.clamp((int) (b.getBlue() * j), 0, 255));
    }

    static void start() {
        if (drawing) return;
        drawing = true;
        float[] last = {-1};
        Orbs.add((ps, cam, pt, time) -> {
            ClientLevel level = Minecraft.getInstance().level;
            if (level == null || CHUNKS.isEmpty()) {
                CHUNKS.clear();
                drawing = false;
                return false;
            }
            float tick = time * 20;
            if (last[0] < 0) last[0] = tick;
            int steps = Math.min(4, (int) (tick - last[0]));
            for (int s = 0; s < steps; s++) step(level);
            last[0] += steps;
            for (Chunk k : CHUNKS) {
                float shrink = k.age > k.life - 10 ? Math.max(0, (k.life - k.age) / 10f) : 1;
                float sz = k.size * shrink;
                Vec3 p = k.pos.add(k.vel.scale(pt));
                float spin = k.spin + k.spinRate * pt;
                switch (k.kind) {
                    case ICE -> {
                        Orbs.diamond(ps, cam, p, sz * 0.5f, sz, spin, k.color, 0.85f, false);
                        Orbs.diamond(ps, cam, p, sz * 0.6f, sz * 1.15f, spin, new Color(200, 235, 255), 0.12f, true);
                    }
                    case MAGMA -> {
                        Orbs.diamond(ps, cam, p, sz * 0.75f, sz * 0.7f, spin, k.color, 1f, false);
                        if (k.age < 30) Orbs.sphere(ps, cam, p, sz * 0.6f, new Color(255, 120, 30), 0.5f * (1 - k.age / 30f), Orbs.WHITE, 0, 0);
                    }
                    case BLOOD -> Orbs.darkSphere(ps, cam, p, sz * 0.5f, k.color, 0.95f, InnateMeshes.BLOOD_TEX, 0, 0);
                    default -> Orbs.diamond(ps, cam, p, sz * 0.75f, sz * 0.65f, spin, k.color, 1f, false);
                }
            }
            return true;
        });
    }

    static void step(ClientLevel level) {
        for (var it = CHUNKS.iterator(); it.hasNext(); ) {
            Chunk k = it.next();
            k.age++;
            if (k.age > k.life) {
                it.remove();
                continue;
            }
            Vec3 next = k.pos.add(k.vel);
            BlockPos below = BlockPos.containing(next.x, next.y - k.size * 0.4, next.z);
            if (k.vel.y < 0 && !level.getBlockState(below).getCollisionShape(level, below).isEmpty()) {
                double gy = below.getY() + 1 + k.size * 0.35;
                next = new Vec3(next.x, gy, next.z);
                if (!k.bounced && k.kind != Kind.BLOOD) {   // one bounce, then a scrape to rest
                    k.vel = new Vec3(k.vel.x * 0.45, -k.vel.y * 0.3, k.vel.z * 0.45);
                    k.bounced = true;
                } else k.vel = new Vec3(k.vel.x * 0.5, 0, k.vel.z * 0.5);
                k.spinRate *= 0.5f;
                if (k.kind == Kind.BLOOD) k.size *= 1.0f;   // a splat: it stays put
            } else {
                k.vel = k.vel.add(0, -0.06, 0).scale(0.985);
            }
            k.pos = next;
            k.spin += k.spinRate;
        }
    }

    public static void clear() {
        CHUNKS.clear();
    }

    private Debris() {}
}
