package com.jacob.jjk.client.fx;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.client.PrisonClient;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.prison.PrisonCell;
import com.jacob.jjk.prison.PrisonRealm;
import com.jacob.jjk.registry.ModBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.awt.Color;
import java.util.*;

/**
 * Everything you see of the Prison Realm: the ring of eyes that opens round a target, the cube unfolding above them,
 * folding shut (seal) or bursting open (release), and inside a cell, every eye in the walls turning to follow you,
 * with one great eye in the ceiling.
 */
public final class PrisonFx {
    static final ResourceLocation EYE = JJKMod.id("textures/fx/gate_eye.png");
    static final ResourceLocation IRIS = JJKMod.id("textures/fx/iris.png");
    static final ResourceLocation LID = JJKMod.id("textures/fx/lid.png");
    static final ResourceLocation PANEL = JJKMod.id("textures/item/prison_cube_side.png");
    static final ResourceLocation FRONT = JJKMod.id("textures/item/prison_cube_open.png");
    static final ResourceLocation WALL_EYE = JJKMod.id("textures/block/prison_eye.png");
    static final ResourceLocation WALL_LID = JJKMod.id("textures/block/prison_flesh_dark.png");

    static final Color FLESH = new Color(170, 30, 45), FLESH_DEEP = new Color(60, 0, 10), BLOOD = new Color(220, 20, 30);

    // ---------------------------------------------------------------- gates

    static final class GateView {
        final int target;
        int holder, windowLeft, age, closing = -1;
        float meter, prevMeter;
        boolean distracted, sealed;

        GateView(int target, int holder) {
            this.target = target;
            this.holder = holder;
        }
    }

    static final Map<Integer, GateView> GATES = new HashMap<>();

    /** The holder's own gate, for the HUD. */
    public static GateView mine() {
        var p = Minecraft.getInstance().player;
        if (p == null) return null;
        for (GateView g : GATES.values()) if (g.holder == p.getId() && g.closing < 0) return g;
        return null;
    }

    public static float meter(GateView g) { return g.meter; }
    public static boolean distracted(GateView g) { return g.distracted; }
    public static int windowLeft(GateView g) { return g.windowLeft; }

    // ---------------------------------------------------------------- folding / unfolding bursts

    record Burst(Vec3 pos, float size, boolean inward, int[] age) {}

    static final List<Burst> BURSTS = new ArrayList<>();

