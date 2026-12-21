package com.jacob.jjk.client.shadows;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.registry.ModEntities;
import com.jacob.jjk.shadows.Shiki;
import com.jacob.jjk.shadows.ShikigamiEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

@EventBusSubscriber(modid = JJKMod.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class ShadowClient {
    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        for (Shiki k : Shiki.values()) {
            event.registerEntityRenderer(ModEntities.SHIKI.get(k).get(), ctx -> new ShikigamiRenderer<>(ctx, k,
                    k == Shiki.MAHORAGA ? new MahoragaModel<>() : new DefaultedEntityGeoModel<>(JJKMod.id(k.id), true)));
        }
    }

    /** GeckoLib model named after the shikigami, glowing eyes, and a melt into the ground instead of a death topple. */
    public static class ShikigamiRenderer<T extends ShikigamiEntity> extends GeoEntityRenderer<T> {
        public ShikigamiRenderer(EntityRendererProvider.Context ctx, Shiki k, software.bernie.geckolib.model.GeoModel<T> model) {
            super(ctx, model);
            this.shadowRadius = switch (k) {
                case TOTALITY -> 0.9f;
                case TOAD -> 0.8f;
                case RABBITS -> 0.25f;
                case NUE -> 0.5f;
                case MAHORAGA -> 1.3f;
                default -> 0.5f;
            };
            if (k == Shiki.TOAD) withScale(1.45f);   // a big, heavy toad
            addRenderLayer(new AutoGlowingGeoLayer<>(this));
        }

        @Override
        protected float getDeathMaxRotation(T entity) {
            return 0;
        }

        @Override
        protected void applyRotations(T entity, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick, float nativeScale) {
            super.applyRotations(entity, poseStack, ageInTicks, rotationYaw, partialTick, nativeScale);
            if (entity.deathTime > 0) {   // sinks into its shadow
                float k = Math.min(1f, (entity.deathTime + partialTick) / 10f);
                poseStack.translate(0, -k * entity.getBbHeight() * 0.8, 0);
                poseStack.scale(1 + k * 0.2f, 1 - k * 0.7f, 1 + k * 0.2f);
            }
        }
    }

    /** Mahoraga's chest seals stay dark until it adapts: one more burns alight each time. */
    public static class MahoragaModel<T extends ShikigamiEntity> extends DefaultedEntityGeoModel<T> {
        public MahoragaModel() {
            super(JJKMod.id("mahoraga"), true);
        }

        @Override
        public void setCustomAnimations(T animatable, long instanceId, software.bernie.geckolib.animation.AnimationState<T> state) {
            super.setCustomAnimations(animatable, instanceId, state);
            int lit = animatable instanceof com.jacob.jjk.shadows.MahoragaEntity m ? m.sealsLit() : 0;
            for (int i = 0; i < com.jacob.jjk.shadows.MahoragaEntity.SEALS; i++) {
                var bone = getAnimationProcessor().getBone("seal" + i);
                if (bone != null) bone.setHidden(i >= lit);
            }
        }
    }

    private ShadowClient() {}
}
