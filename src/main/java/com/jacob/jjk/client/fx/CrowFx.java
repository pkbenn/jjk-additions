package com.jacob.jjk.client.fx;

import com.jacob.jjk.JJKMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

/**
 * Mei Mei's Bird Strike crows: 3D crows (wings flapping between two poses) flying a curved path from her shoulder to
 * the target, arriving on the tick the server lands the hit. The first two peel off and fade; the third dives in.
 */
public final class CrowFx {
    public static final ModelResourceLocation UP = ModelResourceLocation.standalone(JJKMod.id("item/crow_up"));
    public static final ModelResourceLocation DOWN = ModelResourceLocation.standalone(JJKMod.id("item/crow_down"));

    private static final class Crow {
        final int casterId, targetId, arrive, idx;
        final Vec3 launch, side;
        Vec3 lastTarget, pos, prevPos;
        int age;

        Crow(int casterId, Vec3 launch, int targetId, int arrive, int idx, Vec3 side) {
            this.casterId = casterId;
            this.launch = launch;
            this.targetId = targetId;
            this.arrive = arrive;
            this.idx = idx;
            this.side = side;
            this.pos = this.prevPos = launch;
        }
    }

    private static final List<Crow> CROWS = new ArrayList<>();

    public static void add(ClientLevel level, int casterId, Vec3 launch, int targetId, int arrive, int idx) {
        Entity caster = level.getEntity(casterId);
        Vec3 look = caster != null ? caster.getLookAngle() : new Vec3(0, 0, 1);
        Vec3 side = new Vec3(-look.z, 0, look.x).normalize();
        Crow c = new Crow(casterId, launch, targetId, arrive, idx, side);
        Entity t = level.getEntity(targetId);
        c.lastTarget = t != null ? ClientFx.center(t) : launch.add(look.scale(10));
        CROWS.add(c);
    }

    private static Vec3 at(Crow c, float age) {
        float t = age / c.arrive;
        Vec3 tgt = c.lastTarget;
        if (t <= 1) {
            // quadratic Bezier: up and out to the side, then down onto the target
            Vec3 ctrl = c.launch.add(tgt).scale(0.5).add(0, 3 + c.idx, 0).add(c.side.scale((c.idx - 1) * 4.5 + 1.5));
            float u = 1 - t;
            return c.launch.scale(u * u).add(ctrl.scale(2 * u * t)).add(tgt.scale(t * t));
        }
        float k = age - c.arrive;   // after the peck: climb away
        return tgt.add(c.side.scale((c.idx == 0 ? -1 : 1) * k * 0.5)).add(0, k * 0.45, 0);
    }

    public static void tick(ClientLevel level) {
        for (Crow c : CROWS) {
            c.age++;
            Entity t = level.getEntity(c.targetId);
            if (t != null && t.isAlive() && c.age <= c.arrive) c.lastTarget = ClientFx.center(t);
            c.prevPos = c.pos;
            c.pos = at(c, c.age);
            // a trail of black feathers and smoke
            ClientFx.dark(0.12f, 0.02f, 10, 0.6f).spawn(level, c.pos.x, c.pos.y, c.pos.z);
            if (c.age % 2 == 0) ClientFx.solid(new Color(40, 40, 52), new Color(10, 10, 16), 0.07f, 0f, 16, 1f)
                    .setMotion(ClientFx.randDir().scale(0.03).add(0, -0.03, 0)).spawn(level, c.pos.x, c.pos.y, c.pos.z);
            if (c.idx < 2 && c.age == c.arrive + 8) {   // the peckers vanish in a puff
                for (int i = 0; i < 8; i++) ClientFx.dark(0.25f, 0.5f, 14, 0.6f).setMotion(ClientFx.randDir().scale(0.06)).spawn(level, c.pos.x, c.pos.y, c.pos.z);
            }
        }
        CROWS.removeIf(c -> c.age > (c.idx < 2 ? c.arrive + 8 : c.arrive));
    }

    public static void render(PoseStack ps, Camera camera, float pt) {
        if (CROWS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Vec3 cam = camera.getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        var vc = buffers.getBuffer(Sheets.cutoutBlockSheet());
        for (Crow c : CROWS) {
            Vec3 p = c.prevPos.lerp(c.pos, pt);
            Vec3 d = c.pos.subtract(c.prevPos);
            if (d.lengthSqr() < 1e-6) d = c.lastTarget.subtract(p);
            double h = Math.sqrt(d.x * d.x + d.z * d.z);
            float yaw = (float) Math.atan2(-d.x, -d.z), pitch = (float) Math.atan2(d.y, h);
            var model = mc.getModelManager().getModel(((c.age / 2) & 1) == 0 ? UP : DOWN);
            int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(p));
            ps.pushPose();
            ps.translate(p.x - cam.x, p.y - cam.y, p.z - cam.z);
            ps.mulPose(Axis.YP.rotation(yaw));
            ps.mulPose(Axis.XP.rotation(pitch));
            float s = c.idx == 2 ? 0.95f : 0.8f;
            ps.scale(s, s, s);
            ps.translate(-0.5, -0.5, -0.5);
            mc.getBlockRenderer().getModelRenderer().renderModel(ps.last(), vc, null, model, 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
            ps.popPose();
        }
        buffers.endBatch(Sheets.cutoutBlockSheet());
    }

    public static void clear() {
        CROWS.clear();
    }

    private CrowFx() {}
}
