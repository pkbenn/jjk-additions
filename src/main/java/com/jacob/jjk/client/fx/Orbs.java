package com.jacob.jjk.client.fx;

import com.jacob.jjk.JJKMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import team.lodestar.lodestone.registry.client.LodestoneRenderTypes;
import team.lodestar.lodestone.systems.rendering.VFXBuilders;
import team.lodestar.lodestone.systems.rendering.rendeertype.RenderTypeToken;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

/**
 * Real 3D energy spheres and rings, drawn every frame. Effects in ClientFx register a Drawable
 * that renders until it reports it is finished. Meshes are built here (Lodestone's own sphere
 * helper renders gaps with these render types), and drawn through Lodestone's glow/transparent render types.
 */
public final class Orbs {
    static final RenderTypeToken WHITE = RenderTypeToken.createToken(JJKMod.id("textures/fx/white.png"));
    static final RenderTypeToken SWIRL = RenderTypeToken.createToken(JJKMod.id("textures/fx/swirl.png"));
    static final RenderTypeToken CLOUD = RenderTypeToken.createToken(JJKMod.id("textures/fx/cloud.png"));
    static final RenderTypeToken BODY = RenderTypeToken.createToken(JJKMod.id("textures/fx/body.png"));
    static final RenderTypeToken ROCK = RenderTypeToken.createToken(JJKMod.id("textures/fx/rock.png"));
    /** The glowing surface pattern of each domain, by domain type. */
    static final RenderTypeToken[] DOMAIN_TEX = {
            RenderTypeToken.createToken(JJKMod.id("textures/fx/dom_void.png")),
            RenderTypeToken.createToken(JJKMod.id("textures/fx/dom_shadow.png")),
            RenderTypeToken.createToken(JJKMod.id("textures/fx/dom_flames.png")),
            RenderTypeToken.createToken(JJKMod.id("textures/fx/dom_flesh.png")),
            RenderTypeToken.createToken(JJKMod.id("textures/fx/dom_moon.png")),
            RenderTypeToken.createToken(JJKMod.id("textures/fx/dom_gamble.png"))};
    static final RenderTypeToken SHUTTER = RenderTypeToken.createToken(JJKMod.id("textures/fx/shutter.png"));
    static final RenderTypeToken REEL = RenderTypeToken.createToken(JJKMod.id("textures/fx/reel.png"));
    static final RenderTypeToken CARD = RenderTypeToken.createToken(JJKMod.id("textures/fx/card.png"));
    static final RenderTypeToken CHIP = RenderTypeToken.createToken(JJKMod.id("textures/fx/chip.png"));
    /** The direction "sunlight" comes from for shaded solids, so their faces read as 3D. */
    static final Vector3f SUN = new Vector3f(0.45f, 0.8f, 0.35f).normalize();

    /** Something drawn each frame. Return false once it should be removed. */
    public interface Drawable {
        boolean render(PoseStack ps, Vec3 cam, float partialTick, float time);
    }

    private static final List<Drawable> DRAWABLES = new ArrayList<>();
    private static float clock;

    public static void add(Drawable d) {
        DRAWABLES.add(d);
    }

    public static void clear() {
        DRAWABLES.clear();
    }

    public static void tick() {
        clock += 1;
    }

    public static void render(PoseStack ps, Camera camera, float partialTick) {
        if (DRAWABLES.isEmpty()) return;
        Vec3 cam = camera.getPosition();
        float time = (clock + partialTick) / 20f;
        DRAWABLES.removeIf(d -> !d.render(ps, cam, partialTick, time));
    }

    // ---------------------------------------------------------------- primitives

    /**
     * Glowing (additive) sphere. The texture wraps around it twice; uScroll/vScroll slide it over the
     * surface so the energy pattern churns.
     */
    public static void sphere(PoseStack ps, Vec3 cam, Vec3 at, float radius, Color color, float alpha,
                              RenderTypeToken tex, float uScroll, float vScroll) {
        drawSphere(ps, cam, at, radius, color, alpha, tex, uScroll, vScroll, true);
    }

