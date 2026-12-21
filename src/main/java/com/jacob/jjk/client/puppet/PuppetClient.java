package com.jacob.jjk.client.puppet;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.puppet.MechEntity;
import com.jacob.jjk.puppet.PuppetEntity;
import com.jacob.jjk.registry.ModEntities;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** Renderers for Puppet Manipulation: the battle puppet, and the mech (modelled at half size, drawn at double). */
@EventBusSubscriber(modid = JJKMod.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class PuppetClient {
    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.PUPPET.get(), ctx -> new PuppetRenderer(ctx));
        event.registerEntityRenderer(ModEntities.MECH.get(), ctx -> new MechRenderer(ctx));
    }

    static class PuppetRenderer extends GeoEntityRenderer<PuppetEntity> {
        PuppetRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new DefaultedEntityGeoModel<PuppetEntity>(JJKMod.id("battle_puppet"), true) {
                // Yaga's cursed corpses wear their own stuffed body
                final net.minecraft.resources.ResourceLocation geo = JJKMod.id("geo/entity/cursed_corpse_ally.geo.json"),
                        tex = JJKMod.id("textures/entity/cursed_corpse_ally.png"), anim = JJKMod.id("animations/entity/cursed_corpse_ally.animation.json");

                @Override
                public net.minecraft.resources.ResourceLocation getModelResource(PuppetEntity e) {
                    return e.isCorpse() ? geo : super.getModelResource(e);
                }

                @Override
                public net.minecraft.resources.ResourceLocation getTextureResource(PuppetEntity e) {
                    return e.isCorpse() ? tex : super.getTextureResource(e);
                }

                @Override
                public net.minecraft.resources.ResourceLocation getAnimationResource(PuppetEntity e) {
                    return e.isCorpse() ? anim : super.getAnimationResource(e);
                }
            });
            shadowRadius = 0.45f;
            withScale(1.1f);
            addRenderLayer(new AutoGlowingGeoLayer<>(this));
        }
    }

    static class MechRenderer extends GeoEntityRenderer<MechEntity> {
        MechRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new DefaultedEntityGeoModel<>(JJKMod.id("cursed_mech"), false));
            shadowRadius = 2.0f;
            withScale(2.0f);
            addRenderLayer(new AutoGlowingGeoLayer<>(this));
        }

        @Override
        protected float getDeathMaxRotation(MechEntity entity) {
            return 0;
        }
    }

    private PuppetClient() {}
}
