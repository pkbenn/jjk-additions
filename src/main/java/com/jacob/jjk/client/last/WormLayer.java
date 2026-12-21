package com.jacob.jjk.client.last;

import com.jacob.jjk.JJKMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * The Inventory Curse coiled around whoever carries it: a ringed worm wound round the waist, up across the chest and
 * the back, over the left shoulder, its head resting there with its round toothed maw. It breathes, ripples along its
 * length, and its head sways and looks about; when it's opened it rears and gapes. Drawn in the body's own space, so
 * it leans, crouches and turns with the wearer. All geometry is built here (no model file): boxes along a spline.
 */
public class WormLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    static final ResourceLocation TEX = JJKMod.id("textures/entity/inventory_worm.png");

    /** Players with the worm coiled round them (entity ids), and when each last opened it (client game time). */
    public static final Set<Integer> WEARERS = new HashSet<>();
    public static final Map<Integer, Long> OPENED = new HashMap<>(), CLOSED = new HashMap<>();

    public static void clear() {
        WEARERS.clear();
        OPENED.clear();
        CLOSED.clear();
    }

    /**
     * The path in body space (pixels; y runs down from the neck, front is -z). The body is 8 wide, 12 tall, 4 deep:
     * from the tail at the back of the right hip, once round the waist, up across the chest, round the back, over the
     * left shoulder to the head resting on its front.
     */
    static final float[][] PATH = {
            {3.4f, 11.7f, 2.9f}, {0.0f, 11.3f, 3.3f}, {-4.4f, 10.8f, 1.6f}, {-4.2f, 10.3f, -2.3f}, {-0.4f, 10.2f, -3.4f},
            {3.8f, 9.4f, -2.6f}, {4.6f, 8.0f, 0.6f}, {1.6f, 6.4f, 3.4f}, {-2.8f, 3.6f, 3.1f}, {-4.8f, 0.4f, 1.0f},
            {-4.2f, 1.2f, -2.8f}, {-0.6f, 4.0f, -3.5f}, {3.0f, 3.0f, -3.3f}, {5.2f, 0.6f, -2.2f}, {6.0f, -1.5f, -2.2f}
    };
    static final int SEGMENTS = 64;

    // texture regions (u0, v0, u1, v1) in a 64x64 sheet
    static final float[] SKIN = {0, 0, 0.5f, 0.5f}, BELLY = {0.5f, 0, 1, 0.5f}, MAW = {0, 0.5f, 0.5f, 1}, TOOTH = {0.5f, 0.5f, 0.75f, 0.75f}, EYE = {0.75f, 0.5f, 1, 0.75f};

    public WormLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        if (!WEARERS.contains(player.getId()) || player.isInvisible()) return;
        ps.pushPose();
        getParentModel().body.translateAndRotate(ps);
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEX));
        PoseStack.Pose pose = ps.last();
        float t = ageInTicks / 20f;
        float open = openAmount(player, ageInTicks);

        // sample the spline
        Vector3f[] pts = new Vector3f[SEGMENTS + 1];
        for (int i = 0; i <= SEGMENTS; i++) pts[i] = spline(i / (float) SEGMENTS * (PATH.length - 1));
        for (int i = 0; i < SEGMENTS; i++) {
            float s = i / (float) SEGMENTS;
            Vector3f a = pts[i], b = pts[i + 1];
            Vector3f c = new Vector3f(a).add(b).mul(0.5f);
            Vector3f T = new Vector3f(b).sub(a);
            float len = T.length();
            T.normalize();
            Vector3f R = new Vector3f(c.x, 0, c.z);
            if (R.lengthSquared() < 1e-4f) R.set(0, 0, -1);
            R.normalize();
            Vector3f B = new Vector3f(T).cross(R).normalize();
            Vector3f N = new Vector3f(B).cross(T).normalize();   // outward
            // a slow ripple along the body, and breathing
            float ripple = 0.22f * Mth.sin(t * 3.2f - i * 0.45f);
            c.add(new Vector3f(N).mul(ripple));
            float breathe = 1 + 0.06f * Mth.sin(t * 2.1f + i * 0.25f);
            float r = radius(s) * breathe;
            float shade = (i % 2 == 0) ? 1f : 0.88f;   // alternate rings
            box(vc, pose, c, T, N, B, len * 0.62f, r, r * 1.05f, light, shade, i);
        }
        head(vc, pose, pts[SEGMENTS - 1], pts[SEGMENTS], t, open, light);
        ps.popPose();
    }

    /** Thin at the tail, full through the body, a little narrower at the neck. */
    static float radius(float s) {
        float tail = Mth.clamp(s / 0.22f, 0, 1);
        float neck = s > 0.9f ? 1 - (s - 0.9f) * 1.6f : 1;
        return (0.55f + 0.95f * tail * tail * (3 - 2 * tail)) * neck;
    }

    /** How wide the maw is: it gapes while its insides are open, and eases shut after. */
    static float openAmount(AbstractClientPlayer p, float age) {
        Long at = OPENED.get(p.getId());
        if (at == null) return 0;
        float frac = age - (int) age;
        long now = p.level().getGameTime();
        Long shut = CLOSED.get(p.getId());
        if (shut != null && shut >= at) {
            float dt = now - shut + frac;
            return dt >= 10 ? 0 : (1 - dt / 10f) * Math.min(1, (shut - at) / 6f);
        }
        float dt = now - at + frac;
        return Math.min(1, dt / 6f);
    }

    // ---------------------------------------------------------------- the head

    static void head(VertexConsumer vc, PoseStack.Pose pose, Vector3f prev, Vector3f end, float t, float open, int light) {
        Vector3f tangent = new Vector3f(end).sub(prev).normalize();
        // it rests looking forward and a little up; idles, glancing about; rears up when it opens
        float yaw = 0.35f * Mth.sin(t * 0.7f) + 0.15f * Mth.sin(t * 1.9f);
        float pitch = -0.25f - 0.12f * Mth.sin(t * 1.1f) - 0.55f * open;
        Vector3f F = new Vector3f(tangent).lerp(new Vector3f(0, 0, -1), 0.6f).normalize();
        F.rotateY(yaw);
        Vector3f S = new Vector3f(F).cross(new Vector3f(0, -1, 0)).normalize();   // to its side
        F.rotateAxis(pitch, S.x, S.y, S.z);
        Vector3f U = new Vector3f(S).cross(F).normalize();                         // its "up" (the y axis is down in model space)
        Vector3f base = new Vector3f(end).add(new Vector3f(U).mul(0.3f + 0.8f * open));

        Vector3f skull = new Vector3f(base).add(new Vector3f(F).mul(1.5f)).add(new Vector3f(U).mul(0.3f));
        box(vc, pose, skull, F, U, S, 2.3f, 1.8f, 2.05f, light, 1f, 3);
        // the lower jaw drops as it gapes
        float jaw = 0.65f * open;
        Vector3f JF = new Vector3f(F).rotateAxis(jaw, S.x, S.y, S.z);
        Vector3f JU = new Vector3f(S).cross(JF).normalize();
        Vector3f jawC = new Vector3f(base).add(new Vector3f(JF).mul(1.6f)).sub(new Vector3f(JU).mul(1.15f));
        box(vc, pose, jawC, JF, JU, S, 2.0f, 0.65f, 1.8f, light, 0.95f, 5);
        // the round maw at the front, wider when open, ringed with teeth
        float mouth = 1.0f + 0.5f * open;
        Vector3f mawC = new Vector3f(base).add(new Vector3f(F).mul(3.85f)).sub(new Vector3f(U).mul(0.35f * open));
        quad(vc, pose, mawC, U, S, 1.4f * mouth, 1.55f * mouth, F, MAW, light, 1f);
        for (int k = 0; k < 8; k++) {
            double a = k * Math.PI * 2 / 8;
            Vector3f at = new Vector3f(mawC).add(new Vector3f(U).mul((float) Math.cos(a) * 1.3f * mouth)).add(new Vector3f(S).mul((float) Math.sin(a) * 1.45f * mouth))
                    .add(new Vector3f(F).mul(0.15f));
            box(vc, pose, at, F, U, S, 0.45f + 0.2f * open, 0.22f, 0.22f, light, 1f, TOOTH);
        }
        // beady red eyes
        for (int side = -1; side <= 1; side += 2) {
            Vector3f eye = new Vector3f(base).add(new Vector3f(F).mul(2.6f)).add(new Vector3f(U).mul(1.05f)).add(new Vector3f(S).mul(side * 2.08f));
            box(vc, pose, eye, F, U, S, 0.4f, 0.4f, 0.08f, light, 1f, EYE);
        }
    }

    // ---------------------------------------------------------------- geometry

    /** Catmull-Rom through the path, u in [0, PATH.length - 1]. */
    static Vector3f spline(float u) {
        int i = Mth.clamp((int) u, 0, PATH.length - 2);
        float f = u - i;
        float[] p0 = PATH[Math.max(0, i - 1)], p1 = PATH[i], p2 = PATH[i + 1], p3 = PATH[Math.min(PATH.length - 1, i + 2)];
        float f2 = f * f, f3 = f2 * f;
        float[] o = new float[3];
        for (int k = 0; k < 3; k++)
            o[k] = 0.5f * (2 * p1[k] + (-p0[k] + p2[k]) * f + (2 * p0[k] - 5 * p1[k] + 4 * p2[k] - p3[k]) * f2 + (-p0[k] + 3 * p1[k] - 3 * p2[k] + p3[k]) * f3);
        return new Vector3f(o[0], o[1], o[2]);
    }

    /** A box of skin along axis ex (half-lengths hx, hy, hz on ex, ey, ez); the face toward the body (-ey) is belly. */
    static void box(VertexConsumer vc, PoseStack.Pose pose, Vector3f c, Vector3f ex, Vector3f ey, Vector3f ez, float hx, float hy, float hz,
                    int light, float shade, int ring) {
        float v0 = (ring % 8) * 4 / 64f, v1 = v0 + 4 / 64f;
        float[] skin = {SKIN[0], v0, SKIN[2], v1}, belly = {BELLY[0], v0, BELLY[2], v1};
        faces(vc, pose, c, ex, ey, ez, hx, hy, hz, light, shade, skin, belly);
    }

    static void box(VertexConsumer vc, PoseStack.Pose pose, Vector3f c, Vector3f ex, Vector3f ey, Vector3f ez, float hx, float hy, float hz,
                    int light, float shade, float[] uv) {
        faces(vc, pose, c, ex, ey, ez, hx, hy, hz, light, shade, uv, uv);
    }

    static void faces(VertexConsumer vc, PoseStack.Pose pose, Vector3f c, Vector3f ex, Vector3f ey, Vector3f ez, float hx, float hy, float hz,
                      int light, float shade, float[] uv, float[] under) {
        Vector3f X = new Vector3f(ex).mul(hx), Y = new Vector3f(ey).mul(hy), Z = new Vector3f(ez).mul(hz);
        // +y (outer), -y (belly), +z, -z: long faces; +x, -x: ends
        face(vc, pose, new Vector3f(c).add(Y), X, Z, ey, uv, light, shade);
        face(vc, pose, new Vector3f(c).sub(Y), X, Z, new Vector3f(ey).negate(), under, light, shade * 0.95f);
        face(vc, pose, new Vector3f(c).add(Z), X, Y, ez, uv, light, shade * 0.9f);
        face(vc, pose, new Vector3f(c).sub(Z), X, Y, new Vector3f(ez).negate(), uv, light, shade * 0.9f);
        face(vc, pose, new Vector3f(c).add(X), Z, Y, ex, uv, light, shade * 0.85f);
        face(vc, pose, new Vector3f(c).sub(X), Z, Y, new Vector3f(ex).negate(), uv, light, shade * 0.85f);
    }

    /** A flat quad facing n (for the maw). */
    static void quad(VertexConsumer vc, PoseStack.Pose pose, Vector3f c, Vector3f a, Vector3f b, float ha, float hb, Vector3f n, float[] uv, int light, float shade) {
        face(vc, pose, c, new Vector3f(a).mul(ha), new Vector3f(b).mul(hb), n, uv, light, shade);
    }

    static void face(VertexConsumer vc, PoseStack.Pose pose, Vector3f c, Vector3f a, Vector3f b, Vector3f n, float[] uv, int light, float shade) {
        int col = (int) (255 * Mth.clamp(shade, 0, 1));
        float[][] corners = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
        float[][] uvs = {{uv[0], uv[1]}, {uv[2], uv[1]}, {uv[2], uv[3]}, {uv[0], uv[3]}};
        for (int k = 0; k < 4; k++) {
            float x = c.x + a.x * corners[k][0] + b.x * corners[k][1];
            float y = c.y + a.y * corners[k][0] + b.y * corners[k][1];
            float z = c.z + a.z * corners[k][0] + b.z * corners[k][1];
            vc.addVertex(pose, x / 16f, y / 16f, z / 16f).setColor(col, col, col, 255).setUv(uvs[k][0], uvs[k][1])
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, n.x, n.y, n.z);
        }
    }
}