    /** Non-additive sphere: lets dark and saturated colors show up, even against a bright sky. */
    public static void darkSphere(PoseStack ps, Vec3 cam, Vec3 at, float radius, Color color, float alpha,
                                  RenderTypeToken tex, float uScroll, float vScroll) {
        drawSphere(ps, cam, at, radius, color, alpha, tex, uScroll, vScroll, false);
    }

    /** Soft halo: several faint additive shells, fading outward. */
    public static void halo(PoseStack ps, Vec3 cam, Vec3 at, float radius, Color color, float alpha, int layers) {
        for (int i = 1; i <= layers; i++) {
            float k = i / (float) layers;
            drawSphere(ps, cam, at, radius * (1f + 0.75f * k), color, alpha * (1f - k * 0.85f), WHITE, 0, 0, true);
        }
    }

    private static void drawSphere(PoseStack ps, Vec3 cam, Vec3 at, float radius, Color color, float alpha,
                                   RenderTypeToken tex, float uScroll, float vScroll, boolean additive) {
        if (radius <= 0.01f || alpha <= 0.01f) return;
        ps.pushPose();
        ps.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
        VFXBuilders.WorldVFXBuilder b = builder(color, alpha, additive, tex);
        VertexConsumer vc = b.getVertexConsumer();
        int longs = radius > 1.2f ? 32 : 20, lats = radius > 1.2f ? 20 : 12;
        for (int i = 0; i < longs; i++) {
            float t0 = Mth.TWO_PI * i / longs, t1 = Mth.TWO_PI * (i + 1) / longs;
            float u0 = 2f * i / longs + uScroll, u1 = 2f * (i + 1) / longs + uScroll;
            for (int j = 0; j < lats; j++) {
                float p0 = Mth.PI * j / lats, p1 = Mth.PI * (j + 1) / lats;
                float v0 = (float) j / lats + vScroll, v1 = (float) (j + 1) / lats + vScroll;
                quad(vc, ps, b, sph(t0, p0, radius), sph(t1, p0, radius), sph(t1, p1, radius), sph(t0, p1, radius), u0, v0, u1, v1);
            }
        }
        ps.popPose();
    }

