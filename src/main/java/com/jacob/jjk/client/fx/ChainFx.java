package com.jacob.jjk.client.fx;

import com.jacob.jjk.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * The Chain of a Thousand Miles in flight: real chain links drawn from the thrower's hand to the end point. It shoots
 * out, holds (following a hooked mob as it's dragged in), then snaps back.
 */
public final class ChainFx {
    private static final int OUT = 3, HOLD = 20, BACK = 5;

    private static final class Throw {
        final int throwerId;
        final Vec3 end;
        final Entity hooked;
        final boolean spear;
        int age;

        Throw(int throwerId, Vec3 end, Entity hooked, boolean spear) {
            this.throwerId = throwerId;
            this.end = end;
            this.hooked = hooked;
            this.spear = spear;
        }
    }

    private static final List<Throw> THROWS = new ArrayList<>();

    public static void add(ClientLevel level, Entity thrower, Vec3 end, int kind) {
        Entity hooked = null;
        if (kind > 0) {  // find the mob at the end so the chain can follow it
            double best = 2.5 * 2.5;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(end, end).inflate(2.5), e -> e != thrower)) {
                double d = e.position().add(0, e.getBbHeight() / 2, 0).distanceToSqr(end);
                if (d < best) {
                    best = d;
                    hooked = e;
                }
            }
        }
        THROWS.add(new Throw(thrower == null ? -1 : thrower.getId(), end, hooked, kind == 2));
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        for (Throw t : THROWS) {
            t.age++;
            // the reel ends when the mob (or the thrower, on a grapple) arrives: snap the chain back then
            if (t.age > OUT + 3 && t.age < OUT + HOLD && mc.level != null) {
                Entity thrower = mc.level.getEntity(t.throwerId);
                if (thrower != null) {
                    Vec3 far = t.hooked != null ? t.hooked.position() : t.end;
                    double arrive = t.hooked != null ? 3.2 : 2.2;
                    if (far.distanceTo(thrower.position()) < arrive || t.hooked != null && !t.hooked.isAlive()) t.age = OUT + HOLD;
                }
            }
        }
        THROWS.removeIf(t -> t.age > OUT + HOLD + BACK);
    }

    private static Vec3 hand(Entity e, float pt) {
        Vec3 pos = e.getPosition(pt);
        float yaw = (e instanceof LivingEntity le ? le.yBodyRot : e.getYRot()) * ((float) Math.PI / 180f);
        Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        return pos.add(0, 1.3, 0).add(right.scale(0.35));
    }

    public static void render(PoseStack ps, Camera camera, float pt) {
        if (THROWS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;
        Vec3 cam = camera.getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        var chain = Blocks.CHAIN.defaultBlockState();
        var model = mc.getBlockRenderer().getBlockModel(chain);
        var vc = buffers.getBuffer(ItemBlockRenderTypes.getRenderType(chain, false));
        for (Throw t : THROWS) {
            Entity thrower = level.getEntity(t.throwerId);
            if (thrower == null) continue;
            Vec3 from = hand(thrower, pt);
            Vec3 target = t.hooked != null && t.hooked.isAlive() ? t.hooked.getPosition(pt).add(0, t.hooked.getBbHeight() / 2, 0) : t.end;
            float a = t.age + pt;
            float reach = a < OUT ? a / OUT : a < OUT + HOLD ? 1f : Math.max(0f, 1f - (a - OUT - HOLD) / BACK);
            Vec3 d = target.subtract(from);
            double len = d.length() * reach;
            if (len < 0.2) continue;
            Vec3 dir = d.normalize();
            Quaternionf q = new Quaternionf().rotationTo(new Vector3f(0, 1, 0), new Vector3f((float) dir.x, (float) dir.y, (float) dir.z));
            double step = 0.34;
            int n = (int) (len / step);
            for (int i = 0; i < n; i++) {
                Vec3 p = from.add(dir.scale(i * step + step / 2));
                int light = LevelRenderer.getLightColor(level, BlockPos.containing(p));
                ps.pushPose();
                ps.translate(p.x - cam.x, p.y - cam.y, p.z - cam.z);
                ps.mulPose(q);
                ps.mulPose(Axis.YP.rotationDegrees(i % 2 == 0 ? 0 : 90));   // alternate links
                ps.scale(0.75f, 0.42f, 0.75f);
                ps.translate(-0.5, -0.5, -0.5);
                mc.getBlockRenderer().getModelRenderer().renderModel(ps.last(), vc, chain, model, 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
                ps.popPose();
            }
            if (t.spear) {  // the spear rides the end of the chain
                Vec3 tip = from.add(dir.scale(len));
                ps.pushPose();
                ps.translate(tip.x - cam.x, tip.y - cam.y, tip.z - cam.z);
                ps.mulPose(q);
                ps.scale(1.1f, 1.1f, 1.1f);
                mc.getItemRenderer().renderStatic(new ItemStack(ModItems.INVERTED_SPEAR.get()), ItemDisplayContext.NONE,
                        LevelRenderer.getLightColor(level, BlockPos.containing(tip)), OverlayTexture.NO_OVERLAY, ps, buffers, level, 0);
                ps.popPose();
            }
        }
        buffers.endBatch();
    }

    public static void clear() {
        THROWS.clear();
    }

    private ChainFx() {}
}
