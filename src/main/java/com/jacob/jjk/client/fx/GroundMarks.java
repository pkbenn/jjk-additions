package com.jacob.jjk.client.fx;

import com.jacob.jjk.JJKMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * Marks techniques leave on the ground: scorch where fire landed, frost where ice spread, cracks under heavy blows,
 * blood under a Supernova. Each is draped over the real block tops (so it follows slopes, steps and healing craters),
 * stays a while, then fades. Purely visual and client-side.
 */
public final class GroundMarks {
    public enum Kind {
        SCORCH(600), FROST(400), CRACK(500), BLOOD(400);
        final int life;
        final ResourceLocation tex;
        Kind(int life) {
            this.life = life;
            this.tex = JJKMod.id("textures/fx/mark_" + name().toLowerCase() + ".png");
        }
    }

    private static final class Mark {
        final Kind kind;
        final double x, y, z, r;
        final float rot, lift;
        int age;
        Mark(Kind kind, double x, double y, double z, double r, float rot, float lift) {
            this.kind = kind; this.x = x; this.y = y; this.z = z; this.r = r; this.rot = rot; this.lift = lift;
        }
    }

    private static final List<Mark> MARKS = new ArrayList<>();
    private static final int MAX = 80;
    private static int counter;

    /** A mark centred on (or just under) pos. Does nothing if there's no ground within a few blocks below. */
    public static void add(Kind kind, Vec3 pos, double radius) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || radius < 0.3) return;
        Double g = ground(level, pos, 5);
        if (g == null) return;
        if (MARKS.size() >= MAX) MARKS.remove(0);
        counter++;
        MARKS.add(new Mark(kind, pos.x, g, pos.z, Math.min(radius, 24), (float) (Math.random() * Math.PI * 2), 0.004f + (counter % 8) * 0.0015f));
    }

    /** Which effects mark the ground, and how. Called for every effect packet after it plays. */
    public static void onFx(com.jacob.jjk.fx.FxType type, Vec3 pos, Vec3 dir, float param, net.minecraft.world.entity.Entity e) {
        switch (type) {
            case MAGMA_ERUPTION -> add(Kind.SCORCH, pos, param * 1.7);
            case METEOR_IMPACT -> {
                add(Kind.SCORCH, pos, param * 1.5);
                add(Kind.CRACK, pos, param * 0.8);
            }
            case EMBER_POP -> add(Kind.SCORCH, pos.add(0, -0.5, 0), 1.1);
            case FLAME_WAVE -> line(Kind.SCORCH, pos.add(0, -1.2, 0), dir, param, 0.9, 2.6);
            case FROST_WAVE -> line(Kind.FROST, pos.add(0, -1.2, 0), dir, param, 0.9, 2.8);
            case ICE_SPIKE -> add(Kind.FROST, pos, 1.2 + param * 0.35);
            case ENCASE -> { if (e != null) add(Kind.FROST, e.position(), 1.6 + e.getBbWidth()); }
            case CRATER -> add(Kind.CRACK, pos, param * 1.35);
            case LEAP_SLAM -> add(Kind.CRACK, pos, param * 1.1);
            case SLAM, MECH_STOMP -> add(Kind.CRACK, pos, param * 0.9);
            case CRUSH_HIT, BLACK_FLASH -> add(Kind.CRACK, pos.add(0, -0.8, 0), 1.6);
            case SUPERNOVA_BURST -> add(Kind.BLOOD, pos.add(0, -1.1, 0), param * 0.35);
            default -> {}
        }
    }

    /** Marks laid down a line (a wave of fire or frost), growing outward over a few ticks as the wave passes. */
    public static void line(Kind kind, Vec3 from, Vec3 dir, double length, double width0, double width1) {
        Vec3 d = new Vec3(dir.x, 0, dir.z);
        if (d.lengthSqr() < 1e-4) return;
        d = d.normalize();
        int n = Math.max(2, (int) (length / 1.6));
        for (int i = 1; i <= n; i++) {
            double f = i / (double) n;
            Vec3 p = from.add(d.scale(length * f));
            double w = Mth.lerp(f, width0, width1);
            ClientFx.later(1 + i, () -> add(kind, p, w * (0.8 + Math.random() * 0.3)));
        }
    }

    /** The top of the ground at or below pos (null if none within maxDown blocks). */
    static Double ground(ClientLevel level, Vec3 pos, int maxDown) {
        BlockPos b = BlockPos.containing(pos.x, pos.y + 0.5, pos.z);
        for (int i = 0; i <= maxDown; i++, b = b.below()) {
            var s = level.getBlockState(b);
            if (!s.getCollisionShape(level, b).isEmpty() && s.isSolidRender(level, b)) return (double) b.getY() + 1;
        }
        return null;
    }

    public static void tick() {
        for (int i = MARKS.size() - 1; i >= 0; i--) if (++MARKS.get(i).age > MARKS.get(i).kind.life) MARKS.remove(i);
    }

    public static void clear() {
        MARKS.clear();
    }

    public static void render(PoseStack ps, Camera camera, float pt) {
        if (MARKS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;
        Vec3 cam = camera.getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        Matrix4f m = ps.last().pose();
        for (Mark k : MARKS) {
            float t = k.age + pt;
            float in = Math.min(1f, t / 4f), out = Math.min(1f, (k.kind.life - t) / (k.kind.life * 0.35f));
            float alpha = in * out;
            if (alpha <= 0.01f) continue;
            float grow = 0.6f + 0.4f * Math.min(1f, t / 6f);
            double r = k.r * grow;
            VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(k.kind.tex));
            float cs = Mth.cos(k.rot), sn = Mth.sin(k.rot);
            int x0 = Mth.floor(k.x - r), x1 = Mth.floor(k.x + r), z0 = Mth.floor(k.z - r), z1 = Mth.floor(k.z + r);
            for (int bx = x0; bx <= x1; bx++) {
                for (int bz = z0; bz <= z1; bz++) {
                    double ax = Math.max(bx, k.x - r), bxx = Math.min(bx + 1, k.x + r);
                    double az = Math.max(bz, k.z - r), bzz = Math.min(bz + 1, k.z + r);
                    if (ax >= bxx || az >= bzz) continue;
                    int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz);
                    if (Math.abs(top - k.y) > 3) continue;   // a cliff or a drop: leave it bare
                    float y = (float) (top + k.lift - cam.y);
                    int light = LevelRenderer.getLightColor(level, new BlockPos(bx, top, bz));
                    vertex(vc, m, k, ax, az, y, cam, cs, sn, r, alpha, light);
                    vertex(vc, m, k, ax, bzz, y, cam, cs, sn, r, alpha, light);
                    vertex(vc, m, k, bxx, bzz, y, cam, cs, sn, r, alpha, light);
                    vertex(vc, m, k, bxx, az, y, cam, cs, sn, r, alpha, light);
                }
            }
        }
        buffers.endBatch();
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, Mark k, double wx, double wz, float y, Vec3 cam, float cs, float sn, double r, float alpha, int light) {
        double dx = (wx - k.x) / (2 * r), dz = (wz - k.z) / (2 * r);   // -0.5..0.5, then turned by the mark's own angle
        float u = (float) (dx * cs - dz * sn) + 0.5f, v = (float) (dx * sn + dz * cs) + 0.5f;
        vc.addVertex(m, (float) (wx - cam.x), y, (float) (wz - cam.z)).setColor(1f, 1f, 1f, alpha).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
    }

    private GroundMarks() {}
}