    public static void handle(ClientLevel level, FxType type, Vec3 pos, Vec3 dir, float param, Entity e) {
        Minecraft mc = Minecraft.getInstance();
        switch (type) {
            case GATE_OPEN -> {
                if (e == null) return;
                GATES.put(e.getId(), new GateView(e.getId(), (int) param));
                Vec3 c = ClientFx.center(e);
                for (int i = 0; i < 24; i++) {   // flesh peels open from the air around them
                    Vec3 d = ClientFx.randDir();
                    ClientFx.solid(FLESH, FLESH_DEEP, 0.18f, 0f, 20, 1f).setMotion(d.scale(0.12)).spawn(level, c.x + d.x, c.y + d.y, c.z + d.z);
                }
            }
            case GATE_PROGRESS -> {
                if (e == null) return;
                GateView g = GATES.computeIfAbsent(e.getId(), id -> new GateView(id, (int) dir.y));   // joined mid-gate
                g.holder = (int) dir.y;
                g.meter = (param % 1000) / 100f;
                g.distracted = param >= 1000;
                g.windowLeft = (int) dir.x;
            }
            case GATE_CLOSE -> {
                if (e == null) return;
                GateView g = GATES.get(e.getId());
                if (g != null) {
                    g.closing = 0;
                    g.sealed = param > 0;
                }
            }
            case SEAL -> {
                BURSTS.add(new Burst(pos, Math.max(1, param), true, new int[]{0}));
                for (int i = 0; i < 40; i++) {   // everything is drawn in
                    Vec3 d = ClientFx.randDir().scale(2.2 + Math.random());
                    ClientFx.solid(FLESH, FLESH_DEEP, 0.22f, 0.02f, 10, 1f).setMotion(d.scale(-0.1)).spawn(level, pos.x + d.x, pos.y + d.y, pos.z + d.z);
                }
                ClientFx.later(10, () -> {
                    ClientFx.glow(new Color(255, 230, 220), BLOOD, 2.2f, 0f, 8, 0.8f).spawn(level, pos.x, pos.y, pos.z);
                    for (int i = 0; i < 16; i++) ClientFx.spark(Color.WHITE, BLOOD, 0.5f, 0.05f, 8).setMotion(ClientFx.randDir().scale(0.35)).spawn(level, pos.x, pos.y, pos.z);
                    ClientFx.shake(pos, 0.6f, 14, 24);
                    if (mc.player != null && mc.player.position().distanceTo(pos) < 16) CameraKick.kick(0.06f, 260);
                });
            }
            case PRISON_RELEASE -> {
                boolean burst = param > 0;
                BURSTS.add(new Burst(pos, burst ? 2.2f : 1.4f, false, new int[]{0}));
                for (int i = 0; i < (burst ? 60 : 30); i++) {
                    Vec3 d = ClientFx.randDir();
                    ClientFx.solid(FLESH, FLESH_DEEP, 0.25f, 0f, 24, 1f).setMotion(d.scale(burst ? 0.35 : 0.18)).spawn(level, pos.x, pos.y, pos.z);
                }
                ClientFx.glow(new Color(255, 200, 190), BLOOD, burst ? 3f : 1.8f, 0f, 10, 0.7f).spawn(level, pos.x, pos.y, pos.z);
                if (burst) ClientFx.shake(pos, 0.9f, 20, 28);
            }
            case CUBE_SHAKE -> {
                Vec3 at = e != null ? hand(e) : pos;
                for (int i = 0; i < 8 + 6 * (int) param; i++)
                    ClientFx.spark(new Color(255, 120, 90), BLOOD, 0.25f, 0.03f, 8).setMotion(ClientFx.randDir().scale(0.15)).spawn(level, at.x, at.y, at.z);
                if (e == mc.player) ClientFx.shake(at, 0.25f + 0.15f * param, 10, 8);
            }
            case CELL_QUAKE -> {
                PrisonClient.quake((int) param);
                ClientFx.shake(pos, param < 0 ? 0.3f : 0.5f + 0.2f * param, 18, 32);
                EYE_BLINK_ALL = level.getGameTime() + 6;
            }
            case REINFORCE -> {
                if (e == null) return;
                Vec3 at = hand(e);
                for (int i = 0; i < 18; i++) {   // tendrils clench round the cube
                    Vec3 d = ClientFx.randDir().scale(1.2);
                    ClientFx.solid(FLESH, FLESH_DEEP, 0.14f, 0f, 8, 1f).setMotion(d.scale(-0.14)).spawn(level, at.x + d.x, at.y + d.y, at.z + d.z);
                }
            }
            case SEAL_PROMPT -> PrisonClient.startBreak((int) param, (int) dir.x, (int) dir.y, (int) dir.z);
            case REINFORCE_PROMPT -> PrisonClient.startReinforce((int) param);
            case PRISON_STATUS -> PrisonClient.status((int) param, (float) dir.x, (int) dir.y, (float) dir.z);
            default -> {}
        }
    }

    static Vec3 hand(Entity e) {
        if (ClientFx.firstPersonSelf(e)) return e.getEyePosition().add(e.getLookAngle().scale(0.8)).add(0, -0.35, 0);
        return e.getEyePosition().add(e.getLookAngle().scale(0.5)).add(0, -0.5, 0);
    }

    public static void tick(ClientLevel level) {
        for (Iterator<GateView> it = GATES.values().iterator(); it.hasNext(); ) {
            GateView g = it.next();
            g.age++;
            g.prevMeter = g.meter;
            Entity t = level.getEntity(g.target);
            if (t == null || g.age > PrisonRealm.GATE_WINDOW + 60 || (g.closing >= 0 && ++g.closing > 10)) {
                it.remove();
                continue;
            }
            if (g.closing >= 0) continue;
            double r = t.getBbWidth() / 2 + 1.1;
            for (int k = 0; k < 2; k++) {   // fleshy threads crawl round the ring on the ground
                double a = g.age * 0.12 + k * Math.PI;
                ClientFx.solid(FLESH, FLESH_DEEP, 0.12f, 0f, 14, 1f).spawn(level, t.getX() + Math.cos(a) * r, t.getY() + 0.05, t.getZ() + Math.sin(a) * r);
            }
            if (g.distracted && g.age % 2 == 0) {
                Vec3 c = ClientFx.center(t);
                Vec3 d = ClientFx.randDir().scale(r);
                ClientFx.glow(BLOOD, FLESH_DEEP, 0.2f, 0f, 8, 0.6f).setMotion(d.scale(-0.08)).spawn(level, c.x + d.x, c.y + d.y, c.z + d.z);
            }
        }
        BURSTS.removeIf(b -> ++b.age[0] > 22);
        if (level.dimension() == PrisonRealm.DIM) scanEyes(level);
        else WALL_EYES.clear();
    }

