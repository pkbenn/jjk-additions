package com.jacob.jjk.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * Lightning: jagged, branching bolts drawn as camera-facing ribbons (a soft outer glow and a hot core), re-forked every
 * couple of ticks so they crackle. Kinds: 0 Kashimo's cyan discharge, 1 Kamutoke's heavy strike, 2 small static arcs.
 */
public final class BoltFx {
    private static final RandomSource R = RandomSource.create();

    private static final class Bolt {
        final Vec3 a, b;
        final int kind, life;
        int age;
        List<List<Vec3>> paths = new ArrayList<>();

        Bolt(Vec3 a, Vec3 b, int kind, int life) {
            this.a = a;
            this.b = b;
            this.kind = kind;
            this.life = life;
            regrow();
        }

        void regrow() {
            paths.clear();
            double len = a.distanceTo(b);
            double jag = kind == 1 ? 0.10 : kind == 2 ? 0.22 : 0.16;
            List<Vec3> main = new ArrayList<>();
            main.add(a);
            split(a, b, len * jag, kind == 2 ? 3 : 5, main);
            paths.add(main);
            int branches = kind == 1 ? 4 : kind == 0 ? 2 : 0;
            for (int i = 0; i < branches; i++) {   // forks peel off the main channel
                int at = 1 + R.nextInt(Math.max(1, main.size() - 2));
                Vec3 from = main.get(at);
                Vec3 dir = b.subtract(a).normalize();
                Vec3 off = new Vec3(R.nextGaussian(), R.nextGaussian() * 0.5, R.nextGaussian()).normalize();
                Vec3 to = from.add(dir.scale(len * (0.15 + R.nextDouble() * 0.2)).add(off.scale(len * 0.18)));
                if (kind == 1) to = new Vec3(to.x, Math.min(to.y, from.y - 0.5), to.z);   // sky bolts fork downward
                List<Vec3> br = new ArrayList<>();
                br.add(from);
                split(from, to, from.distanceTo(to) * jag * 1.2, 3, br);
                paths.add(br);
            }
        }
    }

    /** Midpoint displacement: the classic way to make a straight line look like lightning. */
    private static void split(Vec3 a, Vec3 b, double disp, int depth, List<Vec3> out) {
        if (depth == 0) {
            out.add(b);
            return;
        }
        Vec3 mid = a.add(b).scale(0.5).add(R.nextGaussian() * disp, R.nextGaussian() * disp, R.nextGaussian() * disp);
        split(a, mid, disp * 0.55, depth - 1, out);
        split(mid, b, disp * 0.55, depth - 1, out);
    }

    private static final List<Bolt> BOLTS = new ArrayList<>();

    public static void add(Vec3 a, Vec3 b, int kind) {
        BOLTS.add(new Bolt(a, b, kind, kind == 1 ? 8 : kind == 0 ? 8 : 3));
    }

    public static void add(Vec3 a, Vec3 b, int kind, int life) {
        BOLTS.add(new Bolt(a, b, kind, life));
    }

    public static void tick() {
        for (Bolt bolt : BOLTS) {
            bolt.age++;
            if (bolt.age % 2 == 0) bolt.regrow();
        }
        BOLTS.removeIf(bolt -> bolt.age > bolt.life);
    }

    public static void render(PoseStack ps, Camera camera, float pt) {
        if (BOLTS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer vc = buffers.getBuffer(RenderType.lightning());
        Vec3 cam = camera.getPosition();
        Matrix4f m = ps.last().pose();
        for (Bolt bolt : BOLTS) {
            float f = 1 - (bolt.age + pt) / (bolt.life + 1f);
            float a = f * f * ((bolt.age & 1) == 0 ? 1f : 0.75f);   // flicker
            float core, glow;
            int[] inner, outer;
            switch (bolt.kind) {
                case 1 -> { core = 0.16f; glow = 0.75f; inner = new int[]{255, 252, 230}; outer = new int[]{255, 200, 80}; }
                case 2 -> { core = 0.025f; glow = 0.09f; inner = new int[]{220, 245, 255}; outer = new int[]{70, 170, 255}; }
                default -> { core = 0.07f; glow = 0.34f; inner = new int[]{225, 248, 255}; outer = new int[]{60, 150, 255}; }
            }
            for (int pi = 0; pi < bolt.paths.size(); pi++) {
                List<Vec3> path = bolt.paths.get(pi);
                float w = pi == 0 ? 1f : 0.55f;
                strip(vc, m, cam, path, glow * w, outer, a * 0.38f);
                strip(vc, m, cam, path, core * w, inner, a);
            }
        }
        buffers.endBatch(RenderType.lightning());
    }

    /** One camera-facing ribbon along a polyline. */
    private static void strip(VertexConsumer vc, Matrix4f m, Vec3 cam, List<Vec3> path, float width, int[] c, float alpha) {
        int al = (int) (255 * Math.min(1, alpha));
        if (al <= 2) return;
        for (int i = 0; i + 1 < path.size(); i++) {
            Vec3 p0 = path.get(i).subtract(cam), p1 = path.get(i + 1).subtract(cam);
            Vec3 seg = p1.subtract(p0);
            Vec3 side = seg.cross(p0.add(p1).scale(0.5)).normalize().scale(width / 2);
            if (!Double.isFinite(side.x)) continue;
            float ax = (float) (p0.x - side.x), ay = (float) (p0.y - side.y), az = (float) (p0.z - side.z);
            float bx = (float) (p0.x + side.x), by = (float) (p0.y + side.y), bz = (float) (p0.z + side.z);
            float cx = (float) (p1.x + side.x), cy = (float) (p1.y + side.y), cz = (float) (p1.z + side.z);
            float dx = (float) (p1.x - side.x), dy = (float) (p1.y - side.y), dz = (float) (p1.z - side.z);
            // both windings: the lightning render type culls back faces
            vc.addVertex(m, ax, ay, az).setColor(c[0], c[1], c[2], al);
            vc.addVertex(m, bx, by, bz).setColor(c[0], c[1], c[2], al);
            vc.addVertex(m, cx, cy, cz).setColor(c[0], c[1], c[2], al);
            vc.addVertex(m, dx, dy, dz).setColor(c[0], c[1], c[2], al);
            vc.addVertex(m, dx, dy, dz).setColor(c[0], c[1], c[2], al);
            vc.addVertex(m, cx, cy, cz).setColor(c[0], c[1], c[2], al);
            vc.addVertex(m, bx, by, bz).setColor(c[0], c[1], c[2], al);
            vc.addVertex(m, ax, ay, az).setColor(c[0], c[1], c[2], al);
        }
    }

    public static void clear() {
        BOLTS.clear();
    }

    private BoltFx() {}
}
