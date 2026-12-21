package com.jacob.jjk.client.last;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.registry.ModEntities;
import com.jacob.jjk.registry.ModItems;
import com.jacob.jjk.tool.last.BroomEntity;
import com.jacob.jjk.tool.last.VeilEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = JJKMod.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class LastRenderers {
    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.VEIL.get(), VeilRenderer::new);
        event.registerEntityRenderer(ModEntities.BROOM.get(), BroomRenderer::new);
    }

    /**
     * The veil: a black dome. For its first two seconds it pours down from the top like ink, then it holds, then it
     * thins away at the end. Seen from inside, it's a dark sky.
     */
    public static class VeilRenderer extends EntityRenderer<VeilEntity> {
        static final ResourceLocation TEX = JJKMod.id("textures/fx/veil.png");

        public VeilRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
        }

        @Override
        public void render(VeilEntity v, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
            float age = v.age() + pt, r = v.radius();
            float fall = Mth.clamp(age / VeilEntity.FALL, 0, 1);            // 0..1: how far down the curtain has come
            float fade = Mth.clamp((VeilEntity.DURATION - age) / VeilEntity.FADE, 0, 1);
            float alpha = 0.86f * fade;
            if (alpha <= 0.01f) return;
            VertexConsumer vc = buf.getBuffer(RenderType.entityTranslucent(TEX));
            int rings = 18, segs = 40;
            float edge = (float) Math.PI * 0.5f * fall;                     // the curtain's edge: from the zenith (0) down to the ground (pi/2)
            float scroll = (age * 0.002f) % 1f;
            ps.pushPose();
            for (int i = 0; i < rings; i++) {
                float p0 = (float) Math.PI * 0.5f * i / rings, p1 = (float) Math.PI * 0.5f * (i + 1) / rings;
                if (p0 >= edge) break;
                p1 = Math.min(p1, edge);
                for (int j = 0; j < segs; j++) {
                    float t0 = (float) Math.PI * 2 * j / segs, t1 = (float) Math.PI * 2 * (j + 1) / segs;
                    float u0 = (float) j / segs * 4, u1 = (float) (j + 1) / segs * 4, w0 = (float) i / rings + scroll, w1 = (float) (i + 1) / rings + scroll;
                    vtx(vc, ps, r, p0, t0, u0, w0, alpha);
                    vtx(vc, ps, r, p1, t0, u0, w1, alpha);
                    vtx(vc, ps, r, p1, t1, u1, w1, alpha);
                    vtx(vc, ps, r, p0, t1, u1, w0, alpha);
                }
            }
            ps.popPose();
            super.render(v, yaw, pt, ps, buf, light);
        }

        /** A point on the dome: phi from the top (0) down to the horizon (pi/2), theta around. */
        private static void vtx(VertexConsumer vc, PoseStack ps, float r, float phi, float theta, float u, float w, float a) {
            float x = Mth.sin(phi) * Mth.cos(theta) * r, y = Mth.cos(phi) * r, z = Mth.sin(phi) * Mth.sin(theta) * r;
            vc.addVertex(ps.last(), x, y, z).setColor(255, 255, 255, (int) (255 * a)).setUv(u, w).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(LightTexture.pack(4, 4)).setNormal(ps.last(), x / r, y / r, z / r);
        }

        @Override
        public ResourceLocation getTextureLocation(VeilEntity v) {
            return TEX;
        }
    }

    /** The broom under its rider: the item model laid flat along the direction of flight, bristles behind. */
    public static class BroomRenderer extends EntityRenderer<BroomEntity> {
        private final ItemStack stack = new ItemStack(ModItems.MOMO_BROOM.get());

        public BroomRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
        }

        @Override
        public void render(BroomEntity b, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
            ps.pushPose();
            float y = Mth.rotLerp(pt, b.yRotO, b.getYRot());
            ps.translate(0, 0.35, 0);
            ps.mulPose(Axis.YP.rotationDegrees(-y));
            ps.mulPose(Axis.XP.rotationDegrees(90 - Mth.clamp(Mth.lerp(pt, b.xRotO, b.getXRot()) * 0.4f, -25, 25)));   // handle forward, bristles back
            ps.translate(0, -0.35, 0);
            ps.scale(1.6f, 1.6f, 1.6f);
            Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY, ps, buf, b.level(), b.getId());
            ps.popPose();
            super.render(b, yaw, pt, ps, buf, light);
        }

        @Override
        public ResourceLocation getTextureLocation(BroomEntity b) {
            return JJKMod.id("textures/item/momo_broom.png");
        }
    }

    private LastRenderers() {}
}