    // ---------------------------------------------------------------- the eyes in the walls

    record WallEye(BlockPos pos, Direction face, int blinkOffset, int blinkEvery) {}

    static final List<WallEye> WALL_EYES = new ArrayList<>();
    static long EYE_BLINK_ALL;
    private static long lastScan = -100;

    static void scanEyes(ClientLevel level) {
        var p = Minecraft.getInstance().player;
        if (p == null || level.getGameTime() - lastScan < 20) return;
        lastScan = level.getGameTime();
        WALL_EYES.clear();
        BlockPos at = p.blockPosition();
        Random r = new Random(1);
        for (BlockPos b : BlockPos.betweenClosed(at.offset(-12, -8, -12), at.offset(12, 10, 12))) {
            BlockState s = level.getBlockState(b);
            if (s.is(ModBlocks.EYE.get())) {
                long h = b.asLong();
                WALL_EYES.add(new WallEye(b.immutable(), s.getValue(ModBlocks.Eye.FACING), (int) Math.floorMod(h * 31, 200), 90 + (int) Math.floorMod(h * 17, 120)));
            }
        }
    }

    // ---------------------------------------------------------------- drawing

    public static void render(PoseStack ps, Camera camera, float pt) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;
        Vec3 cam = camera.getPosition();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        float time = level.getGameTime() + pt;
        Vector3f camRight = new Vector3f(camera.getLeftVector()).negate(), camUp = new Vector3f(camera.getUpVector());

