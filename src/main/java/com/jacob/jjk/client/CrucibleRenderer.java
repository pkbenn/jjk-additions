package com.jacob.jjk.client;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.craft.Crucible;
import com.jacob.jjk.craft.CrucibleBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Vector3f;

/** The item set in a Cursed Crucible, turning slowly over the basin; it rises and glows as the infusion fills. */
public class CrucibleRenderer implements BlockEntityRenderer<CrucibleBlockEntity> {
    public CrucibleRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(CrucibleBlockEntity be, float pt, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        if (be.held.isEmpty() || be.getLevel() == null) return;
        float t = be.getLevel().getGameTime() + pt;
        float f = be.fraction();
        ps.pushPose();
        ps.translate(0.5, 0.95 + 0.25 * f + 0.04 * Mth.sin(t * 0.08f), 0.5);
        ps.mulPose(Axis.YP.rotationDegrees(t * (1.5f + 6 * f)));
        ps.scale(0.55f, 0.55f, 0.55f);
        int lit = f > 0 ? 0xF000F0 : light;   // glows while it's taking energy
        Minecraft.getInstance().getItemRenderer().renderStatic(be.held, ItemDisplayContext.FIXED, lit, OverlayTexture.NO_OVERLAY, ps, buf, be.getLevel(), 0);
        ps.popPose();
        if (f > 0 && be.getLevel().random.nextFloat() < 0.25f + f * 0.5f) {
            double a = be.getLevel().random.nextDouble() * Mth.TWO_PI;
            var p = be.getBlockPos();
            be.getLevel().addParticle(new DustParticleOptions(new Vector3f(0.6f, 0.25f, 0.95f), 0.9f),
                    p.getX() + 0.5 + Math.cos(a) * 0.35, p.getY() + 0.7, p.getZ() + 0.5 + Math.sin(a) * 0.35, 0, 0.04 + f * 0.04, 0);
        }
    }

    @EventBusSubscriber(modid = JJKMod.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Reg {
        @SubscribeEvent
        public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerBlockEntityRenderer(Crucible.BE.get(), CrucibleRenderer::new);
        }
    }
}
