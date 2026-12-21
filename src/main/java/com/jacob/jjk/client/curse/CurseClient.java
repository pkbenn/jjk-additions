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
            event.registerEntityRenderer(ModEntities.type(t), ctx -> new CurseGeoRenderer<>(ctx, t));
        }
    }

    private CurseClient() {}
}