    /** Glowing ring. axis = the ring's normal; spin rotates it around that normal. */
    public static void ring(PoseStack ps, Vec3 cam, Vec3 at, Vec3 axis, float radius, float thickness, Color color, float alpha,
                            float spin, float unused) {
        if (radius <= 0.01f || alpha <= 0.01f) return;
        ps.pushPose();
        ps.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
        Vector3f n = new Vector3f((float) axis.x, (float) axis.y, (float) axis.z);
        if (n.lengthSquared() < 1e-6f) n.set(0, 1, 0);
        n.normalize();
        ps.mulPose(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), n));
        ps.mulPose(Axis.YP.rotation(spin));
        torus(ps, radius, thickness, color, alpha, false);
        torus(ps, radius, thickness * 2.4f, color, alpha * 0.4f, true);
        ps.popPose();
    }

    private static void torus(PoseStack ps, float big, float small, Color color, float alpha, boolean additive) {
        VFXBuilders.WorldVFXBuilder b = builder(color, alpha, additive, WHITE);
        VertexConsumer vc = b.getVertexConsumer();
        int seg = 48, sides = 8;
        for (int i = 0; i < seg; i++) {
            float a0 = Mth.TWO_PI * i / seg, a1 = Mth.TWO_PI * (i + 1) / seg;
            for (int j = 0; j < sides; j++) {
                float b0 = Mth.TWO_PI * j / sides, b1 = Mth.TWO_PI * (j + 1) / sides;
                quad(vc, ps, b, tor(a0, b0, big, small), tor(a1, b0, big, small), tor(a1, b1, big, small), tor(a0, b1, big, small), 0, 0, 1, 1);
            }
        }
    }

    private static VFXBuilders.WorldVFXBuilder builder(Color color, float alpha, boolean additive, RenderTypeToken tex) {
        return VFXBuilders.createWorld()
                .setRenderType((additive ? LodestoneRenderTypes.ADDITIVE_TEXTURE
                        : LodestoneRenderTypes.TRANSPARENT_TEXTURE).apply(tex))
                .setColor(color, alpha)
                .setLight(LightTexture.FULL_BRIGHT);
    }

    private static Vector3f sph(float theta, float phi, float r) {
        return new Vector3f(Mth.cos(theta) * Mth.sin(phi) * r, Mth.cos(phi) * r, Mth.sin(theta) * Mth.sin(phi) * r);
    }

    private static Vector3f tor(float a, float b, float big, float small) {
        float rr = big + small * Mth.cos(b);
        return new Vector3f(rr * Mth.cos(a), small * Mth.sin(b), rr * Mth.sin(a));
    }

    /** One quad, emitted in both windings so it shows from inside and outside. */
    private static void quad(VertexConsumer vc, PoseStack ps, VFXBuilders.WorldVFXBuilder b, Vector3f v0, Vector3f v1, Vector3f v2, Vector3f v3,
                             float u0, float w0, float u1, float w1) {
        VFXBuilders.VertexConsumerActor s = b.getSupplier();
        s.placeVertex(vc, ps, b, v0.x, v0.y, v0.z, u0, w0);
        s.placeVertex(vc, ps, b, v1.x, v1.y, v1.z, u1, w0);
        s.placeVertex(vc, ps, b, v2.x, v2.y, v2.z, u1, w1);
        s.placeVertex(vc, ps, b, v3.x, v3.y, v3.z, u0, w1);
        s.placeVertex(vc, ps, b, v3.x, v3.y, v3.z, u0, w1);
        s.placeVertex(vc, ps, b, v2.x, v2.y, v2.z, u1, w1);
        s.placeVertex(vc, ps, b, v1.x, v1.y, v1.z, u1, w0);
        s.placeVertex(vc, ps, b, v0.x, v0.y, v0.z, u0, w0);
    }

    /**
     * A tapered tube from a to b (r0 at a, r1 at b; r1 = 0 makes a cone / spike). vScroll slides the texture along it,
     * so a flowing pattern streams down its length. additive = glowing; otherwise solid colour that shows on bright skies.
     */
    public static void tube(PoseStack ps, Vec3 cam, Vec3 a, Vec3 b, float r0, float r1, Color color, float alpha,
                            boolean additive, RenderTypeToken tex, float vScroll) {
        Vec3 d = b.subtract(a);
        float len = (float) d.length();
        if (len < 1e-3f || alpha <= 0.01f || (r0 <= 0.001f && r1 <= 0.001f)) return;
        ps.pushPose();
        ps.translate(a.x - cam.x, a.y - cam.y, a.z - cam.z);
        ps.mulPose(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), new Vector3f((float) d.x, (float) d.y, (float) d.z).normalize()));
        VFXBuilders.WorldVFXBuilder bld = builder(color, alpha, additive, tex);
        VertexConsumer vc = bld.getVertexConsumer();
        int sides = Math.max(r0, r1) > 0.25f ? 14 : 8;
        int rings = Math.max(1, (int) Math.min(24, len * 2));
        for (int k = 0; k < rings; k++) {
            float y0 = len * k / rings, y1 = len * (k + 1) / rings;
            float q0 = Mth.lerp((float) k / rings, r0, r1), q1 = Mth.lerp((float) (k + 1) / rings, r0, r1);
            float v0 = (float) k / rings * len * 0.5f + vScroll, v1 = (float) (k + 1) / rings * len * 0.5f + vScroll;
            for (int i = 0; i < sides; i++) {
                float t0 = Mth.TWO_PI * i / sides, t1 = Mth.TWO_PI * (i + 1) / sides;
                quad(vc, ps, bld, new Vector3f(Mth.cos(t0) * q0, y0, Mth.sin(t0) * q0), new Vector3f(Mth.cos(t1) * q0, y0, Mth.sin(t1) * q0),
                        new Vector3f(Mth.cos(t1) * q1, y1, Mth.sin(t1) * q1), new Vector3f(Mth.cos(t0) * q1, y1, Mth.sin(t0) * q1),
                        (float) i / sides, v0, (float) (i + 1) / sides, v1);
            }
        }
        ps.popPose();
    }

    /** A diamond (octahedron), stretched tall, spinning about its vertical axis. */
    public static void diamond(PoseStack ps, Vec3 cam, Vec3 at, float w, float h, float spin, Color color, float alpha, boolean additive) {
        if (alpha <= 0.01f) return;
        ps.pushPose();
        ps.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
        ps.mulPose(Axis.YP.rotation(spin));
        VFXBuilders.WorldVFXBuilder bld = builder(color, alpha, additive, WHITE);
        VertexConsumer vc = bld.getVertexConsumer();
        Vector3f top = new Vector3f(0, h, 0), bot = new Vector3f(0, -h, 0);
        Vector3f[] mid = {new Vector3f(w, 0, 0), new Vector3f(0, 0, w), new Vector3f(-w, 0, 0), new Vector3f(0, 0, -w)};
        for (int i = 0; i < 4; i++) {
            Vector3f m0 = mid[i], m1 = mid[(i + 1) % 4];
            if (!additive) bld.setColor(lit(color, top, m0, m1, spin), alpha);
            quad(vc, ps, bld, top, m0, m1, top, 0, 0, 1, 1);
            if (!additive) bld.setColor(lit(color, bot, m1, m0, spin), alpha);
            quad(vc, ps, bld, bot, m1, m0, bot, 0, 0, 1, 1);
        }
        ps.popPose();
    }

    /** Colour of a face (a,b,c) lit by SUN; spin is the yaw the face was rotated by, so lighting stays world-fixed. */
    static Color lit(Color c, Vector3f a, Vector3f b, Vector3f d, float spin) {
        Vector3f n = new Vector3f(b).sub(a).cross(new Vector3f(d).sub(a));
        if (n.lengthSquared() < 1e-9f) return c;
        n.normalize().rotateY(-spin);
        float k = 0.42f + 0.58f * Math.max(0, n.dot(SUN));
        return new Color(Math.min(255, (int) (c.getRed() * k)), Math.min(255, (int) (c.getGreen() * k)), Math.min(255, (int) (c.getBlue() * k)));
    }

    /**
     * A shaded solid from a grid of rings: grid[j][i] is ring j (bottom to top), point i around it (wrapping). Each face
     * is lit by SUN, and glows toward hot by heat[j] (0 = rock, 1 = molten), so lava can creep through the rock.
     */
    public static void mesh(PoseStack ps, Vec3 cam, Vec3 origin, Vector3f[][] grid, Color rock, Color hot, float[] heat, float alpha) {
        mesh(ps, cam, origin, grid, rock, hot, heat, alpha, ROCK);
    }

    public static void mesh(PoseStack ps, Vec3 cam, Vec3 origin, Vector3f[][] grid, Color rock, Color hot, float[] heat, float alpha, RenderTypeToken tex) {
        if (alpha <= 0.01f) return;
        ps.pushPose();
        ps.translate(origin.x - cam.x, origin.y - cam.y, origin.z - cam.z);
        VFXBuilders.WorldVFXBuilder bld = builder(rock, alpha, false, tex);
        VertexConsumer vc = bld.getVertexConsumer();
        int n = grid[0].length;
        for (int j = 0; j + 1 < grid.length; j++) {
            float h = Math.max(heat[j], heat[j + 1]);
            Color base = new Color((int) Mth.lerp(h, rock.getRed(), hot.getRed()), (int) Mth.lerp(h, rock.getGreen(), hot.getGreen()),
                    (int) Mth.lerp(h, rock.getBlue(), hot.getBlue()));
            for (int i = 0; i < n; i++) {
                Vector3f v0 = grid[j][i], v1 = grid[j][(i + 1) % n], v2 = grid[j + 1][(i + 1) % n], v3 = grid[j + 1][i];
                Color c = lit(base, v0, v3, v1, 0);
                if (h > 0) {   // molten faces glow regardless of the light
                    int g = (int) (h * 255);
                    c = new Color(Math.max(c.getRed(), (int) (hot.getRed() * h)), Math.max(c.getGreen(), (int) (hot.getGreen() * h * 0.9f)), c.getBlue());
                }
                bld.setColor(c, alpha);
                quad(vc, ps, bld, v0, v1, v2, v3, (float) i / n * 3, j * 0.35f, (float) (i + 1) / n * 3, (j + 1) * 0.35f);
            }
        }
        ps.popPose();
    }

    /**
     * A band of a sphere around c, from latitude lat0 to lat1 (radians up from the horizon; 0..PI/2 is a dome). The
     * texture repeats uRep times around and vRep times up, and scrolls. Double-sided so it shows from inside too.
     */
    public static void shell(PoseStack ps, Vec3 cam, Vec3 c, float r, float lat0, float lat1, Color color, float alpha, boolean additive,
                             RenderTypeToken tex, float uRep, float vRep, float uScroll, float vScroll) {
        if (r <= 0.01f || alpha <= 0.01f) return;
        ps.pushPose();
        ps.translate(c.x - cam.x, c.y - cam.y, c.z - cam.z);
        VFXBuilders.WorldVFXBuilder b = builder(color, alpha, additive, tex);
        VertexConsumer vc = b.getVertexConsumer();
        int around = 48, up = 14;
        for (int i = 0; i < around; i++) {
            float t0 = Mth.TWO_PI * i / around, t1 = Mth.TWO_PI * (i + 1) / around;
            float u0 = uRep * i / around + uScroll, u1 = uRep * (i + 1) / around + uScroll;
            for (int j = 0; j < up; j++) {
                float a0 = Mth.lerp((float) j / up, lat0, lat1), a1 = Mth.lerp((float) (j + 1) / up, lat0, lat1);
                float v0 = vRep * j / up + vScroll, v1 = vRep * (j + 1) / up + vScroll;
                Vector3f p00 = lat(t0, a0, r), p10 = lat(t1, a0, r), p11 = lat(t1, a1, r), p01 = lat(t0, a1, r);
                quad(vc, ps, b, p00, p10, p11, p01, u0, v0, u1, v1);
                quad(vc, ps, b, p01, p11, p10, p00, u0, v1, u1, v0);
            }
        }
        ps.popPose();
    }

    private static Vector3f lat(float theta, float lat, float r) {
        return new Vector3f(Mth.cos(theta) * Mth.cos(lat) * r, Mth.sin(lat) * r, Mth.sin(theta) * Mth.cos(lat) * r);
    }

    /** A flat four-cornered panel (both sides), textured corner to corner. */
    public static void panel(PoseStack ps, Vec3 cam, Vec3 a, Vec3 b2, Vec3 c, Vec3 d, Color color, float alpha, boolean additive, RenderTypeToken tex) {
        if (alpha <= 0.01f) return;
        ps.pushPose();
        ps.translate(a.x - cam.x, a.y - cam.y, a.z - cam.z);
        VFXBuilders.WorldVFXBuilder b = builder(color, alpha, additive, tex);
        VertexConsumer vc = b.getVertexConsumer();
        Vector3f p0 = new Vector3f(0, 0, 0), p1 = rel(b2, a), p2 = rel(c, a), p3 = rel(d, a);
        quad(vc, ps, b, p0, p1, p2, p3, 0, 0, 1, 1);
        quad(vc, ps, b, p3, p2, p1, p0, 0, 1, 1, 0);
        ps.popPose();
    }

    private static Vector3f rel(Vec3 p, Vec3 o) {
        return new Vector3f((float) (p.x - o.x), (float) (p.y - o.y), (float) (p.z - o.z));
    }

    /**
     * A drum: a short cylinder turning about axis, its texture running round it (vertically in the image) and across its
     * width (horizontally). around scrolls the texture round the drum: a slot-machine reel.
     */
    public static void drum(PoseStack ps, Vec3 cam, Vec3 c, Vec3 axis, float r, float width, Color color, float alpha, boolean additive,
                            RenderTypeToken tex, float around) {
        if (r <= 0.01f || alpha <= 0.01f) return;
        ps.pushPose();
        ps.translate(c.x - cam.x, c.y - cam.y, c.z - cam.z);
        ps.mulPose(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), new Vector3f((float) axis.x, (float) axis.y, (float) axis.z).normalize()));
        VFXBuilders.WorldVFXBuilder b = builder(color, alpha, additive, tex);
        VertexConsumer vc = b.getVertexConsumer();
        int sides = 42;
        float h = width / 2;
        for (int i = 0; i < sides; i++) {
            float t0 = Mth.TWO_PI * i / sides, t1 = Mth.TWO_PI * (i + 1) / sides;
            float a0 = (float) i / sides + around, a1 = (float) (i + 1) / sides + around;
            quad(vc, ps, b, new Vector3f(Mth.cos(t0) * r, -h, Mth.sin(t0) * r), new Vector3f(Mth.cos(t0) * r, h, Mth.sin(t0) * r),
                    new Vector3f(Mth.cos(t1) * r, h, Mth.sin(t1) * r), new Vector3f(Mth.cos(t1) * r, -h, Mth.sin(t1) * r), 0, a0, 1, a1);
            quad(vc, ps, b, new Vector3f(Mth.cos(t1) * r, -h, Mth.sin(t1) * r), new Vector3f(Mth.cos(t1) * r, h, Mth.sin(t1) * r),
                    new Vector3f(Mth.cos(t0) * r, h, Mth.sin(t0) * r), new Vector3f(Mth.cos(t0) * r, -h, Mth.sin(t0) * r), 0, a1, 1, a0);
        }
        ps.popPose();
    }

    /** A flat disc (a filled ring between inner and outer radius) facing along axis: shockwaves. */
    public static void disc(PoseStack ps, Vec3 cam, Vec3 at, Vec3 axis, float inner, float outer, Color color, float alpha, boolean additive) {
        if (outer <= 0.01f || alpha <= 0.01f) return;
        ps.pushPose();
        ps.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
        Vector3f n = new Vector3f((float) axis.x, (float) axis.y, (float) axis.z);
        if (n.lengthSquared() < 1e-6f) n.set(0, 1, 0);
        ps.mulPose(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), n.normalize()));
        VFXBuilders.WorldVFXBuilder bld = builder(color, alpha, additive, CLOUD);
        VertexConsumer vc = bld.getVertexConsumer();
        int seg = 40;
        for (int i = 0; i < seg; i++) {
            float a0 = Mth.TWO_PI * i / seg, a1 = Mth.TWO_PI * (i + 1) / seg;
            quad(vc, ps, bld, new Vector3f(Mth.cos(a0) * inner, 0, Mth.sin(a0) * inner), new Vector3f(Mth.cos(a1) * inner, 0, Mth.sin(a1) * inner),
                    new Vector3f(Mth.cos(a1) * outer, 0, Mth.sin(a1) * outer), new Vector3f(Mth.cos(a0) * outer, 0, Mth.sin(a0) * outer),
                    (float) i / seg, 0, (float) (i + 1) / seg, 1);
        }
        ps.popPose();
    }

    private Orbs() {}
}