        // the gate: eight eyes in a ring that open as the seal builds, and the cube hanging open above
        for (GateView g : GATES.values()) {
            Entity t = level.getEntity(g.target);
            if (t == null) continue;
            Vec3 tp = t.getPosition(pt);
            float shrink = g.closing < 0 ? Math.min(1, (g.age + pt) / 8f) : Math.max(0, 1 - (g.closing + pt) / 8f);
            if (shrink <= 0) continue;
            float meter = Mth.lerp(pt, g.prevMeter, g.meter);
            double r = (t.getBbWidth() / 2 + 1.1) * shrink;
            double cy = tp.y + t.getBbHeight() * 0.55;
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI * 2 / 8 + time * 0.015;
                Vec3 p = new Vec3(tp.x + Math.cos(a) * r, cy + Math.sin(time * 0.08 + i) * 0.12, tp.z + Math.sin(a) * r).subtract(cam);
                float open = Mth.clamp((meter * 8 - i) , 0, 1);
                float sz = 0.24f * shrink * (g.distracted ? 1.12f : 1f);
                float lit = g.distracted ? 1f : 0.75f;
                eye(buf, ps, p, camRight, camUp, sz, open, lit, LightTexture.FULL_BRIGHT);
            }
            // the cube, unfolded: six panels drifting round above their head
            double top = tp.y + t.getBbHeight() + 0.9;
            for (int i = 0; i < 6; i++) {
                double a = i * Math.PI * 2 / 6 + time * 0.03;
                Vec3 p = new Vec3(tp.x + Math.cos(a) * 0.75 * shrink, top + Math.sin(time * 0.1 + i) * 0.08, tp.z + Math.sin(a) * 0.75 * shrink).subtract(cam);
                Vector3f out = new Vector3f((float) Math.cos(a), 0, (float) Math.sin(a));
                Vector3f side = new Vector3f(-out.z, 0, out.x), up = new Vector3f(0, 1, 0).rotateAxis((float) Math.sin(time * 0.05 + i) * 0.4f, side.x, side.y, side.z);
                panel(buf, ps, p, side, up, 0.22f * shrink, i == 0 ? FRONT : PANEL, 1f, LightTexture.FULL_BRIGHT);
            }
        }

        // folding shut (seal) and bursting open (release)
        for (Burst b : BURSTS) {
            float k = (b.age[0] + pt) / (b.inward ? 12f : 14f);
            if (k > 1.6f) continue;
            for (int i = 0; i < 6; i++) {
                Vector3f n = switch (i) {
                    case 0 -> new Vector3f(1, 0, 0); case 1 -> new Vector3f(-1, 0, 0); case 2 -> new Vector3f(0, 1, 0);
                    case 3 -> new Vector3f(0, -1, 0); case 4 -> new Vector3f(0, 0, 1); default -> new Vector3f(0, 0, -1);
                };
                float dist = b.inward ? Math.max(0.2f, (1 - Math.min(1, k)) * 2.4f * b.size()) * (k > 1 ? Math.max(0, 1.6f - k) / 0.6f : 1)
                        : 0.2f + k * 2.6f * b.size();
                float half = b.inward ? 0.2f * (k > 1 ? Math.max(0, 1.6f - k) / 0.6f : 1) + 0.25f * Math.max(0, 1 - k)
                        : 0.22f * Math.max(0, 1 - k * 0.7f);
                float spin = (b.inward ? 1 - Math.min(1, k) : k) * 3f;
                Vector3f side = Math.abs(n.y) > 0.5f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0).cross(n, new Vector3f()).normalize();
                Vector3f up = new Vector3f(n).cross(side).normalize();
                side.rotateAxis(spin, n.x, n.y, n.z);
                up.rotateAxis(spin, n.x, n.y, n.z);
                Vec3 p = b.pos().add(n.x * dist, n.y * dist, n.z * dist).subtract(cam);
                float alpha = b.inward ? 1f : Math.max(0, 1 - k);
                panel(buf, ps, p, side, up, half, i == 5 ? FRONT : PANEL, alpha, LightTexture.FULL_BRIGHT);
            }
        }

        if (level.dimension() == PrisonRealm.DIM && mc.player != null) renderCell(level, ps, buf, cam, time);
        buf.endBatch();
    }

    static void renderCell(ClientLevel level, PoseStack ps, MultiBufferSource buf, Vec3 cam, float time) {
        boolean blinkAll = level.getGameTime() < EYE_BLINK_ALL;
        for (WallEye w : WALL_EYES) {
            Vector3f n = new Vector3f(w.face.getStepX(), w.face.getStepY(), w.face.getStepZ());
            Vector3f up = w.face.getAxis() == Direction.Axis.Y ? new Vector3f(0, 0, w.face == Direction.DOWN ? 1 : -1) : new Vector3f(0, 1, 0);
            Vector3f right = new Vector3f(up).cross(n).normalize();
            Vec3 face = Vec3.atCenterOf(w.pos).add(n.x * 0.506, n.y * 0.506, n.z * 0.506);
            Vec3 to = cam.subtract(face);
            double dist = Math.max(0.5, to.length());
            float ox = (float) Mth.clamp(to.dot(new Vec3(right.x, right.y, right.z)) / dist * 0.24, -0.17, 0.17);
            float oy = (float) Mth.clamp(to.dot(new Vec3(up.x, up.y, up.z)) / dist * 0.16, -0.09, 0.09);
            Vec3 iris = face.add(right.x * ox + up.x * oy, right.y * ox + up.y * oy, right.z * ox + up.z * oy).subtract(cam);
            BlockPos lightAt = w.pos.relative(w.face);
            int light = LevelRenderer.getLightColor(level, lightAt);
            long phase = (level.getGameTime() + w.blinkOffset) % w.blinkEvery;
            boolean shut = blinkAll || phase < 4;
            if (!shut) panel(buf, ps, iris, right, up, 0.15f, IRIS, 1f, light);
            else lidOver(buf, ps, face.subtract(cam), right, up, light);
        }
        // the great eye in the ceiling
        int cell = Math.round((float) (cam.x / PrisonCell.SPACING));
        BlockPos c = PrisonCell.center(cell);
        int ceil = c.getY() + 1;
        while (ceil < c.getY() + 9 && level.getBlockState(new BlockPos(c.getX(), ceil, c.getZ())).isAir()) ceil++;
        Vec3 face = new Vec3(c.getX() + 0.5, ceil - 0.03, c.getZ() + 0.5);
        if (cam.distanceTo(face) > 20) return;
        Vector3f right = new Vector3f(1, 0, 0), fwd = new Vector3f(0, 0, 1);
        int light = LightTexture.pack(8, 0);
        boolean blink = blinkAll || (level.getGameTime() % 170) < 6;
        float lidK = blink ? 1f : 0f;
        panelRect(buf, ps, face.subtract(cam), right, fwd, 2.1f, 1.5f, WALL_EYE, 1f, light);
        if (lidK < 1) {
            Vec3 to = cam.subtract(face);
            double h = Math.max(1, Math.hypot(to.x, to.z));
            float ox = (float) Mth.clamp(to.x / h * Math.min(h * 0.12, 0.7), -0.7, 0.7);
            float oz = (float) Mth.clamp(to.z / h * Math.min(h * 0.12, 0.45), -0.45, 0.45);
            panel(buf, ps, face.add(ox, -0.01, oz).subtract(cam), right, fwd, 0.62f, IRIS, 1f, LightTexture.FULL_BRIGHT);
        } else panelRect(buf, ps, face.add(0, -0.015, 0).subtract(cam), right, fwd, 1.6f, 1.1f, WALL_LID, 1f, light);
    }

    /** A gate eye: the eyeball, with flesh lids that part as it opens. */
    static void eye(MultiBufferSource buf, PoseStack ps, Vec3 p, Vector3f right, Vector3f up, float size, float open, float lit, int light) {
        int c = (int) (255 * lit);
        if (open > 0.05f) quad(buf.getBuffer(RenderType.entityTranslucent(EYE)), ps, p, right, up, size, size, 0, 0, 1, 1, c, c, c, 255, light);
        float lid = size * (1 - open);
        if (lid <= 0.01f) return;
        VertexConsumer vc = buf.getBuffer(RenderType.entityTranslucent(LID));
        Vec3 nudge = new Vec3(new Vector3f(right).cross(up).mul(0.003f));
        // each lid covers its half of the ball as it closes: top from above, bottom from below
        float half = lid / 2;
        Vec3 topC = p.add(up.x * (size - half), up.y * (size - half), up.z * (size - half)).add(nudge);
        Vec3 botC = p.add(-up.x * (size - half), -up.y * (size - half), -up.z * (size - half)).add(nudge);
        float k = 0.5f * (1 - open);
        quad(vc, ps, topC, right, up, size, half, 0, 0, 1, k, c, c, c, 255, light);
        quad(vc, ps, botC, right, up, size, half, 0, 1 - k, 1, 1, c, c, c, 255, light);
    }

    static void lidOver(MultiBufferSource buf, PoseStack ps, Vec3 p, Vector3f right, Vector3f up, int light) {
        quad(buf.getBuffer(RenderType.entityTranslucent(WALL_LID)), ps, p, right, up, 0.44f, 0.32f, 0.1f, 0.2f, 0.9f, 0.8f, 255, 255, 255, 255, light);
    }

    static void panel(MultiBufferSource buf, PoseStack ps, Vec3 p, Vector3f right, Vector3f up, float half, ResourceLocation tex, float alpha, int light) {
        quad(buf.getBuffer(RenderType.entityTranslucent(tex)), ps, p, right, up, half, half, 0, 0, 1, 1, 255, 255, 255, (int) (255 * alpha), light);
    }

    static void panelRect(MultiBufferSource buf, PoseStack ps, Vec3 p, Vector3f right, Vector3f up, float hw, float hh, ResourceLocation tex, float alpha, int light) {
        quad(buf.getBuffer(RenderType.entityTranslucent(tex)), ps, p, right, up, hw, hh, 0, 0, 1, 1, 255, 255, 255, (int) (255 * alpha), light);
    }

    static void quad(VertexConsumer vc, PoseStack ps, Vec3 c, Vector3f right, Vector3f up, float hw, float hh,
                     float u0, float v0, float u1, float v1, int r, int g, int b, int a, int light) {
        PoseStack.Pose pose = ps.last();
        Vector3f n = new Vector3f(right).cross(up).normalize();
        float[][] corners = {{-1, 1, u0, v0}, {-1, -1, u0, v1}, {1, -1, u1, v1}, {1, 1, u1, v0}};
        for (float[] k : corners) {
            vc.addVertex(pose, (float) (c.x + right.x * hw * k[0] + up.x * hh * k[1]), (float) (c.y + right.y * hw * k[0] + up.y * hh * k[1]),
                            (float) (c.z + right.z * hw * k[0] + up.z * hh * k[1]))
                    .setColor(r, g, b, a).setUv(k[2], k[3]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, n.x, n.y, n.z);
        }
    }

    public static void clear() {
        GATES.clear();
        BURSTS.clear();
        WALL_EYES.clear();
    }

    private PrisonFx() {}
}
