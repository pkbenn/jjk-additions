package com.jacob.jjk.client.cine;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.client.hud.HudConfig;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import org.joml.Matrix4f;

import java.util.Random;

/**
 * The client half of the cinematics.
 *
 * Domain opening cutscene (about three seconds; the server holds everyone in it still and unhurt):
 *   shot 1 - while the barrier closes, the camera leaves your eyes and circles the caster, pulling in;
 *   shot 2 - when you arrive inside the domain, a crane shot from high over the arena drops to behind your shoulder;
 *            (a barrier-less domain, or someone not taken inside, gets a rising crane shot over the caster instead)
 *   then it eases back into your own eyes. Black letterbox bars; the HUD and your hand are hidden while it runs.
 *
 * Impact frames (signature hits, nobody is held): a few frames of inverted colour, then black speed lines bursting
 * toward the hit, a white flash and an FOV punch. Less than half a second.
 */
@EventBusSubscriber(modid = JJKMod.MODID, value = Dist.CLIENT)
public final class CineClient {
    public record Shot(Vec3 pos, float yaw, float pitch, boolean detached) {}

    static final int ORBIT = 24, CRANE = 30, EASE = 6, TOTAL = 62;
    static final Random R = new Random();

    // ---- the domain cutscene
    static boolean running;
    static int casterId;
    static boolean open, caster;
    static double t0, enteredAt;

    // ---- the impact frame
    static long impactStart = -1;
    static float impactStrength;
    static float impactSeed;
    static int impactDrawn;   // frames drawn so far: the first one always inverts, however low the frame rate

    private CineClient() {}

    // The cutscene's own clock: it stops while a "Loading terrain" screen is up (being taken into the domain's
    // dimension), so the shots aren't spent behind it on a slow machine.
    static long clock;
    static boolean paused;
    static double end = TOTAL;
    static final net.minecraft.resources.ResourceLocation HOLD = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(JJKMod.MODID, "cutscene_hold");

    @net.neoforged.bus.api.SubscribeEvent
    public static void tick(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        paused = mc.level == null || mc.player == null || mc.screen instanceof net.minecraft.client.gui.screens.ReceivingLevelScreen;
        if (paused) return;
        clock++;
        // the server lets go of you after about three seconds whatever happened here: if it already has (a long
        // load, a lagging client) don't keep showing a cutscene while you can be hit - ease out now
        if (running && clock - t0 > 12 && end == TOTAL) {
            var speed = mc.player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            if (speed != null && speed.getModifier(HOLD) == null) end = Math.min(TOTAL, clock - t0 + EASE);
        }
    }

    static double now(float pt) {
        return clock + (paused ? 0 : pt);
    }

    public static boolean active() {
        return running;
    }

    /** From the CUTSCENE_DOMAIN effect. */
    public static void startDomain(int casterEntity, int typeOrdinal, boolean barrierless, boolean isCaster) {
        if (!HudConfig.cutscenes()) return;
        running = true;
        casterId = casterEntity;
        open = barrierless;
        caster = isCaster;
        t0 = now(0);
        enteredAt = -1;
        end = TOTAL;
    }

    /** From DOMAIN_ENTER: we've just arrived inside. */
    public static void entered() {
        if (running && enteredAt < 0) enteredAt = now(0);
    }

    static double ease(double f) {
        f = Mth.clamp(f, 0, 1);
        return f * f * (3 - 2 * f);
    }

    static float[] look(Vec3 from, Vec3 at) {
        Vec3 d = at.subtract(from);
        double h = Math.sqrt(d.x * d.x + d.z * d.z);
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90f;
        float pitch = (float) -(Mth.atan2(d.y, h) * Mth.RAD_TO_DEG);
        return new float[]{yaw, pitch};
    }

    static float lerpAngle(double f, float a, float b) {
        return a + (float) f * Mth.wrapDegrees(b - a);
    }

