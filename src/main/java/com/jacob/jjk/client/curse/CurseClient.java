package com.jacob.jjk.client.curse;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.curse.CurseType;
import com.jacob.jjk.registry.ModEntities;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = JJKMod.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class CurseClient {
    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        for (CurseType t : CurseType.values()) {
            if (t == CurseType.KENJAKU || t == CurseType.RIVAL_SORCERER || t == CurseType.CANNONEER) continue;   // JJK Additions: a player model, not a GeckoLib one
            if (t == CurseType.WAILER) {
                event.registerEntityRenderer(ModEntities.<com.jacob.jjk.curse.CursedMob>type(t), ctx -> new CursedMobRenderer<>(ctx, t));
                continue;
            }
            event.registerEntityRenderer(ModEntities.type(t), ctx -> new CurseGeoRenderer<>(ctx, t));
        }
        event.registerEntityRenderer(ModEntities.<com.jacob.jjk.curse.KenjakuEntity>type(CurseType.KENJAKU), KenjakuRenderer::new);
        event.registerEntityRenderer(ModEntities.<com.jacob.jjk.curse.HumanSorcerer>type(CurseType.RIVAL_SORCERER), HumanSorcererRenderer::new);
        event.registerEntityRenderer(ModEntities.<com.jacob.jjk.curse.HumanSorcerer>type(CurseType.CANNONEER), HumanSorcererRenderer::new);
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.AddLayers event) {
        CursedMobRenderer.hang(event.getRenderer(net.minecraft.world.entity.EntityType.CREEPER), CurseType.WAILER, CursedMobRenderer.wailer());
    }

    private CurseClient() {}
}
