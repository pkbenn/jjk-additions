package com.jacob.jjk.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** The Black Rope's lash: a snaking black rope that whips out from the hand, snaps straight, then recoils. */
public final class RopeFx {
    private static final int OUT = 3, HOLD = 3, BACK = 4;

    private record Lash(int casterId, Vec3 end, boolean hit, int[] age) {}

    private static final List<Lash> LASHES = new ArrayList<>();

    public static void add(Entity caster, Vec3 end, boolean hit) {
        if (caster != null) LASHES.add(new Lash(caster.getId(), end, hit, new int[]{0}));
    }

    public static void tick() {
        LASHES.removeIf(l -> ++l.age[0] > OUT + HOLD + BACK);
    }

    private static Vec3 hand(Entity e, float pt) {
        float yaw = (e instanceof LivingEntity le ? le.yBodyRot : e.getYRot()) * ((float) Math.PI / 180f);
        Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        return e.getPosition(pt).add(0, 1.35, 0).add(right.scale(0.35));
    }

    public static void render(PoseStack ps, Camera camera, float pt) {
        if (LASHES.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Vec3 cam = camera.getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        var state = Blocks.BLACK_WOOL.defaultBlockState();
        var model = mc.getBlockRenderer().getBlockModel(state);
        var vc = buffers.getBuffer(ItemBlockRenderTypes.getRenderType(state, false));
        for (Lash l : LASHES) {
            Entity caster = mc.level.getEntity(l.casterId);
            if (caster == null) continue;
            Vec3 from = hand(caster, pt);
            float a = l.age[0] + pt;
            float reach = a < OUT ? a / OUT : a < OUT + HOLD ? 1f : Math.max(0f, 1f - (a - OUT - HOLD) / BACK);
            float slack = a < OUT ? 1 - a / OUT : a < OUT + HOLD ? 0 : (a - OUT - HOLD) / BACK;   // straightens as it snaps
            Vec3 d = l.end.subtract(from);
            double len = d.length() * reach;
            if (len < 0.2) continue;
            Vec3 dir = d.normalize();
            Vec3 side = dir.cross(new Vec3(0, 1, 0));
            side = side.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : side.normalize();
            Vec3 up = side.cross(dir).normalize();
            double step = 0.18;
            int n = (int) (len / step);
            Vec3 prev = from;
            for (int i = 1; i <= n; i++) {
                double s = i * step;
                double wave = Math.sin(s * 2.2 - a * 1.6) * 0.35 * slack * Math.sin(Math.PI * s / Math.max(len, 0.1));
                Vec3 p = from.add(dir.scale(s)).add(side.scale(wave)).add(up.scale(wave * 0.5));
                Vec3 seg = p.subtract(prev);
                Vec3 mid = prev.add(p).scale(0.5);
                Quaternionf q = new Quaternionf().rotationTo(new Vector3f(0, 1, 0), new Vector3f((float) seg.x, (float) seg.y, (float) seg.z).normalize());
                ps.pushPose();
                ps.translate(mid.x - cam.x, mid.y - cam.y, mid.z - cam.z);
                ps.mulPose(q);
                ps.scale(0.11f, (float) seg.length() * 1.15f, 0.11f);
                ps.translate(-0.5, -0.5, -0.5);
                mc.getBlockRenderer().getModelRenderer().renderModel(ps.last(), vc, state, model, 1, 1, 1,
                        LevelRenderer.getLightColor(mc.level, BlockPos.containing(mid)), OverlayTexture.NO_OVERLAY);
                ps.popPose();
                prev = p;
            }
        }
        buffers.endBatch();
    }

    public static void clear() {
        LASHES.clear();
    }

    private RopeFx() {}
}