    /** Called by the camera mixin each frame with the camera vanilla just set up. Null = leave it alone. */
    public static Shot shot(Vec3 base, float baseYaw, float basePitch, float pt) {
        if (!running) return null;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            running = false;
            return null;
        }
        double t = now(pt) - t0;
        if (t >= end || t < -5) {
            running = false;
            return null;
        }
        Vec3 pos;
        float[] rot;
        boolean inside = enteredAt >= 0;
        double orbitEnd = inside ? Math.min(ORBIT, enteredAt - t0) : ORBIT;
        Entity subject = mc.level.getEntity(casterId);
        if (subject == null || subject.level() != mc.level) subject = mc.player;
        Vec3 head = subject.getPosition(pt).add(0, subject.getEyeHeight() * 0.9, 0);
        if (t < orbitEnd) {   // shot 1: around the caster
            double f = t / ORBIT;
            double ang = Math.toRadians(subject.getYRot() + 140 + 90 * f);
            double dist = 5.6 - 1.4 * ease(f);
            pos = head.add(-Math.sin(ang) * dist, 0.5 - 0.5 * f, Math.cos(ang) * dist);
            rot = look(pos, head);
            double in = ease(t / EASE);   // ease out of your own eyes
            if (in < 1) {
                pos = base.lerp(pos, in);
                rot = new float[]{lerpAngle(in, baseYaw, rot[0]), (float) Mth.lerp(in, basePitch, rot[1])};
            }
        } else {   // shot 2
            double tc = inside ? now(pt) - enteredAt : t - orbitEnd;
            double f = ease(tc / CRANE);
            Vec3 me = mc.player.getPosition(pt).add(0, mc.player.getEyeHeight(), 0);
            if (inside) {   // from high over the arena down to behind your shoulder
                Vec3 back = Vec3.directionFromRotation(0, mc.player.getYRot()).scale(-1);
                Vec3 high = me.add(back.scale(9)).add(0, 10, 0), shoulder = me.add(back.scale(3)).add(0, 0.9, 0);
                pos = high.lerp(shoulder, f);
                rot = look(pos, me.add(0, -0.3 + 0.3 * f, 0));
            } else {   // a crane rising over the caster
                Vec3 c = head;
                double ang = Math.toRadians(subject.getYRot() + 230 + 40 * f);
                pos = c.add(-Math.sin(ang) * (5 + 6 * f), 1 + 9 * f, Math.cos(ang) * (5 + 6 * f));
                rot = look(pos, c);
            }
        }
        double out = (end - t) / EASE;   // and back into your own eyes
        if (out < 1) {
            double k = ease(out);
            pos = base.lerp(pos, k);
            rot = new float[]{lerpAngle(k, baseYaw, rot[0]), (float) Mth.lerp(k, basePitch, rot[1])};
            if (k < 0.15) return new Shot(pos, rot[0], rot[1], false);
        }
        return new Shot(pos, rot[0], rot[1], true);
    }

    // ---------------------------------------------------------------- impact frames

    public static void impact(Vec3 at, float strength) {
        if (!HudConfig.impactFrames()) return;
        var p = Minecraft.getInstance().player;
        if (p == null || p.position().distanceTo(at) > 40) return;
        impactStart = System.currentTimeMillis();
        impactDrawn = 0;
        impactStrength = Mth.clamp(strength, 0.2f, 1f);
        impactSeed = R.nextFloat() * 1000;
        com.jacob.jjk.client.fx.CameraKick.kick(-0.18f * impactStrength, 380);
    }

    // ---------------------------------------------------------------- drawing

    @SubscribeEvent
    public static void hideHud(RenderGuiLayerEvent.Pre event) {
        if (running) event.setCanceled(true);   // a clean frame: no hotbar, no hearts, no HUD
    }

    @SubscribeEvent
    public static void hideHand(RenderHandEvent event) {
        if (running) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void draw(RenderGuiEvent.Post event) {
        var g = event.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight();
        if (running) {   // letterbox bars, sliding in and out
            double t = now(event.getPartialTick().getGameTimeDeltaPartialTick(false)) - t0;
            double k = Math.min(ease(t / 8), ease((TOTAL - t) / 8));
            int bar = (int) (h * 0.11 * k);
            g.fill(0, 0, w, bar, 0xFF000000);
            g.fill(0, h - bar, w, h, 0xFF000000);
        }
        if (impactStart >= 0) {
            long ms = System.currentTimeMillis() - impactStart;
            if (ms > 450) {
                impactStart = -1;
                return;
            }
            Matrix4f m = g.pose().last().pose();
            RenderSystem.enableBlend();
            RenderSystem.disableDepthTest();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            boolean invert = ms < 80 || impactDrawn == 0;
            impactDrawn++;
            if (invert) {   // the frame inverts: white drawn as "one minus what's there"
                RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE_MINUS_DST_COLOR, GlStateManager.DestFactor.ZERO);
                quad(m, 0, 0, w, h, 1, 1, 1, 1);
                RenderSystem.defaultBlendFunc();
                quad(m, 0, 0, w, h, 0.85f, 0.05f, 0.1f, 0.25f * impactStrength);   // a red cast over it
            }
            float fade = ms < 80 ? 1 : 1 - (ms - 80) / 370f;
            if (ms >= 40 || impactDrawn > 1) speedLines(m, w, h, fade * impactStrength);
            if (!invert && ms < 200) quad(m, 0, 0, w, h, 1, 1, 1, 0.45f * (1 - (ms - 80) / 120f) * impactStrength);   // then it blows out white
            RenderSystem.defaultBlendFunc();
            RenderSystem.enableDepthTest();
        }
    }

    static void quad(Matrix4f m, float x0, float y0, float x1, float y1, float r, float gg, float b, float a) {
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        bb.addVertex(m, x0, y1, 0).setColor(r, gg, b, a);
        bb.addVertex(m, x1, y1, 0).setColor(r, gg, b, a);
        bb.addVertex(m, x1, y0, 0).setColor(r, gg, b, a);
        bb.addVertex(m, x0, y0, 0).setColor(r, gg, b, a);
        BufferUploader.drawWithShader(bb.buildOrThrow());
    }

    /** Black wedges from the screen's edge toward its centre, like a manga panel's speed lines. */
    static void speedLines(Matrix4f m, int w, int h, float alpha) {
        if (alpha <= 0.01f) return;
        Random r = new Random((long) impactSeed);
        float cx = w / 2f, cy = h / 2f, far = (float) Math.hypot(w, h);
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < 70; i++) {
            float a = r.nextFloat() * Mth.TWO_PI, spread = 0.004f + r.nextFloat() * 0.012f;
            float inner = far * (0.2f + r.nextFloat() * 0.2f);
            float x0 = cx + Mth.cos(a) * inner, y0 = cy + Mth.sin(a) * inner;
            float x1 = cx + Mth.cos(a - spread) * far, y1 = cy + Mth.sin(a - spread) * far;
            float x2 = cx + Mth.cos(a + spread) * far, y2 = cy + Mth.sin(a + spread) * far;
            bb.addVertex(m, x0, y0, 0).setColor(0, 0, 0, alpha * 0.9f);
            bb.addVertex(m, x1, y1, 0).setColor(0, 0, 0, alpha * 0.9f);
            bb.addVertex(m, x2, y2, 0).setColor(0, 0, 0, alpha * 0.9f);
        }
        BufferUploader.drawWithShader(bb.buildOrThrow());
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        running = false;
        impactStart = -1;
    }
}
